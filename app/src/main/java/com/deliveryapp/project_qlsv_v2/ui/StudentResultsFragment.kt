package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.InfoAdapter
import com.deliveryapp.project_qlsv_v2.model.InfoItem
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.model.enrolledClassIds

class StudentResultsFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_student_results, container, false)
    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        val resultAdapter = InfoAdapter(emptyList())
        view.findViewById<RecyclerView>(R.id.rvResults).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = resultAdapter
        }
        val studentId = AppSession.selectedStudentId.orEmpty()
        FirebaseRepository.loadStudent(studentId) { studentResult ->
            if (!isAdded) return@loadStudent
            studentResult.onSuccess { student ->
                view.findViewById<TextView>(R.id.tvResultAvatar).text = initials(student.fullName)
                view.findViewById<TextView>(R.id.tvResultStudentName).text = student.fullName
                view.findViewById<TextView>(R.id.tvResultStudentCode).text =
                    "${student.studentCode} • ${student.enrolledClassIds().joinToString(", ")}"
                FirebaseRepository.loadStudentResults(student.studentId) { gradeResult ->
                    if (!isAdded) return@loadStudentResults
                    gradeResult.onSuccess { results ->
                        resultAdapter.submitList(results.map { item ->
                            InfoItem(
                                avatar = item.subjectCode.take(2).ifBlank { "MH" },
                                title = item.subjectName,
                                subtitle = "GV ${item.teacherName.ifBlank { "Chưa cập nhật" }}",
                                badge = formatScore(item.averageScore)
                            )
                        })
                        view.findViewById<TextView>(R.id.tvResultAverage).text =
                            results.map { it.averageScore }.takeIf { it.isNotEmpty() }
                                ?.average()?.let(::formatScore) ?: "--"
                    }.onFailure { toast(it.message ?: "Không tải được kết quả") }
                }
            }.onFailure { toast(it.message ?: "Không tải được sinh viên") }
        }
    }

    private fun initials(name: String): String = name.split(" ").filter { it.isNotBlank() }
        .takeLast(2).map { it.first() }.joinToString("").uppercase()

    private fun formatScore(score: Double): String = "%.2f".format(score)

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
