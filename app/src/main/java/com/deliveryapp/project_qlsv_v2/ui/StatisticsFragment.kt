package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.model.StatisticsSummary

class StatisticsFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_statistics, container, false)
    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        view.findViewById<View>(R.id.btnExportReport).setOnClickListener {
            loadStatistics(view)
        }
        loadStatistics(view)
    }

    private fun loadStatistics(view: View) {
        view.findViewById<TextView>(R.id.tvStatisticsStatus).text = "Đang tải từ Firestore..."
        FirebaseRepository.loadStatistics { result ->
            if (!isAdded) return@loadStatistics
            result.onSuccess { summary -> render(view, summary) }
                .onFailure {
                    view.findViewById<TextView>(R.id.tvStatisticsStatus).text = "Không tải được dữ liệu"
                    Toast.makeText(requireContext(), it.message, Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun render(view: View, summary: StatisticsSummary) {
        view.findViewById<TextView>(R.id.tvSchoolAverage).text =
            if (summary.gradeCount == 0) "--" else "%.2f".format(summary.overallAverage)
        view.findViewById<TextView>(R.id.tvStatisticsStatus).text =
            if (summary.gradeCount == 0) "Chưa có bảng điểm" else "${summary.gradeCount} kết quả trên Firestore"
        view.findViewById<TextView>(R.id.tvWeakPercent).text = "Yếu\n${summary.weakPercent}%"
        view.findViewById<TextView>(R.id.tvAveragePercent).text = "TB\n${summary.averagePercent}%"
        view.findViewById<TextView>(R.id.tvGoodPercent).text = "Khá\n${summary.goodPercent}%"
        view.findViewById<TextView>(R.id.tvExcellentPercent).text = "Giỏi\n${summary.excellentPercent}%"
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
    }
}
