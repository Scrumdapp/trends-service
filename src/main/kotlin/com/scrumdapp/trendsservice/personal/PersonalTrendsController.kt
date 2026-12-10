package com.scrumdapp.trendsservice.personal

import com.scrumdapp.passportplugin.annotations.groupAccess.IsInGroup
import com.scrumdapp.passportplugin.annotations.passportController.Passport
import com.scrumdapp.passportplugin.jwt.PassportContent
import com.scrumdapp.trendsservice.errors.ApiFieldError
import com.scrumdapp.trendsservice.errors.BadRequestException
import com.scrumdapp.trendsservice.errors.ForbiddenException
import com.scrumdapp.trendsservice.errors.ValidationFailedException
import com.scrumdapp.trendsservice.personal.dto.CheckpointExportRange
import com.scrumdapp.trendsservice.personal.dto.MonthlyPresenceSummary
import com.scrumdapp.trendsservice.personal.dto.PersonalTrendsExportDates
import com.scrumdapp.trendsservice.personal.dto.PersonalTrendsSummary
import com.scrumdapp.trendsservice.personal.dto.PresencePeriodSummary
import com.scrumdapp.trendsservice.personal.dto.StarsTrendSummary
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.CacheControl
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

@RestController
@RequestMapping("/groups/{groupId}/trends/users/{userId}")
class PersonalTrendsController (
    val personalTrendsService: PersonalTrendsService
) {

    @IsInGroup
    @GetMapping("/summary")
    fun getPersonalTrendsSummary(
        @PathVariable groupId: Long,
        @PathVariable("userId") userIdStr: String,
        @Passport passport: PassportContent,
    ): PersonalTrendsSummary {
        val userId = resolvePersonalTrendsUserId(userIdStr, passport)

        return personalTrendsService.getSummary(groupId, userId)
    }

    @IsInGroup
    @GetMapping("/mood")
    fun getPersonalTrendsMood(
        @PathVariable groupId: Long,
        @PathVariable("userId") userIdStr: String,
        @RequestParam("fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) fromDate: LocalDate?,
        @RequestParam("toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) toDate: LocalDate?,
        @Passport passport: PassportContent,
    ): StarsTrendSummary {
        val userId = resolvePersonalTrendsUserId(userIdStr, passport)

        if (fromDate == null) throw BadRequestException(message="Missing query parameter 'from'")

        if (toDate == null) throw BadRequestException(message="Missing query parameter 'to'")

        return personalTrendsService.getMood(groupId, userId, fromDate, toDate)
    }

    @IsInGroup
    @GetMapping("/calendar")
    fun getMonthlyPresence(
        @PathVariable groupId: Long,
        @PathVariable("userId") userIdStr: String,
        @RequestParam month: YearMonth,
        @Passport passport: PassportContent,
    ): MonthlyPresenceSummary {
        val userId = resolvePersonalTrendsUserId(userIdStr, passport)

        return personalTrendsService.getMonthlyPresence(userId, groupId, month)
    }

    @IsInGroup
    @GetMapping("/period")
    fun getPresencePeriod(
        @PathVariable groupId: Long,
        @PathVariable("userId") userIdStr: String,
        @RequestParam("fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) fromDate: LocalDate?,
        @RequestParam("toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) toDate: LocalDate?,
        @Passport passport: PassportContent,
    ): PresencePeriodSummary {
        val userId = resolvePersonalTrendsUserId(userIdStr, passport)

        if (fromDate == null) throw BadRequestException(message="Missing query parameter 'from'")

        if (toDate == null) throw BadRequestException(message="Missing query parameter 'to'")

        return personalTrendsService.getPresencePeriod(userId, groupId, fromDate, toDate)
    }

    @IsInGroup
    @GetMapping("/export/csv")
    fun getExportCsv(
        @PathVariable groupId: Long,
        @PathVariable("userId") userIdStr: String,
        @ModelAttribute range: CheckpointExportRange,
        @Passport passport: PassportContent,
        @AuthenticationPrincipal jwt: Jwt,
    ): ResponseEntity<ByteArray> {
        val userId = resolvePersonalTrendsUserId(userIdStr, passport)
        val csv = personalTrendsService.getExportCsv(jwt, userId, groupId, range.fromDate, range.toDate)
        return download("scrumdapp-export.csv", MediaType("text", "csv", Charsets.UTF_8), csv.toByteArray(Charsets.UTF_8))
    }

    @IsInGroup
    @GetMapping("/export/pdf")
    fun getExportPdf(
        @PathVariable groupId: Long,
        @PathVariable("userId") userIdStr: String,
        @ModelAttribute range: CheckpointExportRange,
        @RequestParam("lang", defaultValue = "en") lang: String,
        @Passport passport: PassportContent,
        @AuthenticationPrincipal jwt: Jwt,
    ): ResponseEntity<ByteArray> {
        val userId = resolvePersonalTrendsUserId(userIdStr, passport)
        val locale = when (lang.trim().lowercase()) {
            "", "en" -> Locale.ENGLISH
            "nl" -> Locale.forLanguageTag("nl")
            else -> throw ValidationFailedException(listOf(ApiFieldError.invalid("lang")))
        }
        val pdf = personalTrendsService.getExportPdf(jwt, userId, groupId, range.fromDate, range.toDate, locale)
        return download("scrumdapp-summary.pdf", MediaType.APPLICATION_PDF, pdf)
    }

    @IsInGroup
    @GetMapping("/export/dates")
    fun getExportDates(
        @PathVariable groupId: Long,
        @PathVariable("userId") userIdStr: String,
        @Passport passport: PassportContent,
        @AuthenticationPrincipal jwt: Jwt,
    ): ResponseEntity<PersonalTrendsExportDates> {
        val userId = resolvePersonalTrendsUserId(userIdStr, passport)
        val dates = personalTrendsService.getExportDates(jwt, userId, groupId)
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(dates)
    }

    @IsInGroup
    @GetMapping(
        path = ["/export/csv", "/export/pdf", "/export/dates"],
        headers = ["X-Scrumdapp-Check-Export-Access=true"]
    )
    fun checkExportAccess(
        @PathVariable groupId: Long,
        @PathVariable("userId") userIdStr: String,
        @Passport passport: PassportContent,
        @AuthenticationPrincipal jwt: Jwt,
    ): ResponseEntity<Void> {
        val userId = resolvePersonalTrendsUserId(userIdStr, passport)
        personalTrendsService.getExportUser(jwt, groupId, userId)
        return ResponseEntity.noContent().build()
    }

    private fun download(filename: String, contentType: MediaType, body: ByteArray): ResponseEntity<ByteArray> {
        val disposition = ContentDisposition.attachment().filename(filename).build()
        return ResponseEntity.ok()
            .contentType(contentType)
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
            .cacheControl(CacheControl.noStore())
            .body(body)
    }

    private fun resolvePersonalTrendsUserId(userIdStr: String, passport: PassportContent): Long {
        val userId = if (userIdStr == "@me") {
            passport.userId
        } else {
            userIdStr.toLongOrNull() ?: throw ValidationFailedException(listOf(ApiFieldError.invalid("userId")))
        }
        if (passport.userId != userId && !passport.roles.contains("COACH")) {
            throw ForbiddenException(message = "You can only see your own personal trends")
        }
        return userId
    }
}
