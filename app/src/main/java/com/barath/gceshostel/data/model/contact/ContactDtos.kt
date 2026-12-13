package com.barath.gceshostel.data.model.contact

import kotlinx.serialization.Serializable

/** Server: GET/PUT /api/student/contact. */
@Serializable
data class StudentContactDto(
    val phoneNumber: String? = null,
    val required: Boolean = false
)

@Serializable
data class PhoneRequestDto(val phoneNumber: String)
