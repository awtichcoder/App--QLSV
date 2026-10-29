package com.deliveryapp.project_qlsv_v2.data

import com.deliveryapp.project_qlsv_v2.data.model.GradeRecord
import com.deliveryapp.project_qlsv_v2.data.model.StatisticsSummary
import com.deliveryapp.project_qlsv_v2.data.model.TeacherPerformance
import kotlin.math.roundToInt

object AcademicCalculator {
    fun weightedAverage(
        processScore: Double,
        midtermScore: Double,
        finalScore: Double
    ): Double = processScore * 0.2 + midtermScore * 0.3 + finalScore * 0.5

    fun summarize(
        grades: List<GradeRecord>,
        teacherByAssignment: Map<String, String>
    ): StatisticsSummary {
        if (grades.isEmpty()) return StatisticsSummary()

        val scores = grades.map { it.averageScore.coerceIn(0.0, 10.0) }
        fun percent(predicate: (Double) -> Boolean): Int =
            (scores.count(predicate) * 100.0 / scores.size).roundToInt()

        val topTeachers = grades.groupBy { teacherByAssignment[it.assignmentId].orEmpty() }
            .filterKeys { it.isNotBlank() }
            .map { (name, teacherGrades) ->
                TeacherPerformance(name, teacherGrades.map { it.averageScore }.average())
            }
            .sortedByDescending { it.averageScore }
            .take(3)

        return StatisticsSummary(
            gradeCount = grades.size,
            overallAverage = scores.average(),
            weakPercent = percent { it < 5.0 },
            averagePercent = percent { it >= 5.0 && it < 6.5 },
            goodPercent = percent { it >= 6.5 && it < 8.0 },
            excellentPercent = percent { it >= 8.0 },
            topTeachers = topTeachers
        )
    }
}
