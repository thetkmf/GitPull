package com.gitpulse.app.feature.trending

import com.gitpulse.app.data.model.TrendingRepo
import com.gitpulse.app.data.model.TrendingSince
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import kotlin.random.Random

data class StarTrendPoint(
    val dateLabel: String,
    val cumulativeStars: Int,
    val isToday: Boolean
)

/** 某仓库某一天记录的 Star 总数快照（来自本地 Star 历史表） */
data class StarSnapshot(
    val date: LocalDate,
    val stars: Int
)

data class WeeklyStarTrend(
    val points: List<StarTrendPoint>,
    val weeklyGain: Int,
    val startStars: Int,
    val endStars: Int,
    val hasGainData: Boolean,
    val sourceLabel: String,
    /** true 表示曲线来自本地真实快照；false 表示按 Trending 周期新增推算的估算值 */
    val isEstimated: Boolean = true
)

const val TREND_DAYS = 7
private val dayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("M/d")

/**
 * 生成最近 7 天的 Star 上升曲线。
 *
 * 数据来源优先级：
 * 1. 本地每日 Star 快照（[snapshots]）：窗口内至少有 2 天记录时使用真实数据，
 *    已知日期取实际值，缺失日期在相邻快照之间线性插值，首尾之外按平均日增速外推；
 * 2. GitHub Trending 的“周期新增 Star”：GitHub 未开放按天的 Star 历史接口，
 *    本周榜（WEEKLY）直接使用周新增数，今日榜 / 本月榜按日均增速折算到 7 天并标注为“估算”。
 *    每天的分布由仓库名做确定性伪随机，保证同一仓库每次渲染的曲线一致。
 */
fun buildWeeklyStarTrend(
    repo: TrendingRepo,
    since: TrendingSince,
    today: LocalDate = LocalDate.now(),
    snapshots: List<StarSnapshot> = emptyList()
): WeeklyStarTrend {
    buildRealTrendFromSnapshots(repo, today, snapshots)?.let { return it }
    return buildEstimatedWeeklyTrend(repo, since, today)
}

private fun buildEstimatedWeeklyTrend(
    repo: TrendingRepo,
    since: TrendingSince,
    today: LocalDate
): WeeklyStarTrend {
    val periodStars = repo.starsInPeriod.coerceAtLeast(0)
    val totalStars = repo.totalStars.coerceAtLeast(0)
    val rawWeeklyGain = when (since) {
        TrendingSince.DAILY -> periodStars * TREND_DAYS
        TrendingSince.WEEKLY -> periodStars
        TrendingSince.MONTHLY -> (periodStars * TREND_DAYS / 30.0).roundToInt()
    }
    val weeklyGain = rawWeeklyGain.coerceAtMost(totalStars)
    val hasGainData = periodStars > 0 && weeklyGain > 0
    val startStars = totalStars - weeklyGain

    val increments = if (hasGainData) {
        distributeWeeklyGain(gain = weeklyGain, seed = repo.fullName.hashCode())
    } else {
        List(TREND_DAYS) { 0 }
    }

    var running = startStars
    val points = increments.mapIndexed { index, increment ->
        running += increment
        val date = today.minusDays((TREND_DAYS - 1 - index).toLong())
        StarTrendPoint(
            dateLabel = date.format(dayFormatter),
            cumulativeStars = running,
            isToday = index == TREND_DAYS - 1
        )
    }

    val sourceLabel = when {
        !hasGainData -> "暂无可用的新增 Star 数据"
        since == TrendingSince.WEEKLY -> "GitHub Trending 本周新增"
        else -> "按${since.label}新增 ${periodStars} Star 估算"
    }

    return WeeklyStarTrend(
        points = points,
        weeklyGain = weeklyGain,
        startStars = startStars,
        endStars = points.last().cumulativeStars,
        hasGainData = hasGainData,
        sourceLabel = sourceLabel,
        isEstimated = true
    )
}

