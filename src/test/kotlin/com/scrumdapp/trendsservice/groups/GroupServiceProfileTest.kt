
package com.scrumdapp.trendsservice.groups

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.springframework.boot.test.context.runner.ApplicationContextRunner

class GroupServiceProfileTest {

    private val contextRunner = ApplicationContextRunner()
        .withPropertyValues(
            "GROUP_SERVICE_URL=http://localhost:3000",
            "GROUP_FETCH_ENDPOINT=/groups/{groupId}/users",
            "spring.application.name=trends-service",
            "spring.profiles.default=prod"
        )
        .withUserConfiguration(
            MockGroupRequestService::class.java,
            GroupRequestServiceImpl::class.java
        )

    @Test
    fun `dev profile with mock enabled uses mock service`() {
        contextRunner
            .withInitializer {
                it.environment.setActiveProfiles("dev")
            }
            .withPropertyValues("USE_MOCK_SERVICE=true")
            .run { context ->
                val services = context.getBeansOfType(
                    GroupService::class.java
                )

                assertEquals(1, services.size)
                assertTrue(
                    services.values.first() is MockGroupRequestService
                )
            }
    }

    @Test
    fun `dev profile with mock disabled uses real service`() {
        contextRunner
            .withInitializer {
                it.environment.setActiveProfiles("dev")
            }
            .withPropertyValues("USE_MOCK_SERVICE=false")
            .run { context ->
                val services = context.getBeansOfType(
                    GroupService::class.java
                )

                assertEquals(1, services.size)
                assertTrue(
                    services.values.first() is GroupRequestServiceImpl
                )
            }
    }

    @Test
    fun `prod profile with mock enabled uses real service`() {
        contextRunner
            .withInitializer {
                it.environment.setActiveProfiles("prod")
            }
            .withPropertyValues("USE_MOCK_SERVICE=true")
            .run { context ->
                val services = context.getBeansOfType(
                    GroupService::class.java
                )

                assertEquals(1, services.size)
                assertTrue(
                    services.values.first() is GroupRequestServiceImpl
                )
            }
    }

    @Test
    fun `prod profile with mock disabled uses real service`() {
        contextRunner
            .withInitializer {
                it.environment.setActiveProfiles("prod")
            }
            .withPropertyValues("USE_MOCK_SERVICE=false")
            .run { context ->
                val services = context.getBeansOfType(
                    GroupService::class.java
                )

                assertEquals(1, services.size)
                assertTrue(
                    services.values.first() is GroupRequestServiceImpl
                )
            }
    }

    @Test
    fun `dev and prod profiles together use real service`() {
        contextRunner
            .withInitializer {
                it.environment.setActiveProfiles("dev", "prod")
            }
            .withPropertyValues("USE_MOCK_SERVICE=true")
            .run { context ->
                val services = context.getBeansOfType(
                    GroupService::class.java
                )

                assertEquals(1, services.size)
                assertTrue(
                    services.values.first() is GroupRequestServiceImpl
                )
            }
    }

    @Test
    fun `default profile uses real service`() {
        contextRunner
            .withInitializer {
                it.environment.setActiveProfiles()
            }
            .run { context ->
                val services = context.getBeansOfType(
                    GroupService::class.java
                )

                assertEquals(
                    listOf("prod"),
                    context.environment.defaultProfiles.toList()
                )
                assertEquals(1, services.size)
                assertTrue(
                    services.values.first() is GroupRequestServiceImpl
                )
            }
    }
}
