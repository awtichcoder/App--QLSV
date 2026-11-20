package com.deliveryapp.project_qlsv_v2.data

import com.deliveryapp.project_qlsv_v2.data.model.AccountStatus
import com.deliveryapp.project_qlsv_v2.data.model.Faculty
import com.deliveryapp.project_qlsv_v2.data.model.ProvisionedAccount
import com.deliveryapp.project_qlsv_v2.data.model.Roles
import com.deliveryapp.project_qlsv_v2.data.model.SchoolClass
import com.deliveryapp.project_qlsv_v2.data.model.Student
import com.deliveryapp.project_qlsv_v2.data.model.StudentResult
import com.deliveryapp.project_qlsv_v2.data.model.Subject
import com.deliveryapp.project_qlsv_v2.data.model.StatisticsSummary
import com.deliveryapp.project_qlsv_v2.data.model.StatisticsFilterOption
import com.deliveryapp.project_qlsv_v2.data.model.TeachingAssignment
import com.deliveryapp.project_qlsv_v2.data.model.UserProfile
import com.deliveryapp.project_qlsv_v2.data.model.GradeRecord
import com.deliveryapp.project_qlsv_v2.data.model.GradeScores
import com.deliveryapp.project_qlsv_v2.data.model.enrolledClassIds
import com.deliveryapp.project_qlsv_v2.data.model.isEnrolledIn
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.WriteBatch
import com.google.android.gms.tasks.Tasks
import java.security.SecureRandom
import java.text.Normalizer
import java.util.Locale

object FirebaseRepository {
    const val DEFAULT_ADMIN_EMAIL = "admin@qlsv.edu.vn"
    private const val PROVISIONING_APP = "student-account-provisioning"

    private const val USERS = "users"
    private const val FACULTIES = "faculties"
    private const val CLASSES = "classes"
    private const val STUDENTS = "students"
    private const val SUBJECTS = "subjects"
    private const val ASSIGNMENTS = "teachingAssignments"
    private const val GRADES = "grades"
    private const val PROVISIONED_ACCOUNTS = "provisionedAccounts"

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    private val random = SecureRandom()

    // Firebase Auth guarantees that every UID is unique. Deriving the teacher code from the
    // complete UID therefore avoids collisions without exposing or querying other user records.
    private fun teacherCodeForUid(uid: String): String =
        "GV-${uid.filter(Char::isLetterOrDigit).uppercase(Locale.ROOT)}"

    fun signOut() {
        auth.signOut()
        AppSession.currentUser = null
        AppSession.selectedClassId = null
        AppSession.selectedAssignmentId = null
        AppSession.selectedStudentId = null
        AppSession.selectedSubjectId = null
        AppSession.selectedSubjectName = null
    }

