package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.InfoAdapter
import com.deliveryapp.project_qlsv_v2.model.InfoItem

class AccountsFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_accounts, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        view.findViewById<RecyclerView>(R.id.rvAccounts).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = InfoAdapter(listOf(
                InfoItem("LA", "Lê Mai Anh", "GV001 • Giảng viên", "Duyệt"),
                InfoItem("TH", "Trần Quốc Huy", "GV014 • Giảng viên", "Duyệt"),
                InfoItem("PN", "Phạm Minh Ngọc", "GV021 • Giảng viên", "Duyệt"),
                InfoItem("VT", "Võ Thanh Tùng", "GV027 • Giảng viên", "Duyệt"),
                InfoItem("HL", "Hoàng Gia Linh", "GV032 • Giảng viên", "Duyệt")
            ))
        }
    }
}
