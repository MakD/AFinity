package com.makd.afinity.ui.admin.logs

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.makd.afinity.data.models.admin.ServerLogTail
import com.makd.afinity.data.repository.NoActiveSessionException
import com.makd.afinity.data.repository.admin.ServerAdminRepository
import com.makd.afinity.navigation.AdminLogViewerKey
import com.makd.afinity.util.logging.LogSecretsCollector
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

private class LoadedLog(val document: ServerLogDocument?, val plain: ServerLogTail?)

@HiltViewModel(assistedFactory = ServerLogViewerViewModel.Factory::class)
class ServerLogViewerViewModel
@AssistedInject
constructor(
    @ApplicationContext context: Context,
    private val adminRepository: ServerAdminRepository,
    logSecretsCollector: LogSecretsCollector,
    @Assisted navKey: AdminLogViewerKey,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(navKey: AdminLogViewerKey): ServerLogViewerViewModel
    }

    companion object {
        private const val MAX_PLAIN_LINES = 2_000
        private const val CACHE_DIRECTORY = "server_logs"
    }

    val fileName: String = navKey.name

    val viewer = ServerLogViewer(context, viewModelScope, logSecretsCollector)

    private val cacheDirectory = File(context.cacheDir, CACHE_DIRECTORY)
    private val cacheFile = File(cacheDirectory, "${UUID.randomUUID()}.log")

    private var loadJob: Job? = null

    init {
        load()
    }

    fun load() {
        if (loadJob?.isActive == true) return
        viewer.startLoading()
        loadJob = viewModelScope.launch {
            withContext(Dispatchers.IO) { prepareCacheDirectory() }
            val failure = adminRepository.downloadLog(fileName, cacheFile).exceptionOrNull()
            if (failure != null) {
                if (failure !is NoActiveSessionException) {
                    Timber.w(failure, "Failed to load log file")
                }
                viewer.showFailure()
                return@launch
            }
            val loaded =
                try {
                    withContext(Dispatchers.IO) { open() }
                } catch (e: IOException) {
                    Timber.w(e, "Failed to read log file")
                    null
                }
            when {
                loaded?.document != null -> viewer.show(loaded.document)
                loaded?.plain != null -> viewer.showPlain(loaded.plain)
                else -> viewer.showFailure()
            }
        }
    }

    override fun onCleared() {
        viewer.close()
        cacheFile.delete()
    }

    private suspend fun open(): LoadedLog {
        val scope = currentCoroutineContext()
        val opened = ServerLogDocument.open(cacheFile) { scope.ensureActive() }
        if (opened != null) return LoadedLog(document = opened, plain = null)
        val tail = ServerLogDocument.readTail(cacheFile, MAX_PLAIN_LINES) { scope.ensureActive() }
        return LoadedLog(document = null, plain = tail)
    }

    private fun prepareCacheDirectory() {
        cacheDirectory.mkdirs()
        cacheDirectory.listFiles()?.forEach { stale -> stale.delete() }
    }
}
