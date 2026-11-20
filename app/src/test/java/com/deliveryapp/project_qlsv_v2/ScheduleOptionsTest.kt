package com.deliveryapp.project_qlsv_v2

import com.deliveryapp.project_qlsv_v2.data.ScheduleOptions
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScheduleOptionsTest {
    @Test
    fun dayOrder_sortsSundayLastAndUnknownAfterAll() {
        val sorted = listOf("Chủ nhật", "Thứ 3", "Thứ 2", "khác").sortedBy(ScheduleOptions::dayOrder)
        assertEquals(listOf("Thứ 2", "Thứ 3", "Chủ nhật", "khác"), sorted)
    }

    @Test
    fun semester_roundTrips() {
        val semester = ScheduleOptions.composeSemester("Học kỳ 2", "2026–2027")
        assertEquals("Học kỳ 2", ScheduleOptions.termOf(semester))
        assertEquals("2026–2027", ScheduleOptions.academicYearOf(semester))
        assertEquals("2026–2027", ScheduleOptions.academicYearOf("2026–2027"))
    }

    @Test
    fun normalizeAcademicYear_acceptsOnlyConsecutiveYears() {
        assertEquals("2026–2027", ScheduleOptions.normalizeAcademicYear("2026-2027"))
        assertEquals("2026–2027", ScheduleOptions.normalizeAcademicYear(" 2026 – 2027 "))
        assertNull(ScheduleOptions.normalizeAcademicYear("2026-2029"))
        assertNull(ScheduleOptions.normalizeAcademicYear("abc"))
    }

    @Test
    fun currentAcademicYearAndTerm_followCalendar() {
        assertEquals("2026–2027", ScheduleOptions.currentAcademicYear(LocalDate.of(2026, 10, 1)))
        assertEquals("2025–2026", ScheduleOptions.currentAcademicYear(LocalDate.of(2026, 3, 1)))
        assertEquals("Học kỳ 1", ScheduleOptions.currentTerm(LocalDate.of(2026, 10, 1)))
        assertEquals("Học kỳ 2", ScheduleOptions.currentTerm(LocalDate.of(2026, 3, 1)))
    }

    @Test
    fun terms_includeHocKy3_andLegacySummerMapsToIt() {
        assertEquals(listOf("Học kỳ 1", "Học kỳ 2", "Học kỳ 3"), ScheduleOptions.TERMS)
        assertEquals("Học kỳ 3", ScheduleOptions.termOf("Học kỳ 3 • 2026–2027"))
        assertEquals("Học kỳ 3", ScheduleOptions.termOf("Học kỳ hè • 2026–2027"))
    }
}
