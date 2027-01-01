package com.hoorzod.kino.shorts.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.koin.compose.koinInject
import com.hoorzod.kino.shorts.data.KinoShortsRepository
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

/** Browse folders and open their videos. */
@Composable
internal fun KinoShortsFolders(
    viewModel: KinoShortsViewModel,
    onVideoClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val repository = koinInject<KinoShortsRepository>()
    val folders by viewModel.folders.collectAsState()
    val currentFolder by viewModel.currentFolder.collectAsState()
    val folderVideos by viewModel.folderVideos.collectAsState()
    val isLoading by viewModel.isFolderLoading.collectAsState()
    val columns by viewModel.gridColumns.collectAsState()
    val orderedFolderVideos = viewModel.sortVideosForDisplay(folderVideos)
    val duplicateFolderNames = folders.groupingBy { it.name.lowercase() }.eachCount().filterValues { it > 1 }.keys
    var sortMenuOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var selectedPaths by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Set<String>>(emptySet()) }
    var selectedFolderPaths by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Set<String>>(emptySet()) }
    var renameFolderPath by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var deleteFoldersConfirm by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = selectedPaths.isNotEmpty()) { selectedPaths = emptySet() }

    BackHandler(enabled = selectedPaths.isNotEmpty()) { selectedPaths = emptySet() }
    BackHandler(enabled = selectedFolderPaths.isNotEmpty()) { selectedFolderPaths = emptySet() }
    BackHandler(enabled = currentFolder != null && selectedPaths.isEmpty() && selectedFolderPaths.isEmpty()) { viewModel.closeFolder() }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (currentFolder == null && selectedFolderPaths.isNotEmpty()) {
                Text(selectedFolderPaths.size.toString() + " folders selected", color = Color.White, modifier = Modifier.weight(1f))
                TextButton(onClick = { selectedFolderPaths = folders.map { it.path }.toSet() }) { Text("All") }
                TextButton(enabled = selectedFolderPaths.size == 1, onClick = { renameFolderPath = selectedFolderPaths.singleOrNull() }) { Text("Rename") }
                TextButton(onClick = { deleteFoldersConfirm = true }) { Text("Delete") }
                TextButton(onClick = { selectedFolderPaths = emptySet() }) { Text("Close") }
            } else if (selectedPaths.isNotEmpty()) {
                KinoFileSelectionActions(
                    selectedPaths = selectedPaths,
                    allPaths = orderedFolderVideos.map { it.path },
                    repository = repository,
                    onSelectionChange = { selectedPaths = it },
                    onRefresh = { viewModel.refresh() },
                )
            } else Column(modifier = Modifier.weight(1f)) {
                Text(
                    currentFolder?.name ?: "Folders",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    if (currentFolder == null) "${folders.size} folders" else "${folderVideos.size} videos",
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (currentFolder != null) {
                IconButton(onClick = { sortMenuOpen = true }) { Icon(Icons.Filled.Sort, contentDescription = "Sort", tint = Color.White) }
                DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                    listOf("name_asc" to "Name ↑", "name_desc" to "Name ↓", "date_asc" to "Date ↑", "date_desc" to "Date ↓", "size_asc" to "Size ↑", "size_desc" to "Size ↓", "duration_asc" to "Duration ↑", "duration_desc" to "Duration ↓").forEach { (value, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { viewModel.setSortMode(value); sortMenuOpen = false })
                    }
                }
                TextButton(onClick = { viewModel.setGridColumns(if (columns == 1) 3 else columns - 1) }) { Text("−") }
                TextButton(onClick = { viewModel.setGridColumns(if (columns == 1) 3 else (columns + 1).coerceAtMost(5)) }) { Text("+") }
                TextButton(onClick = { viewModel.closeFolder() }) { Text("Back") }
            }
        }

        if (currentFolder == null) {
            if (folders.isEmpty()) {
                KinoEmptyState("No folders found", "Check media permissions and refresh Shorts Home.")
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(folders, key = { it.path }) { folder ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        if (selectedFolderPaths.isNotEmpty()) selectedFolderPaths =
                                            if (folder.path in selectedFolderPaths) selectedFolderPaths - folder.path else selectedFolderPaths + folder.path
                                        else viewModel.openFolder(folder)
                                    },
                                    onLongClick = { selectedFolderPaths = selectedFolderPaths + folder.path },
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(folder.name, color = Color.White, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "${folder.videoCount} videos",
                                    color = Color.White.copy(alpha = 0.55f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                if (folder.name.lowercase() in duplicateFolderNames) {
                                    Text(
                                        folder.path,
                                        color = Color.White.copy(alpha = 0.42f),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                    )
                                }
                            }
                            Text(if (folder.path in selectedFolderPaths) "✓" else "›", color = if (folder.path in selectedFolderPaths) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        } else if (isLoading) {
            KinoLoadingState("Loading folder…")
        } else if (folderVideos.isEmpty()) {
            KinoEmptyState("No videos found", "This folder does not contain playable videos.")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(orderedFolderVideos, key = { it.path }) { video ->
                    KinoVideoTile(
                        path = video.path,
                        durationLabel = video.durationFormatted,
                        watchedNow = false,
                        onClick = {
                            if (selectedPaths.isNotEmpty()) selectedPaths =
                                if (video.path in selectedPaths) selectedPaths - video.path else selectedPaths + video.path
                            else onVideoClick(video.path)
                        },
                        onLongClick = { selectedPaths = selectedPaths + video.path },
                    )
                }
            }
        }
    }
    renameFolderPath?.let { path ->
        KinoNameDialog(
            title = "Rename folder",
            confirmLabel = "Rename",
            initialName = File(path).name,
            onDismiss = { renameFolderPath = null },
            onConfirm = { name ->
                renameFolderPath = null
                scope.launch {
                    withContext(Dispatchers.IO) {
                        val source = File(path)
                        val target = File(source.parentFile, name.trim())
                        if (name.isNotBlank() && !target.exists()) source.renameTo(target)
                    }
                    selectedFolderPaths = emptySet()
                    viewModel.refresh()
                }
            },
        )
    }
    if (deleteFoldersConfirm) {
        KinoConfirmDialog(
            title = "Delete selected empty folders?",
            message = "Only empty folders can be deleted. Files inside folders will not be removed.",
            confirmLabel = "Delete",
            onDismiss = { deleteFoldersConfirm = false },
            onConfirm = {
                deleteFoldersConfirm = false
                scope.launch {
                    withContext(Dispatchers.IO) {
                        selectedFolderPaths.forEach { File(it).delete() }
                    }
                    selectedFolderPaths = emptySet()
                    viewModel.refresh()
                }
            },
        )
    }

}
