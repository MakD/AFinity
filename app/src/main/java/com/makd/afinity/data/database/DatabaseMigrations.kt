package com.makd.afinity.data.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseMigrations {

    val MIGRATION_1_2 =
        object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE users ADD COLUMN primaryImageTag TEXT")
            }
        }

    val MIGRATION_2_3 =
        object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {}
        }

    val MIGRATION_3_4 =
        object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {}
        }

    val MIGRATION_4_5 =
        object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {}
        }

    val MIGRATION_5_6 =
        object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS watchlist (
                        itemId TEXT PRIMARY KEY NOT NULL,
                        itemType TEXT NOT NULL,
                        addedAt INTEGER NOT NULL
                    )
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_6_7 =
        object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE movies ADD COLUMN dateCreated TEXT")

                db.execSQL("ALTER TABLE shows ADD COLUMN dateCreated TEXT")
                db.execSQL("ALTER TABLE shows ADD COLUMN dateLastContentAdded TEXT")
            }
        }

    val MIGRATION_7_8 =
        object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE servers ADD COLUMN version TEXT")
            }
        }

    val MIGRATION_8_9 =
        object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS downloads (
                        id TEXT PRIMARY KEY NOT NULL,
                        itemId TEXT NOT NULL,
                        itemName TEXT NOT NULL,
                        itemType TEXT NOT NULL,
                        sourceId TEXT NOT NULL,
                        sourceName TEXT NOT NULL,
                        status TEXT NOT NULL,
                        progress REAL NOT NULL,
                        bytesDownloaded INTEGER NOT NULL,
                        totalBytes INTEGER NOT NULL,
                        filePath TEXT,
                        error TEXT,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_9_10 =
        object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE movies ADD COLUMN images TEXT")

                db.execSQL("ALTER TABLE episodes ADD COLUMN images TEXT")
            }
        }

    val MIGRATION_10_11 =
        object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shows ADD COLUMN images TEXT")
            }
        }

    val MIGRATION_11_12 =
        object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE movies ADD COLUMN genres TEXT")
                db.execSQL("ALTER TABLE movies ADD COLUMN tagline TEXT")
                db.execSQL("ALTER TABLE movies ADD COLUMN people TEXT")
            }
        }

    val MIGRATION_12_13 =
        object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shows ADD COLUMN genres TEXT")
                db.execSQL("ALTER TABLE shows ADD COLUMN people TEXT")
            }
        }

    val MIGRATION_13_14 =
        object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE seasons ADD COLUMN images TEXT")
            }
        }

    val MIGRATION_14_15 =
        object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS watchlist")
            }
        }

    val MIGRATION_15_16 =
        object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // This migration is left empty as there were no schema changes
            }
        }

    val MIGRATION_16_17 =
        object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS genre_cache (
                        genreName TEXT PRIMARY KEY NOT NULL,
                        lastFetchedTimestamp INTEGER NOT NULL,
                        movieCount INTEGER NOT NULL DEFAULT 0
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS genre_movie_cache (
                        genreName TEXT NOT NULL,
                        movieId TEXT NOT NULL,
                        movieData TEXT NOT NULL,
                        position INTEGER NOT NULL,
                        cachedTimestamp INTEGER NOT NULL,
                        PRIMARY KEY (genreName, movieId)
                    )
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_17_18 =
        object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS show_genre_cache (
                        genreName TEXT PRIMARY KEY NOT NULL,
                        lastFetchedTimestamp INTEGER NOT NULL,
                        showCount INTEGER NOT NULL DEFAULT 0
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS genre_show_cache (
                        genreName TEXT NOT NULL,
                        showId TEXT NOT NULL,
                        showData TEXT NOT NULL,
                        position INTEGER NOT NULL,
                        cachedTimestamp INTEGER NOT NULL,
                        PRIMARY KEY (genreName, showId)
                    )
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_18_19 =
        object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS studio_cache (
                        studioId TEXT PRIMARY KEY NOT NULL,
                        studioData TEXT NOT NULL,
                        position INTEGER NOT NULL,
                        cachedTimestamp INTEGER NOT NULL
                    )
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_19_20 =
        object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {}
        }

    val MIGRATION_20_21 =
        object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {}
        }

    val MIGRATION_21_22 =
        object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE jellyseerr_requests ADD COLUMN mediaTitle TEXT")
                db.execSQL("ALTER TABLE jellyseerr_requests ADD COLUMN mediaName TEXT")
                db.execSQL("ALTER TABLE jellyseerr_requests ADD COLUMN mediaBackdropPath TEXT")
                db.execSQL("ALTER TABLE jellyseerr_requests ADD COLUMN mediaReleaseDate TEXT")
                db.execSQL("ALTER TABLE jellyseerr_requests ADD COLUMN mediaFirstAirDate TEXT")
                db.execSQL("ALTER TABLE jellyseerr_requests ADD COLUMN mediaStatus INTEGER")
            }
        }

    val MIGRATION_22_23 =
        object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val defaultServerId = "default-server-migration"

                db.execSQL("DROP TABLE IF EXISTS servers_new")
                db.execSQL(
                    """
                    CREATE TABLE servers_new (
                        id TEXT PRIMARY KEY NOT NULL,
                        name TEXT NOT NULL,
                        version TEXT,
                        address TEXT NOT NULL
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                INSERT INTO servers_new (id, name, version, address)
                SELECT id, name, version, '$defaultServerId'
                FROM servers
            """
                        .trimIndent(),
                )

                db.execSQL("DROP TABLE servers")
                db.execSQL("ALTER TABLE servers_new RENAME TO servers")

                db.execSQL("DROP TABLE IF EXISTS movies_new")
                db.execSQL(
                    """
                    CREATE TABLE movies_new (
                        id TEXT PRIMARY KEY NOT NULL,
                        serverId TEXT NOT NULL,
                        name TEXT NOT NULL,
                        originalTitle TEXT,
                        overview TEXT NOT NULL,
                        runtimeTicks INTEGER NOT NULL,
                        premiereDate TEXT,
                        dateCreated TEXT,
                        communityRating REAL,
                        officialRating TEXT,
                        criticRating REAL,
                        status TEXT NOT NULL,
                        productionYear INTEGER,
                        endDate TEXT,
                        chapters TEXT,
                        images TEXT,
                        genres TEXT,
                        tagline TEXT,
                        people TEXT
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                INSERT INTO movies_new
                SELECT id, COALESCE(serverId, '$defaultServerId'), name, originalTitle, overview,
                       runtimeTicks, premiereDate, dateCreated, communityRating, officialRating,
                       criticRating, status, productionYear, endDate, chapters, images, genres, tagline, people
                FROM movies
            """
                        .trimIndent(),
                )

                db.execSQL("DROP TABLE movies")
                db.execSQL("ALTER TABLE movies_new RENAME TO movies")

                db.execSQL("DROP TABLE IF EXISTS shows_new")
                db.execSQL(
                    """
                    CREATE TABLE shows_new (
                        id TEXT PRIMARY KEY NOT NULL,
                        serverId TEXT NOT NULL,
                        name TEXT NOT NULL,
                        originalTitle TEXT,
                        overview TEXT NOT NULL,
                        runtimeTicks INTEGER NOT NULL,
                        communityRating REAL,
                        officialRating TEXT,
                        status TEXT NOT NULL,
                        productionYear INTEGER,
                        premiereDate TEXT,
                        dateCreated TEXT,
                        dateLastContentAdded TEXT,
                        endDate TEXT,
                        images TEXT,
                        genres TEXT,
                        people TEXT
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                INSERT INTO shows_new
                SELECT id, COALESCE(serverId, '$defaultServerId'), name, originalTitle, overview,
                       runtimeTicks, communityRating, officialRating, status, productionYear,
                       premiereDate, dateCreated, dateLastContentAdded, endDate, images, genres, people
                FROM shows
            """
                        .trimIndent(),
                )

                db.execSQL("DROP TABLE shows")
                db.execSQL("ALTER TABLE shows_new RENAME TO shows")

                db.execSQL("DROP INDEX IF EXISTS index_seasons_seriesId")
                db.execSQL("DROP TABLE IF EXISTS seasons_new")
                db.execSQL(
                    """
                    CREATE TABLE seasons_new (
                        id TEXT PRIMARY KEY NOT NULL,
                        serverId TEXT NOT NULL,
                        seriesId TEXT NOT NULL,
                        name TEXT NOT NULL,
                        seriesName TEXT NOT NULL,
                        overview TEXT NOT NULL,
                        indexNumber INTEGER NOT NULL,
                        images TEXT,
                        FOREIGN KEY (seriesId) REFERENCES shows(id) ON DELETE CASCADE
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL("CREATE INDEX index_seasons_seriesId ON seasons_new(seriesId)")

                db.execSQL(
                    """
                INSERT INTO seasons_new
                SELECT id, '$defaultServerId', seriesId, name, seriesName, overview, indexNumber, images
                FROM seasons
            """
                        .trimIndent(),
                )

                db.execSQL("DROP TABLE seasons")
                db.execSQL("ALTER TABLE seasons_new RENAME TO seasons")

                db.execSQL("DROP INDEX IF EXISTS index_episodes_seasonId")
                db.execSQL("DROP INDEX IF EXISTS index_episodes_seriesId")
                db.execSQL("DROP TABLE IF EXISTS episodes_new")
                db.execSQL(
                    """
                    CREATE TABLE episodes_new (
                        id TEXT PRIMARY KEY NOT NULL,
                        serverId TEXT NOT NULL,
                        seasonId TEXT NOT NULL,
                        seriesId TEXT NOT NULL,
                        name TEXT NOT NULL,
                        seriesName TEXT NOT NULL,
                        overview TEXT NOT NULL,
                        indexNumber INTEGER NOT NULL,
                        indexNumberEnd INTEGER,
                        parentIndexNumber INTEGER NOT NULL,
                        runtimeTicks INTEGER NOT NULL,
                        premiereDate TEXT,
                        communityRating REAL,
                        chapters TEXT,
                        images TEXT,
                        FOREIGN KEY (seasonId) REFERENCES seasons(id) ON DELETE CASCADE,
                        FOREIGN KEY (seriesId) REFERENCES shows(id) ON DELETE CASCADE
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL("CREATE INDEX index_episodes_seasonId ON episodes_new(seasonId)")
                db.execSQL("CREATE INDEX index_episodes_seriesId ON episodes_new(seriesId)")

                db.execSQL(
                    """
                INSERT INTO episodes_new
                SELECT id, COALESCE(serverId, '$defaultServerId'), seasonId, seriesId, name, seriesName,
                       overview, indexNumber, indexNumberEnd, parentIndexNumber, runtimeTicks,
                       premiereDate, communityRating, chapters, images
                FROM episodes
            """
                        .trimIndent(),
                )

                db.execSQL("DROP TABLE episodes")
                db.execSQL("ALTER TABLE episodes_new RENAME TO episodes")

                db.execSQL("DROP TABLE IF EXISTS userdata_new")
                db.execSQL(
                    """
                    CREATE TABLE userdata_new (
                        userId TEXT NOT NULL,
                        itemId TEXT NOT NULL,
                        serverId TEXT NOT NULL,
                        played INTEGER NOT NULL,
                        favorite INTEGER NOT NULL,
                        playbackPositionTicks INTEGER NOT NULL,
                        toBeSynced INTEGER NOT NULL,
                        PRIMARY KEY (userId, itemId, serverId)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                INSERT INTO userdata_new
                SELECT userId, itemId, '$defaultServerId', played, favorite, playbackPositionTicks, toBeSynced
                FROM userdata
            """
                        .trimIndent(),
                )

                db.execSQL("DROP TABLE userdata")
                db.execSQL("ALTER TABLE userdata_new RENAME TO userdata")
            }
        }

    val MIGRATION_23_24 =
        object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS jellyseerr_config")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS jellyseerr_config (
                        jellyfinServerId TEXT NOT NULL,
                        jellyfinUserId TEXT NOT NULL,
                        serverUrl TEXT NOT NULL,
                        isLoggedIn INTEGER NOT NULL,
                        username TEXT,
                        userId INTEGER,
                        permissions INTEGER,
                        PRIMARY KEY(jellyfinServerId, jellyfinUserId)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL("DROP TABLE IF EXISTS jellyseerr_requests")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS jellyseerr_requests (
                        id INTEGER NOT NULL,
                        jellyfinServerId TEXT NOT NULL,
                        jellyfinUserId TEXT NOT NULL,
                        status INTEGER NOT NULL,
                        mediaType TEXT NOT NULL,
                        tmdbId INTEGER,
                        tvdbId INTEGER,
                        title TEXT NOT NULL,
                        posterPath TEXT,
                        requestedAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        requestedByName TEXT,
                        requestedByAvatar TEXT,
                        cachedAt INTEGER NOT NULL,
                        mediaTitle TEXT,
                        mediaName TEXT,
                        mediaBackdropPath TEXT,
                        mediaReleaseDate TEXT,
                        mediaFirstAirDate TEXT,
                        mediaStatus INTEGER,
                        PRIMARY KEY(id, jellyfinServerId, jellyfinUserId)
                    )
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_24_25 =
        object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN serverId TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "ALTER TABLE downloads ADD COLUMN userId TEXT NOT NULL DEFAULT '00000000-0000-0000-0000-000000000000'",
                )
            }
        }

    val MIGRATION_25_26 =
        object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS audiobookshelf_config (
                        jellyfinServerId TEXT NOT NULL,
                        jellyfinUserId TEXT NOT NULL,
                        serverUrl TEXT NOT NULL,
                        absUserId TEXT NOT NULL,
                        username TEXT NOT NULL,
                        isLoggedIn INTEGER NOT NULL,
                        lastSync INTEGER NOT NULL,
                        PRIMARY KEY(jellyfinServerId, jellyfinUserId)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS audiobookshelf_libraries (
                        id TEXT NOT NULL,
                        jellyfinServerId TEXT NOT NULL,
                        jellyfinUserId TEXT NOT NULL,
                        name TEXT NOT NULL,
                        mediaType TEXT NOT NULL,
                        icon TEXT,
                        displayOrder INTEGER NOT NULL,
                        totalItems INTEGER NOT NULL,
                        totalDuration REAL,
                        lastUpdated INTEGER NOT NULL,
                        cachedAt INTEGER NOT NULL,
                        PRIMARY KEY(id, jellyfinServerId, jellyfinUserId)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS audiobookshelf_items (
                        id TEXT NOT NULL,
                        jellyfinServerId TEXT NOT NULL,
                        jellyfinUserId TEXT NOT NULL,
                        libraryId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        authorName TEXT,
                        narratorName TEXT,
                        seriesName TEXT,
                        seriesSequence TEXT,
                        mediaType TEXT NOT NULL,
                        duration REAL,
                        coverUrl TEXT,
                        description TEXT,
                        publishedYear TEXT,
                        genres TEXT,
                        numTracks INTEGER,
                        numChapters INTEGER,
                        addedAt INTEGER,
                        updatedAt INTEGER,
                        cachedAt INTEGER NOT NULL,
                        PRIMARY KEY(id, jellyfinServerId, jellyfinUserId)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS audiobookshelf_progress (
                        id TEXT NOT NULL,
                        jellyfinServerId TEXT NOT NULL,
                        jellyfinUserId TEXT NOT NULL,
                        libraryItemId TEXT NOT NULL,
                        episodeId TEXT,
                        currentTime REAL NOT NULL,
                        duration REAL NOT NULL,
                        progress REAL NOT NULL,
                        isFinished INTEGER NOT NULL,
                        lastUpdate INTEGER NOT NULL,
                        startedAt INTEGER NOT NULL,
                        finishedAt INTEGER,
                        pendingSync INTEGER NOT NULL,
                        PRIMARY KEY(id, jellyfinServerId, jellyfinUserId)
                    )
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_26_27 =
        object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE jellyseerr_requests ADD COLUMN is4k INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL("ALTER TABLE jellyseerr_requests ADD COLUMN serverId INTEGER")
                db.execSQL("ALTER TABLE jellyseerr_requests ADD COLUMN profileId INTEGER")
                db.execSQL("ALTER TABLE jellyseerr_requests ADD COLUMN rootFolder TEXT")
                db.execSQL("ALTER TABLE jellyseerr_requests ADD COLUMN seasonsJson TEXT")
            }
        }

    val MIGRATION_27_28 =
        object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE jellyseerr_requests ADD COLUMN mediaStatus4k INTEGER")
            }
        }

    val MIGRATION_28_29 =
        object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN imageUrl TEXT")
                db.execSQL("ALTER TABLE downloads ADD COLUMN seriesName TEXT")
                db.execSQL("ALTER TABLE downloads ADD COLUMN seasonNumber INTEGER")
                db.execSQL("ALTER TABLE downloads ADD COLUMN episodeNumber INTEGER")
                db.execSQL("ALTER TABLE downloads ADD COLUMN releaseYear TEXT")
                db.execSQL("ALTER TABLE downloads ADD COLUMN runtimeTicks INTEGER")
            }
        }

    val MIGRATION_29_30 =
        object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE movies ADD COLUMN tmdbReviews TEXT")
                db.execSQL("ALTER TABLE movies ADD COLUMN mdbRatings TEXT")
                db.execSQL("ALTER TABLE shows ADD COLUMN tmdbReviews TEXT")
                db.execSQL("ALTER TABLE shows ADD COLUMN mdbRatings TEXT")
            }
        }

    val MIGRATION_30_31 =
        object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN seriesImageUrl TEXT")
            }
        }

    val MIGRATION_31_32 =
        object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS item_metadata_cache (
                        itemId TEXT PRIMARY KEY NOT NULL,
                        tmdbReviews TEXT NOT NULL,
                        mdbRatings TEXT NOT NULL,
                        lastUpdated INTEGER NOT NULL
                    )
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_32_33 =
        object : Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN folderPath TEXT")
            }
        }

    val MIGRATION_33_34 =
        object : Migration(33, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN seriesId TEXT")
            }
        }

    val MIGRATION_34_35 =
        object : Migration(34, 35) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS jellyseerr_addresses (
                        id TEXT NOT NULL PRIMARY KEY,
                        jellyfinServerId TEXT NOT NULL,
                        jellyfinUserId TEXT NOT NULL,
                        address TEXT NOT NULL
                    )""",
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS audiobookshelf_addresses (
                        id TEXT NOT NULL PRIMARY KEY,
                        jellyfinServerId TEXT NOT NULL,
                        jellyfinUserId TEXT NOT NULL,
                        address TEXT NOT NULL
                    )""",
                )
            }
        }

    val MIGRATION_35_36 =
        object : Migration(35, 36) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS jellyfin_stats_cache (
                        serverId TEXT PRIMARY KEY NOT NULL,
                        movieCount INTEGER NOT NULL,
                        seriesCount INTEGER NOT NULL,
                        episodeCount INTEGER NOT NULL,
                        boxsetCount INTEGER NOT NULL,
                        lastUpdated INTEGER NOT NULL
                    )
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_36_37 =
        object : Migration(36, 37) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS abs_downloads (
                        id TEXT NOT NULL PRIMARY KEY,
                        libraryItemId TEXT NOT NULL,
                        episodeId TEXT,
                        jellyfinServerId TEXT NOT NULL,
                        jellyfinUserId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        authorName TEXT,
                        mediaType TEXT NOT NULL,
                        coverUrl TEXT,
                        duration REAL NOT NULL,
                        status TEXT NOT NULL,
                        progress REAL NOT NULL,
                        bytesDownloaded INTEGER NOT NULL,
                        totalBytes INTEGER NOT NULL,
                        tracksTotal INTEGER NOT NULL,
                        tracksDownloaded INTEGER NOT NULL,
                        error TEXT,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        localDirPath TEXT,
                        serializedSession TEXT
                    )
                    """
                        .trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS index_abs_downloads_item
                    ON abs_downloads (libraryItemId, episodeId, jellyfinServerId, jellyfinUserId)
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_37_38 =
        object : Migration(37, 38) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE audiobookshelf_items ADD COLUMN serializedEpisodes TEXT")
            }
        }

    val MIGRATION_38_39 =
        object : Migration(38, 39) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE abs_downloads ADD COLUMN episodeDescription TEXT")
                db.execSQL("ALTER TABLE abs_downloads ADD COLUMN publishedAt INTEGER")
            }
        }

    val MIGRATION_39_40 =
        object : Migration(39, 40) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `genre_cache`")
                db.execSQL("DROP TABLE IF EXISTS `show_genre_cache`")
                db.execSQL("DROP TABLE IF EXISTS `genre_movie_cache`")
                db.execSQL("DROP TABLE IF EXISTS `genre_show_cache`")
                db.execSQL("DROP TABLE IF EXISTS `studio_cache`")
                db.execSQL("DROP TABLE IF EXISTS `library_cache`")
                db.execSQL("DROP TABLE IF EXISTS `movie_section_cache`")
                db.execSQL("DROP TABLE IF EXISTS `boxset_cache`")
                db.execSQL("DROP TABLE IF EXISTS `boxset_cache_metadata`")
                db.execSQL("DROP TABLE IF EXISTS `item_metadata_cache`")
                db.execSQL("DROP TABLE IF EXISTS `person_section_cache`")
                db.execSQL("DROP TABLE IF EXISTS `top_people_cache`")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `genre_cache` (
                        `genreName` TEXT NOT NULL,
                        `serverId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `lastFetchedTimestamp` INTEGER NOT NULL,
                        `movieCount` INTEGER NOT NULL,
                        PRIMARY KEY(`genreName`, `serverId`, `userId`)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `show_genre_cache` (
                        `genreName` TEXT NOT NULL,
                        `serverId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `lastFetchedTimestamp` INTEGER NOT NULL,
                        `showCount` INTEGER NOT NULL,
                        PRIMARY KEY(`genreName`, `serverId`, `userId`)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `genre_movie_cache` (
                        `genreName` TEXT NOT NULL,
                        `movieId` TEXT NOT NULL,
                        `serverId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `movieData` TEXT NOT NULL,
                        `position` INTEGER NOT NULL,
                        `cachedTimestamp` INTEGER NOT NULL,
                        PRIMARY KEY(`genreName`, `movieId`, `serverId`, `userId`)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `genre_show_cache` (
                        `genreName` TEXT NOT NULL,
                        `showId` TEXT NOT NULL,
                        `serverId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `showData` TEXT NOT NULL,
                        `position` INTEGER NOT NULL,
                        `cachedTimestamp` INTEGER NOT NULL,
                        PRIMARY KEY(`genreName`, `showId`, `serverId`, `userId`)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `studio_cache` (
                        `studioId` TEXT NOT NULL,
                        `serverId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `studioData` TEXT NOT NULL,
                        `position` INTEGER NOT NULL,
                        `cachedTimestamp` INTEGER NOT NULL,
                        PRIMARY KEY(`studioId`, `serverId`, `userId`)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `library_cache` (
                        `libraryId` TEXT NOT NULL,
                        `itemId` TEXT NOT NULL,
                        `serverId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `itemName` TEXT NOT NULL,
                        `originalTitle` TEXT,
                        `overview` TEXT NOT NULL,
                        `itemType` TEXT NOT NULL,
                        `productionYear` INTEGER,
                        `communityRating` REAL,
                        `criticRating` REAL,
                        `primaryImageUrl` TEXT,
                        `backdropImageUrl` TEXT,
                        `logoImageUrl` TEXT,
                        `thumbImageUrl` TEXT,
                        `showPrimaryImageUrl` TEXT,
                        `showBackdropImageUrl` TEXT,
                        `showLogoImageUrl` TEXT,
                        `genres` TEXT NOT NULL,
                        `played` INTEGER NOT NULL,
                        `favorite` INTEGER NOT NULL,
                        `playbackPositionTicks` INTEGER NOT NULL,
                        `runtimeTicks` INTEGER NOT NULL,
                        `episodeCount` INTEGER,
                        `seasonCount` INTEGER,
                        `unplayedItemCount` INTEGER,
                        `officialRating` TEXT,
                        `status` TEXT NOT NULL,
                        `premiereDate` TEXT,
                        `endDate` TEXT,
                        `tagline` TEXT,
                        `trailer` TEXT,
                        `cacheTimestamp` INTEGER NOT NULL,
                        `sortBy` TEXT NOT NULL,
                        `sortDescending` INTEGER NOT NULL,
                        `filterType` TEXT NOT NULL,
                        PRIMARY KEY(`libraryId`, `itemId`, `serverId`, `userId`)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `movie_section_cache` (
                        `sectionId` TEXT NOT NULL,
                        `serverId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `referenceMovieData` TEXT NOT NULL,
                        `recommendedItemsData` TEXT NOT NULL,
                        `sectionType` TEXT NOT NULL,
                        `cachedTimestamp` INTEGER NOT NULL,
                        PRIMARY KEY(`sectionId`, `serverId`, `userId`)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `boxset_cache` (
                        `itemId` TEXT NOT NULL,
                        `serverId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `boxSetIds` TEXT NOT NULL,
                        `lastUpdated` INTEGER NOT NULL,
                        PRIMARY KEY(`itemId`, `serverId`, `userId`)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `boxset_cache_metadata` (
                        `serverId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `lastFullBuild` INTEGER NOT NULL,
                        `cacheVersion` INTEGER NOT NULL,
                        PRIMARY KEY(`serverId`, `userId`)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `item_metadata_cache` (
                        `itemId` TEXT NOT NULL,
                        `serverId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `tmdbReviews` TEXT NOT NULL,
                        `mdbRatings` TEXT NOT NULL,
                        `lastUpdated` INTEGER NOT NULL,
                        PRIMARY KEY(`itemId`, `serverId`, `userId`)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `person_section_cache` (
                        `cacheKey` TEXT NOT NULL,
                        `serverId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `personData` TEXT NOT NULL,
                        `itemsData` TEXT NOT NULL,
                        `sectionType` TEXT NOT NULL,
                        `cachedTimestamp` INTEGER NOT NULL,
                        PRIMARY KEY(`cacheKey`, `serverId`, `userId`)
                    )
                    """
                        .trimIndent(),
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `top_people_cache` (
                        `personType` TEXT NOT NULL,
                        `serverId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `peopleData` TEXT NOT NULL,
                        `cachedTimestamp` INTEGER NOT NULL,
                        PRIMARY KEY(`personType`, `serverId`, `userId`)
                    )
                    """
                        .trimIndent(),
                )
                db.execSQL(
                    "DELETE FROM downloads WHERE serverId = '' OR userId = '00000000-0000-0000-0000-000000000000'",
                )
            }
        }

    val MIGRATION_40_41 =
        object : Migration(40, 41) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_movies_server ON movies(serverId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_shows_server ON shows(serverId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_seasons_server ON seasons(serverId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_episodes_server ON episodes(serverId)")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS idx_userdata_server_user ON userdata(serverId, userId)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_userdata_item ON userdata(itemId)")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS idx_downloads_scoped ON downloads(itemId, serverId, userId)",
                )
            }
        }

    val MIGRATION_41_42 =
        object : Migration(41, 42) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE userdata ADD COLUMN audioStreamIndex INTEGER DEFAULT NULL")
                db.execSQL(
                    "ALTER TABLE userdata ADD COLUMN subtitleStreamIndex INTEGER DEFAULT NULL",
                )
            }
        }

    val MIGRATION_42_43 =
        object : Migration(42, 43) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE users ADD COLUMN isAdmin INTEGER NOT NULL DEFAULT 0")
            }
        }

    val MIGRATION_43_44 =
        object : Migration(43, 44) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE userdata ADD COLUMN likes INTEGER NOT NULL DEFAULT 0")
            }
        }

    val MIGRATION_44_45 =
        object : Migration(44, 45) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE item_metadata_cache ADD COLUMN mdbRatingBadges TEXT NOT NULL DEFAULT '{\"certifiedFresh\":false,\"verifiedHot\":false}'",
                )
            }
        }

    val MIGRATION_45_46 =
        object : Migration(45, 46) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE item_metadata_cache ADD COLUMN omdbAwards TEXT")
            }
        }

    val MIGRATION_46_47 =
        object : Migration(46, 47) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `audible_ratings` (
                        `itemId` TEXT NOT NULL,
                        `jellyfinServerId` TEXT NOT NULL,
                        `jellyfinUserId` TEXT NOT NULL,
                        `asin` TEXT NOT NULL,
                        `rating` REAL NOT NULL,
                        `numRatings` INTEGER,
                        `fetchedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`itemId`, `jellyfinServerId`, `jellyfinUserId`)
                    )
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_47_48 =
        object : Migration(47, 48) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE downloads ADD COLUMN storageVolumeId TEXT NOT NULL DEFAULT 'primary'",
                )
            }
        }

    val MIGRATION_48_49 =
        object : Migration(48, 49) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE abs_downloads ADD COLUMN storageVolumeId TEXT NOT NULL DEFAULT 'primary'",
                )
            }
        }

    val MIGRATION_49_50 =
        object : Migration(49, 50) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `music_queue` (
                        `position` INTEGER NOT NULL,
                        `trackId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `artist` TEXT,
                        `albumId` TEXT,
                        `album` TEXT,
                        `durationMs` INTEGER NOT NULL,
                        `imageUrl` TEXT,
                        `normalizationGain` REAL,
                        `indexNumber` INTEGER,
                        `discNumber` INTEGER,
                        `serverId` TEXT NOT NULL,
                        PRIMARY KEY(`position`)
                    )
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_50_51 =
        object : Migration(50, 51) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `music_tracks` (
                        `id` TEXT NOT NULL,
                        `serverId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `artist` TEXT,
                        `artistId` TEXT,
                        `albumId` TEXT,
                        `albumName` TEXT,
                        `indexNumber` INTEGER,
                        `discNumber` INTEGER,
                        `productionYear` INTEGER,
                        `runtimeTicks` INTEGER NOT NULL,
                        `images` TEXT,
                        `localFilePath` TEXT,
                        `localImagePath` TEXT,
                        PRIMARY KEY(`id`, `serverId`, `userId`)
                    )
                    """
                        .trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_music_tracks_serverId_userId` ON `music_tracks` (`serverId`, `userId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_music_tracks_albumId_serverId_userId` ON `music_tracks` (`albumId`, `serverId`, `userId`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `music_albums` (
                        `id` TEXT NOT NULL,
                        `serverId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `artist` TEXT,
                        `artistId` TEXT,
                        `productionYear` INTEGER,
                        `songCount` INTEGER,
                        `runtimeTicks` INTEGER NOT NULL,
                        `images` TEXT,
                        `localImagePath` TEXT,
                        PRIMARY KEY(`id`, `serverId`, `userId`)
                    )
                    """
                        .trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_music_albums_serverId_userId` ON `music_albums` (`serverId`, `userId`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `music_lyrics` (
                        `trackId` TEXT NOT NULL,
                        `serverId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `lyricsJson` TEXT NOT NULL,
                        `cachedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`trackId`, `serverId`, `userId`)
                    )
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_51_52 =
        object : Migration(51, 52) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN playlistId TEXT")
            }
        }

    val MIGRATION_52_53 =
        object : Migration(52, 53) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS home_cache (
                        `key` TEXT NOT NULL PRIMARY KEY,
                        json TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """,
                )
            }
        }

    val MIGRATION_53_54 =
        object : Migration(53, 54) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE audiobookshelf_items ADD COLUMN numEpisodesIncomplete INTEGER",
                )
            }
        }

    val MIGRATION_54_55 =
        object : Migration(54, 55) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `audiobookshelf_episodes` (
                        id TEXT NOT NULL,
                        libraryItemId TEXT NOT NULL,
                        jellyfinServerId TEXT NOT NULL,
                        jellyfinUserId TEXT NOT NULL,
                        oldEpisodeId TEXT,
                        episodeIndex INTEGER,
                        season TEXT,
                        episode TEXT,
                        episodeType TEXT,
                        title TEXT NOT NULL,
                        subtitle TEXT,
                        description TEXT,
                        enclosureUrl TEXT,
                        enclosureType TEXT,
                        enclosureLength TEXT,
                        guid TEXT,
                        pubDate TEXT,
                        serializedChapters TEXT,
                        serializedAudioFile TEXT,
                        serializedAudioTrack TEXT,
                        publishedAt INTEGER,
                        addedAt INTEGER,
                        updatedAt INTEGER,
                        duration REAL,
                        size INTEGER,
                        PRIMARY KEY(id, libraryItemId, jellyfinServerId, jellyfinUserId),
                        FOREIGN KEY(libraryItemId, jellyfinServerId, jellyfinUserId)
                            REFERENCES audiobookshelf_items(id, jellyfinServerId, jellyfinUserId)
                            ON DELETE CASCADE
                    )
                    """
                        .trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS index_audiobookshelf_episodes_libraryItemId_jellyfinServerId_jellyfinUserId
                    ON audiobookshelf_episodes (libraryItemId, jellyfinServerId, jellyfinUserId)
                    """
                        .trimIndent(),
                )
                db.execSQL("ALTER TABLE audiobookshelf_items DROP COLUMN serializedEpisodes")
            }
        }

    val MIGRATION_55_56 =
        object : Migration(55, 56) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `jellyseerr_discover_filters` (
                        jellyfinServerId TEXT NOT NULL,
                        jellyfinUserId TEXT NOT NULL,
                        filterContextKey TEXT NOT NULL,
                        sortBy TEXT NOT NULL,
                        filterOptionsJson TEXT NOT NULL,
                        PRIMARY KEY(jellyfinServerId, jellyfinUserId, filterContextKey)
                    )
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_56_57 =
        object : Migration(56, 57) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_home_sections` (
                        id TEXT NOT NULL,
                        sessionKey TEXT NOT NULL,
                        position INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        sourceType TEXT NOT NULL,
                        sourceValue TEXT NOT NULL,
                        includeItemTypes TEXT NOT NULL,
                        itemLimit INTEGER NOT NULL,
                        sortBy TEXT NOT NULL,
                        sortDescending INTEGER NOT NULL,
                        randomOrder INTEGER NOT NULL,
                        cardStyle TEXT NOT NULL,
                        enabled INTEGER NOT NULL,
                        seasonStart TEXT,
                        seasonEnd TEXT,
                        PRIMARY KEY(id)
                    )
                    """
                        .trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_custom_home_sections_sessionKey` ON `custom_home_sections` (sessionKey)",
                )
            }
        }

    val MIGRATION_57_58 =
        object : Migration(57, 58) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `home_layout_preferences` (
                        sessionKey TEXT NOT NULL,
                        sectionKey TEXT NOT NULL,
                        position INTEGER NOT NULL,
                        visible INTEGER NOT NULL,
                        maxCount INTEGER,
                        PRIMARY KEY(sessionKey, sectionKey)
                    )
                    """
                        .trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_home_layout_preferences_sessionKey` ON `home_layout_preferences` (sessionKey)",
                )
            }
        }

    val MIGRATION_58_59 =
        object : Migration(58, 59) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `studio_cache`")
            }
        }

    val MIGRATION_59_60 =
        object : Migration(59, 60) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE `custom_home_sections` SET includeItemTypes = 'MOVIE,SERIES' WHERE includeItemTypes IS NULL OR includeItemTypes = ''",
                )
            }
        }

    val MIGRATION_60_61 =
        object : Migration(60, 61) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `mediastreams` ADD COLUMN `isForced` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE `mediastreams` ADD COLUMN `isHearingImpaired` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL("ALTER TABLE `mediastreams` ADD COLUMN `profile` TEXT")
            }
        }

    val MIGRATION_61_62 =
        object : Migration(61, 62) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `custom_home_sections` ADD COLUMN `filtersJson` TEXT")
            }
        }

    val MIGRATION_62_63 =
        object : Migration(62, 63) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `jellyseerr_requests` ADD COLUMN `mediaAddedAt` INTEGER")
                db.execSQL("ALTER TABLE `jellyseerr_requests` ADD COLUMN `jellyfinMediaId` TEXT")
            }
        }

    val MIGRATION_63_64 =
        object : Migration(63, 64) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `segments_new`")
                db.execSQL(
                    "CREATE TABLE `segments_new` (" +
                        "`itemId` TEXT NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`startTicks` INTEGER NOT NULL, " +
                        "`endTicks` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`itemId`, `type`))",
                )
                db.execSQL(
                    "INSERT INTO `segments_new` (`itemId`, `type`, `startTicks`, `endTicks`) " +
                        "SELECT `itemId`, `type`, `startTicks`, `endTicks` FROM `segments`",
                )
                db.execSQL("DROP TABLE `segments`")
                db.execSQL("ALTER TABLE `segments_new` RENAME TO `segments`")
            }
        }

    val MIGRATION_64_65 =
        object : Migration(64, 65) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `deleted_items` (" +
                        "`itemId` TEXT NOT NULL, " +
                        "`serverId` TEXT NOT NULL, " +
                        "`deletedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`itemId`))",
                )
            }
        }

    val MIGRATION_65_66 =
        object : Migration(65, 66) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `users` ADD COLUMN `canAccessLiveTv` INTEGER DEFAULT NULL")
            }
        }

    val MIGRATION_66_67 =
        object : Migration(66, 67) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `userdata` ADD COLUMN `lastPlayedAt` INTEGER DEFAULT NULL")
            }
        }

    val MIGRATION_67_68 =
        object : Migration(67, 68) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `users` ADD COLUMN `canDownload` INTEGER DEFAULT NULL")
            }
        }

    val MIGRATION_68_69 =
        object : Migration(68, 69) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `userdata` ADD COLUMN `unplayedItemCount` INTEGER DEFAULT NULL",
                )
                db.execSQL("ALTER TABLE `userdata` ADD COLUMN `playCount` INTEGER DEFAULT NULL")
            }
        }

    val MIGRATION_69_70 =
        object : Migration(69, 70) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `library_cache`")
                db.execSQL("DROP TABLE IF EXISTS `movie_section_cache`")
            }
        }

    val MIGRATION_70_71 =
        object : Migration(70, 71) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `wikidata_awards_cache` (" +
                        "`subjectType` TEXT NOT NULL, " +
                        "`tmdbId` TEXT NOT NULL, " +
                        "`awards` TEXT NOT NULL, " +
                        "`confirmed` INTEGER NOT NULL, " +
                        "`fetchedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`subjectType`, `tmdbId`))",
                )
            }
        }

    val MIGRATION_71_72 =
        object : Migration(71, 72) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `mediastreams` ADD COLUMN `isOriginal` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE `mediastreams` ADD COLUMN `localizedLanguage` TEXT DEFAULT NULL",
                )
                db.execSQL(
                    "ALTER TABLE `mediastreams` ADD COLUMN `localizedForced` TEXT DEFAULT NULL",
                )
                db.execSQL(
                    "ALTER TABLE `mediastreams` ADD COLUMN `localizedExternal` TEXT DEFAULT NULL",
                )
                db.execSQL(
                    "ALTER TABLE `mediastreams` ADD COLUMN `localizedHearingImpaired` TEXT DEFAULT NULL",
                )
                db.execSQL(
                    "ALTER TABLE `mediastreams` ADD COLUMN `localizedOriginal` TEXT DEFAULT NULL",
                )
            }
        }

    val MIGRATION_72_73 =
        object : Migration(72, 73) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `music_tracks` ADD COLUMN `normalizationGain` REAL DEFAULT NULL",
                )
                db.execSQL(
                    "ALTER TABLE `music_tracks` ADD COLUMN `albumNormalizationGain` REAL DEFAULT NULL",
                )
                db.execSQL(
                    "ALTER TABLE `music_queue` ADD COLUMN `albumNormalizationGain` REAL DEFAULT NULL",
                )
            }
        }

    val MIGRATION_73_74 =
        object : Migration(73, 74) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `boxset_cache`")
                db.execSQL("DROP TABLE IF EXISTS `boxset_cache_metadata`")
            }
        }

    val MIGRATION_74_75 =
        object : Migration(74, 75) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf(
                        "albumCount",
                        "songCount",
                        "artistCount",
                        "musicVideoCount",
                        "bookCount",
                        "trailerCount",
                        "programCount",
                        "itemCount",
                    )
                    .forEach { column ->
                        db.execSQL(
                            "ALTER TABLE `jellyfin_stats_cache` ADD COLUMN `$column` INTEGER NOT NULL DEFAULT 0",
                        )
                    }
            }
        }

    val MIGRATION_75_76 =
        object : Migration(75, 76) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS server_storage_cache (
                        serverId TEXT NOT NULL PRIMARY KEY,
                        payload TEXT NOT NULL,
                        lastUpdated INTEGER NOT NULL
                    )
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_76_77 =
        object : Migration(76, 77) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `mediastreams` ADD COLUMN `hdr10PlusPresentFlag` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "UPDATE `mediastreams` SET `videoRangeType` = 'HDR10Plus' WHERE `videoRangeType` = 'HDR10_PLUS'",
                )
                db.execSQL(
                    "UPDATE `mediastreams` SET `videoRangeType` = 'DOVIWithHDR10' WHERE `videoRangeType` = 'DOVI_WITH_HDR10'",
                )
                db.execSQL(
                    "UPDATE `mediastreams` SET `videoRangeType` = 'DOVIWithHLG' WHERE `videoRangeType` = 'DOVI_WITH_HLG'",
                )
                db.execSQL(
                    "UPDATE `mediastreams` SET `videoRangeType` = 'DOVIWithSDR' WHERE `videoRangeType` = 'DOVI_WITH_SDR'",
                )
                db.execSQL(
                    "UPDATE `mediastreams` SET `videoRangeType` = 'DOVIWithEL' WHERE `videoRangeType` = 'DOVI_WITH_EL'",
                )
                db.execSQL(
                    "UPDATE `mediastreams` SET `videoRangeType` = 'DOVIWithHDR10Plus' WHERE `videoRangeType` = 'DOVI_WITH_HDR10_PLUS'",
                )
                db.execSQL(
                    "UPDATE `mediastreams` SET `videoRangeType` = 'DOVIWithELHDR10Plus' WHERE `videoRangeType` = 'DOVI_WITH_ELHDR10_PLUS'",
                )
                db.execSQL(
                    "UPDATE `mediastreams` SET `videoRangeType` = 'DOVIInvalid' WHERE `videoRangeType` = 'DOVI_INVALID'",
                )
                db.execSQL(
                    "UPDATE `mediastreams` SET `videoRangeType` = 'Unknown' WHERE `videoRangeType` = 'UNKNOWN'",
                )
            }
        }

    val MIGRATION_77_78 =
        object : Migration(77, 78) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `audiobookshelf_bookmarks` (
                        `jellyfinServerId` TEXT NOT NULL,
                        `jellyfinUserId` TEXT NOT NULL,
                        `libraryItemId` TEXT NOT NULL,
                        `time` INTEGER NOT NULL,
                        `serverTime` REAL NOT NULL,
                        `title` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `pendingSync` INTEGER NOT NULL DEFAULT 0,
                        `deleted` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`jellyfinServerId`, `jellyfinUserId`, `libraryItemId`, `time`)
                    )
                    """
                        .trimIndent(),
                )
            }
        }

    val MIGRATION_78_79 =
        object : Migration(78, 79) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `serverAddressMemory` (
                        `serverId` TEXT NOT NULL,
                        `networkKey` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `lastSucceededAt` INTEGER NOT NULL,
                        PRIMARY KEY(`serverId`, `networkKey`),
                        FOREIGN KEY(`serverId`) REFERENCES `servers`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """
                        .trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_serverAddressMemory_serverId` " +
                        "ON `serverAddressMemory` (`serverId`)",
                )
            }
        }

    val MIGRATION_79_80 =
        object : Migration(79, 80) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE item_metadata_cache ADD COLUMN watchProviders TEXT")
            }
        }

    val MIGRATION_80_81 =
        object : Migration(80, 81) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `audiobookshelf_progress` ADD COLUMN `pendingTimeListened` REAL NOT NULL DEFAULT 0",
                )
                db.execSQL("ALTER TABLE `audiobookshelf_progress` ADD COLUMN `localSessionId` TEXT")
            }
        }

    val MIGRATION_81_82 =
        object : Migration(81, 82) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `transcodeBitrate` INTEGER")
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `transcodeMaxWidth` INTEGER")
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `burnSubtitleIndex` INTEGER")
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `transcodeSessionId` TEXT")
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `transcodedContainer` TEXT")
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `transcodeAudioIndex` INTEGER")
            }
        }

    val MIGRATION_82_83 =
        object : Migration(82, 83) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `music_queue` ADD COLUMN `artistId` TEXT")
            }
        }

    val MIGRATION_83_84 =
        object : Migration(83, 84) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `lastfm_artist_cache` (" +
                        "`artistKey` TEXT NOT NULL, " +
                        "`tracks` TEXT NOT NULL, " +
                        "`confirmed` INTEGER NOT NULL, " +
                        "`fetchedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`artistKey`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `lastfm_popular_cache` (" +
                        "`serverId` TEXT NOT NULL, " +
                        "`userId` TEXT NOT NULL, " +
                        "`artistId` TEXT NOT NULL, " +
                        "`trackIds` TEXT NOT NULL, " +
                        "`trackCount` INTEGER NOT NULL, " +
                        "`lastFmVersion` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`serverId`, `userId`, `artistId`))",
                )
            }
        }

    val MIGRATION_84_85 =
        object : Migration(84, 85) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf(
                        "bitRate" to "INTEGER",
                        "bitDepth" to "INTEGER",
                        "sampleRate" to "INTEGER",
                        "frameRate" to "REAL",
                        "level" to "REAL",
                        "aspectRatio" to "TEXT",
                        "colorSpace" to "TEXT",
                        "colorTransfer" to "TEXT",
                        "colorPrimaries" to "TEXT",
                        "pixelFormat" to "TEXT",
                        "refFrames" to "INTEGER",
                        "dvVersionMajor" to "INTEGER",
                        "dvVersionMinor" to "INTEGER",
                        "dvProfile" to "INTEGER",
                        "dvLevel" to "INTEGER",
                        "rpuPresentFlag" to "INTEGER",
                        "elPresentFlag" to "INTEGER",
                        "blPresentFlag" to "INTEGER",
                        "dvBlSignalCompatibilityId" to "INTEGER",
                    )
                    .forEach { (column, type) ->
                        db.execSQL("ALTER TABLE `mediastreams` ADD COLUMN `$column` $type")
                    }
                db.execSQL(
                    "ALTER TABLE `mediastreams` ADD COLUMN `isInterlaced` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL("ALTER TABLE `sources` ADD COLUMN `bitrate` INTEGER")
                db.execSQL("ALTER TABLE `sources` ADD COLUMN `container` TEXT")
            }
        }

    val MIGRATION_85_86 =
        object : Migration(85, 86) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `segments_new`")
                db.execSQL(
                    "CREATE TABLE `segments_new` (" +
                        "`itemId` TEXT NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`startTicks` INTEGER NOT NULL, " +
                        "`endTicks` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`itemId`, `type`, `startTicks`))",
                )
                db.execSQL(
                    "INSERT INTO `segments_new` (`itemId`, `type`, `startTicks`, `endTicks`) " +
                        "SELECT `itemId`, `type`, `startTicks`, `endTicks` FROM `segments`",
                )
                db.execSQL("DROP TABLE `segments`")
                db.execSQL("ALTER TABLE `segments_new` RENAME TO `segments`")
            }
        }

    val MIGRATION_86_87 =
        object : Migration(86, 87) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `jellyseerr_requests` ADD COLUMN `jellyfinMediaId4k` TEXT")
            }
        }

    val MIGRATION_87_88 =
        object : Migration(87, 88) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `wikidata_franchise_titles` (" +
                        "`imdbId` TEXT NOT NULL, " +
                        "`entityId` TEXT, " +
                        "`groupRefs` TEXT NOT NULL, " +
                        "`linkRefs` TEXT NOT NULL, " +
                        "`fetchedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`imdbId`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `wikidata_franchise_entities` (" +
                        "`entityId` TEXT NOT NULL, " +
                        "`label` TEXT, " +
                        "`types` TEXT NOT NULL, " +
                        "`parents` TEXT NOT NULL, " +
                        "`logo` TEXT, " +
                        "`fetchedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`entityId`))",
                )
            }
        }

    val MIGRATION_88_89 =
        object : Migration(88, 89) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `seerr_artwork` (" +
                        "`key` TEXT NOT NULL, " +
                        "`tmdbId` INTEGER NOT NULL, " +
                        "`mediaType` TEXT NOT NULL, " +
                        "`title` TEXT, " +
                        "`posterPath` TEXT, " +
                        "`backdropPath` TEXT, " +
                        "`releaseDate` TEXT, " +
                        "`firstAirDate` TEXT, " +
                        "`voteAverage` REAL, " +
                        "`fetchedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`key`))",
                )
            }
        }

    val MIGRATION_89_90 =
        object : Migration(89, 90) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `movies` ADD COLUMN `providerIds` TEXT")
                db.execSQL("ALTER TABLE `movies` ADD COLUMN `externalUrls` TEXT")
                db.execSQL("ALTER TABLE `shows` ADD COLUMN `providerIds` TEXT")
                db.execSQL("ALTER TABLE `shows` ADD COLUMN `externalUrls` TEXT")
                db.execSQL("ALTER TABLE `shows` ADD COLUMN `tagline` TEXT")
                db.execSQL("ALTER TABLE `seasons` ADD COLUMN `productionYear` INTEGER")
                db.execSQL("ALTER TABLE `seasons` ADD COLUMN `premiereDate` TEXT")
                db.execSQL("ALTER TABLE `episodes` ADD COLUMN `people` TEXT")
                db.execSQL("ALTER TABLE `music_albums` ADD COLUMN `overview` TEXT")
                db.execSQL("ALTER TABLE `music_albums` ADD COLUMN `externalUrls` TEXT")
                db.execSQL("ALTER TABLE `music_albums` ADD COLUMN `artistImagePath` TEXT")
                db.execSQL("ALTER TABLE `abs_downloads` ADD COLUMN `authorDescription` TEXT")
                db.execSQL("ALTER TABLE `abs_downloads` ADD COLUMN `authorImagePath` TEXT")
                db.execSQL("ALTER TABLE `abs_downloads` ADD COLUMN `authorTitleCount` INTEGER")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `offline_plays` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `itemId` TEXT NOT NULL, `userId` TEXT NOT NULL, `serverId` TEXT NOT NULL, `playedAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_offline_plays_userId_serverId` ON `offline_plays` (`userId`, `serverId`)",
                )
            }
        }

    val MIGRATION_90_91 =
        object : Migration(90, 91) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `book_annotations` (`id` TEXT NOT NULL, `serverId` TEXT NOT NULL, `userId` TEXT NOT NULL, `itemId` TEXT NOT NULL, `kind` TEXT NOT NULL, `locator` TEXT, `page` INTEGER, `progression` REAL NOT NULL, `label` TEXT, `text` TEXT, `color` TEXT, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_book_annotations_serverId_userId_itemId` ON `book_annotations` (`serverId`, `userId`, `itemId`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `videos` (`id` TEXT NOT NULL, `serverId` TEXT NOT NULL, `name` TEXT NOT NULL, `originalTitle` TEXT, `overview` TEXT NOT NULL, `runtimeTicks` INTEGER NOT NULL, `premiereDate` TEXT, `communityRating` REAL, `officialRating` TEXT, `criticRating` REAL, `status` TEXT NOT NULL, `productionYear` INTEGER, `endDate` TEXT, `chapters` TEXT, `images` TEXT, `genres` TEXT, `tagline` TEXT, `people` TEXT, `providerIds` TEXT, `externalUrls` TEXT, `extraType` TEXT, PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `music_videos` (`id` TEXT NOT NULL, `serverId` TEXT NOT NULL, `name` TEXT NOT NULL, `originalTitle` TEXT, `overview` TEXT NOT NULL, `runtimeTicks` INTEGER NOT NULL, `premiereDate` TEXT, `dateCreated` TEXT, `productionYear` INTEGER, `communityRating` REAL, `officialRating` TEXT, `criticRating` REAL, `chapters` TEXT, `images` TEXT, `genres` TEXT, `studios` TEXT, `tags` TEXT, `tagline` TEXT, `people` TEXT, `providerIds` TEXT, `externalUrls` TEXT, `artists` TEXT, `artistItems` TEXT, `album` TEXT, `albumId` TEXT, `parentId` TEXT, PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `books` (`id` TEXT NOT NULL, `serverId` TEXT NOT NULL, `name` TEXT NOT NULL, `originalTitle` TEXT, `overview` TEXT NOT NULL, `runtimeTicks` INTEGER NOT NULL, `images` TEXT, `chapters` TEXT, `providerIds` TEXT, `externalUrls` TEXT, `seriesName` TEXT, `seriesIndex` INTEGER, `people` TEXT, `publisher` TEXT, `premiereDate` TEXT, `productionYear` INTEGER, `genres` TEXT, `tags` TEXT, `communityRating` REAL, `dateCreated` TEXT, `format` TEXT NOT NULL, `parentId` TEXT, PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `audiobook_parts` (`id` TEXT NOT NULL, `serverId` TEXT NOT NULL, `name` TEXT NOT NULL, `originalTitle` TEXT, `overview` TEXT NOT NULL, `runtimeTicks` INTEGER NOT NULL, `images` TEXT, `chapters` TEXT, `providerIds` TEXT, `externalUrls` TEXT, `album` TEXT, `people` TEXT, `publisher` TEXT, `premiereDate` TEXT, `productionYear` INTEGER, `genres` TEXT, `communityRating` REAL, `dateCreated` TEXT, `parentId` TEXT, `trackNumber` INTEGER, `discNumber` INTEGER, `container` TEXT, `bookPartCount` INTEGER, PRIMARY KEY(`id`))",
                )
            }
        }

    val MIGRATION_91_92 =
        object : Migration(91, 92) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf(
                        "`titleIgnorePrefix` TEXT",
                        "`authorNameLF` TEXT",
                        "`podcastAuthor` TEXT",
                        "`tags` TEXT",
                        "`publisher` TEXT",
                        "`language` TEXT",
                        "`explicit` INTEGER",
                        "`abridged` INTEGER",
                        "`size` INTEGER",
                        "`numEpisodes` INTEGER",
                    )
                    .forEach { column ->
                        db.execSQL("ALTER TABLE `audiobookshelf_items` ADD COLUMN $column")
                    }
                db.execSQL("UPDATE `audiobookshelf_items` SET `cachedAt` = 0")
            }
        }

    val MIGRATION_92_93 =
        object : Migration(92, 93) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `audiobookshelf_progress` ADD COLUMN `hideFromContinueListening` INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

    val MIGRATION_93_94 =
        object : Migration(93, 94) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `play_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `serverId` TEXT NOT NULL, `userId` TEXT NOT NULL, `itemId` TEXT NOT NULL, `sessionKey` TEXT NOT NULL, `deviceId` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `endedAt` INTEGER, `playedMs` INTEGER NOT NULL, `endPositionTicks` INTEGER NOT NULL, `runtimeTicks` INTEGER NOT NULL, `naturalEnd` INTEGER NOT NULL, `isLive` INTEGER NOT NULL, `playMethod` TEXT, `synced` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_play_history_deviceId_sessionKey` ON `play_history` (`deviceId`, `sessionKey`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_play_history_serverId_userId_startedAt` ON `play_history` (`serverId`, `userId`, `startedAt`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_play_history_synced` ON `play_history` (`synced`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `played_items` (`serverId` TEXT NOT NULL, `itemId` TEXT NOT NULL, `state` TEXT NOT NULL, `type` TEXT, `name` TEXT, `seriesId` TEXT, `seriesName` TEXT, `seasonNumber` INTEGER, `episodeNumber` INTEGER, `albumId` TEXT, `albumName` TEXT, `albumArtist` TEXT, `artistIds` TEXT NOT NULL, `artistNames` TEXT NOT NULL, `genres` TEXT NOT NULL, `runtimeTicks` INTEGER NOT NULL, `productionYear` INTEGER, `primaryImageTag` TEXT, `fetchedAt` INTEGER NOT NULL, PRIMARY KEY(`serverId`, `itemId`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `year_estimate` (`serverId` TEXT NOT NULL, `userId` TEXT NOT NULL, `year` INTEGER NOT NULL, `itemId` TEXT NOT NULL, `itemType` TEXT NOT NULL, `lastPlayedAt` INTEGER NOT NULL, `playCount` INTEGER NOT NULL, `runtimeTicks` INTEGER NOT NULL, `capturedAt` INTEGER NOT NULL, PRIMARY KEY(`serverId`, `userId`, `year`, `itemId`))",
                )
            }
        }

    val MIGRATION_94_95 =
        object : Migration(94, 95) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `music_queue_original` (`position` INTEGER NOT NULL, `trackId` TEXT NOT NULL, `name` TEXT NOT NULL, `artist` TEXT, `albumId` TEXT, `album` TEXT, `durationMs` INTEGER NOT NULL, `imageUrl` TEXT, `normalizationGain` REAL, `albumNormalizationGain` REAL, `indexNumber` INTEGER, `discNumber` INTEGER, `serverId` TEXT NOT NULL, `artistId` TEXT, PRIMARY KEY(`position`))",
                )
            }
        }

    val MIGRATION_95_96 =
        object : Migration(95, 96) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sources_itemId` ON `sources` (`itemId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_mediastreams_sourceId` ON `mediastreams` (`sourceId`)",
                )
            }
        }

    val MIGRATION_96_97 =
        object : Migration(96, 97) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ImageRefMigration.migrate(db)
            }
        }

    val MIGRATION_97_98 =
        object : Migration(97, 98) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE `users` SET `accessToken` = NULL")
            }
        }

    val MIGRATION_98_99 =
        object : Migration(98, 99) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `audiobookshelf_config` ADD COLUMN `userType` TEXT")
                db.execSQL(
                    "ALTER TABLE `audiobookshelf_progress` ADD COLUMN `localSessionStart` REAL NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE `audiobookshelf_progress` ADD COLUMN `localSessionListened` REAL NOT NULL DEFAULT 0",
                )
            }
        }

    val ALL_MIGRATIONS =
        arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15,
            MIGRATION_15_16,
            MIGRATION_16_17,
            MIGRATION_17_18,
            MIGRATION_18_19,
            MIGRATION_19_20,
            MIGRATION_20_21,
            MIGRATION_21_22,
            MIGRATION_22_23,
            MIGRATION_23_24,
            MIGRATION_24_25,
            MIGRATION_25_26,
            MIGRATION_26_27,
            MIGRATION_27_28,
            MIGRATION_28_29,
            MIGRATION_29_30,
            MIGRATION_30_31,
            MIGRATION_31_32,
            MIGRATION_32_33,
            MIGRATION_33_34,
            MIGRATION_34_35,
            MIGRATION_35_36,
            MIGRATION_36_37,
            MIGRATION_37_38,
            MIGRATION_38_39,
            MIGRATION_39_40,
            MIGRATION_40_41,
            MIGRATION_41_42,
            MIGRATION_42_43,
            MIGRATION_43_44,
            MIGRATION_44_45,
            MIGRATION_45_46,
            MIGRATION_46_47,
            MIGRATION_47_48,
            MIGRATION_48_49,
            MIGRATION_49_50,
            MIGRATION_50_51,
            MIGRATION_51_52,
            MIGRATION_52_53,
            MIGRATION_53_54,
            MIGRATION_54_55,
            MIGRATION_55_56,
            MIGRATION_56_57,
            MIGRATION_57_58,
            MIGRATION_58_59,
            MIGRATION_59_60,
            MIGRATION_60_61,
            MIGRATION_61_62,
            MIGRATION_62_63,
            MIGRATION_63_64,
            MIGRATION_64_65,
            MIGRATION_65_66,
            MIGRATION_66_67,
            MIGRATION_67_68,
            MIGRATION_68_69,
            MIGRATION_69_70,
            MIGRATION_70_71,
            MIGRATION_71_72,
            MIGRATION_72_73,
            MIGRATION_73_74,
            MIGRATION_74_75,
            MIGRATION_75_76,
            MIGRATION_76_77,
            MIGRATION_77_78,
            MIGRATION_78_79,
            MIGRATION_79_80,
            MIGRATION_80_81,
            MIGRATION_81_82,
            MIGRATION_82_83,
            MIGRATION_83_84,
            MIGRATION_84_85,
            MIGRATION_85_86,
            MIGRATION_86_87,
            MIGRATION_87_88,
            MIGRATION_88_89,
            MIGRATION_89_90,
            MIGRATION_90_91,
            MIGRATION_91_92,
            MIGRATION_92_93,
            MIGRATION_93_94,
            MIGRATION_94_95,
            MIGRATION_95_96,
            MIGRATION_96_97,
            MIGRATION_97_98,
            MIGRATION_98_99,
        )
}
