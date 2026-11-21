package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.ScheduleOptions
import com.deliveryapp.project_qlsv_v2.data.model.SchoolClass
import com.deliveryapp.project_qlsv_v2.data.model.Subject
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

/** Tạo / sửa lớp học phần. Môn học luôn được chọn từ màn Khoa → Môn học trước đó. */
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
        val termSpinner = view.findViewById<Spinner>(R.id.spinnerSemesterTerm)
        val yearField = view.findViewById<EditText>(R.id.edtAcademicYear)
        val subjectField = view.findViewById<EditText>(R.id.edtSelectedSubject)
        val daySpinner = view.findViewById<Spinner>(R.id.spinnerClassDay)
        val periodSpinner = view.findViewById<Spinner>(R.id.spinnerClassPeriod)
        val roomField = view.findViewById<EditText>(R.id.edtClassRoom)
        val startWeekField = view.findViewById<EditText>(R.id.edtClassStartWeek)
        val endWeekField = view.findViewById<EditText>(R.id.edtClassEndWeek)
        val isEditing = editingClassId.isNotBlank()
        val classToken = UUID.randomUUID().toString().take(4).uppercase(Locale.ROOT)

        fun bindSpinner(spinner: Spinner, options: List<String>) {
            spinner.adapter = ArrayAdapter(requireContext(), R.layout.item_spinner, options)
                .apply { setDropDownViewResource(R.layout.item_spinner_dropdown) }
        }
        bindSpinner(termSpinner, ScheduleOptions.TERMS)
        bindSpinner(daySpinner, ScheduleOptions.DAYS)
        bindSpinner(periodSpinner, ScheduleOptions.PERIODS)
        termSpinner.setSelection(ScheduleOptions.TERMS.indexOf(ScheduleOptions.currentTerm()).coerceAtLeast(0))
        yearField.setText(ScheduleOptions.currentAcademicYear())
        endWeekField.setText(ScheduleOptions.DEFAULT_MAX_WEEK.toString())

        /** Chọn giá trị trong spinner; nếu là dữ liệu cũ không nằm trong danh sách chuẩn thì thêm vào đầu danh sách. */
        fun select(spinner: Spinner, options: List<String>, value: String) {
            val clean = value.trim()
            if (clean.isBlank()) return
            val index = options.indexOfFirst { it.equals(clean, ignoreCase = true) }
            if (index >= 0) {
                spinner.setSelection(index)
            } else {
                bindSpinner(spinner, listOf(clean) + options)
                spinner.setSelection(0)
            }
        }

        val saveButton = view.findViewById<Button>(R.id.btnSaveAndContinue)
        saveButton.isEnabled = false
        if (isEditing) {
            title.text = "Sửa lớp học phần"
            saveButton.text = "Lưu thay đổi"
            FirebaseRepository.loadClass(editingClassId) { result ->
                if (!isAdded) return@loadClass
                result.onSuccess { schoolClass ->
                    codeField.setText(schoolClass.classCode)
                    nameField.setText(schoolClass.className)
                    cohortField.setText(schoolClass.cohort)
                    termSpinner.setSelection(ScheduleOptions.TERMS.indexOf(ScheduleOptions.termOf(schoolClass.semester)).coerceAtLeast(0))
                    yearField.setText(ScheduleOptions.academicYearOf(schoolClass.semester))
                    subjectField.setText(schoolClass.subjectName)
                    select(daySpinner, ScheduleOptions.DAYS, schoolClass.dayOfWeek)
                    select(periodSpinner, ScheduleOptions.PERIODS, schoolClass.studyPeriod)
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
                toast("Hãy chọn Khoa → Môn học trước khi tạo lớp")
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
            val academicYear = ScheduleOptions.normalizeAcademicYear(yearField.text.toString())
            val room = roomField.text.toString().trim()
            val subjectId = AppSession.selectedSubjectId.orEmpty()
            val startWeek = startWeekField.text.toString().toIntOrNull()
            val endWeek = endWeekField.text.toString().toIntOrNull()
            if (code.isBlank() || name.isBlank() || subjectId.isBlank()) {
                toast("Vui lòng chọn Khoa → Môn học trước, sau đó nhập tên lớp")
                return@setOnClickListener
            }
            if (academicYear == null) {
                toast("Năm học phải có dạng 2026–2027 (hai năm liên tiếp)")
                return@setOnClickListener
            }
            if (room.isBlank()) {
                toast("Vui lòng nhập phòng học")
                return@setOnClickListener
            }
            if (startWeek == null || endWeek == null ||
                startWeek !in 1..ScheduleOptions.MAX_WEEK || endWeek !in 1..ScheduleOptions.MAX_WEEK || startWeek > endWeek
            ) {
                toast("Tuần học phải từ 1 đến ${ScheduleOptions.MAX_WEEK} và tuần bắt đầu không được sau tuần kết thúc")
                return@setOnClickListener
            }
            val semester = ScheduleOptions.composeSemester(termSpinner.selectedItem.toString(), academicYear)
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
                                academicYear = academicYear,
                                day = daySpinner.selectedItem.toString(),
                                period = periodSpinner.selectedItem.toString(),
                                room = room,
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
                                            // Bỏ form tạo lớp khỏi back stack để nút quay lại về danh sách lớp.
                                            // Lấy activity TRƯỚC khi pop: sau khi pop, fragment này không còn gắn với activity.
                                            val host = requireActivity() as MainActivity
                                            parentFragmentManager.popBackStackImmediate()
                                            host.showFragment(AddStudentsFragment())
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
        academicYear: String,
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
        academicYear = academicYear,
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
