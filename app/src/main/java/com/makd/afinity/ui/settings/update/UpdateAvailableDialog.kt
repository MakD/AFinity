package com.makd.afinity.ui.settings.update

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.AsyncUpdates
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieClipSpec
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
import com.makd.afinity.R
import com.makd.afinity.data.updater.models.ApkVerification
import com.makd.afinity.data.updater.models.GitHubRelease
import com.makd.afinity.ui.components.afinityDialogProperties
import com.makd.afinity.ui.theme.isDarkSurface
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.scrollTextOnTv
import com.makd.afinity.ui.utils.takeFocusOnTv
import com.makd.afinity.ui.utils.tvFocusIndication
import java.io.File
import kotlinx.coroutines.delay

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun UpdateAvailableDialog(
    currentVersionName: String,
    release: GitHubRelease,
    downloadedFile: File? = null,
    isDownloading: Boolean,
    downloadProgress: Int = 0,
    verification: ApkVerification = ApkVerification.UNVERIFIED,
    expectedSha256: String? = null,
    computedSha256: String? = null,
    onDownload: () -> Unit,
    onVerify: () -> Unit = {},
    onInstall: (File) -> Unit,
    onDismiss: () -> Unit,
) {
    val step =
        when {
            downloadedFile != null && verification == ApkVerification.FAILED -> UpdateStep.RETRY
            downloadedFile != null && verification == ApkVerification.VERIFYING ->
                UpdateStep.VALIDATING
            downloadedFile != null &&
                (verification == ApkVerification.VERIFIED ||
                    verification == ApkVerification.UNAVAILABLE) -> UpdateStep.INSTALL
            downloadedFile != null -> UpdateStep.VALIDATE
            isDownloading -> UpdateStep.DOWNLOADING
            else -> UpdateStep.DOWNLOAD
        }

    AlertDialog(
        properties = afinityDialogProperties(),
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        icon = {
            Icon(
                painter = painterResource(id = R.drawable.ic_system_update),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.update_available_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier =
                        Modifier.background(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = MaterialTheme.shapes.large,
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.update_version_fmt, currentVersionName),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Icon(
                        painter = painterResource(id = R.drawable.ic_chevron_right),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = release.tagName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.update_whats_new),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )

                val consoleVisible =
                    verification == ApkVerification.VERIFYING ||
                        verification == ApkVerification.VERIFIED ||
                        verification == ApkVerification.FAILED

                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        val scrollState = rememberScrollState()
                        Box(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .scrollTextOnTv(scrollState, MaterialTheme.shapes.large)
                                    .padding(12.dp)
                                    .verticalScroll(scrollState),
                        ) {
                            ProvideTextStyle(value = MaterialTheme.typography.bodyMedium) {
                                ChangelogContent(
                                    body = release.body ?: "",
                                    tagName = release.tagName,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = consoleVisible,
                        enter =
                            expandVertically(
                                animationSpec = tween(400, easing = FastOutSlowInEasing),
                            ) + fadeIn(tween(400)),
                        exit =
                            shrinkVertically(
                                animationSpec = tween(400, easing = FastOutSlowInEasing),
                            ) + fadeOut(tween(400)),
                    ) {
                        VerificationConsole(
                            fileName = downloadedFile?.name ?: release.tagName,
                            expectedSha256 = expectedSha256,
                            computedSha256 = computedSha256,
                            verification = verification,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                UpdateActionButton(
                    step = step,
                    verification = verification,
                    downloadProgress = downloadProgress,
                    onClick = {
                        when (step) {
                            UpdateStep.DOWNLOAD,
                            UpdateStep.RETRY -> onDownload()
                            UpdateStep.VALIDATE -> onVerify()
                            UpdateStep.INSTALL -> downloadedFile?.let(onInstall)
                            UpdateStep.DOWNLOADING,
                            UpdateStep.VALIDATING -> Unit
                        }
                    },
                    modifier = Modifier.fillMaxWidth().takeFocusOnTv(enabled = true),
                )

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.action_not_now))
                }
            }
        },
        dismissButton = null,
    )
}

private enum class UpdateStep {
    DOWNLOAD,
    DOWNLOADING,
    VALIDATE,
    VALIDATING,
    INSTALL,
    RETRY,
}

private const val VERIFIED_CHECK_MILLIS = 1200L

