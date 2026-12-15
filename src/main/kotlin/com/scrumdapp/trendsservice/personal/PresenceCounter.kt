package com.scrumdapp.trendsservice.personal

import com.scrumdapp.trendsservice.presencetimeline.dto.Presence
import com.scrumdapp.trendsservice.personal.dto.PresenceStats

internal class PresenceCounter {
    private var onTime = 0
    private var delayed = 0
    private var absent = 0
    private var sick = 0
    private var noData = 0

    fun add(code: Int?) {
        when (Presence.fromCode(code ?: -1)?.name) {
            "ON_TIME" -> onTime++
            "ONLINE" -> onTime++
            "LATE" -> delayed++
            "VERIFIED_LATE" -> delayed++
            "ABSENT" -> absent++
            "VERIFIED_ABSENT" -> absent++
            "SICK" -> sick++
            else -> noData++
        }
    }

    fun toDto() = PresenceStats(
        onTime = onTime,
        delayed = delayed,
        absent = absent,
        sick = sick,
        noData = noData,
    )
}