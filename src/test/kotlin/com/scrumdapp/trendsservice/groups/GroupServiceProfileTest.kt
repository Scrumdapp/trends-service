package com.scrumdapp.trendsservice.groups

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.springframework.boot.test.context.runner.ApplicationContextRunner

class GroupServiceProfileTest {

    private val contextRunner = ApplicationContextRunner()
        .withPropertyValues(
            "group.service.url=http://localhost:3002",
            "group.service.fetch-endpoint=/groups/{groupId}/users",
            "spring.application.name=trends-service",
            "spring.profiles.default=prod"
        )
        .withUserConfiguration(
            MockGroupRequestService::class.java,
            GroupRequestServiceImpl::class.java
        )

    @Test
    fun `dev profile uses real service`() {
        contextRunner
            .withInitializer {
                it.environment.setActiveProfiles("dev")
            }
            .run { context ->
                assertEquals(1, context.getBeansOfType(GroupService::class.java).size)
                assertTrue(
                    context.getBean(GroupService::class.java) is GroupRequestServiceImpl
                )
            }
    }

    @Test
    fun `dev and requestmock profiles use mock service`() {
        contextRunner
            .withInitializer {
                it.environment.setActiveProfiles("dev", "requestmock")
            }
            .run { context ->
                assertEquals(2, context.getBeansOfType(GroupService::class.java).size)
                assertTrue(
                    context.getBean(GroupService::class.java) is MockGroupRequestService
                )
            }
    }

    @Test
    fun `prod profile uses real service`() {
        contextRunner
            .withInitializer {
                it.environment.setActiveProfiles("prod")
            }
            .run { context ->
                assertEquals(1, context.getBeansOfType(GroupService::class.java).size)
                assertTrue(
                    context.getBean(GroupService::class.java) is GroupRequestServiceImpl
                )
            }
    }

    @Test
    fun `prod and requestmock profiles use real service`() {
        contextRunner
            .withInitializer {
                it.environment.setActiveProfiles("prod", "requestmock")
            }
            .run { context ->
                assertEquals(1, context.getBeansOfType(GroupService::class.java).size)
                assertTrue(
                    context.getBean(GroupService::class.java) is GroupRequestServiceImpl
                )
            }
    }

    @Test
    fun `dev prod and requestmock profiles use real service`() {
        contextRunner
            .withInitializer {
                it.environment.setActiveProfiles("dev", "prod", "requestmock")
            }
            .run { context ->
                assertEquals(1, context.getBeansOfType(GroupService::class.java).size)
                assertTrue(
                    context.getBean(GroupService::class.java) is GroupRequestServiceImpl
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
                assertEquals(
                    listOf("prod"),
                    context.environment.defaultProfiles.toList()
                )
                assertEquals(1, context.getBeansOfType(GroupService::class.java).size)
                assertTrue(
                    context.getBean(GroupService::class.java) is GroupRequestServiceImpl
                )
            }
    }

    @Test
    fun `requestmock without dev uses real service`() {
        contextRunner
            .withInitializer {
                it.environment.setActiveProfiles("requestmock")
            }
            .run { context ->
                assertEquals(1, context.getBeansOfType(GroupService::class.java).size)
                assertTrue(
                    context.getBean(GroupService::class.java) is GroupRequestServiceImpl
                )
            }
    }
}