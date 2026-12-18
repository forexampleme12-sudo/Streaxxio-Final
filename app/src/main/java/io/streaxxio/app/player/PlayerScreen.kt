package io.streaxxio.app.player

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.USER_AGENT
import com.lagradost.cloudstream3.utils.ExtractorLink
import io.streaxxio.app.data.ProgressRow
import io.streaxxio.app.data.Store
import io.streaxxio.app.domain.ProviderCalls
import io.streaxxio.app.download.Downloader
import io.streaxxio.app.ui.EmptyState
import io.streaxxio.app.ui.LoadingDots
import io.streaxxio.app.ui.NavBus
import io.streaxxio.app.ui.theme.GlassSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val args = remember { NavBus.play }
    if (args == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { EmptyState("Nothing to play") }
        return
    }

    var links by remember { mutableStateOf<List<ExtractorLink>>(emptyList()) }
    var subs by remember { mutableStateOf<List<SubtitleFile>>(emptyList()) }
    var loading by remember { mutableStateOf(args.kind != "file") }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedLink by remember { mutableStateOf<ExtractorLink?>(null) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var startMs by remember { mutableLongStateOf(args.startMs) }

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            playWhenReady = true
        }
    }
    var playerReady by remember { mutableStateOf(false) }

    fun loadLinks() {
        if (args.kind == "file") return
        loading = true; error = null
        scope.launch {
            val res = runCatching { ProviderCalls.links(args.apiName, args.data) }
            res.fold(
                onSuccess = { r ->
                    links = r.links
                    subs = r.subtitles
                    if (r.links.isEmpty()) error = r.error ?: "No sources found" else selectedLink = r.links.first()
                },
                onFailure = { error = it.message ?: "Extraction failed" }
            )
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadLinks() }

    LaunchedEffect(selectedLink, args.kind) {
        val link = selectedLink
        val isFile = args.kind == "file"
        if (!isFile && link == null) return@LaunchedEffect

        val httpFactory = OkHttpDataSource.Factory(Downloader.http).apply {
            val headers = HashMap<String, String>()
            if (link != null) headers.putAll(link.getAllHeaders())
            headers.putIfAbsent("User-Agent", USER_AGENT)
            setDefaultRequestProperties(headers)
        }
        val factory = DefaultMediaSourceFactory(DefaultDataSource.Factory(context, httpFactory))

        val mediaItem: MediaItem = if (isFile) {
            MediaItem.fromUri(Uri.fromFile(File(args.data)))
        } else {
            val builder = MediaItem.Builder().setUri(link!!.url)
            if (subs.isNotEmpty()) builder.setSubtitleConfigurations(subs.map { s ->
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(s.url))
                    .setLanguage(s.lang)
                    .setMimeType(mimeFor(s.url))
                    .build()
            })
            builder.build()
        }

        player.setMediaSource(factory.createMediaSource(mediaItem))
        player.prepare()
        if (startMs > 0) player.seekTo(startMs)
        playerReady = true
        player.play()
    }

    LaunchedEffect(playerReady) {
        if (!playerReady) return@LaunchedEffect
        while (true) {
            delay(5_000)
            val pos = player.currentPosition
            val dur = player.duration
            if (pos > 5_000 || (dur > 0 && pos > dur / 20)) {
                Store.putProgress(ProgressRow("${args.apiName}|${args.pageUrl}", args.apiName, args.title, args.poster, args.pageUrl, if (args.kind == "episode") "episode" else "movie", args.data, pos, if (dur > 0) dur else 0, System.currentTimeMillis()))
            }
        }
    }

    DisposableEffect(player) {
        onDispose {
            val pos = runCatching { player.currentPosition }.getOrDefault(0L)
            val dur = runCatching { player.duration }.getOrDefault(0L).coerceAtLeast(0L)
            scope.launch {
                runCatching {
                    Store.putProgress(ProgressRow("${args.apiName}|${args.pageUrl}", args.apiName, args.title, args.poster, args.pageUrl, if (args.kind == "episode") "episode" else "movie", args.data, pos, dur, System.currentTimeMillis()))
                }
            }
            runCatching { player.release() }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx -> PlayerView(ctx).apply { useController = true; setShowSubtitleButton(true); this.player = player } },
            modifier = Modifier.fillMaxSize()
        )
        Row(
            Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Text(args.title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                selectedLink?.let { Text("${it.name} · ${it.quality}p", color = Color.White.copy(0.7f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            if (args.kind != "file" && links.size > 1) {
                Box {
                    IconButton(onClick = { showQualityMenu = true }) { Icon(Icons.Filled.HighQuality, "Quality", tint = Color.White) }
                    DropdownMenu(expanded = showQualityMenu, onDismissRequest = { showQualityMenu = false }) {
                        links.forEach { link ->
                            DropdownMenuItem(
                                text = { Text("${link.name} · ${link.quality}p" + if (link === selectedLink) "  ✓" else "") },
                                onClick = { startMs = player.currentPosition; selectedLink = link; showQualityMenu = false }
                            )
                        }
                    }
                }
            }
            if (args.kind != "file" && selectedLink != null) {
                IconButton(onClick = {
                    val link = selectedLink ?: return@IconButton
                    scope.launch {
                        runCatching {
                            Downloader.enqueue(context, args.title.replace(Regex("[^\\p{L}\\p{N} .-]"), "").take(60), link.url, link.getAllHeaders())
                        }
                    }
                }) {
                    Icon(Icons.Filled.Download, "Download", tint = Color.White)
                }
            }
        }
        when {
            loading -> LoadingDots(Modifier.align(Alignment.Center))
            error != null -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(error ?: "Error", color = Color.White.copy(0.85f), modifier = Modifier.padding(16.dp))
                GlassSurface(shape = RoundedCornerShape(50), animated = false) {
                    Text("Retry", color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { loadLinks() }.padding(horizontal = 18.dp, vertical = 9.dp))
                }
            }
        }
    }
}
private fun mimeFor(url: String): String = if (url.endsWith(".vtt", true)) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP
