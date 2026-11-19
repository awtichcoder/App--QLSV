package com.deliveryapp.project_qlsv_v2.model

data class StatItem(
    val value: String,
    val label: String
)

data class InfoItem(
    val avatar: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val id: String = "",
    val actionsEnabled: Boolean = false,
    /** Màu chữ của badge (color resource id); 0 = dùng màu mặc định của item. */
    val badgeColorRes: Int = 0
)

data class GradeItem(
    val avatar: String,
    val name: String,
    val codeAndAverage: String,
    val processScore: String,
    val midtermScore: String,
    val finalScore: String,
    val studentId: String = "",
    /** Sinh viên đã có điểm được lưu (để hiện nút Xóa điểm). */
    val hasSavedGrade: Boolean = false
)
