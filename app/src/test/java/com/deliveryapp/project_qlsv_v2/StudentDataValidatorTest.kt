package com.deliveryapp.project_qlsv_v2

import com.deliveryapp.project_qlsv_v2.data.StudentDataValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class StudentDataValidatorTest {
    private val today = LocalDate.of(2026, 11, 3)

    @Test
    fun validBirthDate_isAccepted() {
        assertNull(StudentDataValidator.validateBirthDate("20/10/2005", today))
    }

    @Test
    fun impossibleBirthDate_isRejected() {
        assertNotNull(StudentDataValidator.validateBirthDate("30/02/2005", today))
    }

    @Test
    fun futureBirthDate_isRejected() {
        assertNotNull(StudentDataValidator.validateBirthDate("04/11/2026", today))
    }

    @Test
    fun studentBelowMinimumAge_isRejected() {
        assertNotNull(StudentDataValidator.validateBirthDate("04/11/2011", today))
    }

    @Test
    fun gender_isNormalizedAndInvalidValueIsRejected() {
        assertEquals("Nam", StudentDataValidator.normalizeGender("nam"))
        assertEquals("Nữ", StudentDataValidator.normalizeGender("nu"))
        assertEquals("Khác", StudentDataValidator.normalizeGender("khác"))
        assertNull(StudentDataValidator.normalizeGender("không xác định"))
    }
}
