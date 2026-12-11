package com.barath.gceshostel.data.repository

import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.cloud.safeApiRequest
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.data.model.room.InboxPageDto
import com.barath.gceshostel.data.model.room.RoomStatusDto
import com.barath.gceshostel.data.model.room.RoomSubmitDto
import com.barath.gceshostel.domain.repository.AuthRepository
import javax.inject.Inject
import javax.inject.Singleton

/** The student's room for the open academic period, and their notification inbox. */
@Singleton
class RoomRepository @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: SessionManager,
    private val authRepository: AuthRepository
) {
    /** Reads the room status and keeps the on-device requirement flag in step with the server. */
    suspend fun status(): Result<RoomStatusDto> =
        safeApiRequest(sessionManager, authRepository) { apiService.getMyRoom() }
            .onSuccess { sessionManager.setRoomUpdateRequired(it.required) }

    suspend fun submit(request: RoomSubmitDto): Result<RoomStatusDto> =
        safeApiRequest(sessionManager, authRepository) { apiService.submitRoom(request) }
            .onSuccess { sessionManager.setRoomUpdateRequired(it.required) }

    suspend fun inbox(page: Int, size: Int = 20): Result<InboxPageDto> =
        safeApiRequest(sessionManager, authRepository) { apiService.getInbox(page, size) }

    suspend fun unreadCount(): Result<Int> =
        safeApiRequest(sessionManager, authRepository) { apiService.getUnreadCount() }.map { it.unread }

    suspend fun markRead(id: Long): Result<Int> =
        safeApiRequest(sessionManager, authRepository) { apiService.markNotificationRead(id) }.map { it.unread }

    suspend fun markAllRead(): Result<Int> =
        safeApiRequest(sessionManager, authRepository) { apiService.markAllNotificationsRead() }.map { it.unread }
}
