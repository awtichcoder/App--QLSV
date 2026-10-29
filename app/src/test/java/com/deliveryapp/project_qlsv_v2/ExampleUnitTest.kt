package com.deliveryapp.project_qlsv_v2

import com.deliveryapp.project_qlsv_v2.data.AcademicCalculator
import com.deliveryapp.project_qlsv_v2.data.model.GradeRecord
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class ExampleUnitTest {
    @Test
    fun weightedAverage_usesProcess20Midterm30AndFinal50() {
        val average = AcademicCalculator.weightedAverage(
            processScore = 8.0,
            midtermScore = 7.0,
            finalScore = 9.0
        )

        assertEquals(8.2, average, 0.001)
    }

    @Test
    fun academicSummary_calculatesDistributionAverageAndTeacherRanking() {
        val grades = listOf(
            GradeRecord(assignmentId = "A", averageScore = 4.0),
            GradeRecord(assignmentId = "A", averageScore = 6.0),
            GradeRecord(assignmentId = "B", averageScore = 7.0),
            GradeRecord(assignmentId = "B", averageScore = 9.0)
        )

        val summary = AcademicCalculator.summarize(
            grades,
            mapOf("A" to "GV Nguyễn An", "B" to "GV Trần Bình")
        )

        assertEquals(6.5, summary.overallAverage, 0.001)
        assertEquals(4, summary.gradeCount)
        assertEquals(25, summary.weakPercent)
        assertEquals(25, summary.averagePercent)
        assertEquals(25, summary.goodPercent)
        assertEquals(25, summary.excellentPercent)
        assertEquals("GV Trần Bình", summary.topTeachers.first().teacherName)
        assertEquals(8.0, summary.topTeachers.first().averageScore, 0.001)
    }

    @Test
    fun academicSummary_returnsEmptySummaryWhenNoGradesExist() {
        val summary = AcademicCalculator.summarize(emptyList(), emptyMap())

        assertEquals(0.0, summary.overallAverage, 0.001)
        assertTrue(summary.topTeachers.isEmpty())
    }
}
