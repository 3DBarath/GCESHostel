package com.barath.gceshostel.ui.screen.messreduction

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.data.model.messreduction.MrDetailDto
import com.barath.gceshostel.data.model.messreduction.MrFormDto
import com.barath.gceshostel.data.model.messreduction.MrOverviewDto
import com.barath.gceshostel.data.model.messreduction.MrRequestDto
import com.barath.gceshostel.data.repository.MessReductionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/** The reasons students choose from (as in Mess Reduction); "Other" asks for a description. */
val MR_REASONS = listOf(
    "Going to home", "Going to hospital", "Attending symposium", "Attending conference",
    "Attending workshop", "Industrial visit", "Sports event"
)
const val MR_OTHER = "Other"

enum class MrTab { STATUS, APPLY, HISTORY }

/** The request form. Times and dates are local to the hostel (IST). */
data class MrFormState(
    val editingFormId: Long? = null,
    val year: String = "",
    val room: String = "",
    val leaveDate: LocalDate? = null,
    val leaveTime: LocalTime? = null,
    val arrivalDate: LocalDate? = null,
    val arrivalTime: LocalTime? = null,
    val reason: String = "",
    val otherReason: String = "",
    val remarks: String = "",
    val errors: Map<String, String> = emptyMap()
) {
    /** Leave days, both ends included, as Mess Reduction counts them. */
    val leaveDays: Long?
        get() = if (leaveDate != null && arrivalDate != null && !arrivalDate.isBefore(leaveDate))
            ChronoUnit.DAYS.between(leaveDate, arrivalDate) + 1 else null
}

data class MrUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadError: String? = null,
    val overview: MrOverviewDto? = null,
    val tab: MrTab = MrTab.STATUS,
    val form: MrFormState = MrFormState(),
    val submitting: Boolean = false,
    val submitError: String? = null,
    val message: String? = null,
    val detailFormId: Long? = null,
    val detail: MrDetailDto? = null,
    val detailLoading: Boolean = false,
    val detailError: String? = null,
    val busy: Boolean = false,
    val profileSaving: Boolean = false,
    val profileError: String? = null
) {
    val forms: List<MrFormDto> get() = overview?.student?.reductionForms.orEmpty().sortedByDescending { it.formId }
    val today: LocalDate get() = overview?.student?.serverDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()

    /** The newest request whose return day has not passed: the one the student is following. */
    val current: MrFormDto?
        get() = forms.firstOrNull { f -> f.arrivalDate?.let { runCatching { !LocalDate.parse(it).isBefore(today) }.getOrNull() } == true }

    /** Why a new request cannot be sent now, or null. Mess Reduction checks the same on submit. */
    val blocker: String?
        get() {
            val c = current
            return when {
                c != null && c.currentStatus.startsWith("Pending") -> "You already have a request in review. You can send a new one after it is decided."
                c != null && c.currentStatus == "Approved" -> "Your current reduction is still running. You can send the next request from ${c.arrivalDate?.let { nextDay(it) } ?: "after you return"}."
                overview?.limits?.limitReached == true -> "You have used ${overview.limits.dailyCount} of ${overview.limits.totalAllowed} submissions today."
                else -> null
            }
        }

    val pendingExtra: Boolean get() = overview?.extraRequests.orEmpty().any { it.status == "PENDING" }
}

private fun nextDay(iso: String): String =
    runCatching { LocalDate.parse(iso).plusDays(1).format(DateTimeFormatter.ofPattern("d MMM yyyy")) }.getOrDefault(iso)

