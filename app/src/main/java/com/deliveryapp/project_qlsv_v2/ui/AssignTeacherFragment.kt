package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.model.UserProfile
import com.google.firebase.firestore.ListenerRegistration

class AssignTeacherFragment : Fragment() {
    private var registration: ListenerRegistration? = null
    private var teachers = emptyList<UserProfile>()
    private var currentTeacherUid = ""
    private var classLoaded = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_assign_teacher, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        val completeButton = view.findViewById<Button>(R.id.btnComplete)
        val teacherSpinner = view.findViewById<Spinner>(R.id.spinnerTeachers)
        val subjectCodeField = view.findViewById<EditText>(R.id.edtSubjectCode)
        val subjectNameField = view.findViewById<EditText>(R.id.edtSubjectName)
        subjectCodeField.setText(AppSession.selectedSubjectId.orEmpty())
        subjectNameField.setText(AppSession.selectedSubjectName.orEmpty())
        val classId = AppSession.selectedClassId
        view.findViewById<TextView>(R.id.tvAssignmentClass).text =
            classId?.let { "Lớp phụ trách: $it" } ?: "Lớp chưa được chọn"
        completeButton.isEnabled = false

        fun refreshTeacherSelection() {
            if (!classLoaded || teachers.isEmpty()) return
            val currentIndex = teachers.indexOfFirst { it.uid == currentTeacherUid }
            if (currentIndex >= 0) teacherSpinner.setSelection(currentIndex)
            completeButton.isEnabled = !classId.isNullOrBlank()
        }

        if (!classId.isNullOrBlank()) {
            FirebaseRepository.loadClass(classId) { result ->
                if (!isAdded) return@loadClass
                result.onSuccess { schoolClass ->
                    classLoaded = true
                    currentTeacherUid = schoolClass.teacherUid
                    subjectCodeField.setText(schoolClass.subjectId)
                    subjectNameField.setText(schoolClass.subjectName)
                    AppSession.selectedSubjectId = schoolClass.subjectId
                    AppSession.selectedSubjectName = schoolClass.subjectName
                    view.findViewById<TextView>(R.id.tvAssignmentClass).text = buildString {
                        append("Lớp: ${schoolClass.classCode} • ${schoolClass.className}")
                        append("\nMôn: ${schoolClass.subjectName}")
                        append("\nGiảng viên hiện tại: ${schoolClass.teacherName.ifBlank { "Chưa phân công" }}")
                    }
                    view.findViewById<TextView>(R.id.tvAssignTeacherTitle).text =
                        if (currentTeacherUid.isBlank()) "Phân công giảng viên" else "Đổi giảng viên"
                    completeButton.text =
                        if (currentTeacherUid.isBlank()) "Xác nhận phân công" else "Xác nhận đổi giảng viên"
                    refreshTeacherSelection()
                }.onFailure {
                    toast(it.message ?: "Không tải được thông tin lớp")
                }
            }
        }

        registration = FirebaseRepository.observeApprovedTeachers(
            onChange = { approvedTeachers ->
                if (!isAdded) return@observeApprovedTeachers
                teachers = approvedTeachers
                teacherSpinner.adapter = ArrayAdapter(
                    requireContext(),
                    android.R.layout.simple_spinner_dropdown_item,
                    approvedTeachers.map { "${it.fullName} • ${it.teacherCode}" }
                )
                refreshTeacherSelection()
            },
            onError = { toast(it.message ?: "Không tải được giảng viên") }
        )

        completeButton.setOnClickListener {
            val selectedTeacher = teachers.getOrNull(teacherSpinner.selectedItemPosition)
            if (selectedTeacher == null) {
                toast("Hãy chọn một giảng viên đã được duyệt")
                return@setOnClickListener
            }
            completeButton.isEnabled = false
            FirebaseRepository.createAssignment(
                teacherUid = selectedTeacher.uid,
                subjectCode = subjectCodeField.text.toString(),
                subjectName = subjectNameField.text.toString()
            ) { result ->
                if (!isAdded) return@createAssignment
                completeButton.isEnabled = true
                result.onSuccess { assignment ->
                    AppSession.selectedSubjectId = null
                    AppSession.selectedSubjectName = null
                    Toast.makeText(
                        requireContext(),
                        "Đã phân công ${assignment.teacherName} cho ${assignment.classCode}",
                        Toast.LENGTH_LONG
                    ).show()
                    (requireActivity() as MainActivity).showRootFragment(AdminDashboardFragment())
                }.onFailure {
                    Toast.makeText(requireContext(), it.message ?: "Phân công thất bại", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onDestroyView() {
        registration?.remove()
        registration = null
        super.onDestroyView()
    }

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
