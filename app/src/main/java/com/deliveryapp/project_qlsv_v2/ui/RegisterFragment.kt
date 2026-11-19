package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Toast
import android.widget.ArrayAdapter
import android.widget.Spinner
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.model.Faculty
import com.google.firebase.firestore.ListenerRegistration

class RegisterFragment : Fragment() {
    private var facultyRegistration: ListenerRegistration? = null
    private var faculties = emptyList<Faculty>()
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_register, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        val fullNameField = view.findViewById<EditText>(R.id.edtFullName)
        val emailField = view.findViewById<EditText>(R.id.edtRegisterEmail)
        val phoneField = view.findViewById<EditText>(R.id.edtRegisterPhone)
        val passwordField = view.findViewById<EditText>(R.id.edtRegisterPassword)
        val facultySpinner = view.findViewById<Spinner>(R.id.spinnerRegisterFaculty)
        facultyRegistration = FirebaseRepository.observeFaculties(
            onChange = { values ->
                faculties = values
                facultySpinner.adapter = ArrayAdapter(
                    requireContext(), android.R.layout.simple_spinner_item,
                    values.map { it.facultyName }.ifEmpty { listOf("Chưa có khoa — liên hệ Admin") }
                ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            },
            onError = { toast(it.message ?: "Không tải được danh sách khoa") }
        )
        val terms = view.findViewById<CheckBox>(R.id.cbTerms)
        val submitButton = view.findViewById<Button>(R.id.btnSubmitRegister)

        submitButton.setOnClickListener {
            val fullName = fullNameField.text.toString().trim()
            val email = emailField.text.toString().trim()
            val phone = phoneField.text.toString().trim()
            val password = passwordField.text.toString()
            val faculty = faculties.getOrNull(facultySpinner.selectedItemPosition)
            when {
                fullName.isBlank() || email.isBlank() || phone.isBlank() || password.isBlank() ->
                    toast("Vui lòng nhập đầy đủ thông tin")
                !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() -> toast("Email không hợp lệ")
                phone.length < 9 || !phone.all { it.isDigit() || it == '+' } -> toast("Số điện thoại không hợp lệ")
                password.length < 6 -> toast("Mật khẩu phải có ít nhất 6 ký tự")
                faculty == null -> toast("Hệ thống chưa có khoa để đăng ký")
                !terms.isChecked -> toast("Bạn cần đồng ý với điều khoản sử dụng")
                else -> {
                    submitButton.isEnabled = false
                    submitButton.text = "Đang gửi..."
                    FirebaseRepository.registerTeacher(
                        fullName, email, phone, password,
                        faculty.facultyId, faculty.facultyName
                    ) { result ->
                        if (!isAdded) return@registerTeacher
                        submitButton.isEnabled = true
                        submitButton.text = "Gửi yêu cầu đăng ký"
                        result.onSuccess {
                            toast("Đã đăng ký. Hãy chờ quản trị viên duyệt tài khoản")
                            parentFragmentManager.popBackStack()
                        }.onFailure { toast(it.message ?: "Đăng ký thất bại") }
                    }
                }
            }
        }
    }

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()

    override fun onDestroyView() {
        facultyRegistration?.remove()
        facultyRegistration = null
        super.onDestroyView()
    }
}
