package com.makd.afinity.data.repository.home

import com.makd.afinity.data.models.CustomSectionExport
import com.makd.afinity.data.models.DiscoveryExport
import com.makd.afinity.data.models.HomePayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutMergeTest {

    private fun row(id: String, sourceType: String = "GENRE") =
        CustomSectionExport(
            id = id,
            title = "Row $id",
            sourceType = sourceType,
            sourceValues = listOf("Comedy"),
            sortBy = "NAME",
            cardStyle = "PORTRAIT",
        )

    @Test
    fun aFreshInstallIsTheDefaultLayout() {
        assertTrue(HomePayload().isDefaultLayout())
        assertFalse(HomePayload(hiddenRows = listOf("latest_movies")).isDefaultLayout())
        assertFalse(HomePayload(customSections = listOf(row("a"))).isDefaultLayout())
        assertFalse(HomePayload(discovery = DiscoveryExport(density = "off")).isDefaultLayout())
    }

    @Test
    fun theFirstSyncKeepsEveryRowOnce() {
        val server = HomePayload(customSections = listOf(row("a"), row("b")))
        val local = HomePayload(customSections = listOf(row("b"), row("c")))

        val merged = mergeFirstSync(server, local, keepLocalSettings = false)

        assertEquals(listOf("a", "b", "c"), merged.customSections.map { it.id })
    }

    @Test
    fun aPhoneKeepsItsOwnHiddenRowsAndDiscover() {
        val server =
            HomePayload(
                hiddenRows = listOf("latest_shows"),
                discovery = DiscoveryExport(density = "light"),
            )
        val phone =
            HomePayload(
                hiddenRows = listOf("latest_movies"),
                discovery = DiscoveryExport(density = "full"),
                customSections = listOf(row("a")),
            )

        val merged = mergeFirstSync(server, phone, keepLocalSettings = true)

        assertEquals(listOf("latest_movies"), merged.hiddenRows)
        assertEquals("full", merged.discovery.density)
    }

    @Test
    fun aPhoneThatNeverChangedASettingTakesTheServers() {
        val server =
            HomePayload(
                hiddenRows = listOf("latest_shows"),
                discovery = DiscoveryExport(density = "light"),
            )
        val phone = HomePayload(customSections = listOf(row("a")))

        val merged = mergeFirstSync(server, phone, keepLocalSettings = true)

        assertEquals(listOf("latest_shows"), merged.hiddenRows)
        assertEquals("light", merged.discovery.density)
    }

    @Test
    fun aTvTakesTheServersSettings() {
        val server = HomePayload(hiddenRows = listOf("latest_shows"))
        val tv = HomePayload(hiddenRows = listOf("latest_movies"))

        assertEquals(
            listOf("latest_shows"),
            mergeFirstSync(server, tv, keepLocalSettings = false).hiddenRows,
        )
    }

    @Test
    fun theFirstSyncDropsNothingPastTheRowLimit() {
        val server = HomePayload(customSections = (1..15).map { row("s$it") })
        val local = HomePayload(customSections = (1..10).map { row("l$it") })

        assertEquals(
            25,
            mergeFirstSync(server, local, keepLocalSettings = true).customSections.size,
        )
    }

    @Test
    fun rowsThisDeviceCannotShowStayAsTheServerHasThem() {
        val upload =
            hiddenRowsForUpload(
                localHidden = listOf("latest_movies"),
                serverHidden = listOf("continue_reading", "latest_shows"),
                notOnThisDevice = setOf("continue_reading", "latest_books"),
            )

        assertEquals(listOf("continue_reading", "latest_movies"), upload)
    }

    @Test
    fun rowsFromANewerVersionSurviveAnOlderOnesSave() {
        val local = listOf(row("a"))
        val server = listOf(row("a"), row("future", sourceType = "SOMETHING_NEW"), row("gone"))

        val upload = sectionsForUpload(local, server) { it.sourceType != "SOMETHING_NEW" }

        assertEquals(listOf("a", "future"), upload.map { it.id })
    }

    @Test
    fun hiddenRowsAreComparedInAFixedOrder() {
        val a = HomePayload(hiddenRows = listOf("b", "a")).withoutRows(emptySet())
        val b = HomePayload(hiddenRows = listOf("a", "b")).withoutRows(emptySet())

        assertEquals(a, b)
    }
}
