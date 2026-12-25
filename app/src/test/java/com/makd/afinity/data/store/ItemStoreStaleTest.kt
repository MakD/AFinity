package com.makd.afinity.data.store

import com.makd.afinity.data.models.media.AfinityImages
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ItemStoreStaleTest {

    private val id = UUID.fromString("00000000-0000-0000-0000-000000000001")

    private fun movie(name: String, overview: String = "") =
        AfinityMovie(
            id = id,
            name = name,
            originalTitle = null,
            overview = overview,
            sources = emptyList(),
            played = false,
            favorite = false,
            liked = false,
            canPlay = true,
            canDownload = false,
            runtimeTicks = 0L,
            playbackPositionTicks = 0L,
            premiereDate = null,
            dateCreated = null,
            people = emptyList(),
            genres = emptyList(),
            communityRating = null,
            officialRating = null,
            criticRating = null,
            status = "",
            productionYear = null,
            endDate = null,
            trailer = null,
            tagline = null,
            images = AfinityImages(),
            chapters = emptyList(),
            trickplayInfo = null,
            providerIds = null,
            externalUrls = null,
        )

    private fun ItemStore.nameOf() = (get(id) as AfinityItem).name

    @Test
    fun staleEntryLosesToIncomingCopyWithLessDetail() {
        val store = ItemStore()
        store.putLoaded(listOf(movie("old", overview = "with detail")))
        store.markAllStale()

        store.putLoaded(listOf(movie("new")))

        assertEquals("new", store.nameOf())
        assertEquals(false, store.isContentStale(id))
    }

    @Test
    fun freshEntryKeepsItsDetailAgainstLeanerCopy() {
        val store = ItemStore()
        store.putLoaded(listOf(movie("detailed", overview = "with detail")))

        store.putLoaded(listOf(movie("lean")))

        assertEquals("detailed", store.nameOf())
    }

    @Test
    fun cachedCopyIsReplacedByFirstServerCopy() {
        val store = ItemStore()
        val cached = movie("old")
        store.putCached(listOf(cached))
        store.putLoaded(listOf(cached))
        assertEquals(true, store.isContentStale(id))

        store.putLoaded(listOf(movie("new")))

        assertEquals("new", store.nameOf())
        assertEquals(false, store.isContentStale(id))
    }

    @Test
    fun secondCachedCopyDoesNotCountAsRefresh() {
        val store = ItemStore()
        val cachedRow = movie("old")
        val cachedHero = movie("old", overview = "with detail")
        store.putCached(listOf(cachedRow))
        store.putCached(listOf(cachedHero))
        store.putLoaded(listOf(cachedRow, cachedHero))
        assertEquals(true, store.isContentStale(id))

        store.putLoaded(listOf(movie("new")))

        assertEquals("new", store.nameOf())
    }

    @Test
    fun cachedCopyDoesNotReplaceEntryLoadedInThisSession() {
        val store = ItemStore()
        store.putLoaded(listOf(movie("new")))

        val cached = movie("old")
        store.putCached(listOf(cached))
        store.putLoaded(listOf(cached))

        assertEquals("new", store.nameOf())
        assertEquals(false, store.isContentStale(id))
    }

    private val ids = mapOf("Tmdb" to "7")
    private val detailed = movie("detailed").copy(providerIds = ids, genres = listOf("Drama"))

    private fun ItemStore.movie() = get(id) as AfinityMovie

    @Test
    fun leanCopyNeverHidesIdsAndGenres() {
        val leanFirst = ItemStore()
        leanFirst.putLoaded(listOf(movie("lean")))
        leanFirst.putLoaded(listOf(detailed))

        val leanLast = ItemStore()
        leanLast.putLoaded(listOf(detailed))
        leanLast.put(movie("lean"))

        val richer = ItemStore()
        richer.putLoaded(listOf(detailed))
        richer.putLoaded(listOf(movie("richer", overview = "with detail").copy(favorite = true)))

        for (store in listOf(leanFirst, leanLast, richer)) {
            assertEquals(ids, store.movie().providerIds)
            assertEquals(listOf("Drama"), store.movie().genres)
        }
        assertEquals("richer", richer.nameOf())
    }

    @Test
    fun repeatedLoadsKeepTheSameEntry() {
        val store = ItemStore()
        store.putLoaded(listOf(movie("lean"), detailed))
        val held = store.get(id)

        store.putLoaded(listOf(movie("lean")))
        store.putLoaded(listOf(detailed))

        assertSame(held, store.get(id))
    }

    @Test
    fun staleIdsAreNotCarriedOver() {
        val store = ItemStore()
        store.putLoaded(listOf(detailed))
        store.markAllStale()

        store.putLoaded(listOf(movie("new")))

        assertEquals(null, store.movie().providerIds)
        assertEquals(false, store.isContentStale(id))
    }
}
