package io.streaxxio.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.streaxxio.app.player.PlayerScreen
import io.streaxxio.app.ui.screens.DetailScreen
import io.streaxxio.app.ui.screens.DownloadsScreen
import io.streaxxio.app.ui.screens.HomeScreen
import io.streaxxio.app.ui.screens.SearchScreen
import io.streaxxio.app.ui.screens.SettingsScreen
import io.streaxxio.app.ui.theme.LiquidBackground

object NavBus {
    @Volatile var detailApi: String? = null
    @Volatile var detailUrl: String? = null
    @Volatile var play: PlayArgs? = null

    data class PlayArgs(
        val apiName: String,
        val data: String,
        val title: String,
        val poster: String?,
        val pageUrl: String,
        val kind: String,
        val startMs: Long = 0L,
        val headers: Map<String, String> = emptyMap(),
    )

    fun clearDetail() {
        detailApi = null
        detailUrl = null
    }
}

private data class DockTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

private val dockTabs = listOf(
    DockTab("home", "Home", Icons.Rounded.Home),
    DockTab("search", "Search", Icons.Rounded.Search),
    DockTab("downloads", "Downloads", Icons.Rounded.Download),
    DockTab("settings", "Settings", Icons.Rounded.Settings),
)

@Composable
fun AppRoot() {
    val nav = rememberNavController()
    var showSplash by rememberSaveable { mutableStateOf(true) }

    Box(Modifier.fillMaxSize()) {
        LiquidBackground {
            Scaffold(
                containerColor = Color.Transparent,
                bottomBar = {
                    val backStack by nav.currentBackStackEntryAsState()
                    val route = backStack?.destination?.route
                    if (route != null && dockTabs.any { it.route == route }) {
                        LiquidGlassDock(
                            current = route,
                            onSelect = { tab ->
                                nav.navigate(tab) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                        )
                    }
                },
            ) { padding ->
                NavHost(
                    navController = nav,
                    startDestination = "home",
                    modifier = Modifier.padding(padding),
                ) {
                    composable("home") {
                        HomeScreen(
                            onOpenDetail = { api, url -> openDetail(nav, api, url) },
                            onOpenPlayer = { openPlayer(nav) },
                        )
                    }
                    composable("search") {
                        SearchScreen(onOpenDetail = { api, url -> openDetail(nav, api, url) })
                    }
                    composable("downloads") {
                        DownloadsScreen(onPlay = { openPlayer(nav) })
                    }
                    composable("settings") {
                        SettingsScreen(onBack = { nav.popBackStack() })
                    }
                    composable("detail") {
                        DetailScreen(
                            onBack = {
                                NavBus.clearDetail()
                                nav.popBackStack()
                            },
                            onOpenPlayer = { openPlayer(nav) },
                        )
                    }
                    composable("player") {
                        PlayerScreen(
                            onBack = {
                                NavBus.play = null
                                nav.popBackStack()
                            },
                        )
                    }
                }
            }
        }

        if (showSplash) {
            SplashOverlay(onFinished = { showSplash = false })
        }
    }
}

private fun openDetail(nav: NavHostController, apiName: String, url: String) {
    NavBus.detailApi = apiName
    NavBus.detailUrl = url
    nav.navigate("detail") { launchSingleTop = true }
}

private fun openPlayer(nav: NavHostController) {
    nav.navigate("player") { launchSingleTop = true }
}

@Composable
private fun LiquidGlassDock(
    current: String,
    onSelect: (String) -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Surface(
            shape = shape,
            color = Color.White.copy(alpha = 0.08f),
            border = BorderStroke(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.34f),
                        Color.White.copy(alpha = 0.08f),
                    )
                ),
            ),
            shadowElevation = 12.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.14f),
                                Color.Black.copy(alpha = 0.28f),
                            )
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                dockTabs.forEach { tab ->
                    val selected = tab.route == current
                    val pillShape = RoundedCornerShape(20.dp)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(pillShape)
                            .background(
                                if (selected) {
                                    Brush.verticalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.32f),
                                            Color.White.copy(alpha = 0.12f),
                                        )
                                    )
                                } else {
                                    Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                                }
                            )
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) Color.White.copy(alpha = 0.38f) else Color.Transparent,
                                shape = pillShape,
                            )
                            .clickable { onSelect(tab.route) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            modifier = Modifier.size(21.dp),
                            tint = if (selected) Color.White else Color.White.copy(alpha = 0.68f),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.68f),
                        )
                    }
                }
            }
        }
    }
}
