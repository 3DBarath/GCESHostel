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

data class ManageUsersUiState(
    val students: List<ManagedStudentDTO> = emptyList(),
    val selectedStudents: Set<String> = emptySet(), // RegNos (IDs) of selected students
    val classInfo: String = "",

    // Filters and Scope
    val viewScope: ViewScope = ViewScope.MY_CLASS,
    val filterDept: String? = null,
    val filterYear: Int? = null,
    val searchQuery: String = "",

    // UI Mode
    val userRole: String = "NONE", // User's inferred role
    val userGender: String = "MALE",
    val isAdminMode: Boolean = false,
    val selectedTab: Int = 1, // 0: Add/Import, 1: Students
    val isSelectionMode: Boolean = false,

    // Loading/Error
    val isLoading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,

    // Dialogs
    val showPromoteDialog: Boolean = false,
    val showBulkDeleteDialog: Boolean = false,

    // New Feature State
    val studentCounts: List<com.barath.common.dto.YearCountDTO> = emptyList(),
    val totalStudentCount: Int = 0,
    val countScope: String = "",
    val showDeleteFinalYearDialog: Boolean = false,
    val showCascadePromoteDialog: Boolean = false,
    val showBulkDisableClassDialog: Boolean = false,

    // Student Details for Edit Screen
    val selectedStudent: com.barath.common.dto.StudentDetailsDTO? = null,
    val studentDetailsLoading: Boolean = false,

    // Pull-to-Refresh
    val isRefreshing: Boolean = false,

    // Input Validation Errors (Inline)
    val regNoError: String? = null,
    val deptError: String? = null,
    val yearError: String? = null,
    val startRegError: String? = null,
    val endRegError: String? = null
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
        // Observe current user role from SessionManager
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

        // Observe search query and view scope to trigger reloads or filtering
        // Logic: 
        // 1. Initial Load based on default Scope.
        // 2. When Scope changes, Reload.
        // 3. When Search changes, filter locally IF possible, or search API.
        // For simplicity: We will reload on scope change. Search will be applied on _rawStudents.

        viewModelScope.launch {
            combine(
                _rawStudents,
                _uiState.map { Triple(it.searchQuery, it.filterDept, it.filterYear) }.distinctUntilChanged(),
                _uiState.map { it.viewScope }.distinctUntilChanged()
            ) { students, (query, dept, year), scope ->
                // Create a holder for all params
                FilterParams(students, query, dept, year, scope)
            }.collect { params ->
                val filtered = params.students.filter { student ->
                    val matchDept = params.dept == null || (student.dept ?: "").equals(params.dept, ignoreCase = true)
                    val matchYear = params.year == null || student.year == params.year

                    val matchQuery = if (params.query.isBlank()) {
                        true
                    } else {
                        student.name.contains(params.query, ignoreCase = true) ||
                                student.id.contains(params.query, ignoreCase = true) ||
                                (student.dept ?: "").contains(params.query, ignoreCase = true)
                    }

                    matchDept && matchYear && matchQuery
                }
                _uiState.value = _uiState.value.copy(students = filtered)
            }
        }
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

    // Helper data class for combine
    private data class FilterParams(
        val students: List<ManagedStudentDTO>,
        val query: String,
        val dept: String?,
        val year: Int?,
        val scope: ViewScope
    )

    private fun checkCurrentUserRole() {
        // ... (Keep existing logic or placeholder)
        // For now, we trigger initial load
        loadStudents()
    }

    fun setScope(scope: ViewScope) {
        if (_uiState.value.viewScope != scope) {
            _uiState.value = _uiState.value.copy(viewScope = scope)
            loadStudents()
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
        // Debounce or immediate filter via the combine flow above
        // If we want API search for Global, we might need a debounce check here
        if (_uiState.value.viewScope == ViewScope.GLOBAL && query.length > 2) {
            // Optional: Trigger API search if dataset is too large.
            // For now, we'll try to rely on loadStudents() fetching the list and filtering locally
            // UNLESS the list is partial.
            // Assume loadStudents(GLOBAL) gets everything (or paginated).
            // Let's stick to API search for Global if query is present to ensure we find everyone.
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
                    _rawStudents.value = response.students // Update source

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
                        // This filter is best effort since we don't know "My Class" definition perfectly
                        // except via previous load.
                        // Ideally backend supports scoped search.
                        // Start with all results.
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

    // Role Update (Delegated to RoleManagementViewModel usually, but kept here for legacy or shared logic)
    fun updateUserRole(userId: String, newRole: AdminLevel) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            adminRepository.updateUserRole(userId, newRole).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = "Role updated successfully"
                    )
                    // Refresh
                    reloadWithCurrentFilters()
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Failed to update role"
                    )
                }
            )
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
        // ... (Existing logic) ...
        return if (classInfo.contains("Male", ignoreCase = true)) "MALE" else if (classInfo.contains(
                "Female",
                ignoreCase = true
            )
        ) "FEMALE" else "MALE"
    }

    // ... Copy remaining methods like setFilters, setTab ...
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

    fun setTab(tabIndex: Int) {
        _uiState.value = _uiState.value.copy(selectedTab = tabIndex)
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(error = null, successMessage = null)
    }

    // Bulk Ops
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

    fun showPromoteDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showPromoteDialog = show)
    }

    fun showBulkDeleteDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showBulkDeleteDialog = show)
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


    // New Feature Functions

    fun loadStudentCounts(dept: String? = null) {
        viewModelScope.launch {
            // Don't set global loading as this might be background or part of init
            // but for now, let's just update counts
            adminRepository.getStudentCounts(dept).fold(
                onSuccess = { response ->
                    _uiState.value = _uiState.value.copy(
                        studentCounts = response.counts,
                        totalStudentCount = response.totalCount,
                        countScope = response.scope
                    )
                },
                onFailure = { e: Throwable ->
                    // Silent fail or minimal error?
                    // _uiState.value = _uiState.value.copy(error = e.message)
                    // Let's log or show transient error?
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

    fun toggleDeleteFinalYearDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showDeleteFinalYearDialog = show)
    }

    fun toggleCascadePromoteDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showCascadePromoteDialog = show)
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
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            adminRepository.updateStudentAttendance(studentId, attendance).fold(
                onSuccess = { message ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = message
                    )
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Failed to update attendance"
                    )
                }
            )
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
                    loadStudentDetails(targetUserId) // Refresh details to show new status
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
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            adminRepository.disableClass(dept, year, enabled, disableOption, customDate, reason).fold(
                onSuccess = { response ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = response.message
                    )
                    // Reload counts if needed, or just notify success
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Failed to update class status"
                    )
                }
            )
        }
    }

    fun disableYear(
        year: Int,
        enabled: Boolean,
        disableOption: com.barath.common.dto.DisableOption? = null,
        customDate: String? = null,
        reason: String? = null
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            adminRepository.disableYear(year, enabled, disableOption, customDate, reason).fold(
                onSuccess = { response ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = response.message
                    )
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Failed to update year status"
                    )
                }
            )
        }
    }

    fun toggleBulkDisableClassDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showBulkDisableClassDialog = show)
    }
}
