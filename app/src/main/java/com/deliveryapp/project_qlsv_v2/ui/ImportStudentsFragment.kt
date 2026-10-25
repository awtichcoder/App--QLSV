package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R

class ImportStudentsFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_import_students, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        view.findViewById<View>(R.id.btnChooseFile).setOnClickListener {
            Toast.makeText(requireContext(), "Đã đọc danh_sach_CNTT22A.xlsx: 52 dòng hợp lệ", Toast.LENGTH_SHORT).show()
        }
        view.findViewById<View>(R.id.btnContinueAssign).setOnClickListener {
            (requireActivity() as MainActivity).showFragment(AssignTeacherFragment())
        }
    }
}
