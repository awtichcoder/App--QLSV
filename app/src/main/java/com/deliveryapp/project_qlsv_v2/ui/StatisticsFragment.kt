package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import android.widget.ArrayAdapter
import android.widget.AdapterView
import android.widget.Spinner
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.model.StatisticsSummary
import com.deliveryapp.project_qlsv_v2.data.model.StatisticsFilterOption

class StatisticsFragment : Fragment() {
    private var selectedOption = StatisticsFilterOption()
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_statistics, container, false)
    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        val teacherMode = arguments?.getBoolean(ARG_TEACHER_MODE) == true
        // Bảng xếp hạng giảng viên chỉ có ý nghĩa với Admin; giảng viên chỉ thấy lớp của mình.
        listOf(R.id.tvTopTeacherTitle, R.id.tvTopTeacher1, R.id.tvTopTeacher2, R.id.tvTopTeacher3).forEach {
            view.findViewById<View>(it).visibility = if (teacherMode) View.GONE else View.VISIBLE
        }
        view.findViewById<View>(R.id.tvClassComparisonTitle).visibility =
            if (teacherMode) View.VISIBLE else View.GONE
        view.findViewById<View>(R.id.layoutClassComparison).visibility =
            if (teacherMode) View.VISIBLE else View.GONE
        val spinner = view.findViewById<Spinner>(R.id.spinnerStatisticsFilter)
        if (teacherMode) {
            FirebaseRepository.loadTeacherStatisticsOptions { result ->
                if (!isAdded) return@loadTeacherStatisticsOptions
                result.onSuccess { options -> configureFilterSpinner(spinner, options, view) }
                    .onFailure { Toast.makeText(requireContext(), it.message, Toast.LENGTH_LONG).show() }
            }
        } else {
            FirebaseRepository.loadStatisticsOptions { result ->
                if (!isAdded) return@loadStatisticsOptions
                result.onSuccess { options ->
                    configureFilterSpinner(spinner, options, view)
                }.onFailure { Toast.makeText(requireContext(), it.message, Toast.LENGTH_LONG).show() }
            }
        }
    }

    private fun configureFilterSpinner(
        spinner: Spinner,
        options: List<StatisticsFilterOption>,
        view: View
    ) {
        spinner.adapter = ArrayAdapter(
            requireContext(), android.R.layout.simple_spinner_item, options.map { it.label }
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, selected: View?, position: Int, id: Long) {
                selectedOption = options.getOrElse(position) { StatisticsFilterOption() }
                loadStatistics(view)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun loadStatistics(view: View) {
        view.findViewById<TextView>(R.id.tvStatisticsStatus).text = "Đang tải dữ liệu..."
        val loader: (((Result<StatisticsSummary>) -> Unit) -> Unit) =
            if (arguments?.getBoolean(ARG_TEACHER_MODE) == true) { callback ->
                FirebaseRepository.loadTeacherStatisticsFiltered(selectedOption, callback)
            } else { callback -> FirebaseRepository.loadStatisticsFiltered(selectedOption, callback) }
        loader { result ->
            if (isAdded) {
                result.onSuccess { summary -> render(view, summary) }
                    .onFailure {
                        view.findViewById<TextView>(R.id.tvStatisticsStatus).text = "Không tải được dữ liệu"
                        Toast.makeText(requireContext(), it.message, Toast.LENGTH_LONG).show()
                    }
            }
        }
    }

    private fun render(view: View, summary: StatisticsSummary) {
        view.findViewById<TextView>(R.id.tvSchoolAverage).text =
            if (summary.gradeCount == 0) "--" else "%.2f".format(summary.overallAverage)
        view.findViewById<TextView>(R.id.tvStatisticsStatus).text =
            if (summary.gradeCount == 0) "Chưa có bảng điểm"
            else "${summary.studentCount} sinh viên • ${summary.gradeCount} kết quả"
        view.findViewById<TextView>(R.id.tvStatisticsStudentCount).text =
            "${summary.studentCount}\nSinh viên"
        view.findViewById<TextView>(R.id.tvStatisticsPassPercent).text =
            "${summary.passPercent}%\nĐạt"
        view.findViewById<TextView>(R.id.tvStatisticsFailPercent).text =
            "${summary.failPercent}%\nRớt"
        view.findViewById<TextView>(R.id.tvWeakPercent).text = "Yếu\n${summary.weakPercent}%"
        view.findViewById<TextView>(R.id.tvAveragePercent).text = "TB\n${summary.averagePercent}%"
        view.findViewById<TextView>(R.id.tvGoodPercent).text = "Khá\n${summary.goodPercent}%"
        view.findViewById<TextView>(R.id.tvExcellentPercent).text = "Giỏi\n${summary.excellentPercent}%"
        if (arguments?.getBoolean(ARG_TEACHER_MODE) == true) {
            renderClassComparison(view, summary)
            return
        }
        val teacherViews = listOf(
            view.findViewById<TextView>(R.id.tvTopTeacher1),
            view.findViewById<TextView>(R.id.tvTopTeacher2),
            view.findViewById<TextView>(R.id.tvTopTeacher3)
        )
        teacherViews.forEachIndexed { index, textView ->
            val teacher = summary.topTeachers.getOrNull(index)
            textView.text = teacher?.let {
                "${index + 1}   ${it.teacherName}   •   ${"%.2f".format(it.averageScore)}"
            } ?: "${index + 1}   Chưa có dữ liệu"
        }
        renderClassComparison(view, summary)
    }

    private fun renderClassComparison(view: View, summary: StatisticsSummary) {
        if (arguments?.getBoolean(ARG_TEACHER_MODE) != true) return
        val container = view.findViewById<LinearLayout>(R.id.layoutClassComparison)
        container.removeAllViews()
        if (summary.classPerformances.isEmpty()) {
            container.addView(comparisonView("Chưa có dữ liệu để so sánh giữa các lớp"))
            return
        }
        summary.classPerformances.forEach { item ->
            container.addView(comparisonView(
                "${item.classCode} • ${item.subjectName}\n" +
                    "${item.studentCount} sinh viên  |  Điểm TB ${"%.2f".format(item.averageScore)}  |  Đạt ${item.passPercent}%"
            ))
        }
    }

    private fun comparisonView(content: String) = TextView(requireContext()).apply {
        text = content
        setTextColor(resources.getColor(R.color.text_primary, requireContext().theme))
        textSize = 13f
        setPadding(dp(14), dp(12), dp(14), dp(12))
        setBackgroundResource(R.drawable.bg_card)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(8) }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val ARG_TEACHER_MODE = "teacherMode"
        fun newInstance(teacherMode: Boolean) = StatisticsFragment().apply {
            arguments = Bundle().apply { putBoolean(ARG_TEACHER_MODE, teacherMode) }
        }
    }
}
