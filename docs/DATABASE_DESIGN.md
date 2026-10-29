# Thiết kế Cloud Firestore — Ứng dụng quản lý sinh viên

Project dùng Firebase Authentication để xác thực và Cloud Firestore để lưu dữ
liệu nghiệp vụ. Đây là thiết kế NoSQL: các trường `...Id` là liên kết logic,
Firestore không tự kiểm tra khóa ngoại như SQL.

## ERD logic

```mermaid
erDiagram
    USERS ||--o{ TEACHING_ASSIGNMENTS : assigned
    CLASSES ||--o{ STUDENTS : contains
    CLASSES ||--o{ TEACHING_ASSIGNMENTS : scheduled
    SUBJECTS ||--o{ TEACHING_ASSIGNMENTS : defines
    TEACHING_ASSIGNMENTS ||--o{ GRADES : has
    STUDENTS ||--o{ GRADES : receives
    USERS ||--o{ GRADES : updates

    USERS {
        string uid PK
        string fullName
        string email UK
        string phoneNumber
        string role
        string status
        string teacherCode
        string department
        long createdAt
    }

    CLASSES {
        string classId PK
        string classCode UK
        string className
        string cohort
        string semester
        string department
        string status
        long createdAt
    }

    STUDENTS {
        string studentId PK
        string studentCode UK
        string fullName
        string dateOfBirth
        string gender
        string email
        string phone
        string address
        string classId FK
        string status
        long createdAt
    }

    SUBJECTS {
        string subjectId PK
        string subjectCode UK
        string subjectName
        int credits
    }

    TEACHING_ASSIGNMENTS {
        string assignmentId PK
        string teacherUid FK
        string teacherName
        string classId FK
        string classCode
        string subjectId FK
        string subjectName
        string semester
        string academicYear
        string status
        long createdAt
    }

    GRADES {
        string gradeId PK
        string studentId FK
        string assignmentId FK
        double processScore
        double midtermScore
        double finalScore
        double averageScore
        long updatedAt
        string updatedByUid FK
    }
```

## Cấu trúc collection

| Collection | Document ID | Ý nghĩa |
|---|---|---|
| `users` | Firebase Auth `uid` | Admin và giảng viên dùng chung collection |
| `classes` | `classCode` viết hoa | Danh sách lớp học |
| `students` | `studentCode` viết hoa | Sinh viên, liên kết lớp qua `classId` |
| `subjects` | `subjectCode` viết hoa | Danh mục môn học |
| `teachingAssignments` | `{classId}_{subjectCode}` | Phân công giảng viên dạy một môn cho một lớp |
| `grades` | `{assignmentId}_{studentId}` | Điểm của một sinh viên trong một phân công |

### `users/{uid}`

```json
{
  "uid": "firebase-auth-uid",
  "fullName": "Nguyễn Văn An",
  "email": "gv.an@qlsv.edu.vn",
  "phoneNumber": "0901234567",
  "role": "TEACHER",
  "status": "APPROVED",
  "teacherCode": "GV001",
  "department": "Công nghệ thông tin",
  "createdAt": 1793160000000
}
```

Giá trị hợp lệ:

- `role`: `ADMIN` hoặc `TEACHER`.
- `status`: `PENDING`, `APPROVED` hoặc `LOCKED`.
- Mật khẩu chỉ do Firebase Authentication quản lý, không lưu vào document.

### `classes/{classCode}`

```json
{
  "classId": "CNTT22A",
  "classCode": "CNTT22A",
  "className": "Công nghệ thông tin 22A",
  "cohort": "2022",
  "semester": "HK1",
  "department": "Công nghệ thông tin",
  "status": "ACTIVE",
  "createdAt": 1793160000000
}
```

### `students/{studentCode}`

```json
{
  "studentId": "SV220001",
  "studentCode": "SV220001",
  "fullName": "Trần Minh Anh",
  "dateOfBirth": "2004-05-20",
  "gender": "Nữ",
  "email": "sv220001@qlsv.edu.vn",
  "phone": "0912345678",
  "address": "TP. Hồ Chí Minh",
  "classId": "CNTT22A",
  "status": "ACTIVE",
  "createdAt": 1793160000000
}
```

### `subjects/{subjectCode}`

```json
{
  "subjectId": "CSDL",
  "subjectCode": "CSDL",
  "subjectName": "Cơ sở dữ liệu",
  "credits": 3
}
```

### `teachingAssignments/{classId_subjectCode}`

```json
{
  "assignmentId": "CNTT22A_CSDL",
  "teacherUid": "firebase-auth-uid",
  "teacherName": "Nguyễn Văn An",
  "classId": "CNTT22A",
  "classCode": "CNTT22A",
  "subjectId": "CSDL",
  "subjectName": "Cơ sở dữ liệu",
  "semester": "HK1",
  "academicYear": "2026–2027",
  "status": "ACTIVE",
  "createdAt": 1793160000000
}
```

`teacherName`, `classCode` và `subjectName` được lặp có chủ ý để giao diện đọc
nhanh hơn. Khi đổi tên, code cần đồng bộ các bản sao này.

### `grades/{assignmentId_studentId}`

```json
{
  "gradeId": "CNTT22A_CSDL_SV220001",
  "studentId": "SV220001",
  "assignmentId": "CNTT22A_CSDL",
  "processScore": 8.0,
  "midtermScore": 7.5,
  "finalScore": 8.5,
  "averageScore": 8.1,
  "updatedAt": 1793160000000,
  "updatedByUid": "firebase-auth-uid"
}
```

## Luồng dữ liệu đúng nghiệp vụ

1. Admin tạo lớp.
2. Admin thêm từng sinh viên hoặc nhập danh sách CSV vào lớp đã tạo.
3. Admin duyệt tài khoản giảng viên.
4. Admin tạo môn và phân công giảng viên cho lớp.
5. Giảng viên chỉ xem phân công của mình và nhập điểm cho sinh viên thuộc lớp.
6. Hệ thống tính kết quả và thống kê từ `grades` cùng
   `teachingAssignments`.

## Quyền truy cập

| Vai trò | Quyền chính |
|---|---|
| Admin đã duyệt | Toàn quyền với 6 collection |
| Giảng viên đã duyệt | Đọc lớp, sinh viên, môn; xem phân công của mình; đọc và cập nhật điểm thuộc phân công của mình |
| Giảng viên chờ duyệt/đã khóa | Không được truy cập dữ liệu nghiệp vụ |

Quyền được thực thi trong [`firestore.rules`](../firestore.rules), không chỉ ẩn
nút trên giao diện.

## Truy vấn và index

- `users`: lọc theo `role` và `status` để lấy giảng viên đã duyệt. Firestore có
  thể yêu cầu composite index cho cặp trường này.
- `students`: lọc theo `classId`.
- `teachingAssignments`: lọc theo `teacherUid`.
- `grades`: lọc riêng theo `assignmentId` hoặc `studentId`.
- Các truy vấn một trường dùng single-field index mặc định của Firestore.

## Ràng buộc phải kiểm tra trong code

- Không cho trùng mã lớp, mã sinh viên và mã môn.
- Chỉ phân công sau khi lớp, sinh viên và giảng viên hợp lệ.
- Điểm phải nằm trong khoảng `0..10`.
- Điểm trung bình được tính theo công thức: quá trình `20%` + giữa kỳ `30%` +
  cuối kỳ `50%`.
- Không tạo hai bản ghi điểm cho cùng cặp `assignmentId + studentId`.
- Khi xóa lớp, sinh viên hoặc phân công cần xử lý dữ liệu liên quan vì
  Firestore không tự cascade delete.

