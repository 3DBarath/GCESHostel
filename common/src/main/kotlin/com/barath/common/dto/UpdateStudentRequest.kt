package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class UpdateStudentRequest(
    val targetId: String,
    val newYear: Int? = null,
    val newDept: String? = null,
    val newGender: String? = null,
    val newRegisterNumber: String? = null,  // admin sets this when university issues it
    val newEmail: String? = null,
    val scheme75: Boolean? = null
)
