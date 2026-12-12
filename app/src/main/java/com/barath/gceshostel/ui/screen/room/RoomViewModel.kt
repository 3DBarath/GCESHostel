package com.barath.gceshostel.ui.screen.room

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.data.model.room.InboxItemDto
import com.barath.gceshostel.data.model.room.RoomStatusDto
import com.barath.gceshostel.data.model.room.RoomSubmitDto
import com.barath.gceshostel.data.repository.RoomRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

private val ROOM_PATTERN = Regex("^[A-Z0-9][A-Z0-9/-]{0,15}$")

enum class RoomChoice { ROOM, NOT_ALLOTTED }
enum class ChangeKind { MOVED, CORRECTION }

data class RoomUiState(
    val loading: Boolean = true,
    val loadError: String? = null,
    val status: RoomStatusDto? = null,
    val choice: RoomChoice = RoomChoice.ROOM,
    val roomInput: String = "",
    val change: ChangeKind = ChangeKind.MOVED,
    val movedOn: LocalDate = LocalDate.now(),
    val inputError: String? = null,
    val saving: Boolean = false,
    val saveError: String? = null,
    val savedMessage: String? = null
) {
    /** A room is on record and not under a correction request, so a change must say what kind it is. */
    val needsChangeKind: Boolean
        get() = status?.current?.status == "ROOM" && status.state == "PROVIDED"
}

@HiltViewModel
class RoomViewModel @Inject constructor(
    private val repository: RoomRepository
) : ViewModel() {

    private val _state = MutableStateFlow(RoomUiState())
    val state: StateFlow<RoomUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            repository.status()
                .onSuccess { s -> _state.update { it.copy(loading = false, status = s, roomInput = it.roomInput.ifEmpty { initialInput(s) }) } }
                .onFailure { e -> _state.update { it.copy(loading = false, loadError = e.message ?: "Could not load your room details.") } }
        }
    }

    private fun initialInput(s: RoomStatusDto): String = when (s.state) {
        "CORRECTION_REQUESTED" -> s.current?.roomNumber.orEmpty()
        else -> ""
    }

    fun onRoomInput(value: String) {
        val cleaned = value.uppercase().replace(Regex("\\s+"), "").take(16)
        _state.update { it.copy(roomInput = cleaned, inputError = null, saveError = null) }
    }

    fun onChoice(choice: RoomChoice) = _state.update { it.copy(choice = choice, inputError = null, saveError = null) }
    fun onChange(kind: ChangeKind) = _state.update { it.copy(change = kind, saveError = null) }
    fun onMovedOn(date: LocalDate) = _state.update { it.copy(movedOn = date, saveError = null) }
    fun consumeSaved() = _state.update { it.copy(savedMessage = null) }

    /** Confirms the room from the earlier period without typing it again. */
    fun keepPrevious() {
        val previous = _state.value.status?.previousRoom ?: return
        send(RoomSubmitDto(roomNumber = previous), "Room $previous confirmed")
    }

    fun submit() {
        val s = _state.value
        if (s.saving) return
        if (s.choice == RoomChoice.NOT_ALLOTTED) {
            send(RoomSubmitDto(notAllotted = true), "Saved. Give your room number once it is allotted.")
            return
        }
        val room = s.roomInput
        if (room.isEmpty()) {
            _state.update { it.copy(inputError = "Enter your room number, or choose that no room is allotted yet.") }
            return
        }
        if (!ROOM_PATTERN.matches(room)) {
            _state.update { it.copy(inputError = "Use letters, digits, / or - only, up to 16 characters. For example B-12.") }
            return
        }
        val current = s.status?.current
        if (s.needsChangeKind && current?.roomNumber == room) {
            _state.update { it.copy(inputError = "Room $room is already saved for you.") }
            return
        }
        if (s.needsChangeKind && s.change == ChangeKind.MOVED) {
            val from = runCatching { LocalDate.parse(current?.effectiveFrom) }.getOrNull()
            if (s.movedOn.isAfter(LocalDate.now())) {
                _state.update { it.copy(saveError = "The move date cannot be in the future.") }
                return
            }
            if (from != null && s.movedOn.isBefore(from)) {
                _state.update { it.copy(saveError = "The move date cannot be before $from, when your saved room starts.") }
                return
            }
        }
        send(
            RoomSubmitDto(
                roomNumber = room,
                change = if (s.needsChangeKind) s.change.name else null,
                movedOn = if (s.needsChangeKind && s.change == ChangeKind.MOVED) s.movedOn.toString() else null
            ),
            "Room $room saved"
        )
    }

    private fun send(request: RoomSubmitDto, okMessage: String) {
        if (_state.value.saving) return
        _state.update { it.copy(saving = true, saveError = null) }
        viewModelScope.launch {
            repository.submit(request)
                .onSuccess { s -> _state.update { it.copy(saving = false, status = s, savedMessage = okMessage, roomInput = "", choice = RoomChoice.ROOM) } }
                .onFailure { e -> _state.update { it.copy(saving = false, saveError = e.message ?: "Could not save. Check your connection and try again.") } }
        }
    }
}

data class InboxUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val items: List<InboxItemDto> = emptyList(),
    val unread: Int = 0,
    val page: Int = 0,
    val hasNext: Boolean = false,
    val loadingMore: Boolean = false
)

@HiltViewModel
class InboxViewModel @Inject constructor(
    private val repository: RoomRepository
) : ViewModel() {

    private val _state = MutableStateFlow(InboxUiState())
    val state: StateFlow<InboxUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            repository.inbox(0)
                .onSuccess { p -> _state.update { it.copy(loading = false, items = p.items, unread = p.unread, page = 0, hasNext = p.hasNext) } }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.message ?: "Could not load notifications.") } }
        }
    }

    fun loadMore() {
        val s = _state.value
        if (!s.hasNext || s.loadingMore) return
        _state.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            repository.inbox(s.page + 1)
                .onSuccess { p -> _state.update { it.copy(loadingMore = false, items = it.items + p.items, unread = p.unread, page = p.page, hasNext = p.hasNext) } }
                .onFailure { _state.update { it.copy(loadingMore = false) } }
        }
    }

    fun markRead(item: InboxItemDto) {
        if (item.readAt != null) return
        _state.update { s -> s.copy(items = s.items.map { if (it.id == item.id) it.copy(readAt = "now") else it }, unread = (s.unread - 1).coerceAtLeast(0)) }
        viewModelScope.launch {
            repository.markRead(item.id).onSuccess { n -> _state.update { it.copy(unread = n) } }
        }
    }

    fun markAllRead() {
        viewModelScope.launch {
            repository.markAllRead().onSuccess {
                _state.update { s -> s.copy(items = s.items.map { if (it.readAt == null) it.copy(readAt = "now") else it }, unread = 0) }
            }
        }
    }
}
