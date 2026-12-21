package com.louis.musix.ui.screens.artist

import org.junit.Assert.assertEquals
import org.junit.Test

class AlbumMetaTest {

    @Test
    fun `single track without duration`() =
        assertEquals("1 track", albumMeta(1, 0))

    @Test
    fun `minutes are rounded to nearest`() =
        assertEquals("12 tracks · 43 min", albumMeta(12, 43 * 60 + 29))

    @Test
    fun `long album uses hours`() =
        assertEquals("20 tracks · 1 h 05 min", albumMeta(20, 65 * 60))

    @Test
    fun `partial album is not presented as a total`() =
        assertEquals("500+ tracks", albumMeta(500, 30 * 3600, isPartial = true))
}
