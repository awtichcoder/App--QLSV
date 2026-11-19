package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.StatAdapter
import com.deliveryapp.project_qlsv_v2.model.StatItem
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.ScheduleOptions
import com.google.firebase.firestore.ListenerRegistration

class AdminDashboardFragment : Fragment() {
    private var pendingUsersRegistration: ListenerRegistration? = null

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
            layoutManager = GridLayoutManager(requireContext(), 4)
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
        FirebaseRepository.loadGradeCoverage { result ->
            if (!isAdded) return@loadGradeCoverage
            result.onSuccess { (gradedCount, totalCount) ->
                val percent = if (totalCount == 0) 0
                else (gradedCount * 100 / totalCount).coerceIn(0, 100)
                view.findViewById<TextView>(R.id.tvDataProgress).text = "$percent%"
                view.findViewById<ProgressBar>(R.id.progressData).progress = percent
                view.findViewById<TextView>(R.id.tvDataProgressDetail).text =
                    if (totalCount == 0) "Chưa có sinh viên trong hệ thống"
                    else "$gradedCount/$totalCount sinh viên đã có điểm cập nhật"
            }
        }
        val pendingAccountSummary = view.findViewById<TextView>(R.id.tvPendingAccountSummary)
        pendingUsersRegistration = FirebaseRepository.observePendingUsers(
            onChange = { users ->
                pendingAccountSummary.text = if (users.isEmpty()) {
                    "Không có tài khoản chờ duyệt"
                } else {
                    "${users.size} tài khoản đang chờ duyệt"
                }
                pendingAccountSummary.setTextColor(
                    requireContext().getColor(if (users.isEmpty()) R.color.text_secondary else R.color.orange_600)
                )
            },
            onError = { pendingAccountSummary.text = "Chạm để xem danh sách người dùng" }
        )

        view.findViewById<TextView>(R.id.tvSemesterLabel).text =
            ScheduleOptions.composeSemester(ScheduleOptions.currentTerm(), ScheduleOptions.currentAcademicYear())
        val activity = requireActivity() as MainActivity
        view.findViewById<View>(R.id.btnStudents).setOnClickListener {
            activity.showFragment(StudentDirectoryFragment())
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
        view.findViewById<View>(R.id.btnManageGrades).setOnClickListener {
            activity.showFragment(GradebookFragment.newInstance(adminMode = true))
        }
        view.findViewById<View>(R.id.btnLogout).setOnClickListener {
            FirebaseRepository.signOut()
            activity.showRootFragment(LoginFragment())
        }
    }

    override fun onDestroyView() {
        pendingUsersRegistration?.remove()
        pendingUsersRegistration = null
        super.onDestroyView()
    }
}
