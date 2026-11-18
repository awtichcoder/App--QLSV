package com.deliveryapp.project_qlsv_v2.data

import com.deliveryapp.project_qlsv_v2.data.model.ProvisionedAccount
import com.deliveryapp.project_qlsv_v2.data.model.Student
import com.deliveryapp.project_qlsv_v2.data.model.enrolledClassIds
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object XlsxWriter {
    fun writeProvisionedAccounts(output: OutputStream, accounts: List<ProvisionedAccount>) {
        val rows = buildList {
            add(listOf("MSSV", "Họ tên", "Email đăng nhập", "Mật khẩu khởi tạo", "Lớp", "Đợt cấp phát"))
            accounts.forEach {
                add(listOf(it.studentId, it.studentName, it.email, it.initialPassword, it.classId, it.batchId))
            }
        }
        writeRows(output, "Tai khoan sinh vien", rows)
    }

    fun writeStudents(output: OutputStream, students: List<Student>, averageScores: Map<String, Double>) {
        val rows = buildList {
            add(listOf(
                "MSSV", "Họ tên", "Ngày sinh", "Giới tính", "Email", "Điện thoại",
                "Địa chỉ", "Mã khoa", "Ngành", "Lớp học phần", "Trạng thái", "Điểm trung bình"
            ))
            students.forEach { student ->
                add(listOf(
                    student.studentCode,
                    student.fullName,
                    student.dateOfBirth,
                    student.gender,
                    student.email,
                    student.phone,
                    student.address,
                    student.facultyId,
                    student.major,
                    student.enrolledClassIds().joinToString(", "),
                    student.status,
                    averageScores[student.studentId]?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()
                ))
            }
        }
        writeRows(output, "Danh sach sinh vien", rows)
    }

    private fun writeRows(output: OutputStream, sheetName: String, rows: List<List<String>>) {
        ZipOutputStream(output).use { zip ->
            zip.writeEntry("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                </Types>""".trimIndent())
            zip.writeEntry("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>""".trimIndent())
            zip.writeEntry("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets><sheet name="${escape(sheetName)}" sheetId="1" r:id="rId1"/></sheets>
                </workbook>""".trimIndent())
            zip.writeEntry("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                </Relationships>""".trimIndent())
            val sheetRows = rows.mapIndexed { rowIndex, values ->
                val cells = values.mapIndexed { columnIndex, value ->
                    val reference = "${columnName(columnIndex)}${rowIndex + 1}"
                    "<c r=\"$reference\" t=\"inlineStr\"><is><t>${escape(value)}</t></is></c>"
                }.joinToString("")
                "<row r=\"${rowIndex + 1}\">$cells</row>"
            }.joinToString("")
            zip.writeEntry("xl/worksheets/sheet1.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                  <cols><col min="1" max="1" width="16" customWidth="1"/><col min="2" max="2" width="28" customWidth="1"/><col min="3" max="12" width="22" customWidth="1"/></cols>
                  <sheetData>$sheetRows</sheetData>
                </worksheet>""".trimIndent())
        }
    }

    private fun ZipOutputStream.writeEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun columnName(index: Int): String {
        var value = index + 1
        val result = StringBuilder()
        while (value > 0) {
            result.insert(0, ('A'.code + (value - 1) % 26).toChar())
            value = (value - 1) / 26
        }
        return result.toString()
    }

    private fun escape(value: String): String = value
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&apos;")
}
