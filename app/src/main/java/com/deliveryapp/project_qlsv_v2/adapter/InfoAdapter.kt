package com.deliveryapp.project_qlsv_v2.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.model.InfoItem

class InfoAdapter(
    initialItems: List<InfoItem>,
    private val onClick: (InfoItem) -> Unit = {}
) : RecyclerView.Adapter<InfoAdapter.InfoViewHolder>() {

    private val items = initialItems.toMutableList()

    fun submitList(newItems: List<InfoItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun addItem(item: InfoItem) {
        items.add(0, item)
        notifyItemInserted(0)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): InfoViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_info, parent, false)
        return InfoViewHolder(view)
    }

    override fun onBindViewHolder(holder: InfoViewHolder, position: Int) {
        val item = items[position]
        holder.bind(item)
        holder.itemView.setOnClickListener { onClick(item) }
    }

    override fun getItemCount(): Int = items.size

    class InfoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val avatar: TextView = itemView.findViewById(R.id.tvAvatar)
        private val title: TextView = itemView.findViewById(R.id.tvTitle)
        private val subtitle: TextView = itemView.findViewById(R.id.tvSubtitle)
        private val badge: TextView = itemView.findViewById(R.id.tvBadge)

        fun bind(item: InfoItem) {
            avatar.text = item.avatar
            title.text = item.title
            subtitle.text = item.subtitle
            badge.text = item.badge
        }
    }
}
