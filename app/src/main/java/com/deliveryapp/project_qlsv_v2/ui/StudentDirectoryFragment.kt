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
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.InfoAdapter
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.model.enrolledClassIds
import com.deliveryapp.project_qlsv_v2.model.InfoItem
import com.google.firebase.firestore.ListenerRegistration

class StudentDirectoryFragment : Fragment() {
    private var registration: ListenerRegistration? = null
    private var allItems = emptyList<InfoItem>()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_student_directory, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        val adapter = InfoAdapter(emptyList()) { item ->
            AppSession.selectedStudentId = item.id
            (requireActivity() as MainActivity).showFragment(StudentProfileFragment())
        }
        view.findViewById<RecyclerView>(R.id.rvStudentDirectory).apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }
        view.findViewById<EditText>(R.id.edtStudentDirectorySearch).doAfterTextChanged { editable ->
            val keyword = editable.toString().trim()
            adapter.submitList(
                if (keyword.isBlank()) allItems
                else allItems.filter {
                    it.title.contains(keyword, true) || it.subtitle.contains(keyword, true)
                }
            )
        }
        registration = FirebaseRepository.observeStudents(
            classId = null,
            onChange = { students ->
                allItems = students.sortedBy { it.studentCode }.map { student ->
                    InfoItem(
                        avatar = initials(student.fullName),
                        title = student.fullName,
                        subtitle = "${student.studentCode} • Lớp ${student.enrolledClassIds().joinToString(", ")}",
                        badge = student.status,
                        id = student.studentId
                    )
                }
                adapter.submitList(allItems)
                view.findViewById<TextView>(R.id.tvStudentDirectoryCount).text =
                    "${students.size} sinh viên trong hệ thống"
            },
            onError = { toast(it.message ?: "Không tải được danh sách sinh viên") }
        )
    }

    override fun onDestroyView() {
        registration?.remove()
        registration = null
        super.onDestroyView()
    }

    private fun initials(name: String): String = name.split(" ")
        .filter { it.isNotBlank() }
        .takeLast(2)
        .map { it.first() }
        .joinToString("")
        .uppercase()

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
