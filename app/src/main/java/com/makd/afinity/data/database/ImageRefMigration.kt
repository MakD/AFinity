package com.makd.afinity.data.database

import androidx.sqlite.db.SupportSQLiteDatabase
import com.makd.afinity.data.image.ImageRef

internal object ImageRefMigration {

    private val jellyfinColumns =
        listOf(
            "movies" to "images",
            "movies" to "people",
            "shows" to "images",
            "shows" to "people",
            "seasons" to "images",
            "episodes" to "images",
            "episodes" to "people",
            "videos" to "images",
            "videos" to "people",
            "music_videos" to "images",
            "music_videos" to "people",
            "books" to "images",
            "books" to "people",
            "audiobook_parts" to "images",
            "audiobook_parts" to "people",
            "music_tracks" to "images",
            "music_albums" to "images",
            "downloads" to "imageUrl",
            "downloads" to "seriesImageUrl",
            "music_queue" to "imageUrl",
            "music_queue_original" to "imageUrl",
        )

    private val audiobookshelfColumns =
        listOf("audiobookshelf_items" to "coverUrl", "abs_downloads" to "coverUrl")

    private val clearedCaches =
        listOf(
            "home_cache",
            "genre_movie_cache",
            "genre_show_cache",
            "person_section_cache",
            "top_people_cache",
        )

    fun migrate(db: SupportSQLiteDatabase) {
        rewrite(db, jellyfinAddresses(db), jellyfinColumns)
        rewrite(db, audiobookshelfAddresses(db), audiobookshelfColumns)
        clearedCaches.forEach { db.execSQL("DELETE FROM `$it`") }
    }

    private fun jellyfinAddresses(db: SupportSQLiteDatabase): List<Pair<String, String>> {
        val pairs = mutableListOf<Pair<String, String>>()
        listOf(
                "SELECT `id`, `address` FROM `servers`",
                "SELECT `serverId`, `address` FROM `serverAddresses`",
                "SELECT `serverId`, `address` FROM `serverAddressMemory`",
            )
            .forEach { sql ->
                db.query(sql).use { cursor ->
                    while (cursor.moveToNext()) {
                        val serverId = cursor.getString(0) ?: continue
                        val address = cursor.getString(1) ?: continue
                        if (serverId.isBlank()) continue
                        pairs += address to ImageRef.jellyfinBase(serverId)
                    }
                }
            }
        return pairs
    }

    private fun audiobookshelfAddresses(db: SupportSQLiteDatabase): List<Pair<String, String>> {
        val pairs = mutableListOf<Pair<String, String>>()
        listOf(
                "SELECT `jellyfinServerId`, `jellyfinUserId`, `serverUrl` FROM `audiobookshelf_config`",
                "SELECT `jellyfinServerId`, `jellyfinUserId`, `address` FROM `audiobookshelf_addresses`",
            )
            .forEach { sql ->
                db.query(sql).use { cursor ->
                    while (cursor.moveToNext()) {
                        val serverId = cursor.getString(0) ?: continue
                        val userId = cursor.getString(1) ?: continue
                        val address = cursor.getString(2) ?: continue
                        if (serverId.isBlank() || userId.isBlank()) continue
                        pairs += address to ImageRef.audiobookshelfBase(serverId, userId)
                    }
                }
            }
        return pairs
    }

    private fun rewrite(
        db: SupportSQLiteDatabase,
        addresses: List<Pair<String, String>>,
        columns: List<Pair<String, String>>,
    ) {
        val replacements =
            addresses
                .mapNotNull { (address, base) ->
                    address
                        .trim()
                        .trimEnd('/')
                        .takeIf { it.contains("://") }
                        ?.let {
                            "$it/" to "$base/"
                        }
                }
                .distinctBy { it.first }
                .sortedByDescending { it.first.length }
        replacements.forEach { (from, to) ->
            columns.forEach { (table, column) ->
                db.execSQL(
                    "UPDATE `$table` SET `$column` = REPLACE(`$column`, ?, ?) " +
                        "WHERE `$column` LIKE ?",
                    arrayOf<Any?>(from, to, "%$from%"),
                )
                rewriteIgnoringHostCase(db, table, column, from, to)
            }
        }
    }

    private fun rewriteIgnoringHostCase(
        db: SupportSQLiteDatabase,
        table: String,
        column: String,
        from: String,
        to: String,
    ) {
        val pattern = hostInsensitivePattern(from) ?: return
        val replacement = Regex.escapeReplacement(to)
        val updates = mutableListOf<Pair<Long, String>>()
        db.query("SELECT rowid, `$column` FROM `$table` WHERE `$column` LIKE ?", arrayOf("%$from%"))
            .use { cursor ->
                while (cursor.moveToNext()) {
                    val value = cursor.getString(1) ?: continue
                    val rewritten = pattern.replace(value, replacement)
                    if (rewritten != value) updates += cursor.getLong(0) to rewritten
                }
            }
        updates.forEach { (rowId, value) ->
            db.execSQL(
                "UPDATE `$table` SET `$column` = ? WHERE rowid = ?",
                arrayOf<Any?>(value, rowId),
            )
        }
    }

    private fun hostInsensitivePattern(from: String): Regex? {
        val authorityStart = from.indexOf("://") + 3
        if (authorityStart < 3) return null
        val pathStart = from.indexOf('/', authorityStart).takeIf { it >= 0 } ?: return null
        val origin = from.substring(0, pathStart)
        val path = from.substring(pathStart)
        return Regex("(?i:${Regex.escape(origin)})${Regex.escape(path)}")
    }
}
