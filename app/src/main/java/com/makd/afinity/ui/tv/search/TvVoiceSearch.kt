package com.makd.afinity.ui.tv.search

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.makd.afinity.R
import com.makd.afinity.ui.components.AfinityIconButton
import timber.log.Timber

private const val QUIET_DB = -2f
private const val LOUD_DB = 10f
private const val PULSE_GROWTH = 0.45f
private const val PULSE_MILLIS = 120

@Stable
internal class TvVoiceSearchState {
    var isListening by mutableStateOf(false)
        internal set

    internal var loudness by mutableFloatStateOf(0f)

    internal var recognizer: SpeechRecognizer? = null
}

@Composable
internal fun rememberTvVoiceSearch(
    onHearing: (String) -> Unit,
    onHeard: (String) -> Unit,
): TvVoiceSearchState? {
    val context = LocalContext.current
    val isAvailable = remember(context) { SpeechRecognizer.isRecognitionAvailable(context) }
    if (!isAvailable) return null

    val state = remember { TvVoiceSearchState() }
    val currentOnHearing by rememberUpdatedState(onHearing)
    val currentOnHeard by rememberUpdatedState(onHeard)
    val recognizer = remember(context) { SpeechRecognizer.createSpeechRecognizer(context) }

    DisposableEffect(recognizer) {
        state.recognizer = recognizer
        recognizer.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    state.isListening = true
                }

                override fun onRmsChanged(rmsdB: Float) {
                    state.loudness = ((rmsdB - QUIET_DB) / (LOUD_DB - QUIET_DB)).coerceIn(0f, 1f)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    partialResults.firstMatch()?.let { currentOnHearing(it) }
                }

                override fun onResults(results: Bundle?) {
                    state.stop()
                    results.firstMatch()?.let { currentOnHeard(it) }
                }

                override fun onError(error: Int) {
                    state.stop()
                    errorMessage(error)?.let { message ->
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    }
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() = Unit

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            },
        )
        onDispose {
            state.stop()
            state.recognizer = null
            recognizer.destroy()
        }
    }
    return state
}

private fun TvVoiceSearchState.stop() {
    isListening = false
    loudness = 0f
}

private fun Bundle?.firstMatch(): String? =
    this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()?.takeIf {
        it.isNotEmpty()
    }

private fun errorMessage(error: Int): Int? =
    when (error) {
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
        SpeechRecognizer.ERROR_CLIENT -> null
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> R.string.voice_search_no_permission
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER -> R.string.voice_search_no_connection
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> R.string.voice_search_unavailable
        else -> {
            Timber.w("Voice search failed with error $error")
            R.string.voice_search_failed
        }
    }

private fun Context.mayRecord(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

@Composable
internal fun TvVoiceSearchButton(state: TvVoiceSearchState) {
    val context = LocalContext.current
    val language = LocalConfiguration.current.locales[0].toLanguageTag()
    val start = {
        val listen =
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
        state.isListening = true
        state.recognizer?.startListening(listen)
    }
    val askForMicrophone =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                start()
            } else {
                Toast.makeText(context, R.string.voice_search_no_permission, Toast.LENGTH_LONG)
                    .show()
            }
        }
    val pulse by
        animateFloatAsState(
            targetValue = if (state.isListening) 1f + state.loudness * PULSE_GROWTH else 1f,
            animationSpec = tween(PULSE_MILLIS),
            label = "voicePulse",
        )
    val colors = MaterialTheme.colorScheme

    Box(contentAlignment = Alignment.Center) {
        if (state.isListening) {
            Box(
                modifier =
                    Modifier.matchParentSize()
                        .graphicsLayer {
                            scaleX = pulse
                            scaleY = pulse
                        }
                        .background(colors.primary.copy(alpha = 0.25f), CircleShape),
            )
        }
        AfinityIconButton(
            onClick = {
                when {
                    state.isListening -> state.recognizer?.stopListening()
                    context.mayRecord() -> start()
                    else -> askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            modifier =
                Modifier.onFocusChanged { focus ->
                        if (!focus.hasFocus && state.isListening) {
                            state.recognizer?.stopListening()
                        }
                    }
                    .then(
                        if (state.isListening) Modifier.background(colors.primary, CircleShape)
                        else Modifier,
                    ),
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_microphone),
                contentDescription = stringResource(R.string.cd_voice_search),
                tint = if (state.isListening) colors.onPrimary else colors.onSurface,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
