package com.barath.gceshostelserver.controller

import com.barath.common.dto.*
import com.barath.gceshostelserver.data.entity.MenuTokenEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.TokenRepository
import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class TokenController(protected val tokenRepository: TokenRepository, private val userRepository: UserRepository) {
    @PostMapping("/update_token")
    fun updateToken(@RequestBody request: TokenRequest): ResponseEntity<MessageResponse> {
        val userOptional = userRepository.findById(request.id)
        if (userOptional.isEmpty) return ResponseEntity.ok(MessageResponse(message = "User Not Found"))

        val user = userOptional.get()
        if (user is StudentEntity) {
            val tokenKey = request.tokenName.trim()
            val tokenEntity = tokenRepository.findById(tokenKey)
                .orElseGet {
                    tokenRepository.save(MenuTokenEntity(tokenKey, tokenKey))
                }

            if (request.isToken) {
                user.activeTokens.add(tokenEntity)
            } else {
                user.activeTokens.removeIf { it.tokenKey == tokenKey }
            }

            if (request.isAlwaysToken) {
                user.permanentTokens.add(tokenKey)
            } else {
                user.permanentTokens.remove(tokenKey)
            }

            userRepository.save(user)
            return ResponseEntity.ok(MessageResponse("Token ($tokenKey) Updated Successfully", true))
        }
        return ResponseEntity.ok(MessageResponse("Action not Allowed"))
    }


    @PostMapping("/get_token_subscribers")
    fun getTokenSubscribers(@RequestBody request: ViewTokenRequest): ResponseEntity<ViewTokenResponse> {
        val names = userRepository.getSubscriberNames(
            request.year,
            request.dept,
            request.gender,
            request.tokenName
        )

        if (names.isEmpty()) {
            return ResponseEntity.ok(ViewTokenResponse(message = "No one wants ${request.tokenName}"))
        }

        val data = names.map { SQLToken(name = it) }
        return ResponseEntity.ok(ViewTokenResponse(message = "Data Loaded", success = true, data = data))
    }

    @PostMapping("/get_token_by_year_dept")
    fun getTokenSubscribersByYearDept(@RequestBody viewTokenRequest: ViewTokenRequest): ResponseEntity<ViewTokenResponse> {
        val userOptional = userRepository.getTokenNameListByYearAndDept(
            viewTokenRequest.year,
            viewTokenRequest.dept,
            viewTokenRequest.gender,
            viewTokenRequest.tokenName
        )

        if (userOptional.isEmpty()) return ResponseEntity.ok(ViewTokenResponse(message = "No one wants egg"))
        val users = userOptional.map { SQLToken(name = it) }
        return ResponseEntity.ok(ViewTokenResponse(message = "Data Loaded", success = true, data = users))
    }
}