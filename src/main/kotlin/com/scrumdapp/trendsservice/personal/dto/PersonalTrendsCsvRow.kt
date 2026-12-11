package com.scrumdapp.trendsservice.personal.dto

import java.time.LocalDate
import java.time.LocalTime

data class PersonalTrendsCsvRow(
    val date: LocalDate,
    val startTime: LocalTime,
    val sessionName: String?,
    val presence: Int?,
    val stars: Int?,
    val impediment: String?,
    val comment: String?
)
