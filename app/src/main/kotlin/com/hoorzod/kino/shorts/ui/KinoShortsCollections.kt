package com.hoorzod.kino.shorts.ui

import android.content.Intent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hoorzod.kino.shorts.data.KinoCollection
import com.hoorzod.kino.shorts.data.KinoShortsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import xyz.mpv.rex.ui.icons.MaterialSymbolIcon
import xyz.mpv.rex.ui.icons.RexIcon

/**
 * Collections grid + detail, shared by the Collection tab and the Profile
 * Collections tab. Tiles follow the TikTok reference: cover thumbnail,
 * name and video count underneath, "New collection" tile first.
 * Long-press enters multi-select; selected collections can be renamed,
 * exported or deleted, and selected videos can be managed in bulk.
 */
@Composable
internal fun KinoCollectionsContent(
    repository: KinoShortsRepository,
    collections: List<KinoCollection>,
    onVideoClick: (String, List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var openCollectionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<KinoCollection?>(null) }
    var deleteTarget by remember { mutableStateOf<KinoCollection?>(null) }
    var selectedCollectionIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var deleteSelectedConfirm by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedCollectionIds.isNotEmpty()) { selectedCollectionIds = emptySet() }
    val openCollection = collections.firstOrNull { it.id == openCollectionId }

    Box(modifier = modifier.fillMaxSize()) {
        if (openCollection != null) {
            BackHandler { openCollectionId = null }
            KinoCollectionDetail(
                repository = repository,
                collection = openCollection,
                onBack = { openCollectionId = null },
                onVideoClick = onVideoClick,
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                if (selectedCollectionIds.isEmpty()) {
                    Text(
                        text = "Collections",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp),
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${selectedCollectionIds.size} selected", color = Color.White, modifier = Modifier.weight(1f))
                        TextButton(onClick = { selectedCollectionIds = collections.map { it.id }.toSet() }) { Text("All") }
                        TextButton(
                            enabled = selectedCollectionIds.size == 1,
                            onClick = {
                                renameTarget = collections.firstOrNull { it.id in selectedCollectionIds }
                                selectedCollectionIds = emptySet()
                            },
                        ) { Text("Rename") }
                        TextButton(onClick = {
                            scope.launch {
                                val chosen = collections.filter { it.id in selectedCollectionIds }
                                val exportText = buildString {
                                    chosen.forEach { collection ->
                                        appendLine(collection.name)
                                        val entries = repository.collectionItems(collection.id).first()
                                        entries.forEach { appendLine(it.path) }
                                        appendLine()
                                    }
                                }
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Kino collections")
                                    putExtra(Intent.EXTRA_TEXT, exportText)
                                }
                                context.startActivity(Intent.createChooser(send, "Export collections"))
                            }
                        }) { Text("Export") }
                        TextButton(onClick = { deleteSelectedConfirm = true }) { Text("Delete") }
                        TextButton(onClick = { selectedCollectionIds = emptySet() }) { Text("Close") }
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (selectedCollectionIds.isEmpty()) {
                        item(key = "__create__") {
                            KinoCreateCollectionTile(onClick = { showCreateDialog = true })
                        }
                    }
                    items(collections, key = { it.id }) { collection ->
                        KinoCollectionTile(
                            collection = collection,
                            selected = collection.id in selectedCollectionIds,
                            onClick = {
                                if (selectedCollectionIds.isNotEmpty()) {
                                    selectedCollectionIds = if (collection.id in selectedCollectionIds) selectedCollectionIds - collection.id else selectedCollectionIds + collection.id
                                } else openCollectionId = collection.id
                            },
                            onLongClick = { selectedCollectionIds = selectedCollectionIds + collection.id },
                            onRename = { renameTarget = collection },
                            onDelete = { deleteTarget = collection },
                            onExport = {
                                scope.launch {
                                    val items = repository.collectionItems(collection.id).first()
                                    val text = buildString {
                                        appendLine(collection.name)
                                        appendLine("${items.size} videos")
                                        appendLine()
                                        items.forEach { item ->
                                            appendLine(item.path.substringAfterLast('/'))
                                            appendLine(item.path)
                                            appendLine()
                                        }
                                    }
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, collection.name)
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(send, "Export collection")
                                    )
                                }
                            },
                        )
                    }
                }
                if (collections.isEmpty()) {
                    Text(
                        text = "No collections yet. Create one, then save shorts into it.",
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }

    if (deleteSelectedConfirm) {
        KinoConfirmDialog(
            title = "Delete selected collections?",
            message = "${selectedCollectionIds.size} collections will be deleted. The videos themselves stay on your device.",
            confirmLabel = "Delete",
            onDismiss = { deleteSelectedConfirm = false },
            onConfirm = {
                deleteSelectedConfirm = false
                val ids = selectedCollectionIds
                selectedCollectionIds = emptySet()
                scope.launch { ids.forEach { repository.deleteCollection(it) } }
            },
        )
    }

    if (showCreateDialog) {
        KinoNameDialog(
            title = "New collection",
            confirmLabel = "Create",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                showCreateDialog = false
                scope.launch { repository.createCollection(name) }
            },
        )
    }
    renameTarget?.let { target ->
        KinoNameDialog(
            title = "Rename collection",
            confirmLabel = "Rename",
            initialName = target.name,
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                renameTarget = null
                scope.launch { repository.renameCollection(target.id, name) }
            },
        )
    }
    deleteTarget?.let { target ->
        KinoConfirmDialog(
            title = "Delete collection?",
            message = "\"${target.name}\" will be deleted. The videos themselves stay on your device.",
            confirmLabel = "Delete",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                deleteTarget = null
                if (openCollectionId == target.id) openCollectionId = null
                scope.launch { repository.deleteCollection(target.id) }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KinoCollectionTile(
    collection: KinoCollection,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onExport: () -> Unit,
) {
    var menuExpanded by remember(collection.id) { mutableStateOf(false) }
    Column {
        Box {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(10.dp))
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = onLongClick,
                    )
                    .semantics {
                        contentDescription =
                            "Collection ${collection.name}, ${collection.itemCount} videos"
                    },
            ) {
                val cover = collection.coverPath
                if (cover != null) {
                    KinoVideoThumbnail(path = cover, modifier = Modifier.fillMaxSize())
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        RexIcon(
                            icon = MaterialSymbolIcon("folder"),
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            tint = Color.White.copy(alpha = 0.4f),
                        )
                    }
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.TopEnd,
                ) {
                    Text("✓", color = Color.White, modifier = Modifier.padding(8.dp))
                }
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Rename") },
                    onClick = {
                        menuExpanded = false
                        onRename()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Export") },
                    onClick = {
                        menuExpanded = false
                        onExport()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Delete") },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    },
                )
            }
        }
        Text(
            text = collection.name,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = if (collection.itemCount == 1) "1 video" else "${collection.itemCount} videos",
            color = Color.White.copy(alpha = 0.6f),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KinoCreateCollectionTile(onClick: () -> Unit) {
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                .combinedClickable(onClick = onClick)
                .semantics { contentDescription = "Create new collection" },
            contentAlignment = Alignment.Center,
        ) {
            RexIcon(
                icon = MaterialSymbolIcon("add"),
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            text = "New collection",
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = "Create",
            color = Color.White.copy(alpha = 0.6f),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun KinoCollectionDetail(
    repository: KinoShortsRepository,
    collection: KinoCollection,
    onBack: () -> Unit,
    onVideoClick: (String, List<String>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val items by remember(collection.id) { repository.collectionItems(collection.id) }
        .collectAsState(initial = emptyList())
    var removeTarget by remember { mutableStateOf<String?>(null) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    BackHandler(enabled = selectedPaths.isNotEmpty()) { selectedPaths = emptySet() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 16.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to collections",
                    tint = Color.White,
                )
            }
            if (selectedPaths.isNotEmpty()) {
                Text("${selectedPaths.size} selected", color = Color.White, modifier = Modifier.weight(1f))
            } else Column {
                Text(
                    text = collection.name,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (collection.itemCount == 1) {
                        "1 video"
                    } else {
                        "${collection.itemCount} videos"
                    },
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (items.isEmpty()) {
            KinoEmptyState(
                title = "Nothing here yet",
                subtitle = "Save a short into this collection and it will show up here.",
            )
        } else {
            val paths = items.map { it.path }
            Column(modifier = Modifier.fillMaxSize()) {
                if (selectedPaths.isNotEmpty()) {
                    KinoFileSelectionActions(
                        selectedPaths = selectedPaths,
                        allPaths = paths,
                        repository = repository,
                        onSelectionChange = { selectedPaths = it },
                        onRefresh = { },
                    )
                    TextButton(
                        onClick = {
                            scope.launch {
                                selectedPaths.forEach { repository.removeFromCollection(collection.id, it) }
                                selectedPaths = emptySet()
                            }
                        },
                    ) { Text("Remove from collection") }
                }
                KinoVideoGrid(
                    paths = paths,
                    onVideoClick = { path ->
                        if (selectedPaths.isNotEmpty()) selectedPaths =
                            if (path in selectedPaths) selectedPaths - path else selectedPaths + path
                        else onVideoClick(path, paths)
                    },
                    onVideoLongClick = { path -> selectedPaths = selectedPaths + path },
                    selectedPaths = selectedPaths,
                )
            }
        }
    }

    removeTarget?.let { path ->
        KinoConfirmDialog(
            title = "Remove from collection?",
            message = "\"${kinoDisplayName(path)}\" will be removed from \"${collection.name}\".",
            confirmLabel = "Remove",
            onDismiss = { removeTarget = null },
            onConfirm = {
                removeTarget = null
                scope.launch { repository.removeFromCollection(collection.id, path) }
            },
        )
    }
}
