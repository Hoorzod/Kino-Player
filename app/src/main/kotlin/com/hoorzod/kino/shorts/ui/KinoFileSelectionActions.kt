package com.hoorzod.kino.shorts.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hoorzod.kino.shorts.data.KinoShortsRepository
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shared file-operation toolbar for every Shorts video selection surface. */
@Composable
internal fun KinoFileSelectionActions(
    selectedPaths: Set<String>,
    allPaths: List<String>,
    repository: KinoShortsRepository,
    onSelectionChange: (Set<String>) -> Unit,
    onRefresh: () -> Unit,
) {
    if (selectedPaths.isEmpty()) return
    val scope = rememberCoroutineScope()
    var deleteConfirm by remember { mutableStateOf(false) }
    var renameDialog by remember { mutableStateOf(false) }
    var renameValue by remember(selectedPaths) {
        mutableStateOf(selectedPaths.singleOrNull()?.let { File(it).nameWithoutExtension }.orEmpty())
    }
    var destinationDialog by remember { mutableStateOf(false) }
    var moveAfterCopy by remember { mutableStateOf(false) }
    var currentDirectory by remember(selectedPaths) {
        mutableStateOf(selectedPaths.firstOrNull()?.let { File(it).parentFile } ?: File("/storage/emulated/0"))
    }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("${selectedPaths.size} selected", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        TextButton(onClick = { onSelectionChange(allPaths.toSet()) }) { Text("All") }
        TextButton(onClick = { renameDialog = true }, enabled = selectedPaths.size == 1) { Text("Rename") }
        TextButton(onClick = { moveAfterCopy = false; destinationDialog = true }) { Text("Copy") }
        TextButton(onClick = { moveAfterCopy = true; destinationDialog = true }) { Text("Move") }
        TextButton(onClick = { deleteConfirm = true }) { Text("Delete") }
        TextButton(onClick = { onSelectionChange(emptySet()) }) { Text("Close") }
    }

    if (renameDialog) {
        AlertDialog(
            onDismissRequest = { renameDialog = false },
            title = { Text("Rename video") },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    singleLine = true,
                    label = { Text("File name") },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val oldPath = selectedPaths.singleOrNull()
                    if (oldPath != null && renameValue.isNotBlank()) {
                        scope.launch {
                            val newPath = withContext(Dispatchers.IO) {
                                val source = File(oldPath)
                                val extension = source.extension.takeIf { it.isNotBlank() }?.let { ".$it" }.orEmpty()
                                val target = File(source.parentFile, renameValue.trim().removeSuffix(extension) + extension)
                                if (target.exists() || !source.renameTo(target)) null else target.absolutePath
                            }
                            if (newPath != null) {
                                repository.updateVideoPath(oldPath, newPath)
                                onSelectionChange(emptySet())
                                onRefresh()
                            } else statusMessage = "Rename failed. The destination may already exist or access may be denied."
                            renameDialog = false
                        }
                    }
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameDialog = false }) { Text("Cancel") } },
        )
    }

    if (deleteConfirm) {
        AlertDialog(
            onDismissRequest = { deleteConfirm = false },
            title = { Text("Delete selected videos?") },
            text = { Text("${selectedPaths.size} files will be deleted from device storage.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteConfirm = false
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            selectedPaths.toList().map { path ->
                                path to runCatching { File(path).delete() }.getOrDefault(false)
                            }
                        }
                        result.filter { it.second }.forEach { repository.removeVideoPath(it.first) }
                        val failed = result.count { !it.second }
                        onSelectionChange(emptySet())
                        onRefresh()
                        if (failed > 0) statusMessage = "$failed file(s) could not be deleted."
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteConfirm = false }) { Text("Cancel") } },
        )
    }

    if (destinationDialog) {
        val directory = currentDirectory
        val folders = remember(directory) {
            runCatching { directory?.listFiles()?.filter { it.isDirectory && it.canRead() }?.sortedBy { it.name.lowercase() }.orEmpty() }
                .getOrDefault(emptyList())
        }
        BackHandler { if (directory?.parentFile != null) currentDirectory = directory.parentFile else destinationDialog = false }
        AlertDialog(
            onDismissRequest = { destinationDialog = false },
            title = { Text(if (moveAfterCopy) "Move to folder" else "Copy to folder") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                ) {
                    Text(directory?.absolutePath ?: "No folder", style = MaterialTheme.typography.bodySmall)
                    TextButton(
                        onClick = { directory?.parentFile?.let { currentDirectory = it } },
                        enabled = directory?.parentFile != null,
                    ) { Text("Up") }
                    folders.forEach { folder ->
                        Text(
                            text = "›  ${folder.name}",
                            modifier = Modifier.fillMaxWidth().clickable { currentDirectory = folder }.padding(10.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = directory != null && directory.isDirectory,
                    onClick = {
                        val targetDirectory = directory ?: return@TextButton
                        destinationDialog = false
                        scope.launch {
                            val failed = withContext(Dispatchers.IO) {
                                var failureCount = 0
                                for (sourcePath in selectedPaths) {
                                    val source = File(sourcePath)
                                    val target = File(targetDirectory, source.name)
                                    if (!source.exists() || target.exists()) {
                                        failureCount++
                                        continue
                                    }
                                    val copied = runCatching {
                                        source.copyTo(target, overwrite = false).setLastModified(source.lastModified())
                                    }.isSuccess
                                    if (!copied) {
                                        failureCount++
                                        continue
                                    }
                                    if (moveAfterCopy) {
                                        if (runCatching { source.delete() }.getOrDefault(false)) {
                                            repository.updateVideoPath(source.absolutePath, target.absolutePath)
                                        } else {
                                            runCatching { target.delete() }
                                            failureCount++
                                        }
                                    }
                                }
                                failureCount
                            }
                            onSelectionChange(emptySet())
                            onRefresh()
                            if (failed > 0) statusMessage = "$failed file(s) could not be processed."
                        }
                    },
                ) { Text(if (moveAfterCopy) "Move here" else "Copy here") }
            },
            dismissButton = { TextButton(onClick = { destinationDialog = false }) { Text("Cancel") } },
        )
    }

    statusMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { statusMessage = null },
            title = { Text("File operation") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { statusMessage = null }) { Text("OK") } },
        )
    }
}
