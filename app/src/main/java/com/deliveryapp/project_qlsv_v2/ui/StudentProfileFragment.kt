package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.AcademicCalculator
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.model.Student
import com.deliveryapp.project_qlsv_v2.data.model.StudentResult
import com.deliveryapp.project_qlsv_v2.data.model.enrolledClassIds

/**
 * Hồ sơ sinh viên. Admin xem/sửa/xóa; chính sinh viên (readOnly) chỉ xem thông tin hành chính,
 * cập nhật SĐT/địa chỉ và đổi mật khẩu.
 */
class StudentProfileFragment : Fragment() {
    private val readOnly: Boolean
        get() = arguments?.getBoolean(ARG_READ_ONLY) == true

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_student_profile, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        val studentId = AppSession.selectedStudentId.orEmpty()
        val activity = requireActivity() as MainActivity
        if (readOnly) {
            view.findViewById<View>(R.id.layoutAdminActions).visibility = View.GONE
            view.findViewById<View>(R.id.btnViewResults).visibility = View.GONE
            view.findViewById<View>(R.id.layoutSelfActions).visibility = View.VISIBLE
        }
        view.findViewById<View>(R.id.btnEditStudent).setOnClickListener {
            activity.showFragment(ManualStudentFragment.newInstance(studentId))
        }
        view.findViewById<View>(R.id.btnDeleteStudent).setOnClickListener {
            confirmDeleteStudent(studentId)
        }
        view.findViewById<View>(R.id.btnViewResults).setOnClickListener {
            activity.showFragment(StudentResultsFragment())
        }
        view.findViewById<View>(R.id.btnStudentContact).setOnClickListener { showContactDialog(view) }
        view.findViewById<View>(R.id.btnStudentChangePassword).setOnClickListener { showPasswordDialog() }
        loadProfile(view, studentId)
    }

    private fun loadProfile(view: View, studentId: String) {
        FirebaseRepository.loadStudent(studentId) { result ->
            if (!isAdded) return@loadStudent
            result.onSuccess { student ->
                currentStudent = student
                view.findViewById<TextView>(R.id.tvStudentAvatar).text = initials(student.fullName)
                view.findViewById<TextView>(R.id.tvStudentProfileName).text = student.fullName
                view.findViewById<TextView>(R.id.tvStudentCodeClass).text =
                    "${student.studentCode} • ${student.enrolledClassIds().joinToString(", ").ifBlank { "Chưa có lớp" }}"
                view.findViewById<TextView>(R.id.tvStudentPersonalInfo).text =
                    "Ngày sinh: ${student.dateOfBirth.ifBlank { "Chưa cập nhật" }}\n\n" +
                    "Giới tính: ${student.gender.ifBlank { "Chưa cập nhật" }}\n\n" +
                    "Email đăng nhập: ${student.email.ifBlank { "Chưa cập nhật" }}\n\n" +
                    "Điện thoại: ${student.phone.ifBlank { "Chưa cập nhật" }}\n\n" +
                    "Địa chỉ: ${student.address.ifBlank { "Chưa cập nhật" }}"
                var facultyName = student.facultyId.ifBlank { "Chưa cập nhật" }
                var loadedResults: List<StudentResult>? = null
                fun renderAcademicInfo() {
                    val results = loadedResults ?: return
                    val gpa = AcademicCalculator.creditWeightedGpa(results.map { it.averageScore to it.credits })
                    view.findViewById<TextView>(R.id.tvStudentAcademicInfo).text =
                        "Khoa: $facultyName\n\n" +
                        "Ngành: ${student.major.ifBlank { "Chưa cập nhật" }}\n\n" +
                        "Lớp học phần: ${student.enrolledClassIds().joinToString(", ").ifBlank { "Chưa có lớp" }}\n\n" +
                        "Trạng thái: ${if (student.status == "ACTIVE") "Đang học" else student.status}\n\n" +
                        "Số môn đã có điểm: ${results.size}\n\n" +
                        "GPA/CPA (thang 4): ${gpa?.let(::formatScore) ?: "Chưa có"}"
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
    }

    private var currentStudent: Student? = null

    private fun showContactDialog(view: View) {
        val fields = fields("Số điện thoại", "Địa chỉ")
        val phone = fields.getChildAt(0) as EditText
        phone.inputType = InputType.TYPE_CLASS_PHONE
        val address = fields.getChildAt(1) as EditText
        phone.setText(currentStudent?.phone.orEmpty())
        address.setText(currentStudent?.address.orEmpty())
        AlertDialog.Builder(requireContext()).setTitle("Cập nhật thông tin liên hệ")
            .setView(fields).setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                FirebaseRepository.updateCurrentStudentContact(phone.text.toString(), address.text.toString()) { result ->
                    if (!isAdded) return@updateCurrentStudentContact
                    result.onSuccess {
                        toast("Đã cập nhật thông tin")
                        loadProfile(view, AppSession.selectedStudentId.orEmpty())
                    }.onFailure { toast(it.message ?: "Không thể cập nhật") }
                }
            }.show()
    }

    private fun showPasswordDialog() {
        val fields = fields("Mật khẩu hiện tại", "Mật khẩu mới", "Nhập lại mật khẩu mới")
        (0 until fields.childCount).forEach { index ->
            (fields.getChildAt(index) as EditText).inputType =
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        AlertDialog.Builder(requireContext()).setTitle("Đổi mật khẩu")
            .setView(fields).setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                val oldPassword = (fields.getChildAt(0) as EditText).text.toString()
                val newPassword = (fields.getChildAt(1) as EditText).text.toString()
                val confirm = (fields.getChildAt(2) as EditText).text.toString()
                if (newPassword != confirm) {
                    toast("Mật khẩu nhập lại không khớp")
                } else {
                    FirebaseRepository.changeCurrentPassword(oldPassword, newPassword) { result ->
                        if (!isAdded) return@changeCurrentPassword
                        result.onSuccess { toast("Đã đổi mật khẩu") }
                            .onFailure { toast(it.message ?: "Không thể đổi mật khẩu") }
                    }
                }
            }.show()
    }

    private fun fields(vararg hints: String) = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(48, 8, 48, 0)
        hints.forEach { label ->
            addView(EditText(context).apply { hint = label }, LinearLayout.LayoutParams(-1, -2))
        }
    }

    private fun initials(name: String): String = name.split(" ").filter { it.isNotBlank() }
        .takeLast(2).map { it.first() }.joinToString("").uppercase()

    private fun formatScore(score: Double): String = "%.2f".format(score)

    private fun confirmDeleteStudent(studentId: String) {
        AlertDialog.Builder(requireContext())
            .setTitle("Xóa sinh viên khỏi hệ thống?")
            .setMessage("Sinh viên bị xóa khỏi TẤT CẢ các lớp và mất tài khoản đăng nhập. Chỉ xóa được khi chưa có điểm; thao tác không thể hoàn tác.\n\nMuốn chỉ gỡ khỏi một lớp, hãy dùng mục \"Xóa khỏi lớp này\" trong danh sách sinh viên của lớp.")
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
