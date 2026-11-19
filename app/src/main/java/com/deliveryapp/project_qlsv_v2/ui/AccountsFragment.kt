package com.deliveryapp.project_qlsv_v2.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.appcompat.app.AlertDialog
import androidx.activity.result.contract.ActivityResultContracts
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.deliveryapp.project_qlsv_v2.R
import com.deliveryapp.project_qlsv_v2.adapter.InfoAdapter
import com.deliveryapp.project_qlsv_v2.model.InfoItem
import com.deliveryapp.project_qlsv_v2.data.FirebaseRepository
import com.deliveryapp.project_qlsv_v2.data.model.AccountStatus
import com.deliveryapp.project_qlsv_v2.data.model.Faculty
import com.deliveryapp.project_qlsv_v2.data.model.Roles
import com.deliveryapp.project_qlsv_v2.data.model.UserProfile
import com.deliveryapp.project_qlsv_v2.data.model.ProvisionedAccount
import com.deliveryapp.project_qlsv_v2.data.XlsxWriter
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AccountsFragment : Fragment() {
    private enum class Mode { PENDING, ALL, PROVISIONED }
    private var pendingRegistration: ListenerRegistration? = null
    private var usersRegistration: ListenerRegistration? = null
    private var provisionedRegistration: ListenerRegistration? = null
    private var allAccountItems = emptyList<InfoItem>()
    private var pendingItems = emptyList<InfoItem>()
    private var userItems = emptyList<InfoItem>()
    private var usersById = emptyMap<String, UserProfile>()
    private var provisionedItems = emptyList<InfoItem>()
    private var provisionedAccounts = emptyList<ProvisionedAccount>()
    private var displayedProvisionedAccounts = emptyList<ProvisionedAccount>()
    private var provisionFilterType = "ALL"
    private var provisionFilterId = ""
    private var searchKeyword = ""
    private var mode = Mode.PENDING
    private val createExportFile = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) runCatching {
            requireContext().contentResolver.openOutputStream(uri)?.use { output ->
                XlsxWriter.writeProvisionedAccounts(output, displayedProvisionedAccounts)
            } ?: error("Không thể tạo tệp")
        }.onSuccess { toast("Đã xuất danh sách tài khoản") }
            .onFailure { toast(it.message ?: "Không thể xuất Excel") }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.screen_accounts, container, false)

    override fun onViewCreated(view: View, state: Bundle?) {
        view.findViewById<View>(R.id.btnBack).setOnClickListener { parentFragmentManager.popBackStack() }
        val accountAdapter = InfoAdapter(emptyList()) { account ->
            when (mode) {
                Mode.PENDING, Mode.ALL -> usersById[account.id]?.let(::showUserActions)
                Mode.PROVISIONED -> Unit
            }
        }
        fun renderTabs() {
            displayedProvisionedAccounts = provisionedAccounts.filter { account ->
                when (provisionFilterType) {
                    "CLASS" -> account.classId == provisionFilterId
                    "BATCH" -> account.batchId == provisionFilterId
                    else -> true
                }
            }
            provisionedItems = displayedProvisionedAccounts.map(::provisionedInfoItem)
            allAccountItems = when (mode) {
                Mode.PENDING -> pendingItems
                Mode.ALL -> userItems
                Mode.PROVISIONED -> provisionedItems
            }
            accountAdapter.submitList(
                if (searchKeyword.isBlank()) allAccountItems else allAccountItems.filter {
                    it.title.contains(searchKeyword, true) || it.subtitle.contains(searchKeyword, true)
                }
            )
            val pendingTab = view.findViewById<TextView>(R.id.btnPendingAccounts)
            val allTab = view.findViewById<TextView>(R.id.btnAllAccounts)
            val provisionedTab = view.findViewById<TextView>(R.id.btnProvisionedAccounts)
            val tabs = listOf(pendingTab, allTab, provisionedTab)
            val active = when (mode) {
                Mode.PENDING -> pendingTab
                Mode.ALL -> allTab
                Mode.PROVISIONED -> provisionedTab
            }
            active.setBackgroundResource(R.drawable.bg_step)
            active.setTextColor(ContextCompat.getColor(requireContext(), R.color.blue_700))
            active.setTypeface(active.typeface, android.graphics.Typeface.BOLD)
            tabs.filterNot { it === active }.forEach { inactive ->
                inactive.setBackgroundResource(R.drawable.bg_card)
                inactive.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
                inactive.setTypeface(inactive.typeface, android.graphics.Typeface.NORMAL)
            }
            view.findViewById<TextView>(R.id.tvPendingCount).text = when (mode) {
                Mode.PENDING -> "Chờ duyệt • ${pendingItems.size}"
                Mode.ALL -> "Tất cả tài khoản • ${userItems.size}"
                Mode.PROVISIONED -> "Tài khoản sinh viên đã cấp • ${provisionedItems.size}"
            }
            view.findViewById<View>(R.id.btnExportAccounts).visibility =
                if (mode == Mode.PROVISIONED) View.VISIBLE else View.GONE
            view.findViewById<View>(R.id.spinnerProvisionFilter).visibility =
                if (mode == Mode.PROVISIONED) View.VISIBLE else View.GONE
            view.findViewById<View>(R.id.btnCreateTeacherAccount).visibility =
                if (mode == Mode.PROVISIONED) View.GONE else View.VISIBLE
        }
        view.findViewById<View>(R.id.btnPendingAccounts).setOnClickListener {
            mode = Mode.PENDING
            renderTabs()
        }
        view.findViewById<View>(R.id.btnAllAccounts).setOnClickListener {
            mode = Mode.ALL
            renderTabs()
        }
        view.findViewById<View>(R.id.btnProvisionedAccounts).setOnClickListener {
            mode = Mode.PROVISIONED
            renderTabs()
        }
        view.findViewById<View>(R.id.btnExportAccounts).setOnClickListener {
            if (displayedProvisionedAccounts.isEmpty()) toast("Chưa có tài khoản sinh viên để xuất")
            else createExportFile.launch("tai-khoan-sinh-vien.xlsx")
        }
        view.findViewById<View>(R.id.btnCreateTeacherAccount).setOnClickListener { showCreateTeacherDialog() }
        view.findViewById<RecyclerView>(R.id.rvAccounts).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = accountAdapter
        }
        view.findViewById<EditText>(R.id.edtAccountSearch).doAfterTextChanged { editable ->
            searchKeyword = editable.toString().trim()
            renderTabs()
        }
        pendingRegistration = FirebaseRepository.observePendingUsers(
            onChange = { users ->
                // Hồ sơ chờ duyệt cũng được nạp vào usersById để mở hộp thoại Phê duyệt / Từ chối.
                usersById = usersById + users.associateBy { it.uid }
                pendingItems = users.map { user ->
                    InfoItem(
                        avatar = initials(user.fullName),
                        title = user.fullName,
                        subtitle = "${user.teacherCode} • ${user.email}\n${user.department}",
                        badge = "Chờ duyệt",
                        id = user.uid,
                        badgeColorRes = R.color.orange_600
                    )
                }
                renderTabs()
            },
            onError = { toast(it.message ?: "Không tải được danh sách tài khoản") }
        )
        usersRegistration = FirebaseRepository.observeAllUsers(
            onChange = { users ->
                usersById = usersById + users.associateBy { it.uid }
                userItems = users.map { user ->
                    InfoItem(
                        avatar = initials(user.fullName),
                        title = user.fullName,
                        subtitle = "${roleLabel(user.role)} • ${user.email}",
                        badge = statusLabel(user.status),
                        id = user.uid,
                        badgeColorRes = when (user.status) {
                            AccountStatus.APPROVED -> R.color.green_600
                            AccountStatus.LOCKED -> R.color.red_600
                            else -> R.color.orange_600
                        }
                    )
                }
                renderTabs()
            },
            onError = { toast(it.message ?: "Không tải được người dùng") }
        )
        provisionedRegistration = FirebaseRepository.observeProvisionedAccounts(
            onChange = { accounts ->
                provisionedAccounts = accounts
                val filterOptions = mutableListOf(Triple("Tất cả đợt/lớp", "ALL", ""))
                filterOptions += accounts.map { it.classId }.filter(String::isNotBlank).distinct().sorted()
                    .map { Triple("Lớp • $it", "CLASS", it) }
                filterOptions += accounts.map { it.batchId }.filter(String::isNotBlank).distinct().sortedDescending()
                    .map { Triple("Đợt • $it", "BATCH", it) }
                view.findViewById<Spinner>(R.id.spinnerProvisionFilter).apply {
                    adapter = android.widget.ArrayAdapter(
                        requireContext(), android.R.layout.simple_spinner_item, filterOptions.map { it.first }
                    ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
                    onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                        override fun onItemSelected(parent: android.widget.AdapterView<*>?, selected: View?, position: Int, id: Long) {
                            val option = filterOptions.getOrElse(position) { filterOptions.first() }
                            provisionFilterType = option.second
                            provisionFilterId = option.third
                            renderTabs()
                        }
                        override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
                    }
                }
                renderTabs()
            },
            onError = { toast(it.message ?: "Không tải được tài khoản sinh viên") }
        )
    }

    override fun onDestroyView() {
        pendingRegistration?.remove()
        usersRegistration?.remove()
        provisionedRegistration?.remove()
        pendingRegistration = null
        usersRegistration = null
        provisionedRegistration = null
        super.onDestroyView()
    }

    private fun initials(name: String): String = name.split(" ")
        .filter { it.isNotBlank() }.takeLast(2).map { it.first() }.joinToString("").uppercase()

    private fun formatDate(timestamp: Long): String =
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(timestamp))

    private fun provisionedInfoItem(account: ProvisionedAccount) = InfoItem(
        avatar = initials(account.studentName),
        title = account.studentName,
        subtitle = buildString {
            append("${account.studentId} • ${account.email}")
            if (account.classId.isNotBlank()) append(" • Lớp ${account.classId}")
            if (account.batchId.isNotBlank()) append(" • ${account.batchId}")
            if (account.createdAt > 0) append(" • ${formatDate(account.createdAt)}")
        },
        badge = "MK: ${account.initialPassword}",
        id = account.accountId
    )

    private fun roleLabel(role: String) = when (role) {
        Roles.ADMIN -> "Quản trị viên"
        Roles.TEACHER -> "Giảng viên"
        Roles.STUDENT -> "Sinh viên"
        else -> role
    }

    private fun statusLabel(status: String) = when (status) {
        AccountStatus.PENDING -> "Chờ duyệt"
        AccountStatus.APPROVED -> "Hoạt động"
        AccountStatus.LOCKED -> "Đã khóa"
        else -> status
    }

    private fun showUserActions(user: UserProfile) {
        val actions = mutableListOf<Pair<String, () -> Unit>>()
        when (user.status) {
            AccountStatus.PENDING -> {
                actions += "Phê duyệt" to { confirmApprove(user) }
                actions += "Từ chối đăng ký" to { deleteProfile(user, reject = true) }
            }
            AccountStatus.LOCKED -> actions += "Mở khóa tài khoản" to { updateStatus(user, AccountStatus.APPROVED) }
            else -> if (user.role != Roles.ADMIN) {
                actions += "Khóa tài khoản" to { updateStatus(user, AccountStatus.LOCKED) }
            }
        }
        actions += "Sửa thông tin" to { showEditUserDialog(user) }
        // Tài khoản Admin không bị khóa/xóa; hồ sơ chờ duyệt đã có lựa chọn "Từ chối đăng ký".
        if (user.role != Roles.ADMIN && user.status != AccountStatus.PENDING) {
            actions += "Xóa tài khoản" to { deleteProfile(user) }
        }
        AlertDialog.Builder(requireContext())
            .setTitle("${user.fullName} • ${roleLabel(user.role)}")
            .setItems(actions.map { it.first }.toTypedArray()) { _, which -> actions[which].second() }
            .show()
    }

    private fun confirmApprove(user: UserProfile) {
        AlertDialog.Builder(requireContext())
            .setTitle("Phê duyệt ${user.fullName}?")
            .setMessage("${user.teacherCode} • ${user.email}\nKhoa: ${user.department}\n\nSau khi duyệt, giảng viên có thể đăng nhập.")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Phê duyệt") { _, _ ->
                FirebaseRepository.approveUser(user.uid) { result ->
                    if (!isAdded) return@approveUser
                    result.onSuccess { toast("Đã duyệt tài khoản ${user.fullName}") }
                        .onFailure { toast(it.message ?: "Không thể duyệt tài khoản") }
                }
            }.show()
    }

    private fun showEditUserDialog(user: UserProfile) {
        FirebaseRepository.loadFaculties { result ->
            if (!isAdded) return@loadFaculties
            result.onSuccess { faculties -> showEditUserDialog(user, faculties) }
                .onFailure { toast(it.message ?: "Không tải được danh sách khoa") }
        }
    }

    private fun showEditUserDialog(user: UserProfile, faculties: List<Faculty>) {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 8, 48, 0)
        }
        fun field(hint: String, value: String) = EditText(requireContext()).apply {
            this.hint = hint
            setText(value)
            container.addView(this)
        }
        val name = field("Họ tên", user.fullName)
        val phone = field("Số điện thoại", user.phoneNumber).apply {
            inputType = android.text.InputType.TYPE_CLASS_PHONE
        }
        val facultySpinner = Spinner(requireContext()).apply {
            adapter = android.widget.ArrayAdapter(
                requireContext(), android.R.layout.simple_spinner_item,
                faculties.map { "${it.facultyName} • ${it.facultyCode}" }
            ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            setSelection(faculties.indexOfFirst { it.facultyId == user.facultyId }.coerceAtLeast(0))
            container.addView(this)
        }
        AlertDialog.Builder(requireContext()).setTitle("Sửa tài khoản")
            .setView(container).setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                val faculty = faculties.getOrNull(facultySpinner.selectedItemPosition)
                FirebaseRepository.updateUserByAdmin(
                    user.copy(
                        fullName = name.text.toString(),
                        phoneNumber = phone.text.toString(),
                        facultyId = faculty?.facultyId ?: user.facultyId,
                        department = faculty?.facultyName ?: user.department
                    )
                ) { result ->
                    if (!isAdded) return@updateUserByAdmin
                    result.onSuccess { toast("Đã cập nhật tài khoản") }
                        .onFailure { toast(it.message ?: "Không thể cập nhật") }
                }
            }.show()
    }

    private fun showCreateTeacherDialog() {
        FirebaseRepository.loadFaculties { result ->
            if (!isAdded) return@loadFaculties
            result.onSuccess { faculties -> showCreateTeacherDialog(faculties) }
                .onFailure { toast(it.message ?: "Không tải được danh sách khoa") }
        }
    }

    private fun showCreateTeacherDialog(faculties: List<com.deliveryapp.project_qlsv_v2.data.model.Faculty>) {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 8, 48, 0)
        }
        fun field(hint: String, password: Boolean = false) = EditText(requireContext()).apply {
            this.hint = hint
            if (password) inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            container.addView(this)
        }
        val name = field("Họ tên giảng viên")
        val email = field("Email")
        val phone = field("Số điện thoại")
        val facultySpinner = Spinner(requireContext()).apply {
            adapter = android.widget.ArrayAdapter(
                requireContext(), android.R.layout.simple_spinner_item,
                faculties.map { "${it.facultyName} • ${it.facultyCode}" }
            ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            container.addView(this)
        }
        val password = field("Mật khẩu khởi tạo", true)
        AlertDialog.Builder(requireContext()).setTitle("Thêm tài khoản giảng viên")
            .setView(container).setNegativeButton("Hủy", null)
            .setPositiveButton("Tạo tài khoản") { _, _ ->
                FirebaseRepository.createTeacherByAdmin(
                    fullName = name.text.toString(),
                    email = email.text.toString(),
                    phone = phone.text.toString(),
                    password = password.text.toString(),
                    facultyId = faculties.getOrNull(facultySpinner.selectedItemPosition)?.facultyId.orEmpty(),
                    department = faculties.getOrNull(facultySpinner.selectedItemPosition)?.facultyName.orEmpty()
                ) { result ->
                    if (!isAdded) return@createTeacherByAdmin
                    result.onSuccess { toast("Đã tạo tài khoản giảng viên") }
                        .onFailure { toast(it.message ?: "Không thể tạo tài khoản") }
                }
            }.show()
    }

    private fun updateStatus(user: UserProfile, status: String) {
        FirebaseRepository.setUserStatus(user.uid, status) { result ->
            if (!isAdded) return@setUserStatus
            result.onSuccess { toast("Đã cập nhật ${user.fullName}") }
                .onFailure { toast(it.message ?: "Không thể cập nhật") }
        }
    }

    private fun deleteProfile(user: UserProfile, reject: Boolean = false) {
        AlertDialog.Builder(requireContext())
            .setTitle(if (reject) "Từ chối đăng ký của ${user.fullName}?" else "Xóa ${user.fullName}?")
            .setMessage(
                if (reject) "Hồ sơ đăng ký sẽ bị xóa khỏi danh sách chờ và người dùng không thể đăng nhập."
                else "Tài khoản sẽ bị xóa khỏi hệ thống và không thể đăng nhập ứng dụng. Giảng viên đang được phân công lớp phải được chuyển lớp trước."
            )
            .setNegativeButton("Hủy", null)
            .setPositiveButton(if (reject) "Từ chối" else "Xóa") { _, _ ->
                FirebaseRepository.deleteUserProfile(user.uid) { result ->
                    if (!isAdded) return@deleteUserProfile
                    result.onSuccess { toast(if (reject) "Đã từ chối đăng ký" else "Đã xóa tài khoản khỏi hệ thống") }
                        .onFailure { toast(it.message ?: "Không thể thực hiện") }
                }
            }.show()
    }

    private fun toast(message: String) =
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
}
