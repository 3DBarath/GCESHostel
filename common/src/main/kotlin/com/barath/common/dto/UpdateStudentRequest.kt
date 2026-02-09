package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class UpdateStudentRequest(
    val targetId: String,
    val newYear: Int? = null,
    val newDept: String? = null,
    val newGender: String? = null
)
