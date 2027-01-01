package com.hoorzod.kino.shorts.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hoorzod.kino.shorts.data.KinoShortsRepository
import org.koin.compose.koinInject
import xyz.mpv.rex.preferences.BrowserPreferences
import xyz.mpv.rex.ui.browser.LocalBottomBarPresent
import xyz.mpv.rex.ui.browser.LocalNavigationBarHeight
import xyz.mpv.rex.ui.browser.shorts.ShortsScreen
import xyz.mpv.rex.ui.icons.MaterialSymbolIcon
import xyz.mpv.rex.ui.icons.RexIcon
import xyz.mpv.rex.ui.theme.MpvexShortsTheme
import java.io.File

private enum class KinoShortsTab(val label: String, val symbol: String) {
    Home("Home", "home"),
    Folders("Folders", "folder_open"),
    Collection("Collection", "collections_bookmark"),
    Profile("Profile", "person"),
}

/** Kino Shorts with a compact five-action navigation bar. */
@Composable
fun KinoShortsShell() {
    val context = LocalContext.current
    val repository = koinInject<KinoShortsRepository>()
    val browserPreferences = koinInject<BrowserPreferences>()
    val homeViewModel: KinoShortsViewModel = viewModel(
        factory = KinoShortsViewModel.factory(
            context.applicationContext as android.app.Application
        )
    )

    val likedPaths by remember(repository) { repository.likedPaths }.collectAsState(initial = emptySet())
    val dislikedPaths by remember(repository) { repository.dislikedPaths }.collectAsState(initial = emptySet())
    val collections by remember(repository) { repository.collections }.collectAsState(initial = emptyList())
    val lastWatchedPath by browserPreferences.lastWatchedShortPath.changes()
        .collectAsState(initial = browserPreferences.lastWatchedShortPath.get())

    var selectedTab by rememberSaveable { mutableStateOf(KinoShortsTab.Home) }
    var playerPath by rememberSaveable { mutableStateOf<String?>(null) }
    var playerRestrictedPaths by remember { mutableStateOf<List<String>?>(null) }

    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val providedBarHeight = LocalNavigationBarHeight.current
    val barHeight = providedBarHeight.coerceAtLeast(48.dp + navBarInset)

    BackHandler(enabled = playerPath != null) { playerPath = null }
    BackHandler(enabled = playerPath == null && selectedTab != KinoShortsTab.Home) {
        selectedTab = KinoShortsTab.Home
    }

    MpvexShortsTheme {
        CompositionLocalProvider(
            LocalNavigationBarHeight provides barHeight,
            LocalBottomBarPresent provides true,
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black),
            ) {
                val statusBarInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = statusBarInset, bottom = barHeight),
                ) {
                    when (selectedTab) {
                        KinoShortsTab.Profile -> KinoShortsProfile(
                            repository = repository,
                            likedPaths = likedPaths,
                            dislikedPaths = dislikedPaths,
                            collections = collections,
                            onVideoClick = { path, paths ->
                                playerPath = path
                                playerRestrictedPaths = paths
                            },
                        )
                        KinoShortsTab.Home -> KinoShortsHome(
                            viewModel = homeViewModel,
                            onVideoClick = {
                                playerPath = it
                                playerRestrictedPaths = null
                            },
                        )
                        KinoShortsTab.Folders -> KinoShortsFolders(
                            viewModel = homeViewModel,
                            onVideoClick = { path ->
                                playerPath = path
                                playerRestrictedPaths = homeViewModel.folderVideos.value.map { it.path }
                            },
                        )
                        KinoShortsTab.Collection -> KinoCollectionsContent(
                            repository = repository,
                            collections = collections,
                            onVideoClick = { path, paths ->
                                playerPath = path
                                playerRestrictedPaths = paths
                            },
                        )
                    }
                }

                playerPath?.let { path ->
                    key(path, playerRestrictedPaths) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            ShortsScreen(
                                initialVideoPath = path,
                                restrictedPaths = playerRestrictedPaths,
                            ).Content()
                        }
                    }
                }

                KinoShortsBottomBar(
                    selectedTab = selectedTab,
                    onTabSelected = { tab ->
                        selectedTab = tab
                        playerPath = null
                        playerRestrictedPaths = null
                    },
                    onPlayerClick = {
                        if (lastWatchedPath.isNotBlank() && File(lastWatchedPath).isFile) {
                            playerPath = lastWatchedPath
                            playerRestrictedPaths = null
                        } else {
                            Toast.makeText(context, "No available last-played video", Toast.LENGTH_SHORT).show()
                        }
                    },
                    barHeight = barHeight,
                    navBarInset = navBarInset,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

@Composable
private fun KinoShortsBottomBar(
    selectedTab: KinoShortsTab,
    onTabSelected: (KinoShortsTab) -> Unit,
    onPlayerClick: () -> Unit,
    barHeight: androidx.compose.ui.unit.Dp,
    navBarInset: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val items = listOf(
        KinoShortsTab.Home,
        KinoShortsTab.Folders,
        null,
        KinoShortsTab.Collection,
        KinoShortsTab.Profile,
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .background(Color.Black)
            .padding(bottom = navBarInset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { tab ->
            val isPlayer = tab == null
            val selected = tab == selectedTab
            val tint = if (selected) Color(0xFFFF2D55) else Color.White
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable { if (isPlayer) onPlayerClick() else onTabSelected(tab!!) }
                    .semantics {
                        contentDescription = if (isPlayer) "Player" else tab!!.label
                        this.selected = selected
                    },
                contentAlignment = Alignment.Center,
            ) {
                RexIcon(
                    icon = MaterialSymbolIcon(if (isPlayer) "play_arrow" else tab!!.symbol),
                    contentDescription = null,
                    isFilled = selected || isPlayer,
                    tint = if (isPlayer) Color.White else tint,
                    modifier = Modifier.size(if (isPlayer) 28.dp else 24.dp),
                )
            }
        }
    }
}
