package com.scrumdapp.trendsservice.personal

import com.scrumdapp.trendsservice.presencetimeline.dto.Presence
import org.openpdf.pdf.ITextRenderer
import org.springframework.web.util.HtmlUtils
import java.awt.BasicStroke
import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.Arc2D
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Base64
import java.util.Locale
import java.util.ResourceBundle
import javax.imageio.ImageIO

internal data class AttendanceCheckpoint(val date: LocalDate, val sessionName: String?, val presence: Int?)

internal class AttendancePdfReport(
    fromDate: LocalDate?,
    toDate: LocalDate?,
    requestedLocale: Locale,
    checkpoints: List<AttendanceCheckpoint>,
) {
    private val locale = if (requestedLocale.language == "nl") Locale.forLanguageTag("nl") else Locale.ENGLISH
    private val labels = ResourceBundle.getBundle(
        "attendance.report",
        locale,
        ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES)
    )
    private val percentageFormat = NumberFormat.getPercentInstance(locale).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }
    private val exportTimeFormat = DateTimeFormatter.ofPattern("dd-MM-uuuu, HH:mm (z)", locale)
    private val byName = checkpoints.groupBy(
        { it.sessionName?.takeUnless(String::isBlank) },
        { Status.fromPresence(it.presence) }
    )
    private val byDay = checkpoints.groupBy({ it.date }, { Status.fromPresence(it.presence) })
    private val reportStart = fromDate ?: byDay.keys.minOrNull()
    private val reportEnd = toDate ?: byDay.keys.maxOrNull()
    private val statusCounts = byDay.values.asSequence().flatten().groupingBy { it }.eachCount()
    private val total = checkpoints.size

    fun toPdf(userName: String, exportedAt: ZonedDateTime): ByteArray =
        ByteArrayOutputStream().use { output ->
            val renderer = ITextRenderer()
            renderer.setDocumentFromString(toXhtml(userName, exportedAt))
            renderer.layout()
            renderer.createPDF(output)
            output.toByteArray()
        }

    private fun toXhtml(userName: String, exportedAt: ZonedDateTime): String {
        val daysPresent = byDay.values.count { statuses -> statuses.any { it.present } }
        val values = mapOf(
            "lang" to locale.language,
            "userName" to userName.escapeXml(),
            "period" to period(),
            "exportedAt" to exportedAt.format(exportTimeFormat).escapeXml(),
            "attendancePercentage" to percentage(daysPresent, byDay.size),
            "daysPresent" to daysPresent.toString(),
            "totalDays" to byDay.size.toString(),
            "checkpointCount" to total.toString(),
            "totalPercentage" to percentage(total, total),
            "chartSrc" to chartSrc(),
            "statusRows" to statusRows(),
            "checkpointRows" to checkpointRows(),
            "weekRows" to weekRows(),
        )
        return placeholder.replace(template) { match ->
            val token = match.groupValues[1]
            values[token] ?: label(token)
        }
    }

    private fun period(): String = when {
        reportStart != null && reportEnd != null -> dateRange(reportStart, reportEnd, dateFormat)
        reportStart != null -> "${label("periodFrom")} ${reportStart.format(dateFormat)}"
        reportEnd != null -> "${label("periodUntil")} ${reportEnd.format(dateFormat)}"
        else -> label("periodAll")
    }

    private fun statusRows(): String = buildString {
        Status.entries.forEachIndexed { index, status ->
            val count = statusCounts.getOrDefault(status, 0)
            append("<tr${stripe(index)}><td class=\"swatch ${status.cssClass}\"></td>")
            append("<th scope=\"row\" class=\"left\">${label(status.labelKey)}</th>")
            append("<td>$count</td><td>${percentage(count, total)}</td></tr>")
        }
    }

    private fun checkpointRows(): String = buildString {
        if (byName.isEmpty()) {
            append("<tr><td colspan=\"11\">${label("noCheckpoints")}</td></tr>")
        }
        byName.entries.forEachIndexed { index, (name, statuses) ->
            val counts = statuses.groupingBy { it }.eachCount()
            val checkpointTotal = statuses.size
            val present = statuses.count { it.present }
            val recorded = checkpointTotal - counts.getOrDefault(Status.NO_DATA, 0)
            val displayName = name?.escapeXml() ?: label("unnamedCheckpoint")
            append("<tr${stripe(index)}><th scope=\"row\">$displayName</th>")
            Status.entries.forEach { append("<td>${counts.getOrDefault(it, 0)}</td>") }
            append("<td>$checkpointTotal</td><td class=\"strong\">${percentage(present, recorded)}</td></tr>")
        }
    }

    private fun weekRows(): String = buildString {
        if (reportStart == null || reportEnd == null) {
            append("<tr><td class=\"no-checkpoint\" colspan=\"6\">${label("noCheckpoints")}</td></tr>")
            return@buildString
        }

        var nextMonday = reportStart.with(weekStart)
        val lastMonday = reportEnd.with(weekStart)
        for (monday in byDay.keys.map { it.with(weekStart) }.toSortedSet()) {
            if (nextMonday < monday) appendEmptyWeeks(nextMonday, monday.minusWeeks(1))
            appendWeek(monday)
            if (monday == lastMonday) return@buildString
            nextMonday = monday.plusWeeks(1)
        }
        appendEmptyWeeks(nextMonday, lastMonday)
    }

    private fun StringBuilder.appendWeek(monday: LocalDate) {
        val friday = monday.plusDays(4)
        appendWeekHeader(weekName(monday), dateRange(monday, friday, weekDateFormat))
        for (offset in 0L..4L) {
            val statuses = byDay[monday.plusDays(offset)]
            val status = statuses?.let { weeklyPriority.firstOrNull(it::contains) ?: Status.NO_DATA }
            val cssClass = status?.cssClass ?: "no-checkpoint"
            val text = if (status == null || status == Status.NO_DATA) "-" else label(status.labelKey)
            append("<td class=\"$cssClass\">$text</td>")
        }
        append("</tr>")
    }

    private fun StringBuilder.appendEmptyWeeks(firstMonday: LocalDate, lastMonday: LocalDate) {
        if (firstMonday > lastMonday) return
        if (firstMonday == lastMonday) {
            appendWeek(firstMonday)
            return
        }
        val through = label("through")
        val lastFriday = lastMonday.plusDays(4)
        appendWeekHeader(
            "${weekName(firstMonday)} $through ${weekName(lastMonday)}",
            dateRange(firstMonday, lastFriday, dateFormat)
        )
        append("<td class=\"no-checkpoint\" colspan=\"5\">${label("noCheckpoints")}</td></tr>")
    }

    private fun StringBuilder.appendWeekHeader(week: String, dates: String) {
        append("<tr><th scope=\"row\">$week<span class=\"week-dates\">$dates</span></th>")
    }

    private fun dateRange(from: LocalDate, to: LocalDate, formatter: DateTimeFormatter) =
        "${from.format(formatter)} ${label("through")} ${to.format(formatter)}"

    private fun weekName(monday: LocalDate) =
        "${label("weekLabel")} ${monday.get(WeekFields.ISO.weekOfWeekBasedYear())}, ${monday.get(WeekFields.ISO.weekBasedYear())}"

    private fun chartSrc(): String {
        val image = BufferedImage(600, 600, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            graphics.stroke = BasicStroke(3f)
            if (total == 0) {
                graphics.color = Color(0xF3F5F6)
                graphics.drawOval(60, 60, 480, 480)
            } else {
                var angle = 90.0
                for (status in Status.entries) {
                    val count = statusCounts.getOrDefault(status, 0)
                    if (count == 0) continue
                    graphics.color = status.color
                    if (count == total) {
                        graphics.fillOval(60, 60, 480, 480)
                    } else {
                        val sweep = 360.0 * count / total
                        val slice = Arc2D.Double(60.0, 60.0, 480.0, 480.0, angle, -sweep, Arc2D.PIE)
                        graphics.fill(slice)
                        graphics.color = Color.WHITE
                        graphics.draw(slice)
                        angle -= sweep
                    }
                }
            }
        } finally {
            graphics.dispose()
        }
        val output = ByteArrayOutputStream()
        ImageIO.write(image, "png", output)
        return "data:image/png;base64,${Base64.getEncoder().encodeToString(output.toByteArray())}"
    }

    private fun label(key: String) = labels.getString(key).escapeXml()
    private fun percentage(count: Int, denominator: Int) =
        if (denominator == 0) "—" else percentageFormat.format(count.toDouble() / denominator).escapeXml()

    private fun stripe(index: Int) = if (index % 2 == 0) " class=\"stripe\"" else ""

    private fun String.escapeXml() = HtmlUtils.htmlEscape(replace(invalidXmlCharacters, "\uFFFD"), "UTF-8")

    private enum class Status(
        val presence: Presence?,
        val cssClass: String,
        val labelKey: String,
        val color: Color,
        val present: Boolean = false,
    ) {
        ON_TIME(Presence.ON_TIME, "on-time", "onTime", Color(0xB7BD25), present = true),
        ONLINE(Presence.ONLINE, "online", "online", Color(0xD3859A), present = true),
        LATE(Presence.LATE, "late", "late", Color(0x9C5723), present = true),
        LATE_REASON(Presence.VERIFIED_LATE, "late-reason", "lateReason", Color(0xFB8119), present = true),
        ABSENT(Presence.ABSENT, "absent", "absent", Color(0xC23828)),
        ABSENT_REASON(Presence.VERIFIED_ABSENT, "absent-reason", "absentReason", Color(0xFF6C62)),
        SICK(Presence.SICK, "sick", "sick", Color(0x83A699)),
        NO_DATA(null, "no-data", "noData", Color(0xAA9B86));

        companion object {
            private val byCode = entries.associateBy { it.presence?.code }
            fun fromPresence(code: Int?) = byCode[code] ?: NO_DATA
        }
    }

    private companion object {
        val template = checkNotNull(AttendancePdfReport::class.java.getResource("/attendance/scrumdapp-attendance.html"))
            .readText(Charsets.UTF_8)
        val placeholder = Regex("""\{\{([A-Za-z][A-Za-z0-9]*)}}""")
        val invalidXmlCharacters = Regex("""[^\u0009\u000A\u000D\u0020-\uD7FF\uE000-\uFFFD\x{10000}-\x{10FFFF}]""")
        val dateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-uuuu")
        val weekDateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM")
        val weekStart = TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)
        val weeklyPriority = listOf(
            Status.ON_TIME, Status.ONLINE, Status.LATE_REASON, Status.LATE,
            Status.SICK, Status.ABSENT_REASON, Status.ABSENT, Status.NO_DATA
        )
    }
}
