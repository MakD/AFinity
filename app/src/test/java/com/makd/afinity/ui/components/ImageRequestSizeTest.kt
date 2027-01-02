package com.makd.afinity.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImageRequestSizeTest {

    @Test
    fun keepsRequestedSizeWithoutCap() {
        assertEquals(
            ImageRequestSize(widthPx = 1130, heightPx = 1620),
            effectiveImageRequestSize(1130, 1620, maxWidthPx = null, originalImages = false),
        )
    }

    @Test
    fun capsWidthAndScalesHeightProportionally() {
        assertEquals(
            ImageRequestSize(widthPx = 960, heightPx = 1376),
            effectiveImageRequestSize(1130, 1620, maxWidthPx = 960, originalImages = false),
        )
    }

    @Test
    fun capDoesNotEnlargeSmallerRequests() {
        assertEquals(
            ImageRequestSize(widthPx = 500, heightPx = 700),
            effectiveImageRequestSize(500, 700, maxWidthPx = 960, originalImages = false),
        )
    }

    @Test
    fun originalImagesIgnoresCap() {
        assertEquals(
            ImageRequestSize(widthPx = 1130, heightPx = 1620),
            effectiveImageRequestSize(1130, 1620, maxWidthPx = 960, originalImages = true),
        )
    }

    @Test
    fun nullWidthReturnsNull() {
        assertNull(effectiveImageRequestSize(null, 1620, maxWidthPx = 960, originalImages = false))
    }

    @Test
    fun cappedSizeFeedsExpectedFillWidthBucket() {
        val size = effectiveImageRequestSize(1130, 1620, maxWidthPx = 960, originalImages = false)!!
        assertEquals(
            "https://jellyfin.example/Items/abc/Images/Backdrop?fillWidth=960&quality=80",
            optimizedImageUrl(
                "https://jellyfin.example/Items/abc/Images/Backdrop",
                size.widthPx,
                heightPx = size.heightPx,
            ),
        )
    }
}
