# App Quản Lý Sinh Viên

Ứng dụng Android mẫu phục vụ học tập môn Lập trình Mobile. Project sử dụng
Kotlin, Fragment, XML Layout và RecyclerView để mô phỏng quy trình quản lý
sinh viên của nhà trường.

## Chức năng hiện có

### Quản trị viên

- Xem tổng quan số lượng sinh viên, giảng viên, lớp và môn học.
- Quản lý tài khoản và vai trò.
- Tạo lớp học mới.
- Thêm sinh viên bằng file Sheet hoặc nhập từng sinh viên.
- Kiểm tra dữ liệu sinh viên trước khi phân công.
- Phân công giảng viên theo lớp và môn học.
- Xem hồ sơ, kết quả học tập và thống kê.

### Giảng viên

- Đăng nhập và đăng ký tài khoản giảng viên.
- Xem lớp và môn học phụ trách.
- Tìm kiếm sinh viên.
- Nhập và lưu điểm trong RecyclerView.

## Quy trình quản trị

```text
Tạo lớp
   ↓
Chọn cách thêm sinh viên
   ↓
Tải file Sheet hoặc nhập từng sinh viên
   ↓
Kiểm tra dữ liệu hợp lệ
   ↓
Phân công giảng viên
```

## Công nghệ sử dụng

- Kotlin
- Android XML Layout
- AndroidX Fragment
- RecyclerView
- Material Components
- Gradle Kotlin DSL

## Yêu cầu môi trường

- Android Studio phiên bản mới.
- Android SDK 36.
- JDK đi kèm Android Studio.
- Thiết bị hoặc máy ảo Android từ API 26 trở lên.

## Tải và mở project

Clone repository:

```bash
git clone https://github.com/awtichcoder/App--QLSV.git
```

Sau đó:

1. Mở Android Studio.
2. Chọn **Open**.
3. Chọn thư mục `App--QLSV` vừa clone.
4. Chờ Android Studio hoàn tất Gradle Sync.
5. Chọn máy ảo hoặc điện thoại Android.
6. Nhấn **Run app**.

Nếu Android Studio hiển thị thông báo Gradle files have changed, nhấn
**Sync Now**.

## Build APK

Trên Windows, chạy tại thư mục gốc của project:

```powershell
.\gradlew.bat :app:assembleDebug
```

APK sau khi build nằm tại:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Cách vào hai phần giao diện

- Tại màn hình đăng nhập, nhấn **Đăng nhập** để mở phần giảng viên.
- Nhấn **Xem phần quản trị viên** để mở dashboard Admin.

Đây là prototype giao diện nên chưa kiểm tra tài khoản và mật khẩu thật.

## Cấu trúc source chính

```text
app/src/main/
├── java/com/deliveryapp/project_qlsv_v2/
│   ├── adapter/        # Adapter của RecyclerView
│   ├── model/          # Các data class dùng cho giao diện
│   ├── ui/             # Các Fragment
│   └── MainActivity.kt
└── res/
    ├── drawable/       # Nền, viền, màu trạng thái
    ├── layout/         # XML của màn hình và item RecyclerView
    └── values/         # Màu sắc, chuỗi và theme
```

## Luồng dữ liệu hiện tại

```text
Dữ liệu mẫu trong Fragment
        ↓
Model: InfoItem, StatItem, GradeItem
        ↓
Adapter
        ↓
RecyclerView và XML Layout
```

Ví dụ `AccountsFragment` tạo danh sách `InfoItem`, đưa danh sách vào
`InfoAdapter`, sau đó Adapter gắn dữ liệu vào các View trong `item_info.xml`:

```text
item.avatar   → tvAvatar
item.title    → tvTitle
item.subtitle → tvSubtitle
item.badge    → tvBadge
```

## Các layout chính

- `screen_login.xml`
- `screen_register.xml`
- `screen_admin_dashboard.xml`
- `screen_accounts.xml`
- `screen_create_class.xml`
- `screen_add_students.xml`
- `screen_import_students.xml`
- `screen_manual_student.xml`
- `screen_assign_teacher.xml`
- `screen_academic_data.xml`
- `screen_student_profile.xml`
- `screen_student_results.xml`
- `screen_statistics.xml`
- `screen_gradebook.xml`

## Trạng thái project

- Giao diện và chuyển màn hình cơ bản đã hoàn thành.
- Project đã build Debug thành công.
- Dữ liệu hiện là dữ liệu mẫu được khai báo trong Fragment.
- Chưa kết nối Firebase, API hoặc database thật.

Hướng phát triển tiếp theo là tạo các model nghiệp vụ như `Student`,
`Teacher`, `SchoolClass`, `Subject`, `TeachingAssignment` và `Grade`, sau đó
kết nối Firebase Repository để thay thế dữ liệu hard-code.

