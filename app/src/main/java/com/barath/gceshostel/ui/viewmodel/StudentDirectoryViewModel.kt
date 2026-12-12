package com.barath.gceshostel.ui.viewmodel

import com.barath.gceshostel.domain.model.ExitInput
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.AdminLevel
import com.barath.common.dto.ManagedStudentDTO
import com.barath.gceshostel.domain.usecase.admin.BulkActionUseCase
import com.barath.gceshostel.domain.usecase.admin.GetStudentDetailsUseCase
import com.barath.gceshostel.domain.usecase.admin.GetStudentsUseCase
import com.barath.gceshostel.domain.usecase.admin.ManageStudentUseCase
import com.barath.gceshostel.domain.usecase.admin.SearchStudentsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ViewScope {
    MY_CLASS,
    GLOBAL
}

enum class SortBy { NAME, REG_NO, DEPT, YEAR, STATUS, ATTENDANCE }
enum class SortOrder { ASCENDING, DESCENDING }

data class StudentDirectoryUiState(
    val students: List<ManagedStudentDTO> = emptyList(),
    val selectedStudents: Set<String> = emptySet(),
    val classInfo: String = "",

    val viewScope: ViewScope = ViewScope.MY_CLASS,
    val filterDept: String? = null,
    val filterYear: Int? = null,
    val filterRole: String? = null,
    val filterStatus: String? = null,
    val filterAttendance: Boolean? = null,
    val searchQuery: String = "",
    val sortBy: SortBy = SortBy.NAME,
    val sortOrder: SortOrder = SortOrder.ASCENDING,
    val isFilterExpanded: Boolean = false,

    val userRole: String = "NONE",
    val userGender: String? = null,
    val isAdminMode: Boolean = false,

    val isSelectionMode: Boolean = false,
    val isViewingList: Boolean = true,

    val isLoading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,

    val hasIncompleteProfiles: Boolean = false,
    val filterIncomplete: Boolean? = null,
    val filterVerified: Boolean? = null,
    val showBulkDeleteDialog: Boolean = false,
    val showBulkDisableClassDialog: Boolean = false,
    val showBulkDisableSelectDialog: Boolean = false,
    val showGlobalFilterDialog: Boolean = false,
    val showBulkTokenDialog: Boolean = false,
    val bulkTokenDetails: Map<String, com.barath.common.dto.StudentDetailsDTO> = emptyMap(),
    val bulkTokenLoading: Boolean = false,
    val bulkTokenToggling: Set<String> = emptySet(),
    val availableTokens: List<com.barath.gceshostel.ui.screen.token.TokenItem> = emptyList(),

    val currentPage: Int = 0,
    val totalCount: Int = 0,
    val pageSize: Int = 100,
    val isTruncated: Boolean = false,
    val availableDepartments: List<String> = listOf("CSE", "CIVIL", "MECH", "ECE", "EEE")
)

