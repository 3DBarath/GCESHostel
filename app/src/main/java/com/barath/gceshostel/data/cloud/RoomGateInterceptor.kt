package com.barath.gceshostel.data.cloud

import com.barath.gceshostel.data.local.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The server answers 428 PHONE_REQUIRED to a student with no mobile number, and 428
 * ROOM_UPDATE_REQUIRED to one who must give their room number for the new academic period.
 * Any such answer turns the matching screen on, so an old session or a request made before
 * the app knew still leads the student there.
 */
@Singleton
class RoomGateInterceptor @Inject constructor(
    private val sessionManager: SessionManager
) : Interceptor {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.code == 428) {
            val body = runCatching { response.peekBody(2048).string() }.getOrDefault("")
            if (body.contains("PHONE_REQUIRED")) {
                scope.launch { sessionManager.setPhoneRequired(true) }
            } else if (body.contains("ROOM_UPDATE_REQUIRED")) {
                scope.launch { sessionManager.setRoomUpdateRequired(true) }
            }
        }
        return response
    }
}
