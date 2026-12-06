package com.makd.afinity.di

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import com.makd.afinity.data.repository.VideoCacheCleaner
import com.makd.afinity.player.VideoStreamCache
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@UnstableApi
@Module
@InstallIn(SingletonComponent::class)
object PlayerModule {

    @Provides
    @Singleton
    fun provideExoDatabaseProvider(@ApplicationContext context: Context): DatabaseProvider {
        return StandaloneDatabaseProvider(context)
    }

    @Provides
    @Singleton
    fun provideVideoCacheCleaner(streamCache: VideoStreamCache): VideoCacheCleaner =
        VideoCacheCleaner {
            val cache = streamCache.get()
            cache.keys.toList().forEach { key -> cache.removeResource(key) }
        }
}
