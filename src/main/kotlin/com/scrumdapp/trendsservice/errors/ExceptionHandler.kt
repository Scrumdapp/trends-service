package com.scrumdapp.trendsservice.errors

import org.slf4j.LoggerFactory
import org.springframework.beans.TypeMismatchException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.access.AccessDeniedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.WebRequest
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler

@RestControllerAdvice
class ExceptionHandler : ResponseEntityExceptionHandler() {
    private val log = LoggerFactory.getLogger(ExceptionHandler::class.java)

    @ExceptionHandler(ApiException::class)
    fun handleApiException(e: ApiException): ResponseEntity<Any> {
        if (e.error.status.is5xxServerError) log.error("Trends request failed", e)
        return respond(e.error.response(e.errors))
    }

    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDenied(): ResponseEntity<Any> = respond(ApiErrorCode.ACCESS_DENIED.response())

    @ExceptionHandler(Exception::class)
    fun handleUnexpectedException(e: Exception): ResponseEntity<Any> {
        log.error("Trends request failed", e)
        return respond(ApiErrorCode.INTERNAL_ERROR.response())
    }

    override fun handleMethodArgumentNotValid(
        ex: MethodArgumentNotValidException,
        headers: HttpHeaders,
        status: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? {
        val errors = ex.bindingResult.fieldErrors.map { ApiFieldError.invalid(it.field) }.distinct()
        val error = ApiErrorCode.VALIDATION_FAILED.response(errors, status.value())
        return handleExceptionInternal(ex, error, headers, status, request)
    }

    override fun handleTypeMismatch(
        ex: TypeMismatchException,
        headers: HttpHeaders,
        status: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? {
        if (ex is MethodArgumentTypeMismatchException) {
            val error = ApiErrorCode.VALIDATION_FAILED.response(listOf(ApiFieldError.invalid(ex.name)), status.value())
            return handleExceptionInternal(ex, error, headers, status, request)
        }
        return super.handleTypeMismatch(ex, headers, status, request)
    }

    override fun createResponseEntity(
        body: Any?,
        headers: HttpHeaders,
        statusCode: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any> {
        val response = body as? ApiExceptionResponse ?: frameworkError(statusCode).response(statusCode = statusCode.value())
        return respond(response, headers)
    }

    private fun respond(
        error: ApiExceptionResponse,
        headers: HttpHeaders = HttpHeaders.EMPTY,
    ): ResponseEntity<Any> =
        ResponseEntity.status(error.status)
            .headers(headers)
            .contentType(MediaType.APPLICATION_JSON)
            .body(error)

    private fun frameworkError(status: HttpStatusCode): ApiErrorCode = when (status.value()) {
        401 -> ApiErrorCode.AUTHENTICATION_REQUIRED
        403 -> ApiErrorCode.ACCESS_DENIED
        404 -> ApiErrorCode.PAGE_NOT_FOUND
        503 -> ApiErrorCode.SERVICE_UNAVAILABLE
        else -> if (status.is4xxClientError) ApiErrorCode.BAD_REQUEST else ApiErrorCode.INTERNAL_ERROR
    }
}
