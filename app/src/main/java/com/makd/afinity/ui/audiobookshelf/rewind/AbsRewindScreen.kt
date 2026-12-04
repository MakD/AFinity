package com.makd.afinity.ui.audiobookshelf.rewind

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.makd.afinity.R
import com.makd.afinity.ui.components.FullScreenError
import com.makd.afinity.ui.components.FullScreenLoading
import com.makd.afinity.ui.components.RequestDarkNavigationBar
import com.makd.afinity.ui.components.RequestDarkStatusBar
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

private const val CARD_DURATION_MS = 6_000
private const val BACK_ZONE_FRACTION = 0.3f
private const val SHARE_DIR = "shared_images"
private const val SAVE_FOLDER = "AFinity"
private val StoryBackground = Color(0xFF141218)

@Composable
fun AbsRewindScreen(
    onClose: () -> Unit,
    onShowMessage: (String) -> Unit,
    viewModel: AbsRewindViewModel = hiltViewModel(),
) {
    RequestDarkStatusBar(enabled = true)
    RequestDarkNavigationBar(enabled = true)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shareCovers by viewModel.shareCovers.collectAsStateWithLifecycle()
    Box(modifier = Modifier.fillMaxSize().background(StoryBackground)) {
        val current = state
        if (current is AbsRewindUiState.Ready) {
            RewindStory(
                rewind = current.rewind,
                shareCovers = shareCovers,
                onClose = onClose,
                onShowMessage = onShowMessage,
            )
        } else {
            Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                when (current) {
                    AbsRewindUiState.Error ->
                        FullScreenError(
                            message = stringResource(R.string.rewind_error),
                            actionText = stringResource(R.string.action_retry),
                            onActionClick = viewModel::load,
                        )
                    is AbsRewindUiState.Empty ->
                        FullScreenError(
                            title = stringResource(R.string.rewind_empty_title),
                            message = stringResource(R.string.rewind_empty_body, current.year),
                            actionText = stringResource(R.string.action_close),
                            onActionClick = onClose,
                        )
                    else -> FullScreenLoading()
                }
                RewindCloseButton(
                    onClose = onClose,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun RewindCloseButton(onClose: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onClose,
        colors =
            IconButtonDefaults.iconButtonColors(
                containerColor = Color.Black.copy(alpha = 0.25f),
                contentColor = Color.White,
            ),
        modifier = modifier.size(44.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_close),
            contentDescription = stringResource(R.string.cd_close),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun RewindStory(
    rewind: AbsRewind,
    shareCovers: Map<String, ImageBitmap>?,
    onClose: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val cards = rewind.cards
    val lastIndex = cards.lastIndex
    var index by rememberSaveable { mutableIntStateOf(0) }
    var holding by remember { mutableStateOf(false) }
    var resumed by remember { mutableStateOf(true) }
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val shareFailed = stringResource(R.string.rewind_share_failed)
    val saved = stringResource(R.string.rewind_saved)
    val saveFailed = stringResource(R.string.rewind_save_failed)

    LifecycleResumeEffect(Unit) {
        resumed = true
        onPauseOrDispose { resumed = false }
    }

    LaunchedEffect(index, holding, resumed) {
        if (holding || !resumed || index == 0) return@LaunchedEffect
        val remaining = 1f - progress.value
        progress.animateTo(
            targetValue = 1f,
            animationSpec =
                tween(
                    durationMillis = (remaining * CARD_DURATION_MS).roundToInt(),
                    easing = LinearEasing,
                ),
        )
        if (index < lastIndex) {
            progress.snapTo(0f)
            index++
        }
    }

    fun goTo(target: Int) {
        val clamped = target.coerceIn(0, lastIndex)
        scope.launch {
            progress.snapTo(0f)
            index = clamped
        }
    }

    Box(
        modifier =
            Modifier.fillMaxSize().pointerInput(lastIndex) {
                detectTapGestures(
                    onPress = {
                        holding = true
                        tryAwaitRelease()
                        holding = false
                    },
                    onTap = { offset ->
                        if (index == 0) return@detectTapGestures
                        if (offset.x < size.width * BACK_ZONE_FRACTION) {
                            goTo(maxOf(index - 1, 1))
                        } else if (index < lastIndex) {
                            goTo(index + 1)
                        }
                    },
                )
            },
    ) {
        AnimatedContent(
            targetState = index,
            transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(250)) },
            label = "rewindCard",
        ) { cardIndex ->
            RewindCardContent(
                card = cards[cardIndex],
                rewind = rewind,
                onStart = { goTo(1) },
                onWatchAgain = { goTo(1) },
                shareCovers = shareCovers,
                onShare = { layer ->
                    scope.launch {
                        val shared = shareRewindImage(context, layer, rewind.year)
                        if (!shared) onShowMessage(shareFailed)
                    }
                },
                onSave = { layer ->
                    scope.launch {
                        val ok = saveRewindImage(context, layer, rewind.year)
                        onShowMessage(if (ok) saved else saveFailed)
                    }
                },
            )
        }
        RewindChrome(
            count = cards.size - 1,
            index = index - 1,
            progress = { progress.value },
            year = rewind.year,
            onClose = onClose,
        )
    }
}

@Composable
private fun RewindChrome(
    count: Int,
    index: Int,
    progress: () -> Float,
    year: Int,
    onClose: () -> Unit,
) {
    Box(
        modifier =
            Modifier.fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                    ),
                ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier =
                Modifier.widthIn(max = RewindMaxWidth)
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.alpha(if (index < 0) 0f else 1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                repeat(count) { segment ->
                    Box(
                        modifier =
                            Modifier.weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.3f)),
                    ) {
                        val fill =
                            when {
                                segment < index -> 1f
                                segment == index -> progress()
                                else -> 0f
                            }
                        if (fill > 0f) {
                            Box(
                                modifier =
                                    Modifier.fillMaxHeight()
                                        .fillMaxWidth(fill)
                                        .background(Color.White),
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.rewind_title_fmt, year).uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                    color = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.weight(1f),
                )
                RewindCloseButton(onClose = onClose)
            }
        }
    }
}

private suspend fun captureRewindImage(layer: GraphicsLayer): Bitmap {
    val captured = layer.toImageBitmap().asAndroidBitmap()
    return if (captured.config == Bitmap.Config.HARDWARE) {
        withContext(Dispatchers.Default) { captured.copy(Bitmap.Config.ARGB_8888, false) }
    } else {
        captured
    }
}

private fun rewindFileName(year: Int) = "AFinity-Rewind-$year.png"

private suspend fun shareRewindImage(context: Context, layer: GraphicsLayer, year: Int): Boolean =
    try {
        val bitmap = captureRewindImage(layer)
        val uri =
            withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() }
                val file = File(dir, rewindFileName(year))
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(null, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        context.startActivity(Intent.createChooser(send, null))
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "Failed to share Rewind image")
        false
    }

private suspend fun saveRewindImage(context: Context, layer: GraphicsLayer, year: Int): Boolean =
    try {
        val bitmap = captureRewindImage(layer)
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val values =
                ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, rewindFileName(year))
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/$SAVE_FOLDER",
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            val target =
                resolver.insert(
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                    values,
                ) ?: return@withContext false
            val written =
                resolver.openOutputStream(target)?.use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                } ?: false
            if (written) {
                resolver.update(
                    target,
                    ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                    null,
                    null,
                )
            } else {
                resolver.delete(target, null, null)
            }
            written
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "Failed to save Rewind image")
        false
    }
