package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import android.widget.TextView
import android.widget.ArrayAdapter
import android.widget.AdapterView
import android.widget.Spinner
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
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.model.TeachingAssignment
import com.google.firebase.firestore.ListenerRegistration

class GradebookFragment : Fragment() {
    private var allStudents = emptyList<GradeItem>()
    private var assignmentRegistration: ListenerRegistration? = null
    private var studentRegistration: ListenerRegistration? = null
    private var currentAssignmentId: String? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_gradebook, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        val gradeAdapter = GradeAdapter(emptyList())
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
                toast("Có điểm không hợp lệ, vui lòng kiểm tra lại")
                return@setOnClickListener
            }
            val scores = gradeAdapter.getScores()
            if (scores.isEmpty()) {
                toast("Hãy nhập đủ điểm 20%, 30% và 50% cho ít nhất một sinh viên")
                return@setOnClickListener
            }
            FirebaseRepository.saveGrades(scores) { result ->
                if (!isAdded) return@saveGrades
                result.onSuccess {
                    toast("Đã lưu bảng điểm thành công")
                }
                    .onFailure { toast(it.message ?: "Không thể lưu bảng điểm") }
            }
        }

        val assignmentSpinner = view.findViewById<Spinner>(R.id.spinnerAssignments)
        var assignments = emptyList<TeachingAssignment>()
        assignmentSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, selected: View?, position: Int, id: Long) {
                assignments.getOrNull(position)?.let { assignment ->
                    showAssignment(view, gradeAdapter, assignment)
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        assignmentRegistration = FirebaseRepository.observeTeacherAssignments(
            onChange = { updatedAssignments ->
                if (!isAdded) return@observeTeacherAssignments
                assignments = updatedAssignments
                if (assignments.isEmpty()) {
                    currentAssignmentId = null
                    allStudents = emptyList()
                    gradeAdapter.resetList(emptyList())
                    return@observeTeacherAssignments
                }
                val labels = assignments.map {
                    "${it.classCode} • ${it.subjectName} • ${it.semester}"
                }
                assignmentSpinner.adapter = ArrayAdapter(
                    requireContext(),
                    android.R.layout.simple_spinner_item,
                    labels
                ).apply {
                    setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                }
                val selectedIndex = assignments.indexOfFirst {
                    it.assignmentId == AppSession.selectedAssignmentId
                }.takeIf { it >= 0 } ?: 0
                assignmentSpinner.setSelection(selectedIndex)
            },
            onError = { toast(it.message ?: "Không tải được danh sách phân công") }
        )
    }

    private fun showAssignment(
        view: View,
        gradeAdapter: GradeAdapter,
        assignment: TeachingAssignment
    ) {
        if (currentAssignmentId == assignment.assignmentId) return
        currentAssignmentId = assignment.assignmentId
        AppSession.selectedAssignmentId = assignment.assignmentId
        AppSession.selectedClassId = assignment.classId
        allStudents = emptyList()
        gradeAdapter.resetList(emptyList())
        view.findViewById<TextView>(R.id.tvGradeSubject).text = assignment.subjectName
        view.findViewById<TextView>(R.id.tvGradeClass).text = assignment.classCode
        view.findViewById<TextView>(R.id.tvGradeSemester).text =
            "${assignment.semester}\n${assignment.academicYear}"
        studentRegistration?.remove()
        studentRegistration = FirebaseRepository.observeStudents(
            assignment.classId,
            onChange = { students ->
                FirebaseRepository.loadGrades(assignment.assignmentId) { gradesResult ->
                    if (!isAdded || currentAssignmentId != assignment.assignmentId) return@loadGrades
                    gradesResult.onSuccess { savedGrades ->
                        allStudents = students.map { student ->
                            val grade = savedGrades[student.studentId]
                            GradeItem(
                                avatar = initials(student.fullName),
                                name = student.fullName,
                                codeAndAverage = grade?.let {
                                    "${student.studentCode} • TB ${formatScore(it.averageScore)}"
                                } ?: "${student.studentCode} • Chưa nhập điểm",
                                processScore = grade?.processScore?.let(::formatScore).orEmpty(),
                                midtermScore = grade?.midtermScore?.let(::formatScore).orEmpty(),
                                finalScore = grade?.finalScore?.let(::formatScore).orEmpty(),
                                studentId = student.studentId
                            )
                        }
                        view.findViewById<TextView>(R.id.tvGradeClass).text =
                            "${assignment.classCode} • ${students.size} sinh viên"
                        gradeAdapter.resetList(allStudents)
                    }.onFailure { toast(it.message ?: "Không tải được điểm đã lưu") }
                }
            },
            onError = { toast(it.message ?: "Không tải được sinh viên") }
        )
    }

    override fun onDestroyView() {
        assignmentRegistration?.remove()
        assignmentRegistration = null
        studentRegistration?.remove()
        studentRegistration = null
        super.onDestroyView()
    }

    private fun initials(name: String): String = name.split(" ").filter { it.isNotBlank() }
        .takeLast(2).map { it.first() }.joinToString("").uppercase()

    private fun formatScore(score: Double): String =
        if (score % 1.0 == 0.0) score.toInt().toString() else "%.1f".format(score)

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
