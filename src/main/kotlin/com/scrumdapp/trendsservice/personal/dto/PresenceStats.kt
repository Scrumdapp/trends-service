package com.scrumdapp.trendsservice.personal.dto

import com.fasterxml.jackson.annotation.JsonProperty

data class PresenceStats(
    @JsonProperty("on_time")
    val onTime: Int,

    val delayed: Int,

    val absent: Int,

    val sick: Int,

    @JsonProperty("no_data")
    val noData: Int
)