package com.scrumdapp.trendsservice.security

import com.scrumdapp.passportplugin.filters.PassportAuthFilter
import com.scrumdapp.passportplugin.filters.usePassport
import com.scrumdapp.trendsservice.errors.ApiErrorCode
import com.scrumdapp.trendsservice.errors.forRequest
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.oauth2.jwt.JwtException
import org.springframework.security.web.SecurityFilterChain
import org.springframework.web.filter.OncePerRequestFilter
import tools.jackson.databind.ObjectMapper

@Configuration
class SecurityConfig(
    private val passportAuthFilter: PassportAuthFilter,
    private val objectMapper: ObjectMapper,
) {

    @Bean
    fun httpSecurityChain(http: HttpSecurity): SecurityFilterChain {
        http
            .csrf { it.disable() }
            .usePassport(passportAuthFilter)
            .addFilterBefore(PassportErrorFilter(::writeError), PassportAuthFilter::class.java)
            .exceptionHandling {
                it.authenticationEntryPoint { request, response, _ ->
                    writeError(request, response, ApiErrorCode.AUTHENTICATION_REQUIRED)
                }
                it.accessDeniedHandler { request, response, _ ->
                    writeError(request, response, ApiErrorCode.ACCESS_DENIED)
                }
            }
            .authorizeHttpRequests { it
                .requestMatchers(HttpMethod.GET, "/trends/grouptimeline/{groupId}").hasAnyAuthority("STUDENT", "COACH")
                .requestMatchers(HttpMethod.GET, "/groups/{groupId}/trends/{userId}/**").hasAnyAuthority("STUDENT", "COACH")
            }

        return http.build()
    }

    private fun writeError(request: HttpServletRequest, response: HttpServletResponse, error: ApiErrorCode) {
        response.status = error.status.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        if (error.status == HttpStatus.UNAUTHORIZED) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
        }
        objectMapper.writeValue(response.outputStream, error.response().forRequest(request))
    }

    private class PassportErrorFilter(
        private val writeError: (HttpServletRequest, HttpServletResponse, ApiErrorCode) -> Unit,
    ) : OncePerRequestFilter() {
        override fun doFilterInternal(
            request: HttpServletRequest,
            response: HttpServletResponse,
            filterChain: FilterChain,
        ) {
            if (request.getHeader(HttpHeaders.AUTHORIZATION) == "Bearer") {
                writeError(request, response, ApiErrorCode.INVALID_TOKEN)
                return
            }
            try {
                filterChain.doFilter(request, response)
            } catch (e: RuntimeException) {
                // The Passport plugin wraps JWT decoding failures in a RuntimeException.
                if (response.isCommitted || (e !is JwtException && e.cause !is JwtException)) throw e
                writeError(request, response, ApiErrorCode.INVALID_TOKEN)
            }
        }
    }
}
