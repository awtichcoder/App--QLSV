package com.deliveryapp.project_qlsv_v2.data

import com.deliveryapp.project_qlsv_v2.data.model.AccountStatus
import com.deliveryapp.project_qlsv_v2.data.model.Roles
import com.deliveryapp.project_qlsv_v2.data.model.SchoolClass
import com.deliveryapp.project_qlsv_v2.data.model.Student
import com.deliveryapp.project_qlsv_v2.data.model.StudentResult
import com.deliveryapp.project_qlsv_v2.data.model.Subject
import com.deliveryapp.project_qlsv_v2.data.model.StatisticsSummary
import com.deliveryapp.project_qlsv_v2.data.model.TeachingAssignment
import com.deliveryapp.project_qlsv_v2.data.model.UserProfile
import com.deliveryapp.project_qlsv_v2.data.model.GradeRecord
import com.deliveryapp.project_qlsv_v2.data.model.GradeScores
import com.deliveryapp.project_qlsv_v2.data.model.enrolledClassIds
import com.deliveryapp.project_qlsv_v2.data.model.isEnrolledIn
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.WriteBatch
import com.google.android.gms.tasks.Tasks

object FirebaseRepository {
    const val DEFAULT_ADMIN_EMAIL = "admin@qlsv.edu.vn"

    private const val USERS = "users"
    private const val CLASSES = "classes"
    private const val STUDENTS = "students"
    private const val SUBJECTS = "subjects"
    private const val ASSIGNMENTS = "teachingAssignments"
    private const val GRADES = "grades"

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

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
                    AppSession.currentUser = profile
                    callback(Result.success(profile))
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
                AppSession.currentUser = profile
                callback(Result.success(profile))
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun registerTeacher(
        fullName: String,
        email: String,
        phone: String,
        password: String,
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
                    teacherCode = "GV${System.currentTimeMillis().toString().takeLast(5)}",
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

    fun approveUser(uid: String, callback: (Result<Unit>) -> Unit) {
        db.collection(USERS).document(uid)
            .update("status", AccountStatus.APPROVED)
            .addOnSuccessListener { callback(Result.success(Unit)) }
            .addOnFailureListener { callback(Result.failure(it)) }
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

    fun createClass(schoolClass: SchoolClass, callback: (Result<Unit>) -> Unit) {
        val id = schoolClass.classCode.trim().uppercase()
        val reference = db.collection(CLASSES).document(id)
        reference.get().addOnSuccessListener { document ->
            if (document.exists()) {
                callback(Result.failure(IllegalArgumentException("Mã lớp $id đã tồn tại")))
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
        if (id.isBlank() || schoolClass.className.isBlank() || schoolClass.department.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Lớp phải có mã, tên và khoa/bộ môn")))
            return
        }
        db.collection(CLASSES).document(id).get()
            .addOnSuccessListener { document ->
                if (!document.exists()) {
                    callback(Result.failure(IllegalStateException("Không tìm thấy lớp $id")))
                    return@addOnSuccessListener
                }
                db.collection(ASSIGNMENTS).whereEqualTo("classId", id).get()
                    .addOnSuccessListener { assignments ->
                        val batch = db.batch()
                        batch.update(
                            db.collection(CLASSES).document(id),
                            mapOf(
                                "className" to schoolClass.className.trim(),
                                "cohort" to schoolClass.cohort.trim(),
                                "semester" to schoolClass.semester.trim(),
                                "department" to schoolClass.department.trim(),
                                "status" to schoolClass.status
                            )
                        )
                        assignments.documents.forEach { assignment ->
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
                    }
                    .addOnFailureListener { callback(Result.failure(it)) }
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
                studentDocuments.forEach { (document, student) ->
                    val remainingClassIds = student.enrolledClassIds().filterNot { it == classId }
                    if (remainingClassIds.isEmpty()) {
                        operations += { batch -> batch.delete(document.reference) }
                    } else {
                        val primaryClassId = student.classId
                            .takeIf { it.isNotBlank() && it != classId }
                            ?: remainingClassIds.first()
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
                }
                operations += { batch -> batch.delete(db.collection(CLASSES).document(classId)) }
                commitOperationsInBatches(operations, callback)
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
                if (existingStudent.isEnrolledIn(student.classId)) {
                    callback(Result.failure(IllegalArgumentException("Sinh viên $id đã có trong lớp ${student.classId}")))
                    return@addOnSuccessListener
                }
                val classIds = (existingStudent.enrolledClassIds() + student.classId).distinct()
                reference.update(
                    mapOf(
                        "classId" to existingStudent.classId.ifBlank { student.classId },
                        "classIds" to classIds
                    )
                ).addOnSuccessListener { callback(Result.success(Unit)) }
                    .addOnFailureListener { callback(Result.failure(it)) }
            } else {
                student.studentId = id
                student.studentCode = id
                student.classIds = listOf(student.classId)
                student.createdAt = System.currentTimeMillis()
                reference.set(student)
                    .addOnSuccessListener { callback(Result.success(Unit)) }
                    .addOnFailureListener { callback(Result.failure(it)) }
            }
        }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun updateStudent(student: Student, callback: (Result<Unit>) -> Unit) {
        val id = student.studentId.ifBlank { student.studentCode }.trim().uppercase()
        if (id.isBlank() || student.fullName.isBlank() || student.classId.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Sinh viên phải có mã, họ tên và lớp")))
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
                        "classId" to student.classId,
                        "status" to student.status
                    )
                ).addOnSuccessListener { callback(Result.success(Unit)) }
                    .addOnFailureListener { callback(Result.failure(it)) }
            }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun deleteStudent(studentId: String, callback: (Result<Unit>) -> Unit) {
        if (studentId.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Chưa chọn sinh viên")))
            return
        }
        db.collection(GRADES).whereEqualTo("studentId", studentId).limit(1).get()
            .addOnSuccessListener { grades ->
                if (!grades.isEmpty) {
                    callback(Result.failure(IllegalStateException("Không thể xóa sinh viên đã có điểm")))
                } else {
                    db.collection(STUDENTS).document(studentId).delete()
                        .addOnSuccessListener { callback(Result.success(Unit)) }
                        .addOnFailureListener { callback(Result.failure(it)) }
                }
            }
            .addOnFailureListener { callback(Result.failure(it)) }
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
                            "classIds" to (existingStudent.enrolledClassIds() + student.classId).distinct()
                        )
                    )
                } else {
                    batch.set(references[index], student)
                }
            }
            batch.commit()
                .addOnSuccessListener { callback(Result.success(normalized.size)) }
                .addOnFailureListener { callback(Result.failure(it)) }
        }.addOnFailureListener { callback(Result.failure(it)) }
    }

