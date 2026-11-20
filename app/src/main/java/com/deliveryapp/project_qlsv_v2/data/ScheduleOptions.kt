package com.deliveryapp.project_qlsv_v2.data

import java.time.LocalDate

/** Giá trị chuẩn cho lịch học để việc kiểm tra trùng lịch và sắp xếp luôn chính xác. */
object ScheduleOptions {
    val DAYS = listOf("Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "Chủ nhật")
    val PERIODS = listOf("Tiết 1–3", "Tiết 4–6", "Tiết 7–9", "Tiết 10–12")
    val TERMS = listOf("Học kỳ 1", "Học kỳ 2", "Học kỳ 3")
    private const val LEGACY_SUMMER_TERM = "Học kỳ hè"
    const val TERM_SEPARATOR = " • "
    const val DEFAULT_MAX_WEEK = 20
    const val MAX_WEEK = 53

    fun dayOrder(day: String): Int =
        DAYS.indexOfFirst { it.equals(day.trim(), ignoreCase = true) }.let { if (it < 0) DAYS.size else it }

    fun periodOrder(period: String): Int =
        Regex("\\d+").find(period)?.value?.toIntOrNull() ?: Int.MAX_VALUE

    fun composeSemester(term: String, academicYear: String): String =
        "$term$TERM_SEPARATOR$academicYear"

    fun termOf(semester: String): String {
        val term = semester.substringBefore(TERM_SEPARATOR.trim(), "").trim()
        return when {
            term in TERMS -> term
            term.equals(LEGACY_SUMMER_TERM, ignoreCase = true) -> TERMS[2]
            else -> TERMS.first()
        }
    }

    fun academicYearOf(semester: String): String =
        if (semester.contains("•")) semester.substringAfter("•").trim() else semester.trim()

    /** Chuẩn hóa "2026-2027" / "2026 – 2027" thành "2026–2027"; trả về null nếu sai định dạng. */
    fun normalizeAcademicYear(raw: String): String? {
        val match = Regex("^(\\d{4})\\s*[-–]\\s*(\\d{4})$").matchEntire(raw.trim()) ?: return null
        val start = match.groupValues[1].toInt()
        val end = match.groupValues[2].toInt()
        return if (end == start + 1) "$start–$end" else null
    }

    fun currentAcademicYear(today: LocalDate = LocalDate.now()): String {
        val start = if (today.monthValue >= 8) today.year else today.year - 1
        return "$start–${start + 1}"
    }

    fun currentTerm(today: LocalDate = LocalDate.now()): String = when (today.monthValue) {
        in 8..12 -> TERMS[0]
        in 1..5 -> TERMS[1]
        else -> TERMS[2]
    }
}
