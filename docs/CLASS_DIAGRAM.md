# Class diagram — Ứng dụng quản lý sinh viên

Sơ đồ này được dựng từ các model và thao tác đang có trong project, không thêm
thực thể ngoài code. `UserProfile` đại diện cho cả Admin và Giảng viên; vai trò
được phân biệt bằng thuộc tính `role`.

```mermaid
classDiagram
    direction LR

    class UserProfile {
        +String uid
        +String fullName
        +String email
        +String phoneNumber
        +String role
        +String status
        +String teacherCode
        +String department
        +Long createdAt
    }

    class SchoolClass {
        +String classId
        +String classCode
        +String className
        +String cohort
        +String semester
        +String department
        +String status
        +Long createdAt
    }

    class Student {
        +String studentId
        +String studentCode
        +String fullName
        +String dateOfBirth
        +String gender
        +String email
        +String phone
        +String address
        +String classId
        +String status
        +Long createdAt
    }

    class Subject {
        +String subjectId
        +String subjectCode
        +String subjectName
        +Int credits
    }

    class TeachingAssignment {
        +String assignmentId
        +String teacherUid
        +String teacherName
        +String classId
        +String classCode
        +String subjectId
        +String subjectName
        +String semester
        +String academicYear
        +String status
        +Long createdAt
    }

    class GradeRecord {
        +String gradeId
        +String studentId
        +String assignmentId
        +Double processScore
        +Double midtermScore
        +Double finalScore
        +Double averageScore
        +Long updatedAt
        +String updatedByUid
    }

    class FirebaseRepository {
        +login(email, password)
        +registerTeacher(profile, password)
        +createClass(schoolClass)
        +addStudent(student)
        +importStudents(students)
        +createAssignment(teacherUid, classId, subject)
        +saveProcessGrades(scores)
        +loadStatistics()
    }

    class StudentResult {
        <<derived DTO>>
        +String subjectCode
        +String subjectName
        +String teacherName
        +Double averageScore
    }

    class StatisticsSummary {
        <<derived DTO>>
        +Int gradeCount
        +Double overallAverage
        +Int weakPercent
        +Int averagePercent
        +Int goodPercent
        +Int excellentPercent
    }

    UserProfile "1" --> "0..*" TeachingAssignment : teacherUid
    SchoolClass "1" --> "0..*" Student : classId
    SchoolClass "1" --> "0..*" TeachingAssignment : classId
    Subject "1" --> "0..*" TeachingAssignment : subjectId
    TeachingAssignment "1" --> "0..*" GradeRecord : assignmentId
    Student "1" --> "0..*" GradeRecord : studentId
    UserProfile "1" --> "0..*" GradeRecord : updatedByUid

    FirebaseRepository ..> UserProfile : reads and writes
    FirebaseRepository ..> SchoolClass : reads and writes
    FirebaseRepository ..> Student : reads and writes
    FirebaseRepository ..> Subject : reads and writes
    FirebaseRepository ..> TeachingAssignment : reads and writes
    FirebaseRepository ..> GradeRecord : reads and writes
    GradeRecord ..> StudentResult : builds
    GradeRecord ..> StatisticsSummary : aggregates
```

## Cách hiểu nhanh

- Một lớp có nhiều sinh viên.
- Một giảng viên có thể có nhiều phân công giảng dạy.
- Một phân công là sự kết hợp của **giảng viên + lớp + môn học + học kỳ/năm học**.
- Một sinh viên có tối đa một bản ghi điểm cho mỗi phân công.
- `StudentResult` và `StatisticsSummary` chỉ là dữ liệu tính toán để hiển thị,
  không phải collection Firestore.

