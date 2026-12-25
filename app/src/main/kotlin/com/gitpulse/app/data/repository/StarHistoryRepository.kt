package com.gitpulse.app.data.repository

import com.gitpulse.app.core.database.StarSnapshotDao
import com.gitpulse.app.core.database.StarSnapshotEntity
import com.gitpulse.app.feature.trending.StarSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 记录并读取本地的每日 Star 快照，用于把近 7 天趋势图从“估算”逐步升级为真实历史。
 */
@Singleton
class StarHistoryRepository @Inject constructor(
    private val starSnapshotDao: StarSnapshotDao
) {
    suspend fun recordSnapshot(fullName: String, stars: Int, today: LocalDate = LocalDate.now()) {
        recordSnapshots(listOf(fullName to stars), today)
    }

    suspend fun recordSnapshots(entries: List<Pair<String, Int>>, today: LocalDate = LocalDate.now()) {
        if (entries.isEmpty()) return
        runCatching {
            val date = today.toString()
            starSnapshotDao.upsertAll(
                entries.map { (fullName, stars) ->
                    StarSnapshotEntity(
                        fullName = fullName.lowercase(),
                        date = date,
                        stars = stars.coerceAtLeast(0)
                    )
                }
            )
            starSnapshotDao.deleteOlderThan(today.minusDays(RETENTION_DAYS).toString())
        }
    }

    fun observeSnapshotsFrom(fromDate: LocalDate): Flow<Map<String, List<StarSnapshot>>> =
        starSnapshotDao.observeFrom(fromDate.toString()).map { entities ->
            entities.groupBy(
                keySelector = { it.fullName },
                valueTransform = { StarSnapshot(date = LocalDate.parse(it.date), stars = it.stars) }
            )
        }

    companion object {
        private const val RETENTION_DAYS = 35L
    }
}
