package xyz.mpv.rex.ui.browser.shorts

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hoorzod.kino.shorts.data.KinoCollection
import com.hoorzod.kino.shorts.data.KinoShortsRepository
import com.hoorzod.kino.shorts.ui.KinoNameDialog
import com.hoorzod.kino.shorts.ui.KinoVideoThumbnail
import kotlinx.coroutines.launch
import xyz.mpv.rex.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KinoSaveToCollectionSheet(
    repository: KinoShortsRepository,
    collections: List<KinoCollection>,
    videoPath: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showCreateDialog = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.kino_shorts_save_to_collection),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 14.dp),
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "kino_new_collection") {
                    Column {
                        Box(
                            modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                .clickable { showCreateDialog.value = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("+", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineLarge)
                        }
                        Text(
                            text = androidx.compose.ui.res.stringResource(R.string.kino_shorts_new_collection),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 5.dp),
                        )
                    }
                }
                items(collections, key = { it.id }) { collection ->
                    Column(
                        modifier = Modifier.clickable {
                            scope.launch {
                                val added = runCatching {
                                    repository.addToCollection(collection.id, videoPath)
                                }.getOrDefault(false)
                                Toast.makeText(
                                    context,
                                    context.getString(if (added) R.string.kino_shorts_saved else R.string.kino_shorts_already_saved),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                onDismiss()
                            }
                        },
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                        ) {
                            collection.coverPath?.let { KinoVideoThumbnail(it, Modifier.fillMaxWidth().aspectRatio(3f / 4f)) }
                        }
                        Text(
                            text = collection.name,
                            color = Color.White,
                            maxLines = 1,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 5.dp),
                        )
                        Text(
                            text = collection.itemCount.toString(),
                            color = Color.White.copy(alpha = 0.6f),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog.value) {
        KinoNameDialog(
            title = androidx.compose.ui.res.stringResource(R.string.kino_shorts_new_collection),
            confirmLabel = androidx.compose.ui.res.stringResource(R.string.kino_shorts_create),
            onDismiss = { showCreateDialog.value = false },
            onConfirm = { name ->
                showCreateDialog.value = false
                scope.launch {
                    val id = repository.createCollection(name)
                    val added = runCatching { repository.addToCollection(id, videoPath) }.getOrDefault(false)
                    Toast.makeText(
                        context,
                        context.getString(if (added) R.string.kino_shorts_saved else R.string.kino_shorts_already_saved),
                        Toast.LENGTH_SHORT,
                    ).show()
                    onDismiss()
                }
            },
        )
    }
}
