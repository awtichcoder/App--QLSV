package com.deliveryapp.project_qlsv_v2

import com.deliveryapp.project_qlsv_v2.data.AcademicCalculator
import com.deliveryapp.project_qlsv_v2.data.model.GradeRecord
import com.deliveryapp.project_qlsv_v2.data.model.Student
import com.deliveryapp.project_qlsv_v2.data.model.TeachingAssignment
import org.junit.Assert.assertEquals
import org.junit.Test

class AcademicCalculatorTest {
    @Test
    fun filterValidGrades_removesGradesFromDeletedClassesAndOrphanRecords() {
        val assignments = mapOf(
            "A1" to TeachingAssignment(assignmentId = "A1", classId = "C1"),
            "A2" to TeachingAssignment(assignmentId = "A2", classId = "DELETED")
        )
        val students = mapOf(
            "S1" to Student(studentId = "S1", classId = "C1"),
            "S2" to Student(studentId = "S2", classId = "DELETED"),
            "S3" to Student(studentId = "S3", classId = "C2")
        )
        val grades = listOf(
            GradeRecord(gradeId = "G1", studentId = "S1", assignmentId = "A1"),
            GradeRecord(gradeId = "G2", studentId = "S2", assignmentId = "A2"),
            GradeRecord(gradeId = "G3", studentId = "MISSING", assignmentId = "A1"),
            GradeRecord(gradeId = "G4", studentId = "S3", assignmentId = "A1"),
            GradeRecord(gradeId = "G5", studentId = "S1", assignmentId = "MISSING")
        )

        val result = AcademicCalculator.filterValidGrades(
            grades,
            assignments,
            students,
            setOf("C1", "C2")
        )

        assertEquals(listOf("G1"), result.map { it.gradeId })
    }

    @Test
    fun filterValidGrades_acceptsStudentEnrolledInMultipleClasses() {
        val assignments = mapOf(
            "A2" to TeachingAssignment(assignmentId = "A2", classId = "C2")
        )
        val students = mapOf(
            "S1" to Student(studentId = "S1", classId = "C1", classIds = listOf("C1", "C2"))
        )
        val grade = GradeRecord(gradeId = "G1", studentId = "S1", assignmentId = "A2")

        val result = AcademicCalculator.filterValidGrades(
            listOf(grade),
            assignments,
            students,
            setOf("C1", "C2")
        )

        assertEquals(listOf("G1"), result.map { it.gradeId })
    }
}