@HiltViewModel
class MessReductionViewModel @Inject constructor(
    private val repository: MessReductionRepository
) : ViewModel() {

    private val _state = MutableStateFlow(MrUiState())
    val state: StateFlow<MrUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load(refresh: Boolean = false) {
        _state.update { it.copy(loading = it.overview == null, refreshing = refresh, loadError = null) }
        viewModelScope.launch {
            repository.overview()
                .onSuccess { o -> _state.update { it.copy(loading = false, refreshing = false, overview = o, form = prefill(it.form, o)) } }
                .onFailure { e -> _state.update { it.copy(loading = false, refreshing = false, loadError = e.message ?: "Mess Reduction could not be loaded.") } }
        }
    }

    /** Year and room from the latest request, as the web form did, unless the student typed them. */
    private fun prefill(form: MrFormState, o: MrOverviewDto): MrFormState {
        val last = o.student.reductionForms.maxByOrNull { it.formId } ?: return form
        return form.copy(
            year = form.year.ifEmpty { last.year?.toString().orEmpty() },
            room = form.room.ifEmpty { last.roomNo?.toString().orEmpty() }
        )
    }

    fun selectTab(tab: MrTab) = _state.update { it.copy(tab = tab) }
    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun editForm(change: (MrFormState) -> MrFormState) =
        _state.update { it.copy(form = change(it.form).copy(errors = emptyMap()), submitError = null) }

    /** Opens the form to correct a rejected request and send it again. */
    fun startResubmit(f: MrFormDto) {
        val known = f.reason in MR_REASONS
        _state.update {
            it.copy(
                tab = MrTab.APPLY, submitError = null,
                form = MrFormState(
                    editingFormId = f.formId,
                    year = f.year?.toString().orEmpty(), room = f.roomNo?.toString().orEmpty(),
                    leaveDate = f.leaveDate?.let { d -> runCatching { LocalDate.parse(d) }.getOrNull() },
                    leaveTime = f.leaveTime?.let { t -> runCatching { LocalTime.parse(t) }.getOrNull() },
                    arrivalDate = f.arrivalDate?.let { d -> runCatching { LocalDate.parse(d) }.getOrNull() },
                    arrivalTime = f.arrivalTime?.let { t -> runCatching { LocalTime.parse(t) }.getOrNull() },
                    reason = if (f.reason == null) "" else if (known) f.reason else MR_OTHER,
                    otherReason = if (f.reason != null && !known) f.reason else "",
                    remarks = f.additionalRemarks.orEmpty()
                )
            )
        }
    }

    fun startNew() = _state.update { s -> s.copy(tab = MrTab.APPLY, submitError = null, form = prefill(MrFormState(), s.overview ?: MrOverviewDto())) }

    /** Checks the form as the web form did; Mess Reduction checks it again. */
    private fun validate(f: MrFormState, today: LocalDate): Map<String, String> {
        val e = mutableMapOf<String, String>()
        val year = f.year.toIntOrNull()
        if (year == null || year !in 1..4) e["year"] = "Choose your year of study."
        if ((f.room.toLongOrNull() ?: 0) < 1) e["room"] = "Enter your room number."
        if (f.leaveDate == null) e["leaveDate"] = "Choose the day you leave."
        else if (f.leaveDate.isBefore(today)) e["leaveDate"] = "The leaving day cannot be in the past."
        if (f.leaveTime == null) e["leaveTime"] = "Choose the time you leave."
        if (f.arrivalDate == null) e["arrivalDate"] = "Choose the day you return."
        else if (f.leaveDate != null && f.arrivalDate.isBefore(f.leaveDate)) e["arrivalDate"] = "The return day is before the leaving day."
        if (f.arrivalTime == null) e["arrivalTime"] = "Choose the time you return."
        if (f.reason.isBlank()) e["reason"] = "Choose a reason."
        else if (f.reason == MR_OTHER && f.otherReason.isBlank()) e["otherReason"] = "Describe the reason."
        if (f.otherReason.length > 200) e["otherReason"] = "Keep the reason under 200 characters."
        if (f.remarks.length > 500) e["remarks"] = "Keep the remarks under 500 characters."
        return e
    }

    fun submit() {
        val s = _state.value
        if (s.submitting) return
        val errors = validate(s.form, s.today)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(form = it.form.copy(errors = errors)) }
            return
        }
        val f = s.form
        val hm = DateTimeFormatter.ofPattern("HH:mm")
        val body = MrRequestDto(
            year = f.year.toInt(), roomNo = f.room.toLong(),
            leaveDate = f.leaveDate.toString(), leaveTime = f.leaveTime!!.format(hm),
            arrivalDate = f.arrivalDate.toString(), arrivalTime = f.arrivalTime!!.format(hm),
            reason = if (f.reason == MR_OTHER) f.otherReason.trim() else f.reason,
            additionalRemarks = f.remarks.trim().ifEmpty { null }
        )
        _state.update { it.copy(submitting = true, submitError = null) }
        viewModelScope.launch {
            val result = if (f.editingFormId != null) repository.resubmit(f.editingFormId, body) else repository.submit(body)
            result.onSuccess {
                _state.update { st ->
                    st.copy(
                        submitting = false, tab = MrTab.STATUS,
                        message = if (f.editingFormId != null) "Request sent again" else "Request sent to the deputy warden",
                        form = MrFormState(year = f.year, room = f.room)
                    )
                }
                load()
            }.onFailure { e -> _state.update { it.copy(submitting = false, submitError = e.message ?: "The request could not be sent.") } }
        }
    }

    fun openDetail(formId: Long) {
        _state.update { it.copy(detailFormId = formId, detail = null, detailLoading = true, detailError = null) }
        viewModelScope.launch {
            repository.detail(formId)
                .onSuccess { d -> _state.update { if (it.detailFormId == formId) it.copy(detail = d, detailLoading = false) else it } }
                .onFailure { e -> _state.update { if (it.detailFormId == formId) it.copy(detailLoading = false, detailError = e.message ?: "The request could not be loaded.") else it } }
        }
    }

    fun closeDetail() = _state.update { it.copy(detailFormId = null, detail = null, detailError = null) }

    fun delete(formId: Long) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            repository.delete(formId)
                .onSuccess { _state.update { it.copy(busy = false, detailFormId = null, message = "Request withdrawn") }; load() }
                .onFailure { e -> _state.update { it.copy(busy = false, message = e.message ?: "The request could not be withdrawn.") } }
        }
    }

    fun requestExtra(reason: String, onDone: (Boolean) -> Unit) {
        val text = reason.trim()
        if (text.isEmpty() || text.length > 300) {
            _state.update { it.copy(message = "Give a reason of up to 300 characters.") }
            onDone(false)
            return
        }
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            repository.requestExtra(text)
                .onSuccess { _state.update { it.copy(busy = false, message = "Request sent to the hostel office") }; onDone(true); load() }
                .onFailure { e -> _state.update { it.copy(busy = false, message = e.message ?: "The request could not be sent.") }; onDone(false) }
        }
    }

    fun completeProfile(phone: String, rollNo: String) {
        val digits = phone.filter(Char::isDigit)
        val roll = rollNo.trim().uppercase()
        if (digits.length != 10) { _state.update { it.copy(profileError = "Enter a 10-digit phone number.") }; return }
        if (roll.isNotEmpty() && !Regex("^[A-Z0-9._-]{1,20}$").matches(roll)) {
            _state.update { it.copy(profileError = "The roll number can have letters, digits, dot, dash and underscore.") }
            return
        }
        _state.update { it.copy(profileSaving = true, profileError = null) }
        viewModelScope.launch {
            repository.completeProfile(digits, roll.ifEmpty { null })
                .onSuccess { _state.update { it.copy(profileSaving = false, message = "Details saved") }; load() }
                .onFailure { e -> _state.update { it.copy(profileSaving = false, profileError = e.message ?: "The details could not be saved.") } }
        }
    }
}
