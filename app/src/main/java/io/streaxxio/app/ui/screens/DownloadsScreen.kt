package io.streaxxio.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.streaxxio.app.data.DownloadRow
import io.streaxxio.app.download.Downloader
import io.streaxxio.app.ui.EmptyState
import io.streaxxio.app.ui.NavBus
import io.streaxxio.app.ui.theme.GlassSurface
import io.streaxxio.app.ui.theme.LocalGlass
import java.util.Locale

@Composable
fun DownloadsScreen(onPlay: (NavBus.PlayArgs) -> Unit) {
    val glass = LocalGlass.current
    val context = LocalContext.current
    val downloads by Downloader.downloads.collectAsState()

    Column(Modifier.fillMaxSize()) {
        Text(
            "Downloads",
            style = MaterialTheme.typography.headlineMedium,
            color = glass.highText,
            modifier = Modifier.padding(16.dp)
        )

        if (downloads.isEmpty()) {
            EmptyState("Nothing here yet.\nOpen the player and pick ⤓ Download on a source.")
        } else {
            LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                items(downloads, key = { it.id }) { row ->
                    GlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        animated = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        row.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = glass.highText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        statusLabel(row),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.midText
                                    )
                                }
                                if (row.status == 0 || row.status == 1) {
                                    IconButton(onClick = { Downloader.remove(context, row) }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = glass.midText)
                                    }
                                } else if (row.status == 2) {
                                    IconButton(onClick = {
                                        val args = NavBus.PlayArgs(
                                            apiName = "", data = row.filePath, title = row.title,
                                            poster = null, pageUrl = "", kind = "file",
                                        )
                                        NavBus.play = args
                                        onPlay(args)
                                    }) {
                                        Icon(
                                            Icons.Filled.PlayArrow,
                                            contentDescription = "Play",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            if (row.status == 0 || row.status == 1) {
                                val progress =
                                    if (row.totalBytes > 0) (row.doneBytes.toFloat() / row.totalBytes).coerceIn(0f, 1f)
                                    else 0f
                                LinearProgressIndicator(
            progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun statusLabel(row: DownloadRow): String = when (row.status) {
    0 -> "Queued"
    1 -> "Downloading ${formatBytes(row.doneBytes)}" +
        (if (row.totalBytes > 0) " / ${formatBytes(row.totalBytes)}" else "")
    2 -> "Done · ${formatBytes(row.totalBytes)}"
    4 -> "Cancelled"
    else -> "Failed"
}

private fun formatBytes(b: Long): String = when {
    b >= 1_000_000_000 -> String.format(Locale.US, "%.1f GB", b / 1_000_000_000.0)
    b >= 1_000_000 -> String.format(Locale.US, "%.1f MB", b / 1_000_000.0)
    b >= 1_000 -> String.format(Locale.US, "%.0f KB", b / 1_000.0)
    else -> "$b B"
}

@Suppress("unused")
private val unusedWidth = Modifier.width(1.dp)
@Suppress("unused")
private val unusedArrangement = Arrangement.Top
