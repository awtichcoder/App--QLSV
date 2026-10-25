package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R

class LoginFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_login, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<Button>(R.id.btnTeacherLogin).setOnClickListener {
            (requireActivity() as MainActivity).showFragment(GradebookFragment())
        }
        view.findViewById<View>(R.id.btnRegister).setOnClickListener {
            (requireActivity() as MainActivity).showFragment(RegisterFragment())
        }
        view.findViewById<View>(R.id.btnAdminDemo).setOnClickListener {
            (requireActivity() as MainActivity).showFragment(AdminDashboardFragment())
        }
    }
}
