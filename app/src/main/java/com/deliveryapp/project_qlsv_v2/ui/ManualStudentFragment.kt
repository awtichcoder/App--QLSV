package com.deliveryapp.project_qlsv_v2.ui

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.StudentDataValidator
import com.deliveryapp.project_qlsv_v2.data.model.Student
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ManualStudentFragment : Fragment() {
    private val editingStudentId: String
        get() = arguments?.getString(ARG_STUDENT_ID).orEmpty()
    private var editingClassId: String = ""
    private var academicFacultyId: String = ""
    private var academicMajor: String = ""
    private var assignedTeacherUid: String = ""

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_manual_student, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }

        val title = view.findViewById<TextView>(R.id.tvStudentFormTitle)
        val codeField = view.findViewById<EditText>(R.id.edtStudentCode)
        val nameField = view.findViewById<EditText>(R.id.edtStudentName)
        val birthDateField = view.findViewById<EditText>(R.id.edtStudentBirthDate)
        val genderSpinner = view.findViewById<Spinner>(R.id.spinnerStudentGender)
        val emailField = view.findViewById<EditText>(R.id.edtStudentEmail)
        emailField.isEnabled = false
        emailField.hint = "Hệ thống tự sinh khi lưu sinh viên"
        val phoneField = view.findViewById<EditText>(R.id.edtStudentPhone)
        val addressField = view.findViewById<EditText>(R.id.edtStudentAddress)
        val genders = resources.getStringArray(R.array.student_genders).toList()
        genderSpinner.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            genders
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        birthDateField.setOnClickListener { showDatePicker(birthDateField) }

        val saveAnotherButton = view.findViewById<Button>(R.id.btnSaveAnother)
        val continueButton = view.findViewById<Button>(R.id.btnContinueAssign)
        saveAnotherButton.setOnClickListener { saveStudent(view, false) }
        continueButton.setOnClickListener { saveStudent(view, true) }

        val isEditing = editingStudentId.isNotBlank()
        if (isEditing) {
            title.text = "Sửa sinh viên"
            saveAnotherButton.visibility = View.GONE
            continueButton.text = "Lưu thay đổi"
            continueButton.isEnabled = false
            codeField.isEnabled = false
            FirebaseRepository.loadStudent(editingStudentId) { result ->
                if (!isAdded) return@loadStudent
                result.onSuccess { student ->
                    editingClassId = student.classId
                    academicFacultyId = student.facultyId
                    academicMajor = student.major
                    codeField.setText(student.studentCode)
                    nameField.setText(student.fullName)
                    birthDateField.setText(student.dateOfBirth)
                    val genderPosition = genders.indexOf(student.gender).takeIf { it >= 0 } ?: 0
                    genderSpinner.setSelection(genderPosition)
                    emailField.setText(student.email)
                    phoneField.setText(student.phone)
                    addressField.setText(student.address)
                    continueButton.isEnabled = true
                }.onFailure {
                    toast(it.message ?: "Không tải được sinh viên")
                    parentFragmentManager.popBackStack()
                }
            }
        } else {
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
                            "Hoàn tất & phân công giảng viên  →"
                        }
                    }
                }
            }
        }
    }

    private fun saveStudent(view: View, continueAfter: Boolean) {
        val codeField = view.findViewById<EditText>(R.id.edtStudentCode)
        val nameField = view.findViewById<EditText>(R.id.edtStudentName)
        val birthDateField = view.findViewById<EditText>(R.id.edtStudentBirthDate)
        val genderSpinner = view.findViewById<Spinner>(R.id.spinnerStudentGender)
        val emailField = view.findViewById<EditText>(R.id.edtStudentEmail)
        val phoneField = view.findViewById<EditText>(R.id.edtStudentPhone)
        val addressField = view.findViewById<EditText>(R.id.edtStudentAddress)
        val isEditing = editingStudentId.isNotBlank()
        val classId = if (isEditing) editingClassId else AppSession.selectedClassId.orEmpty()
        val code = codeField.text.toString().trim()
        val name = nameField.text.toString().trim()
        val birthDate = birthDateField.text.toString().trim()
        val gender = genderSpinner.selectedItem?.toString().orEmpty()
        if (classId.isBlank()) {
            toast("Hãy tạo hoặc chọn lớp trước")
            return
        }
        if (code.isBlank() || name.isBlank() || birthDate.isBlank() || gender.isBlank()) {
            toast("Vui lòng nhập mã, họ tên, ngày sinh và giới tính")
            return
        }
        StudentDataValidator.validateBirthDate(birthDate)?.let {
            toast(it)
            return
        }

        val clickedButtonId = if (continueAfter) R.id.btnContinueAssign else R.id.btnSaveAnother
        val button = view.findViewById<Button>(clickedButtonId)
        button.isEnabled = false
        val student = Student(
            studentId = editingStudentId,
            studentCode = code,
            fullName = name,
            dateOfBirth = birthDate,
            gender = gender,
            email = emailField.text.toString().trim(),
            phone = phoneField.text.toString().trim(),
            address = addressField.text.toString().trim(),
            facultyId = academicFacultyId,
            major = academicMajor,
            classId = classId,
            teacherUids = listOf(assignedTeacherUid).filter(String::isNotBlank)
        )
        val callback: (Result<Unit>) -> Unit = { result ->
            if (isAdded) {
                button.isEnabled = true
                result.onSuccess {
                    if (isEditing) {
                        toast("Đã cập nhật sinh viên $name")
                        parentFragmentManager.popBackStack()
                    } else {
                        toast("Đã thêm sinh viên $name")
                        if (continueAfter) navigateAfterSave(classId)
                        else clearForm(view)
                    }
                }.onFailure { toast(it.message ?: "Không thể lưu sinh viên") }
            }
        }
        if (isEditing) FirebaseRepository.updateStudent(student, callback)
        else FirebaseRepository.addStudent(student, callback)
    }

    private fun clearForm(view: View) {
        view.findViewById<EditText>(R.id.edtStudentCode).text.clear()
        view.findViewById<EditText>(R.id.edtStudentName).text.clear()
        view.findViewById<EditText>(R.id.edtStudentBirthDate).text.clear()
        view.findViewById<EditText>(R.id.edtStudentEmail).text.clear()
        view.findViewById<EditText>(R.id.edtStudentPhone).text.clear()
        view.findViewById<EditText>(R.id.edtStudentAddress).text.clear()
        view.findViewById<Spinner>(R.id.spinnerStudentGender).setSelection(0)
        view.findViewById<EditText>(R.id.edtStudentCode).requestFocus()
    }

    private fun showDatePicker(field: EditText) {
        val formatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply { isLenient = false }
        val selected = Calendar.getInstance().apply { add(Calendar.YEAR, -18) }
        runCatching { formatter.parse(field.text.toString()) }.getOrNull()?.let { selected.time = it }
        val dialog = DatePickerDialog(
            requireContext(),
            { _, year, month, day ->
                field.setText(String.format(Locale.getDefault(), "%02d/%02d/%04d", day, month + 1, year))
            },
            selected.get(Calendar.YEAR),
            selected.get(Calendar.MONTH),
            selected.get(Calendar.DAY_OF_MONTH)
        )
        dialog.show()
    }

    private fun navigateAfterSave(classId: String) {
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

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()

    companion object {
        private const val ARG_STUDENT_ID = "studentId"

        fun newInstance(studentId: String) = ManualStudentFragment().apply {
            arguments = Bundle().apply { putString(ARG_STUDENT_ID, studentId) }
        }
    }
}