    fun login(email: String, password: String, callback: (Result<UserProfile>) -> Unit) {
        auth.signInWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { result ->
                loadProfile(result.user?.uid.orEmpty(), result.user?.email.orEmpty(), callback)
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    private fun loadProfile(
        uid: String,
        authenticatedEmail: String,
        callback: (Result<UserProfile>) -> Unit
    ) {
        if (uid.isBlank()) {
            callback(Result.failure(IllegalStateException("Không tìm thấy tài khoản đăng nhập")))
            return
        }
        db.collection(USERS).document(uid).get()
            .addOnSuccessListener { document ->
                val profile = document.toObject(UserProfile::class.java)
                if (profile != null) {
                    profile.uid = uid
                    finishLogin(profile, callback)
                } else if (authenticatedEmail.equals(DEFAULT_ADMIN_EMAIL, true)) {
                    createAdminProfile(uid, authenticatedEmail, callback)
                } else {
                    signOut()
                    callback(Result.failure(IllegalStateException("Tài khoản chưa có hồ sơ phân quyền")))
                }
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    private fun createAdminProfile(
        uid: String,
        email: String,
        callback: (Result<UserProfile>) -> Unit
    ) {
        val profile = UserProfile(
            uid = uid,
            fullName = "Quản trị viên hệ thống",
            email = email,
            role = Roles.ADMIN,
            status = AccountStatus.APPROVED,
            createdAt = System.currentTimeMillis()
        )
        db.collection(USERS).document(uid).set(profile)
            .addOnSuccessListener {
                finishLogin(profile, callback)
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    private fun finishLogin(profile: UserProfile, callback: (Result<UserProfile>) -> Unit) {
        AppSession.currentUser = profile
        if (profile.role == Roles.ADMIN && profile.status == AccountStatus.APPROVED) {
            // Best-effort migration for records created before teacherUids was introduced.
            // Login remains available even if the network drops during this maintenance step.
            refreshStudentTeacherAccess { callback(Result.success(profile)) }
        } else {
            callback(Result.success(profile))
        }
    }

    fun registerTeacher(
        fullName: String,
        email: String,
        phone: String,
        password: String,
        facultyId: String,
        facultyName: String,
        callback: (Result<Unit>) -> Unit
    ) {
        auth.createUserWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid.orEmpty()
                val profile = UserProfile(
                    uid = uid,
                    fullName = fullName.trim(),
                    email = email.trim(),
                    phoneNumber = phone.trim(),
                    role = Roles.TEACHER,
                    status = AccountStatus.PENDING,
                    teacherCode = teacherCodeForUid(uid),
                    facultyId = facultyId,
                    department = facultyName,
                    createdAt = System.currentTimeMillis()
                )
                db.collection(USERS).document(uid).set(profile)
                    .addOnSuccessListener {
                        auth.signOut()
                        callback(Result.success(Unit))
                    }
                    .addOnFailureListener { error ->
                        result.user?.delete()?.addOnCompleteListener {
                            auth.signOut()
                            callback(Result.failure(error))
                        }
                    }
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun sendPasswordReset(email: String, callback: (Result<Unit>) -> Unit) {
        auth.sendPasswordResetEmail(email.trim())
            .addOnSuccessListener { callback(Result.success(Unit)) }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun changeCurrentPassword(
        oldPassword: String,
        newPassword: String,
        callback: (Result<Unit>) -> Unit
    ) {
        val user = auth.currentUser
        val email = user?.email
        if (user == null || email.isNullOrBlank()) {
            callback(Result.failure(IllegalStateException("Phiên đăng nhập không hợp lệ")))
            return
        }
        if (newPassword.length < 6) {
            callback(Result.failure(IllegalArgumentException("Mật khẩu mới phải có ít nhất 6 ký tự")))
            return
        }
        user.reauthenticate(EmailAuthProvider.getCredential(email, oldPassword))
            .addOnSuccessListener {
                user.updatePassword(newPassword)
                    .addOnSuccessListener { callback(Result.success(Unit)) }
                    .addOnFailureListener { callback(Result.failure(it)) }
            }.addOnFailureListener { callback(Result.failure(IllegalArgumentException("Mật khẩu hiện tại không đúng", it))) }
    }

    fun updateCurrentStudentContact(phone: String, address: String, callback: (Result<Unit>) -> Unit) {
        val studentId = AppSession.selectedStudentId.orEmpty()
        if (studentId.isBlank()) {
            callback(Result.failure(IllegalStateException("Không tìm thấy hồ sơ sinh viên")))
            return
        }
        db.collection(STUDENTS).document(studentId)
            .update(mapOf("phone" to phone.trim(), "address" to address.trim()))
            .addOnSuccessListener { callback(Result.success(Unit)) }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun updateCurrentUserProfile(fullName: String, phone: String, callback: (Result<Unit>) -> Unit) {
        val uid = auth.currentUser?.uid.orEmpty()
        if (uid.isBlank() || fullName.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Họ tên không được để trống")))
            return
        }
        db.collection(USERS).document(uid)
            .update(mapOf("fullName" to fullName.trim(), "phoneNumber" to phone.trim()))
            .addOnSuccessListener {
                AppSession.currentUser = AppSession.currentUser?.copy(
                    fullName = fullName.trim(), phoneNumber = phone.trim()
                )
                callback(Result.success(Unit))
            }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun observePendingUsers(
        onChange: (List<UserProfile>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration = db.collection(USERS)
        .whereEqualTo("status", AccountStatus.PENDING)
        .addSnapshotListener { snapshot, error ->
            if (error != null) {
                onError(error)
                return@addSnapshotListener
            }
            onChange(snapshot?.documents.orEmpty().mapNotNull { document ->
                document.toObject(UserProfile::class.java)?.apply { uid = document.id }
            })
        }

    fun observeAllUsers(
        onChange: (List<UserProfile>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration = db.collection(USERS).addSnapshotListener { snapshot, error ->
        if (error != null) {
            onError(error)
            return@addSnapshotListener
        }
        onChange(snapshot?.documents.orEmpty().mapNotNull { document ->
            document.toObject(UserProfile::class.java)?.apply { uid = document.id }
        }.sortedWith(compareBy<UserProfile> { it.role }.thenBy { it.fullName }))
    }

    fun observeProvisionedAccounts(
        onChange: (List<ProvisionedAccount>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration = db.collection(PROVISIONED_ACCOUNTS)
        .addSnapshotListener { snapshot, error ->
            if (error != null) {
                onError(error)
                return@addSnapshotListener
            }
            onChange(snapshot?.documents.orEmpty().mapNotNull { document ->
                document.toObject(ProvisionedAccount::class.java)?.apply { accountId = document.id }
            }.sortedByDescending { it.createdAt })
        }

    fun approveUser(uid: String, callback: (Result<Unit>) -> Unit) {
        db.collection(USERS).document(uid)
            .update("status", AccountStatus.APPROVED)
            .addOnSuccessListener { callback(Result.success(Unit)) }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun setUserStatus(uid: String, status: String, callback: (Result<Unit>) -> Unit) {
        if (status !in setOf(AccountStatus.PENDING, AccountStatus.APPROVED, AccountStatus.LOCKED)) {
            callback(Result.failure(IllegalArgumentException("Trạng thái tài khoản không hợp lệ")))
            return
        }
        db.collection(USERS).document(uid).update("status", status)
            .addOnSuccessListener { callback(Result.success(Unit)) }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun deleteUserProfile(uid: String, callback: (Result<Unit>) -> Unit) {
        if (uid == auth.currentUser?.uid) {
            callback(Result.failure(IllegalArgumentException("Không thể xóa tài khoản đang đăng nhập")))
            return
        }
        db.collection(ASSIGNMENTS).whereEqualTo("teacherUid", uid).limit(1).get()
            .addOnSuccessListener { assignments ->
                if (!assignments.isEmpty) {
                    callback(Result.failure(IllegalStateException(
                        "Giảng viên đang được phân công lớp. Hãy chuyển hoặc xóa phân công trước khi xóa tài khoản"
                    )))
                    return@addOnSuccessListener
                }
                val batch = db.batch()
                batch.delete(db.collection(USERS).document(uid))
                batch.delete(db.collection(PROVISIONED_ACCOUNTS).document(uid))
                batch.commit().addOnSuccessListener { callback(Result.success(Unit)) }
                    .addOnFailureListener { callback(Result.failure(it)) }
            }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun updateUserByAdmin(profile: UserProfile, callback: (Result<Unit>) -> Unit) {
        if (profile.uid.isBlank() || profile.fullName.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Họ tên không được để trống")))
            return
        }
        db.collection(USERS).document(profile.uid).update(
            mapOf(
                "fullName" to profile.fullName.trim(),
                "phoneNumber" to profile.phoneNumber.trim(),
                "facultyId" to profile.facultyId.trim(),
                "department" to profile.department.trim()
            )
        ).addOnSuccessListener { callback(Result.success(Unit)) }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun createTeacherByAdmin(
        fullName: String,
        email: String,
        phone: String,
        password: String,
        facultyId: String,
        department: String,
        callback: (Result<Unit>) -> Unit
    ) {
        if (fullName.isBlank() || facultyId.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() || password.length < 6) {
            callback(Result.failure(IllegalArgumentException("Hãy nhập họ tên, chọn khoa, email hợp lệ và mật khẩu từ 6 ký tự")))
            return
        }
        val context = auth.app.applicationContext
        val secondaryApp = FirebaseApp.getApps(context).firstOrNull { it.name == PROVISIONING_APP }
            ?: FirebaseApp.initializeApp(context, auth.app.options, PROVISIONING_APP)
        val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
        secondaryAuth.createUserWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid.orEmpty()
                val profile = UserProfile(
                    uid = uid,
                    fullName = fullName.trim(),
                    email = email.trim(),
                    phoneNumber = phone.trim(),
                    role = Roles.TEACHER,
                    status = AccountStatus.APPROVED,
                    teacherCode = teacherCodeForUid(uid),
                    facultyId = facultyId.trim(),
                    department = department.trim(),
                    createdAt = System.currentTimeMillis()
                )
                db.collection(USERS).document(uid).set(profile)
                    .addOnSuccessListener {
                        secondaryAuth.signOut()
                        callback(Result.success(Unit))
                    }.addOnFailureListener { error ->
                        result.user?.delete()?.addOnCompleteListener {
                            secondaryAuth.signOut()
                            callback(Result.failure(error))
                        }
                    }
            }.addOnFailureListener {
                secondaryAuth.signOut()
                callback(Result.failure(it))
            }
    }

    fun observeStudentAverageScores(
        onChange: (Map<String, Double>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration = db.collection(GRADES).addSnapshotListener { snapshot, error ->
        if (error != null) {
            onError(error)
            return@addSnapshotListener
        }
        val averages = snapshot?.documents.orEmpty().mapNotNull {
            it.toObject(GradeRecord::class.java)
        }.groupBy { it.studentId }.mapValues { (_, grades) -> grades.map { it.averageScore }.average() }
        onChange(averages)
    }

    fun observeApprovedTeachers(
        onChange: (List<UserProfile>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration = db.collection(USERS)
        .whereEqualTo("role", Roles.TEACHER)
        .whereEqualTo("status", AccountStatus.APPROVED)
        .addSnapshotListener { snapshot, error ->
            if (error != null) {
                onError(error)
                return@addSnapshotListener
            }
            onChange(snapshot?.documents.orEmpty().mapNotNull { document ->
                document.toObject(UserProfile::class.java)?.apply { uid = document.id }
            }.sortedBy { it.fullName })
        }

    fun observeFaculties(
        onChange: (List<Faculty>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration = db.collection(FACULTIES).addSnapshotListener { snapshot, error ->
        if (error != null) {
            onError(error)
            return@addSnapshotListener
        }
        onChange(snapshot?.documents.orEmpty().mapNotNull { document ->
            document.toObject(Faculty::class.java)?.apply { facultyId = document.id }
        }.sortedBy { it.facultyCode })
    }

    fun saveFaculty(faculty: Faculty, callback: (Result<Unit>) -> Unit) {
        val id = faculty.facultyCode.trim().uppercase()
        if (id.isBlank() || faculty.facultyName.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Khoa phải có mã và tên")))
            return
        }
        val value = faculty.copy(
            facultyId = id,
            facultyCode = id,
            facultyName = faculty.facultyName.trim(),
            createdAt = faculty.createdAt.takeIf { it > 0 } ?: System.currentTimeMillis()
        )
        db.collection(FACULTIES).document(id).set(value, SetOptions.merge())
            .addOnSuccessListener { callback(Result.success(Unit)) }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun deleteFaculty(facultyId: String, callback: (Result<Unit>) -> Unit) {
        db.collection(SUBJECTS).whereEqualTo("facultyId", facultyId).limit(1).get()
            .addOnSuccessListener { subjects ->
                if (!subjects.isEmpty) {
                    callback(Result.failure(IllegalStateException("Không thể xóa khoa đang có môn học")))
                } else {
                    db.collection(FACULTIES).document(facultyId).delete()
                        .addOnSuccessListener { callback(Result.success(Unit)) }
                        .addOnFailureListener { callback(Result.failure(it)) }
                }
            }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun saveSubject(subject: Subject, callback: (Result<Unit>) -> Unit) {
        val existingId = subject.subjectId.ifBlank { subject.subjectCode }.trim().uppercase()
        val subjectName = subject.subjectName.trim()
        val weightTotal = subject.processWeight + subject.midtermWeight + subject.finalWeight
        if (subjectName.isBlank() || subject.facultyId.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Môn học phải có tên và khoa")))
            return
        }
        if (subject.credits <= 0 || weightTotal != 100) {
            callback(Result.failure(IllegalArgumentException("Số tín chỉ phải lớn hơn 0 và tổng trọng số phải bằng 100%")))
            return
        }
        db.collection(SUBJECTS).whereEqualTo("facultyId", subject.facultyId).get()
            .addOnSuccessListener { snapshot ->
                val normalizedName = normalizeSubjectName(subjectName)
                val duplicated = snapshot.documents.any { document ->
                    document.id != existingId &&
                        normalizeSubjectName(document.getString("subjectName").orEmpty()) == normalizedName
                }
                if (duplicated) {
                    callback(Result.failure(IllegalArgumentException("Tên môn '$subjectName' đã tồn tại trong khoa này")))
                } else if (existingId.isNotBlank()) {
                    persistSubject(subject, existingId, subjectName, callback)
                } else {
                    persistSubjectWithGeneratedCode(subject, subjectName, 0, callback)
                }
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    private fun persistSubjectWithGeneratedCode(
        subject: Subject,
        subjectName: String,
        attempt: Int,
        callback: (Result<Unit>) -> Unit
    ) {
        if (attempt >= 8) {
            callback(Result.failure(IllegalStateException("Không thể sinh mã môn không trùng, vui lòng thử lại")))
            return
        }
        val generatedCode = generateSubjectCode(subjectName)
        db.collection(SUBJECTS).document(generatedCode).get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    persistSubjectWithGeneratedCode(subject, subjectName, attempt + 1, callback)
                } else {
                    persistSubject(subject, generatedCode, subjectName, callback)
                }
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    private fun persistSubject(
        subject: Subject,
        subjectCode: String,
        subjectName: String,
        callback: (Result<Unit>) -> Unit
    ) {
        db.collection(SUBJECTS).document(subjectCode).set(
            subject.copy(
                subjectId = subjectCode,
                subjectCode = subjectCode,
                subjectName = subjectName
            ),
            SetOptions.merge()
        ).addOnSuccessListener { callback(Result.success(Unit)) }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    private fun generateSubjectCode(subjectName: String): String {
        val asciiName = Normalizer.normalize(subjectName.trim(), Normalizer.Form.NFD)
            .replace("đ", "d", ignoreCase = true)
            .replace(Regex("\\p{M}+"), "")
            .uppercase(Locale.ROOT)
        val words = asciiName.split(Regex("[^A-Z0-9]+"))
            .filter(String::isNotBlank)
        val initials = words.joinToString("") { it.take(1) }
        val prefix = when {
            initials.length >= 2 -> initials.take(5)
            words.isNotEmpty() -> words.first().take(5)
            else -> "MON"
        }
        return "$prefix-${100 + random.nextInt(900)}"
    }

    private fun normalizeSubjectName(subjectName: String): String =
        Normalizer.normalize(subjectName.trim(), Normalizer.Form.NFD)
            .replace("đ", "d", ignoreCase = true)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("\\s+"), " ")
            .lowercase(Locale.ROOT)

    fun deleteSubject(subjectId: String, callback: (Result<Unit>) -> Unit) {
        db.collection(CLASSES).whereEqualTo("subjectId", subjectId).limit(1).get()
            .addOnSuccessListener { classes ->
                if (!classes.isEmpty) {
                    callback(Result.failure(IllegalStateException("Không thể xóa môn đang có lớp học phần")))
                } else {
                    db.collection(SUBJECTS).document(subjectId).delete()
                        .addOnSuccessListener { callback(Result.success(Unit)) }
                        .addOnFailureListener { callback(Result.failure(it)) }
                }
            }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun createClass(schoolClass: SchoolClass, callback: (Result<Unit>) -> Unit) {
        val id = schoolClass.classCode.trim().uppercase()
        if (id.isBlank() || schoolClass.subjectId.isBlank() || schoolClass.dayOfWeek.isBlank() ||
            schoolClass.studyPeriod.isBlank() || schoolClass.room.isBlank()
        ) {
            callback(Result.failure(IllegalArgumentException("Lớp học phần phải có môn, thứ/ca học và phòng học")))
            return
        }
        if (schoolClass.startWeek !in 1..53 || schoolClass.endWeek !in 1..53 ||
            schoolClass.startWeek > schoolClass.endWeek
        ) {
            callback(Result.failure(IllegalArgumentException("Tuần học phải từ 1 đến 53 và tuần bắt đầu không được sau tuần kết thúc")))
            return
        }
        val reference = db.collection(CLASSES).document(id)
        val classTask = reference.get()
        val scheduleTask = db.collection(CLASSES).get()
        Tasks.whenAllComplete(classTask, scheduleTask).addOnSuccessListener {
            val document = classTask.result
            if (document.exists()) {
                callback(Result.failure(IllegalArgumentException("Mã lớp $id đã tồn tại")))
            } else if (scheduleTask.result.documents.any { existing ->
                    existing.collidesWith(schoolClass) &&
                        existing.getString("room")?.trim()?.equals(schoolClass.room.trim(), true) == true
                }) {
                callback(Result.failure(IllegalArgumentException("Phòng ${schoolClass.room} đã có lớp vào ${schoolClass.dayOfWeek} ${schoolClass.studyPeriod}")))
            } else {
                schoolClass.classId = id
                schoolClass.classCode = id
                schoolClass.createdAt = System.currentTimeMillis()
                reference.set(schoolClass)
                    .addOnSuccessListener {
                        AppSession.selectedClassId = id
                        callback(Result.success(Unit))
                    }
                    .addOnFailureListener { callback(Result.failure(it)) }
            }
        }.addOnFailureListener { callback(Result.failure(it)) }
    }

    /** Cùng thứ, ca học giao nhau và các tuần học giao nhau (chưa xét phòng/giảng viên). */
    private fun DocumentSnapshot.collidesWith(target: SchoolClass): Boolean =
        AcademicCalculator.sameDay(getString("dayOfWeek").orEmpty(), target.dayOfWeek) &&
            AcademicCalculator.studyPeriodsOverlap(getString("studyPeriod").orEmpty(), target.studyPeriod) &&
            AcademicCalculator.weekRangesOverlap(
                (getLong("startWeek") ?: 1L).toInt(),
                (getLong("endWeek") ?: ScheduleOptions.DEFAULT_MAX_WEEK.toLong()).toInt(),
                target.startWeek,
                target.endWeek
            )

    fun loadClass(classId: String, callback: (Result<SchoolClass>) -> Unit) {
        if (classId.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Chưa chọn lớp")))
            return
        }
        db.collection(CLASSES).document(classId).get()
            .addOnSuccessListener { document ->
                val schoolClass = document.toObject(SchoolClass::class.java)
                if (schoolClass == null) {
                    callback(Result.failure(IllegalStateException("Không tìm thấy lớp $classId")))
                } else {
                    schoolClass.classId = document.id
                    callback(Result.success(schoolClass))
                }
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun updateClass(schoolClass: SchoolClass, callback: (Result<Unit>) -> Unit) {
        val id = schoolClass.classId.ifBlank { schoolClass.classCode }.trim().uppercase()
        if (id.isBlank() || schoolClass.className.isBlank() || schoolClass.department.isBlank() ||
            schoolClass.dayOfWeek.isBlank() || schoolClass.studyPeriod.isBlank() || schoolClass.room.isBlank()
        ) {
            callback(Result.failure(IllegalArgumentException("Lớp phải có mã, tên, khoa/bộ môn và lịch học")))
            return
        }
        if (schoolClass.startWeek !in 1..53 || schoolClass.endWeek !in 1..53 ||
            schoolClass.startWeek > schoolClass.endWeek
        ) {
            callback(Result.failure(IllegalArgumentException("Tuần học phải từ 1 đến 53 và tuần bắt đầu không được sau tuần kết thúc")))
            return
        }
        db.collection(CLASSES).document(id).get()
            .addOnSuccessListener { document ->
                if (!document.exists()) {
                    callback(Result.failure(IllegalStateException("Không tìm thấy lớp $id")))
                    return@addOnSuccessListener
                }
                val assignmentsTask = db.collection(ASSIGNMENTS).whereEqualTo("classId", id).get()
                val classesTask = db.collection(CLASSES).get()
                Tasks.whenAllComplete(assignmentsTask, classesTask).addOnSuccessListener { completed ->
                    val failed = completed.firstOrNull { !it.isSuccessful }
                    if (failed != null) {
                        callback(Result.failure(failed.exception ?: IllegalStateException("Không kiểm tra được lịch học")))
                        return@addOnSuccessListener
                    }
                    val teacherUid = document.getString("teacherUid").orEmpty()
                    fun overlaps(existing: DocumentSnapshot): Boolean =
                        existing.id != id && existing.collidesWith(schoolClass)
                    val roomConflict = classesTask.result.documents.any { existing ->
                        overlaps(existing) &&
                            existing.getString("room")?.trim()?.equals(schoolClass.room.trim(), true) == true
                    }
                    val teacherConflict = teacherUid.isNotBlank() && classesTask.result.documents.any { existing ->
                        overlaps(existing) && existing.getString("teacherUid") == teacherUid
                    }
                    if (roomConflict || teacherConflict) {
                        val reason = if (roomConflict) "Phòng ${schoolClass.room}" else "Giảng viên"
                        callback(Result.failure(IllegalArgumentException(
                            "$reason đã có lịch trùng từ tuần ${schoolClass.startWeek} đến ${schoolClass.endWeek}"
                        )))
                        return@addOnSuccessListener
                    }
                    val batch = db.batch()
                    batch.update(
                        db.collection(CLASSES).document(id),
                        mapOf(
                            "className" to schoolClass.className.trim(),
                            "cohort" to schoolClass.cohort.trim(),
                            "semester" to schoolClass.semester.trim(),
                            "academicYear" to schoolClass.academicYear.trim(),
                            "facultyId" to schoolClass.facultyId,
                            "subjectId" to schoolClass.subjectId,
                            "subjectName" to schoolClass.subjectName,
                            "dayOfWeek" to schoolClass.dayOfWeek,
                            "studyPeriod" to schoolClass.studyPeriod,
                            "room" to schoolClass.room,
                            "startWeek" to schoolClass.startWeek,
                            "endWeek" to schoolClass.endWeek,
                            "department" to schoolClass.department.trim(),
                            "status" to schoolClass.status
                        )
                    )
                    assignmentsTask.result.documents.forEach { assignment ->
                        batch.update(
                            assignment.reference,
                            mapOf(
                                "classCode" to id,
                                "semester" to schoolClass.semester.trim()
                            )
                        )
                    }
                    batch.commit()
                        .addOnSuccessListener { callback(Result.success(Unit)) }
                        .addOnFailureListener { callback(Result.failure(it)) }
                }.addOnFailureListener { callback(Result.failure(it)) }
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun deleteClass(classId: String, callback: (Result<Unit>) -> Unit) {
        if (classId.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Chưa chọn lớp")))
            return
        }
        val studentsTask = db.collection(STUDENTS).get()
        val assignmentsTask = db.collection(ASSIGNMENTS).whereEqualTo("classId", classId).get()
        val gradesTask = db.collection(GRADES).get()
        Tasks.whenAllComplete(studentsTask, assignmentsTask, gradesTask)
            .addOnSuccessListener { completed ->
                val failed = completed.firstOrNull { !it.isSuccessful }
                if (failed != null) {
                    callback(Result.failure(failed.exception ?: IllegalStateException("Không tải được dữ liệu lớp")))
                    return@addOnSuccessListener
                }

                val studentDocuments = studentsTask.result.documents.mapNotNull { document ->
                    document.toObject(Student::class.java)
                        ?.takeIf { it.isEnrolledIn(classId) }
                        ?.let { document to it }
                }
                val assignmentDocuments = assignmentsTask.result.documents
                val assignmentIds = assignmentDocuments.map { it.id }.toSet()
                val gradeDocuments = gradesTask.result.documents.filter { document ->
                    document.getString("assignmentId") in assignmentIds
                }
                val operations = mutableListOf<(WriteBatch) -> Unit>()
                gradeDocuments.forEach { document ->
                    operations += { batch -> batch.delete(document.reference) }
                }
                assignmentDocuments.forEach { document ->
                    operations += { batch -> batch.delete(document.reference) }
                }
                // Xóa lớp chỉ gỡ sinh viên khỏi lớp này; hồ sơ và tài khoản sinh viên được giữ lại.
                studentDocuments.forEach { (document, student) ->
                    val remainingClassIds = student.enrolledClassIds().filterNot { it == classId }
                    val primaryClassId = student.classId
                        .takeIf { it.isNotBlank() && it != classId }
                        ?: remainingClassIds.firstOrNull().orEmpty()
                    operations += { batch ->
                        batch.update(
                            document.reference,
                            mapOf(
                                "classId" to primaryClassId,
                                "classIds" to remainingClassIds
                            )
                        )
                    }
                }
                operations += { batch -> batch.delete(db.collection(CLASSES).document(classId)) }
                commitOperationsInBatches(operations) { commitResult ->
                    commitResult.onSuccess { refreshStudentTeacherAccess(callback) }
                        .onFailure { callback(Result.failure(it)) }
                }
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    private fun commitOperationsInBatches(
        operations: List<(WriteBatch) -> Unit>,
        callback: (Result<Unit>) -> Unit
    ) {
        val chunks = operations.chunked(450)

        fun commitChunk(index: Int) {
            if (index >= chunks.size) {
                callback(Result.success(Unit))
                return
            }
            val batch = db.batch()
            chunks[index].forEach { operation -> operation(batch) }
            batch.commit()
                .addOnSuccessListener { commitChunk(index + 1) }
                .addOnFailureListener { callback(Result.failure(it)) }
        }

        commitChunk(0)
    }

    /**
     * Rebuilds the denormalized teacher access list on every student from their current classes.
     * This keeps Firestore rules strict even after assigning/reassigning a teacher or deleting a class.
     */
    private fun refreshStudentTeacherAccess(callback: (Result<Unit>) -> Unit) {
        val classesTask = db.collection(CLASSES).get()
        val studentsTask = db.collection(STUDENTS).get()
        Tasks.whenAllComplete(classesTask, studentsTask).addOnSuccessListener { completed ->
            val failed = completed.firstOrNull { !it.isSuccessful }
            if (failed != null) {
                callback(Result.failure(failed.exception ?: IllegalStateException("Không đồng bộ được quyền giảng viên")))
                return@addOnSuccessListener
            }
            val teacherByClass = classesTask.result.documents.associate { document ->
                document.id to document.getString("teacherUid").orEmpty()
            }
            val operations = studentsTask.result.documents.mapNotNull { document ->
                val student = document.toObject(Student::class.java) ?: return@mapNotNull null
                val teacherUids = student.enrolledClassIds()
                    .mapNotNull { classId -> teacherByClass[classId]?.takeIf(String::isNotBlank) }
                    .distinct()
                if (student.teacherUids == teacherUids) null
                else ({ batch: WriteBatch ->
                    batch.update(document.reference, "teacherUids", teacherUids)
                    Unit
                })
            }
            commitOperationsInBatches(operations, callback)
        }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun observeClasses(
        onChange: (List<SchoolClass>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration = db.collection(CLASSES).addSnapshotListener { snapshot, error ->
        if (error != null) {
            onError(error)
            return@addSnapshotListener
        }
        onChange(snapshot?.documents.orEmpty().mapNotNull { document ->
            document.toObject(SchoolClass::class.java)?.apply { classId = document.id }
        })
    }

    fun loadFaculties(callback: (Result<List<Faculty>>) -> Unit) {
        db.collection(FACULTIES).get().addOnSuccessListener { snapshot ->
            callback(Result.success(snapshot.documents.mapNotNull { document ->
                document.toObject(Faculty::class.java)?.apply { facultyId = document.id }
            }.sortedBy { it.facultyName }))
        }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun observeSubjects(
        onChange: (List<Subject>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration = db.collection(SUBJECTS).addSnapshotListener { snapshot, error ->
        if (error != null) {
            onError(error)
            return@addSnapshotListener
        }
        onChange(snapshot?.documents.orEmpty().mapNotNull { document ->
            document.toObject(Subject::class.java)?.apply { subjectId = document.id }
        }.sortedBy { it.subjectCode })
    }

    fun loadSubject(subjectId: String, callback: (Result<Subject>) -> Unit) {
        if (subjectId.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Chưa chọn môn học")))
            return
        }
        db.collection(SUBJECTS).document(subjectId).get()
            .addOnSuccessListener { document ->
                val subject = document.toObject(Subject::class.java)
                if (subject == null) callback(Result.failure(IllegalStateException("Không tìm thấy môn học")))
                else callback(Result.success(subject.apply { this.subjectId = document.id }))
            }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun addStudent(student: Student, callback: (Result<Unit>) -> Unit) {
        val id = student.studentCode.trim().uppercase()
        if (id.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Mã sinh viên không được để trống")))
            return
        }
        StudentDataValidator.validateBirthDate(student.dateOfBirth)?.let { message ->
            callback(Result.failure(IllegalArgumentException(message)))
            return
        }
        val normalizedGender = StudentDataValidator.normalizeGender(student.gender)
        if (normalizedGender == null) {
            callback(Result.failure(IllegalArgumentException("Giới tính chỉ được chọn Nam, Nữ hoặc Khác")))
            return
        }
        student.gender = normalizedGender
        val reference = db.collection(STUDENTS).document(id)
        reference.get().addOnSuccessListener { document ->
            if (document.exists()) {
                val existingStudent = document.toObject(Student::class.java)
                if (existingStudent == null) {
                    callback(Result.failure(IllegalStateException("Không đọc được sinh viên $id")))
                    return@addOnSuccessListener
                }
                if (student.classId.isBlank()) {
                    callback(Result.failure(IllegalArgumentException("Mã sinh viên $id đã tồn tại trong hệ thống")))
                    return@addOnSuccessListener
                }
                if (existingStudent.isEnrolledIn(student.classId)) {
                    callback(Result.failure(IllegalArgumentException("Sinh viên $id đã có trong lớp ${student.classId}")))
                    return@addOnSuccessListener
                }
                val classIds = (existingStudent.enrolledClassIds() + student.classId).distinct()
                reference.update(
                    mapOf(
                        "classId" to existingStudent.classId.ifBlank { student.classId },
                        "classIds" to classIds,
                        "teacherUids" to (existingStudent.teacherUids + student.teacherUids).distinct()
                    )
                ).addOnSuccessListener { refreshStudentTeacherAccess(callback) }
                    .addOnFailureListener { callback(Result.failure(it)) }
            } else {
                student.studentId = id
                student.studentCode = id
                // Sinh viên có thể được tạo trước (chỉ thuộc Khoa) rồi mới thêm vào lớp học phần.
                student.classIds = listOf(student.classId).filter(String::isNotBlank)
                student.createdAt = System.currentTimeMillis()
                provisionStudentAccount(student) { provisionResult ->
                    provisionResult.onSuccess { provisionedStudent ->
                        reference.set(provisionedStudent)
                            .addOnSuccessListener { refreshStudentTeacherAccess(callback) }
                            .addOnFailureListener { callback(Result.failure(it)) }
                    }.onFailure { callback(Result.failure(it)) }
                }
            }
        }.addOnFailureListener { callback(Result.failure(it)) }
    }

    private fun provisionStudentAccount(
        student: Student,
        attempt: Int = 0,
        batchId: String = "BATCH_${System.currentTimeMillis()}",
        callback: (Result<Student>) -> Unit
    ) {
        if (attempt >= 5) {
            callback(Result.failure(IllegalStateException("Không thể sinh email không trùng cho sinh viên ${student.studentCode}")))
            return
        }
        val email = generateStudentEmail(student.fullName)
        val password = (10000000 + random.nextInt(90000000)).toString()
        val context = auth.app.applicationContext
        val secondaryApp = FirebaseApp.getApps(context).firstOrNull { it.name == PROVISIONING_APP }
            ?: FirebaseApp.initializeApp(context, auth.app.options, PROVISIONING_APP)
        val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
        secondaryAuth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid.orEmpty()
                if (uid.isBlank()) {
                    secondaryAuth.signOut()
                    callback(Result.failure(IllegalStateException("Không nhận được mã tài khoản sinh viên")))
                    return@addOnSuccessListener
                }
                val profile = UserProfile(
                    uid = uid,
                    fullName = student.fullName,
                    email = email,
                    role = Roles.STUDENT,
                    status = AccountStatus.APPROVED,
                    studentId = student.studentId,
                    facultyId = student.facultyId,
                    department = student.major,
                    createdAt = System.currentTimeMillis()
                )
                val allocation = mapOf(
                    "accountId" to uid,
                    "studentId" to student.studentId,
                    "studentName" to student.fullName,
                    "classId" to student.classId,
                    "batchId" to batchId,
                    "email" to email,
                    "initialPassword" to password,
                    "createdAt" to System.currentTimeMillis()
                )
                val batch = db.batch()
                batch.set(db.collection(USERS).document(uid), profile)
                batch.set(db.collection(PROVISIONED_ACCOUNTS).document(uid), allocation)
                batch.commit().addOnSuccessListener {
                    secondaryAuth.signOut()
                    callback(Result.success(student.copy(email = email, accountUid = uid)))
                }.addOnFailureListener { error ->
                    result.user?.delete()?.addOnCompleteListener {
                        secondaryAuth.signOut()
                        callback(Result.failure(error))
                    }
                }
            }
            .addOnFailureListener { error ->
                secondaryAuth.signOut()
                if (error.message.orEmpty().contains("email", ignoreCase = true) &&
                    error.message.orEmpty().contains("already", ignoreCase = true)
                ) {
                    provisionStudentAccount(student, attempt + 1, batchId, callback)
                } else {
                    callback(Result.failure(error))
                }
            }
    }

    private fun generateStudentEmail(fullName: String): String {
        val ascii = Normalizer.normalize(fullName.trim(), Normalizer.Form.NFD)
            .replace("đ", "d", ignoreCase = true)
            .replace(Regex("\\p{M}+"), "")
            .lowercase(Locale.ROOT)
        val parts = ascii.split(Regex("[^a-z0-9]+"))
            .filter { it.isNotBlank() }
        val stem = when {
            parts.size >= 2 -> parts.last() + parts.first()
            parts.isNotEmpty() -> parts.first()
            else -> "sinhvien"
        }
        return "$stem${1000 + random.nextInt(9000)}@gmail.com"
    }

    fun updateStudent(student: Student, callback: (Result<Unit>) -> Unit) {
        val id = student.studentId.ifBlank { student.studentCode }.trim().uppercase()
        if (id.isBlank() || student.fullName.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Sinh viên phải có mã và họ tên")))
            return
        }
        StudentDataValidator.validateBirthDate(student.dateOfBirth)?.let { message ->
            callback(Result.failure(IllegalArgumentException(message)))
            return
        }
        val normalizedGender = StudentDataValidator.normalizeGender(student.gender)
        if (normalizedGender == null) {
            callback(Result.failure(IllegalArgumentException("Giới tính chỉ được chọn Nam, Nữ hoặc Khác")))
            return
        }
        db.collection(STUDENTS).document(id).get()
            .addOnSuccessListener { document ->
                if (!document.exists()) {
                    callback(Result.failure(IllegalStateException("Không tìm thấy sinh viên $id")))
                    return@addOnSuccessListener
                }
                db.collection(STUDENTS).document(id).update(
                    mapOf(
                        "fullName" to student.fullName.trim(),
                        "dateOfBirth" to student.dateOfBirth.trim(),
                        "gender" to normalizedGender,
                        "email" to student.email.trim(),
                        "phone" to student.phone.trim(),
                        "address" to student.address.trim(),
                        "facultyId" to student.facultyId,
                        "major" to student.major,
                        "status" to student.status
                    )
                ).addOnSuccessListener { callback(Result.success(Unit)) }
                    .addOnFailureListener { callback(Result.failure(it)) }
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    /**
     * Gỡ sinh viên khỏi MỘT lớp học phần. Hồ sơ sinh viên, tài khoản và các lớp khác được giữ nguyên;
     * chỉ xóa điểm của sinh viên trong lớp bị gỡ.
     */
    fun removeStudentFromClass(
        studentId: String,
        classId: String,
        callback: (Result<Unit>) -> Unit
    ) {
        if (studentId.isBlank() || classId.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Thiếu sinh viên hoặc lớp")))
            return
        }
        val studentRef = db.collection(STUDENTS).document(studentId)
        val studentTask = studentRef.get()
        val assignmentsTask = db.collection(ASSIGNMENTS).whereEqualTo("classId", classId).get()
        Tasks.whenAllComplete(studentTask, assignmentsTask).addOnSuccessListener { completed ->
            val failed = completed.firstOrNull { !it.isSuccessful }
            if (failed != null) {
                callback(Result.failure(failed.exception ?: IllegalStateException("Không tải được dữ liệu")))
                return@addOnSuccessListener
            }
            val student = studentTask.result.toObject(Student::class.java)
            if (student == null) {
                callback(Result.failure(IllegalStateException("Không tìm thấy sinh viên")))
                return@addOnSuccessListener
            }
            if (!student.isEnrolledIn(classId)) {
                callback(Result.failure(IllegalStateException("Sinh viên không thuộc lớp này")))
                return@addOnSuccessListener
            }
            val remaining = student.enrolledClassIds().filterNot { it == classId }
            val primaryClassId = student.classId
                .takeIf { it.isNotBlank() && it != classId }
                ?: remaining.firstOrNull().orEmpty()
            val batch = db.batch()
            batch.update(studentRef, mapOf("classId" to primaryClassId, "classIds" to remaining))
            assignmentsTask.result.documents.forEach { assignment ->
                batch.delete(db.collection(GRADES).document("${assignment.id}_$studentId"))
            }
            batch.commit().addOnSuccessListener {
                refreshStudentTeacherAccess(callback)
            }.addOnFailureListener { callback(Result.failure(it)) }
        }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun deleteStudent(studentId: String, callback: (Result<Unit>) -> Unit) {
        if (studentId.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Chưa chọn sinh viên")))
            return
        }
        val studentRef = db.collection(STUDENTS).document(studentId)
        studentRef.get().addOnSuccessListener { document ->
            val student = document.toObject(Student::class.java)
            if (student == null) {
                callback(Result.failure(IllegalStateException("Không tìm thấy sinh viên")))
                return@addOnSuccessListener
            }
            db.collection(GRADES).whereEqualTo("studentId", studentId).limit(1).get()
                .addOnSuccessListener { grades ->
                if (!grades.isEmpty) {
                    callback(Result.failure(IllegalStateException("Không thể xóa sinh viên đã có điểm")))
                } else {
                    val batch = db.batch()
                    batch.delete(studentRef)
                    if (student.accountUid.isNotBlank()) {
                        batch.delete(db.collection(USERS).document(student.accountUid))
                        batch.delete(db.collection(PROVISIONED_ACCOUNTS).document(student.accountUid))
                    }
                    batch.commit()
                        .addOnSuccessListener { callback(Result.success(Unit)) }
                        .addOnFailureListener { callback(Result.failure(it)) }
                }
                }.addOnFailureListener { callback(Result.failure(it)) }
        }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun importStudents(students: List<Student>, callback: (Result<Int>) -> Unit) {
        if (students.isEmpty()) {
            callback(Result.failure(IllegalArgumentException("File không có sinh viên hợp lệ")))
            return
        }
        if (students.size > 400) {
            callback(Result.failure(IllegalArgumentException("Mỗi lần chỉ nhập tối đa 400 sinh viên")))
            return
        }
        val normalized = students.map { student ->
            student.copy(
                studentId = student.studentCode.trim().uppercase(),
                studentCode = student.studentCode.trim().uppercase(),
                fullName = student.fullName.trim(),
                classIds = listOf(student.classId),
                createdAt = System.currentTimeMillis()
            )
        }
        val invalid = normalized.firstOrNull {
            it.studentCode.isBlank() || it.fullName.isBlank() || it.classId.isBlank()
        }
        if (invalid != null) {
            callback(Result.failure(IllegalArgumentException("Mỗi dòng phải có mã, họ tên và lớp")))
            return
        }
        normalized.forEach { student ->
            StudentDataValidator.validateBirthDate(student.dateOfBirth)?.let { message ->
                callback(Result.failure(IllegalArgumentException("${student.studentCode}: $message")))
                return
            }
            val gender = StudentDataValidator.normalizeGender(student.gender)
            if (gender == null) {
                callback(Result.failure(IllegalArgumentException("${student.studentCode}: giới tính không hợp lệ")))
                return
            }
            student.gender = gender
        }
        val duplicatedCode = normalized.groupingBy { it.studentCode }.eachCount()
            .entries.firstOrNull { it.value > 1 }?.key
        if (duplicatedCode != null) {
            callback(Result.failure(IllegalArgumentException("Mã $duplicatedCode bị trùng trong file")))
            return
        }

        val references = normalized.map { db.collection(STUDENTS).document(it.studentId) }
        val checks = references.map { it.get() }
        Tasks.whenAllComplete(checks).addOnSuccessListener { completed ->
            val failed = completed.firstOrNull { !it.isSuccessful }
            if (failed != null) {
                callback(Result.failure(failed.exception ?: IllegalStateException("Không thể kiểm tra dữ liệu")))
                return@addOnSuccessListener
            }
            val documents = checks.map { it.result }
            val newStudents = normalized.filterIndexed { index, _ -> !documents[index].exists() }
            val batch = db.batch()
            normalized.forEachIndexed { index, student ->
                val document = documents[index]
                if (document.exists()) {
                    val existingStudent = document.toObject(Student::class.java)
                    if (existingStudent == null) {
                        callback(Result.failure(IllegalStateException("Không đọc được sinh viên ${document.id}")))
                        return@addOnSuccessListener
                    }
                    if (existingStudent.isEnrolledIn(student.classId)) {
                        callback(Result.failure(IllegalArgumentException("Sinh viên ${document.id} đã có trong lớp ${student.classId}")))
                        return@addOnSuccessListener
                    }
                    batch.update(
                        references[index],
                        mapOf(
                            "classId" to existingStudent.classId.ifBlank { student.classId },
                            "classIds" to (existingStudent.enrolledClassIds() + student.classId).distinct(),
                            "teacherUids" to (existingStudent.teacherUids + student.teacherUids).distinct()
                        )
                    )
                } else {
                    batch.set(references[index], student)
                }
            }
            batch.commit()
                .addOnSuccessListener {
                    provisionImportedStudents(
                        newStudents,
                        batchId = "BATCH_${System.currentTimeMillis()}",
                        callback = { provisionResult ->
                        provisionResult.onSuccess {
                            refreshStudentTeacherAccess { refreshResult ->
                                refreshResult.onSuccess { callback(Result.success(normalized.size)) }
                                    .onFailure { callback(Result.failure(it)) }
                            }
                        }
                            .onFailure { callback(Result.failure(it)) }
                        }
                    )
                }
                .addOnFailureListener { callback(Result.failure(it)) }
        }.addOnFailureListener { callback(Result.failure(it)) }
    }

    private fun provisionImportedStudents(
        students: List<Student>,
        index: Int = 0,
        batchId: String,
        callback: (Result<Unit>) -> Unit
    ) {
        if (index >= students.size) {
            callback(Result.success(Unit))
            return
        }
        provisionStudentAccount(students[index], batchId = batchId) { result ->
            result.onSuccess { provisioned ->
                db.collection(STUDENTS).document(provisioned.studentId).update(
                    mapOf("email" to provisioned.email, "accountUid" to provisioned.accountUid)
                ).addOnSuccessListener {
                    provisionImportedStudents(students, index + 1, batchId, callback)
                }.addOnFailureListener { callback(Result.failure(it)) }
            }.onFailure { callback(Result.failure(it)) }
        }
    }

    /** Đưa sinh viên đã có hồ sơ vào thêm một lớp học phần (không tạo tài khoản mới). */
    fun enrollExistingStudents(
        classId: String,
        studentIds: List<String>,
        callback: (Result<Int>) -> Unit
    ) {
        if (classId.isBlank() || studentIds.isEmpty()) {
            callback(Result.failure(IllegalArgumentException("Hãy chọn lớp và ít nhất một sinh viên")))
            return
        }
        if (studentIds.size > 400) {
            callback(Result.failure(IllegalArgumentException("Mỗi lần chỉ thêm tối đa 400 sinh viên")))
            return
        }
        val references = studentIds.map { db.collection(STUDENTS).document(it) }
        val lookups = references.map { it.get() }
        Tasks.whenAllComplete(lookups).addOnSuccessListener { completed ->
            val failed = completed.firstOrNull { !it.isSuccessful }
            if (failed != null) {
                callback(Result.failure(failed.exception ?: IllegalStateException("Không đọc được sinh viên")))
                return@addOnSuccessListener
            }
            val batch = db.batch()
            var added = 0
            lookups.forEachIndexed { index, task ->
                val student = task.result.toObject(Student::class.java) ?: return@forEachIndexed
                if (student.isEnrolledIn(classId)) return@forEachIndexed
                batch.update(
                    references[index],
                    mapOf(
                        "classId" to student.classId.ifBlank { classId },
                        "classIds" to (student.enrolledClassIds() + classId).distinct()
                    )
                )
                added++
            }
            if (added == 0) {
                callback(Result.failure(IllegalArgumentException("Các sinh viên đã chọn đều đã có trong lớp")))
                return@addOnSuccessListener
            }
            batch.commit().addOnSuccessListener {
                refreshStudentTeacherAccess { refreshResult ->
                    refreshResult.onSuccess { callback(Result.success(added)) }
                        .onFailure { callback(Result.failure(it)) }
                }
            }.addOnFailureListener { callback(Result.failure(it)) }
        }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun observeStudents(
        classId: String?,
        onChange: (List<Student>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration {
        val collection = db.collection(STUDENTS)
        val query = if (AppSession.currentUser?.role == Roles.TEACHER) {
            collection.whereArrayContains("teacherUids", auth.currentUser?.uid.orEmpty())
        } else {
            collection
        }
        return query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                onError(error)
                return@addSnapshotListener
            }
            val students = snapshot?.documents.orEmpty().mapNotNull { document ->
                document.toObject(Student::class.java)?.apply { studentId = document.id }
            }
            onChange(
                if (classId.isNullOrBlank()) students
                else students.filter { it.isEnrolledIn(classId) }
            )
        }
    }

    fun loadStudent(studentId: String, callback: (Result<Student>) -> Unit) {
        if (studentId.isBlank()) {
            callback(Result.failure(IllegalStateException("Chưa chọn sinh viên")))
            return
        }
        db.collection(STUDENTS).document(studentId).get()
            .addOnSuccessListener { document ->
                val student = document.toObject(Student::class.java)
                if (student == null) callback(Result.failure(IllegalStateException("Không tìm thấy sinh viên")))
                else {
                    student.studentId = document.id
                    callback(Result.success(student))
                }
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    /**
     * Phân công (hoặc đổi) giảng viên cho lớp đang chọn. Môn học lấy từ chính lớp học phần,
     * tuyệt đối không ghi đè dữ liệu môn (số tín chỉ, trọng số điểm).
     */
    fun createAssignment(
        teacherUid: String,
        callback: (Result<TeachingAssignment>) -> Unit
    ) {
        val classId = AppSession.selectedClassId
        if (classId.isNullOrBlank()) {
            callback(Result.failure(IllegalStateException("Hãy tạo hoặc chọn lớp trước")))
            return
        }
        if (teacherUid.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Hãy chọn một giảng viên đã được duyệt")))
            return
        }
        db.collection(USERS).document(teacherUid).get()
            .addOnSuccessListener teacherLookup@{ teacherDocument ->
                val teacher = teacherDocument.toObject(UserProfile::class.java)
                if (teacher == null || teacher.role != Roles.TEACHER || teacher.status != AccountStatus.APPROVED) {
                    callback(Result.failure(IllegalStateException("Giảng viên chưa được duyệt hoặc không tồn tại")))
                    return@teacherLookup
                }
                db.collection(CLASSES).document(classId).get().addOnSuccessListener classLookup@{ classDoc ->
                    val schoolClass = classDoc.toObject(SchoolClass::class.java)
                    if (schoolClass == null || schoolClass.subjectId.isBlank()) {
                        callback(Result.failure(IllegalStateException("Không tìm thấy lớp hoặc môn học của lớp $classId")))
                        return@classLookup
                    }
                    val assignmentRef = db.collection(ASSIGNMENTS)
                        .document("${classId}_${schoolClass.subjectId}")
                    val assignment = TeachingAssignment(
                        assignmentId = assignmentRef.id,
                        teacherUid = teacherUid,
                        teacherName = teacher.fullName,
                        classId = classId,
                        classCode = schoolClass.classCode,
                        subjectId = schoolClass.subjectId,
                        subjectName = schoolClass.subjectName,
                        semester = schoolClass.semester,
                        academicYear = schoolClass.academicYear
                            .ifBlank { ScheduleOptions.academicYearOf(schoolClass.semester) },
                        createdAt = System.currentTimeMillis()
                    )
                    db.collection(CLASSES).whereEqualTo("teacherUid", teacherUid).get()
                        .addOnSuccessListener { teacherClasses ->
                            val conflict = teacherClasses.documents.any { existing ->
                                existing.id != classId && existing.collidesWith(schoolClass)
                            }
                            if (conflict) {
                                callback(Result.failure(IllegalArgumentException(
                                    "Giảng viên đã có lịch dạy trùng vào ${schoolClass.dayOfWeek} ${schoolClass.studyPeriod}"
                                )))
                                return@addOnSuccessListener
                            }
                            val batch = db.batch()
                            batch.set(assignmentRef, assignment)
                            batch.update(
                                db.collection(CLASSES).document(classId),
                                mapOf(
                                    "teacherUid" to teacherUid,
                                    "teacherName" to teacher.fullName
                                )
                            )
                            batch.commit()
                                .addOnSuccessListener {
                                    AppSession.selectedAssignmentId = assignment.assignmentId
                                    refreshStudentTeacherAccess { refreshResult ->
                                        refreshResult.onSuccess { callback(Result.success(assignment)) }
                                            .onFailure { callback(Result.failure(it)) }
                                    }
                                }
                                .addOnFailureListener { callback(Result.failure(it)) }
                        }.addOnFailureListener { callback(Result.failure(it)) }
                }.addOnFailureListener { callback(Result.failure(it)) }
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun observeTeacherAssignments(
        onChange: (List<TeachingAssignment>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration {
        val uid = auth.currentUser?.uid.orEmpty()
        return db.collection(ASSIGNMENTS)
            .whereEqualTo("teacherUid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }
                val assignments = snapshot?.documents.orEmpty().mapNotNull { document ->
                    document.toObject(TeachingAssignment::class.java)?.apply {
                        assignmentId = document.id
                    }
                }.sortedWith(compareBy<TeachingAssignment> { it.classCode }.thenBy { it.subjectName })
                onChange(assignments)
            }
    }

    fun observeAllAssignments(
        onChange: (List<TeachingAssignment>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration = db.collection(ASSIGNMENTS).addSnapshotListener { snapshot, error ->
        if (error != null) {
            onError(error)
            return@addSnapshotListener
        }
        onChange(snapshot?.documents.orEmpty().mapNotNull { document ->
            document.toObject(TeachingAssignment::class.java)?.apply { assignmentId = document.id }
        }.sortedWith(compareBy<TeachingAssignment> { it.classCode }.thenBy { it.subjectName }))
    }

    fun loadAssignment(assignmentId: String, callback: (Result<TeachingAssignment>) -> Unit) {
        db.collection(ASSIGNMENTS).document(assignmentId).get()
            .addOnSuccessListener { document ->
                val assignment = document.toObject(TeachingAssignment::class.java)
                if (assignment == null) callback(Result.failure(IllegalStateException("Không tìm thấy phân công")))
                else callback(Result.success(assignment.apply { this.assignmentId = document.id }))
            }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun observeCurrentUserSchedule(
        teacherMode: Boolean,
        onChange: (List<SchoolClass>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration {
        if (teacherMode) {
            val uid = auth.currentUser?.uid.orEmpty()
            return db.collection(ASSIGNMENTS).whereEqualTo("teacherUid", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        onError(error)
                        return@addSnapshotListener
                    }
                    val assignments = snapshot?.documents.orEmpty().mapNotNull {
                        it.toObject(TeachingAssignment::class.java)
                    }
                    val classIds = assignments.map { it.classId }.filter { it.isNotBlank() }.distinct()
                    if (classIds.isEmpty()) {
                        onChange(emptyList())
                        return@addSnapshotListener
                    }
                    val lookups = classIds.map { db.collection(CLASSES).document(it).get() }
                    Tasks.whenAllComplete(lookups).addOnSuccessListener {
                        val assignmentByClass = assignments.associateBy { item -> item.classId }
                        onChange(lookups.mapNotNull { task ->
                            task.result.toObject(SchoolClass::class.java)?.apply {
                                classId = task.result.id
                                val assignment = assignmentByClass[classId]
                                if (teacherUid.isBlank()) teacherUid = uid
                                if (teacherName.isBlank()) teacherName = assignment?.teacherName.orEmpty()
                                if (subjectId.isBlank()) subjectId = assignment?.subjectId.orEmpty()
                                if (subjectName.isBlank()) subjectName = assignment?.subjectName.orEmpty()
                            }
                        })
                    }.addOnFailureListener { onError(it) }
                }
        }

        val studentId = AppSession.selectedStudentId.orEmpty()
        return db.collection(STUDENTS).document(studentId).addSnapshotListener { document, error ->
            if (error != null) {
                onError(error)
                return@addSnapshotListener
            }
            val classIds = document?.toObject(Student::class.java)?.enrolledClassIds().orEmpty()
            if (classIds.isEmpty()) {
                onChange(emptyList())
                return@addSnapshotListener
            }
            val lookups = classIds.map { db.collection(CLASSES).document(it).get() }
            Tasks.whenAllComplete(lookups).addOnSuccessListener {
                onChange(lookups.mapNotNull { task ->
                    task.result.toObject(SchoolClass::class.java)?.apply { classId = task.result.id }
                })
            }.addOnFailureListener { onError(it) }
        }
    }

    fun loadGrades(
        assignmentId: String,
        callback: (Result<Map<String, GradeRecord>>) -> Unit
    ) {
        db.collection(GRADES).whereEqualTo("assignmentId", assignmentId).get()
            .addOnSuccessListener { snapshot ->
                callback(Result.success(snapshot.documents.mapNotNull { document ->
                    val grade = document.toObject(GradeRecord::class.java)
                    grade?.studentId?.takeIf { it.isNotBlank() }?.let { studentId ->
                        grade.gradeId = document.id
                        studentId to grade
                    }
                }.toMap()))
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun loadStudentResults(
        studentId: String,
        callback: (Result<List<StudentResult>>) -> Unit
    ) {
        if (studentId.isBlank()) {
            callback(Result.failure(IllegalStateException("Chưa chọn sinh viên")))
            return
        }
        db.collection(GRADES).whereEqualTo("studentId", studentId).get()
            .addOnSuccessListener { gradeSnapshot ->
                val grades = gradeSnapshot.documents.mapNotNull { it.toObject(GradeRecord::class.java) }
                if (grades.isEmpty()) {
                    callback(Result.success(emptyList()))
                    return@addOnSuccessListener
                }
                val assignmentIds = grades.map { it.assignmentId }.filter { it.isNotBlank() }.distinct()
                val lookups = assignmentIds.map { db.collection(ASSIGNMENTS).document(it).get() }
                Tasks.whenAllComplete(lookups).addOnSuccessListener { completed ->
                    val failed = completed.firstOrNull { !it.isSuccessful }
                    if (failed != null) {
                        callback(Result.failure(failed.exception ?: IllegalStateException("Không tải được môn học")))
                        return@addOnSuccessListener
                    }
                    val assignments = completed.mapNotNull { it.result as? DocumentSnapshot }
                        .mapNotNull { document ->
                            document.toObject(TeachingAssignment::class.java)?.let { document.id to it }
                        }.toMap()
                    val subjectIds = assignments.values.map { it.subjectId }
                        .filter { it.isNotBlank() }.distinct()
                    val subjectLookups = subjectIds.map { db.collection(SUBJECTS).document(it).get() }
                    Tasks.whenAllComplete(subjectLookups).addOnSuccessListener {
                        val subjects = subjectLookups.mapNotNull { task ->
                            task.result.toObject(Subject::class.java)?.let { task.result.id to it }
                        }.toMap()
                        callback(Result.success(grades.map { grade ->
                            val assignment = assignments[grade.assignmentId]
                            val subject = subjects[assignment?.subjectId]
                            StudentResult(
                                subjectCode = assignment?.subjectId.orEmpty(),
                                subjectName = assignment?.subjectName ?: "Môn học",
                                teacherName = assignment?.teacherName.orEmpty(),
                                semester = assignment?.semester.orEmpty(),
                                credits = subject?.credits ?: 3,
                                processScore = grade.processScore,
                                midtermScore = grade.midtermScore,
                                finalScore = grade.finalScore,
                                averageScore = grade.averageScore
                            )
                        }))
                    }.addOnFailureListener { callback(Result.failure(it)) }
                }.addOnFailureListener { callback(Result.failure(it)) }
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun saveGrades(scores: Map<String, GradeScores>, callback: (Result<Unit>) -> Unit) {
        val assignmentId = AppSession.selectedAssignmentId
        if (assignmentId.isNullOrBlank()) {
            callback(Result.failure(IllegalStateException("Không tìm thấy phân công giảng dạy")))
            return
        }
        if (scores.values.any {
                it.processScore !in 0.0..10.0 ||
                    it.midtermScore !in 0.0..10.0 ||
                    it.finalScore !in 0.0..10.0
            }) {
            callback(Result.failure(IllegalArgumentException("Điểm phải nằm trong khoảng 0 đến 10")))
            return
        }
        db.collection(ASSIGNMENTS).document(assignmentId).get()
            .addOnSuccessListener { assignmentDocument ->
                val assignment = assignmentDocument.toObject(TeachingAssignment::class.java)
                if (assignment == null) {
                    callback(Result.failure(IllegalStateException("Không tìm thấy phân công giảng dạy")))
                    return@addOnSuccessListener
                }
                db.collection(SUBJECTS).document(assignment.subjectId).get()
                    .addOnSuccessListener { subjectDocument ->
                        val subject = subjectDocument.toObject(Subject::class.java) ?: Subject()
                        val batch = db.batch()
                        val now = System.currentTimeMillis()
                        scores.forEach { (studentId, score) ->
                            val gradeId = "${assignmentId}_$studentId"
                            batch.set(db.collection(GRADES).document(gradeId), mapOf(
                                "gradeId" to gradeId,
                                "studentId" to studentId,
                                "assignmentId" to assignmentId,
                                "processScore" to score.processScore,
                                "midtermScore" to score.midtermScore,
                                "finalScore" to score.finalScore,
                                "averageScore" to AcademicCalculator.weightedAverage(
                                    score.processScore,
                                    score.midtermScore,
                                    score.finalScore,
                                    subject.processWeight,
                                    subject.midtermWeight,
                                    subject.finalWeight
                                ),
                                "updatedAt" to now,
                                "updatedByUid" to (auth.currentUser?.uid ?: "")
                            ), SetOptions.merge())
                        }
                        batch.commit()
                            .addOnSuccessListener { callback(Result.success(Unit)) }
                            .addOnFailureListener { callback(Result.failure(it)) }
                    }.addOnFailureListener { callback(Result.failure(it)) }
            }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun deleteGrade(studentId: String, callback: (Result<Unit>) -> Unit) {
        val assignmentId = AppSession.selectedAssignmentId.orEmpty()
        if (assignmentId.isBlank() || studentId.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Thiếu lớp hoặc sinh viên cần xóa điểm")))
            return
        }
        db.collection(GRADES).document("${assignmentId}_$studentId").delete()
            .addOnSuccessListener { callback(Result.success(Unit)) }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun loadGradeCoverage(callback: (Result<Pair<Int, Int>>) -> Unit) {
        db.collection(STUDENTS).get().addOnSuccessListener { studentSnapshot ->
            db.collection(GRADES).get().addOnSuccessListener { gradeSnapshot ->
                val existingStudentIds = studentSnapshot.documents.map { it.id }.toSet()
                val gradedStudentIds = gradeSnapshot.documents.mapNotNull { document ->
                    document.getString("studentId")
                }.toSet().intersect(existingStudentIds)
                callback(Result.success(gradedStudentIds.size to existingStudentIds.size))
            }.addOnFailureListener { callback(Result.failure(it)) }
        }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun loadDashboardCounts(callback: (Result<List<Int>>) -> Unit) {
        db.collection(STUDENTS).get().addOnSuccessListener { students ->
            db.collection(USERS).whereEqualTo("role", Roles.TEACHER).get().addOnSuccessListener { teachers ->
                db.collection(CLASSES).get().addOnSuccessListener { classes ->
                    db.collection(SUBJECTS).get().addOnSuccessListener { subjects ->
                        callback(Result.success(listOf(students.size(), teachers.size(), classes.size(), subjects.size())))
                    }.addOnFailureListener { callback(Result.failure(it)) }
                }.addOnFailureListener { callback(Result.failure(it)) }
            }.addOnFailureListener { callback(Result.failure(it)) }
        }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun loadStatistics(callback: (Result<StatisticsSummary>) -> Unit) {
        db.collection(GRADES).get().addOnSuccessListener { gradeSnapshot ->
            val grades = gradeSnapshot.documents.mapNotNull { it.toObject(GradeRecord::class.java) }
            val assignmentsTask = db.collection(ASSIGNMENTS).get()
            val classesTask = db.collection(CLASSES).get()
            val studentsTask = db.collection(STUDENTS).get()
            Tasks.whenAllComplete(assignmentsTask, classesTask, studentsTask)
                .addOnSuccessListener { completed ->
                    val failed = completed.firstOrNull { !it.isSuccessful }
                    if (failed != null) {
                        callback(Result.failure(failed.exception ?: IllegalStateException("Không tải được dữ liệu thống kê")))
                        return@addOnSuccessListener
                    }
                    val assignmentsById = assignmentsTask.result.documents.mapNotNull { document ->
                        document.toObject(TeachingAssignment::class.java)?.let { document.id to it }
                    }.toMap()
                    val existingClassIds = classesTask.result.documents.map { it.id }.toSet()
                    val studentsById = studentsTask.result.documents.mapNotNull { document ->
                        document.toObject(Student::class.java)?.let { document.id to it }
                    }.toMap()
                    val validGrades = AcademicCalculator.filterValidGrades(
                        grades,
                        assignmentsById,
                        studentsById,
                        existingClassIds
                    )
                    callback(Result.success(AcademicCalculator.summarize(validGrades, assignmentsById)))
                }
                .addOnFailureListener { callback(Result.failure(it)) }
        }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun loadStatisticsOptions(callback: (Result<List<StatisticsFilterOption>>) -> Unit) {
        val facultiesTask = db.collection(FACULTIES).get()
        val subjectsTask = db.collection(SUBJECTS).get()
        val classesTask = db.collection(CLASSES).get()
        val teachersTask = db.collection(USERS).whereEqualTo("role", Roles.TEACHER).get()
        Tasks.whenAllComplete(facultiesTask, subjectsTask, classesTask, teachersTask)
            .addOnSuccessListener { completed ->
                val failed = completed.firstOrNull { !it.isSuccessful }
                if (failed != null) {
                    callback(Result.failure(failed.exception ?: IllegalStateException("Không tải được bộ lọc")))
                    return@addOnSuccessListener
                }
                val options = mutableListOf(StatisticsFilterOption())
                options += facultiesTask.result.documents.mapNotNull { document ->
                    document.toObject(Faculty::class.java)?.let {
                        StatisticsFilterOption("Khoa • ${it.facultyName}", "FACULTY", document.id)
                    }
                }
                options += subjectsTask.result.documents.mapNotNull { document ->
                    document.toObject(Subject::class.java)?.let {
                        StatisticsFilterOption("Môn • ${it.subjectName}", "SUBJECT", document.id)
                    }
                }
                options += classesTask.result.documents.mapNotNull { document ->
                    document.toObject(SchoolClass::class.java)?.let {
                        StatisticsFilterOption("Lớp • ${it.classCode}", "CLASS", document.id)
                    }
                }
                options += teachersTask.result.documents.mapNotNull { document ->
                    document.toObject(UserProfile::class.java)?.let {
                        StatisticsFilterOption("GV • ${it.fullName}", "TEACHER", document.id)
                    }
                }
                callback(Result.success(options))
            }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun loadStatisticsFiltered(
        option: StatisticsFilterOption,
        callback: (Result<StatisticsSummary>) -> Unit
    ) {
        if (option.type == "ALL") {
            loadStatistics(callback)
            return
        }
        val gradesTask = db.collection(GRADES).get()
        val assignmentsTask = db.collection(ASSIGNMENTS).get()
        val classesTask = db.collection(CLASSES).get()
        val studentsTask = db.collection(STUDENTS).get()
        Tasks.whenAllComplete(gradesTask, assignmentsTask, classesTask, studentsTask)
            .addOnSuccessListener { completed ->
                val failed = completed.firstOrNull { !it.isSuccessful }
                if (failed != null) {
                    callback(Result.failure(failed.exception ?: IllegalStateException("Không tải được thống kê")))
                    return@addOnSuccessListener
                }
                val assignmentsById = assignmentsTask.result.documents.mapNotNull { document ->
                    document.toObject(TeachingAssignment::class.java)?.let { document.id to it }
                }.toMap()
                val classesById = classesTask.result.documents.mapNotNull { document ->
                    document.toObject(SchoolClass::class.java)?.let { document.id to it }
                }.toMap()
                val selectedAssignmentIds = assignmentsById.filter { (_, assignment) ->
                    when (option.type) {
                        "FACULTY" -> classesById[assignment.classId]?.facultyId == option.id
                        "SUBJECT" -> assignment.subjectId == option.id
                        "CLASS" -> assignment.classId == option.id
                        "TEACHER" -> assignment.teacherUid == option.id
                        else -> true
                    }
                }.keys
                val studentsById = studentsTask.result.documents.mapNotNull { document ->
                    document.toObject(Student::class.java)?.let { document.id to it }
                }.toMap()
                val grades = gradesTask.result.documents.mapNotNull { it.toObject(GradeRecord::class.java) }
                    .filter { it.assignmentId in selectedAssignmentIds }
                val valid = AcademicCalculator.filterValidGrades(
                    grades, assignmentsById, studentsById, classesById.keys
                )
                callback(Result.success(AcademicCalculator.summarize(valid, assignmentsById)))
            }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun loadTeacherStatisticsOptions(callback: (Result<List<StatisticsFilterOption>>) -> Unit) {
        val uid = auth.currentUser?.uid.orEmpty()
        db.collection(ASSIGNMENTS).whereEqualTo("teacherUid", uid).get()
            .addOnSuccessListener { snapshot ->
                val assignments = snapshot.documents.mapNotNull { document ->
                    document.toObject(TeachingAssignment::class.java)?.apply { assignmentId = document.id }
                }
                val options = mutableListOf(StatisticsFilterOption("Tất cả lớp đang dạy"))
                options += assignments.distinctBy { it.subjectId }.map {
                    StatisticsFilterOption("Môn • ${it.subjectName}", "SUBJECT", it.subjectId)
                }
                options += assignments.distinctBy { it.classId }.map {
                    StatisticsFilterOption("Lớp • ${it.classCode}", "CLASS", it.classId)
                }
                callback(Result.success(options))
            }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun loadTeacherStatisticsFiltered(
        option: StatisticsFilterOption,
        callback: (Result<StatisticsSummary>) -> Unit
    ) {
        val uid = auth.currentUser?.uid.orEmpty()
        db.collection(ASSIGNMENTS).whereEqualTo("teacherUid", uid).get()
            .addOnSuccessListener { assignmentSnapshot ->
                val allAssignments = assignmentSnapshot.documents.mapNotNull { document ->
                    document.toObject(TeachingAssignment::class.java)?.let { document.id to it }
                }.toMap()
                val assignmentsById = allAssignments.filter { (_, assignment) ->
                    when (option.type) {
                        "SUBJECT" -> assignment.subjectId == option.id
                        "CLASS" -> assignment.classId == option.id
                        else -> true
                    }
                }
                if (assignmentsById.isEmpty()) {
                    callback(Result.success(StatisticsSummary()))
                    return@addOnSuccessListener
                }

                // Each query is constrained to a teacher-owned assignment so Firestore Rules can
                // prove that no grade belonging to another teacher is returned.
                val gradeTasks = assignmentsById.keys.map { assignmentId ->
                    db.collection(GRADES).whereEqualTo("assignmentId", assignmentId).get()
                }
                val classTasks = assignmentsById.values.map { assignment ->
                    db.collection(CLASSES).document(assignment.classId).get()
                }
                val studentsTask = db.collection(STUDENTS).whereArrayContains("teacherUids", uid).get()
                val lookups = gradeTasks + classTasks + listOf(studentsTask)
                Tasks.whenAllComplete(lookups).addOnSuccessListener { completed ->
                    val failed = completed.firstOrNull { !it.isSuccessful }
                    if (failed != null) {
                        callback(Result.failure(failed.exception ?: IllegalStateException("Không tải được thống kê")))
                        return@addOnSuccessListener
                    }
                    val grades = gradeTasks.flatMap { task ->
                        task.result.documents.mapNotNull { it.toObject(GradeRecord::class.java) }
                    }
                    val studentsById = studentsTask.result.documents.mapNotNull { document ->
                        document.toObject(Student::class.java)?.let { document.id to it }
                    }.toMap()
                    val existingClassIds = classTasks.mapNotNull { task ->
                        task.result.takeIf(DocumentSnapshot::exists)?.id
                    }.toSet()
                    val validGrades = AcademicCalculator.filterValidGrades(
                        grades, assignmentsById, studentsById, existingClassIds
                    )
                    callback(Result.success(AcademicCalculator.summarize(validGrades, assignmentsById)))
                }.addOnFailureListener { callback(Result.failure(it)) }
            }.addOnFailureListener { callback(Result.failure(it)) }
    }
}