@Composable
private fun UpdateActionButton(
    step: UpdateStep,
    verification: ApkVerification,
    downloadProgress: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val isDark = isDarkSurface()
    val successContainer = if (isDark) Color(0xFF1E4620) else Color(0xFFD1E7DD)
    val onSuccessContainer = if (isDark) Color(0xFFA5D6A7) else Color(0xFF0F5132)
    val verified = verification == ApkVerification.VERIFIED

    var showCheck by remember { mutableStateOf(false) }
    var lastVerification by remember { mutableStateOf(verification) }
    LaunchedEffect(verification) {
        val justVerified =
            lastVerification == ApkVerification.VERIFYING &&
                verification == ApkVerification.VERIFIED
        lastVerification = verification
        if (justVerified) {
            showCheck = true
            delay(VERIFIED_CHECK_MILLIS)
            showCheck = false
        }
    }

    val containerTarget =
        when (step) {
            UpdateStep.DOWNLOAD -> colors.primary
            UpdateStep.DOWNLOADING -> colors.primaryContainer
            UpdateStep.VALIDATE,
            UpdateStep.VALIDATING -> colors.secondaryContainer
            UpdateStep.INSTALL -> if (verified) successContainer else colors.primary
            UpdateStep.RETRY -> colors.errorContainer
        }
    val contentTarget =
        when (step) {
            UpdateStep.DOWNLOAD -> colors.onPrimary
            UpdateStep.DOWNLOADING -> colors.onPrimaryContainer
            UpdateStep.VALIDATE,
            UpdateStep.VALIDATING -> colors.onSecondaryContainer
            UpdateStep.INSTALL -> if (verified) onSuccessContainer else colors.onPrimary
            UpdateStep.RETRY -> colors.onErrorContainer
        }
    val colorSpec = tween<Color>(durationMillis = 600, easing = FastOutSlowInEasing)
    val containerColor by animateColorAsState(containerTarget, colorSpec, label = "UpdateContainer")
    val contentColor by animateColorAsState(contentTarget, colorSpec, label = "UpdateContent")
    val fillColor by
        animateColorAsState(
            if (step == UpdateStep.DOWNLOADING) colors.primary else containerTarget,
            colorSpec,
            label = "UpdateFill",
        )
    val fill by
        animateFloatAsState(
            targetValue =
                when (step) {
                    UpdateStep.DOWNLOAD -> 0f
                    UpdateStep.DOWNLOADING -> downloadProgress.coerceIn(0, 100) / 100f
                    else -> 1f
                },
            animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
            label = "UpdateFillFraction",
        )
    val enabled = step != UpdateStep.DOWNLOADING && step != UpdateStep.VALIDATING && !showCheck

    Box(
        modifier =
            modifier
                .height(ButtonDefaults.MinHeight)
                .clip(CircleShape)
                .background(containerColor)
                .drawBehind {
                    val width = size.width * fill
                    val left =
                        if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                    drawRect(
                        color = fillColor,
                        topLeft = Offset(left, 0f),
                        size = Size(width, size.height),
                    )
                }
                .clickable(
                    interactionSource = null,
                    indication = tvFocusIndication(CircleShape) ?: LocalIndication.current,
                    enabled = enabled || LocalIsTelevision.current,
                    role = Role.Button,
                    onClick = { if (enabled) onClick() },
                )
                .then(
                    if (step == UpdateStep.DOWNLOADING) {
                        Modifier.semantics {
                            progressBarRangeInfo =
                                ProgressBarRangeInfo(downloadProgress / 100f, 0f..1f)
                        }
                    } else {
                        Modifier
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = if (step == UpdateStep.INSTALL && showCheck) null else step,
            label = "UpdateButtonContent",
            transitionSpec = {
                slideInVertically { height -> height } + fadeIn() togetherWith
                    slideOutVertically { height -> -height } + fadeOut()
            },
            modifier = Modifier.fillMaxSize(),
        ) { shown ->
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when (shown) {
                    null -> VerifyAnimation(verification = verification, color = contentColor)
                    UpdateStep.DOWNLOAD ->
                        ButtonLabel(
                            iconRes = R.drawable.ic_download_arrow,
                            text = stringResource(R.string.btn_download_update),
                            color = contentColor,
                        )
                    UpdateStep.DOWNLOADING -> {
                        val text =
                            stringResource(
                                R.string.btn_downloading_progress_fmt,
                                downloadProgress.coerceIn(0, 100),
                            )
                        ButtonLabel(iconRes = null, text = text, color = contentColor)
                        Box(
                            modifier =
                                Modifier.fillMaxSize().drawWithContent {
                                    val width = size.width * fill
                                    val left =
                                        if (layoutDirection == LayoutDirection.Rtl) {
                                            size.width - width
                                        } else {
                                            0f
                                        }
                                    clipRect(left = left, right = left + width) {
                                        this@drawWithContent.drawContent()
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            ButtonLabel(iconRes = null, text = text, color = colors.onPrimary)
                        }
                    }
                    UpdateStep.VALIDATE ->
                        ButtonLabel(
                            iconRes = R.drawable.ic_security,
                            text = stringResource(R.string.btn_validate),
                            color = contentColor,
                        )
                    UpdateStep.VALIDATING ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            VerifyAnimation(verification = verification, color = contentColor)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.btn_validating),
                                style = MaterialTheme.typography.labelLarge,
                                color = contentColor,
                            )
                        }
                    UpdateStep.INSTALL ->
                        ButtonLabel(
                            iconRes = R.drawable.ic_system_update,
                            text = stringResource(R.string.btn_install_restart),
                            color = contentColor,
                        )
                    UpdateStep.RETRY ->
                        ButtonLabel(
                            iconRes = R.drawable.ic_download_arrow,
                            text = stringResource(R.string.btn_download_again),
                            color = contentColor,
                        )
                }
            }
        }
    }
}

