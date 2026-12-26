package com.makd.afinity.data.repository.calendar

import android.content.Context
import com.makd.afinity.data.models.calendar.MonthRange
import com.makd.afinity.data.workers.writeAtomically
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import timber.log.Timber

@Singleton
class CalendarStore @Inject constructor(@param:ApplicationContext private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }
    private val mutex = Mutex()

    private val directory: File
        get() = File(context.cacheDir, DIRECTORY)

    internal suspend fun read(owner: CalendarOwner): CalendarSnapshot? =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val file = fileOf(owner)
                try {
                    if (!file.exists()) return@withLock null
                    json.decodeFromString<StoredCalendar>(file.readText()).toSnapshot(owner)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Failed to read the saved calendar")
                    file.delete()
                    null
                }
            }
        }

    internal suspend fun write(calendar: CalendarSnapshot) {
        val stored =
            withContext(Dispatchers.Default) {
                calendar.within(MonthRange.around(YearMonth.now()))?.toStored()
            } ?: return
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    directory.mkdirs()
                    writeAtomically(
                        json.encodeToString(stored).byteInputStream(),
                        fileOf(calendar.owner),
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Failed to save the calendar")
                }
            }
        }
    }

    suspend fun delete(serverId: String, userId: UUID) {
        withContext(Dispatchers.IO) {
            mutex.withLock { fileOf(CalendarOwner(serverId, userId)).delete() }
        }
    }

    suspend fun deleteServer(serverId: String) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                directory
                    .listFiles { file -> file.name.startsWith("${serverId}_") }
                    ?.forEach { it.delete() }
            }
        }
    }

    suspend fun deleteAll() {
        withContext(Dispatchers.IO) { mutex.withLock { directory.deleteRecursively() } }
    }

    private fun fileOf(owner: CalendarOwner): File =
        File(directory, "${owner.serverId}_${owner.userId}.json")

    private companion object {
        const val DIRECTORY = "calendar"
    }
}