@HiltViewModel
class StudentDirectoryViewModel @Inject constructor(
    private val getStudentsUseCase: GetStudentsUseCase,
    private val searchStudentsUseCase: SearchStudentsUseCase,
    private val manageStudentUseCase: ManageStudentUseCase,
    private val bulkActionUseCase: BulkActionUseCase,
    private val updateStudentUseCase: com.barath.gceshostel.domain.usecase.admin.UpdateStudentUseCase,
    private val getStudentDetailsUseCase: GetStudentDetailsUseCase,
    private val updateTokenUseCase: com.barath.gceshostel.domain.usecase.UpdateTokenUseCase,
    private val getAvailableTokensUseCase: com.barath.gceshostel.domain.usecase.GetAvailableTokensUseCase,
    private val adminRepository: com.barath.gceshostel.domain.repository.AdminRepository,
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentDirectoryUiState())
    val uiState: StateFlow<StudentDirectoryUiState> = _uiState.asStateFlow()

    private val _rawStudents = MutableStateFlow<List<ManagedStudentDTO>>(emptyList())

    init {
        viewModelScope.launch {
            adminRepository.getDepartments().onSuccess { depts ->
                if (depts.isNotEmpty()) {
                    val codes = depts.map { it.code }.distinct()
                    _uiState.update { it.copy(availableDepartments = codes) }
                }
            }
        }

        viewModelScope.launch {
            sessionManager.getUser()
                .distinctUntilChanged()
                .filterNotNull()
                .collect { user ->
                    val role = when (user) {
                        is com.barath.common.data.Student -> user.admin_level.name
                        is com.barath.common.data.Staff -> "STAFF"
                    }
                    val gender = when (user) {
                        is com.barath.common.data.Student -> user.gender.name
                        is com.barath.common.data.Staff -> user.gender?.name
                    }
                    val isAdmin = when (user) {
                        is com.barath.common.data.Student -> {
                            val lvl = user.admin_level
                            lvl == AdminLevel.HEAD || lvl == AdminLevel.DEV_ADMIN || lvl == AdminLevel.HEAD_DEPT
                        }
                        is com.barath.common.data.Staff -> true
                    }
                    _uiState.update {
                        it.copy(
                            userRole = role,
                            userGender = gender,
                            isAdminMode = isAdmin
                        )
                    }
                }
        }

        loadStudents()

        viewModelScope.launch {
            combine(
                _rawStudents,
                _uiState.map {
                    FilterParams(
                        it.searchQuery,
                        it.filterDept,
                        it.filterYear,
                        it.filterRole,
                        it.filterStatus,
                        it.filterAttendance,
                        it.filterIncomplete,
                        it.filterVerified
                    )
                }.distinctUntilChanged(),
                _uiState.map { it.sortBy }.distinctUntilChanged(),
                _uiState.map { it.sortOrder }.distinctUntilChanged()
            ) { students, params, sortBy, sortOrder ->
                val hasIncomplete = students.any { !it.isProfileComplete }
                val currentUserGender = _uiState.value.userGender
                val currentUserRole = _uiState.value.userRole

                val filtered = students.filter { student ->
                    val matchDept = params.dept == null || student.dept.equals(params.dept, ignoreCase = true)
                    val matchYear = params.year == null || student.year == params.year
                    val matchRole = params.role == null || student.adminLevel.equals(params.role, ignoreCase = true)
                    val matchStatus = when (params.status) {
                        "ACTIVE" -> student.isEnabled
                        "DISABLED" -> !student.isEnabled
                        else -> true
                    }
                    val matchAttendance = params.attendance == null || student.attendance == params.attendance
                    val matchIncomplete = params.incomplete == null || !params.incomplete || !student.isProfileComplete
                    val matchVerified = params.verified == null || student.isVerified == params.verified

                    val matchGender = if (currentUserRole == "DEV_ADMIN" || currentUserRole == "STAFF") {
                        true
                    } else {
                        currentUserGender == null || student.gender.equals(currentUserGender, ignoreCase = true)
                    }

                    val matchQuery = if (params.query.isBlank()) true else {
                        student.name.contains(params.query, ignoreCase = true) ||
                                student.id.contains(params.query, ignoreCase = true) ||
                                (student.registerNumber?.contains(params.query, ignoreCase = true) == true) ||
                                student.dept.contains(params.query, ignoreCase = true)
                    }

                    matchGender && matchDept && matchYear && matchRole && matchStatus && matchAttendance && matchIncomplete && matchVerified && matchQuery
                }

                filtered.sortedWith(getStudentComparator(sortBy, sortOrder)) to hasIncomplete
            }.collect { (sortedStudents, hasIncomplete) ->
                _uiState.update { it.copy(students = sortedStudents, hasIncompleteProfiles = hasIncomplete) }
            }
        }
    }

    private data class FilterParams(
        val query: String,
        val dept: String?,
        val year: Int?,
        val role: String?,
        val status: String?,
        val attendance: Boolean?,
        val incomplete: Boolean?,
        val verified: Boolean?
    )

    fun loadStudents(forceRefresh: Boolean = false) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val scopeStr = if (_uiState.value.viewScope == ViewScope.GLOBAL) "global" else "class"

            getStudentsUseCase(
                scope = scopeStr,
                filterDept = _uiState.value.filterDept,
                filterYear = _uiState.value.filterYear,
                filterRole = _uiState.value.filterRole,
                page = _uiState.value.currentPage,
                size = _uiState.value.pageSize,
                forceRefresh = forceRefresh
            ).fold(
                onSuccess = { response ->
                    _rawStudents.value = response.students
                    _uiState.update {
                        it.copy(
                            classInfo = response.classInfo,
                            totalCount = response.totalCount ?: response.students.size,
                            isTruncated = response.isTruncated,
                            isLoading = false
                        )
                    }
                },
                onFailure = { exception ->
                    _uiState.update {
                        it.copy(
                            error = exception.message ?: "Failed to load students",
                            isLoading = false
                        )
                    }
                }
            )
        }
    }

    fun nextPage() {
        val current = _uiState.value.currentPage
        val size = _uiState.value.pageSize
        val total = _uiState.value.totalCount
        if ((current + 1) * size < total) {
            _uiState.update { it.copy(currentPage = current + 1) }
            loadStudents()
        }
    }

    fun prevPage() {
        val current = _uiState.value.currentPage
        if (current > 0) {
            _uiState.update { it.copy(currentPage = current - 1) }
            loadStudents()
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        if (query.length > 2) {
            searchStudents(query)
        }
    }

    private fun searchStudents(query: String) {
        if (query.isBlank()) {
            loadStudents()
            return
        }
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            searchStudentsUseCase(query).fold(
                onSuccess = { response ->
                    _rawStudents.value = response.students
                    _uiState.update { it.copy(classInfo = response.classInfo, isLoading = false) }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message) }
                }
            )
        }
    }

    fun setScope(scope: ViewScope) {
        if (scope == ViewScope.GLOBAL) {
            _uiState.update { it.copy(showGlobalFilterDialog = true) }
        } else {
            if (_uiState.value.viewScope != scope) {
                _uiState.update { 
                    it.copy(
                        viewScope = scope,
                        filterDept = null,
                        filterYear = null,
                        filterRole = null,
                        currentPage = 0
                    ) 
                }
                loadStudents()
            }
        }
    }

    fun applyGlobalFilter(dept: String, year: Int) {
        if (dept.isBlank()) return
        
        _uiState.update {
            it.copy(
                viewScope = ViewScope.GLOBAL,
                filterDept = dept.uppercase().trim(),
                filterYear = year,
                showGlobalFilterDialog = false,
                currentPage = 0
            )
        }
        loadStudents()
    }

    fun closeGlobalFilterDialog() {
        _uiState.update { it.copy(showGlobalFilterDialog = false) }
    }

    fun toggleScope(isGlobal: Boolean) {
        setScope(if (isGlobal) ViewScope.GLOBAL else ViewScope.MY_CLASS)
    }

    fun setSort(sortBy: SortBy) {
        _uiState.update { it.copy(sortBy = sortBy) }
    }

    fun toggleSortOrder() {
        _uiState.update {
            it.copy(sortOrder = if (it.sortOrder == SortOrder.ASCENDING) SortOrder.DESCENDING else SortOrder.ASCENDING)
        }
    }

    fun toggleFilterExpanded() {
        _uiState.update { it.copy(isFilterExpanded = !it.isFilterExpanded) }
    }

    fun applyFilterSort(
        sortBy: SortBy,
        sortOrder: SortOrder,
        dept: String?,
        year: Int?,
        role: String?,
        status: String?,
        attendance: Boolean?,
        incomplete: Boolean?
    ) {
        _uiState.update {
            it.copy(
                sortBy = sortBy,
                sortOrder = sortOrder,
                filterDept = dept,
                filterYear = year,
                filterRole = role,
                filterStatus = status,
                filterAttendance = attendance,
                filterIncomplete = incomplete,
                currentPage = 0
            )
        }
        // If needed, reload from backend for certain filters if not handled locally
        // But logic in init block handles filtering of _rawStudents
        // However, if we need to fetch new data based on filters (like year/dept which might be passed to API)
        // loadStudents handles filterDept and filterYear if passed to it, but currently loadStudents uses state values.
        // The loadStudents call in init or manual refresh uses state.
        // We should probably reload if dept/year changes and we are not in global search mode (or depends on API).
        // The original code called loadStudents(dept, year)
        loadStudents()
    }

    fun toggleStudentSelection(regno: String) {
        _uiState.update { state ->
            val currentSelected = state.selectedStudents.toMutableSet()
            if (currentSelected.contains(regno)) {
                currentSelected.remove(regno)
            } else {
                currentSelected.add(regno)
            }
            state.copy(
                selectedStudents = currentSelected,
                isSelectionMode = currentSelected.isNotEmpty()
            )
        }
    }

    fun selectAll() {
        val allStudents = _uiState.value.students
        val allIds = allStudents.map { it.id }.toSet()
        val currentSelected = _uiState.value.selectedStudents
        val allSelected = currentSelected.containsAll(allIds)

        if (allSelected) {
            clearSelection()
        } else {
            _uiState.update {
                it.copy(
                    selectedStudents = allIds,
                    isSelectionMode = true
                )
            }
        }
    }

    fun clearSelection() {
        _uiState.update {
            it.copy(
                selectedStudents = emptySet(),
                isSelectionMode = false
            )
        }
    }

    fun deleteSelected(exit: ExitInput = ExitInput()) {
        val selected = _uiState.value.selectedStudents.toList()
        if (selected.isEmpty()) return
        if (_uiState.value.isLoading) return

        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val currentUserId = sessionManager.getUserId()
            val safeSelected = if (currentUserId != null) {
                selected.filter { it != currentUserId }
            } else {
                selected
            }

            if (safeSelected.size < selected.size) {
                _uiState.update { it.copy(error = "Caution: You cannot delete your own account. Other selections processed.") }
            }

            if (safeSelected.isEmpty()) {
                _uiState.update { it.copy(isLoading = false) }
                return@launch
            }

            bulkActionUseCase.bulkDeleteStudents(regnos = safeSelected, exit = exit).fold(
                onSuccess = {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            successMessage = it,
                            selectedStudents = emptySet(),
                            isSelectionMode = false
                        )
                    }
                    loadStudents(forceRefresh = true)
                },
                onFailure = { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message) }
                }
            )
        }
    }

    fun showBulkDeleteDialog(show: Boolean) {
        _uiState.update { it.copy(showBulkDeleteDialog = show) }
    }

    fun showBulkDisableClassDialog(show: Boolean) {
        _uiState.update { it.copy(showBulkDisableClassDialog = show) }
    }

    fun showBulkDisableSelectDialog(show: Boolean) {
        _uiState.update { it.copy(showBulkDisableSelectDialog = show) }
    }

    fun openBulkTokenDialog() {
        val selected = _uiState.value.selectedStudents.toList()
        if (selected.isEmpty()) return
        _uiState.update { it.copy(showBulkTokenDialog = true, bulkTokenLoading = true, bulkTokenDetails = emptyMap()) }
        viewModelScope.launch {
            if (_uiState.value.availableTokens.isEmpty()) {
                _uiState.update { it.copy(availableTokens = getAvailableTokensUseCase()) }
            }
            val details = kotlinx.coroutines.coroutineScope {
                selected.map { id -> async { id to getStudentDetailsUseCase(id).getOrNull() } }
                    .map { it.await() }
                    .mapNotNull { (id, dto) -> dto?.let { id to it } }
                    .toMap()
            }
            _uiState.update { it.copy(bulkTokenDetails = details, bulkTokenLoading = false) }
        }
    }

    fun closeBulkTokenDialog() {
        _uiState.update { it.copy(showBulkTokenDialog = false) }
    }

    fun toggleBulkToken(tokenKey: String, isTaken: Boolean, isAlways: Boolean, isAlwaysToggle: Boolean) {
        val details = _uiState.value.bulkTokenDetails
        if (details.isEmpty() || _uiState.value.bulkTokenToggling.contains(tokenKey)) return
        val tokenId = tokenKey.toLongOrNull() ?: return
        _uiState.update { it.copy(bulkTokenToggling = it.bulkTokenToggling + tokenKey) }
        viewModelScope.launch {
            val results = kotlinx.coroutines.coroutineScope {
                details.values.map { student ->
                    // ponytail: each student keeps its own other-flag so a bulk daily-toggle never wipes permanent subscriptions
                    val taken = if (isAlwaysToggle) student.active_tokens.contains(tokenKey) else isTaken
                    val always = if (isAlwaysToggle) isAlways else student.permanent_tokens.contains(tokenKey)
                    async {
                        student.id to updateTokenUseCase(
                            id = student.id,
                            tokenName = tokenKey,
                            tokenId = tokenId,
                            isToken = taken,
                            isAlwaysToken = always
                        )
                    }
                }.map { it.await() }
            }
            var successCount = 0
            val errors = mutableListOf<String>()
            // Refresh details for students that succeeded so tile state stays truthful
            val refreshed = details.toMutableMap()
            results.forEach { (id, result) ->
                result.fold(
                    onSuccess = {
                        successCount++
                        getStudentDetailsUseCase(id).getOrNull()?.let { refreshed[id] = it }
                    },
                    onFailure = { errors.add(it.message ?: "Unknown error") }
                )
            }
            _uiState.update {
                it.copy(
                    bulkTokenToggling = it.bulkTokenToggling - tokenKey,
                    bulkTokenDetails = refreshed,
                    successMessage = if (successCount > 0) "Updated $successCount/${details.size} students" else null,
                    error = if (errors.isNotEmpty()) "Failed for ${errors.size} students: ${errors.take(2).joinToString(", ")}" else null
                )
            }
        }
    }

    fun disableSelectedStudents(
        enabled: Boolean,
        option: com.barath.common.dto.DisableOption?,
        date: String?,
        reason: String?
    ) {
        val selected = _uiState.value.selectedStudents.toList()
        if (selected.isEmpty()) return
        if (_uiState.value.isLoading) return

        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            var successCount = 0
            var failureCount = 0
            val errors = mutableListOf<String>()

            // Fire all N requests in parallel instead of sequentially.
            // Reduces total latency from O(N × RTT) to O(max RTT).
            val results = kotlinx.coroutines.coroutineScope {
                selected.map { studentId ->
                    async {
                        updateStudentUseCase.toggleUserStatus(studentId, enabled, option, date, reason)
                    }
                }.map { it.await() }
            }

            results.forEach { result ->
                result.fold(
                    onSuccess = { successCount++ },
                    onFailure = {
                        failureCount++
                        errors.add(it.message ?: "Unknown error")
                    }
                )
            }

            if (failureCount == 0) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        successMessage = "Successfully updated $successCount students",
                        showBulkDisableSelectDialog = false,
                        selectedStudents = emptySet(),
                        isSelectionMode = false
                    )
                }
                loadStudents(forceRefresh = true)
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        successMessage = if (successCount > 0) "Updated $successCount students. Failed: $failureCount" else null,
                        error = if (errors.isNotEmpty()) "Errors: ${errors.take(3).joinToString(", ")}" else "Some updates failed",
                        showBulkDisableSelectDialog = false
                    )
                }
                loadStudents(forceRefresh = true)
            }
        }
    }


    fun disableClass(
        dept: String,
        year: Int,
        enabled: Boolean,
        disableOption: com.barath.common.dto.DisableOption?,
        customDate: String?,
        reason: String?
    ) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            bulkActionUseCase.disableClass(dept, year, enabled, disableOption, customDate, reason).fold(
                onSuccess = { response ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = response.message,
                            showBulkDisableClassDialog = false
                        )
                    }
                    loadStudents(forceRefresh = true)
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = e.message ?: "Failed to disable class",
                            showBulkDisableClassDialog = false
                        )
                    }
                }
            )
        }
    }

    fun removeStudent(regno: String) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            manageStudentUseCase.removeStudent(regno).fold(
                onSuccess = { message ->
                    _uiState.update { it.copy(isLoading = false, successMessage = message) }
                    loadStudents(forceRefresh = true)
                },
                onFailure = { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message) }
                }
            )
        }
    }

    fun bulkDeleteByFilter(year: Int? = null, dept: String? = null, exit: ExitInput = ExitInput()) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            bulkActionUseCase.bulkDeleteStudents(year, dept, null, exit).fold(
                onSuccess = {
                    _uiState.update { state ->
                        state.copy(isLoading = false, successMessage = it, showBulkDeleteDialog = false)
                    }
                    loadStudents(forceRefresh = true)
                },
                onFailure = { e ->
                    _uiState.update { state ->
                        state.copy(isLoading = false, error = e.message, showBulkDeleteDialog = false)
                    }
                }
            )
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(error = null, successMessage = null) }
    }

    fun updateFilters(dept: String?, year: Int?, verified: Boolean? = null) {
        _uiState.update {
            it.copy(
                filterDept = dept,
                filterYear = year,
                filterRole = null,
                filterVerified = verified,
                currentPage = 0
            )
        }
        loadStudents()
    }

    fun setIsViewingList(isViewingList: Boolean) {
        _uiState.update { it.copy(isViewingList = isViewingList) }
    }

    private fun getStudentComparator(sortBy: SortBy, sortOrder: SortOrder): Comparator<ManagedStudentDTO> {
        val baseComparator = when (sortBy) {
            SortBy.NAME -> compareBy<ManagedStudentDTO> { it.name.lowercase() }
            SortBy.REG_NO -> compareBy { it.id }
            SortBy.DEPT -> compareBy { it.dept }
            SortBy.YEAR -> compareBy { it.year }
            SortBy.STATUS -> compareBy { it.isEnabled }
            SortBy.ATTENDANCE -> compareBy { it.attendance }
        }
        return if (sortOrder == SortOrder.ASCENDING) baseComparator else baseComparator.reversed()
    }
}
