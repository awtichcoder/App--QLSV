package com.deliveryapp.project_qlsv_v2.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.model.GradeItem

class GradeAdapter(initialItems: List<GradeItem>) : RecyclerView.Adapter<GradeAdapter.Holder>() {
    private val items = initialItems.toMutableList()
    private val scores = mutableMapOf<String, Double>()
    private val invalidStudentIds = mutableSetOf<String>()

    init {
        initialItems.forEach { item -> item.score.toDoubleOrNull()?.let { scores[item.studentId] = it } }
    }

    fun submitList(newItems: List<GradeItem>) {
        items.clear()
        items.addAll(newItems)
        newItems.forEach { item -> item.score.toDoubleOrNull()?.let { scores[item.studentId] = it } }
        notifyDataSetChanged()
    }

    fun getScores(): Map<String, Double> = scores.filterKeys { it.isNotBlank() }
    fun hasInvalidScores(): Boolean = invalidStudentIds.isNotEmpty()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder = Holder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_grade_entry, parent, false)
    ) { studentId, rawValue ->
        val value = rawValue.toDoubleOrNull()
        when {
            rawValue.isBlank() -> {
                scores.remove(studentId)
                invalidStudentIds.remove(studentId)
            }
            value == null || value !in 0.0..10.0 -> {
                scores.remove(studentId)
                invalidStudentIds.add(studentId)
            }
            else -> {
                scores[studentId] = value
                invalidStudentIds.remove(studentId)
            }
        }
    }

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    class Holder(
        view: View,
        private val onScoreChanged: (String, String) -> Unit
    ) : RecyclerView.ViewHolder(view) {
        private val avatar: TextView = view.findViewById(R.id.tvAvatar)
        private val name: TextView = view.findViewById(R.id.tvStudentName)
        private val code: TextView = view.findViewById(R.id.tvStudentCode)
        private val score: EditText = view.findViewById(R.id.edtScore)
        private var currentStudentId: String = ""

        init {
            score.doAfterTextChanged { text ->
                if (currentStudentId.isNotBlank()) {
                    onScoreChanged(currentStudentId, text.toString().trim())
                }
            }
        }

        fun bind(item: GradeItem) {
            currentStudentId = item.studentId
            avatar.text = item.avatar
            name.text = item.name
            code.text = item.codeAndAverage
            score.setText(item.score)
        }
    }
}
