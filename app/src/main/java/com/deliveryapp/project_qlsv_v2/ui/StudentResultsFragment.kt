package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.InfoAdapter
import com.deliveryapp.project_qlsv_v2.model.InfoItem

class StudentResultsFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_student_results, container, false)
    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        view.findViewById<RecyclerView>(R.id.rvResults).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = InfoAdapter(listOf(
                InfoItem("DB", "Cơ sở dữ liệu", "3 tín chỉ • GV Lê Mai Anh", "8.3"),
                InfoItem("AI", "Trí tuệ nhân tạo", "3 tín chỉ • GV Trần Hoàng", "9.1"),
                InfoItem("OS", "Hệ điều hành", "3 tín chỉ • GV Phạm Minh", "7.4")
            ))
        }
    }
}
