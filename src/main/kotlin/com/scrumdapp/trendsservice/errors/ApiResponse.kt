package com.scrumdapp.trendsservice.errors

import com.fasterxml.jackson.annotation.JsonInclude
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.server.PathContainer
import org.springframework.web.util.pattern.PathPatternParser

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ApiExceptionResponse(
    val status: Int,
    val code: String,
    val titleTranslationKey: String,
    val descriptionTranslationKey: String,
    val errors: List<ApiFieldError>? = null,
)

data class ExportErrorResponse(val status: Int, val code: String, val translationKey: String)

private val exportPath = PathPatternParser.defaultInstance.parse(
    "/groups/{groupId}/trends/users/{userId}/export/{format:csv|pdf|dates}"
)

internal fun ApiExceptionResponse.forRequest(request: HttpServletRequest?): Any {
    if (request == null) return this

    val path = PathContainer.parsePath(request.requestURI.removePrefix(request.contextPath))
    if (!exportPath.matches(path)) return this

    return ExportErrorResponse(status, code, errors?.firstOrNull()?.translationKey ?: descriptionTranslationKey)
}

data class ApiFieldError(val field: String, val translationKey: String) {
    companion object {
        fun invalid(field: String) = ApiFieldError(
            field,
            when (field) {
                "userId" -> "errors.validation.userId.invalid"
                "fromDate" -> "errors.validation.trends.fromDate.invalid"
                "toDate" -> "errors.validation.trends.toDate.invalid"
                "lang" -> "errors.validation.lang.invalid"
                else -> "errors.validation.failed.description"
            }
        )
    }
}

enum class ApiErrorCode(val status: HttpStatus, private val translationKey: String) {
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "errors.generic.badRequest"),
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "errors.validation.failed"),
    AUTHENTICATION_REQUIRED(HttpStatus.UNAUTHORIZED, "errors.generic.authenticationRequired"),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "errors.generic.invalidToken"),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "errors.generic.accessDenied"),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "errors.user.notFound"),
    PAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "errors.generic.notFound"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "errors.generic.internal"),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "errors.generic.serviceUnavailable");

    fun response(errors: List<ApiFieldError>? = null, statusCode: Int = status.value()) =
        ApiExceptionResponse(statusCode, name, "$translationKey.title", "$translationKey.description", errors)
}
