package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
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
import com.deliveryapp.project_qlsv_v2.model.InfoItem
import com.google.firebase.firestore.ListenerRegistration

class AcademicDataFragment : Fragment() {
    private enum class Mode { CLASSES, SUBJECTS }

    private var classRegistration: ListenerRegistration? = null
    private var subjectRegistration: ListenerRegistration? = null
    private var currentMode = Mode.CLASSES
    private var classItems = emptyList<InfoItem>()
    private var subjectItems = emptyList<InfoItem>()
    private var searchKeyword = ""
    private lateinit var dataAdapter: InfoAdapter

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
                    Mode.CLASSES -> {
                        AppSession.selectedClassId = item.id
                        activity.showFragment(AddStudentsFragment())
                    }
                    Mode.SUBJECTS -> {
                        if (AppSession.selectedClassId.isNullOrBlank()) {
                            toast("Hãy chọn một lớp trước, sau đó mở tab Môn học để phân công")
                        } else {
                            AppSession.selectedSubjectId = item.id
                            AppSession.selectedSubjectName = item.title
                            activity.showFragment(AssignTeacherFragment())
                        }
                    }
                }
            },
            onAction = { item ->
                if (currentMode == Mode.CLASSES) showClassActions(activity, item)
            }
        )
        view.findViewById<RecyclerView>(R.id.rvAcademicData).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = dataAdapter
        }

        view.findViewById<View>(R.id.btnAddAcademic).setOnClickListener {
            when (currentMode) {
                Mode.CLASSES -> activity.showFragment(CreateClassFragment())
                Mode.SUBJECTS -> {
                    if (AppSession.selectedClassId.isNullOrBlank()) {
                        toast("Hãy chọn một lớp trước khi thêm môn và phân công")
                    } else {
                        AppSession.selectedSubjectId = null
                        AppSession.selectedSubjectName = null
                        activity.showFragment(AssignTeacherFragment())
                    }
                }
            }
        }
        view.findViewById<View>(R.id.btnClassesTab).setOnClickListener {
            currentMode = Mode.CLASSES
            render(view)
        }
        view.findViewById<View>(R.id.btnSubjectsTab).setOnClickListener {
            currentMode = Mode.SUBJECTS
            render(view)
        }
        view.findViewById<EditText>(R.id.edtAcademicSearch).doAfterTextChanged { editable ->
            searchKeyword = editable.toString().trim()
            render(view)
        }

        classRegistration = FirebaseRepository.observeClasses(
            onChange = { classes ->
                classItems = classes.sortedBy { it.classCode }.map { schoolClass ->
                    InfoItem(
                        schoolClass.classCode.takeLast(3),
                        schoolClass.classCode,
                        "${schoolClass.className} • ${schoolClass.cohort}",
                        schoolClass.status,
                        schoolClass.classId,
                        actionsEnabled = true
                    )
                }
                render(view)
            },
            onError = { toast(it.message ?: "Không tải được danh sách lớp") }
        )
        subjectRegistration = FirebaseRepository.observeSubjects(
            onChange = { subjects ->
                subjectItems = subjects.map { subject ->
                    InfoItem(
                        subject.subjectCode.take(2),
                        subject.subjectName,
                        subject.subjectCode,
                        "${subject.credits} tín chỉ",
                        subject.subjectId
                    )
                }
                render(view)
            },
            onError = { toast(it.message ?: "Không tải được danh sách môn học") }
        )
        render(view)
    }

    private fun render(view: View) {
        val classesTab = view.findViewById<TextView>(R.id.btnClassesTab)
        val subjectsTab = view.findViewById<TextView>(R.id.btnSubjectsTab)
        val activeTab = if (currentMode == Mode.CLASSES) classesTab else subjectsTab
        val inactiveTab = if (currentMode == Mode.CLASSES) subjectsTab else classesTab
        activeTab.setBackgroundResource(R.drawable.bg_step)
        activeTab.setTextColor(ContextCompat.getColor(requireContext(), R.color.blue_700))
        activeTab.setTypeface(activeTab.typeface, android.graphics.Typeface.BOLD)
        inactiveTab.setBackgroundResource(R.drawable.bg_card)
        inactiveTab.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
        inactiveTab.setTypeface(inactiveTab.typeface, android.graphics.Typeface.NORMAL)

        val source = if (currentMode == Mode.CLASSES) classItems else subjectItems
        val filtered = if (searchKeyword.isBlank()) source else source.filter {
            it.title.contains(searchKeyword, true) || it.subtitle.contains(searchKeyword, true)
        }
        dataAdapter.submitList(filtered)
    }

    private fun showClassActions(activity: MainActivity, item: InfoItem) {
        AlertDialog.Builder(requireContext())
            .setTitle(item.title)
            .setItems(arrayOf("Sửa lớp", "Xóa lớp")) { _, which ->
                when (which) {
                    0 -> activity.showFragment(CreateClassFragment.newInstance(item.id))
                    1 -> confirmDeleteClass(item)
                }
            }
            .show()
    }

    private fun confirmDeleteClass(item: InfoItem) {
        AlertDialog.Builder(requireContext())
            .setTitle("Xóa lớp ${item.title}?")
            .setMessage("Toàn bộ sinh viên, phân công giảng dạy và bảng điểm thuộc lớp sẽ bị xóa vĩnh viễn. Bạn có chắc chắn muốn tiếp tục?")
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
        classRegistration?.remove()
        classRegistration = null
        subjectRegistration?.remove()
        subjectRegistration = null
        super.onDestroyView()
    }

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
