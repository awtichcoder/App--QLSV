package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.GradeAdapter
import com.deliveryapp.project_qlsv_v2.model.GradeItem
import android.widget.EditText

class GradebookFragment : Fragment() {
    private val students = listOf(
        GradeItem("NA", "Nguyễn Minh Anh", "SV220145 • TB 8.3", "8.0"),
        GradeItem("TB", "Trần Quốc Bảo", "SV220152 • TB 7.8", "7.5"),
        GradeItem("LH", "Lê Gia Hân", "SV220161 • TB 9.3", "9.0"),
        GradeItem("PĐ", "Phạm Hải Đăng", "SV220174 • TB 6.8", "6.5"),
        GradeItem("VK", "Võ Tuấn Kiệt", "SV220180 • Chưa hợp lệ", "11")
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_gradebook, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        val gradeAdapter = GradeAdapter(students)
        view.findViewById<RecyclerView>(R.id.rvGrades).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = gradeAdapter
        }
        view.findViewById<EditText>(R.id.edtSearch).doAfterTextChanged { query ->
            val keyword = query.toString().trim()
            gradeAdapter.submitList(
                if (keyword.isBlank()) students
                else students.filter { it.name.contains(keyword, true) || it.codeAndAverage.contains(keyword, true) }
            )
        }
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        view.findViewById<View>(R.id.btnSaveGrades).setOnClickListener {
            Toast.makeText(requireContext(), "Đã lưu bảng điểm", Toast.LENGTH_SHORT).show()
        }
    }
}
