package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.ViralVideo
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalMint
import com.example.ui.theme.WarmWhite

private const val TAG = "EmbeddedYouTubePlayer"
private val SAFE_YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
private const val MOBILE_CHROME_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

private class YouTubeErrorBridge(
    private val onEmbedError: (Int) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onPlayerError(code: Int) {
        mainHandler.post { onEmbedError(code) }
    }
}

private fun isAllowedYouTubeHost(host: String): Boolean {
    val h = host.lowercase()
    return h == "youtube.com" ||
        h.endsWith(".youtube.com") ||
        h == "youtube-nocookie.com" ||
        h.endsWith(".youtube-nocookie.com") ||
        h == "youtu.be" ||
        h.endsWith(".googlevideo.com") ||
        h.endsWith(".ytimg.com") ||
        h.endsWith(".googleusercontent.com")
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun EmbeddedYouTubePlayer(
    videoId: String,
    modifier: Modifier = Modifier,
    autoplay: Boolean = true,
    forceWebMode: Boolean = false,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val safeVideoId = remember(videoId) { videoId.trim().takeIf { SAFE_YOUTUBE_ID_REGEX.matches(it) } }

    // Use the app's real HTTPS package identity as Referer/origin (fixes YouTube Error 152-4 / 153).
    val appOrigin = remember(context) { "https://${context.packageName}" }
    var useMobileWebFallback by remember(safeVideoId, forceWebMode) { mutableStateOf(forceWebMode) }
    var lastEmbedErrorCode by remember(safeVideoId) { mutableStateOf<Int?>(null) }

    if (safeVideoId == null) {
        Box(
            modifier = modifier
                .background(Obsidian)
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Não foi possível reproduzir este vídeo aqui.",
                style = MaterialTheme.typography.bodyMedium,
                color = WarmWhite,
            )
        }
        return
    }

    val htmlEmbed = remember(safeVideoId, autoplay, appOrigin) {
        val autoFlag = if (autoplay) 1 else 0
        """
        <!DOCTYPE html>
        <html>
          <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
            <meta name="referrer" content="strict-origin-when-cross-origin">
            <style>
              html, body, #player {
                margin: 0;
                padding: 0;
                width: 100%;
                height: 100%;
                background-color: #000000;
                overflow: hidden;
              }
            </style>
          </head>
          <body>
            <div id="player"></div>
            <script src="https://www.youtube.com/iframe_api"></script>
            <script>
              var player;
              function onYouTubeIframeAPIReady() {
                player = new YT.Player('player', {
                  height: '100%',
                  width: '100%',
                  videoId: '$safeVideoId',
                  playerVars: {
                    'autoplay': $autoFlag,
                    'playsinline': 1,
                    'rel': 0,
                    'modestbranding': 1,
                    'fs': 1,
                    'enablejsapi': 1,
                    'origin': '$appOrigin',
                    'widget_referrer': '$appOrigin'
                  },
                  events: {
                    'onError': function(event) {
                      if (window.ViralLensPlayer && typeof event.data === 'number') {
                        window.ViralLensPlayer.onPlayerError(event.data);
                      }
                    }
                  }
                });
              }
            </script>
          </body>
        </html>
        """.trimIndent()
    }

    val webView = remember(context, safeVideoId) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(AndroidColor.BLACK)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                mediaPlaybackRequiresUserGesture = false
                loadWithOverviewMode = true
                useWideViewPort = true
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                allowFileAccess = false
                allowContentAccess = false
                cacheMode = WebSettings.LOAD_DEFAULT
                userAgentString = MOBILE_CHROME_USER_AGENT
            }
            val targetWebView = this
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(targetWebView, true)
            }
            addJavascriptInterface(
                YouTubeErrorBridge { code ->
                    Log.w(TAG, "YouTube IFrame error $code for video $safeVideoId; switching to mobile web player")
                    lastEmbedErrorCode = code
                    useMobileWebFallback = true
                },
                "ViralLensPlayer"
            )
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val uri = request?.url ?: return false
                    val host = uri.host.orEmpty()
                    if (isAllowedYouTubeHost(host)) {
                        return false
                    }
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                    }
                    return true
                }
            }
        }
    }

    LaunchedEffect(webView, safeVideoId, useMobileWebFallback, appOrigin) {
        if (useMobileWebFallback) {
            val mobileWatchUrl = "https://m.youtube.com/watch?v=$safeVideoId&feature=youtu.be"
            val headers = mapOf(
                "Referer" to appOrigin,
                "Referrer-Policy" to "strict-origin-when-cross-origin",
            )
            webView.loadUrl(mobileWatchUrl, headers)
        } else {
            webView.loadDataWithBaseURL(
                appOrigin,
                htmlEmbed,
                "text/html",
                "UTF-8",
                null,
            )
        }
    }

    DisposableEffect(lifecycleOwner, webView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> webView.onPause()
                Lifecycle.Event.ON_RESUME -> webView.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                webView.removeJavascriptInterface("ViralLensPlayer")
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.onPause()
                webView.removeAllViews()
                webView.destroy()
            }
        }
    }

    Box(modifier = modifier.background(Obsidian)) {
        AndroidView(
            factory = { webView },
            modifier = Modifier
                .matchParentSize()
                .testTag("embedded_youtube_player"),
        )
        if (useMobileWebFallback && lastEmbedErrorCode != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Obsidian.copy(alpha = 0.8f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "Player alternativo",
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalAmber,
                )
            }
        }
    }
}

@Composable
fun InAppVideoPlayerDialog(
    video: ViralVideo,
    onDismiss: () -> Unit,
    onAnalyzeClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var useWebMode by remember(video.videoId) { mutableStateOf(false) }
    BackHandler(onBack = onDismiss)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = true,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                .testTag("in_app_video_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = SignalCoral,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Assistindo no ViralLens",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = WarmWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = { useWebMode = !useWebMode },
                        modifier = Modifier.testTag("in_app_player_switch_mode_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Alternar modo de reprodução",
                            tint = SignalMint,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("in_app_player_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fechar player",
                            tint = WarmWhite,
                        )
                    }
                }

                // 16:9 Live Player (IFrame API with automatic mobile web fallback)
                EmbeddedYouTubePlayer(
                    videoId = video.videoId,
                    autoplay = true,
                    forceWebMode = useWebMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(if (useWebMode && video.isShort) 4f / 5f else 16f / 9f)
                        .clip(RoundedCornerShape(0.dp)),
                )

                // Video Info + Actions
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SignalBadge(
                            text = "🌍 ${video.effectiveCountryName}",
                            color = SignalMint,
                        )
                        SignalBadge(
                            text = video.nicheLabel,
                            color = SignalCoral,
                        )
                    }
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = WarmWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = video.channelTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (useWebMode) {
                            "Modo player web ativo. Toque no ícone de atualizar para voltar ao modo compacto."
                        } else {
                            "Se não reproduzir, o app troca automaticamente para o player web alternativo."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(video.youtubeUrl))
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "YouTube",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        if (onAnalyzeClick != null) {
                            Button(
                                onClick = {
                                    onDismiss()
                                    onAnalyzeClick()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SignalCoral,
                                    contentColor = WarmWhite,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Analisar",
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
