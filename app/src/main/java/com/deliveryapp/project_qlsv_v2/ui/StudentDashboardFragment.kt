package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import android.text.InputType
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository

class StudentDashboardFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_student_dashboard, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        val activity = requireActivity() as MainActivity
        FirebaseRepository.loadStudent(AppSession.selectedStudentId.orEmpty()) { result ->
            if (!isAdded) return@loadStudent
            result.onSuccess { student ->
                view.findViewById<TextView>(R.id.tvStudentWelcome).text = "Xin chào, ${student.fullName}"
                view.findViewById<TextView>(R.id.tvStudentSummary).text =
                    "${student.studentCode} • ${student.major.ifBlank { "Chưa cập nhật ngành" }}"
            }
        }
        view.findViewById<View>(R.id.btnStudentSchedule).setOnClickListener {
            activity.showFragment(TimetableFragment.newInstance(false))
        }
        view.findViewById<View>(R.id.btnStudentResults).setOnClickListener {
            activity.showFragment(StudentResultsFragment())
        }
        view.findViewById<View>(R.id.btnStudentProfile).setOnClickListener {
            activity.showFragment(StudentProfileFragment.newInstance(readOnly = true))
        }
        view.findViewById<View>(R.id.btnStudentContact).setOnClickListener { showContactDialog() }
        view.findViewById<View>(R.id.btnStudentChangePassword).setOnClickListener { showPasswordDialog() }
        view.findViewById<View>(R.id.btnStudentLogout).setOnClickListener {
            FirebaseRepository.signOut()
            activity.showRootFragment(LoginFragment())
        }
    }

    private fun showContactDialog() {
        val fields = fields("Số điện thoại", "Địa chỉ")
        val phone = fields.getChildAt(0) as EditText
        phone.inputType = InputType.TYPE_CLASS_PHONE
        val address = fields.getChildAt(1) as EditText
        AlertDialog.Builder(requireContext()).setTitle("Cập nhật thông tin liên hệ")
            .setView(fields).setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                FirebaseRepository.updateCurrentStudentContact(phone.text.toString(), address.text.toString()) { result ->
                    if (!isAdded) return@updateCurrentStudentContact
                    result.onSuccess { toast("Đã cập nhật thông tin") }
                        .onFailure { toast(it.message ?: "Không thể cập nhật") }
                }
            }.show()
    }

    private fun showPasswordDialog() {
        val fields = fields("Mật khẩu hiện tại", "Mật khẩu mới", "Nhập lại mật khẩu mới")
        (0 until fields.childCount).forEach { index ->
            (fields.getChildAt(index) as EditText).inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        AlertDialog.Builder(requireContext()).setTitle("Đổi mật khẩu")
            .setView(fields).setNegativeButton("Hủy", null)
            .setPositiveButton("Đổi mật khẩu") { _, _ ->
                val oldPassword = (fields.getChildAt(0) as EditText).text.toString()
                val newPassword = (fields.getChildAt(1) as EditText).text.toString()
                val confirm = (fields.getChildAt(2) as EditText).text.toString()
                if (newPassword != confirm) {
                    toast("Mật khẩu nhập lại không khớp")
                } else {
                    FirebaseRepository.changeCurrentPassword(oldPassword, newPassword) { result ->
                        if (!isAdded) return@changeCurrentPassword
                        result.onSuccess { toast("Đã đổi mật khẩu") }
                            .onFailure { toast(it.message ?: "Không thể đổi mật khẩu") }
                    }
                }
            }.show()
    }

    private fun fields(vararg hints: String) = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(48, 8, 48, 0)
        hints.forEach { label ->
            addView(EditText(context).apply { hint = label }, LinearLayout.LayoutParams(-1, -2))
        }
    }

    private fun toast(message: String) = Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
