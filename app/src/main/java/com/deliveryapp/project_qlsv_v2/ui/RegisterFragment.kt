package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository

class RegisterFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_register, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        val fullNameField = view.findViewById<EditText>(R.id.edtFullName)
        val emailField = view.findViewById<EditText>(R.id.edtRegisterEmail)
        val phoneField = view.findViewById<EditText>(R.id.edtRegisterPhone)
        val passwordField = view.findViewById<EditText>(R.id.edtRegisterPassword)
        val terms = view.findViewById<CheckBox>(R.id.cbTerms)
        val submitButton = view.findViewById<Button>(R.id.btnSubmitRegister)

        submitButton.setOnClickListener {
            val fullName = fullNameField.text.toString().trim()
            val email = emailField.text.toString().trim()
            val phone = phoneField.text.toString().trim()
            val password = passwordField.text.toString()
            when {
                fullName.isBlank() || email.isBlank() || phone.isBlank() || password.isBlank() ->
                    toast("Vui lòng nhập đầy đủ thông tin")
                password.length < 6 -> toast("Mật khẩu phải có ít nhất 6 ký tự")
                !terms.isChecked -> toast("Bạn cần đồng ý với điều khoản sử dụng")
                else -> {
                    submitButton.isEnabled = false
                    submitButton.text = "Đang gửi..."
                    FirebaseRepository.registerTeacher(fullName, email, phone, password) { result ->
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
}
