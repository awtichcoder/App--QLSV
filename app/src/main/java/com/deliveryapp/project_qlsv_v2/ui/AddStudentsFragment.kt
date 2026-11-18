package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.InfoAdapter
import com.deliveryapp.project_qlsv_v2.model.InfoItem
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.google.firebase.firestore.ListenerRegistration

class AddStudentsFragment : Fragment() {
    private lateinit var studentAdapter: InfoAdapter
    private var allStudentItems = emptyList<InfoItem>()
    private var registration: ListenerRegistration? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_add_students, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        val classId = AppSession.selectedClassId
        val importButton = view.findViewById<View>(R.id.btnImportExcel)
        val addButton = view.findViewById<View>(R.id.btnAddStudent)
        val assignButton = view.findViewById<TextView>(R.id.btnAssignTeacher)
        view.findViewById<TextView>(R.id.tvSelectedClass).text =
            classId?.let { "Thêm dữ liệu cho lớp $it" } ?: "Hãy chọn lớp trước khi thêm dữ liệu"
        importButton.isEnabled = !classId.isNullOrBlank()
        addButton.isEnabled = !classId.isNullOrBlank()
        assignButton.isEnabled = !classId.isNullOrBlank()
        if (!classId.isNullOrBlank()) {
            FirebaseRepository.loadClass(classId) { result ->
                if (!isAdded) return@loadClass
                result.onSuccess { schoolClass ->
                    view.findViewById<TextView>(R.id.tvAssignedTeacher).text =
                        if (schoolClass.teacherUid.isBlank()) "Giảng viên: Chưa phân công"
                        else "Giảng viên: ${schoolClass.teacherName}"
                    assignButton.text = if (schoolClass.teacherUid.isBlank()) {
                        "Phân công giảng viên"
                    } else {
                        "Đổi giảng viên"
                    }
                    AppSession.selectedSubjectId = schoolClass.subjectId
                    AppSession.selectedSubjectName = schoolClass.subjectName
                }.onFailure { toast(it.message ?: "Không tải được thông tin lớp") }
            }
        }

        studentAdapter = InfoAdapter(emptyList()) { item ->
            AppSession.selectedStudentId = item.id
            (requireActivity() as MainActivity).showFragment(StudentProfileFragment())
        }
        view.findViewById<RecyclerView>(R.id.rvStudents).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = studentAdapter
        }

        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        importButton.setOnClickListener {
            (requireActivity() as MainActivity).showFragment(ImportStudentsFragment())
        }
        addButton.setOnClickListener {
            (requireActivity() as MainActivity).showFragment(ManualStudentFragment())
        }
        assignButton.setOnClickListener {
            (requireActivity() as MainActivity).showFragment(AssignTeacherFragment())
        }
        view.findViewById<EditText>(R.id.edtStudentSearch).doAfterTextChanged { editable ->
            val keyword = editable.toString().trim()
            studentAdapter.submitList(if (keyword.isBlank()) allStudentItems else allStudentItems.filter {
                it.title.contains(keyword, true) || it.subtitle.contains(keyword, true)
            })
        }
        registration = FirebaseRepository.observeStudents(
            classId,
            onChange = { students ->
                allStudentItems = students.map { student ->
                    InfoItem(
                        initials(student.fullName),
                        student.fullName,
                        "${student.studentCode} • ${student.classId}",
                        "Hợp lệ",
                        student.studentId
                    )
                }
                studentAdapter.submitList(allStudentItems)
                view.findViewById<TextView>(R.id.tvStudentCount).text = "Tất cả ${students.size}"
                view.findViewById<TextView>(R.id.tvValidStudentCount).text = "Hợp lệ ${students.size}"
            },
            onError = { toast(it.message ?: "Không tải được danh sách sinh viên") }
        )
    }

    override fun onDestroyView() {
        registration?.remove()
        registration = null
        super.onDestroyView()
    }

    private fun initials(name: String): String = name.split(" ").filter { it.isNotBlank() }
        .takeLast(2).map { it.first() }.joinToString("").uppercase()

    private fun toast(message: String) = Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
