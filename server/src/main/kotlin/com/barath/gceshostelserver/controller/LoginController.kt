package com.barath.gceshostelserver.controller

import com.barath.common.data.User
import com.barath.common.dto.LoginRequest
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api")
class LoginController(private val repository: UserRepository) {

    @PostMapping("/login")
    fun login(@RequestBody loginRequest: LoginRequest): ResponseEntity<User> {
        if (loginRequest.password != ".") return ResponseEntity.status(409).build()
        return repository.findById(loginRequest.id).map { userEntity ->
            ResponseEntity.ok(userEntity.toDomain())
        }.orElse(
            ResponseEntity.status(401).build()
        )
    }

    @GetMapping("/log")
    fun log(): String {
        return "hi"
    }
}
