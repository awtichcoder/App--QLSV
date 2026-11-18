package com.deliveryapp.project_qlsv_v2.data.model

object Roles {
    const val ADMIN = "ADMIN"
    const val TEACHER = "TEACHER"
    const val STUDENT = "STUDENT"
}

object AccountStatus {
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val LOCKED = "LOCKED"
}

data class UserProfile(
    var uid: String = "",
    var fullName: String = "",
    var email: String = "",
    var phoneNumber: String = "",
    var role: String = Roles.TEACHER,
    var status: String = AccountStatus.PENDING,
    var teacherCode: String = "",
    var studentId: String = "",
    var facultyId: String = "",
    var department: String = "Công nghệ thông tin",
    var createdAt: Long = 0L
)

data class Faculty(
    var facultyId: String = "",
    var facultyCode: String = "",
    var facultyName: String = "",
    var status: String = "ACTIVE",
    var createdAt: Long = 0L
)

data class SchoolClass(
    var classId: String = "",
    var classCode: String = "",
    var className: String = "",
    var cohort: String = "",
    var semester: String = "",
    var academicYear: String = "",
    var facultyId: String = "",
    var subjectId: String = "",
    var subjectName: String = "",
    var teacherUid: String = "",
    var teacherName: String = "",
    var dayOfWeek: String = "",
    var studyPeriod: String = "",
    var room: String = "",
    var startWeek: Int = 1,
    var endWeek: Int = 20,
    var department: String = "",
    var status: String = "ACTIVE",
    var createdAt: Long = 0L
)

data class Student(
    var studentId: String = "",
    var studentCode: String = "",
    var fullName: String = "",
    var dateOfBirth: String = "",
    var gender: String = "",
    var email: String = "",
    var phone: String = "",
    var address: String = "",
    var facultyId: String = "",
    var major: String = "",
    var accountUid: String = "",
    var classId: String = "",
    var classIds: List<String> = emptyList(),
    var teacherUids: List<String> = emptyList(),
    var status: String = "ACTIVE",
    var createdAt: Long = 0L
)

fun Student.enrolledClassIds(): List<String> = (classIds + classId)
    .map(String::trim)
    .filter(String::isNotBlank)
    .distinct()

fun Student.isEnrolledIn(targetClassId: String): Boolean =
    targetClassId.isNotBlank() && targetClassId in enrolledClassIds()

data class Subject(
    var subjectId: String = "",
    var subjectCode: String = "",
    var subjectName: String = "",
    var facultyId: String = "",
    var credits: Int = 3,
    var processWeight: Int = 20,
    var midtermWeight: Int = 30,
    var finalWeight: Int = 50
)

data class ProvisionedAccount(
    var accountId: String = "",
    var studentId: String = "",
    var studentName: String = "",
    var classId: String = "",
    var batchId: String = "",
    var email: String = "",
    var initialPassword: String = "",
    var createdAt: Long = 0L
)

data class TeachingAssignment(
    var assignmentId: String = "",
    var teacherUid: String = "",
    var teacherName: String = "",
    var classId: String = "",
    var classCode: String = "",
    var subjectId: String = "",
    var subjectName: String = "",
    var semester: String = "",
    var academicYear: String = "2026–2027",
    var status: String = "ACTIVE",
    var createdAt: Long = 0L
)

data class GradeRecord(
    var gradeId: String = "",
    var studentId: String = "",
    var assignmentId: String = "",
    var processScore: Double = 0.0,
    var midtermScore: Double = 0.0,
    var finalScore: Double = 0.0,
    var averageScore: Double = 0.0,
    var updatedAt: Long = 0L,
    var updatedByUid: String = ""
)

data class GradeScores(
    val processScore: Double,
    val midtermScore: Double,
    val finalScore: Double
)

data class StudentResult(
    val subjectCode: String = "",
    val subjectName: String = "",
    val teacherName: String = "",
    val semester: String = "",
    val credits: Int = 0,
    val processScore: Double = 0.0,
    val midtermScore: Double = 0.0,
    val finalScore: Double = 0.0,
    val averageScore: Double = 0.0
)

data class TeacherPerformance(
    val teacherName: String = "",
    val averageScore: Double = 0.0
)

data class ClassPerformance(
    val classId: String = "",
    val classCode: String = "",
    val subjectName: String = "",
    val studentCount: Int = 0,
    val averageScore: Double = 0.0,
    val passPercent: Int = 0
)

data class StatisticsSummary(
    val gradeCount: Int = 0,
    val studentCount: Int = 0,
    val overallAverage: Double = 0.0,
    val passPercent: Int = 0,
    val failPercent: Int = 0,
    val weakPercent: Int = 0,
    val averagePercent: Int = 0,
    val goodPercent: Int = 0,
    val excellentPercent: Int = 0,
    val topTeachers: List<TeacherPerformance> = emptyList(),
    val classPerformances: List<ClassPerformance> = emptyList()
)

data class StatisticsFilterOption(
    val label: String = "Toàn hệ thống",
    val type: String = "ALL",
    val id: String = ""
)
