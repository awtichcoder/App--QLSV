package com.deliveryapp.project_qlsv_v2.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.model.GradeItem

class GradeAdapter(initialItems: List<GradeItem>) : RecyclerView.Adapter<GradeAdapter.Holder>() {
    private val items = initialItems.toMutableList()

    fun submitList(newItems: List<GradeItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder = Holder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_grade_entry, parent, false)
    )

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        private val avatar: TextView = view.findViewById(R.id.tvAvatar)
        private val name: TextView = view.findViewById(R.id.tvStudentName)
        private val code: TextView = view.findViewById(R.id.tvStudentCode)
        private val score: EditText = view.findViewById(R.id.edtScore)

        fun bind(item: GradeItem) {
            avatar.text = item.avatar
            name.text = item.name
            code.text = item.codeAndAverage
            score.setText(item.score)
        }
    }
}
