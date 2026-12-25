package com.makd.afinity.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class CoverLinesTest {

    @Test
    fun `splits a name into two even lines`() {
        assertEquals(listOf("A bigger", "world"), coverLines("A bigger world"))
        assertEquals(listOf("The last", "chapter"), coverLines("The last chapter"))
        assertEquals(
            listOf("From the World", "of John Wick"),
            coverLines("From the World of John Wick"),
        )
    }

    @Test
    fun `keeps the longer part first when both splits are even`() {
        assertEquals(listOf("The Snyder", "era"), coverLines("The Snyder era"))
    }

    @Test
    fun `keeps a single word on one line`() {
        assertEquals(listOf("Gotham"), coverLines("Gotham"))
    }

    @Test
    fun `has no lines without a name`() {
        assertEquals(emptyList<String>(), coverLines(""))
    }
}
