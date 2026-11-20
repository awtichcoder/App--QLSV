package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.text.InputType
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.InfoAdapter
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.model.Faculty
import com.deliveryapp.project_qlsv_v2.data.model.Subject
import com.deliveryapp.project_qlsv_v2.model.InfoItem
import com.google.firebase.firestore.ListenerRegistration

class AcademicDataFragment : Fragment() {
    private enum class Mode { FACULTIES, SUBJECTS, CLASSES }

    private var facultyRegistration: ListenerRegistration? = null
    private var classRegistration: ListenerRegistration? = null
    private var subjectRegistration: ListenerRegistration? = null
    private var currentMode = Mode.FACULTIES
    private var selectedFacultyId: String? = null
    private var faculties = emptyList<Faculty>()
    private var facultyItems = emptyList<InfoItem>()
    private var subjects = emptyList<Subject>()
    private var classes = emptyList<com.deliveryapp.project_qlsv_v2.data.model.SchoolClass>()
    private var searchKeyword = ""
    private lateinit var dataAdapter: InfoAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Bắt đầu từ cấp Khoa; không giữ môn/lớp đã chọn từ lần thao tác trước.
        if (savedInstanceState == null) {
            AppSession.selectedSubjectId = null
            AppSession.selectedSubjectName = null
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_academic_data, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        val activity = requireActivity() as MainActivity
        view.findViewById<View>(R.id.btnBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        dataAdapter = InfoAdapter(
            initialItems = emptyList(),
            onClick = { item ->
                when (currentMode) {
                    Mode.FACULTIES -> {
                        selectedFacultyId = item.id
                        currentMode = Mode.SUBJECTS
                        render(view)
                    }
                    Mode.CLASSES -> {
                        AppSession.selectedClassId = item.id
                        activity.showFragment(AddStudentsFragment())
                    }
                    Mode.SUBJECTS -> {
                        AppSession.selectedSubjectId = item.id
                        AppSession.selectedSubjectName = item.title
                        currentMode = Mode.CLASSES
                        render(view)
                    }
                }
            },
            onAction = { item ->
                when (currentMode) {
                    Mode.FACULTIES -> faculties.firstOrNull { it.facultyId == item.id }?.let(::showFacultyActions)
                    Mode.SUBJECTS -> subjects.firstOrNull { it.subjectId == item.id }?.let(::showSubjectActions)
                    Mode.CLASSES -> showClassActions(activity, item)
                }
            }
        )
        view.findViewById<RecyclerView>(R.id.rvAcademicData).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = dataAdapter
        }

        view.findViewById<View>(R.id.btnAddAcademic).setOnClickListener {
            when (currentMode) {
                Mode.FACULTIES -> showFacultyDialog()
                Mode.CLASSES -> activity.showFragment(CreateClassFragment())
                Mode.SUBJECTS -> showSubjectDialog()
            }
        }
        view.findViewById<View>(R.id.btnFacultiesTab).setOnClickListener {
            currentMode = Mode.FACULTIES
            render(view)
        }
        view.findViewById<View>(R.id.btnSubjectsTab).setOnClickListener {
            if (selectedFacultyId.isNullOrBlank()) {
                toast("Hãy chọn một khoa trước")
                return@setOnClickListener
            }
            currentMode = Mode.SUBJECTS
            render(view)
        }
        view.findViewById<View>(R.id.btnClassesTab).setOnClickListener {
            if (AppSession.selectedSubjectId.isNullOrBlank()) {
                toast("Hãy chọn một môn học trước")
                return@setOnClickListener
            }
            currentMode = Mode.CLASSES
            render(view)
        }
        view.findViewById<EditText>(R.id.edtAcademicSearch).doAfterTextChanged { editable ->
            searchKeyword = editable.toString().trim()
            render(view)
        }

        facultyRegistration = FirebaseRepository.observeFaculties(
            onChange = { faculties ->
                this.faculties = faculties
                facultyItems = faculties.map { faculty ->
                    InfoItem(
                        faculty.facultyCode.take(2),
                        faculty.facultyName,
                        faculty.facultyCode,
                        if (faculty.status == "ACTIVE") "Hoạt động" else faculty.status,
                        faculty.facultyId,
                        actionsEnabled = true
                    )
                }
                render(view)
            },
            onError = { toast(it.message ?: "Không tải được danh sách khoa") }
        )
        classRegistration = FirebaseRepository.observeClasses(
            onChange = { classes ->
                this.classes = classes
                render(view)
            },
            onError = { toast(it.message ?: "Không tải được danh sách lớp") }
        )
        subjectRegistration = FirebaseRepository.observeSubjects(
            onChange = { subjects ->
                this.subjects = subjects
                render(view)
            },
            onError = { toast(it.message ?: "Không tải được danh sách môn học") }
        )
        render(view)
    }

