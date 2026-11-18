package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.model.SchoolClass
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

class CreateClassFragment : Fragment() {
    private val editingClassId: String
        get() = arguments?.getString(ARG_CLASS_ID).orEmpty()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_create_class, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        val title = view.findViewById<TextView>(R.id.tvClassFormTitle)
        val codeField = view.findViewById<EditText>(R.id.edtClassCode)
        val nameField = view.findViewById<EditText>(R.id.edtClassName)
        val cohortField = view.findViewById<EditText>(R.id.edtCohort)
        val semesterField = view.findViewById<EditText>(R.id.edtSemester)
        val departmentSpinner = view.findViewById<Spinner>(R.id.spinnerDepartment)
        val dayField = view.findViewById<EditText>(R.id.edtClassDay)
        val periodField = view.findViewById<EditText>(R.id.edtClassPeriod)
        val roomField = view.findViewById<EditText>(R.id.edtClassRoom)
        val startWeekField = view.findViewById<EditText>(R.id.edtClassStartWeek)
        val endWeekField = view.findViewById<EditText>(R.id.edtClassEndWeek)
        val departments = resources.getStringArray(R.array.departments).toList()
        val isEditing = editingClassId.isNotBlank()
        val classToken = UUID.randomUUID().toString().take(4).uppercase(Locale.ROOT)
        var generatedName = ""

        fun refreshClassSuggestions(department: String) {
            if (isEditing || department.isBlank()) return

            val previousName = generatedName
            val nextCode = "${departmentPrefix(department)}-${LocalDate.now().year}-$classToken"
            val nextName = "$department - $nextCode"
            val currentName = nameField.text.toString().trim()
            val replaceName = currentName.isBlank() || currentName == previousName

            codeField.setText(nextCode)
            if (replaceName) nameField.setText(nextName)
            generatedName = nextName
        }

        departmentSpinner.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            departments
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        departmentSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, selected: View?, position: Int, id: Long) {
                refreshClassSuggestions(departments.getOrNull(position).orEmpty())
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        val saveButton = view.findViewById<Button>(R.id.btnSaveAndContinue)
        if (isEditing) {
            title.text = "Sửa lớp học"
            saveButton.text = "Lưu thay đổi"
            saveButton.isEnabled = false
            FirebaseRepository.loadClass(editingClassId) { result ->
                if (!isAdded) return@loadClass
                result.onSuccess { schoolClass ->
                    codeField.setText(schoolClass.classCode)
                    nameField.setText(schoolClass.className)
                    cohortField.setText(schoolClass.cohort)
                    semesterField.setText(schoolClass.semester)
                    val position = departments.indexOf(schoolClass.department).takeIf { it >= 0 } ?: 0
                    departmentSpinner.setSelection(position)
                    dayField.setText(schoolClass.dayOfWeek)
                    periodField.setText(schoolClass.studyPeriod)
                    roomField.setText(schoolClass.room)
                    startWeekField.setText(schoolClass.startWeek.toString())
                    endWeekField.setText(schoolClass.endWeek.toString())
                    AppSession.selectedSubjectId = schoolClass.subjectId
                    AppSession.selectedSubjectName = schoolClass.subjectName
                    saveButton.isEnabled = true
                }.onFailure {
                    toast(it.message ?: "Không tải được lớp")
                    parentFragmentManager.popBackStack()
                }
            }
        }

        saveButton.setOnClickListener {
            val code = codeField.text.toString().trim()
            val name = nameField.text.toString().trim()
            val cohort = cohortField.text.toString().trim()
            val semester = semesterField.text.toString().trim()
            val department = departmentSpinner.selectedItem?.toString().orEmpty()
            val subjectId = AppSession.selectedSubjectId.orEmpty()
            val startWeek = startWeekField.text.toString().toIntOrNull()
            val endWeek = endWeekField.text.toString().toIntOrNull()
            if (code.isBlank() || name.isBlank() || department.isBlank() || subjectId.isBlank()) {
                toast("Vui lòng chọn Khoa → Môn học trước, sau đó nhập đủ thông tin lớp")
                return@setOnClickListener
            }
            if (startWeek == null || endWeek == null || startWeek !in 1..53 || endWeek !in 1..53 || startWeek > endWeek) {
                toast("Tuần học phải từ 1 đến 53 và tuần bắt đầu không được sau tuần kết thúc")
                return@setOnClickListener
            }
            saveButton.isEnabled = false
            FirebaseRepository.loadSubject(subjectId) { subjectResult ->
                if (!isAdded) return@loadSubject
                subjectResult.onSuccess { subject ->
                    val schoolClass = SchoolClass(
                        classId = editingClassId,
                        classCode = code,
                        className = name,
                        cohort = cohort,
                        semester = semester,
                        academicYear = semester.substringAfter("•", semester).trim(),
                        facultyId = subject.facultyId,
                        subjectId = subject.subjectId,
                        subjectName = subject.subjectName,
                        department = department,
                        dayOfWeek = dayField.text.toString().trim(),
                        studyPeriod = periodField.text.toString().trim(),
                        room = roomField.text.toString().trim(),
                        startWeek = startWeek,
                        endWeek = endWeek
                    )
                    val callback: (Result<Unit>) -> Unit = { result ->
                        if (isAdded) {
                            saveButton.isEnabled = true
                            result.onSuccess {
                                if (isEditing) {
                                    toast("Đã cập nhật lớp $code")
                                    parentFragmentManager.popBackStack()
                                } else {
                                    toast("Đã tạo lớp $code")
                                    (requireActivity() as MainActivity).showFragment(AddStudentsFragment())
                                }
                            }.onFailure { toast(it.message ?: "Không thể lưu lớp") }
                        }
                    }
                    if (isEditing) FirebaseRepository.updateClass(schoolClass, callback)
                    else FirebaseRepository.createClass(schoolClass, callback)
                }.onFailure {
                    saveButton.isEnabled = true
                    toast(it.message ?: "Không tải được môn học")
                }
            }
        }
    }

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()

    private fun departmentPrefix(department: String): String = when (department) {
        "Công nghệ thông tin" -> "CNTT"
        "Kỹ thuật phần mềm" -> "KTPM"
        "Hệ thống thông tin" -> "HTTT"
        "An toàn thông tin" -> "ATTT"
        "Khoa học máy tính" -> "KHMT"
        else -> "LOP"
    }

    companion object {
        private const val ARG_CLASS_ID = "classId"

        fun newInstance(classId: String) = CreateClassFragment().apply {
            arguments = Bundle().apply { putString(ARG_CLASS_ID, classId) }
        }
    }
}
