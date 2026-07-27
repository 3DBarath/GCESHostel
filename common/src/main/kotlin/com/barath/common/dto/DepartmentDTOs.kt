package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class DepartmentDTO(
    val code: String,
    val name: String
)

@Serializable
data class AddDepartmentRequest(
    val code: String,
    val name: String
)
