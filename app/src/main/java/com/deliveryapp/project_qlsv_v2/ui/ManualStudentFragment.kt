package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.model.Student

class ManualStudentFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_manual_student, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        view.findViewById<View>(R.id.btnSaveAnother).setOnClickListener { saveStudent(view, false) }
        val continueButton = view.findViewById<Button>(R.id.btnContinueAssign)
        continueButton.setOnClickListener {
            saveStudent(view, true)
        }
        AppSession.selectedClassId?.let { classId ->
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

    private fun saveStudent(view: View, continueAfter: Boolean) {
        val codeField = view.findViewById<EditText>(R.id.edtStudentCode)
        val nameField = view.findViewById<EditText>(R.id.edtStudentName)
        val birthDateField = view.findViewById<EditText>(R.id.edtStudentBirthDate)
        val emailField = view.findViewById<EditText>(R.id.edtStudentEmail)
        val phoneField = view.findViewById<EditText>(R.id.edtStudentPhone)
        val classId = AppSession.selectedClassId
        val code = codeField.text.toString().trim()
        val name = nameField.text.toString().trim()
        if (classId.isNullOrBlank()) {
            toast("Hãy tạo hoặc chọn lớp trước")
            return
        }
        if (code.isBlank() || name.isBlank()) {
            toast("Vui lòng nhập mã sinh viên và họ tên")
            return
        }
        val clickedButtonId = if (continueAfter) R.id.btnContinueAssign else R.id.btnSaveAnother
        val button = view.findViewById<Button>(clickedButtonId)
        button.isEnabled = false
        FirebaseRepository.addStudent(Student(
            studentCode = code,
            fullName = name,
            dateOfBirth = birthDateField.text.toString().trim(),
            email = emailField.text.toString().trim(),
            phone = phoneField.text.toString().trim(),
            classId = classId
        )) { result ->
            if (!isAdded) return@addStudent
            button.isEnabled = true
            result.onSuccess {
                toast("Đã thêm sinh viên $name")
                if (continueAfter) {
                    navigateAfterSave(classId)
                } else {
                    codeField.text.clear()
                    nameField.text.clear()
                    emailField.text.clear()
                    phoneField.text.clear()
                    codeField.requestFocus()
                }
            }.onFailure { toast(it.message ?: "Không thể lưu sinh viên") }
        }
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
}