    fun observeStudents(
        classId: String?,
        onChange: (List<Student>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration {
        return db.collection(STUDENTS).addSnapshotListener { snapshot, error ->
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

    fun createAssignment(
        teacherUid: String,
        subjectCode: String,
        subjectName: String,
        callback: (Result<TeachingAssignment>) -> Unit
    ) {
        val classId = AppSession.selectedClassId
        if (classId.isNullOrBlank()) {
            callback(Result.failure(IllegalStateException("Hãy tạo hoặc chọn lớp trước")))
            return
        }
        val normalizedSubjectCode = subjectCode.trim().uppercase()
        if (teacherUid.isBlank() || normalizedSubjectCode.isBlank() || subjectName.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Hãy chọn giảng viên và nhập đủ môn học")))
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
                    if (schoolClass == null) {
                        callback(Result.failure(IllegalStateException("Không tìm thấy lớp $classId")))
                        return@classLookup
                    }
                    val assignmentRef = db.collection(ASSIGNMENTS)
                        .document("${classId}_${normalizedSubjectCode}")
                    val assignment = TeachingAssignment(
                        assignmentId = assignmentRef.id,
                        teacherUid = teacherUid,
                        teacherName = teacher.fullName,
                        classId = classId,
                        classCode = schoolClass.classCode,
                        subjectId = normalizedSubjectCode,
                        subjectName = subjectName.trim(),
                        semester = schoolClass.semester,
                        createdAt = System.currentTimeMillis()
                    )
                    val batch = db.batch()
                    batch.set(db.collection(SUBJECTS).document(normalizedSubjectCode), mapOf(
                        "subjectId" to normalizedSubjectCode,
                        "subjectCode" to normalizedSubjectCode,
                        "subjectName" to subjectName.trim(),
                        "credits" to 3
                    ), SetOptions.merge())
                    batch.set(assignmentRef, assignment)
                    batch.commit()
                        .addOnSuccessListener {
                            AppSession.selectedAssignmentId = assignment.assignmentId
                            callback(Result.success(assignment))
                        }
                        .addOnFailureListener { callback(Result.failure(it)) }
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
                    callback(Result.success(grades.map { grade ->
                        val assignment = assignments[grade.assignmentId]
                        StudentResult(
                            subjectCode = assignment?.subjectId.orEmpty(),
                            subjectName = assignment?.subjectName ?: "Môn học",
                            teacherName = assignment?.teacherName.orEmpty(),
                            averageScore = grade.averageScore
                        )
                    }))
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
                    score.finalScore
                ),
                "updatedAt" to now,
                "updatedByUid" to (auth.currentUser?.uid ?: "")
            ), SetOptions.merge())
        }
        batch.commit()
            .addOnSuccessListener { callback(Result.success(Unit)) }
            .addOnFailureListener { callback(Result.failure(it)) }
    }

    fun hasAssignmentForClass(classId: String, callback: (Result<Boolean>) -> Unit) {
        if (classId.isBlank()) {
            callback(Result.failure(IllegalArgumentException("Chưa chọn lớp")))
            return
        }
        db.collection(ASSIGNMENTS)
            .whereEqualTo("classId", classId)
            .limit(1)
            .get()
            .addOnSuccessListener { callback(Result.success(!it.isEmpty)) }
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
                    val teacherByAssignment = assignmentsById.mapValues { it.value.teacherName }
                    callback(Result.success(AcademicCalculator.summarize(validGrades, teacherByAssignment)))
                }
                .addOnFailureListener { callback(Result.failure(it)) }
        }.addOnFailureListener { callback(Result.failure(it)) }
    }
}
