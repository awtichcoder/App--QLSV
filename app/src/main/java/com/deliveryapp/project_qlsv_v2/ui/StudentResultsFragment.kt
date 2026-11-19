package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import android.widget.ArrayAdapter
import android.widget.AdapterView
import android.widget.Spinner
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.InfoAdapter
import com.deliveryapp.project_qlsv_v2.model.InfoItem
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.AcademicCalculator
import com.deliveryapp.project_qlsv_v2.data.model.enrolledClassIds
import com.deliveryapp.project_qlsv_v2.data.model.StudentResult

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
                        setupSemesterFilter(view, resultAdapter, results)
                    }.onFailure { toast(it.message ?: "Không tải được kết quả") }
                }
            }.onFailure { toast(it.message ?: "Không tải được sinh viên") }
        }
    }

    private fun initials(name: String): String = name.split(" ").filter { it.isNotBlank() }
        .takeLast(2).map { it.first() }.joinToString("").uppercase()

    private fun formatScore(score: Double): String = "%.2f".format(score)

    private fun setupSemesterFilter(
        view: View,
        adapter: InfoAdapter,
        results: List<StudentResult>
    ) {
        val semesters = results.map { it.semester.ifBlank { "Chưa xác định" } }.distinct().sorted()
        val spinner = view.findViewById<Spinner>(R.id.spinnerResultSemester)
        spinner.adapter = ArrayAdapter(
            requireContext(), android.R.layout.simple_spinner_item,
            semesters.ifEmpty { listOf("Chưa có kết quả") }
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        val cpa = AcademicCalculator.creditWeightedGpa(results.map { it.averageScore to it.credits })
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, selected: View?, position: Int, id: Long) {
                val semester = semesters.getOrNull(position)
                val filtered = if (semester == null) emptyList() else results.filter {
                    it.semester.ifBlank { "Chưa xác định" } == semester
                }
                adapter.submitList(filtered.map(::toInfoItem))
                val gpa = AcademicCalculator.creditWeightedGpa(filtered.map { it.averageScore to it.credits })
                view.findViewById<TextView>(R.id.tvResultAverage).text =
                    "GPA ${gpa?.let(::formatScore) ?: "--"}\nCPA ${cpa?.let(::formatScore) ?: "--"}"
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun toInfoItem(item: StudentResult) = InfoItem(
        avatar = item.subjectCode.take(2).ifBlank { "MH" },
        title = item.subjectName,
        subtitle = "${item.credits} tín chỉ • QT ${formatScore(item.processScore)} • GK ${formatScore(item.midtermScore)} • CK ${formatScore(item.finalScore)}\nGV ${item.teacherName.ifBlank { "Chưa cập nhật" }}",
        badge = "${formatScore(item.averageScore)}\n${if (AcademicCalculator.isPassed(item.averageScore)) "Đạt" else "Học lại"}",
        badgeColorRes = if (AcademicCalculator.isPassed(item.averageScore)) R.color.green_600 else R.color.red_600
    )

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
