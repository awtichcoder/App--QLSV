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
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository

class AdminDashboardFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_admin_dashboard, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        val statAdapter = StatAdapter(listOf(
            StatItem("0", "Sinh viên"),
            StatItem("0", "Giảng viên"),
            StatItem("0", "Lớp học"),
            StatItem("0", "Môn học")
        ))
        view.findViewById<RecyclerView>(R.id.rvStats).apply {
            layoutManager = GridLayoutManager(requireContext(), 2)
            adapter = statAdapter
        }
        FirebaseRepository.loadDashboardCounts { result ->
            if (!isAdded) return@loadDashboardCounts
            result.onSuccess { counts ->
                statAdapter.submitList(listOf(
                    StatItem(counts[0].toString(), "Sinh viên"),
                    StatItem(counts[1].toString(), "Giảng viên"),
                    StatItem(counts[2].toString(), "Lớp học"),
                    StatItem(counts[3].toString(), "Môn học")
                ))
            }
        }

        val activity = requireActivity() as MainActivity
        view.findViewById<View>(R.id.btnCreateClass).setOnClickListener {
            activity.showFragment(CreateClassFragment())
        }
        view.findViewById<View>(R.id.btnStudents).setOnClickListener {
            activity.showFragment(AcademicDataFragment())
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
        view.findViewById<View>(R.id.btnLogout).setOnClickListener {
            FirebaseRepository.signOut()
            activity.showRootFragment(LoginFragment())
        }
    }
}
