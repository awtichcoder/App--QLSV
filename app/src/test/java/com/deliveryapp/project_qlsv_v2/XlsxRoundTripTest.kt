package com.deliveryapp.project_qlsv_v2

import com.deliveryapp.project_qlsv_v2.data.XlsxReader
import com.deliveryapp.project_qlsv_v2.data.XlsxWriter
import com.deliveryapp.project_qlsv_v2.data.model.ProvisionedAccount
import com.deliveryapp.project_qlsv_v2.data.model.Student
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class XlsxRoundTripTest {
    @Test
    fun provisionedAccounts_canBeExportedAndReadBack() {
        val output = ByteArrayOutputStream()
        XlsxWriter.writeProvisionedAccounts(
            output,
            listOf(ProvisionedAccount(
                studentId = "SV01",
                studentName = "Nguyễn Văn An",
                classId = "CSDL_01",
                batchId = "BATCH_001",
                email = "annguyen1234@gmail.com",
                initialPassword = "12345678"
            ))
        )

        val rows = XlsxReader.read(ByteArrayInputStream(output.toByteArray()))

        assertEquals("MSSV", rows[0][0])
        assertEquals("SV01", rows[1][0])
        assertEquals("Nguyễn Văn An", rows[1][1])
        assertEquals("CSDL_01", rows[1][4])
        assertEquals("BATCH_001", rows[1][5])
    }

    @Test
    fun filteredStudents_canBeExportedWithAcademicFields() {
        val output = ByteArrayOutputStream()
        XlsxWriter.writeStudents(
            output,
            listOf(Student(
                studentId = "SV02",
                studentCode = "SV02",
                fullName = "Trần Minh Bình",
                facultyId = "CNTT",
                major = "Kỹ thuật phần mềm",
                classIds = listOf("KTPM-01", "CSDL-02")
            )),
            mapOf("SV02" to 8.25)
        )

        val rows = XlsxReader.read(ByteArrayInputStream(output.toByteArray()))

        assertEquals("MSSV", rows[0][0])
        assertEquals("SV02", rows[1][0])
        assertEquals("Kỹ thuật phần mềm", rows[1][8])
        assertEquals("KTPM-01, CSDL-02", rows[1][9])
        assertEquals("8.25", rows[1][11])
    }
}
