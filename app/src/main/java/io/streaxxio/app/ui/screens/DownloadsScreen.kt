package io.streaxxio.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.streaxxio.app.data.DownloadRow
import io.streaxxio.app.data.MediaDownloader
import io.streaxxio.app.data.Store
import io.streaxxio.app.ui.NavBus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DownloadsScreen(onPlay: () -> Unit) {
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<DownloadRow>>(emptyList()) }

    LaunchedEffect(Unit) {
        while (true) {
            rows = runCatching { Store.downloads() }.getOrDefault(emptyList())
            delay(1_000L)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Downloads", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                OutlinedButton(onClick = { MediaDownloader.startPendingDownloads() }) { Text("Resume") }
            }
        }
        items(rows, key = { it.id }) { row ->
            val progress = if (row.totalBytes > 0L) (row.doneBytes.toFloat() / row.totalBytes).coerceIn(0f, 1f) else 0f
            val statusLabel = when (row.status) {
                0 -> "Queued"
                1 -> "Downloading"
                2 -> "Completed"
                4 -> "Cancelled"
                else -> "Error"
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(row.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                Text("$statusLabel • ${row.doneBytes / (1024 * 1024)} MB", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (row.status == 2) {
                        Button(onClick = {
                            NavBus.play = NavBus.PlayArgs(
                                apiName = "Local",
                                data = row.filePath,
                                title = row.title,
                                poster = null,
                                pageUrl = row.filePath,
                                kind = "movie",
                                headers = row.headers,
                            )
                            onPlay()
                        }) { Text("Play Offline") }
                    }
                    OutlinedButton(onClick = {
                        scope.launch {
                            Store.deleteDownload(row.id)
                            rows = Store.downloads()
                        }
                    }) { Text("Remove") }
                }
            }
        }
    }
}
