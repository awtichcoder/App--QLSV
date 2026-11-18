$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"

$projectId = "qlsv-60350"
$apiKey = "AIzaSyCY13mmQWHL-ut2UdLlTOzqb2yR0xZproc"
$firestoreBase = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents"
$identityBase = "https://identitytoolkit.googleapis.com/v1"
$runId = "codexlive_" + [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
$password = "QlSV!" + [Guid]::NewGuid().ToString("N").Substring(0, 16)
$checks = [System.Collections.Generic.List[object]]::new()
$createdDocs = [System.Collections.Generic.List[string]]::new()
$authTokens = [System.Collections.Generic.List[string]]::new()
$cleanupErrors = [System.Collections.Generic.List[string]]::new()

function Add-Check([string]$name, [string]$detail) {
    $checks.Add([ordered]@{ name = $name; passed = $true; detail = $detail })
}

function Get-FirebaseCliAccessToken {
    $configPath = Join-Path $env:USERPROFILE ".config\configstore\firebase-tools.json"
    $config = Get-Content -Raw -LiteralPath $configPath | ConvertFrom-Json
    $account = @($config.additionalAccounts) | Where-Object { $_.user.email -eq "rosie54374@gmail.com" } | Select-Object -First 1
    if (-not $account -or -not $account.tokens.access_token) {
        throw "Không tìm thấy token Firebase CLI của rosie54374@gmail.com"
    }
    return $account.tokens.access_token
}

function Invoke-JsonRequest(
    [string]$method,
    [string]$uri,
    [string]$token,
    [object]$body = $null
) {
    $headers = @{}
    if ($token) { $headers.Authorization = "Bearer $token" }
    $params = @{
        Method = $method
        Uri = $uri
        Headers = $headers
        ContentType = "application/json; charset=utf-8"
    }
    if ($null -ne $body) { $params.Body = ($body | ConvertTo-Json -Depth 30 -Compress) }
    return Invoke-RestMethod @params
}

function ConvertTo-FirestoreValue([object]$value) {
    if ($null -eq $value) { return @{ nullValue = $null } }
    if ($value -is [bool]) { return @{ booleanValue = $value } }
    if ($value -is [byte] -or $value -is [int16] -or $value -is [int32] -or $value -is [int64]) {
        return @{ integerValue = "$value" }
    }
    if ($value -is [single] -or $value -is [double] -or $value -is [decimal]) {
        return @{ doubleValue = [double]$value }
    }
    if ($value -is [System.Collections.IDictionary]) {
        return @{ mapValue = (ConvertTo-FirestoreDocument $value) }
    }
    if ($value -is [array] -or ($value -is [System.Collections.IList] -and $value -isnot [string])) {
        $values = @($value | ForEach-Object { ConvertTo-FirestoreValue $_ })
        return @{ arrayValue = @{ values = $values } }
    }
    return @{ stringValue = [string]$value }
}

function ConvertTo-FirestoreDocument([System.Collections.IDictionary]$data) {
    $fields = @{}
    foreach ($key in $data.Keys) { $fields[$key] = ConvertTo-FirestoreValue $data[$key] }
    return @{ fields = $fields }
}

function Set-FirestoreDocument([string]$path, [System.Collections.IDictionary]$data, [string]$token) {
    $result = Invoke-JsonRequest "PATCH" "$firestoreBase/$path" $token (ConvertTo-FirestoreDocument $data)
    if (-not $createdDocs.Contains($path)) { $createdDocs.Add($path) }
    return $result
}

function Update-FirestoreFields([string]$path, [System.Collections.IDictionary]$data, [string]$token) {
    $mask = ($data.Keys | ForEach-Object { "updateMask.fieldPaths=$_" }) -join "&"
    return Invoke-JsonRequest "PATCH" "$firestoreBase/$path`?$mask" $token (ConvertTo-FirestoreDocument $data)
}

function Get-FirestoreDocument([string]$path, [string]$token) {
    return Invoke-JsonRequest "GET" "$firestoreBase/$path" $token
}

function Assert-Denied([scriptblock]$operation, [string]$name) {
    try {
        & $operation | Out-Null
        throw "Thao tác đáng lẽ phải bị từ chối nhưng đã thành công: $name"
    } catch {
        $status = $_.Exception.Response.StatusCode
        $statusCode = if ($status) { [int]$status } else { 0 }
        if ($statusCode -ne 403) { throw }
        Add-Check $name "Firestore trả về 403 đúng như rules"
    }
}

function Create-AuthUser([string]$email) {
    $body = @{ email = $email; password = $password; returnSecureToken = $true }
    $user = Invoke-JsonRequest "POST" "$identityBase/accounts:signUp?key=$apiKey" "" $body
    $authTokens.Add($user.idToken)
    return $user
}

function Delete-AuthUser([string]$idToken) {
    Invoke-JsonRequest "POST" "$identityBase/accounts:delete?key=$apiKey" "" @{ idToken = $idToken } | Out-Null
}

$oauthToken = Get-FirebaseCliAccessToken
$admin = $null
$teacher = $null
$student = $null

try {
    $admin = Create-AuthUser "$runId.admin@example.com"
    $teacher = Create-AuthUser "$runId.teacher@example.com"
    $student = Create-AuthUser "$runId.student@example.com"
    Add-Check "Firebase Authentication" "Tạo được ba tài khoản thử và nhận ID token"

    $facultyId = "${runId}_FAC"
    $subjectId = "${runId}_SUB"
    $classId = "${runId}_CLASS"
    $studentId = "${runId}_SV"
    $otherStudentId = "${runId}_OTHER"
    $assignmentId = "${classId}_${subjectId}"
    $gradeId = "${assignmentId}_${studentId}"

    Set-FirestoreDocument "users/$($admin.localId)" @{
        uid = $admin.localId; fullName = "Codex Test Admin"; email = $admin.email
        role = "ADMIN"; status = "APPROVED"; createdAt = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
    } $oauthToken | Out-Null

    Set-FirestoreDocument "users/$($teacher.localId)" @{
        uid = $teacher.localId; fullName = "Codex Test Teacher"; email = $teacher.email
        phoneNumber = "0900000000"; role = "TEACHER"; status = "PENDING"
        teacherCode = "GVTEST"; facultyId = $facultyId; department = "Khoa kiểm thử"
        createdAt = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
    } $teacher.idToken | Out-Null
    Add-Check "Giảng viên tự đăng ký" "Tạo hồ sơ TEACHER/PENDING bằng token của chính tài khoản"

    Set-FirestoreDocument "faculties/$facultyId" @{
        facultyId = $facultyId; facultyCode = "TEST"; facultyName = "Khoa kiểm thử Codex"
    } $admin.idToken | Out-Null
    Set-FirestoreDocument "subjects/$subjectId" @{
        subjectId = $subjectId; subjectCode = $subjectId; subjectName = "Môn kiểm thử"
        facultyId = $facultyId; credits = 3; processWeight = 20; midtermWeight = 30; finalWeight = 50
    } $admin.idToken | Out-Null
    Set-FirestoreDocument "classes/$classId" @{
        classId = $classId; classCode = $classId; className = "Lớp kiểm thử"
        subjectId = $subjectId; subjectName = "Môn kiểm thử"; facultyId = $facultyId
        teacherUid = $teacher.localId; teacherName = "Codex Test Teacher"
        semester = "HK_TEST"; academicYear = "2026-2027"; dayOfWeek = "Thứ 2"
        studyPeriod = "Ca 1"; room = "TEST"; department = "Khoa kiểm thử"; status = "ACTIVE"
    } $admin.idToken | Out-Null
    Set-FirestoreDocument "teachingAssignments/$assignmentId" @{
        assignmentId = $assignmentId; teacherUid = $teacher.localId; teacherName = "Codex Test Teacher"
        classId = $classId; classCode = $classId; subjectId = $subjectId; subjectName = "Môn kiểm thử"
        semester = "HK_TEST"; academicYear = "2026-2027"; status = "ACTIVE"
    } $admin.idToken | Out-Null
    Add-Check "Quyền Admin" "Admin tạo được Khoa, Môn, Lớp học phần và phân công"

    Assert-Denied { Get-FirestoreDocument "faculties/$facultyId" $teacher.idToken } "Tài khoản GV chờ duyệt bị chặn"
    Update-FirestoreFields "users/$($teacher.localId)" @{ status = "APPROVED" } $admin.idToken | Out-Null
    Update-FirestoreFields "users/$($teacher.localId)" @{
        fullName = "Codex Teacher Updated"; phoneNumber = "0911111111"; department = "Khoa kiểm thử"
    } $admin.idToken | Out-Null
    Get-FirestoreDocument "users/$($teacher.localId)" $teacher.idToken | Out-Null
    Get-FirestoreDocument "faculties/$facultyId" $teacher.idToken | Out-Null
    Add-Check "Admin duyệt/sửa Giảng viên" "Admin duyệt, cập nhật hồ sơ; GV đọc được dữ liệu học vụ"

    Set-FirestoreDocument "users/$($student.localId)" @{
        uid = $student.localId; fullName = "Codex Test Student"; email = $student.email
        role = "STUDENT"; status = "APPROVED"; studentId = $studentId; facultyId = $facultyId
        department = "Ngành kiểm thử"; createdAt = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
    } $admin.idToken | Out-Null
    Set-FirestoreDocument "students/$studentId" @{
        studentId = $studentId; studentCode = $studentId; fullName = "Codex Test Student"
        dateOfBirth = "01/01/2005"; gender = "Nam"; email = $student.email
        facultyId = $facultyId; major = "Ngành kiểm thử"; accountUid = $student.localId
        classId = $classId; classIds = @($classId); teacherUids = @($teacher.localId); status = "ACTIVE"
    } $admin.idToken | Out-Null
    Set-FirestoreDocument "students/$otherStudentId" @{
        studentId = $otherStudentId; studentCode = $otherStudentId; fullName = "Sinh viên ngoài lớp"
        classId = "OTHER_CLASS"; classIds = @("OTHER_CLASS"); teacherUids = @(); status = "ACTIVE"
    } $admin.idToken | Out-Null
    Set-FirestoreDocument "provisionedAccounts/$($student.localId)" @{
        accountId = $student.localId; studentId = $studentId; studentName = "Codex Test Student"
        classId = $classId; batchId = "${runId}_BATCH"; email = $student.email
        initialPassword = "TEST_ONLY"; createdAt = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
    } $admin.idToken | Out-Null
    Get-FirestoreDocument "provisionedAccounts/$($student.localId)" $admin.idToken | Out-Null
    Assert-Denied { Get-FirestoreDocument "provisionedAccounts/$($student.localId)" $teacher.idToken } "GV không đọc danh sách mật khẩu cấp phát"
    Add-Check "Admin quản lý Sinh viên" "Admin tạo được hồ sơ SV và gán vào lớp học phần"
    Add-Check "Đợt cấp phát tài khoản" "Lưu được classId, batchId và chỉ Admin đọc được"

    Get-FirestoreDocument "students/$studentId" $teacher.idToken | Out-Null
    Assert-Denied { Get-FirestoreDocument "students/$otherStudentId" $teacher.idToken } "GV không đọc được SV ngoài lớp"
    Add-Check "GV xem đúng lớp" "GV đọc được sinh viên có teacherUids của mình"

    Set-FirestoreDocument "grades/$gradeId" @{
        gradeId = $gradeId; studentId = $studentId; assignmentId = $assignmentId
        processScore = 8.0; midtermScore = 7.5; finalScore = 9.0; averageScore = 8.4
        updatedAt = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds(); updatedByUid = $teacher.localId
    } $teacher.idToken | Out-Null
    Update-FirestoreFields "grades/$gradeId" @{ finalScore = 9.5; averageScore = 8.65 } $teacher.idToken | Out-Null
    Get-FirestoreDocument "grades/$gradeId" $teacher.idToken | Out-Null
    Add-Check "GV nhập/sửa điểm" "GV tạo, cập nhật và đọc điểm đúng phân công"

    Get-FirestoreDocument "students/$studentId" $student.idToken | Out-Null
    Get-FirestoreDocument "classes/$classId" $student.idToken | Out-Null
    Get-FirestoreDocument "teachingAssignments/$assignmentId" $student.idToken | Out-Null
    Get-FirestoreDocument "grades/$gradeId" $student.idToken | Out-Null
    Assert-Denied { Get-FirestoreDocument "students/$otherStudentId" $student.idToken } "SV không đọc được hồ sơ SV khác"
    Assert-Denied {
        Set-FirestoreDocument "grades/${assignmentId}_${studentId}_illegal" @{
            gradeId = "illegal"; studentId = $studentId; assignmentId = $assignmentId; averageScore = 10.0
        } $student.idToken
    } "SV không được tự ghi điểm"
    Add-Check "Quyền Sinh viên" "SV chỉ đọc hồ sơ, lớp, phân công và điểm của mình"

    [ordered]@{
        status = "success"
        project = $projectId
        runId = $runId
        checks = $checks
    } | ConvertTo-Json -Depth 10
} catch {
    [ordered]@{
        status = "failed"
        project = $projectId
        runId = $runId
        error = $_.Exception.Message
        checks = $checks
    } | ConvertTo-Json -Depth 10
    exit 1
} finally {
    foreach ($path in @($createdDocs | Sort-Object { $_.Split('/').Count } -Descending)) {
        try { Invoke-JsonRequest "DELETE" "$firestoreBase/$path" $oauthToken | Out-Null }
        catch { $cleanupErrors.Add("Không xóa được $path") }
    }
    foreach ($token in @($authTokens)) {
        try { Delete-AuthUser $token } catch { $cleanupErrors.Add("Không xóa được một Auth user thử") }
    }
    if ($cleanupErrors.Count -gt 0) {
        Write-Error ($cleanupErrors -join "; ")
    }
}
