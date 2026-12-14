package com.barath.gceshostelserver.controller

import com.barath.gceshostelserver.service.notifications.NotificationCentreService
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockingDetails
import org.springframework.mock.web.MockHttpServletRequest
import java.time.Instant

class StaffNoticeControllerTest {
    private val mrSecret = "m".repeat(40)
    private val opSecret = "o".repeat(40)
    private val notifications = mock(NotificationCentreService::class.java)
    private val controller = StaffNoticeController(mrSecret, opSecret, notifications, ObjectMapper())

    private fun request(body: String) = MockHttpServletRequest().apply { setContent(body.toByteArray()) }
    private val now get() = Instant.now().epochSecond.toString()
    private fun sent() = mockingDetails(notifications).invocations.filter { it.method.name == "sendStaffNotice" }.map { it.arguments.toList() }

    @Test
    fun `a notice signed with the app's own secret is delivered to the named staff`() {
        val body = """{"app":"OUTPASS","userIds":["STF1","STF1",""],"kind":"NEW_REQUEST","title":"Outpass","message":"New request","dedupeKey":"k1"}"""
        val ts = now
        val res = controller.staffNotice("OUTPASS", ts, StaffNoticeController.sign(opSecret, ts, body), request(body))
        assertEquals(200, res.statusCode.value())
        val call = sent().single()
        assertEquals(listOf("OUTPASS", listOf("STF1"), "Outpass", "New request"), call.take(4))
    }

    @Test
    fun `a notice signed with another app's secret is refused`() {
        val body = """{"app":"OUTPASS","userIds":["STF1"],"message":"x","dedupeKey":"k"}"""
        val ts = now
        val res = controller.staffNotice("OUTPASS", ts, StaffNoticeController.sign(mrSecret, ts, body), request(body))
        assertEquals(401, res.statusCode.value())
        assertEquals(0, sent().size)
    }

    @Test
    fun `the body must name the app of the signing secret`() {
        val body = """{"app":"MESS_REDUCTION","userIds":["STF1"],"message":"x","dedupeKey":"k"}"""
        val ts = now
        val res = controller.staffNotice("OUTPASS", ts, StaffNoticeController.sign(opSecret, ts, body), request(body))
        assertEquals(400, res.statusCode.value())
    }

    @Test
    fun `an old timestamp is refused`() {
        val body = """{"app":"MESS_REDUCTION","userIds":["STF1"],"message":"x","dedupeKey":"k"}"""
        val ts = (Instant.now().epochSecond - 600).toString()
        val res = controller.staffNotice("MESS_REDUCTION", ts, StaffNoticeController.sign(mrSecret, ts, body), request(body))
        assertEquals(401, res.statusCode.value())
    }
}
