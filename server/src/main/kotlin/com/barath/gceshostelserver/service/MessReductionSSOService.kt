package com.barath.gceshostelserver.service

import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

data class MessReductionAuthResult(
    val success: Boolean,
    val token: String? = null,
    val username: String? = null,
    val role: String? = null,
    val errorMessage: String? = null
)

@Service
class MessReductionSSOService(
    private val objectMapper: ObjectMapper,
    @Value("\${app.messreduction.url:https://messreduction.gces.net.in}")
    private val messReductionUrl: String,
    @Value("\${app.messreduction.staff-username:office}")
    private val defaultUsername: String,
    @Value("\${app.messreduction.staff-password:REDACTED_STAFF_PASSWORD}")
    private val defaultPassword: String,
    @Value("\${app.messreduction.staff-role:Office}")
    private val defaultRole: String
) {
    private val log = LoggerFactory.getLogger(MessReductionSSOService::class.java)

    private val httpClient: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build()

    fun authenticateStaff(): MessReductionAuthResult {
        if (defaultUsername.isBlank() || defaultPassword.isBlank()) {
            log.error("Mess Reduction staff credentials not configured.")
            return MessReductionAuthResult(
                success = false,
                errorMessage = "Mess Reduction credentials not configured"
            )
        }

        try {
            val payload = mapOf(
                "userName" to defaultUsername,
                "password" to defaultPassword,
                "role" to defaultRole
            )
            val jsonPayload = objectMapper.writeValueAsString(payload)

            val request = HttpRequest.newBuilder()
                .uri(URI.create("$messReductionUrl/api/staff/login"))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                .build()

            val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())

            if (response.statusCode() != 200) {
                log.error("Mess Reduction staff login failed with status {}: {}", response.statusCode(), response.body())
                return MessReductionAuthResult(
                    success = false,
                    errorMessage = "Login failed with status ${response.statusCode()}"
                )
            }

            val jsonNode = objectMapper.readTree(response.body())
            val token = jsonNode.path("token").asText(null)
            val username = jsonNode.path("username").asText(defaultUsername)
            val role = jsonNode.path("role").asText(defaultRole)

            if (token.isNullOrBlank()) {
                log.error("Mess Reduction login response missing token: {}", response.body())
                return MessReductionAuthResult(
                    success = false,
                    errorMessage = "Login response missing token"
                )
            }

            return MessReductionAuthResult(
                success = true,
                token = token,
                username = username,
                role = role
            )
        } catch (e: Exception) {
            log.error("Exception during Mess Reduction SSO login: {}", e.message, e)
            return MessReductionAuthResult(
                success = false,
                errorMessage = e.message
            )
        }
    }
}
