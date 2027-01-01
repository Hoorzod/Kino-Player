package com.hoorzod.kino.shorts.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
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

/** Folder inclusion controls backed by the existing shortsSourceFolders preference. */
@Composable
internal fun KinoShortsFolders(
    viewModel: KinoShortsViewModel,
    modifier: Modifier = Modifier,
) {
    val folders by viewModel.folders.collectAsState()
    val selected by viewModel.selectedFolders.collectAsState()

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Folders", color = Color.White, style = MaterialTheme.typography.titleLarge)
                Text(
                    if (selected.isEmpty()) "All folders included" else "${selected.size} selected",
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            TextButton(onClick = { viewModel.selectAllFolders() }) { Text("Select all") }
        }

        if (folders.isEmpty()) {
            KinoEmptyState(
                title = "No folders found",
                subtitle = "Check media permissions and refresh the Shorts Home screen.",
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(folders, key = { it.path }) { folder ->
                    val checked = viewModel.isFolderIncluded(folder, selected)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.toggleFolder(folder) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(folder.name, color = Color.White, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "${folder.videoCount} videos",
                                color = Color.White.copy(alpha = 0.55f),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Checkbox(checked = checked, onCheckedChange = { viewModel.toggleFolder(folder) })
                    }
                }
            }
        }
    }
}
