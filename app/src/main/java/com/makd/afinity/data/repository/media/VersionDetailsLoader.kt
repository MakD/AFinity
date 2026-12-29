package com.makd.afinity.data.repository.media

import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.media.AfinityChapter
import com.makd.afinity.data.models.media.toVersionChapters
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class VersionDetails(val positionTicks: Long?, val chapters: List<AfinityChapter>)

@Singleton
class VersionDetailsLoader
@Inject
constructor(
    private val mediaRepository: MediaRepository,
    private val sessionManager: SessionManager,
) {
    private val chaptersByVersion = ConcurrentHashMap<String, List<AfinityChapter>>()

    fun cachedChapters(versionId: UUID): List<AfinityChapter>? =
        cacheKey(versionId)?.let { chaptersByVersion[it] }

    suspend fun chapters(versionId: UUID): List<AfinityChapter>? =
        cachedChapters(versionId) ?: fetch(versionId)?.chapters

    suspend fun fetch(versionId: UUID): VersionDetails? =
        withContext(Dispatchers.IO) {
            val key = cacheKey(versionId) ?: return@withContext null
            val version = mediaRepository.getItem(versionId) ?: return@withContext null
            val chapters = version.toVersionChapters()
            chaptersByVersion[key] = chapters
            VersionDetails(version.userData?.playbackPositionTicks, chapters)
        }

    private fun cacheKey(versionId: UUID): String? =
        sessionManager.currentSession.value?.let { "${it.serverId}/$versionId" }
}
