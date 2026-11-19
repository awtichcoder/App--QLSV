package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository

/** Màn chủ của sinh viên. Thông tin cá nhân, liên hệ và đổi mật khẩu nằm trong "Hồ sơ & tài khoản". */
class StudentDashboardFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_student_dashboard, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        val activity = requireActivity() as MainActivity
        FirebaseRepository.loadStudent(AppSession.selectedStudentId.orEmpty()) { result ->
            if (!isAdded) return@loadStudent
            result.onSuccess { student ->
                view.findViewById<TextView>(R.id.tvStudentWelcome).text = "Xin chào, ${student.fullName}"
                view.findViewById<TextView>(R.id.tvStudentSummary).text =
                    "${student.studentCode} • ${student.major.ifBlank { "Chưa cập nhật ngành" }}"
            }
        }
        view.findViewById<View>(R.id.btnStudentSchedule).setOnClickListener {
            activity.showFragment(TimetableFragment.newInstance(false))
        }
        view.findViewById<View>(R.id.btnStudentResults).setOnClickListener {
            activity.showFragment(StudentResultsFragment())
        }
        view.findViewById<View>(R.id.btnStudentProfile).setOnClickListener {
            activity.showFragment(StudentProfileFragment.newInstance(readOnly = true))
        }
        view.findViewById<View>(R.id.btnStudentLogout).setOnClickListener {
            FirebaseRepository.signOut()
            activity.showRootFragment(LoginFragment())
        }
    }
}
