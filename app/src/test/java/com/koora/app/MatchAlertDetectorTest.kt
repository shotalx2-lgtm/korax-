package com.koora.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchAlertDetectorTest {
    private fun snapshot(
        id: String = "match-1",
        homeScore: Int = 0,
        awayScore: Int = 0,
        status: String = "live"
    ) = MatchScoreSnapshot(
        id = id,
        homeTeam = "الأهلي",
        awayTeam = "الزمالك",
        homeScore = homeScore,
        awayScore = awayScore,
        status = status
    )

    @Test
    fun firstObservationDoesNotInventAnAlert() {
        assertTrue(MatchAlertDetector.detect(emptyMap(), listOf(snapshot(homeScore = 1))).isEmpty())
    }

    @Test
    fun higherHomeScoreCreatesOneGoalAlert() {
        val previous = mapOf("match-1" to snapshot())
        val alerts = MatchAlertDetector.detect(previous, listOf(snapshot(homeScore = 1)))
        assertEquals(1, alerts.size)
        assertEquals(listOf("الأهلي"), alerts.single().scoringTeams)
        assertEquals("هدف جديد • الأهلي", alerts.single().title)
    }

    @Test
    fun higherAwayScoreIdentifiesTheAwayTeam() {
        val previous = mapOf("match-1" to snapshot())
        val alerts = MatchAlertDetector.detect(previous, listOf(snapshot(awayScore = 1)))
        assertEquals(listOf("الزمالك"), alerts.single().scoringTeams)
    }

    @Test
    fun simultaneousScoreIncreaseIsReportedTogether() {
        val previous = mapOf("match-1" to snapshot())
        val alerts = MatchAlertDetector.detect(previous, listOf(snapshot(homeScore = 1, awayScore = 1)))
        assertEquals(listOf("الأهلي", "الزمالك"), alerts.single().scoringTeams)
    }

    @Test
    fun scoreDecreaseDoesNotCreateAGoalAlert() {
        val previous = mapOf("match-1" to snapshot(homeScore = 2))
        assertTrue(MatchAlertDetector.detect(previous, listOf(snapshot(homeScore = 1))).isEmpty())
    }

    @Test
    fun finishedMatchDoesNotCreateALiveAlert() {
        val previous = mapOf("match-1" to snapshot())
        assertTrue(MatchAlertDetector.detect(previous, listOf(snapshot(homeScore = 1, status = "finished"))).isEmpty())
    }

    @Test
    fun nonLiveToLiveTransitionDoesNotCreateAnAlert() {
        val previous = mapOf("match-1" to snapshot(status = "scheduled"))
        assertTrue(MatchAlertDetector.detect(previous, listOf(snapshot(homeScore = 1, status = "live"))).isEmpty())
    }
}
