package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.model.SchoolClass
import com.deliveryapp.project_qlsv_v2.data.model.Subject
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

class CreateClassFragment : Fragment() {
    private val editingClassId: String
        get() = arguments?.getString(ARG_CLASS_ID).orEmpty()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_create_class, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        val title = view.findViewById<TextView>(R.id.tvClassFormTitle)
        val codeField = view.findViewById<EditText>(R.id.edtClassCode)
        val nameField = view.findViewById<EditText>(R.id.edtClassName)
        val cohortField = view.findViewById<EditText>(R.id.edtCohort)
        val semesterField = view.findViewById<EditText>(R.id.edtSemester)
        val subjectField = view.findViewById<EditText>(R.id.edtSelectedSubject)
        val dayField = view.findViewById<EditText>(R.id.edtClassDay)
        val periodField = view.findViewById<EditText>(R.id.edtClassPeriod)
        val roomField = view.findViewById<EditText>(R.id.edtClassRoom)
        val startWeekField = view.findViewById<EditText>(R.id.edtClassStartWeek)
        val endWeekField = view.findViewById<EditText>(R.id.edtClassEndWeek)
        val isEditing = editingClassId.isNotBlank()
        val classToken = UUID.randomUUID().toString().take(4).uppercase(Locale.ROOT)

        val saveButton = view.findViewById<Button>(R.id.btnSaveAndContinue)
        saveButton.isEnabled = false
        if (isEditing) {
            title.text = "Sửa lớp học"
            saveButton.text = "Lưu thay đổi"
            FirebaseRepository.loadClass(editingClassId) { result ->
                if (!isAdded) return@loadClass
                result.onSuccess { schoolClass ->
                    codeField.setText(schoolClass.classCode)
                    nameField.setText(schoolClass.className)
                    cohortField.setText(schoolClass.cohort)
                    semesterField.setText(schoolClass.semester)
                    subjectField.setText(schoolClass.subjectName)
                    dayField.setText(schoolClass.dayOfWeek)
                    periodField.setText(schoolClass.studyPeriod)
                    roomField.setText(schoolClass.room)
                    startWeekField.setText(schoolClass.startWeek.toString())
                    endWeekField.setText(schoolClass.endWeek.toString())
                    AppSession.selectedSubjectId = schoolClass.subjectId
                    AppSession.selectedSubjectName = schoolClass.subjectName
                    saveButton.isEnabled = true
                }.onFailure {
                    toast(it.message ?: "Không tải được lớp")
                    parentFragmentManager.popBackStack()
                }
            }
        } else {
            val selectedSubjectId = AppSession.selectedSubjectId.orEmpty()
            if (selectedSubjectId.isBlank()) {
                toast("Hãy chọn một môn học trước khi tạo lớp")
                parentFragmentManager.popBackStack()
                return
            }
            FirebaseRepository.loadSubject(selectedSubjectId) { result ->
                if (!isAdded) return@loadSubject
                result.onSuccess { subject ->
                    subjectField.setText("${subject.subjectCode} • ${subject.subjectName}")
                    val codePrefix = subject.subjectCode.trim().uppercase(Locale.ROOT)
                        .replace(Regex("[^A-Z0-9]"), "")
                        .ifBlank { "LOP" }
                    codeField.setText("$codePrefix-${LocalDate.now().year}-$classToken")
                    if (nameField.text.isNullOrBlank()) nameField.setText(subject.subjectName)
                    saveButton.isEnabled = true
                }.onFailure {
                    toast(it.message ?: "Không tải được môn học đã chọn")
                    parentFragmentManager.popBackStack()
                }
            }
        }

        saveButton.setOnClickListener {
            val code = codeField.text.toString().trim()
            val name = nameField.text.toString().trim()
            val cohort = cohortField.text.toString().trim()
            val semester = semesterField.text.toString().trim()
            val subjectId = AppSession.selectedSubjectId.orEmpty()
            val startWeek = startWeekField.text.toString().toIntOrNull()
            val endWeek = endWeekField.text.toString().toIntOrNull()
            if (code.isBlank() || name.isBlank() || subjectId.isBlank()) {
                toast("Vui lòng chọn Khoa → Môn học trước, sau đó nhập đủ thông tin lớp")
                return@setOnClickListener
            }
            if (startWeek == null || endWeek == null || startWeek !in 1..53 || endWeek !in 1..53 || startWeek > endWeek) {
                toast("Tuần học phải từ 1 đến 53 và tuần bắt đầu không được sau tuần kết thúc")
                return@setOnClickListener
            }
            saveButton.isEnabled = false
            FirebaseRepository.loadSubject(subjectId) { subjectResult ->
                if (!isAdded) return@loadSubject
                subjectResult.onSuccess { subject ->
                    FirebaseRepository.loadFaculties { facultyResult ->
                        if (!isAdded) return@loadFaculties
                        facultyResult.onSuccess { faculties ->
                            val facultyName = faculties.firstOrNull { it.facultyId == subject.facultyId }
                                ?.facultyName.orEmpty().ifBlank { subject.facultyId }
                            val schoolClass = createSchoolClass(
                                subject = subject,
                                facultyName = facultyName,
                                code = code,
                                name = name,
                                cohort = cohort,
                                semester = semester,
                                day = dayField.text.toString().trim(),
                                period = periodField.text.toString().trim(),
                                room = roomField.text.toString().trim(),
                                startWeek = startWeek,
                                endWeek = endWeek
                            )
                            val callback: (Result<Unit>) -> Unit = { result ->
                                if (isAdded) {
                                    saveButton.isEnabled = true
                                    result.onSuccess {
                                        if (isEditing) {
                                            toast("Đã cập nhật lớp $code")
                                            parentFragmentManager.popBackStack()
                                        } else {
                                            toast("Đã tạo lớp $code")
                                            (requireActivity() as MainActivity).showFragment(AddStudentsFragment())
                                        }
                                    }.onFailure { toast(it.message ?: "Không thể lưu lớp") }
                                }
                            }
                            if (isEditing) FirebaseRepository.updateClass(schoolClass, callback)
                            else FirebaseRepository.createClass(schoolClass, callback)
                        }.onFailure {
                            saveButton.isEnabled = true
                            toast(it.message ?: "Không tải được khoa của môn học")
                        }
                    }
                }.onFailure {
                    saveButton.isEnabled = true
                    toast(it.message ?: "Không tải được môn học")
                }
            }
        }
    }

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()

    private fun createSchoolClass(
        subject: Subject,
        facultyName: String,
        code: String,
        name: String,
        cohort: String,
        semester: String,
        day: String,
        period: String,
        room: String,
        startWeek: Int,
        endWeek: Int
    ) = SchoolClass(
        classId = editingClassId,
        classCode = code,
        className = name,
        cohort = cohort,
        semester = semester,
        academicYear = semester.substringAfter("•", semester).trim(),
        facultyId = subject.facultyId,
        subjectId = subject.subjectId,
        subjectName = subject.subjectName,
        department = facultyName,
        dayOfWeek = day,
        studyPeriod = period,
        room = room,
        startWeek = startWeek,
        endWeek = endWeek
    )

    companion object {
        private const val ARG_CLASS_ID = "classId"

        fun newInstance(classId: String) = CreateClassFragment().apply {
            arguments = Bundle().apply { putString(ARG_CLASS_ID, classId) }
        }
    }
}
