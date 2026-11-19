# App Quản Lý Sinh Viên

Ứng dụng Android quản lý đào tạo theo mô hình đại học. Project sử dụng
Kotlin, Fragment, XML Layout, RecyclerView, Firebase Authentication và Cloud
Firestore để thực hiện quy trình quản lý sinh viên.

## Chức năng hiện có

### Quản trị viên

- Quản lý phân cấp **Khoa → Môn học → Lớp học phần**; lớp chỉ được tạo từ màn
  Khoa • Môn học • Lớp học phần (sau khi chọn Khoa và Môn).
- Thiết lập trọng số điểm, lịch học, ca học, phòng học và khoảng tuần diễn ra.
- Kiểm tra trùng lịch phòng và trùng lịch giảng viên theo các tuần thực sự giao nhau.
- Xem tổng quan số lượng sinh viên, giảng viên, lớp và môn học.
- Quản lý người dùng: duyệt hoặc từ chối đăng ký giảng viên (có xác nhận), thêm Giảng viên,
  sửa hồ sơ (chọn khoa từ danh sách), khóa/mở khóa và xóa quyền truy cập mà không đổi chéo
  vai trò. Tài khoản Admin không thể bị khóa hoặc xóa.
- Lịch học chọn từ danh sách (Thứ 2–Chủ nhật, Tiết 1–3/4–6/7–9/10–12), học kỳ + năm
  học; kiểm tra trùng phòng/giảng viên theo thứ, khoảng tiết và khoảng tuần giao nhau.
- Sửa lớp; khi xóa lớp, hệ thống dọn phân công và bảng điểm liên quan, đồng thời
  chỉ xóa sinh viên nếu sinh viên không còn tham gia lớp nào khác.
- Thêm sinh viên bằng file CSV UTF-8, XLSX, nhập từng sinh viên, hoặc thêm sinh viên
  đã có hồ sơ vào thêm lớp khác (cột/ô "Ngành" tùy chọn, mặc định theo khoa của lớp).
- Tự sinh email/mật khẩu đăng nhập cho sinh viên mà không làm mất phiên Admin.
- Tra cứu, lọc sinh viên theo khóa/lớp/mức điểm và xuất danh sách sinh viên Excel.
- Lọc theo lớp/đợt tạo và xuất danh sách tài khoản sinh viên đã cấp.
- Sửa sinh viên và xóa sinh viên chưa có điểm.
- Kiểm tra dữ liệu sinh viên trước khi phân công.
- Chọn ngày sinh, giới tính và khoa/bộ môn từ dữ liệu hợp lệ.
- Phân công giảng viên theo lớp và môn học.
- Xem hồ sơ, kết quả học tập và thống kê số sinh viên, tỷ lệ đạt/rớt, phân loại.

### Giảng viên

- Đăng nhập và đăng ký tài khoản giảng viên.
- Xem lớp và môn học phụ trách.
- Xem thời khóa biểu giảng dạy theo học kỳ và tuần.
- Tìm kiếm sinh viên, thống kê theo từng môn/lớp và so sánh kết quả giữa các lớp phụ trách.
- Nhập, cập nhật và xóa điểm trong RecyclerView theo trọng số từng môn học.
- Cập nhật hồ sơ, đổi mật khẩu và xem thống kê các lớp mình phụ trách.

### Sinh viên

- Đăng nhập bằng tài khoản được hệ thống cấp.
- Xem thời khóa biểu cá nhân và các lớp học phần đang tham gia.
- Xem điểm thành phần, điểm tổng kết, GPA và CPA.
- Hồ sơ & tài khoản: xem thông tin hành chính, cập nhật số điện thoại/địa chỉ, đổi mật khẩu.
- Kết quả học tập hiển thị trạng thái Đạt / Học lại từng môn (đạt khi điểm tổng kết ≥ 5.0).

## Quy trình quản trị

```text
Tạo lớp
   ↓
Chọn cách thêm sinh viên
   ↓
Tải file CSV UTF-8/XLSX hoặc nhập từng sinh viên
   ↓
Kiểm tra dữ liệu hợp lệ
    ↓
Phân công giảng viên và xếp lịch
```

## Công nghệ sử dụng

- Kotlin
- Android XML Layout
- AndroidX Fragment
- RecyclerView
- Material Components
- Firebase Authentication
- Cloud Firestore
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

## Cấu hình Firebase và tài khoản Admin

