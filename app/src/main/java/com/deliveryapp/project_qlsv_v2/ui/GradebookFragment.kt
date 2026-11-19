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
import androidx.appcompat.app.AlertDialog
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
        val adminMode = arguments?.getBoolean(ARG_ADMIN_MODE) == true
        if (adminMode) {
            view.findViewById<View>(R.id.layoutTeacherActions).visibility = View.GONE
        }
        view.findViewById<View>(R.id.btnTeacherSchedule).setOnClickListener {
            (requireActivity() as MainActivity).showFragment(TimetableFragment.newInstance(true))
        }
        view.findViewById<View>(R.id.btnTeacherProfile).setOnClickListener {
            (requireActivity() as MainActivity).showFragment(TeacherProfileFragment())
        }
        view.findViewById<View>(R.id.btnTeacherStatistics).setOnClickListener {
            (requireActivity() as MainActivity).showFragment(StatisticsFragment.newInstance(true))
        }
        lateinit var gradeAdapter: GradeAdapter
        gradeAdapter = GradeAdapter(emptyList()) { item ->
            AlertDialog.Builder(requireContext())
                .setTitle("Xóa điểm ${item.name}?")
                .setMessage("Toàn bộ điểm thành phần và điểm tổng kết của sinh viên trong lớp học phần này sẽ bị xóa.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa điểm") { _, _ ->
                    FirebaseRepository.deleteGrade(item.studentId) { result ->
                        if (!isAdded) return@deleteGrade
                        result.onSuccess {
                            currentAssignmentId = null
                            assignmentsRefresh(view, gradeAdapter)
                            toast("Đã xóa điểm của ${item.name}")
                        }.onFailure { toast(it.message ?: "Không thể xóa điểm") }
                    }
                }.show()
        }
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
        // Màn chủ của giảng viên không có màn phía trước, nên chỉ Admin mới cần nút quay lại.
        view.findViewById<View>(R.id.btnBack).apply {
            visibility = if (adminMode) View.VISIBLE else View.INVISIBLE
            setOnClickListener { parentFragmentManager.popBackStack() }
        }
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
        val onAssignmentsChanged: (List<TeachingAssignment>) -> Unit = assignmentsChanged@{ updatedAssignments ->
                if (!isAdded) return@assignmentsChanged
                assignments = updatedAssignments
                if (assignments.isEmpty()) {
                    currentAssignmentId = null
                    allStudents = emptyList()
                    gradeAdapter.resetList(emptyList())
                    return@assignmentsChanged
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
            }
        val onAssignmentsError: (Exception) -> Unit = {
            toast(it.message ?: "Không tải được danh sách phân công")
        }
        assignmentRegistration = if (adminMode) {
            FirebaseRepository.observeAllAssignments(onAssignmentsChanged, onAssignmentsError)
        } else {
            FirebaseRepository.observeTeacherAssignments(onAssignmentsChanged, onAssignmentsError)
        }
    }

    private fun assignmentsRefresh(view: View, gradeAdapter: GradeAdapter) {
        val assignmentId = AppSession.selectedAssignmentId.orEmpty()
        if (assignmentId.isBlank()) return
        FirebaseRepository.loadAssignment(assignmentId) { result ->
            if (!isAdded) return@loadAssignment
            result.onSuccess { showAssignment(view, gradeAdapter, it) }
        }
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
        FirebaseRepository.loadSubject(assignment.subjectId) { result ->
            if (!isAdded || currentAssignmentId != assignment.assignmentId) return@loadSubject
            result.onSuccess { subject ->
                view.findViewById<TextView>(R.id.tvProcessWeight).text = "QT ${subject.processWeight}%"
                view.findViewById<TextView>(R.id.tvMidtermWeight).text = "GK ${subject.midtermWeight}%"
                view.findViewById<TextView>(R.id.tvFinalWeight).text = "CK ${subject.finalWeight}%"
            }
        }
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
                                studentId = student.studentId,
                                hasSavedGrade = grade != null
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

    companion object {
        private const val ARG_ADMIN_MODE = "adminMode"
        fun newInstance(adminMode: Boolean) = GradebookFragment().apply {
            arguments = Bundle().apply { putBoolean(ARG_ADMIN_MODE, adminMode) }
        }
    }
}
