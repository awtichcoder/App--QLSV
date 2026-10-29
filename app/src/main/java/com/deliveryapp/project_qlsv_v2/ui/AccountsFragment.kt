package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.InfoAdapter
import com.deliveryapp.project_qlsv_v2.model.InfoItem
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.google.firebase.firestore.ListenerRegistration

class AccountsFragment : Fragment() {
    private var registration: ListenerRegistration? = null
    private var allAccountItems = emptyList<InfoItem>()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_accounts, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        val accountAdapter = InfoAdapter(emptyList()) { account ->
            FirebaseRepository.approveUser(account.id) { result ->
                if (!isAdded) return@approveUser
                result.onSuccess { toast("Đã duyệt tài khoản ${account.title}") }
                    .onFailure { toast(it.message ?: "Không thể duyệt tài khoản") }
            }
        }
        view.findViewById<RecyclerView>(R.id.rvAccounts).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = accountAdapter
        }
        view.findViewById<EditText>(R.id.edtAccountSearch).doAfterTextChanged { editable ->
            val keyword = editable.toString().trim()
            accountAdapter.submitList(
                if (keyword.isBlank()) allAccountItems
                else allAccountItems.filter {
                    it.title.contains(keyword, true) || it.subtitle.contains(keyword, true)
                }
            )
        }
        registration = FirebaseRepository.observePendingUsers(
            onChange = { users ->
                allAccountItems = users.map { user ->
                    InfoItem(
                        avatar = initials(user.fullName),
                        title = user.fullName,
                        subtitle = "${user.teacherCode} • ${user.email}",
                        badge = "Chạm để duyệt",
                        id = user.uid
                    )
                }
                accountAdapter.submitList(allAccountItems)
                view.findViewById<TextView>(R.id.tvPendingCount).text =
                    "Chờ duyệt • ${users.size}"
            },
            onError = { toast(it.message ?: "Không tải được danh sách tài khoản") }
        )
    }

    override fun onDestroyView() {
        registration?.remove()
        registration = null
        super.onDestroyView()
    }

    private fun initials(name: String): String = name.split(" ")
        .filter { it.isNotBlank() }.takeLast(2).map { it.first() }.joinToString("").uppercase()

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
