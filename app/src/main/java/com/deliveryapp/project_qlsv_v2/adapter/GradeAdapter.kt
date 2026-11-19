package com.deliveryapp.project_qlsv_v2.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.model.GradeScores
import com.deliveryapp.project_qlsv_v2.model.GradeItem

class GradeAdapter(
    initialItems: List<GradeItem>,
    private val onDeleteGrade: (GradeItem) -> Unit = {}
) : RecyclerView.Adapter<GradeAdapter.Holder>() {
    private data class Draft(
        var process: String = "",
        var midterm: String = "",
        var final: String = ""
    )

    enum class ScoreType { PROCESS, MIDTERM, FINAL }

    private val items = initialItems.toMutableList()
    private val drafts = mutableMapOf<String, Draft>()
    private val invalidStudentIds = mutableSetOf<String>()

    init {
        initialItems.forEach(::seedDraft)
    }

    fun submitList(newItems: List<GradeItem>) {
        items.clear()
        items.addAll(newItems)
        newItems.forEach(::seedDraft)
        notifyDataSetChanged()
    }

    fun resetList(newItems: List<GradeItem>) {
        drafts.clear()
        invalidStudentIds.clear()
        items.clear()
        items.addAll(newItems)
        newItems.forEach(::seedDraft)
        notifyDataSetChanged()
    }

    fun getScores(): Map<String, GradeScores> = drafts.mapNotNull { (studentId, draft) ->
        val process = draft.process.toDoubleOrNull()
        val midterm = draft.midterm.toDoubleOrNull()
        val final = draft.final.toDoubleOrNull()
        if (studentId.isBlank() || process == null || midterm == null || final == null) null
        else studentId to GradeScores(process, midterm, final)
    }.toMap()

    fun hasInvalidScores(): Boolean = invalidStudentIds.isNotEmpty()

    private fun seedDraft(item: GradeItem) {
        drafts.putIfAbsent(
            item.studentId,
            Draft(item.processScore, item.midtermScore, item.finalScore)
        )
        validate(item.studentId)
    }

    private fun updateScore(studentId: String, type: ScoreType, rawValue: String) {
        val draft = drafts.getOrPut(studentId) { Draft() }
        when (type) {
            ScoreType.PROCESS -> draft.process = rawValue
            ScoreType.MIDTERM -> draft.midterm = rawValue
            ScoreType.FINAL -> draft.final = rawValue
        }
        validate(studentId)
    }

    private fun validate(studentId: String) {
        val values = drafts[studentId]?.let { listOf(it.process, it.midterm, it.final) }.orEmpty()
        val hasAnyValue = values.any { it.isNotBlank() }
        val isCompleteAndValid = values.size == 3 && values.all { raw ->
            raw.toDoubleOrNull()?.let { it in 0.0..10.0 } == true
        }
        if (hasAnyValue && !isCompleteAndValid) invalidStudentIds += studentId
        else invalidStudentIds -= studentId
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder = Holder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_grade_entry, parent, false),
        ::updateScore,
        onDeleteGrade
    )

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val draft = drafts[item.studentId] ?: Draft(
            item.processScore,
            item.midtermScore,
            item.finalScore
        )
        holder.bind(item, draft.process, draft.midterm, draft.final)
    }
    override fun getItemCount(): Int = items.size

    class Holder(
        view: View,
        private val onScoreChanged: (String, ScoreType, String) -> Unit,
        private val onDeleteGrade: (GradeItem) -> Unit
    ) : RecyclerView.ViewHolder(view) {
        private val avatar: TextView = view.findViewById(R.id.tvAvatar)
        private val name: TextView = view.findViewById(R.id.tvStudentName)
        private val code: TextView = view.findViewById(R.id.tvStudentCode)
        private val process: EditText = view.findViewById(R.id.edtProcessScore)
        private val midterm: EditText = view.findViewById(R.id.edtMidtermScore)
        private val final: EditText = view.findViewById(R.id.edtFinalScore)
        private val deleteButton: TextView = view.findViewById(R.id.btnDeleteGrade)
        private var currentStudentId: String = ""

        init {
            process.doAfterTextChanged { notifyChange(ScoreType.PROCESS, it.toString()) }
            midterm.doAfterTextChanged { notifyChange(ScoreType.MIDTERM, it.toString()) }
            final.doAfterTextChanged { notifyChange(ScoreType.FINAL, it.toString()) }
        }

        private fun notifyChange(type: ScoreType, rawValue: String) {
            if (currentStudentId.isNotBlank()) {
                onScoreChanged(currentStudentId, type, rawValue.trim())
            }
        }

        fun bind(item: GradeItem, processValue: String, midtermValue: String, finalValue: String) {
            currentStudentId = ""
            avatar.text = item.avatar
            name.text = item.name
            code.text = item.codeAndAverage
            process.setText(processValue)
            midterm.setText(midtermValue)
            final.setText(finalValue)
            currentStudentId = item.studentId
            deleteButton.visibility = if (item.hasSavedGrade) View.VISIBLE else View.GONE
            deleteButton.setOnClickListener { onDeleteGrade(item) }
        }
    }
}
