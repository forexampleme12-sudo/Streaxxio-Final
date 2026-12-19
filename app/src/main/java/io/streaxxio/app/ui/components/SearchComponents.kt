package io.streaxxio.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.streaxxio.app.data.CatalogItem

@Composable
fun AmbientCornerSearchButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    val cornerA = Color(0xFF00E5FF)
    val cornerB = Color(0xFFFF3D81)

    Box(
        modifier = modifier
            .size(58.dp)
            .clip(shape)
            .background(Color.Transparent)
            .border(
                width = 1.8.dp,
                brush = Brush.linearGradient(
                    colors = listOf(cornerA, Color.White.copy(alpha = 0.25f), cornerB),
                    start = Offset.Zero,
                    end = Offset(160f, 160f),
                ),
                shape = shape,
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(cornerA.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(0f, 0f),
                    radius = 120f,
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(cornerB.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(160f, 160f),
                    radius = 120f,
                )
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Search Plugins",
            tint = Color.White,
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
fun DynamicSearchIsland(
    expanded: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    pluginNames: List<String>,
    selectedPlugin: String?,
    onSelectPlugin: (String?) -> Unit,
    results: List<CatalogItem>,
    onStream: (CatalogItem) -> Unit,
    onDownload: (CatalogItem) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = expanded,
        enter = fadeIn() + expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut() + shrinkVertically(spring(stiffness = Spring.StiffnessMedium)),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xCC0C1018),
            border = BorderStroke(
                1.dp,
                Brush.linearGradient(
                    listOf(Color(0xFF00E5FF).copy(alpha = 0.6f), Color(0xFFFF3D81).copy(alpha = 0.6f))
                ),
            ),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search movies & anime in plugins...",
                                color = Color.White.copy(alpha = 0.5f),
                                fontSize = 14.sp,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            cursorBrush = SolidColor(Color(0xFF00E5FF)),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                if (pluginNames.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedPlugin == null,
                                onClick = { onSelectPlugin(null) },
                                label = { Text("All Plugins", maxLines = 1) },
                            )
                        }
                        items(pluginNames) { name ->
                            FilterChip(
                                selected = selectedPlugin == name,
                                onClick = { onSelectPlugin(name) },
                                label = { Text(name, maxLines = 1) },
                            )
                        }
                    }
                }

                if (results.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(results, key = { "${it.apiName}|${it.pageUrl}" }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.07f))
                                    .clickable { onStream(item) }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AsyncImage(
                                    model = item.posterUrl,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 44.dp, height = 62.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF1A202C)),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${item.apiName} • ${item.kind.replaceFirstChar { it.uppercase() }}",
                                        color = Color.White.copy(alpha = 0.65f),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                }
                                IconButton(onClick = { onStream(item) }) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Stream", tint = Color(0xFF00E5FF))
                                }
                                if (item.streamUrl.isNotBlank()) {
                                    IconButton(onClick = { onDownload(item) }) {
                                        Icon(Icons.Rounded.Download, contentDescription = "Download", tint = Color(0xFFFF3D81))
                                    }
                                }
                            }
                        }
                    }
                } else if (query.isNotBlank()) {
                    Text(
                        text = "No matches in selected plugin(s).",
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }
        }
    }
}
