package com.example.data.ai

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.interfaces.IMedia
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

private const val TAG = "VlcVideoEngine"
private const val MAX_VLC_TEMP_COPY_BYTES = 350L * 1024L * 1024L

data class VlcParsedMetadata(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val codec: String,
    val hasAudio: Boolean,
)

object VlcVideoEngine {

    private val ALLOWED_EXTENSIONS = setOf(
        "mp4", "mov", "m4v", "mkv", "webm", "avi", "flv", "wmv", "ts", "m2ts",
        "3gp", "3g2", "ogv", "mpg", "mpeg", "vob", "asf", "f4v",
    )

    fun createPlaybackOptions(): ArrayList<String> = arrayListOf(
        "--file-caching=600",
        "--network-caching=600",
        "--no-drop-late-frames",
        "--no-skip-frames",
        "--avcodec-fast",
        "--quiet",
    )

    fun createProbeOptions(): ArrayList<String> = arrayListOf(
        "--no-audio",
        "--no-video",
        "--no-sub-autodetect-file",
        "--quiet",
    )

    fun copyUriToTempFile(
        context: Context,
        uri: Uri,
        displayName: String,
        maxBytes: Long = MAX_VLC_TEMP_COPY_BYTES,
    ): File? = runCatching {
        val dir = File(context.cacheDir, "vlc_tmp").apply { mkdirs() }
        // Keep cache bounded by deleting older temp files
        dir.listFiles()
            ?.sortedByDescending { it.lastModified() }
            ?.drop(1)
            ?.forEach { old -> runCatching { old.delete() } }

        val ext = displayName.substringAfterLast('.', "mp4").lowercase(Locale.US)
            .takeIf { it in ALLOWED_EXTENSIONS } ?: "mp4"
        val outFile = File(dir, "vlc_input_${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                val buf = ByteArray(64 * 1024)
                var copied = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    copied += read
                    if (copied > maxBytes) {
                        outFile.delete()
                        return@runCatching null
                    }
                    output.write(buf, 0, read)
                }
                output.flush()
            }
        } ?: return@runCatching null
        if (outFile.length() > 0L) outFile else {
            outFile.delete()
            null
        }
    }.getOrNull()

    suspend fun parseMetadata(
        context: Context,
        uri: Uri,
        displayName: String,
        fileSizeBytes: Long,
    ): VlcParsedMetadata? = withContext(Dispatchers.IO) {
        withTimeoutOrNull(10_000L) {
            var tempFile: File? = null
            var pfd: android.os.ParcelFileDescriptor? = null
            var libVlc: LibVLC? = null
            var media: Media? = null
            try {
                libVlc = LibVLC(context.applicationContext, createProbeOptions())

                val sourcePath = if (fileSizeBytes in 1L..MAX_VLC_TEMP_COPY_BYTES) {
                    tempFile = copyUriToTempFile(context, uri, displayName)
                    tempFile?.absolutePath
                } else {
                    null
                }

                media = if (sourcePath != null) {
                    Media(libVlc, sourcePath)
                } else {
                    pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return@withTimeoutOrNull null
                    Media(libVlc, pfd.fileDescriptor)
                }

                // Parse local media headers synchronously using LibVLC's FFmpeg demuxer
                media.parse(IMedia.Parse.ParseLocal)

                val durationMs = media.duration.coerceAtLeast(0L)
                var width = 0
                var height = 0
                var codec = ""
                var hasAudio = false

                val trackCount = media.trackCount
                for (i in 0 until trackCount) {
                    val track = media.getTrack(i) ?: continue
                    when (track.type) {
                        IMedia.Track.Type.Video -> {
                            val vt = track as? IMedia.VideoTrack ?: continue
                            if (vt.width > width) width = vt.width
                            if (vt.height > height) height = vt.height
                            if (codec.isBlank() && !vt.codec.isNullOrBlank()) {
                                codec = formatCodecLabel(vt.codec)
                            }
                        }
                        IMedia.Track.Type.Audio -> {
                            hasAudio = true
                        }
                        else -> Unit
                    }
                }

                if (durationMs <= 0L && width <= 0 && !hasAudio && codec.isBlank()) {
                    return@withTimeoutOrNull null
                }

                VlcParsedMetadata(
                    durationMs = durationMs,
                    width = width,
                    height = height,
                    codec = codec,
                    hasAudio = hasAudio,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "LibVLC metadata probe failed", t)
                null
            } finally {
                runCatching { media?.release() }
                runCatching { libVlc?.release() }
                runCatching { pfd?.close() }
                runCatching { tempFile?.delete() }
            }
        }
    }

    fun formatCodecLabel(raw: String): String {
        val norm = raw.trim().lowercase(Locale.US)
        return when {
            "hevc" in norm || "h265" in norm || "hvc1" in norm || "hev1" in norm -> "H.265 / HEVC"
            "h264" in norm || "avc" in norm -> "H.264"
            "av01" in norm || norm == "av1" -> "AV1"
            "vp9" in norm || "vp09" in norm -> "VP9"
            "vp8" in norm || "vp08" in norm -> "VP8"
            "mp4v" in norm -> "MPEG-4"
            "wmv" in norm || "vc-1" in norm || "vc1" in norm -> "WMV / VC-1"
            "flv" in norm -> "FLV"
            "prores" in norm || "apch" in norm || "apcn" in norm -> "ProRes"
            "mpeg" in norm || "mp2v" in norm -> "MPEG"
            "divx" in norm || "xvid" in norm -> "Xvid / DivX"
            else -> raw.uppercase(Locale.US)
        }
    }
}
