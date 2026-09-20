package com.barath.gceshostel.data.cloud

import kotlinx.coroutines.sync.Mutex
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single serialization point for ALL token-store writes that race a refresh.
 *
 * AuthRepository (login/logout/refresh) and TokenAuthenticator (401-triggered
 * refresh on OkHttp threads) previously used different locks, so two concurrent
 * refreshes could present the same server-rotated refresh token and the loser
 * got a 401 "revoked" -> logout. Both must hold this mutex around
 * read-refresh-token → network → save-new-tokens.
 */
@Singleton
class RefreshLock @Inject constructor() {
    val mutex = Mutex()
}
