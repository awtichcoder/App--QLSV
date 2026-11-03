package com.deliveryapp.project_qlsv_v2.data

import java.text.Normalizer
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

object StudentDataValidator {
    const val MIN_AGE = 15
    const val MAX_AGE = 100

    val genders = listOf("Nam", "Nữ", "Khác")

    private val dateFormatter = DateTimeFormatter
        .ofPattern("dd/MM/uuuu")
        .withResolverStyle(ResolverStyle.STRICT)

    fun normalizeGender(value: String): String? {
        if (value.isBlank()) return ""
        val normalized = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
            .lowercase()
            .replace("[^a-z]".toRegex(), "")
        return when (normalized) {
            "nam", "n", "male" -> "Nam"
            "nu", "female", "f" -> "Nữ"
            "khac", "other" -> "Khác"
            else -> null
        }
    }

    fun validateBirthDate(value: String, today: LocalDate = LocalDate.now()): String? {
        if (value.isBlank()) return null
        val birthDate = try {
            LocalDate.parse(value.trim(), dateFormatter)
        } catch (_: DateTimeParseException) {
            return "Ngày sinh không hợp lệ. Hãy chọn đúng ngày, tháng và năm"
        }
        if (birthDate.isAfter(today)) return "Năm sinh không hợp lệ: không được ở tương lai"
        val age = Period.between(birthDate, today).years
        return if (age !in MIN_AGE..MAX_AGE) {
            "Năm sinh không hợp lệ: tuổi sinh viên phải từ $MIN_AGE đến $MAX_AGE"
        } else null
    }
}
