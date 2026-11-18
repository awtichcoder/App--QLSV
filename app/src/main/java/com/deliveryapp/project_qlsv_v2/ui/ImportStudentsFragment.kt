package com.deliveryapp.project_qlsv_v2.ui

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.StudentDataValidator
import com.deliveryapp.project_qlsv_v2.data.XlsxReader
import com.deliveryapp.project_qlsv_v2.data.model.Student
import java.text.Normalizer

class ImportStudentsFragment : Fragment() {
    private var parsedStudents: List<Student> = emptyList()
    private lateinit var resultView: TextView
    private lateinit var continueButton: Button
    private var academicFacultyId: String = ""
    private var academicMajor: String = ""
    private var assignedTeacherUid: String = ""

    private val chooseCsv = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) readCsv(uri)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_import_students, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        resultView = view.findViewById(R.id.tvImportResult)
        continueButton = view.findViewById(R.id.btnContinueAssign)
        AppSession.selectedClassId?.let { classId ->
            FirebaseRepository.loadClass(classId) { result ->
                if (!isAdded) return@loadClass
                result.onSuccess { schoolClass ->
                    academicFacultyId = schoolClass.facultyId
                    academicMajor = schoolClass.department
                    assignedTeacherUid = schoolClass.teacherUid
                }
            }
            FirebaseRepository.hasAssignmentForClass(classId) { result ->
                if (!isAdded) return@hasAssignmentForClass
                result.onSuccess { hasAssignment ->
                    continueButton.text = if (hasAssignment) {
                        "Lưu & quay lại danh sách sinh viên"
                    } else {
                        "Lưu dữ liệu & phân công  →"
                    }
                }
            }
        }
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        view.findViewById<View>(R.id.btnChooseFile).setOnClickListener {
            chooseCsv.launch(arrayOf(
                "text/csv", "text/comma-separated-values", "text/plain",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            ))
        }
        continueButton.setOnClickListener {
            continueButton.isEnabled = false
            FirebaseRepository.importStudents(parsedStudents) { result ->
                if (!isAdded) return@importStudents
                result.onSuccess { count ->
                    toast("Đã thêm $count sinh viên")
                    navigateAfterImport()
                }.onFailure {
                    continueButton.isEnabled = true
                    toast(it.message ?: "Không thể nhập danh sách")
                }
            }
        }
    }

    private fun navigateAfterImport() {
        val classId = AppSession.selectedClassId.orEmpty()
        FirebaseRepository.hasAssignmentForClass(classId) { result ->
            if (!isAdded) return@hasAssignmentForClass
            result.onSuccess { hasAssignment ->
                val destination = if (hasAssignment) AddStudentsFragment() else AssignTeacherFragment()
                (requireActivity() as MainActivity).showFragment(destination)
            }.onFailure {
                toast(it.message ?: "Không kiểm tra được phân công của lớp")
                (requireActivity() as MainActivity).showFragment(AddStudentsFragment())
            }
        }
    }

    private fun readCsv(uri: Uri) {
        val classId = AppSession.selectedClassId
        if (classId.isNullOrBlank()) {
            toast("Hãy tạo hoặc chọn lớp trước")
            return
        }
        val fileName = queryFileName(uri)
        if (fileName.endsWith(".xls", true) && !fileName.endsWith(".xlsx", true)) {
            toast("Định dạng .xls cũ chưa được hỗ trợ. Hãy lưu thành .xlsx hoặc CSV UTF-8")
            return
        }
        runCatching {
            val rows = if (fileName.endsWith(".xlsx", true)) {
                requireContext().contentResolver.openInputStream(uri)?.use(XlsxReader::read)
                    ?: error("Không thể đọc tệp Excel")
            } else {
                val lines = requireContext().contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                        reader.readLines().filter { it.isNotBlank() }
                    } ?: error("Không thể đọc tệp")
                val delimiter = if (lines.firstOrNull().orEmpty().count { it == ';' } >
                    lines.firstOrNull().orEmpty().count { it == ',' }) ';' else ','
                lines.map { parseCsvLine(it, delimiter) }
            }
            require(rows.size >= 2) { "Tệp phải có dòng tiêu đề và ít nhất một sinh viên" }
            val headers = rows.first().map(::normalizeHeader)
            val codeIndex = findHeader(headers, "masinhvien", "masv", "studentcode")
            val nameIndex = findHeader(headers, "hoten", "tensinhvien", "fullname")
            require(codeIndex >= 0 && nameIndex >= 0) {
                "Thiếu cột Mã sinh viên hoặc Họ tên"
            }
            val birthIndex = findHeader(headers, "ngaysinh", "dateofbirth")
            val genderIndex = findHeader(headers, "gioitinh", "gender")
            val emailIndex = findHeader(headers, "email")
            val phoneIndex = findHeader(headers, "sodienthoai", "sdt", "phone")
            val addressIndex = findHeader(headers, "diachi", "address")
            rows.drop(1).mapIndexedNotNull { rowIndex, cells ->
                val code = cells.valueAt(codeIndex).trim()
                val name = cells.valueAt(nameIndex).trim()
                if (code.isBlank() && name.isBlank()) null
                else {
                    require(code.isNotBlank() && name.isNotBlank()) {
                        "Dòng ${rowIndex + 2} thiếu mã sinh viên hoặc họ tên"
                    }
                    val birthDate = cells.valueAt(birthIndex).trim()
                    StudentDataValidator.validateBirthDate(birthDate)?.let { message ->
                        error("Dòng ${rowIndex + 2}: $message")
                    }
                    val rawGender = cells.valueAt(genderIndex).trim()
                    val gender = StudentDataValidator.normalizeGender(rawGender)
                    require(gender != null) {
                        "Dòng ${rowIndex + 2}: giới tính chỉ được ghi Nam, Nữ hoặc Khác"
                    }
                    Student(
                        studentCode = code,
                        fullName = name,
                        dateOfBirth = birthDate,
                        gender = gender,
                        email = cells.valueAt(emailIndex).trim(),
                        phone = cells.valueAt(phoneIndex).trim(),
                        address = cells.valueAt(addressIndex).trim(),
                        facultyId = academicFacultyId,
                        major = academicMajor,
                        classId = classId,
                        teacherUids = listOf(assignedTeacherUid).filter(String::isNotBlank)
                    )
                }
            }
        }.onSuccess { students ->
            parsedStudents = students
            continueButton.isEnabled = students.isNotEmpty()
            resultView.setBackgroundResource(R.drawable.bg_success)
            resultView.setTextColor(requireContext().getColor(R.color.green_600))
            resultView.text = "  KIỂM TRA HOÀN TẤT\n\n${students.size} dòng hợp lệ • Sẵn sàng lưu dữ liệu"
        }.onFailure {
            parsedStudents = emptyList()
            continueButton.isEnabled = false
            resultView.setBackgroundResource(R.drawable.bg_card)
            resultView.setTextColor(requireContext().getColor(R.color.text_secondary))
            resultView.text = "Không thể đọc $fileName\n${it.message}"
            toast(it.message ?: "Tệp danh sách không hợp lệ")
        }
    }

    private fun queryFileName(uri: Uri): String {
        requireContext().contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) return cursor.getString(0).orEmpty()
            }
        return uri.lastPathSegment.orEmpty()
    }

    private fun normalizeHeader(value: String): String = Normalizer.normalize(
        value.removePrefix("\uFEFF"), Normalizer.Form.NFD
    ).replace("\\p{M}+".toRegex(), "")
        .lowercase()
        .replace("[^a-z0-9]".toRegex(), "")

    private fun findHeader(headers: List<String>, vararg names: String): Int =
        headers.indexOfFirst { it in names }

    private fun List<String>.valueAt(index: Int): String =
        if (index >= 0 && index < size) this[index] else ""

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val cells = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            when {
                char == '"' && quoted && index + 1 < line.length && line[index + 1] == '"' -> {
                    current.append('"')
                    index++
                }
                char == '"' -> quoted = !quoted
                char == delimiter && !quoted -> {
                    cells += current.toString()
                    current.clear()
                }
                else -> current.append(char)
            }
            index++
        }
        cells += current.toString()
        return cells
    }

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
