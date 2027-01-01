package com.hoorzod.kino.shorts.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import org.koin.compose.koinInject
import xyz.mpv.rex.domain.media.model.Video
import xyz.mpv.rex.domain.thumbnail.ThumbnailRepository

// TODO(kino): hardcoded English UI strings for now to avoid strings.xml
// conflicts with upstream/sibling work; move to resources in Phase 4 polish.

/** Display name for a video path (file name without extension). */
internal fun kinoDisplayName(path: String): String =
    File(path).nameWithoutExtension.ifBlank { File(path).name.ifBlank { path } }

/**
 * Minimal [Video] for a bare path, enough for [ThumbnailRepository] lookups
 * (same dummy-Video pattern as upstream M3UVideoCard). Size/mtime are filled
 * from the file when it exists so the thumbnail cache key matches the one
 * the rest of the app computes for the same file as closely as possible.
 */
internal fun kinoVideoFromPath(path: String): Video {
    val file = File(path)
    val exists = runCatching { file.exists() }.getOrDefault(false)
    return Video(
        id = path.hashCode().toLong(),
        title = kinoDisplayName(path),
        displayName = file.name.ifBlank { path },
        path = path,
        uri = Uri.fromFile(file),
        duration = 0L,
        durationFormatted = "",
        size = if (exists) runCatching { file.length() }.getOrDefault(0L) else 0L,
        sizeFormatted = "",
        dateModified = if (exists) runCatching { file.lastModified() }.getOrDefault(0L) else 0L,
        dateAdded = 0L,
        mimeType = "video/*",
        bucketId = "",
        bucketDisplayName = "",
        width = 0,
        height = 0,
        fps = 0f,
        resolution = "",
    )
}

/**
 * Video thumbnail via the existing [ThumbnailRepository] (no Coil in this
 * app). Memory cache is checked synchronously first; generation/disk load
 * happens inside the repository on IO. Falls back to a dark placeholder
 * with a play glyph while loading or when extraction fails.
 */
@Composable
internal fun KinoVideoThumbnail(
    path: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val thumbnailRepository = koinInject<ThumbnailRepository>()
    val video = remember(path) { kinoVideoFromPath(path) }
    var bitmap by remember(path) {
        mutableStateOf<Bitmap?>(
            thumbnailRepository.getThumbnailFromMemory(video, THUMB_WIDTH_PX, THUMB_HEIGHT_PX)
        )
    }
    LaunchedEffect(path) {
        if (bitmap == null) {
            bitmap = thumbnailRepository.getThumbnail(video, THUMB_WIDTH_PX, THUMB_HEIGHT_PX)
        }
    }

    Box(
        modifier = modifier
            .background(Color(0xFF1A1A1A))
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.35f),
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

private const val THUMB_WIDTH_PX = 360
private const val THUMB_HEIGHT_PX = 480

/**
 * One portrait (3:4) video tile: thumbnail, filename scrim at the bottom,
 * optional duration label. Long-press is opt-in (collection detail remove).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun KinoVideoTile(
    path: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    durationLabel: String? = null,
    watchedNow: Boolean = false,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .aspectRatio(3f / 4f)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .semantics { contentDescription = kinoDisplayName(path) },
    ) {
        KinoVideoThumbnail(path = path, modifier = Modifier.fillMaxSize())
        if (selected) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)),
                contentAlignment = Alignment.TopEnd,
            ) {
                Text("✓", color = Color.White, fontSize = 20.sp, modifier = Modifier.padding(7.dp))
            }
        }
        if (watchedNow) {
            // Dark transparent wash + label marking the last played video.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Watched Now",
                    color = Color.White,
                    fontSize = 13.sp,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))
                    )
                )
                .padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            Column {
                Text(
                    text = kinoDisplayName(path),
                    color = Color.White,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!durationLabel.isNullOrBlank()) {
                    Text(
                        text = durationLabel,
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 10.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Plain 3-column grid of video paths (Profile liked/disliked, collection detail). */
@Composable
internal fun KinoVideoGrid(
    paths: List<String>,
    onVideoClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onVideoLongClick: ((String) -> Unit)? = null,
    selectedPaths: Set<String> = emptySet(),
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(paths, key = { it }) { path ->
            KinoVideoTile(
                path = path,
                selected = path in selectedPaths,
                onClick = { onVideoClick(path) },
                onLongClick = onVideoLongClick?.let { handler -> { handler(path) } },
            )
        }
    }
}

@Composable
internal fun KinoEmptyState(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = title,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
internal fun KinoLoadingState(
    label: String = "Loading…",
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.7f),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

/** Single-field name dialog used for create/rename collection. */
@Composable
internal fun KinoNameDialog(
    title: String,
    confirmLabel: String,
    initialName: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim()) },
                enabled = name.isNotBlank(),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
internal fun KinoConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