    private fun render(view: View) {
        val facultiesTab = view.findViewById<TextView>(R.id.btnFacultiesTab)
        val classesTab = view.findViewById<TextView>(R.id.btnClassesTab)
        val subjectsTab = view.findViewById<TextView>(R.id.btnSubjectsTab)
        val tabs = listOf(facultiesTab, subjectsTab, classesTab)
        val activeTab = when (currentMode) {
            Mode.FACULTIES -> facultiesTab
            Mode.SUBJECTS -> subjectsTab
            Mode.CLASSES -> classesTab
        }
        activeTab.setBackgroundResource(R.drawable.bg_step)
        activeTab.setTextColor(ContextCompat.getColor(requireContext(), R.color.blue_700))
        activeTab.setTypeface(activeTab.typeface, android.graphics.Typeface.BOLD)
        tabs.filterNot { it === activeTab }.forEach { inactiveTab ->
            inactiveTab.setBackgroundResource(R.drawable.bg_card)
            inactiveTab.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
            inactiveTab.setTypeface(inactiveTab.typeface, android.graphics.Typeface.NORMAL)
        }

        val source = when (currentMode) {
            Mode.FACULTIES -> facultyItems
            Mode.SUBJECTS -> subjects.filter { it.facultyId == selectedFacultyId }.map { subject ->
                InfoItem(subject.subjectCode.take(2), subject.subjectName, subject.subjectCode,
                    "${subject.credits} tín chỉ • ${subject.processWeight}/${subject.midtermWeight}/${subject.finalWeight}",
                    subject.subjectId, actionsEnabled = true)
            }
            Mode.CLASSES -> classes.filter { schoolClass ->
                schoolClass.subjectId == AppSession.selectedSubjectId
            }.sortedBy { it.classCode }.map { schoolClass ->
                InfoItem(schoolClass.classCode.takeLast(3), schoolClass.classCode,
                    "${schoolClass.className} • ${schoolClass.dayOfWeek} ${schoolClass.studyPeriod} • Tuần ${schoolClass.startWeek}–${schoolClass.endWeek}\n" +
                        "GV: ${schoolClass.teacherName.ifBlank { "Chưa phân công" }}",
                    schoolClass.room.ifBlank { "Chưa có phòng" }, schoolClass.classId, actionsEnabled = true)
            }
        }
        val filtered = if (searchKeyword.isBlank()) source else source.filter {
            it.title.contains(searchKeyword, true) || it.subtitle.contains(searchKeyword, true)
        }
        dataAdapter.submitList(filtered)

        val facultyName = faculties.firstOrNull { it.facultyId == selectedFacultyId }?.facultyName
        view.findViewById<TextView>(R.id.tvAcademicPath).text = when (currentMode) {
            Mode.FACULTIES -> "Chạm một khoa để xem môn học của khoa đó"
            Mode.SUBJECTS -> "Khoa: ${facultyName ?: "—"}  •  Chạm một môn để xem lớp học phần"
            Mode.CLASSES -> "Khoa: ${facultyName ?: "—"}  ›  Môn: ${AppSession.selectedSubjectName ?: "—"}"
        }
        view.findViewById<TextView>(R.id.tvAcademicEmpty).apply {
            visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
            text = when (currentMode) {
                Mode.FACULTIES -> "Chưa có khoa. Bấm ＋ để thêm khoa."
                Mode.SUBJECTS -> "Khoa này chưa có môn học. Bấm ＋ để thêm môn học."
                Mode.CLASSES -> "Môn này chưa có lớp học phần. Bấm ＋ để tạo lớp."
            }
        }
    }

