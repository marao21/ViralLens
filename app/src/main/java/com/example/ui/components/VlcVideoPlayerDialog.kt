package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.net.Uri
import android.view.TextureView
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ai.VlcVideoEngine
import com.example.data.model.UploadedVideoMetadata
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

data class VlcCapturedFrame(
    val timeMs: Long,
    val bitmap: Bitmap,
)

@Composable
fun VlcVideoPlayerDialog(
    metadata: UploadedVideoMetadata,
    autoExtractFramesOnOpen: Boolean = false,
    onDismiss: () -> Unit,
    onFramesExtracted: (frames: List<VlcCapturedFrame>, detectedDurationMs: Long, preview: Bitmap?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var statusText by remember { mutableStateOf("Iniciando motor VLC...") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isReady by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(autoExtractFramesOnOpen) }
    var currentTimeMs by remember { mutableLongStateOf(0L) }
    var totalDurationMs by remember { mutableLongStateOf(metadata.durationMs) }
    var seekFraction by remember { mutableFloatStateOf(0f) }
    var isUserSeeking by remember { mutableStateOf(false) }
    var isExtracting by remember { mutableStateOf(false) }
    var extractProgress by remember { mutableFloatStateOf(0f) }
    var capturedCount by remember { mutableIntStateOf(0) }

    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var textureAvailable by remember { mutableStateOf(false) }
    var libVlcRef by remember { mutableStateOf<LibVLC?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var tempFileRef by remember { mutableStateOf<File?>(null) }
    var pfdRef by remember { mutableStateOf<android.os.ParcelFileDescriptor?>(null) }
    var autoTriggered by remember { mutableStateOf(false) }

    val aspectRatio = remember(metadata.width, metadata.height) {
        if (metadata.width > 0 && metadata.height > 0) {
            (metadata.width.toFloat() / metadata.height.toFloat()).coerceIn(0.6f, 2.0f)
        } else {
            16f / 9f
        }
    }

    // Prepare local copy (or FD) and boot real LibVLC instance
    LaunchedEffect(metadata.uriString, textureAvailable) {
        if (!textureAvailable || mediaPlayerRef != null || errorText != null) return@LaunchedEffect
        val tv = textureViewRef ?: return@LaunchedEffect
        try {
            statusText = "Preparando vídeo para o motor VLC..."
            val uri = Uri.parse(metadata.uriString)
            val tempFile = withContext(Dispatchers.IO) {
                VlcVideoEngine.copyUriToTempFile(
                    context = context,
                    uri = uri,
                    displayName = metadata.displayName,
                )
            }
            tempFileRef = tempFile

            val vlc = LibVLC(context.applicationContext, VlcVideoEngine.createPlaybackOptions())
            libVlcRef = vlc
            val mp = MediaPlayer(vlc)
            mediaPlayerRef = mp

            val media = if (tempFile != null) {
                Media(vlc, tempFile.absolutePath)
            } else {
                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: error("Não foi possível abrir o arquivo selecionado.")
                pfdRef = pfd
                Media(vlc, pfd.fileDescriptor)
            }

            mp.media = media
            media.release()

            mp.setEventListener { event ->
                when (event.type) {
                    MediaPlayer.Event.Playing -> {
                        isPlaying = true
                        isReady = true
                        if (mp.length > 0L) totalDurationMs = mp.length
                        if (isMuted) mp.volume = 0 else mp.volume = 100
                        statusText = "Reproduzindo com motor VLC"
                    }
                    MediaPlayer.Event.Paused -> {
                        isPlaying = false
                    }
                    MediaPlayer.Event.EndReached -> {
                        isPlaying = false
                    }
                    MediaPlayer.Event.LengthChanged -> {
                        if (event.lengthChanged > 0L) totalDurationMs = event.lengthChanged
                    }
                    MediaPlayer.Event.TimeChanged -> {
                        if (!isUserSeeking) {
                            currentTimeMs = event.timeChanged.coerceAtLeast(0L)
                            if (totalDurationMs > 0L) {
                                seekFraction = (currentTimeMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                            }
                        }
                    }
                    MediaPlayer.Event.EncounteredError -> {
                        errorText = "O motor VLC não conseguiu abrir este arquivo (pode estar corrompido)."
                    }
                }
            }

            val vlcVout = mp.vlcVout
            vlcVout.setVideoView(tv)
            val w = tv.width.coerceAtLeast(640)
            val h = tv.height.coerceAtLeast(360)
            vlcVout.setWindowSize(w, h)
            vlcVout.attachViews()

            mp.volume = if (isMuted) 0 else 100
            mp.play()
        } catch (t: Throwable) {
            errorText = "Falha ao iniciar o motor VLC: ${t.localizedMessage ?: "erro desconhecido"}"
        }
    }

    // Automatic 12-frame capture routine using LibVLC + TextureView.getBitmap()
    fun runVlcFrameSweep() {
        val mp = mediaPlayerRef ?: return
        val tv = textureViewRef ?: return
        if (isExtracting) return

        scope.launch {
            isExtracting = true
            extractProgress = 0.05f
            capturedCount = 0
            mp.volume = 0
            isMuted = true
            statusText = "Lendo vídeo com motor VLC e capturando frames reais..."

            // Ensure playback is active long enough to populate length
            var waitTries = 0
            while (mp.length <= 0L && waitTries < 20) {
                delay(150L)
                waitTries++
            }
            val safeDuration = max(mp.length, totalDurationMs).coerceAtLeast(4_000L)
            totalDurationMs = safeDuration
            val targets = buildVlcSampleTimestamps(safeDuration, 12)
            val collected = mutableListOf<VlcCapturedFrame>()

            for ((idx, ms) in targets.withIndex()) {
                statusText = "Capturando frame ${idx + 1}/${targets.size} (${formatVlcMs(ms)})..."
                runCatching {
                    mp.time = ms
                    if (!mp.isPlaying) mp.play()
                }
                delay(420L)
                val rawBmp = tv.bitmap
                if (rawBmp != null) {
                    val scaled = scaleVlcBitmap(rawBmp, 640)
                    collected.add(VlcCapturedFrame(timeMs = ms, bitmap = scaled))
                    capturedCount = collected.size
                }
                extractProgress = ((idx + 1).toFloat() / targets.size.toFloat()).coerceIn(0.05f, 1f)
            }

            isExtracting = false
            if (collected.isNotEmpty()) {
                val preview = collected.getOrNull(1)?.bitmap ?: collected.first().bitmap
                onFramesExtracted(collected, safeDuration, preview)
                Toast.makeText(
                    context,
                    "${collected.size} frames reais capturados pelo VLC!",
                    Toast.LENGTH_SHORT,
                ).show()
                onDismiss()
            } else {
                statusText = "Não foi possível capturar frames — tente dar Play e usar 'Capturar frame'."
            }
        }
    }

    LaunchedEffect(isReady, autoExtractFramesOnOpen) {
        if (isReady && autoExtractFramesOnOpen && !autoTriggered && !isExtracting) {
            autoTriggered = true
            delay(350L)
            runVlcFrameSweep()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                mediaPlayerRef?.let { mp ->
                    mp.stop()
                    mp.vlcVout.detachViews()
                    mp.release()
                }
            }
            runCatching { libVlcRef?.release() }
            runCatching { pfdRef?.close() }
            runCatching { tempFileRef?.delete() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .border(1.5.dp, SignalCyan.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                .testTag("vlc_player_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = Obsidian,
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Motor VLC Embutido",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = WarmWhite,
                            )
                            NewFeatureBadge(label = "VLC", color = SignalAmber)
                        }
                        Text(
                            text = metadata.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("vlc_dialog_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fechar player VLC",
                            tint = WarmWhite,
                        )
                    }
                }

                // Video surface (TextureView enables real bitmap capture!)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatio)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).apply {
                                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                    override fun onSurfaceTextureAvailable(
                                        surface: SurfaceTexture,
                                        width: Int,
                                        height: Int,
                                    ) {
                                        textureViewRef = this@apply
                                        textureAvailable = true
                                    }

                                    override fun onSurfaceTextureSizeChanged(
                                        surface: SurfaceTexture,
                                        width: Int,
                                        height: Int,
                                    ) {
                                        mediaPlayerRef?.vlcVout?.setWindowSize(width, height)
                                    }

                                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                        textureAvailable = false
                                        return true
                                    }

                                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                                }
                            }
                        },
                        modifier = Modifier.matchParentSize(),
                    )

                    if (!isReady && errorText == null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(
                                color = SignalAmber,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(30.dp),
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmWhite,
                            )
                        }
                    }

                    errorText?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = SignalCoral,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }

                // Extraction progress
                if (isExtracting) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { extractProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = SignalMint,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        )
                        Text(
                            text = "$statusText ($capturedCount frames capturados)",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalMint,
                        )
                    }
                }

                // Playback controls
                if (errorText == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(
                            onClick = {
                                val mp = mediaPlayerRef ?: return@IconButton
                                if (mp.isPlaying) mp.pause() else mp.play()
                            },
                            enabled = isReady && !isExtracting,
                            modifier = Modifier.testTag("vlc_play_pause_button"),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
                                tint = WarmWhite,
                            )
                        }
                        Text(
                            text = formatVlcMs(currentTimeMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmWhite,
                        )
                        Slider(
                            value = seekFraction,
                            onValueChange = { value ->
                                isUserSeeking = true
                                seekFraction = value
                            },
                            onValueChangeFinished = {
                                val mp = mediaPlayerRef
                                if (mp != null && totalDurationMs > 0L) {
                                    mp.time = (totalDurationMs * seekFraction).toLong()
                                }
                                isUserSeeking = false
                            },
                            enabled = isReady && !isExtracting && totalDurationMs > 0L,
                            colors = SliderDefaults.colors(
                                thumbColor = SignalCyan,
                                activeTrackColor = SignalCyan,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = formatVlcMs(totalDurationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        IconButton(
                            onClick = {
                                val mp = mediaPlayerRef ?: return@IconButton
                                isMuted = !isMuted
                                mp.volume = if (isMuted) 0 else 100
                            },
                            enabled = isReady,
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                contentDescription = if (isMuted) "Ativar som" else "Silenciar",
                                tint = if (isMuted) SignalCoral else WarmWhite,
                            )
                        }
                    }

                    // Primary VLC Frame Capture Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { runVlcFrameSweep() },
                            enabled = isReady && !isExtracting,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("vlc_extract_12_frames_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SignalMint,
                                contentColor = Obsidian,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Capturar 12 frames",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val tv = textureViewRef ?: return@OutlinedButton
                                val raw = tv.bitmap ?: return@OutlinedButton
                                val scaled = scaleVlcBitmap(raw, 640)
                                onFramesExtracted(
                                    listOf(VlcCapturedFrame(timeMs = currentTimeMs, bitmap = scaled)),
                                    totalDurationMs,
                                    scaled,
                                )
                                Toast.makeText(
                                    context,
                                    "Frame em ${formatVlcMs(currentTimeMs)} salvo para análise!",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                            enabled = isReady && !isExtracting,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("vlc_capture_single_frame_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Este frame",
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildVlcSampleTimestamps(durationMs: Long, targetCount: Int): List<Long> {
    if (durationMs <= 12_000L) {
        val steps = minOf(targetCount, max(4, (durationMs / 1_500L).toInt()))
        return (0 until steps).map { idx ->
            ((durationMs * idx) / steps.toFloat()).roundToInt().toLong().coerceIn(0L, durationMs - 200L)
        }.distinct()
    }
    val hookPoints = listOf(500L, 4_000L, 10_000L).filter { it < durationMs }
    val bodyCount = (targetCount - hookPoints.size).coerceAtLeast(4)
    val startBody = 15_000L.coerceAtMost(durationMs / 4L)
    val endBody = (durationMs - 1_500L).coerceAtLeast(startBody + 1_000L)
    val step = (endBody - startBody).toDouble() / (bodyCount - 1).coerceAtLeast(1)
    val bodyPoints = (0 until bodyCount).map { i ->
        (startBody + step * i).toLong().coerceIn(0L, durationMs - 200L)
    }
    return (hookPoints + bodyPoints).distinct().sorted()
}

private fun scaleVlcBitmap(source: Bitmap, maxWidth: Int): Bitmap {
    if (source.width <= maxWidth) return source
    val ratio = maxWidth.toFloat() / source.width.toFloat()
    val newHeight = (source.height * ratio).roundToInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(source, maxWidth, newHeight, true)
    if (scaled !== source && !source.isRecycled) {
        runCatching { source.recycle() }
    }
    return scaled
}

private fun formatVlcMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d", totalSec / 60L, totalSec % 60L)
}
