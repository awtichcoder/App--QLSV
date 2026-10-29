package com.deliveryapp.project_qlsv_v2.data

import com.deliveryapp.project_qlsv_v2.data.model.UserProfile

object AppSession {
    var currentUser: UserProfile? = null
    var selectedClassId: String? = null
    var selectedAssignmentId: String? = null
    var selectedStudentId: String? = null
    var selectedSubjectId: String? = null
    var selectedSubjectName: String? = null
}
