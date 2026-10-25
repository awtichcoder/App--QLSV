package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.StatAdapter
import com.deliveryapp.project_qlsv_v2.model.StatItem

class AdminDashboardFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_admin_dashboard, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<RecyclerView>(R.id.rvStats).apply {
            layoutManager = GridLayoutManager(requireContext(), 2)
            adapter = StatAdapter(
                listOf(
                    StatItem("1.452", "Sinh viên"),
                    StatItem("86", "Giảng viên"),
                    StatItem("42", "Lớp học"),
                    StatItem("28", "Môn học")
                )
            )
        }

        val activity = requireActivity() as MainActivity
        view.findViewById<View>(R.id.btnCreateClass).setOnClickListener {
            activity.showFragment(CreateClassFragment())
        }
        view.findViewById<View>(R.id.btnStudents).setOnClickListener {
            activity.showFragment(AddStudentsFragment())
        }
        view.findViewById<View>(R.id.btnAccounts).setOnClickListener {
            activity.showFragment(AccountsFragment())
        }
        view.findViewById<View>(R.id.btnAcademicData).setOnClickListener {
            activity.showFragment(AcademicDataFragment())
        }
        view.findViewById<View>(R.id.btnStatistics).setOnClickListener {
            activity.showFragment(StatisticsFragment())
        }
    }
}
