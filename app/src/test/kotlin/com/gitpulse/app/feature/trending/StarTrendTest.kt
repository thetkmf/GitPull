package com.gitpulse.app.feature.trending

import com.gitpulse.app.data.model.TrendingRepo
import com.gitpulse.app.data.model.TrendingSince
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StarTrendTest {

    private val today = LocalDate.of(2026, 12, 25)

    private fun sampleRepo(totalStars: Int = 10_000, starsInPeriod: Int = 100) = TrendingRepo(
        fullName = "owner/sample",
        owner = "owner",
        name = "sample",
        description = "sample repo",
        language = "Kotlin",
        languageColorHex = "#A97BFF",
        totalStars = totalStars,
        forks = 100,
        starsInPeriod = starsInPeriod,
        url = "https://github.com/owner/sample",
        avatarUrl = "",
        rank = 1
    )

    @Test
    fun noSnapshots_fallsBackToEstimate() {
        val trend = buildWeeklyStarTrend(sampleRepo(), TrendingSince.DAILY, today)

        assertTrue(trend.isEstimated)
        assertEquals(7, trend.points.size)
        assertEquals(10_000, trend.endStars)
        assertEquals(700, trend.weeklyGain)
        assertEquals(10_000, trend.points.last().cumulativeStars)
        assertTrue(trend.points.last().isToday)
        assertTrue(trend.sourceLabel.contains("估算"))
    }

    @Test
    fun singleSnapshot_isNotEnoughForRealTrend() {
        val trend = buildWeeklyStarTrend(
            sampleRepo(),
            TrendingSince.WEEKLY,
            today,
            snapshots = listOf(StarSnapshot(today, 10_000))
        )

        assertTrue(trend.isEstimated)
    }

    @Test
    fun snapshotsInWindow_buildInterpolatedRealTrend() {
        val snapshots = listOf(
            StarSnapshot(today.minusDays(3), 1_000),
            StarSnapshot(today, 1_300)
        )

        val trend = buildWeeklyStarTrend(sampleRepo(), TrendingSince.DAILY, today, snapshots)

        assertFalse(trend.isEstimated)
        assertEquals(listOf(700, 800, 900, 1000, 1100, 1200, 1300), trend.points.map { it.cumulativeStars })
        assertEquals(700, trend.startStars)
        assertEquals(1_300, trend.endStars)
        assertEquals(600, trend.weeklyGain)
        assertTrue(trend.hasGainData)
        assertEquals("基于本地 2 天真实 Star 快照", trend.sourceLabel)
        assertEquals(listOf("12/19", "12/20", "12/21", "12/22", "12/23", "12/24", "12/25"), trend.points.map { it.dateLabel })
    }

    @Test
    fun flatSnapshots_produceFlatRealTrend() {
        val snapshots = listOf(
            StarSnapshot(today.minusDays(2), 2_000),
            StarSnapshot(today, 2_000)
        )

        val trend = buildWeeklyStarTrend(sampleRepo(), TrendingSince.WEEKLY, today, snapshots)

        assertFalse(trend.isEstimated)
        assertTrue(trend.points.all { it.cumulativeStars == 2_000 })
        assertEquals(0, trend.weeklyGain)
        assertFalse(trend.hasGainData)
    }

    @Test
    fun snapshotsOutsideWindow_areIgnored() {
        val snapshots = listOf(
            StarSnapshot(today.minusDays(10), 500),
            StarSnapshot(today, 1_300)
        )

        val trend = buildWeeklyStarTrend(sampleRepo(), TrendingSince.DAILY, today, snapshots)

        assertTrue(trend.isEstimated)
    }
}
