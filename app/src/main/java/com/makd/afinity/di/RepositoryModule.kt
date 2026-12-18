package com.makd.afinity.di

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.WorkManager
import com.makd.afinity.data.repository.DatabaseRepository
import com.makd.afinity.data.repository.ExternalTitlesRepository
import com.makd.afinity.data.repository.JellyfinRepository
import com.makd.afinity.data.repository.PreferencesRepository
import com.makd.afinity.data.repository.auth.AuthRepository
import com.makd.afinity.data.repository.auth.JellyfinAuthRepository
import com.makd.afinity.data.repository.books.BookAnnotationRepository
import com.makd.afinity.data.repository.books.BookAnnotationRepositoryImpl
import com.makd.afinity.data.repository.download.DownloadRepository
import com.makd.afinity.data.repository.download.JellyfinDownloadRepository
import com.makd.afinity.data.repository.external.ExternalTitlesRepositoryImpl
import com.makd.afinity.data.repository.impl.DatabaseRepositoryImpl
import com.makd.afinity.data.repository.impl.JellyfinRepositoryImpl
import com.makd.afinity.data.repository.impl.PreferencesRepositoryImpl
import com.makd.afinity.data.repository.media.JellyfinMediaRepository
import com.makd.afinity.data.repository.media.MediaRepository
import com.makd.afinity.data.repository.music.JellyfinMusicRepository
import com.makd.afinity.data.repository.music.MusicRepository
import com.makd.afinity.data.repository.playback.JellyfinPlaybackRepository
import com.makd.afinity.data.repository.playback.PlaybackRepository
import com.makd.afinity.data.repository.server.JellyfinServerRepository
import com.makd.afinity.data.repository.server.ServerRepository
import com.makd.afinity.data.repository.subtitles.SubtitleSearchRepository
import com.makd.afinity.data.repository.subtitles.SubtitleSearchRepositoryImpl
import com.makd.afinity.data.repository.syncplay.JellyfinSyncPlayRepository
import com.makd.afinity.data.repository.syncplay.SyncPlayRepository
import com.makd.afinity.data.repository.userdata.JellyfinUserDataRepository
import com.makd.afinity.data.repository.userdata.UserDataRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by
    preferencesDataStore(
        name = "afinity_preferences",
        produceMigrations = { listOf(RetiredMpvKeysMigration) },
    )

private object RetiredMpvKeysMigration : DataMigration<Preferences> {
    private val keys =
        listOf("mpv_hw_dec", "mpv_video_output", "mpv_gpu_api", "mpv_device_check_signature")
            .map(::stringPreferencesKey)

    override suspend fun shouldMigrate(currentData: Preferences): Boolean = keys.any {
        it in currentData
    }

    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().apply { keys.forEach { remove(it) } }.toPreferences()

    override suspend fun cleanUp() {}
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(jellyfinAuthRepository: JellyfinAuthRepository): AuthRepository

    @Binds
    @Singleton
    abstract fun bindServerRepository(
        jellyfinServerRepository: JellyfinServerRepository,
    ): ServerRepository

    @Binds
    @Singleton
    abstract fun bindMediaRepository(
        jellyfinMediaRepository: JellyfinMediaRepository,
    ): MediaRepository

    @Binds
    @Singleton
    abstract fun bindExternalTitlesRepository(
        externalTitlesRepositoryImpl: ExternalTitlesRepositoryImpl,
    ): ExternalTitlesRepository

    @Binds
    @Singleton
    abstract fun bindUserDataRepository(
        jellyfinUserDataRepository: JellyfinUserDataRepository,
    ): UserDataRepository

    @Binds
    @Singleton
    abstract fun bindPlaybackRepository(
        jellyfinPlaybackRepository: JellyfinPlaybackRepository,
    ): PlaybackRepository

    @Binds
    @Singleton
    abstract fun bindJellyfinRepository(
        jellyfinRepositoryImpl: JellyfinRepositoryImpl,
    ): JellyfinRepository

    @Binds
    @Singleton
    abstract fun bindDatabaseRepository(
        databaseRepositoryImpl: DatabaseRepositoryImpl,
    ): DatabaseRepository

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(
        preferencesRepositoryImpl: PreferencesRepositoryImpl,
    ): PreferencesRepository

    @Binds
    @Singleton
    abstract fun bindDownloadRepository(
        jellyfinDownloadRepository: JellyfinDownloadRepository,
    ): DownloadRepository

    @Binds
    @Singleton
    abstract fun bindSyncPlayRepository(
        jellyfinSyncPlayRepository: JellyfinSyncPlayRepository,
    ): SyncPlayRepository

    @Binds
    @Singleton
    abstract fun bindMusicRepository(
        jellyfinMusicRepository: JellyfinMusicRepository,
    ): MusicRepository

    @Binds
    @Singleton
    abstract fun bindSubtitleSearchRepository(
        subtitleSearchRepositoryImpl: SubtitleSearchRepositoryImpl,
    ): SubtitleSearchRepository

    @Binds
    @Singleton
    abstract fun bindBookAnnotationRepository(
        bookAnnotationRepositoryImpl: BookAnnotationRepositoryImpl,
    ): BookAnnotationRepository

    companion object {
        @Provides
        @Singleton
        fun provideWorkManager(@ApplicationContext context: Context): WorkManager {
            return WorkManager.getInstance(context)
        }

        @Provides
        @Singleton
        fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> {
            return context.dataStore
        }
    }
}
