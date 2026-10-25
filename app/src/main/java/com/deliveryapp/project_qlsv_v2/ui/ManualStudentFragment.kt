package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R

class ManualStudentFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_manual_student, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        view.findViewById<View>(R.id.btnSaveAnother).setOnClickListener {
            Toast.makeText(requireContext(), "Đã lưu sinh viên, có thể nhập em tiếp theo", Toast.LENGTH_SHORT).show()
        }
        view.findViewById<View>(R.id.btnContinueAssign).setOnClickListener {
            (requireActivity() as MainActivity).showFragment(AssignTeacherFragment())
        }
    }
}
