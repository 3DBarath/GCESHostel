package com.barath.gceshostel.data.model.update

import kotlinx.serialization.Serializable

@Serializable
data class UpdateConfigResponse(
    val min_required_minor: String
)
