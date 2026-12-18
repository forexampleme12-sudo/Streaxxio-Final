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
import androidx.compose.runtime.remember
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
    var detailApi: String? = null
    var detailUrl: String? = null
    var play: PlayArgs? = null

    data class PlayArgs(
        val apiName: String,
        val data: String,
        val title: String,
        val poster: String?,
        val pageUrl: String,
        val kind: String,
        val startMs: Long = 0L,
    )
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
    var showSplash by remember { mutableStateOf(true) }

    Box(Modifier.fillMaxSize()) {
        LiquidBackground {
            Scaffold(
                containerColor = Color.Transparent,
                bottomBar = {
                    val backStack by nav.currentBackStackEntryAsState()
                    val route = backStack?.destination?.route
                    if (route != null && tabs.any { it.route == route }) {
                        GlassBottomBar(current = route, onSelect = { tab ->
                            nav.navigate(tab) {
                                popUpTo("home") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        })
                    }
                }
            ) { padding ->
                NavHost(
                    navController = nav,
                    startDestination = "home",
                    modifier = Modifier.padding(padding),
                ) {
                    composable("home") {
                        HomeScreen(
                            onOpenDetail = { api, url -> openDetail(nav, api, url) },
                            onOpenPlayer = { nav.navigate("player") },
                        )
                    }
                    composable("search") {
                        SearchScreen(onOpenDetail = { api, url -> openDetail(nav, api, url) })
                    }
                    composable("downloads") {
                        DownloadsScreen(onPlay = { nav.navigate("player") })
                    }
                    composable("extensions") { ExtensionsScreen() }
                    composable("settings") { SettingsScreen() }
                    composable("detail") {
                        DetailScreen(
                            onBack = { nav.popBackStack() },
                            onOpenPlayer = { nav.navigate("player") },
                        )
                    }
                    composable("player") {
                        PlayerScreen(onBack = { nav.popBackStack() })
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
    nav.navigate("detail")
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
                icon = { Icon(tab.icon, contentDescription = tab.label, modifier = Modifier.size(22.dp)) },
                label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall) },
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
