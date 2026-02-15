package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.AdminLevel
import com.barath.common.dto.ManagedStudentDTO
import com.barath.gceshostel.domain.repository.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ViewScope {
    MY_CLASS,
    GLOBAL
}

enum class SortBy { NAME, REG_NO, DEPT, YEAR, STATUS, ATTENDANCE }
enum class SortOrder { ASCENDING, DESCENDING }

data class ManageUsersUiState(
    val students: List<ManagedStudentDTO> = emptyList(),
    val selectedStudents: Set<String> = emptySet(),
    val classInfo: String = "",

    val viewScope: ViewScope = ViewScope.MY_CLASS,
    val filterDept: String? = null,
    val filterYear: Int? = null,
    val filterStatus: String? = null,
    val filterAttendance: Boolean? = null,
    val searchQuery: String = "",
    val sortBy: SortBy = SortBy.NAME,
    val sortOrder: SortOrder = SortOrder.ASCENDING,
    val isFilterExpanded: Boolean = false,
    val userRole: String = "NONE",
    val userGender: String = "MALE",
    val isAdminMode: Boolean = false,
    val selectedTab: Int = 1,
    val isSelectionMode: Boolean = false,
    val isViewingList: Boolean = false,

    val isLoading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,

    val showBulkDeleteDialog: Boolean = false,

    val studentCounts: List<com.barath.common.dto.YearCountDTO> = emptyList(),
    val totalStudentCount: Int = 0,
    val countScope: String = "",
    val showDeleteFinalYearDialog: Boolean = false,
    val showBulkDisableClassDialog: Boolean = false,
    val showPromoteDialog: Boolean = false,
    val showCascadePromoteDialog: Boolean = false,
    val selectedStudent: com.barath.common.dto.StudentDetailsDTO? = null,
    val studentDetailsLoading: Boolean = false,

    val isRefreshing: Boolean = false,

    val regNoError: String? = null,
    val deptError: String? = null,
    val yearError: String? = null,
    val startRegError: String? = null,
    val endRegError: String? = null,
    val filterIncomplete: Boolean? = null,
    val hasIncompleteProfiles: Boolean = false
)

