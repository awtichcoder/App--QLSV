package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.InfoAdapter
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.ScheduleOptions
import com.deliveryapp.project_qlsv_v2.data.model.SchoolClass
import com.deliveryapp.project_qlsv_v2.model.InfoItem
import com.google.firebase.firestore.ListenerRegistration

class TimetableFragment : Fragment() {
    private var registration: ListenerRegistration? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_timetable, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        val adapter = InfoAdapter(emptyList())
        val semesterSpinner = view.findViewById<Spinner>(R.id.spinnerTimetableSemester)
        val weekSpinner = view.findViewById<Spinner>(R.id.spinnerTimetableWeek)
        var allClasses = emptyList<SchoolClass>()
        fun bindWeeks(maxWeek: Int) {
            val selected = weekSpinner.selectedItemPosition.coerceAtLeast(0)
            weekSpinner.adapter = ArrayAdapter(
                requireContext(), android.R.layout.simple_spinner_item, (1..maxWeek).map { "Tuần $it" }
            ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            weekSpinner.setSelection(selected.coerceAtMost(maxWeek - 1))
        }
        bindWeeks(ScheduleOptions.DEFAULT_MAX_WEEK)
        fun renderSchedule() {
            val selectedSemester = semesterSpinner.selectedItem?.toString().orEmpty()
            val selectedWeek = weekSpinner.selectedItemPosition.coerceAtLeast(0) + 1
            val semesterClasses = if (selectedSemester.isBlank() || selectedSemester == "Tất cả học kỳ") {
                allClasses
            } else {
                allClasses.filter { it.semester == selectedSemester }
            }
            val visibleClasses = semesterClasses.filter { selectedWeek in it.startWeek..it.endWeek }
            view.findViewById<TextView>(R.id.tvTimetableEmpty).apply {
                visibility = if (visibleClasses.isEmpty()) View.VISIBLE else View.GONE
                text = "Không có lịch học trong tuần $selectedWeek"
            }
            adapter.submitList(visibleClasses.sortedWith(
                compareBy({ ScheduleOptions.dayOrder(it.dayOfWeek) }, { ScheduleOptions.periodOrder(it.studyPeriod) })
            ).map { item ->
                InfoItem(
                    avatar = item.dayOfWeek.take(3).ifBlank { "LỊCH" },
                    title = item.subjectName.ifBlank { item.className },
                    subtitle = "${item.classCode} • Tuần ${item.startWeek}–${item.endWeek} • ${item.dayOfWeek} ${item.studyPeriod} • Phòng ${item.room}",
                    badge = if (arguments?.getBoolean(ARG_TEACHER_MODE) == true) item.className else item.teacherName,
                    id = item.classId
                )
            })
        }
        view.findViewById<RecyclerView>(R.id.rvTimetable).apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }
        weekSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, selected: View?, position: Int, id: Long) {
                renderSchedule()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        val teacherMode = arguments?.getBoolean(ARG_TEACHER_MODE) == true
        registration = FirebaseRepository.observeCurrentUserSchedule(
            teacherMode = teacherMode,
            onChange = { classes ->
                allClasses = classes
                val maxWeek = maxOf(ScheduleOptions.DEFAULT_MAX_WEEK, classes.maxOfOrNull { it.endWeek } ?: 0)
                bindWeeks(maxWeek)
                val currentSelection = semesterSpinner.selectedItem?.toString()
                val semesters = listOf("Tất cả học kỳ") + classes.map { it.semester }
                    .filter(String::isNotBlank).distinct().sorted()
                semesterSpinner.adapter = ArrayAdapter(
                    requireContext(), android.R.layout.simple_spinner_item, semesters
                ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
                semesterSpinner.setSelection(semesters.indexOf(currentSelection).takeIf { it >= 0 } ?: 0)
                semesterSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(parent: AdapterView<*>?, selected: View?, position: Int, id: Long) {
                        renderSchedule()
                    }
                    override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                }
                renderSchedule()
            },
            onError = { toast(it.message ?: "Không tải được thời khóa biểu") }
        )
    }

    override fun onDestroyView() {
        registration?.remove()
        registration = null
        super.onDestroyView()
    }

    private fun toast(message: String) = Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()

    companion object {
        private const val ARG_TEACHER_MODE = "teacherMode"
        fun newInstance(teacherMode: Boolean) = TimetableFragment().apply {
            arguments = Bundle().apply { putBoolean(ARG_TEACHER_MODE, teacherMode) }
        }
    }
}
