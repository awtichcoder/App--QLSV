package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.google.android.material.textfield.TextInputEditText

class CreateClassFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_create_class, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        view.findViewById<View>(R.id.btnSaveAndContinue).setOnClickListener {
            val code = view.findViewById<TextInputEditText>(R.id.edtClassCode).text.toString().trim()
            val name = view.findViewById<TextInputEditText>(R.id.edtClassName).text.toString().trim()
            if (code.isBlank() || name.isBlank()) {
                Toast.makeText(requireContext(), "Vui lòng nhập mã và tên lớp", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(requireContext(), "Đã tạo lớp $code", Toast.LENGTH_SHORT).show()
                (requireActivity() as MainActivity).showFragment(AddStudentsFragment())
            }
        }
    }
}
