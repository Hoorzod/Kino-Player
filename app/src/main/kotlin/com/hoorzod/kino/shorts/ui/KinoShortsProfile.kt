package com.hoorzod.kino.shorts.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hoorzod.kino.shorts.data.KinoCollection
import com.hoorzod.kino.shorts.data.KinoShortsRepository
import xyz.mpv.rex.ui.icons.MaterialSymbolIcon
import xyz.mpv.rex.ui.icons.RexIcon

private enum class KinoProfileTab(val label: String, val symbol: String) {
    Liked("Liked", "favorite"),
    Disliked("Disliked", "thumb_down"),
    Collections("Collections", "folder"),
}

/**
 * Profile: Liked / Disliked / Collections in three icon tabs. Icons are
 * outline when unselected and filled + theme-primary when selected
 * (Material Symbols FILL axis via [RexIcon]).
 */
@Composable
internal fun KinoShortsProfile(
    repository: KinoShortsRepository,
    likedPaths: Set<String>,
    dislikedPaths: Set<String>,
    collections: List<KinoCollection>,
    onVideoClick: (String, List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableStateOf(KinoProfileTab.Liked) }
    var selectedPaths by rememberSaveable { mutableStateOf<Set<String>>(emptySet()) }
    BackHandler(enabled = selectedPaths.isNotEmpty()) { selectedPaths = emptySet() }

    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = "Profile",
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp),
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            KinoProfileTab.entries.forEach { tab ->
                KinoProfileTabItem(
                    tab = tab,
                    selected = tab == selectedTab,
                    onClick = { selectedTab = tab; selectedPaths = emptySet() },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Box(modifier = Modifier.fillMaxSize()) {
            when (selectedTab) {
                KinoProfileTab.Liked -> if (likedPaths.isEmpty()) {
                    KinoEmptyState(
                        title = "No liked shorts yet",
                        subtitle = "Shorts you like will show up here.",
                    )
                } else {
                    val paths = likedPaths.sorted()
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (selectedPaths.isNotEmpty()) KinoFileSelectionActions(
                            selectedPaths = selectedPaths,
                            allPaths = paths,
                            repository = repository,
                            onSelectionChange = { selectedPaths = it },
                            onRefresh = { },
                        )
                        KinoVideoGrid(
                            paths = paths,
                            onVideoClick = { path ->
                                if (selectedPaths.isNotEmpty()) selectedPaths =
                                    if (path in selectedPaths) selectedPaths - path else selectedPaths + path
                                else onVideoClick(path, paths)
                            },
                            onVideoLongClick = { selectedPaths = selectedPaths + it },
                            selectedPaths = selectedPaths,
                        )
                    }
                }

                KinoProfileTab.Disliked -> if (dislikedPaths.isEmpty()) {
                    KinoEmptyState(
                        title = "No disliked shorts",
                        subtitle = "Shorts you dislike will show up here.",
                    )
                } else {
                    val paths = dislikedPaths.sorted()
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (selectedPaths.isNotEmpty()) KinoFileSelectionActions(
                            selectedPaths = selectedPaths,
                            allPaths = paths,
                            repository = repository,
                            onSelectionChange = { selectedPaths = it },
                            onRefresh = { },
                        )
                        KinoVideoGrid(
                            paths = paths,
                            onVideoClick = { path ->
                                if (selectedPaths.isNotEmpty()) selectedPaths =
                                    if (path in selectedPaths) selectedPaths - path else selectedPaths + path
                                else onVideoClick(path, paths)
                            },
                            onVideoLongClick = { selectedPaths = selectedPaths + it },
                            selectedPaths = selectedPaths,
                        )
                    }
                }

                KinoProfileTab.Collections -> KinoCollectionsContent(
                    repository = repository,
                    collections = collections,
                    onVideoClick = onVideoClick,
                )
            }
        }
    }
}

@Composable
private fun KinoProfileTabItem(
    tab: KinoProfileTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val tint = if (selected) primary else Color.White.copy(alpha = 0.55f)
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = tab.label
                this.selected = selected
            }
            .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        RexIcon(
            icon = MaterialSymbolIcon(tab.symbol),
            contentDescription = null,
            isFilled = selected,
            tint = tint,
            modifier = Modifier.size(26.dp),
        )
        Text(
            text = tab.label,
            color = tint,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (selected) primary else Color.White.copy(alpha = 0.12f)),
        )
    }
}
