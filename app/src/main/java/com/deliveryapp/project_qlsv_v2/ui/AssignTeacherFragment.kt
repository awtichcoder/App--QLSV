package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R

class AssignTeacherFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_assign_teacher, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        view.findViewById<View>(R.id.btnComplete).setOnClickListener {
            Toast.makeText(requireContext(), "Phân công giảng viên thành công", Toast.LENGTH_SHORT).show()
            (requireActivity() as MainActivity).showFragment(AdminDashboardFragment())
        }
    }
}
