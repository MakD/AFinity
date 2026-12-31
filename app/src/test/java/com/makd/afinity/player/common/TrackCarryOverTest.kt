package com.makd.afinity.player.common

import com.makd.afinity.data.models.media.AfinityMediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackCarryOverTest {

    @Test
    fun thePickedSubtitleIsFoundWhenItsNumberChanges() {
        val first = listOf(subtitle(2, "eng"), subtitle(3, "spa"))
        val next = listOf(subtitle(3, "spa"), subtitle(4, "fre"), subtitle(5, "eng"))
        assertEquals(5, carrySubtitle(first, 2, next))
    }

    @Test
    fun twoAndThreeLetterCodesAreTheSameLanguage() {
        assertEquals(7, carrySubtitle(listOf(subtitle(2, "eng")), 2, listOf(subtitle(7, "en"))))
        assertEquals(7, carrySubtitle(listOf(subtitle(2, "ger")), 2, listOf(subtitle(7, "deu"))))
    }

    @Test
    fun forcedAndFullSubtitlesAreNeverSwapped() {
        val full = listOf(subtitle(2, "eng"))
        val forced = listOf(subtitle(2, "eng", forced = true))
        assertNull(carrySubtitle(full, 2, forced))
        assertNull(carrySubtitle(forced, 2, full))
        assertEquals(3, carrySubtitle(full, 2, forced + subtitle(3, "eng")))
    }

    @Test
    fun hearingImpairedIsKeptWhenTheEpisodeHasIt() {
        val first = listOf(subtitle(2, "eng"), subtitle(3, "eng", hearingImpaired = true))
        val swapped = listOf(subtitle(2, "eng", hearingImpaired = true), subtitle(3, "eng"))
        assertEquals(3, carrySubtitle(first, 2, swapped))
        assertEquals(2, carrySubtitle(first, 3, swapped))
        assertEquals(4, carrySubtitle(first, 3, listOf(subtitle(4, "eng"))))
    }

    @Test
    fun theTitleSeparatesTracksInOneLanguage() {
        val first = listOf(subtitle(2, "eng", "Dialogue"), subtitle(3, "eng", "Signs & Songs"))
        val next = listOf(subtitle(2, "eng", "Signs & Songs"), subtitle(3, "eng", "Dialogue"))
        assertEquals(3, carrySubtitle(first, 2, next))
        assertEquals(2, carrySubtitle(first, 3, next))
    }

    @Test
    fun aMissingLanguageFallsBackToTheSettings() {
        assertNull(carrySubtitle(listOf(subtitle(2, "eng")), 2, listOf(subtitle(2, "spa"))))
        assertNull(carrySubtitle(listOf(subtitle(2, "eng")), 2, emptyList()))
        assertNull(carryAudio(listOf(audio(1, "jpn")), 1, listOf(audio(1, "eng"))))
    }

    @Test
    fun untaggedTracksAreMatchedByTitleThenPosition() {
        val first = listOf(subtitle(2, ""), subtitle(3, "und"))
        assertEquals(6, carrySubtitle(first, 3, listOf(subtitle(5, ""), subtitle(6, ""))))
        assertNull(carrySubtitle(first, 3, listOf(subtitle(5, ""), subtitle(6, "spa"))))
        val titled = listOf(subtitle(2, "", "English"))
        val next = listOf(subtitle(2, "spa", "Spanish"), subtitle(3, "eng", "English"))
        assertEquals(3, carrySubtitle(titled, 2, next))
    }

    @Test
    fun audioKeepsTheLanguageAndSkipsCommentary() {
        val first = listOf(audio(1, "eng"), audio(2, "jpn"))
        val next =
            listOf(
                audio(1, "jpn", "Commentary", channels = 2),
                audio(2, "eng"),
                audio(3, "jpn"),
            )
        assertEquals(3, carryAudio(first, 2, next))
        assertEquals(2, carryAudio(first, 1, next))
    }

    @Test
    fun externalAudioIsNotPicked() {
        val next = listOf(audio(1, "jpn", external = true), audio(2, "jpn"))
        assertEquals(2, carryAudio(listOf(audio(1, "jpn")), 1, next))
    }

    @Test
    fun aSubtitleSavedOnTheDeviceMatchesByLanguage() {
        val pick = TrackTraits(language = "en", codec = "srt", isExternal = true)
        val next = listOf(subtitle(2, "spa"), subtitle(3, "eng"))
        assertEquals(3, TrackCarryOver.matchSubtitle(pick, next))
        assertTrue(TrackCarryOver.isSameLanguage(pick, "eng"))
        assertFalse(TrackCarryOver.isSameLanguage(pick, "spa"))
        assertFalse(TrackCarryOver.isSameLanguage(TrackTraits(language = ""), "und"))
    }

    private fun carrySubtitle(
        from: List<AfinityMediaStream>,
        index: Int,
        to: List<AfinityMediaStream>,
    ): Int? = TrackCarryOver.matchSubtitle(TrackCarryOver.traitsOf(from, index)!!, to)

    private fun carryAudio(
        from: List<AfinityMediaStream>,
        index: Int,
        to: List<AfinityMediaStream>,
    ): Int? = TrackCarryOver.matchAudio(TrackCarryOver.traitsOf(from, index)!!, to)

    private fun subtitle(
        index: Int,
        language: String,
        title: String = "",
        forced: Boolean = false,
        hearingImpaired: Boolean = false,
    ): AfinityMediaStream =
        stream(index, language, title, MediaStreamType.SUBTITLE, "subrip")
            .copy(isForced = forced, isHearingImpaired = hearingImpaired)

    private fun audio(
        index: Int,
        language: String,
        title: String = "",
        channels: Int = 6,
        external: Boolean = false,
    ): AfinityMediaStream =
        stream(index, language, title, MediaStreamType.AUDIO, "eac3")
            .copy(channels = channels, isExternal = external)

    private fun stream(
        index: Int,
        language: String,
        title: String,
        type: MediaStreamType,
        codec: String,
    ): AfinityMediaStream =
        AfinityMediaStream(
            title = title,
            displayTitle = null,
            language = language,
            type = type,
            codec = codec,
            isExternal = false,
            path = null,
            channelLayout = null,
            videoRangeType = null,
            height = null,
            width = null,
            videoDoViTitle = null,
            index = index,
            channels = null,
            isDefault = false,
        )
}
