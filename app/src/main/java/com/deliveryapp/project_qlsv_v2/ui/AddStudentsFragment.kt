package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.InfoAdapter
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.model.Student
import com.deliveryapp.project_qlsv_v2.data.model.isEnrolledIn
import com.deliveryapp.project_qlsv_v2.model.InfoItem
import com.google.firebase.firestore.ListenerRegistration

/** Danh sách sinh viên của một lớp học phần và các thao tác thêm sinh viên / phân công giảng viên. */
class AddStudentsFragment : Fragment() {
    private lateinit var studentAdapter: InfoAdapter
    private var allStudentItems = emptyList<InfoItem>()
    private var systemStudents = emptyList<Student>()
    private var registration: ListenerRegistration? = null
    private var systemRegistration: ListenerRegistration? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_add_students, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        val classId = AppSession.selectedClassId
        val hasClass = !classId.isNullOrBlank()
        val activity = requireActivity() as MainActivity
        val importButton = view.findViewById<View>(R.id.btnImportExcel)
        val addButton = view.findViewById<View>(R.id.btnAddStudent)
        val existingButton = view.findViewById<View>(R.id.btnAddExistingStudent)
        val assignButton = view.findViewById<TextView>(R.id.btnAssignTeacher)
        listOf(importButton, addButton, existingButton, assignButton).forEach { it.isEnabled = hasClass }
        view.findViewById<TextView>(R.id.tvSelectedClass).text =
            if (hasClass) "Lớp $classId" else "Hãy chọn lớp trước khi thêm dữ liệu"

        if (hasClass) {
            FirebaseRepository.loadClass(classId!!) { result ->
                if (!isAdded) return@loadClass
                result.onSuccess { schoolClass ->
                    view.findViewById<TextView>(R.id.tvSelectedClass).text =
                        "${schoolClass.classCode} • ${schoolClass.subjectName}"
                    view.findViewById<TextView>(R.id.tvAssignedTeacher).text =
                        if (schoolClass.teacherUid.isBlank()) "Giảng viên: Chưa phân công"
                        else "Giảng viên: ${schoolClass.teacherName}"
                    assignButton.text =
                        if (schoolClass.teacherUid.isBlank()) "Phân công giảng viên" else "Đổi giảng viên"
                    AppSession.selectedSubjectId = schoolClass.subjectId
                    AppSession.selectedSubjectName = schoolClass.subjectName
                }.onFailure { toast(it.message ?: "Không tải được thông tin lớp") }
            }
        }

        studentAdapter = InfoAdapter(
            initialItems = emptyList(),
            onAction = { item -> showStudentActions(classId.orEmpty(), item) },
            onClick = { item -> openProfile(item.id) }
        )
        view.findViewById<RecyclerView>(R.id.rvStudents).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = studentAdapter
        }

        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        importButton.setOnClickListener { activity.showFragment(ImportStudentsFragment()) }
        addButton.setOnClickListener { activity.showFragment(ManualStudentFragment()) }
        existingButton.setOnClickListener { showAddExistingDialog(classId.orEmpty()) }
        assignButton.setOnClickListener { activity.showFragment(AssignTeacherFragment()) }
        view.findViewById<EditText>(R.id.edtStudentSearch).doAfterTextChanged { editable ->
            val keyword = editable.toString().trim()
            studentAdapter.submitList(if (keyword.isBlank()) allStudentItems else allStudentItems.filter {
                it.title.contains(keyword, true) || it.subtitle.contains(keyword, true)
            })
        }
        registration = FirebaseRepository.observeStudents(
            classId,
            onChange = { students ->
                allStudentItems = students.sortedBy { it.studentCode }.map { student ->
                    InfoItem(
                        initials(student.fullName),
                        student.fullName,
                        "${student.studentCode} • ${student.major.ifBlank { "Chưa có ngành" }}",
                        "",
                        student.studentId,
                        actionsEnabled = true
                    )
                }
                studentAdapter.submitList(allStudentItems)
                view.findViewById<TextView>(R.id.tvStudentCount).text = "${students.size} sinh viên"
                view.findViewById<View>(R.id.tvStudentEmpty).visibility =
                    if (students.isEmpty()) View.VISIBLE else View.GONE
            },
            onError = { toast(it.message ?: "Không tải được danh sách sinh viên") }
        )
        // Toàn bộ sinh viên trong hệ thống, dùng cho chức năng "Thêm SV đã có".
        systemRegistration = FirebaseRepository.observeStudents(
            classId = null,
            onChange = { systemStudents = it },
            onError = { }
        )
    }

    private fun openProfile(studentId: String) {
        AppSession.selectedStudentId = studentId
        (requireActivity() as MainActivity).showFragment(StudentProfileFragment())
    }

    private fun showStudentActions(classId: String, item: InfoItem) {
        AlertDialog.Builder(requireContext())
            .setTitle(item.title)
            .setItems(arrayOf("Xem hồ sơ", "Xóa khỏi lớp này")) { _, which ->
                if (which == 0) openProfile(item.id) else confirmRemoveFromClass(classId, item)
            }.show()
    }

    /** Chỉ gỡ sinh viên khỏi lớp hiện tại; hồ sơ và các lớp khác của sinh viên không bị ảnh hưởng. */
    private fun confirmRemoveFromClass(classId: String, item: InfoItem) {
        AlertDialog.Builder(requireContext())
            .setTitle("Xóa ${item.title} khỏi lớp?")
            .setMessage(
                "Sinh viên chỉ bị gỡ khỏi lớp $classId (kèm điểm của lớp này). " +
                    "Hồ sơ, tài khoản và các lớp khác của sinh viên vẫn được giữ nguyên."
            )
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa khỏi lớp") { _, _ ->
                FirebaseRepository.removeStudentFromClass(item.id, classId) { result ->
                    if (!isAdded) return@removeStudentFromClass
                    result.onSuccess { toast("Đã xóa ${item.title} khỏi lớp") }
                        .onFailure { toast(it.message ?: "Không thể xóa khỏi lớp") }
                }
            }.show()
    }

    private fun showAddExistingDialog(classId: String) {
        val candidates = systemStudents.filterNot { it.isEnrolledIn(classId) }.sortedBy { it.studentCode }
        if (candidates.isEmpty()) {
            toast("Không còn sinh viên nào để thêm vào lớp này")
            return
        }
        val labels = candidates.map { "${it.studentCode} • ${it.fullName}" }.toTypedArray()
        val checked = BooleanArray(candidates.size)
        AlertDialog.Builder(requireContext())
            .setTitle("Thêm sinh viên đã có vào lớp")
            .setMultiChoiceItems(labels, checked) { _, index, isChecked -> checked[index] = isChecked }
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Thêm vào lớp") { _, _ ->
                val ids = candidates.filterIndexed { index, _ -> checked[index] }.map { it.studentId }
                if (ids.isEmpty()) {
                    toast("Bạn chưa chọn sinh viên nào")
                } else {
                    FirebaseRepository.enrollExistingStudents(classId, ids) { result ->
                        if (!isAdded) return@enrollExistingStudents
                        result.onSuccess { toast("Đã thêm $it sinh viên vào lớp") }
                            .onFailure { toast(it.message ?: "Không thể thêm sinh viên") }
                    }
                }
            }.show()
    }

    override fun onDestroyView() {
        registration?.remove()
        registration = null
        systemRegistration?.remove()
        systemRegistration = null
        super.onDestroyView()
    }

    private fun initials(name: String): String = name.split(" ").filter { it.isNotBlank() }
        .takeLast(2).map { it.first() }.joinToString("").uppercase()

    private fun toast(message: String) = Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
