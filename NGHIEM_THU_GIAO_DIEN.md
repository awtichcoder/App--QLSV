# Nghiệm thu giao diện quản lý sinh viên

## Luồng quản trị bắt buộc

1. Tạo lớp học.
2. Chọn cách thêm sinh viên.
3. Tải file Sheet và kiểm tra, hoặc nhập từng sinh viên và kiểm tra.
4. Chỉ khi dữ liệu hợp lệ mới phân công giảng viên.

## Màn hình đã hoàn thiện

- Giảng viên: đăng nhập, đăng ký, sổ điểm có RecyclerView và ô nhập điểm.
- Quản trị viên: tổng quan (một kiểu điều hướng duy nhất), người dùng, Khoa • Môn học • Lớp học phần, danh sách sinh viên,
  nhập file Sheet, nhập từng sinh viên, phân công giảng viên, lớp và môn học,
  hồ sơ sinh viên, kết quả học tập, thống kê.
- Các nút điều hướng chính, quay lại và thông báo thao tác mẫu đã được nối.

## Layout chính để xem Preview

- `screen_login.xml`
- `screen_register.xml`
- `screen_admin_dashboard.xml`
- `screen_create_class.xml`
- `screen_add_students.xml`
- `screen_import_students.xml`
- `screen_manual_student.xml`
- `screen_assign_teacher.xml`
- `screen_gradebook.xml`
- `screen_accounts.xml`
- `screen_academic_data.xml`
- `screen_student_profile.xml`
- `screen_student_results.xml`
- `screen_statistics.xml`

Các layout cũ đã được loại bỏ. Ứng dụng chỉ giữ nhóm `screen_*.xml` đang sử dụng,
cùng `activity_main.xml` và ba layout item cho RecyclerView.

## Kết quả build

Đã chạy `:app:assembleDebug` thành công.

