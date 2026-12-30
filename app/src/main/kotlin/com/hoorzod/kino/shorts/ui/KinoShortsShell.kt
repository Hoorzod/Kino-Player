package com.hoorzod.kino.shorts.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hoorzod.kino.shorts.data.KinoShortsRepository
import org.koin.compose.koinInject
import xyz.mpv.rex.ui.browser.LocalBottomBarPresent
import xyz.mpv.rex.ui.browser.LocalNavigationBarHeight
import xyz.mpv.rex.ui.browser.shorts.ShortsScreen
import xyz.mpv.rex.ui.icons.MaterialSymbolIcon
import xyz.mpv.rex.ui.icons.RexIcons
import xyz.mpv.rex.ui.icons.RexIcon
import xyz.mpv.rex.ui.theme.MpvexShortsTheme

private enum class KinoShortsTab(val label: String, val icon: MaterialSymbolIcon) {
    Profile("Profile", RexIcons.Person),
    Home("Home", RexIcons.Home),
    Collection("Collection", RexIcons.Folder),
}

/**
 * Kino Shorts shell: Profile / Home / Collection with its own TikTok-style
 * bottom bar, replacing the app tab bar while the Shorts tab is active.
 *
 * Contract with the parent (MainScreen): the app bar is hidden and
 * [LocalNavigationBarHeight] = 64dp + navigation-bar inset with
 * [LocalBottomBarPresent] = true are provided, so this bar occupies exactly
 * the footprint the app bar would have and the existing player's progress
 * bar insets flush above it. If a smaller height is ever provided, the
 * shell falls back to 64dp + inset and re-provides the locals so player
 * geometry stays correct either way.
 *
 * Icons are outline when unselected and filled + theme-primary ("lit")
 * when selected, via the Material Symbols FILL axis in [RexIcon].
 */
@Composable
fun KinoShortsShell() {
    val context = LocalContext.current
    val repository = koinInject<KinoShortsRepository>()
    val homeViewModel: KinoShortsViewModel = viewModel(
        factory = KinoShortsViewModel.factory(
            context.applicationContext as android.app.Application
        )
    )

    val likedPaths by remember(repository) { repository.likedPaths }
        .collectAsState(initial = emptySet())
    val dislikedPaths by remember(repository) { repository.dislikedPaths }
        .collectAsState(initial = emptySet())
    val collections by remember(repository) { repository.collections }
        .collectAsState(initial = emptyList())

    var selectedTab by rememberSaveable { mutableStateOf(KinoShortsTab.Home) }
    var playerPath by rememberSaveable { mutableStateOf<String?>(null) }
    var playerRestrictedPaths by remember { mutableStateOf<List<String>?>(null) }

    val navBarInset = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    val providedBarHeight = LocalNavigationBarHeight.current
    val barHeight = providedBarHeight.coerceAtLeast(64.dp + navBarInset)

    // Back: player -> grid, Profile/Collection -> Home, then the parent's
    // handler (leave Shorts tab) takes over.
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
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                // Tab content, padded so nothing sits under the shell bar.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = barHeight)
                        .statusBarsPadding(),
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

                // Player overlay: full area; ShortsScreen insets its pages
                // and progress bar by LocalNavigationBarHeight (= barHeight
                // above), so video/progress sit flush above the shell bar.
                // Profile and collection entries carry their exact path set;
                // Home entries use the normal discovered feed.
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
    barHeight: androidx.compose.ui.unit.Dp,
    navBarInset: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .background(Color.Black),
    ) {
        HorizontalDivider(color = Color.White.copy(alpha = 0.12f), thickness = 0.5.dp)
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = navBarInset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KinoShortsTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val tint = if (selected) primary else Color.White.copy(alpha = 0.55f)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onTabSelected(tab) }
                        .semantics {
                            contentDescription = tab.label
                            this.selected = selected
                        }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (selected) {
                                    primary.copy(alpha = 0.18f)
                                } else {
                                    Color.Transparent
                                }
                            )
                            .padding(horizontal = 18.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        RexIcon(
                            icon = tab.icon,
                            contentDescription = null,
                            isFilled = selected,
                            tint = tint,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Text(
                        text = tab.label,
                        color = tint,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 1.dp),
                    )
                }
            }
        }
    }
}
