package com.barath.gceshostelserver.sse

import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.security.Principal

@RestController
@RequestMapping("/api/sse")
class SseController(
    private val sseEmitterManager: SseEmitterManager
) {

    /**
     * Subscribe to server-sent events for real-time updates
     * (complaints, announcements, system status, etc.)
     */
    @GetMapping("/subscribe", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun subscribe(principal: Principal): SseEmitter {
        return sseEmitterManager.subscribe(principal.name)
    }
}
