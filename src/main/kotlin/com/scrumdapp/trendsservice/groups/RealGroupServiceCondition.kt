package com.scrumdapp.trendsservice.groups

import org.springframework.context.annotation.Condition
import org.springframework.context.annotation.ConditionContext
import org.springframework.core.env.Profiles
import org.springframework.core.type.AnnotatedTypeMetadata

class RealGroupServiceCondition : Condition {

    override fun matches(
        context: ConditionContext,
        metadata: AnnotatedTypeMetadata
    ): Boolean {

        val environment = context.environment

        val isDev = environment.acceptsProfiles(
            Profiles.of("dev & !prod")
        )

        val useMock = environment.getProperty(
            "USE_MOCK_SERVICE",
            Boolean::class.java,
            false
        )

        return !(isDev && useMock)
    }
}