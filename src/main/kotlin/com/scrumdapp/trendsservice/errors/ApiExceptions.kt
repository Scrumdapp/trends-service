package com.scrumdapp.trendsservice.errors

open class ApiException(
    val error: ApiErrorCode,
    message: String? = null,
    val errors: List<ApiFieldError>? = null,
) : RuntimeException(message)

class UserNotFoundException(message: String? = null) : ApiException(ApiErrorCode.USER_NOT_FOUND, message)

class ForbiddenException(message: String? = null) : ApiException(ApiErrorCode.ACCESS_DENIED, message)

class BadRequestException(message: String? = null) : ApiException(ApiErrorCode.BAD_REQUEST, message)

class ServerFaultException(message: String? = null) : ApiException(ApiErrorCode.INTERNAL_ERROR, message)

class ValidationFailedException(errors: List<ApiFieldError>) :
    ApiException(ApiErrorCode.VALIDATION_FAILED, errors = errors)
