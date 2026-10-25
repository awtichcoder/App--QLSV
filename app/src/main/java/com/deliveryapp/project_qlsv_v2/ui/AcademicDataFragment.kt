package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.InfoAdapter
import com.deliveryapp.project_qlsv_v2.model.InfoItem

class AcademicDataFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_academic_data, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        view.findViewById<RecyclerView>(R.id.rvAcademicData).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = InfoAdapter(listOf(
                InfoItem("22A", "CNTT22A", "2022–2026 • 42 sinh viên", "Đang học"),
                InfoItem("22B", "CNTT22B", "2022–2026 • 38 sinh viên", "Đang học"),
                InfoItem("23A", "CNTT23A", "2023–2027 • 41 sinh viên", "Đang học")
            )) { (requireActivity() as MainActivity).showFragment(AddStudentsFragment()) }
        }
    }
}
