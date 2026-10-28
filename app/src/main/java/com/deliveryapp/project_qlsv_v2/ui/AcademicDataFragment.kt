package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.InfoAdapter
import com.deliveryapp.project_qlsv_v2.model.InfoItem
import com.deliveryapp.project_qlsv_v2.data.AppSession
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.google.firebase.firestore.ListenerRegistration

class AcademicDataFragment : Fragment() {
    private var registration: ListenerRegistration? = null
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_academic_data, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        val classAdapter = InfoAdapter(emptyList()) { item ->
            AppSession.selectedClassId = item.id
            (requireActivity() as MainActivity).showFragment(AddStudentsFragment())
        }
        view.findViewById<RecyclerView>(R.id.rvAcademicData).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = classAdapter
        }
        registration = FirebaseRepository.observeClasses(
            onChange = { classes ->
                classAdapter.submitList(classes.map { schoolClass ->
                    InfoItem(
                        schoolClass.classCode.takeLast(3),
                        schoolClass.classCode,
                        "${schoolClass.className} • ${schoolClass.cohort}",
                        "Đang học",
                        schoolClass.classId
                    )
                })
            },
            onError = { Toast.makeText(requireContext(), it.message, Toast.LENGTH_LONG).show() }
        )
    }

    override fun onDestroyView() {
        registration?.remove()
        registration = null
        super.onDestroyView()
    }
}
