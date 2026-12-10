package com.scrumdapp.trendsservice.personal.dto

import com.fasterxml.jackson.annotation.JsonFormat
import com.fasterxml.jackson.annotation.JsonProperty
import java.time.LocalDate

data class PersonalTrendsExportDates(
    @get:JsonProperty("starting_date")
    @get:JsonFormat(shape = JsonFormat.Shape.STRING)
    val startingDate: LocalDate?,
)
