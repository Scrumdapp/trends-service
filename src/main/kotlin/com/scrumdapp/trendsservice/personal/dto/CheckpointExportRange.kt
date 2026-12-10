package com.scrumdapp.trendsservice.personal.dto

import org.springframework.format.annotation.DateTimeFormat
import java.time.LocalDate

class CheckpointExportRange {
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    var fromDate: LocalDate? = null

    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    var toDate: LocalDate? = null
}
