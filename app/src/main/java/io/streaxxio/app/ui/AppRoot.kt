package io.streaxxio.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import io.streaxxio.app.ui.screens.ExtensionsScreen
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
    )

    fun clearDetail() {
        detailApi = null
        detailUrl = null
    }

    fun consumePlay(): PlayArgs? = play.also { play = null }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Home", Icons.Filled.Home),
    Tab("search", "Search", Icons.Filled.Search),
    Tab("downloads", "Downloads", Icons.Filled.Download),
    Tab("extensions", "Extensions", Icons.Filled.Extension),
    Tab("settings", "Settings", Icons.Filled.Settings),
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
                    if (route != null && tabs.any { it.route == route }) {
                        GlassBottomBar(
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
                    composable("extensions") { ExtensionsScreen() }
                    composable("settings") { SettingsScreen() }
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
    nav.navigate("detail") {
        launchSingleTop = true
    }
}

private fun openPlayer(nav: NavHostController) {
    nav.navigate("player") {
        launchSingleTop = true
    }
}

@Composable
private fun GlassBottomBar(current: String, onSelect: (String) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        tonalElevation = 0.dp,
    ) {
        tabs.forEach { tab ->
            val selected = tab.route == current
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab.route) },
                icon = {
                    Icon(
                        tab.icon,
                        contentDescription = tab.label,
                        modifier = Modifier.size(22.dp),
                    )
                },
                label = {
                    Text(
                        tab.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}
