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

class AddStudentsFragment : Fragment() {
    private lateinit var studentAdapter: InfoAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_add_students, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        studentAdapter = InfoAdapter(
            listOf(
                InfoItem("NA", "Nguyễn Minh Anh", "SV220145 · CNTT22A", "Hợp lệ"),
                InfoItem("TB", "Trần Quốc Bảo", "SV220152 · CNTT22A", "Hợp lệ"),
                InfoItem("LH", "Lê Gia Hân", "SV220161 · CNTT22A", "Hợp lệ"),
                InfoItem("PĐ", "Phạm Hải Đăng", "SV220174 · CNTT22A", "Hợp lệ")
            )
        ) { (requireActivity() as MainActivity).showFragment(StudentProfileFragment()) }
        view.findViewById<RecyclerView>(R.id.rvStudents).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = studentAdapter
        }

        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        view.findViewById<View>(R.id.btnImportExcel).setOnClickListener {
            (requireActivity() as MainActivity).showFragment(ImportStudentsFragment())
        }
        view.findViewById<View>(R.id.btnAddStudent).setOnClickListener {
            (requireActivity() as MainActivity).showFragment(ManualStudentFragment())
        }
    }
}
