package com.scrumdapp.trendsservice.presencetimeline

import com.scrumdapp.trendsservice.checkpoints.Checkpoint
import com.scrumdapp.trendsservice.personal.dto.PersonalTrendsCsvRow
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDate

interface PresenceTimelineRepository : JpaRepository<Checkpoint, Long> {
    @Query("""
        SELECT
            new com.scrumdapp.trendsservice.presencetimeline.UnprocessedTimelineItem(
                cp.groupUserId,
                cp.checkpointSession.createdDate,
                cp.checkpointSession.startTime,
                cp.checkpointSession.id,
                cp.checkpointSession.name,
                cp.presence,
                cp.stars
            )
        FROM Checkpoint cp
            WHERE cp.checkpointSession.groupId = :groupId
                AND cp.checkpointSession.createdDate >= :from
                AND cp.checkpointSession.createdDate <= :to
            ORDER BY cp.checkpointSession.createdDate, cp.checkpointSession.startTime
    """)
    fun getTimelinePresences(
        @Param("groupId") groupId: Long,
        @Param("from") from: LocalDate,
        @Param("to") to: LocalDate
    ): List<UnprocessedTimelineItem>

    // PostgreSQL needs the cast to resolve the type of the parameter in the null check.
    @Query("""
        SELECT new com.scrumdapp.trendsservice.personal.dto.PersonalTrendsCsvRow(
            cp.checkpointSession.createdDate,
            cp.checkpointSession.startTime,
            cp.checkpointSession.name,
            cp.presence,
            cp.stars,
            cp.impediment,
            cp.comment
        )
        FROM Checkpoint cp
        WHERE cp.checkpointSession.groupId = :groupId
            AND cp.groupUserId = :userId
            AND (CAST(:fromDate AS LocalDate) IS NULL OR cp.checkpointSession.createdDate >= :fromDate)
            AND cp.checkpointSession.createdDate <= :toDate
        ORDER BY cp.checkpointSession.createdDate, cp.checkpointSession.startTime, cp.id
    """)
    fun getPersonalCheckpointExports(
        @Param("groupId") groupId: Long,
        @Param("userId") userId: Long,
        @Param("fromDate") fromDate: LocalDate?,
        @Param("toDate") toDate: LocalDate
    ): List<PersonalTrendsCsvRow>

    @Query("""
        SELECT MIN(cp.checkpointSession.createdDate)
        FROM Checkpoint cp
        WHERE cp.checkpointSession.groupId = :groupId
            AND cp.groupUserId = :userId
            AND cp.checkpointSession.createdDate <= :today
    """)
    fun getFirstPersonalCheckpointDate(
        @Param("groupId") groupId: Long,
        @Param("userId") userId: Long,
        @Param("today") today: LocalDate,
    ): LocalDate?
}
