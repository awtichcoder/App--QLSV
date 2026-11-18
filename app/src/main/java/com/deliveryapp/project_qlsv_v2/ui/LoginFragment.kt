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
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.model.AccountStatus
import com.deliveryapp.project_qlsv_v2.data.model.Roles

class LoginFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_login, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        val emailField = view.findViewById<EditText>(R.id.edtLoginEmail)
        val passwordField = view.findViewById<EditText>(R.id.edtLoginPassword)
        val loginButton = view.findViewById<Button>(R.id.btnLogin)

        loginButton.setOnClickListener {
            val email = emailField.text.toString().trim()
            val password = passwordField.text.toString()
            if (email.isBlank() || password.isBlank()) {
                toast("Vui lòng nhập email và mật khẩu")
                return@setOnClickListener
            }
            loginButton.isEnabled = false
            loginButton.text = "Đang đăng nhập..."
            FirebaseRepository.login(email, password) { result ->
                if (!isAdded) return@login
                loginButton.isEnabled = true
                loginButton.text = "Đăng nhập"
                result.onSuccess { profile ->
                    when (profile.status) {
                        AccountStatus.PENDING -> {
                            FirebaseRepository.signOut()
                            toast("Tài khoản đang chờ quản trị viên duyệt")
                        }
                        AccountStatus.LOCKED -> {
                            FirebaseRepository.signOut()
                            toast("Tài khoản đã bị khóa")
                        }
                        AccountStatus.APPROVED -> {
                            val destination = when (profile.role) {
                                Roles.ADMIN -> AdminDashboardFragment()
                                Roles.TEACHER -> GradebookFragment()
                                Roles.STUDENT -> {
                                    if (profile.studentId.isBlank()) {
                                        FirebaseRepository.signOut()
                                        toast("Tài khoản sinh viên chưa liên kết hồ sơ")
                                        return@onSuccess
                                    }
                                    AppSession.selectedStudentId = profile.studentId
                                    StudentDashboardFragment()
                                }
                                else -> {
                                    FirebaseRepository.signOut()
                                    toast("Vai trò tài khoản không hợp lệ")
                                    return@onSuccess
                                }
                            }
                            (requireActivity() as MainActivity).showRootFragment(destination)
                        }
                        else -> {
                            FirebaseRepository.signOut()
                            toast("Trạng thái tài khoản không hợp lệ")
                        }
                    }
                }.onFailure { toast(it.message ?: "Đăng nhập thất bại") }
            }
        }

        view.findViewById<View>(R.id.btnRegister).setOnClickListener {
            (requireActivity() as MainActivity).showFragment(RegisterFragment())
        }

        view.findViewById<View>(R.id.btnForgotPassword).setOnClickListener {
            val email = emailField.text.toString().trim()
            if (email.isBlank()) {
                toast("Nhập email trước khi yêu cầu đặt lại mật khẩu")
            } else {
                FirebaseRepository.sendPasswordReset(email) { result ->
                    if (!isAdded) return@sendPasswordReset
                    result.onSuccess { toast("Đã gửi email đặt lại mật khẩu") }
                        .onFailure { toast(it.message ?: "Không thể gửi email") }
                }
            }
        }
    }

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
