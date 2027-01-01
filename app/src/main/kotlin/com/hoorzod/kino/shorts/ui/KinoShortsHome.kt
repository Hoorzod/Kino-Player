package com.hoorzod.kino.shorts.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.Menu
import xyz.mpv.rex.ui.browser.MainScreen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import org.koin.compose.koinInject
import com.hoorzod.kino.shorts.data.KinoShortsRepository
import java.io.File

/**
 * Shorts Home landing: a 3-column grid of discovered shorts, with a
 * shortcut to the last played video. Tapping a video opens the player at that video.
 */
@Composable
internal fun KinoShortsHome(
    viewModel: KinoShortsViewModel,
    onVideoClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val repository = koinInject<KinoShortsRepository>()
    val videos by viewModel.videos.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val lastWatchedPath by viewModel.lastWatchedPath.collectAsState()
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val orderedVideos = viewModel.sortVideosForDisplay(videos)
    val watchedIndex = orderedVideos.indexOfFirst { it.path == lastWatchedPath }
    val columns by viewModel.gridColumns.collectAsState()
    var sortMenuOpen by remember { mutableStateOf(false) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmDelete by remember { mutableStateOf(false) }
    BackHandler(enabled = selectedPaths.isNotEmpty()) { selectedPaths = emptySet() }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectedPaths.isNotEmpty()) {
                Text(selectedPaths.size.toString() + " selected", color = Color.White, modifier = Modifier.weight(1f))
                TextButton(onClick = { selectedPaths = orderedVideos.map { it.path }.toSet() }) { Text("Select all") }
                TextButton(onClick = { confirmDelete = true }) { Text("Delete") }
                TextButton(onClick = { selectedPaths = emptySet() }) { Text("Close") }
            } else {
            Text(
                text = "Shorts",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { MainScreen.requestTab(0) }) {
                Icon(Icons.Filled.Menu, contentDescription = "Main menu", tint = Color.White)
            }
            if (isLoading && videos.isNotEmpty()) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = { sortMenuOpen = true }) { Icon(Icons.Filled.Sort, contentDescription = "Sort", tint = Color.White) }
            DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                listOf("name_asc" to "Name ↑", "name_desc" to "Name ↓", "date_asc" to "Date ↑", "date_desc" to "Date ↓", "size_asc" to "Size ↑", "size_desc" to "Size ↓", "duration_asc" to "Duration ↑", "duration_desc" to "Duration ↓").forEach { (value, label) ->
                    DropdownMenuItem(text = { Text(label) }, onClick = { viewModel.setSortMode(value); sortMenuOpen = false })
                }
            }
            TextButton(onClick = { viewModel.setGridColumns(if (columns == 1) 3 else columns - 1) }) { Text("−") }
            TextButton(onClick = { viewModel.setGridColumns(if (columns == 1) 3 else (columns + 1).coerceAtMost(5)) }) { Text("+") }
            IconButton(onClick = { viewModel.refresh() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = Color.White)
            }
            }
        }


        Box(modifier = Modifier.fillMaxSize()) {
            when {
                isLoading && videos.isEmpty() -> KinoLoadingState("Finding shorts…")
                videos.isEmpty() -> KinoEmptyState(
                    title = "No shorts found",
                    subtitle = "No videos found. Check media permissions or refresh the library.",
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    state = gridState,
                    contentPadding = PaddingValues(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(orderedVideos, key = { it.path }) { video ->
                        KinoVideoTile(
                            path = video.path,
                            durationLabel = video.durationFormatted,
                            watchedNow = video.path == lastWatchedPath,
                            onClick = {
                                if (selectedPaths.isNotEmpty()) {
                                    selectedPaths = if (video.path in selectedPaths) selectedPaths - video.path else selectedPaths + video.path
                                } else onVideoClick(video.path)
                            },
                            onLongClick = { selectedPaths = selectedPaths + video.path },
                        )
                    }
                    if (isLoading) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
            if (watchedIndex >= 0) {
                FloatingActionButton(
                    onClick = { scope.launch { gridState.animateScrollToItem(watchedIndex) } },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = "Watched Now")
                }
            }
        }
    }
}

