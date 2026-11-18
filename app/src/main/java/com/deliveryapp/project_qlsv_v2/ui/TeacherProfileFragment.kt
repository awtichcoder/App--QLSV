package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository

class TeacherProfileFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_teacher_profile, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        val profile = AppSession.currentUser
        val name = view.findViewById<EditText>(R.id.edtTeacherName)
        val phone = view.findViewById<EditText>(R.id.edtTeacherPhone)
        name.setText(profile?.fullName.orEmpty())
        phone.setText(profile?.phoneNumber.orEmpty())
        view.findViewById<TextView>(R.id.tvTeacherIdentity).text =
            "${profile?.teacherCode.orEmpty()} • ${profile?.email.orEmpty()}\n${profile?.department.orEmpty()}"
        view.findViewById<View>(R.id.btnSaveTeacherProfile).setOnClickListener {
            FirebaseRepository.updateCurrentUserProfile(name.text.toString(), phone.text.toString()) { result ->
                if (!isAdded) return@updateCurrentUserProfile
                result.onSuccess { toast("Đã cập nhật hồ sơ") }
                    .onFailure { toast(it.message ?: "Không thể cập nhật") }
            }
        }
        view.findViewById<View>(R.id.btnTeacherChangePassword).setOnClickListener { showPasswordDialog() }
    }

    private fun showPasswordDialog() {
        val fields = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 8, 48, 0)
            listOf("Mật khẩu hiện tại", "Mật khẩu mới", "Nhập lại mật khẩu mới").forEach { label ->
                addView(EditText(context).apply {
                    hint = label
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                }, LinearLayout.LayoutParams(-1, -2))
            }
        }
        AlertDialog.Builder(requireContext()).setTitle("Đổi mật khẩu")
            .setView(fields).setNegativeButton("Hủy", null)
            .setPositiveButton("Đổi mật khẩu") { _, _ ->
                val oldPassword = (fields.getChildAt(0) as EditText).text.toString()
                val newPassword = (fields.getChildAt(1) as EditText).text.toString()
                val confirm = (fields.getChildAt(2) as EditText).text.toString()
                if (newPassword != confirm) toast("Mật khẩu nhập lại không khớp")
                else FirebaseRepository.changeCurrentPassword(oldPassword, newPassword) { result ->
                    if (!isAdded) return@changeCurrentPassword
                    result.onSuccess { toast("Đã đổi mật khẩu") }
                        .onFailure { toast(it.message ?: "Không thể đổi mật khẩu") }
                }
            }.show()
    }

    private fun toast(message: String) = Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
