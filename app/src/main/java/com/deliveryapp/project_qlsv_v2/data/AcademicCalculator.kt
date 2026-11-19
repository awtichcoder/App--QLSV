package com.deliveryapp.project_qlsv_v2.data

import com.deliveryapp.project_qlsv_v2.data.model.GradeRecord
import com.deliveryapp.project_qlsv_v2.data.model.ClassPerformance
import com.deliveryapp.project_qlsv_v2.data.model.Student
import com.deliveryapp.project_qlsv_v2.data.model.StatisticsSummary
import com.deliveryapp.project_qlsv_v2.data.model.TeachingAssignment
import com.deliveryapp.project_qlsv_v2.data.model.TeacherPerformance
import com.deliveryapp.project_qlsv_v2.data.model.isEnrolledIn
import kotlin.math.roundToInt

object AcademicCalculator {
    fun weightedAverage(
        processScore: Double,
        midtermScore: Double,
        finalScore: Double,
        processWeight: Int = 20,
        midtermWeight: Int = 30,
        finalWeight: Int = 50
    ): Double {
        require(processWeight + midtermWeight + finalWeight == 100) {
            "Tổng trọng số phải bằng 100%"
        }
        return processScore * processWeight / 100.0 +
            midtermScore * midtermWeight / 100.0 +
            finalScore * finalWeight / 100.0
    }

    /** Điểm đạt môn: từ 5.0 trở lên (cùng ngưỡng với thống kê Đạt/Rớt). */
    const val PASS_SCORE = 5.0

    fun isPassed(score: Double): Boolean = score >= PASS_SCORE

    fun fourPointScore(score: Double): Double = when {
        score >= 8.5 -> 4.0
        score >= 7.0 -> 3.0
        score >= 5.5 -> 2.0
        score >= PASS_SCORE -> 1.0
        else -> 0.0
    }

    fun creditWeightedGpa(scores: List<Pair<Double, Int>>): Double? {
        val valid = scores.filter { (_, credits) -> credits > 0 }
        val totalCredits = valid.sumOf { it.second }
        if (totalCredits == 0) return null
        return valid.sumOf { (score, credits) -> fourPointScore(score) * credits } / totalCredits
    }

    fun filterValidGrades(
        grades: List<GradeRecord>,
        assignmentsById: Map<String, TeachingAssignment>,
        studentsById: Map<String, Student>,
        existingClassIds: Set<String>
    ): List<GradeRecord> = grades.filter { grade ->
        val assignment = assignmentsById[grade.assignmentId]
        val student = studentsById[grade.studentId]
        assignment != null &&
            student != null &&
            assignment.classId in existingClassIds &&
            student.isEnrolledIn(assignment.classId)
    }

    fun summarize(
        grades: List<GradeRecord>,
        assignmentsById: Map<String, TeachingAssignment>
    ): StatisticsSummary {
        if (grades.isEmpty()) return StatisticsSummary()

        val scores = grades.map { it.averageScore.coerceIn(0.0, 10.0) }
        fun percent(predicate: (Double) -> Boolean): Int =
            (scores.count(predicate) * 100.0 / scores.size).roundToInt()

        val topTeachers = grades.groupBy { assignmentsById[it.assignmentId]?.teacherName.orEmpty() }
            .filterKeys { it.isNotBlank() }
            .map { (name, teacherGrades) ->
                TeacherPerformance(name, teacherGrades.map { it.averageScore }.average())
            }
            .sortedByDescending { it.averageScore }
            .take(3)

        val classPerformances = grades.groupBy { assignmentsById[it.assignmentId]?.classId.orEmpty() }
            .filterKeys(String::isNotBlank)
            .map { (classId, classGrades) ->
                val assignment = classGrades.firstNotNullOfOrNull { assignmentsById[it.assignmentId] }
                val classScores = classGrades.map { it.averageScore.coerceIn(0.0, 10.0) }
                ClassPerformance(
                    classId = classId,
                    classCode = assignment?.classCode.orEmpty(),
                    subjectName = assignment?.subjectName.orEmpty(),
                    studentCount = classGrades.map { it.studentId }.filter(String::isNotBlank).distinct().size,
                    averageScore = classScores.average(),
                    passPercent = (classScores.count { it >= 5.0 } * 100.0 / classScores.size).roundToInt()
                )
            }
            .sortedBy { it.classCode }

        return StatisticsSummary(
            gradeCount = grades.size,
            studentCount = grades.map { it.studentId }.filter(String::isNotBlank).distinct().size,
            overallAverage = scores.average(),
            passPercent = percent { it >= 5.0 },
            failPercent = percent { it < 5.0 },
            weakPercent = percent { it < 5.0 },
            averagePercent = percent { it >= 5.0 && it < 6.5 },
            goodPercent = percent { it >= 6.5 && it < 8.0 },
            excellentPercent = percent { it >= 8.0 },
            topTeachers = topTeachers,
            classPerformances = classPerformances
        )
    }

    fun weekRangesOverlap(firstStart: Int, firstEnd: Int, secondStart: Int, secondEnd: Int): Boolean =
        firstStart <= secondEnd && secondStart <= firstEnd

    /**
     * Hai ca học trùng nhau nếu khoảng tiết giao nhau (VD "Tiết 1–3" và "Tiết 3–5").
     * Với dữ liệu cũ không đọc được số tiết thì so sánh chuỗi không phân biệt hoa thường.
     */
    fun studyPeriodsOverlap(first: String, second: String): Boolean {
        val a = periodRange(first)
        val b = periodRange(second)
        return if (a != null && b != null) a.first <= b.last && b.first <= a.last
        else first.trim().equals(second.trim(), ignoreCase = true)
    }

    fun sameDay(first: String, second: String): Boolean =
        first.trim().equals(second.trim(), ignoreCase = true)

    private fun periodRange(value: String): IntRange? {
        val numbers = Regex("\\d+").findAll(value).map { it.value.toInt() }.toList()
        return when {
            numbers.isEmpty() -> null
            numbers.size == 1 -> numbers[0]..numbers[0]
            else -> minOf(numbers[0], numbers[1])..maxOf(numbers[0], numbers[1])
        }
    }
}
