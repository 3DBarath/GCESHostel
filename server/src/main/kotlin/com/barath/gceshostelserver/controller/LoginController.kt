package com.barath.gceshostelserver.controller

import com.barath.common.dto.AuthResponse
import com.barath.common.dto.LoginRequest
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api")
class LoginController(private val repository: UserRepository) {

    @PostMapping("/login")
    fun login(@RequestBody loginRequest: LoginRequest): ResponseEntity<AuthResponse> {
        if (loginRequest.password != ".") return ResponseEntity.ok(AuthResponse(message = "Incorrect Password"))
        return repository.findById(loginRequest.id).map { userEntity ->
            ResponseEntity.ok(AuthResponse(success = true, user = userEntity.toDomain()))
        }.orElse(
            ResponseEntity.ok(AuthResponse(message = "User not found"))
        )
    }

    @GetMapping("/log")
    fun log(): String {
        return "hi"
    }
}
