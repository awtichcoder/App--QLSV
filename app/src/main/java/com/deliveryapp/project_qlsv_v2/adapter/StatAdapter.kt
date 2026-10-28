package com.deliveryapp.project_qlsv_v2.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.model.StatItem

class StatAdapter(initialItems: List<StatItem>) :
    RecyclerView.Adapter<StatAdapter.StatViewHolder>() {

    private val items = initialItems.toMutableList()

    fun submitList(newItems: List<StatItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StatViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_stat, parent, false)
        return StatViewHolder(view)
    }

    override fun onBindViewHolder(holder: StatViewHolder, position: Int) = holder.bind(items[position])

    override fun getItemCount(): Int = items.size

    class StatViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val value: TextView = itemView.findViewById(R.id.tvStatValue)
        private val label: TextView = itemView.findViewById(R.id.tvStatLabel)

        fun bind(item: StatItem) {
            value.text = item.value
            label.text = item.label
        }
    }
}