    private fun showFacultyDialog(existing: Faculty? = null) {
        val container = dialogFields("Mã khoa", "Tên khoa")
        val code = container.getChildAt(0) as EditText
        val name = container.getChildAt(1) as EditText
        code.setText(existing?.facultyCode.orEmpty())
        name.setText(existing?.facultyName.orEmpty())
        code.isEnabled = existing == null
        AlertDialog.Builder(requireContext())
            .setTitle(if (existing == null) "Thêm khoa" else "Sửa khoa")
            .setView(container)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                FirebaseRepository.saveFaculty(Faculty(facultyCode = code.text.toString(), facultyName = name.text.toString())) { result ->
                    if (!isAdded) return@saveFaculty
                    result.onSuccess { toast("Đã lưu khoa") }.onFailure { toast(it.message ?: "Không thể lưu khoa") }
                }
            }.show()
    }

    private fun showSubjectDialog(existing: Subject? = null) {
        val facultyId = existing?.facultyId ?: selectedFacultyId.orEmpty()
        if (facultyId.isBlank()) {
            toast("Hãy chọn một khoa trước")
            return
        }
        val container = dialogFields(
            "Tên môn", "Số tín chỉ",
            "% Quá trình", "% Giữa kỳ", "% Cuối kỳ"
        )
        val name = container.getChildAt(0) as EditText
        val credits = container.getChildAt(1) as EditText
        val processWeight = container.getChildAt(2) as EditText
        val midtermWeight = container.getChildAt(3) as EditText
        val finalWeight = container.getChildAt(4) as EditText
        name.setText(existing?.subjectName.orEmpty())
        credits.setText(existing?.credits?.toString().orEmpty())
        processWeight.setText((existing?.processWeight ?: 20).toString())
        midtermWeight.setText((existing?.midtermWeight ?: 30).toString())
        finalWeight.setText((existing?.finalWeight ?: 50).toString())
        listOf(credits, processWeight, midtermWeight, finalWeight).forEach {
            it.inputType = InputType.TYPE_CLASS_NUMBER
        }
        AlertDialog.Builder(requireContext())
            .setTitle(if (existing == null) "Thêm môn học" else "Sửa môn học")
            .setMessage(if (existing == null) {
                "Mã môn sẽ được hệ thống tự sinh. Tên môn không được trùng trong cùng khoa."
            } else {
                "Mã môn ${existing.subjectCode} được giữ nguyên. Tổng ba trọng số phải bằng 100%."
            })
            .setView(container)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                FirebaseRepository.saveSubject(Subject(
                    subjectId = existing?.subjectId.orEmpty(),
                    subjectCode = existing?.subjectCode.orEmpty(),
                    subjectName = name.text.toString(),
                    facultyId = facultyId,
                    credits = credits.text.toString().toIntOrNull() ?: 3,
                    processWeight = processWeight.text.toString().toIntOrNull() ?: 20,
                    midtermWeight = midtermWeight.text.toString().toIntOrNull() ?: 30,
                    finalWeight = finalWeight.text.toString().toIntOrNull() ?: 50
                )) { result ->
                    if (!isAdded) return@saveSubject
                    result.onSuccess { toast("Đã lưu môn học") }.onFailure { toast(it.message ?: "Không thể lưu môn học") }
                }
            }.show()
    }

    private fun showFacultyActions(faculty: Faculty) {
        AlertDialog.Builder(requireContext()).setTitle(faculty.facultyName)
            .setItems(arrayOf("Sửa khoa", "Xóa khoa")) { _, which ->
                if (which == 0) showFacultyDialog(faculty)
                else FirebaseRepository.deleteFaculty(faculty.facultyId) { result ->
                    if (!isAdded) return@deleteFaculty
                    result.onSuccess { toast("Đã xóa khoa") }.onFailure { toast(it.message ?: "Không thể xóa khoa") }
                }
            }.show()
    }

    private fun showSubjectActions(subject: Subject) {
        AlertDialog.Builder(requireContext()).setTitle(subject.subjectName)
            .setItems(arrayOf("Sửa môn học", "Xóa môn học")) { _, which ->
                if (which == 0) showSubjectDialog(subject)
                else FirebaseRepository.deleteSubject(subject.subjectId) { result ->
                    if (!isAdded) return@deleteSubject
                    result.onSuccess { toast("Đã xóa môn học") }.onFailure { toast(it.message ?: "Không thể xóa môn học") }
                }
            }.show()
    }

    private fun dialogFields(vararg hints: String): LinearLayout = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(48, 8, 48, 0)
        hints.forEach { hint ->
            addView(EditText(context).apply {
                this.hint = hint
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
                setHintTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun showClassActions(activity: MainActivity, item: InfoItem) {
        val schoolClass = classes.firstOrNull { it.classId == item.id }
        AlertDialog.Builder(requireContext())
            .setTitle(item.title)
            .setItems(arrayOf("Thêm / xem sinh viên", "Phân công / đổi giảng viên", "Sửa lớp", "Xóa lớp")) { _, which ->
                when (which) {
                    0 -> {
                        AppSession.selectedClassId = item.id
                        activity.showFragment(AddStudentsFragment())
                    }
                    1 -> {
                        AppSession.selectedClassId = item.id
                        AppSession.selectedSubjectId = schoolClass?.subjectId
                        AppSession.selectedSubjectName = schoolClass?.subjectName
                        activity.showFragment(AssignTeacherFragment())
                    }
                    2 -> activity.showFragment(CreateClassFragment.newInstance(item.id))
                    3 -> confirmDeleteClass(item)
                }
            }
            .show()
    }

    private fun confirmDeleteClass(item: InfoItem) {
        AlertDialog.Builder(requireContext())
            .setTitle("Xóa lớp ${item.title}?")
            .setMessage("Phân công giảng dạy và bảng điểm của lớp sẽ bị xóa vĩnh viễn. Sinh viên trong lớp vẫn được giữ lại trong danh sách sinh viên (chỉ bị gỡ khỏi lớp này). Bạn có chắc chắn muốn tiếp tục?")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa") { _, _ ->
                FirebaseRepository.deleteClass(item.id) { result ->
                    if (!isAdded) return@deleteClass
                    result.onSuccess {
                        if (AppSession.selectedClassId == item.id) AppSession.selectedClassId = null
                        toast("Đã xóa lớp ${item.title}")
                    }.onFailure { toast(it.message ?: "Không thể xóa lớp") }
                }
            }
            .show()
    }

    override fun onDestroyView() {
        facultyRegistration?.remove()
        facultyRegistration = null
        classRegistration?.remove()
        classRegistration = null
        subjectRegistration?.remove()
        subjectRegistration = null
        super.onDestroyView()
    }

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
