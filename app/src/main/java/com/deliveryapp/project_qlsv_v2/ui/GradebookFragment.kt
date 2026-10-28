package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.adapter.GradeAdapter
import com.deliveryapp.project_qlsv_v2.model.GradeItem
import android.widget.EditText
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.google.firebase.firestore.ListenerRegistration

class GradebookFragment : Fragment() {
    private var allStudents = emptyList<GradeItem>()
    private var registration: ListenerRegistration? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_gradebook, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        val gradeAdapter = GradeAdapter(emptyList())
        val statusView = view.findViewById<TextView>(R.id.tvGradeStatus)
        view.findViewById<RecyclerView>(R.id.rvGrades).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = gradeAdapter
        }
        view.findViewById<EditText>(R.id.edtSearch).doAfterTextChanged { query ->
            val keyword = query.toString().trim()
            gradeAdapter.submitList(
                if (keyword.isBlank()) allStudents
                else allStudents.filter { it.name.contains(keyword, true) || it.codeAndAverage.contains(keyword, true) }
            )
        }
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        view.findViewById<View>(R.id.btnLogout).setOnClickListener {
            FirebaseRepository.signOut()
            (requireActivity() as MainActivity).showRootFragment(LoginFragment())
        }
        view.findViewById<View>(R.id.btnSaveGrades).setOnClickListener {
            if (gradeAdapter.hasInvalidScores()) {
                statusView.text = "⚠ Điểm phải là số từ 0 đến 10"
                toast("Có điểm không hợp lệ, vui lòng kiểm tra lại")
                return@setOnClickListener
            }
            val scores = gradeAdapter.getScores()
            if (scores.isEmpty()) {
                toast("Hãy nhập ít nhất một điểm quá trình")
                return@setOnClickListener
            }
            FirebaseRepository.saveProcessGrades(scores) { result ->
                if (!isAdded) return@saveProcessGrades
                result.onSuccess {
                    statusView.text = "✓ Đã lưu ${scores.size} điểm quá trình"
                    toast("Đã lưu điểm quá trình vào Firestore")
                }
                    .onFailure { toast(it.message ?: "Không thể lưu bảng điểm") }
            }
        }

        FirebaseRepository.loadTeacherAssignment { result ->
            if (!isAdded) return@loadTeacherAssignment
            result.onSuccess { assignment ->
                view.findViewById<TextView>(R.id.tvGradeSubject).text = assignment.subjectName
                view.findViewById<TextView>(R.id.tvGradeClass).text = assignment.classCode
                view.findViewById<TextView>(R.id.tvGradeSemester).text =
                    "${assignment.semester}\n${assignment.academicYear}"
                registration?.remove()
                registration = FirebaseRepository.observeStudents(
                    assignment.classId,
                    onChange = { students ->
                        FirebaseRepository.loadProcessGrades(assignment.assignmentId) { gradesResult ->
                            if (!isAdded) return@loadProcessGrades
                            gradesResult.onSuccess { savedScores ->
                                allStudents = students.map { student ->
                                    val savedScore = savedScores[student.studentId]
                                    GradeItem(
                                        avatar = initials(student.fullName),
                                        name = student.fullName,
                                        codeAndAverage = savedScore?.let {
                                            "${student.studentCode} • Đã lưu ${formatScore(it)}"
                                        } ?: "${student.studentCode} • Chưa nhập điểm",
                                        score = savedScore?.let(::formatScore).orEmpty(),
                                        studentId = student.studentId
                                    )
                                }
                                view.findViewById<TextView>(R.id.tvGradeClass).text =
                                    "${assignment.classCode} • ${students.size} sinh viên"
                                gradeAdapter.submitList(allStudents)
                            }.onFailure { toast(it.message ?: "Không tải được điểm đã lưu") }
                        }
                    },
                    onError = { toast(it.message ?: "Không tải được sinh viên") }
                )
            }.onFailure { toast(it.message ?: "Chưa có lớp được phân công") }
        }
    }

    override fun onDestroyView() {
        registration?.remove()
        registration = null
        super.onDestroyView()
    }

    private fun initials(name: String): String = name.split(" ").filter { it.isNotBlank() }
        .takeLast(2).map { it.first() }.joinToString("").uppercase()

    private fun formatScore(score: Double): String =
        if (score % 1.0 == 0.0) score.toInt().toString() else "%.1f".format(score)

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
