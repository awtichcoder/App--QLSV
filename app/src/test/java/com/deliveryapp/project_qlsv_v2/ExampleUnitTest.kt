package com.deliveryapp.project_qlsv_v2

import com.deliveryapp.project_qlsv_v2.data.AcademicCalculator
import com.deliveryapp.project_qlsv_v2.data.model.GradeRecord
import com.deliveryapp.project_qlsv_v2.data.model.TeachingAssignment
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
            GradeRecord(studentId = "S1", assignmentId = "A", averageScore = 4.0),
            GradeRecord(studentId = "S2", assignmentId = "A", averageScore = 6.0),
            GradeRecord(studentId = "S3", assignmentId = "B", averageScore = 7.0),
            GradeRecord(studentId = "S4", assignmentId = "B", averageScore = 9.0)
        )

        val summary = AcademicCalculator.summarize(
            grades,
            mapOf(
                "A" to TeachingAssignment(
                    assignmentId = "A", teacherName = "GV Nguyễn An",
                    classId = "C1", classCode = "CNTT-01", subjectName = "Cơ sở dữ liệu"
                ),
                "B" to TeachingAssignment(
                    assignmentId = "B", teacherName = "GV Trần Bình",
                    classId = "C2", classCode = "CNTT-02", subjectName = "Trí tuệ nhân tạo"
                )
            )
        )

        assertEquals(6.5, summary.overallAverage, 0.001)
        assertEquals(4, summary.gradeCount)
        assertEquals(4, summary.studentCount)
        assertEquals(75, summary.passPercent)
        assertEquals(25, summary.failPercent)
        assertEquals(25, summary.weakPercent)
        assertEquals(25, summary.averagePercent)
        assertEquals(25, summary.goodPercent)
        assertEquals(25, summary.excellentPercent)
        assertEquals("GV Trần Bình", summary.topTeachers.first().teacherName)
        assertEquals(8.0, summary.topTeachers.first().averageScore, 0.001)
        assertEquals(2, summary.classPerformances.size)
        assertEquals("CNTT-01", summary.classPerformances.first().classCode)
    }

    @Test
    fun academicSummary_returnsEmptySummaryWhenNoGradesExist() {
        val summary = AcademicCalculator.summarize(emptyList(), emptyMap())

        assertEquals(0.0, summary.overallAverage, 0.001)
        assertTrue(summary.topTeachers.isEmpty())
    }

    @Test
    fun weekRangesOverlap_detectsOnlyClassesThatShareAtLeastOneWeek() {
        assertTrue(AcademicCalculator.weekRangesOverlap(1, 8, 8, 15))
        assertTrue(!AcademicCalculator.weekRangesOverlap(1, 7, 8, 15))
    }
}
