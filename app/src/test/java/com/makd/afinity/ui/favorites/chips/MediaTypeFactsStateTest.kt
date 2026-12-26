package com.makd.afinity.ui.favorites.chips

import com.makd.afinity.data.models.media.ItemFilterCriteria
import com.makd.afinity.data.models.media.LibraryFeature
import com.makd.afinity.data.models.media.LibraryFilters
import com.makd.afinity.data.models.media.VideoTypeFilter
import com.makd.afinity.data.repository.media.MediaRepository
import java.lang.reflect.Proxy
import java.util.Collections
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemDtoQueryResult
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaTypeFactsStateTest {

    private val id = UUID.randomUUID()
    private val requests = Collections.synchronizedList(mutableListOf<String>())
    @Volatile private var fails = false

    private val repository =
        Proxy.newProxyInstance(
            MediaRepository::class.java.classLoader,
            arrayOf(MediaRepository::class.java),
        ) { _, method, arguments ->
            val criteria = arguments.filterIsInstance<ItemFilterCriteria>().single()
            val fields = arguments.filterIsInstance<List<*>>().flatten()
            val name =
                when {
                    ItemFields.TAGS in fields -> "details"
                    ItemFields.MEDIA_SOURCES in fields -> "streams"
                    else -> "match"
                }
            requests += name
            check(method.name.startsWith("getItemsResult") && criteria.isFavorite == true)
            if (fails) throw IllegalStateException("offline")
            BaseItemDtoQueryResult(
                items =
                    listOf(
                        BaseItemDto(
                            id = id,
                            type = BaseItemKind.MOVIE,
                            mediaType = MediaType.VIDEO,
                            tags = listOf("heist"),
                        ),
                    ),
                totalRecordCount = 1,
                startIndex = 0,
            )
        } as MediaRepository

    private fun test(block: suspend CoroutineScope.(MediaTypeFactsState) -> Unit) = runBlocking {
        coroutineScope {
            block(MediaTypeFactsState(this, repository, ItemFilterCriteria(isFavorite = true)))
            coroutineContext.cancelChildren()
        }
    }

    private suspend fun MediaTypeFactsState.settled(): MediaTypeFactsEntry =
        withTimeout(5000) {
                entries.first { it[MediaTypeChip.MOVIES]?.isLoading == false }
            }
            .getValue(MediaTypeChip.MOVIES)

    @Test
    fun asksOnlyForWhatASavedFilterNeeds() = test { state ->
        val filters = LibraryFilters(tags = setOf("heist"))
        state.loadFor(MediaTypeChip.MOVIES, setOf(id), filters)

        assertEquals(listOf("heist"), state.settled().facts.items[id]?.tags)
        assertEquals(listOf("details"), requests.toList())
    }

    @Test
    fun readsQualityAndSubtitlesFromOneRequest() = test { state ->
        val filters =
            LibraryFilters(
                features = setOf(LibraryFeature.SUBTITLES),
                videoTypes = setOf(VideoTypeFilter.HD, VideoTypeFilter.UHD_4K),
                audioLanguages = setOf("fre"),
            )
        state.loadFor(MediaTypeChip.MOVIES, setOf(id), filters)
        state.settled()

        assertEquals(listOf("streams"), requests.toList())
    }

    @Test
    fun reusesWhatIsLoadedWhenTheSheetOpens() = test { state ->
        val ids = setOf(id)
        state.loadFor(MediaTypeChip.MOVIES, ids, LibraryFilters(tags = setOf("heist")))
        state.settled()
        state.loadForSheet(MediaTypeChip.MOVIES, ids, LibraryFilters())
        state.loadForSheet(MediaTypeChip.MOVIES, ids, LibraryFilters())
        state.settled()
        state.loadForSheet(MediaTypeChip.MOVIES, ids, LibraryFilters())

        assertEquals(
            mapOf("details" to 1, "streams" to 1, "match" to 7),
            requests.toList().groupingBy { it }.eachCount(),
        )
    }

    @Test
    fun loadsAgainAfterAFailureOrANewFavorite() = test { state ->
        val filters = LibraryFilters(tags = setOf("heist"))
        fails = true
        state.loadFor(MediaTypeChip.MOVIES, setOf(id), filters)
        assertEquals(setOf(FactTask.Details), state.settled().failed)

        fails = false
        state.loadFor(MediaTypeChip.MOVIES, setOf(id), filters)
        val entry = state.settled()
        assertTrue(entry.failed.isEmpty())
        assertTrue(FactTask.Details in entry.facts.loaded)

        state.loadFor(MediaTypeChip.MOVIES, setOf(id, UUID.randomUUID()), filters)
        state.settled()
        assertEquals(3, requests.size)
    }
}
