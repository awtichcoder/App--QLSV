package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import android.widget.Button
import android.widget.EditText
import androidx.fragment.app.Fragment
import com.deliveryapp.project_qlsv_v2.MainActivity
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.model.SchoolClass

class CreateClassFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_create_class, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        val saveButton = view.findViewById<Button>(R.id.btnSaveAndContinue)
        saveButton.setOnClickListener {
            val code = view.findViewById<EditText>(R.id.edtClassCode).text.toString().trim()
            val name = view.findViewById<EditText>(R.id.edtClassName).text.toString().trim()
            val cohort = view.findViewById<EditText>(R.id.edtCohort).text.toString().trim()
            val semester = view.findViewById<EditText>(R.id.edtSemester).text.toString().trim()
            val department = view.findViewById<EditText>(R.id.edtDepartment).text.toString().trim()
            if (code.isBlank() || name.isBlank()) {
                Toast.makeText(requireContext(), "Vui lòng nhập mã và tên lớp", Toast.LENGTH_SHORT).show()
            } else {
                saveButton.isEnabled = false
                FirebaseRepository.createClass(SchoolClass(
                    classCode = code,
                    className = name,
                    cohort = cohort,
                    semester = semester,
                    department = department
                )) { result ->
                    if (!isAdded) return@createClass
                    saveButton.isEnabled = true
                    result.onSuccess {
                        Toast.makeText(requireContext(), "Đã lưu lớp $code vào Firestore", Toast.LENGTH_SHORT).show()
                        (requireActivity() as MainActivity).showFragment(AddStudentsFragment())
                    }.onFailure {
                        Toast.makeText(requireContext(), it.message ?: "Không thể tạo lớp", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
}