private fun buildRealTrendFromSnapshots(
    repo: TrendingRepo,
    today: LocalDate,
    snapshots: List<StarSnapshot>
): WeeklyStarTrend? {
    if (snapshots.size < 2) return null
    val windowStart = today.minusDays((TREND_DAYS - 1).toLong())
    val byDate = snapshots
        .filter { !it.date.isBefore(windowStart) && !it.date.isAfter(today) }
        .groupBy { it.date }
        .mapValues { (_, sameDay) -> sameDay.maxOf { it.stars }.coerceAtLeast(0) }
    if (byDate.size < 2) return null

    val known = byDate.entries
        .map { (date, stars) -> ChronoUnit.DAYS.between(windowStart, date).toInt() to stars }
        .sortedBy { it.first }
    val firstIndex = known.first().first
    val lastIndex = known.last().first
    val firstStars = known.first().second
    val lastStars = known.last().second
    val slope = if (lastIndex > firstIndex) {
        (lastStars - firstStars).toDouble() / (lastIndex - firstIndex)
    } else {
        0.0
    }

    val values = IntArray(TREND_DAYS)
    known.forEach { (index, stars) -> values[index] = stars }

    // 相邻快照之间线性插值
    for (i in 1 until known.size) {
        val (startIndex, startValue) = known[i - 1]
        val (endIndex, endValue) = known[i]
        val span = endIndex - startIndex
        if (span <= 1) continue
        for (day in startIndex + 1 until endIndex) {
            val fraction = (day - startIndex).toDouble() / span
            values[day] = (startValue + (endValue - startValue) * fraction).roundToInt().coerceAtLeast(0)
        }
    }

    // 第一个快照之前：按已知区间的平均日增速回推；无增长或下降时保持首个快照值
    for (day in 0 until firstIndex) {
        values[day] = if (slope > 0.0) {
            (firstStars - slope * (firstIndex - day)).roundToInt().coerceAtLeast(0)
        } else {
            firstStars
        }
    }

    // 最后一个快照之后：按平均日增速外推；无增长或下降时保持最新快照值
    for (day in lastIndex + 1 until TREND_DAYS) {
        values[day] = if (slope > 0.0) {
            (lastStars + slope * (day - lastIndex)).roundToInt().coerceAtLeast(0)
        } else {
            lastStars
        }
    }

    val startStars = values.first()
    val endStars = values.last()
    val weeklyGain = (endStars - startStars).coerceAtLeast(0)
    val points = values.mapIndexed { index, stars ->
        val date = windowStart.plusDays(index.toLong())
        StarTrendPoint(
            dateLabel = date.format(dayFormatter),
            cumulativeStars = stars,
            isToday = index == TREND_DAYS - 1
        )
    }

    return WeeklyStarTrend(
        points = points,
        weeklyGain = weeklyGain,
        startStars = startStars,
        endStars = endStars,
        hasGainData = weeklyGain > 0,
        sourceLabel = "基于本地 ${byDate.size} 天真实 Star 快照",
        isEstimated = false
    )
}

private fun distributeWeeklyGain(gain: Int, seed: Int): List<Int> {
    if (gain <= 0) return List(TREND_DAYS) { 0 }
    val random = Random(seed)
    val weights = DoubleArray(TREND_DAYS) { index ->
        val progress = index.toDouble() / (TREND_DAYS - 1)
        // 整体向上：后半周日均增速更高，叠加确定性小幅波动
        val trend = 0.82 + 0.42 * progress
        val noise = 0.86 + random.nextDouble() * 0.28
        trend * noise
    }
    val weightSum = weights.sum().takeIf { it > 0.0 } ?: 1.0
    val raw = weights.map { it / weightSum * gain }
    val result = raw.map { it.toInt() }.toMutableList()
    var remaining = gain - result.sum()
    val order = raw.indices.sortedByDescending { raw[it] - result[it] }
    var cursor = 0
    while (remaining > 0) {
        result[order[cursor % TREND_DAYS]] += 1
        remaining -= 1
        cursor += 1
    }
    return result
}
