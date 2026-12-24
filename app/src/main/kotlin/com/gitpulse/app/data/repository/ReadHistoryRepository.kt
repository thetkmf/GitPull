package com.gitpulse.app.data.repository

import com.gitpulse.app.core.database.ReadRepoDao
import com.gitpulse.app.core.database.ReadRepoEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReadHistoryRepository @Inject constructor(
    private val readRepoDao: ReadRepoDao
) {
    val readFullNames: Flow<Set<String>> = readRepoDao.observeReadFullNames()
        .map { list -> list.mapTo(HashSet()) { it.lowercase() } }

    suspend fun markAsRead(owner: String, repo: String) {
        readRepoDao.markAsRead(
            ReadRepoEntity(
                fullName = "$owner/$repo".lowercase(),
                readAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearAll() {
        readRepoDao.clearAll()
    }
}
