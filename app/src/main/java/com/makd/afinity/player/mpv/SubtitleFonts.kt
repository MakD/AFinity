package com.makd.afinity.player.mpv

import android.content.Context
import java.io.File
import java.io.IOException
import timber.log.Timber

object SubtitleFonts {
    const val FAMILY = "Go Noto Current-Regular"

    private const val ASSET_DIR = "subtitle_fonts"
    private const val PARTIAL_SUFFIX = ".partial"

    private val sizes =
        mapOf(
            "go-noto-current-regular.ttf" to 14_700_060L,
            "go-noto-kurrent-hangul.ttf" to 1_976_696L,
        )

    private val lock = Any()

    fun prepare(context: Context): File? =
        synchronized(lock) {
            val dir = File(context.noBackupFilesDir, ASSET_DIR)
            try {
                if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Could not create $dir")
                dir.listFiles().orEmpty().forEach { file ->
                    if (sizes[file.name] != file.length()) file.deleteRecursively()
                }
                sizes.keys
                    .filterNot { File(dir, it).exists() }
                    .forEach { name -> copyFont(context, dir, name) }
                dir
            } catch (e: IOException) {
                Timber.e(e, "Failed to prepare the subtitle fonts")
                null
            }
        }

    fun removeSystemFontList(context: Context) {
        File(context.filesDir, "mpv/fonts.conf").delete()
        File(context.cacheDir, "fontconfig").deleteRecursively()
    }

    private fun copyFont(context: Context, dir: File, name: String) {
        val partial = File(dir, name + PARTIAL_SUFFIX)
        context.assets.open("$ASSET_DIR/$name").use { input ->
            partial.outputStream().use { output -> input.copyTo(output) }
        }
        if (!partial.renameTo(File(dir, name))) throw IOException("Could not save $name")
    }
}
