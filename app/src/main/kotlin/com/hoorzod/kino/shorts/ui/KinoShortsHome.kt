package com.hoorzod.kino.shorts.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Shorts Home landing: folder selection (persisted to the existing
 * `shortsSourceFolders` pref, empty = all) above a 3-column grid of the
 * discovered shorts. Tapping a video opens the player at that video.
 */
@Composable
internal fun KinoShortsHome(
    viewModel: KinoShortsViewModel,
    onVideoClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val folders by viewModel.folders.collectAsState()
    val videos by viewModel.videos.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val selectedFolders by viewModel.selectedFolders.collectAsState()

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Shorts",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            if (isLoading && videos.isNotEmpty()) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
            }
            TextButton(onClick = { viewModel.refresh() }) {
                Text("Refresh")
            }
        }

        if (folders.isNotEmpty()) {
            Text(
                text = if (selectedFolders.isEmpty()) {
                    "Folders · all included"
                } else {
                    "Folders · ${selectedFolders.size} selected"
                },
                color = Color.White.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 6.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                item(key = "__all__") {
                    KinoFolderChip(
                        label = "All folders",
                        selected = selectedFolders.isEmpty(),
                        onClick = { viewModel.selectAllFolders() },
                    )
                }
                lazyRowItems(folders, key = { it.path }) { folder ->
                    KinoFolderChip(
                        label = "${folder.name} · ${folder.videoCount}",
                        selected = viewModel.isFolderIncluded(folder, selectedFolders),
                        onClick = { viewModel.toggleFolder(folder) },
                    )
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                isLoading && videos.isEmpty() -> KinoLoadingState("Finding shorts…")
                videos.isEmpty() -> KinoEmptyState(
                    title = "No shorts found",
                    subtitle = "No vertical videos in the selected folders. " +
                        "Pick more folders above, or check media permissions.",
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(videos, key = { it.path }) { video ->
                        KinoVideoTile(
                            path = video.path,
                            durationLabel = video.durationFormatted,
                            onClick = { onVideoClick(video.path) },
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
        }
    }
}

@Composable
private fun KinoFolderChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(text = label, style = MaterialTheme.typography.labelMedium)
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
            selectedLabelColor = MaterialTheme.colorScheme.primary,
            containerColor = Color.White.copy(alpha = 0.08f),
            labelColor = Color.White.copy(alpha = 0.75f),
        ),
        border = null,
        leadingIcon = null,
    )
}
