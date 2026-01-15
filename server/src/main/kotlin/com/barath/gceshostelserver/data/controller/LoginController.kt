package com.barath.gceshostelserver.data.controller

import com.barath.common.dto.LoginRequest
import com.barath.gceshostelserver.data.entity.UserEntity
import com.barath.gceshostelserver.data.repository.UserRepository
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api")
class LoginController(private val repository: UserRepository) {

    @PostMapping("/login")
    fun login(@RequestBody loginRequest: LoginRequest): ResponseEntity<UserEntity> {
        if (loginRequest.password != ".") return ResponseEntity.status(409).build()
        return repository.findById(loginRequest.id).map { userEntity ->
            ResponseEntity.ok(userEntity)
        }.orElse(
            ResponseEntity.status(401).build()
        )
    }

    @GetMapping("/log")
    fun log(): String {
        return "hi"
    }
}
