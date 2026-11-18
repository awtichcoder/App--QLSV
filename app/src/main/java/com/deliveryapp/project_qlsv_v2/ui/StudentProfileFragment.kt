package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.model.enrolledClassIds

class StudentProfileFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_student_profile, container, false)
    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        val studentId = AppSession.selectedStudentId.orEmpty()
        val readOnly = arguments?.getBoolean(ARG_READ_ONLY) == true
        if (readOnly) {
            view.findViewById<View>(R.id.btnEditStudent).visibility = View.GONE
            view.findViewById<View>(R.id.btnDeleteStudent).visibility = View.GONE
        }
        view.findViewById<View>(R.id.btnEditStudent).setOnClickListener {
            (requireActivity() as MainActivity).showFragment(ManualStudentFragment.newInstance(studentId))
        }
        view.findViewById<View>(R.id.btnDeleteStudent).setOnClickListener {
            confirmDeleteStudent(studentId)
        }
        FirebaseRepository.loadStudent(studentId) { result ->
            if (!isAdded) return@loadStudent
            result.onSuccess { student ->
                view.findViewById<TextView>(R.id.tvStudentAvatar).text = initials(student.fullName)
                view.findViewById<TextView>(R.id.tvStudentProfileName).text = student.fullName
                view.findViewById<TextView>(R.id.tvStudentCodeClass).text =
                    "${student.studentCode} • ${student.enrolledClassIds().joinToString(", ")}"
                view.findViewById<TextView>(R.id.tvStudentPersonalInfo).text =
                    "Ngày sinh: ${student.dateOfBirth.ifBlank { "Chưa cập nhật" }}\n\n" +
                    "Giới tính: ${student.gender.ifBlank { "Chưa cập nhật" }}\n\n" +
                    "Email: ${student.email.ifBlank { "Chưa cập nhật" }}\n\n" +
                    "Điện thoại: ${student.phone.ifBlank { "Chưa cập nhật" }}\n\n" +
                    "Địa chỉ: ${student.address.ifBlank { "Chưa cập nhật" }}"
                var facultyName = student.facultyId.ifBlank { "Chưa cập nhật" }
                var loadedResults: List<com.deliveryapp.project_qlsv_v2.data.model.StudentResult>? = null
                fun renderAcademicInfo() {
                    val results = loadedResults ?: return
                    val average = results.map { it.averageScore }.takeIf { it.isNotEmpty() }?.average()
                    view.findViewById<TextView>(R.id.tvStudentAcademicInfo).text =
                        "Khoa: $facultyName\n\n" +
                        "Ngành: ${student.major.ifBlank { "Chưa cập nhật" }}\n\n" +
                        "Lớp: ${student.enrolledClassIds().joinToString(", ")}\n\n" +
                        "Trạng thái: ${if (student.status == "ACTIVE") "Đang học" else student.status}\n\n" +
                        "Số môn đã có điểm: ${results.size}\n\n" +
                        "Điểm trung bình: ${average?.let(::formatScore) ?: "Chưa có"}"
                }
                FirebaseRepository.loadFaculties { facultyResult ->
                    if (!isAdded) return@loadFaculties
                    facultyResult.onSuccess { faculties ->
                        facultyName = faculties.firstOrNull { it.facultyId == student.facultyId }
                            ?.facultyName ?: facultyName
                    }
                    renderAcademicInfo()
                }
                FirebaseRepository.loadStudentResults(student.studentId) { gradesResult ->
                    if (!isAdded) return@loadStudentResults
                    gradesResult.onSuccess { results ->
                        loadedResults = results
                        renderAcademicInfo()
                    }.onFailure { toast(it.message ?: "Không tải được kết quả") }
                }
            }.onFailure { toast(it.message ?: "Không tải được hồ sơ sinh viên") }
        }
        view.findViewById<View>(R.id.btnViewResults).setOnClickListener {
            (requireActivity() as MainActivity).showFragment(StudentResultsFragment())
        }
    }

    private fun initials(name: String): String = name.split(" ").filter { it.isNotBlank() }
        .takeLast(2).map { it.first() }.joinToString("").uppercase()

    private fun formatScore(score: Double): String = "%.2f".format(score)

    private fun confirmDeleteStudent(studentId: String) {
        AlertDialog.Builder(requireContext())
            .setTitle("Xóa sinh viên?")
            .setMessage("Chỉ có thể xóa sinh viên chưa có điểm. Thao tác này không thể hoàn tác.")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa") { _, _ ->
                FirebaseRepository.deleteStudent(studentId) { result ->
                    if (!isAdded) return@deleteStudent
                    result.onSuccess {
                        AppSession.selectedStudentId = null
                        toast("Đã xóa sinh viên")
                        parentFragmentManager.popBackStack()
                    }.onFailure { toast(it.message ?: "Không thể xóa sinh viên") }
                }
            }
            .show()
    }

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()

    companion object {
        private const val ARG_READ_ONLY = "readOnly"
        fun newInstance(readOnly: Boolean) = StudentProfileFragment().apply {
            arguments = Bundle().apply { putBoolean(ARG_READ_ONLY, readOnly) }
        }
    }
}
