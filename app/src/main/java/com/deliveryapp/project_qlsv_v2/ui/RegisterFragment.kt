package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.R

class RegisterFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_register, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        view.findViewById<View>(R.id.btnSubmitRegister).setOnClickListener {
            Toast.makeText(requireContext(), "Đã gửi yêu cầu đăng ký để quản trị viên duyệt", Toast.LENGTH_SHORT).show()
            parentFragmentManager.popBackStack()
        }
    }
}
