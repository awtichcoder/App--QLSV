package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.InfoAdapter
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.XlsxWriter
import com.deliveryapp.project_qlsv_v2.data.model.enrolledClassIds
import com.deliveryapp.project_qlsv_v2.data.model.SchoolClass
import com.deliveryapp.project_qlsv_v2.data.model.Student
import com.deliveryapp.project_qlsv_v2.model.InfoItem
import com.google.firebase.firestore.ListenerRegistration

class StudentDirectoryFragment : Fragment() {
    private var registration: ListenerRegistration? = null
    private var gradeRegistration: ListenerRegistration? = null
    private var classRegistration: ListenerRegistration? = null
    private var students = emptyList<Student>()
    private var displayedStudents = emptyList<Student>()
    private var classes = emptyList<SchoolClass>()
    private var averageScores = emptyMap<String, Double>()
    private var keyword = ""
    private var scoreMode = "ALL"
    private var groupFilterType = "ALL"
    private var groupFilterId = ""
    private lateinit var directoryAdapter: InfoAdapter
    private val createExportFile = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) runCatching {
            requireContext().contentResolver.openOutputStream(uri)?.use { output ->
                XlsxWriter.writeStudents(output, displayedStudents, averageScores)
            } ?: error("Không thể tạo tệp")
        }.onSuccess { toast("Đã xuất danh sách sinh viên") }
            .onFailure { toast(it.message ?: "Không thể xuất Excel") }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_student_directory, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        directoryAdapter = InfoAdapter(emptyList()) { item ->
            AppSession.selectedStudentId = item.id
            (requireActivity() as MainActivity).showFragment(StudentProfileFragment())
        }
        view.findViewById<RecyclerView>(R.id.rvStudentDirectory).apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = directoryAdapter
        }
        view.findViewById<EditText>(R.id.edtStudentDirectorySearch).doAfterTextChanged { editable ->
            keyword = editable.toString().trim()
            renderStudents(view)
        }
        view.findViewById<View>(R.id.btnExportStudents).setOnClickListener {
            if (displayedStudents.isEmpty()) toast("Không có sinh viên phù hợp để xuất")
            else createExportFile.launch("danh-sach-sinh-vien.xlsx")
        }
        val scoreLabels = listOf("Tất cả mức điểm", "Chưa có điểm", "Yếu (<5)", "Trung bình (5–6.49)", "Khá (6.5–7.99)", "Giỏi (≥8)")
        val scoreModes = listOf("ALL", "NONE", "WEAK", "AVERAGE", "GOOD", "EXCELLENT")
        view.findViewById<Spinner>(R.id.spinnerStudentScoreFilter).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, scoreLabels).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, selected: View?, position: Int, id: Long) {
                    scoreMode = scoreModes.getOrElse(position) { "ALL" }
                    renderStudents(view)
                }
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
        }
        registration = FirebaseRepository.observeStudents(
            classId = null,
            onChange = { updatedStudents ->
                students = updatedStudents
                renderStudents(view)
            },
            onError = { toast(it.message ?: "Không tải được danh sách sinh viên") }
        )
        gradeRegistration = FirebaseRepository.observeStudentAverageScores(
            onChange = {
                averageScores = it
                renderStudents(view)
            },
            onError = { toast(it.message ?: "Không tải được dữ liệu điểm") }
        )
        classRegistration = FirebaseRepository.observeClasses(
            onChange = { values ->
                classes = values
                configureGroupFilter(view)
                renderStudents(view)
            },
            onError = { toast(it.message ?: "Không tải được lớp học phần") }
        )
    }

    private fun configureGroupFilter(view: View) {
        val options = mutableListOf(Triple("Tất cả khóa/lớp", "ALL", ""))
        options += classes.map { it.cohort }.filter(String::isNotBlank).distinct().sorted()
            .map { Triple("Khóa • $it", "COHORT", it) }
        options += classes.sortedBy { it.classCode }
            .map { Triple("Lớp • ${it.classCode}", "CLASS", it.classId) }
        val selectedIndex = options.indexOfFirst { it.second == groupFilterType && it.third == groupFilterId }
            .takeIf { it >= 0 } ?: 0
        view.findViewById<Spinner>(R.id.spinnerStudentGroupFilter).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, options.map { it.first }).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            setSelection(selectedIndex)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, selected: View?, position: Int, id: Long) {
                    val option = options.getOrElse(position) { options.first() }
                    groupFilterType = option.second
                    groupFilterId = option.third
                    renderStudents(view)
                }
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
        }
    }

    private fun renderStudents(view: View) {
        if (!::directoryAdapter.isInitialized) return
        val cohortClassIds = classes.filter { it.cohort == groupFilterId }.map { it.classId }.toSet()
        val filtered = students.filter { student ->
            val score = averageScores[student.studentId]
            val scoreMatches = when (scoreMode) {
                "NONE" -> score == null
                "WEAK" -> score != null && score < 5.0
                "AVERAGE" -> score != null && score in 5.0..<6.5
                "GOOD" -> score != null && score in 6.5..<8.0
                "EXCELLENT" -> score != null && score >= 8.0
                else -> true
            }
            val searchable = "${student.studentCode} ${student.fullName} ${student.facultyId} ${student.major} ${student.enrolledClassIds().joinToString(" ")}"
            val groupMatches = when (groupFilterType) {
                "CLASS" -> groupFilterId in student.enrolledClassIds()
                "COHORT" -> student.enrolledClassIds().any { it in cohortClassIds }
                else -> true
            }
            scoreMatches && groupMatches && (keyword.isBlank() || searchable.contains(keyword, true))
        }
        displayedStudents = filtered.sortedBy { it.studentCode }
        directoryAdapter.submitList(displayedStudents.map { student ->
            val score = averageScores[student.studentId]
            InfoItem(
                avatar = initials(student.fullName),
                title = student.fullName,
                subtitle = buildString {
                    append("${student.studentCode} • ${student.major.ifBlank { student.facultyId.ifBlank { "Chưa có ngành" } }}")
                    append(" • Lớp ${student.enrolledClassIds().joinToString(", ")}")
                    append(if (score == null) " • Chưa có điểm" else " • ĐTB %.2f".format(score))
                },
                badge = student.status,
                id = student.studentId
            )
        })
        view.findViewById<TextView>(R.id.tvStudentDirectoryCount).text =
            "${filtered.size}/${students.size} sinh viên"
    }

    override fun onDestroyView() {
        registration?.remove()
        gradeRegistration?.remove()
        classRegistration?.remove()
        registration = null
        gradeRegistration = null
        classRegistration = null
        super.onDestroyView()
    }

    private fun initials(name: String): String = name.split(" ")
        .filter { it.isNotBlank() }
        .takeLast(2)
        .map { it.first() }
        .joinToString("")
        .uppercase()

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