Project dùng Firebase project `qlsv-60350`. File cấu hình nằm tại
`app/google-services.json`. Trong Firebase Console cần bật Email/Password tại
**Authentication → Sign-in method** và tạo Cloud Firestore.

Admin và giảng viên dùng chung một màn hình đăng nhập. Để tạo Admin lần đầu:

1. Mở **Firebase Console → Authentication → Users → Add user**.
2. Nhập email chính xác `admin@qlsv.edu.vn`.
3. Tự đặt mật khẩu an toàn; mật khẩu không được lưu trong source code.
4. Đăng nhập ứng dụng bằng tài khoản đó.

Lần đăng nhập đầu tiên tự tạo hồ sơ Firestore với vai trò `ADMIN` và trạng
thái `APPROVED`. Giảng viên đăng ký trong ứng dụng, sau đó chờ Admin duyệt.

Firestore Rules nằm tại `firestore.rules`. Trước khi nghiệm thu, triển khai
rules và không để database ở test mode:

```powershell
firebase login
firebase use qlsv-60350
firebase deploy --only firestore:rules
```

## Cấu trúc source chính

```text
app/src/main/
├── java/com/deliveryapp/project_qlsv_v2/
│   ├── data/           # Firebase Repository, session, xử lý XLSX và model nghiệp vụ
│   ├── adapter/        # Adapter của RecyclerView
│   ├── ui/             # Fragment và xử lý màn hình
│   └── MainActivity.kt
└── res/
    ├── drawable/       # Nền, viền, màu trạng thái
    ├── layout/         # XML của màn hình và item RecyclerView
    └── values/         # Màu sắc, chuỗi và theme
```

## Luồng dữ liệu hiện tại

```text
Fragment → FirebaseRepository → Authentication / Cloud Firestore
    ↓                                ↓
Adapter + RecyclerView       users, classes, students,
                             faculties, subjects, classes, students,
                             teachingAssignments, grades, provisionedAccounts
```

Ví dụ `AccountsFragment` lắng nghe collection `users` có trạng thái `PENDING`,
chuyển dữ liệu sang `InfoAdapter`, sau đó Adapter gắn vào `item_info.xml`:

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
- `screen_student_directory.xml`
- `screen_student_results.xml`
- `screen_statistics.xml`
- `screen_gradebook.xml`
- `screen_student_dashboard.xml`
- `screen_teacher_profile.xml`
- `screen_timetable.xml`

## Trạng thái project

- Firebase Authentication và Cloud Firestore đã kết nối.
- Đăng nhập chung, đăng ký/duyệt giảng viên, tạo lớp, nhập sinh viên, chọn
  giảng viên/môn để phân công, hồ sơ sinh viên, kết quả, thống kê và lưu điểm
  quá trình đã nối Firestore.
- Sổ điểm tải lại điểm đã lưu và giữ dữ liệu khi tìm kiếm sinh viên.
- `assembleDebug`, `testDebugUnitTest` và `lintDebug` đã chạy thành công;
  Android Lint có 0 lỗi.
- APK đã được cài và mở trên emulator Android 16; màn đăng nhập, màn đăng ký và
  điều hướng quay lại đã smoke-test không crash.
- Nhập CSV UTF-8 và `.xlsx` đã kết nối Firestore, có kiểm tra mã trùng trong
  file và trên hệ thống; danh sách tài khoản sinh viên có thể xuất thành `.xlsx`.
- Một sinh viên có thể tham gia nhiều lớp học phần. Quyền đọc danh sách sinh
  viên của giảng viên được đồng bộ theo đúng các lớp đã phân công.
- Admin tìm sinh viên theo MSSV, tên, Khoa/Ngành, lớp và lọc theo mức điểm.
- Bộ smoke-test Firebase thật kiểm tra Authentication, phân quyền ba vai trò,
  duyệt/sửa Giảng viên, dữ liệu cấp phát, lớp và điểm; dữ liệu thử được tự dọn.
- Sổ điểm nhập đủ ba thành phần; Admin cấu hình trọng số từng môn (mặc định
  20%–30%–50%), Backend lưu từng thành phần và tự tính trung bình, GPA/CPA.

## Tài liệu thiết kế

- [Class diagram](docs/CLASS_DIAGRAM.md)
- [Thiết kế database và ERD Firestore](docs/DATABASE_DESIGN.md)