@HiltViewModel
class ManageUsersViewModel @Inject constructor(
    private val adminRepository: AdminRepository,
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(ManageUsersUiState())
    val uiState: StateFlow<ManageUsersUiState> = _uiState.asStateFlow()

    private val _currentUserRole = MutableStateFlow(AdminLevel.NONE)
    val currentUserRole: StateFlow<AdminLevel> = _currentUserRole.asStateFlow()

    private val _rawStudents = MutableStateFlow<List<ManagedStudentDTO>>(emptyList())

    init {
        viewModelScope.launch {
            sessionManager.getUser().collect { user ->
                if (user is com.barath.common.data.Student) {
                    _currentUserRole.value = user.admin_level
                    val isAdmin = user.admin_level == AdminLevel.HEAD || user.admin_level == AdminLevel.HEAD_DEPT
                    _uiState.value = _uiState.value.copy(
                        userRole = user.admin_level.name,
                        isAdminMode = isAdmin,
                        userGender = user.gender.name
                    )
                }
            }
        }

        checkCurrentUserRole()

        viewModelScope.launch {
            combine(
                _rawStudents,
                _uiState.map {
                    FilterParams(it.searchQuery, it.filterDept, it.filterYear, it.filterStatus, it.filterAttendance, it.filterIncomplete)
                }.distinctUntilChanged(),
                _uiState.map { it.viewScope }.distinctUntilChanged(),
                _uiState.map { it.sortBy }.distinctUntilChanged(),
                _uiState.map { it.sortOrder }.distinctUntilChanged()
            ) { students, params, _, sortBy, sortOrder ->
                val hasIncomplete = students.any { !it.isProfileComplete }
                
                val filtered = students.filter { student ->
                    val matchDept = params.dept == null || student.dept.equals(params.dept, ignoreCase = true)
                    val matchYear = params.year == null || student.year == params.year
                    val matchStatus = when (params.status) {
                        "ACTIVE" -> student.isEnabled
                        "DISABLED" -> !student.isEnabled
                        else -> true
                    }
                    val matchAttendance = params.attendance == null || student.attendance == params.attendance
                    val matchIncomplete = params.incomplete == null || !params.incomplete || !student.isProfileComplete
                    
                    val matchQuery = if (params.query.isBlank()) true else {
                        student.name.contains(params.query, ignoreCase = true) ||
                                student.id.contains(params.query, ignoreCase = true) ||
                                (student.dept ?: "").contains(params.query, ignoreCase = true)
                    }

                    matchDept && matchYear && matchStatus && matchAttendance && matchIncomplete && matchQuery
                }

                filtered.sortedWith(getStudentComparator(sortBy, sortOrder)) to hasIncomplete

            }.collect { (sortedStudents, hasIncomplete) ->
                _uiState.update { it.copy(students = sortedStudents, hasIncompleteProfiles = hasIncomplete) }
            }
        }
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

    private data class FilterParams(
        val query: String,
        val dept: String?,
        val year: Int?,
        val status: String?,
        val attendance: Boolean?,
        val incomplete: Boolean?
    )

    private fun checkCurrentUserRole() {
        // Load initial data
        loadStudents(forceRefresh = true)
    }

    /**
     * Pull-to-refresh: Forces fresh data from API
     */
    fun refresh() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRefreshing = true)
            loadStudents(
                filterDept = _uiState.value.filterDept,
                filterYear = _uiState.value.filterYear,
                forceRefresh = true
            )
            _uiState.value = _uiState.value.copy(isRefreshing = false)
        }
    }

    fun setFilterAttendance(isPresent: Boolean?) {
        _uiState.value = _uiState.value.copy(filterAttendance = isPresent)
    }

    /*    // Helper data class for combine (Updated)
        private data class FilterParams(
            val query: String,
            val dept: String?,
            val year: Int?,
            val status: String?,
            val attendance: Boolean?
        )

        private fun checkCurrentUserRole() {
            // ... (Keep existing logic or placeholder)
            // For now, we trigger initial load
            // Trigger initial load with force refresh to ensure fresh data
            loadStudents(forceRefresh = true)
        }
    */
    fun setScope(scope: ViewScope) {
        if (_uiState.value.viewScope != scope) {
            _uiState.value = _uiState.value.copy(viewScope = scope)
            loadStudents()
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
        if (_uiState.value.viewScope == ViewScope.GLOBAL && query.length > 2) {
            searchStudents(query)
        }
    }

    fun loadStudents(filterDept: String? = null, filterYear: Int? = null, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                error = null,
                filterDept = filterDept,
                filterYear = filterYear
            )

            val scopeStr = if (_uiState.value.viewScope == ViewScope.GLOBAL) "global" else "class"

            adminRepository.getMyStudents(scopeStr, filterDept, filterYear, forceRefresh).fold(
                onSuccess = { response ->
                    _rawStudents.value = response.students
                    _uiState.value = _uiState.value.copy(
                        classInfo = response.classInfo,
                        isLoading = false
                    )
                },
                onFailure = { exception ->
                    _uiState.value = _uiState.value.copy(
                        error = exception.message ?: "Failed to load students",
                        isLoading = false
                    )
                }
            )
        }
    }

    // Explicit API Search
    fun searchStudents(query: String) {
        if (query.isBlank()) {
            loadStudents()
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            adminRepository.searchStudents(query).fold(
                onSuccess = { response ->
                    // If we are in MY_CLASS scope, we probably shouldn't use Global Search API 
                    // unless we filter it.
                    // But if backend 'searchStudents' is global only, we must filter.

                    val results = if (_uiState.value.viewScope == ViewScope.MY_CLASS) {
                        // Best-effort filter for "My Class" (could be improved with backend support)
                        response.students
                    } else {
                        response.students
                    }

                    _rawStudents.value = results

                    _uiState.value = _uiState.value.copy(
                        classInfo = response.classInfo,
                        isLoading = false
                    )
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(isLoading = false, error = e.message)
                }
            )
        }
    }

    // Deprecated: use setScope
    fun toggleScope(isGlobal: Boolean) {
        setScope(if (isGlobal) ViewScope.GLOBAL else ViewScope.MY_CLASS)
    }

    // Generic Helper for Data Operations
    private fun <T> launchDataOperation(
        operation: suspend () -> Result<T>,
        onSuccess: (T) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, successMessage = null)
            operation().fold(
                onSuccess = { result ->
                    _uiState.value = _uiState.value.copy(isLoading = false)
                    onSuccess(result)
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Operation failed"
                    )
                }
            )
        }
    }

    // Role Update
    fun updateUserRole(userId: String, newRole: AdminLevel) {
        launchDataOperation({ adminRepository.updateUserRole(userId, newRole) }) { _ ->
            _uiState.value = _uiState.value.copy(successMessage = "User role updated successfully.")
            reloadWithCurrentFilters()
        }
    }

    private fun reloadWithCurrentFilters() {
        val currentFilters = _uiState.value
        loadStudents(currentFilters.filterDept, currentFilters.filterYear)
    }

    // Wrappers for other actions (simplified to use reload)
    fun addSkeletonUser(regno: String) {
        // ... implementation using repo ...
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            adminRepository.addSkeletonUser(regno).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(isLoading = false, successMessage = it)
                    reloadWithCurrentFilters()
                },
                onFailure = { _uiState.value = _uiState.value.copy(isLoading = false, error = it.message) }
            )
        }
    }

    fun addBundleStudent(startReg: String, endReg: String, dept: String, year: Int, gender: String) {
        // Reset errors
        _uiState.value = _uiState.value.copy(
            startRegError = null,
            endRegError = null,
            deptError = null,
            yearError = null,
            error = null
        )

        val startVal = com.barath.gceshostel.ui.util.InputValidator.validateRegNo(startReg)
        if (startVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) {
            _uiState.value = _uiState.value.copy(startRegError = startVal.reason)
            return
        }
        val endVal = com.barath.gceshostel.ui.util.InputValidator.validateRegNo(endReg)
        if (endVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) {
            _uiState.value = _uiState.value.copy(endRegError = endVal.reason)
            return
        }
        val deptVal = com.barath.gceshostel.ui.util.InputValidator.validateDept(dept)
        if (deptVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) {
            _uiState.value = _uiState.value.copy(deptError = deptVal.reason)
            return
        }
        val yearVal = com.barath.gceshostel.ui.util.InputValidator.validateYear(year)
        if (yearVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) {
            _uiState.value = _uiState.value.copy(yearError = yearVal.reason)
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            adminRepository.addBundleUser(startReg, endReg, dept, year, gender).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(isLoading = false, successMessage = it)
                    reloadWithCurrentFilters()
                },
                onFailure = { _uiState.value = _uiState.value.copy(isLoading = false, error = it.message) }
            )
        }
    }

    fun removeStudent(regno: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            adminRepository.removeStudent(regno).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(isLoading = false, successMessage = it)
                    reloadWithCurrentFilters()
                },
                onFailure = { _uiState.value = _uiState.value.copy(isLoading = false, error = it.message) }
            )
        }
    }

    // Simplified Selection Logic
    fun toggleStudentSelection(regno: String) {
        val currentSelected = _uiState.value.selectedStudents.toMutableSet()
        if (currentSelected.contains(regno)) {
            currentSelected.remove(regno)
        } else {
            currentSelected.add(regno)
        }
        _uiState.value = _uiState.value.copy(
            selectedStudents = currentSelected,
            isSelectionMode = currentSelected.isNotEmpty()
        )
    }

    fun setSort(sortBy: SortBy) {
        _uiState.update { it.copy(sortBy = sortBy) }
    }

    fun toggleSortOrder() {
        val newOrder =
            if (_uiState.value.sortOrder == SortOrder.ASCENDING) SortOrder.DESCENDING else SortOrder.ASCENDING
        _uiState.value = _uiState.value.copy(sortOrder = newOrder)
    }

    fun promoteYear(fromYear: Int, toYear: Int, dept: String? = null) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            adminRepository.promoteStudents(fromYear, toYear, dept).fold(
                onSuccess = {
                    _uiState.value =
                        _uiState.value.copy(isLoading = false, successMessage = it, showPromoteDialog = false)
                    reloadWithCurrentFilters()
                },
                onFailure = {
                    _uiState.value =
                        _uiState.value.copy(isLoading = false, error = it.message, showPromoteDialog = false)
                }
            )
        }
    }

    fun promoteCascade(dept: String? = null, confirmation: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            adminRepository.promoteCascade(dept, confirmation).fold(
                onSuccess = { message ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = message,
                        showCascadePromoteDialog = false
                    )
                    loadStudentCounts(dept)
                    reloadWithCurrentFilters()
                },
                onFailure = { e: Throwable ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Failed to cascade promote",
                        showCascadePromoteDialog = false
                    )
                }
            )
        }
    }

    fun toggleCascadePromoteDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showCascadePromoteDialog = show)
    }

    fun showPromoteDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showPromoteDialog = show)
    }

    fun applyFilterSort(
        sortBy: SortBy,
        sortOrder: SortOrder,
        dept: String?,
        year: Int?,
        status: String?,
        attendance: Boolean?,
        incomplete: Boolean?
    ) {
        _uiState.value = _uiState.value.copy(
            sortBy = sortBy,
            sortOrder = sortOrder,
            filterDept = dept,
            filterYear = year,
            filterStatus = status,
            filterAttendance = attendance,
            filterIncomplete = incomplete
        )
        // Reload if filters (dept/year) changed that require API call context
        // Or if we just rely on the 'combine' flow observing these state changes.
        // Since we updated 'filterDept' and 'filterYear' in state, the 'loadStudents' might not trigger automatically
        // IF we only rely on the combine flow for LOCAL filtering.
        // BUT 'combine' observes _uiState.filterDept/Year.
        // It DOES NOT trigger a fetch.
        // We need to trigger `loadStudents` IF the API filters (dept/year) are significant enough?
        // Actually, our `loadStudents` uses those filters for API calls.

        // If we want to support server-side filtering properly:
        loadStudents(dept, year)
    }

    fun toggleFilterExpanded() {
        _uiState.update { it.copy(isFilterExpanded = !it.isFilterExpanded) }
    }

    fun selectAll() {
        val allStudents = _uiState.value.students
        val allIds = allStudents.map { it.id }.toSet()
        val currentSelected = _uiState.value.selectedStudents

        // If all currently visible students are selected, unselect them (toggle off)
        val allSelected = currentSelected.containsAll(allIds)

        if (allSelected) {
            clearSelection()
        } else {
            _uiState.value = _uiState.value.copy(
                selectedStudents = allIds,
                isSelectionMode = true
            )
        }
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(
            selectedStudents = emptySet(),
            isSelectionMode = false
        )
    }

    fun deleteSelected() {
        val selected = _uiState.value.selectedStudents.toList()
        if (selected.isEmpty()) return

        viewModelScope.launch {
            val currentUserId = sessionManager.getUserId()
            val safeSelected = if (currentUserId != null) {
                selected.filter { it != currentUserId }
            } else {
                selected
            }

            if (safeSelected.size < selected.size) {
                _uiState.value =
                    _uiState.value.copy(error = "Caution: You cannot delete your own account. Other selections processed.")
            }

            if (safeSelected.isEmpty()) return@launch

            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            // Use bulkDelete with explicit regnos
            adminRepository.bulkDeleteStudents(regnos = safeSelected).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = it,
                        selectedStudents = emptySet(),
                        isSelectionMode = false
                    )
                    reloadWithCurrentFilters()
                },
                onFailure = { _uiState.value = _uiState.value.copy(isLoading = false, error = it.message) }
            )
        }
    }


    fun addStudent(regno: String) {
        _uiState.value = _uiState.value.copy(regNoError = null, error = null)
        val validation = com.barath.gceshostel.ui.util.InputValidator.validateRegNo(regno)
        if (validation is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) {
            _uiState.value = _uiState.value.copy(regNoError = validation.reason)
            return
        }
        addSkeletonUser(regno)
    }

    fun addSingleStudentWithDetails(regno: String, dept: String, year: Int, gender: String) {
        _uiState.value = _uiState.value.copy(
            regNoError = null,
            deptError = null,
            yearError = null,
            error = null
        )

        val regValidation = com.barath.gceshostel.ui.util.InputValidator.validateRegNo(regno)
        if (regValidation is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) {
            _uiState.value = _uiState.value.copy(regNoError = regValidation.reason)
            return
        }

        val deptValidation = com.barath.gceshostel.ui.util.InputValidator.validateDept(dept)
        if (deptValidation is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) {
            _uiState.value = _uiState.value.copy(deptError = deptValidation.reason)
            return
        }

        val yearValidation = com.barath.gceshostel.ui.util.InputValidator.validateYear(year)
        if (yearValidation is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) {
            _uiState.value = _uiState.value.copy(yearError = yearValidation.reason)
            return
        }

        // Use new single add route to avoid ID truncation
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            adminRepository.addSingleStudent(regno, "", dept, year, gender).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(isLoading = false, successMessage = it)
                    reloadWithCurrentFilters()
                },
                onFailure = { _uiState.value = _uiState.value.copy(isLoading = false, error = it.message) }
            )
        }
    }

    // Now creates strict distinction based on classInfo response pattern
    private fun determineUserRole(classInfo: String): String {
        return if (classInfo.contains("Global View", ignoreCase = true) || classInfo.contains(
                "viewing:",
                ignoreCase = true
            )
        ) {
            "HEAD"
        } else if (classInfo.contains("Search Results", ignoreCase = true)) {
            "HEAD"
        } else {
            "HEAD_DEPT"
        }
    }

    private fun extractGenderFromClassInfo(classInfo: String): String {
        return if (classInfo.contains("Male", ignoreCase = true)) "MALE" else if (classInfo.contains(
                "Female",
                ignoreCase = true
            )
        ) "FEMALE" else "MALE"
    }

    fun setFilters(dept: String?, year: Int?) {
        if (dept != null && dept.isNotBlank()) {
            val deptVal = com.barath.gceshostel.ui.util.InputValidator.validateDept(dept)
            if (deptVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) {
                _uiState.value = _uiState.value.copy(error = deptVal.reason)
                return
            }
        }
        _uiState.value = _uiState.value.copy(filterDept = dept, filterYear = year)
    }

    fun setFilterStatus(status: String?) {
        _uiState.value = _uiState.value.copy(filterStatus = status)
    }

    fun setTab(tabIndex: Int) {
        _uiState.value = _uiState.value.copy(selectedTab = tabIndex)
    }

    fun setIsViewingList(isViewing: Boolean) {
        _uiState.value = _uiState.value.copy(isViewingList = isViewing)
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(error = null, successMessage = null)
    }

    fun showBulkDeleteDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showBulkDeleteDialog = show)
    }

    fun showBulkDisableClassDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showBulkDisableClassDialog = show)
    }

    fun bulkDeleteByFilter(year: Int? = null, dept: String? = null) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            adminRepository.bulkDeleteStudents(year, dept, null).fold(
                onSuccess = {
                    _uiState.value =
                        _uiState.value.copy(isLoading = false, successMessage = it, showBulkDeleteDialog = false)
                    reloadWithCurrentFilters()
                },
                onFailure = {
                    _uiState.value =
                        _uiState.value.copy(isLoading = false, error = it.message, showBulkDeleteDialog = false)
                }
            )
        }
    }

    fun updateStudent(targetId: String, newYear: Int, newDept: String, newGender: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            adminRepository.updateStudent(targetId, newYear, newDept, newGender).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(isLoading = false, successMessage = it)
                    reloadWithCurrentFilters()
                },
                onFailure = { e ->
                    _uiState.value =
                        _uiState.value.copy(isLoading = false, error = e.message ?: "Failed to update student")
                }
            )
        }
    }


    fun loadStudentCounts(dept: String? = null) {
        viewModelScope.launch {
            adminRepository.getStudentCounts(dept).fold(
                onSuccess = { response ->
                    _uiState.value = _uiState.value.copy(
                        studentCounts = response.counts,
                        totalStudentCount = response.totalCount,
                        countScope = response.scope
                    )
                },
                onFailure = { e: Throwable ->
                    println("Failed to load counts: ${e.message}")
                }
            )
        }
    }

    fun deleteFinalYear(dept: String? = null, confirmation: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            adminRepository.deleteFinalYearStudents(dept, confirmation).fold(
                onSuccess = { message ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = message,
                        showDeleteFinalYearDialog = false
                    )
                    // Reload counts
                    loadStudentCounts(dept)
                    reloadWithCurrentFilters()
                },
                onFailure = { e: Throwable ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Failed to delete final year students",
                        showDeleteFinalYearDialog = false
                    )
                }
            )
        }
    }


    fun toggleDeleteFinalYearDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showDeleteFinalYearDialog = show)
    }


    // New methods for student details and admin edits
    fun loadStudentDetails(studentId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(studentDetailsLoading = true)
            adminRepository.getStudentDetails(studentId).fold(
                onSuccess = { details ->
                    _uiState.value = _uiState.value.copy(
                        selectedStudent = details,
                        studentDetailsLoading = false
                    )
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(
                        studentDetailsLoading = false,
                        error = e.message ?: "Failed to load student details"
                    )
                }
            )
        }
    }

    fun updateStudentAttendance(studentId: String, attendance: Boolean) {
        launchDataOperation({ adminRepository.updateStudentAttendance(studentId, attendance) }) { message ->
            _uiState.value = _uiState.value.copy(successMessage = message)
        }
    }

    fun updateStudentWeeklyPlan(studentId: String, weeklyPlan: com.barath.common.dto.WeeklyDietPlanRequest) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            adminRepository.updateStudentWeeklyPlan(studentId, weeklyPlan).fold(
                onSuccess = { message ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = message
                    )
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Failed to update weekly plan"
                    )
                }
            )
        }
    }

    fun updateStudentNextDayMeals(studentId: String, nextDayMeals: com.barath.common.dto.DailyStatusRequest) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            adminRepository.updateStudentNextDayMeals(studentId, nextDayMeals).fold(
                onSuccess = { message ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = message
                    )
                    loadStudentDetails(studentId)
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Failed to update tomorrow's plan"
                    )
                }
            )
        }
    }


    fun toggleUserStatus(
        targetUserId: String,
        enabled: Boolean,
        disableOption: com.barath.common.dto.DisableOption? = null,
        customDate: String? = null,
        reason: String? = null
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            adminRepository.toggleUserStatus(targetUserId, enabled, disableOption, customDate, reason).fold(
                onSuccess = { response ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = response.message
                    )
                    loadStudentDetails(targetUserId)
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Failed to update user status"
                    )
                }
            )
        }
    }

    fun disableClass(
        dept: String,
        year: Int,
        enabled: Boolean,
        disableOption: com.barath.common.dto.DisableOption? = null,
        customDate: String? = null,
        reason: String? = null
    ) {
        launchDataOperation({
            adminRepository.disableClass(dept, year, enabled, disableOption, customDate, reason)
        }) { response ->
            _uiState.value = _uiState.value.copy(successMessage = response.message)
        }
    }

    fun disableYear(
        year: Int,
        enabled: Boolean,
        disableOption: com.barath.common.dto.DisableOption? = null,
        customDate: String? = null,
        reason: String? = null
    ) {
        launchDataOperation({
            adminRepository.disableYear(year, enabled, disableOption, customDate, reason)
        }) { response ->
            _uiState.value = _uiState.value.copy(successMessage = response.message)
        }
    }

    fun toggleBulkDisableClassDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showBulkDisableClassDialog = show)
    }
}