@Composable
private fun ButtonLabel(iconRes: Int?, text: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.padding(horizontal = 24.dp),
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable
private fun VerifyAnimation(verification: ApkVerification, color: Color) {
    val composition by rememberLottieComposition(LottieCompositionSpec.Asset("anim_verify.lottie"))
    val clipSpec =
        when (verification) {
            ApkVerification.VERIFIED -> LottieClipSpec.Frame(min = 60, max = 89)
            ApkVerification.FAILED -> LottieClipSpec.Frame(min = 90, max = 138)
            else -> LottieClipSpec.Frame(min = 0, max = 60)
        }
    val progress by
        animateLottieCompositionAsState(
            composition = composition,
            clipSpec = clipSpec,
            iterations =
                if (verification == ApkVerification.VERIFYING) LottieConstants.IterateForever
                else 1,
        )
    val dynamicProperties =
        rememberLottieDynamicProperties(
            rememberLottieDynamicProperty(
                property = LottieProperty.STROKE_COLOR,
                value = color.toArgb(),
                keyPath = arrayOf("**"),
            ),
        )
    LottieAnimation(
        composition = composition,
        progress = { progress },
        dynamicProperties = dynamicProperties,
        asyncUpdates = AsyncUpdates.ENABLED,
        modifier = Modifier.size(24.dp),
    )
}

private val ConsoleBackground = Color(0xFF11151C)
private val ConsoleText = Color(0xFFE6EDF3)
private val ConsoleDim = Color(0xFF7D8590)
private val ConsoleGreen = Color(0xFF3FB950)
private val ConsoleRed = Color(0xFFF85149)

@Composable
private fun VerificationConsole(
    fileName: String,
    expectedSha256: String?,
    computedSha256: String?,
    verification: ApkVerification,
) {
    val mono =
        MaterialTheme.typography.bodySmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            lineHeight = 14.sp,
        )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = ConsoleBackground,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = "$ sha256sum $fileName", style = mono, color = ConsoleDim)

            Text(text = "expected: ${expectedSha256 ?: "—"}", style = mono, color = ConsoleText)

            if (verification == ApkVerification.VERIFYING) {
                val cursorAlpha by
                    rememberInfiniteTransition(label = "ConsoleCursor")
                        .animateFloat(
                            initialValue = 1f,
                            targetValue = 0f,
                            animationSpec =
                                infiniteRepeatable(
                                    animation = tween(durationMillis = 500),
                                    repeatMode = RepeatMode.Reverse,
                                ),
                            label = "ConsoleCursorAlpha",
                        )
                Row {
                    Text(text = "computed: ", style = mono, color = ConsoleText)
                    Text(
                        text = "█",
                        style = mono,
                        color = ConsoleText.copy(alpha = cursorAlpha),
                    )
                }
            } else {
                Text(
                    text = "computed: ${computedSha256 ?: "—"}",
                    style = mono,
                    color = ConsoleText,
                )
            }

            val statusText: String
            val statusColor: Color
            when (verification) {
                ApkVerification.VERIFYING -> {
                    statusText = stringResource(R.string.update_console_status_hashing)
                    statusColor = ConsoleDim
                }

                ApkVerification.VERIFIED -> {
                    statusText = stringResource(R.string.update_console_status_match)
                    statusColor = ConsoleGreen
                }

                ApkVerification.FAILED -> {
                    statusText =
                        if (computedSha256 == null) {
                            stringResource(R.string.update_console_status_error)
                        } else {
                            stringResource(R.string.update_console_status_mismatch)
                        }
                    statusColor = ConsoleRed
                }

                else -> {
                    statusText = ""
                    statusColor = ConsoleDim
                }
            }

            Text(
                text = "status:   $statusText",
                style = mono.copy(fontWeight = FontWeight.SemiBold),
                color = statusColor,
            )
        }
    }
}
