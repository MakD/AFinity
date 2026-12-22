package com.makd.afinity.ui.components

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import coil3.size.Size
import coil3.transform.Transformation
import com.makd.afinity.util.SoftwareBlur
import kotlin.math.roundToInt

private const val MAX_BLURRED_WIDTH = 320

class SoftwareBlurTransformation(private val radiusFraction: Float) : Transformation() {

    override val cacheKey: String = "software_blur_v1_$radiusFraction"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val width = input.width.coerceAtMost(MAX_BLURRED_WIDTH)
        val height = (input.height * (width.toFloat() / input.width)).roundToInt().coerceAtLeast(1)
        val small = input.scale(width, height)
        val pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
        SoftwareBlur.process(
            pixels,
            width,
            height,
            SoftwareBlur.boxRadius(radiusFraction * width),
        )
        return createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }
}
