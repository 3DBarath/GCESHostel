package com.barath.gceshostelserver.controller

import com.barath.common.dto.*
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class TokenController(protected val userRepository: UserRepository) {

    @PostMapping("/update_egg")
    fun update_egg(@RequestBody tokenRequest: TokenRequest): ResponseEntity<MessageResponse> {
        val userOptional = userRepository.findById(tokenRequest.id)
        if (userOptional.isEmpty) return ResponseEntity.ok(MessageResponse(message = "User Not Found"))

        val user = userOptional.get()
        if (user is StudentEntity) {
            user.is_egg = tokenRequest.isToken
            user.is_always_egg = tokenRequest.isAlwaysToken
            userRepository.save(user)
            return ResponseEntity.ok(MessageResponse("Updated Sucessfully", true))
        }
        return ResponseEntity.ok(MessageResponse("Action not Allowed"))
    }

    @PostMapping("/update_chicken")
    fun update_chicken(@RequestBody tokenRequest: TokenRequest): ResponseEntity<MessageResponse> {
        val userOptional = userRepository.findById(tokenRequest.id)
        if (userOptional.isEmpty) return ResponseEntity.ok(MessageResponse(message = "User Not Found"))

        val user = userOptional.get()
        if (user is StudentEntity) {
            user.is_chicken = tokenRequest.isToken
            user.is_always_chicken = tokenRequest.isAlwaysToken
            userRepository.save(user)
            return ResponseEntity.ok(MessageResponse("Updated Sucessfully", true))
        }
        return ResponseEntity.ok(MessageResponse("Action not Allowed"))
    }

    @PostMapping("/get_token_by_year_dept")
    fun getTokenSubscribersByYearDept(@RequestBody viewTokenRequest: ViewTokenRequest): ResponseEntity<ViewTokenResponse> {
        val userOptional = userRepository.getTokenNameListByYearAndDept(
            viewTokenRequest.year,
            viewTokenRequest.dept,
            viewTokenRequest.gender
        )

        if (userOptional.isEmpty()) return ResponseEntity.ok(ViewTokenResponse(message = "No one wants egg"))
        val users = userOptional.map { SQLToken(name = it) }
        return ResponseEntity.ok(ViewTokenResponse(message = "Data Loaded", success = true, data = users))
    }
}