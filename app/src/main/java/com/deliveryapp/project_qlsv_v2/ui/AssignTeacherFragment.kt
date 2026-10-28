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

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_assign_teacher, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        val completeButton = view.findViewById<Button>(R.id.btnComplete)
        val teacherSpinner = view.findViewById<Spinner>(R.id.spinnerTeachers)
        val subjectCodeField = view.findViewById<EditText>(R.id.edtSubjectCode)
        val subjectNameField = view.findViewById<EditText>(R.id.edtSubjectName)
        val classId = AppSession.selectedClassId
        view.findViewById<TextView>(R.id.tvAssignmentClass).text =
            classId?.let { "Lớp phụ trách: $it" } ?: "Lớp chưa được chọn"
        completeButton.isEnabled = false

        registration = FirebaseRepository.observeApprovedTeachers(
            onChange = { approvedTeachers ->
                if (!isAdded) return@observeApprovedTeachers
                teachers = approvedTeachers
                teacherSpinner.adapter = ArrayAdapter(
                    requireContext(),
                    android.R.layout.simple_spinner_dropdown_item,
                    approvedTeachers.map { "${it.fullName} • ${it.teacherCode}" }
                )
                completeButton.isEnabled = !classId.isNullOrBlank() && approvedTeachers.isNotEmpty()
                view.findViewById<TextView>(R.id.tvAssignmentCondition).text = when {
                    classId.isNullOrBlank() -> "Hãy tạo hoặc chọn lớp trước khi phân công"
                    approvedTeachers.isEmpty() -> "Chưa có giảng viên được Admin duyệt"
                    else -> "✓  ĐỦ ĐIỀU KIỆN PHÂN CÔNG\n     Lớp $classId • ${approvedTeachers.size} giảng viên khả dụng"
                }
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
