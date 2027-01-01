package com.hoorzod.kino.shorts.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import xyz.mpv.rex.database.dao.ShortsMediaDao
import xyz.mpv.rex.database.repository.VideoMetadataCacheRepository
import xyz.mpv.rex.domain.media.model.MediaFolder
import xyz.mpv.rex.domain.media.model.Video
import xyz.mpv.rex.preferences.BrowserPreferences
import xyz.mpv.rex.utils.media.ShortsDiscoveryOps
import xyz.mpv.rex.utils.storage.VideoScanUtils
import xyz.mpv.rex.utils.storage.CoreMediaScanner

/**
 * State for the Shorts Home landing (folder picker + video grid).
 *
 * Reuses the exact discovery pipeline the player feed uses
 * ([ShortsDiscoveryOps.discoverShortsProgressively]) so the grid and the
 * feed always agree on which videos are shorts and which source folders
 * are included ([BrowserPreferences.shortsSourceFolders], empty = all).
 * All scanning happens off the main thread inside those upstream calls.
 */
class KinoShortsViewModel(application: Application) :
    AndroidViewModel(application), KoinComponent {

    private val browserPreferences: BrowserPreferences by inject()
    private val shortsMediaDao: ShortsMediaDao by inject()
    private val metadataCache: VideoMetadataCacheRepository by inject()

    private val _folders = MutableStateFlow<List<MediaFolder>>(emptyList())
    val folders: StateFlow<List<MediaFolder>> = _folders.asStateFlow()

    private val _currentFolder = MutableStateFlow<MediaFolder?>(null)
    val currentFolder: StateFlow<MediaFolder?> = _currentFolder.asStateFlow()

    private val _folderVideos = MutableStateFlow<List<Video>>(emptyList())
    val folderVideos: StateFlow<List<Video>> = _folderVideos.asStateFlow()

    private val _isFolderLoading = MutableStateFlow(false)
    val isFolderLoading: StateFlow<Boolean> = _isFolderLoading.asStateFlow()

    private val uiPrefs = application.getSharedPreferences("kino_shorts_view", android.content.Context.MODE_PRIVATE)
    private val _sortMode = MutableStateFlow(uiPrefs.getString("sort_mode", "date_desc") ?: "date_desc")
    val sortMode: StateFlow<String> = _sortMode.asStateFlow()
    private val _gridColumns = MutableStateFlow(uiPrefs.getInt("grid_columns", 3).coerceIn(1, 5))
    val gridColumns: StateFlow<Int> = _gridColumns.asStateFlow()

    fun setSortMode(mode: String) {
        if (mode !in setOf("name_asc", "name_desc", "date_asc", "date_desc", "size_asc", "size_desc", "duration_asc", "duration_desc")) return
        _sortMode.value = mode
        uiPrefs.edit().putString("sort_mode", mode).apply()
    }

    fun setGridColumns(columns: Int) {
        val value = columns.coerceIn(1, 5)
        _gridColumns.value = value
        uiPrefs.edit().putInt("grid_columns", value).apply()
    }

    fun sortVideosForDisplay(source: List<Video>): List<Video> {
        val descending = _sortMode.value.endsWith("_desc")
        val comparator = when (_sortMode.value.substringBeforeLast("_")) {
            "name" -> compareBy<Video> { it.displayName.lowercase() }
            "size" -> compareBy<Video> { java.io.File(it.path).length() }
            "duration" -> compareBy<Video> { it.duration }
            else -> compareBy<Video> { it.dateModified }
        }
        return if (descending) source.sortedWith(comparator.reversed()) else source.sortedWith(comparator)
    }

    private val _videos = MutableStateFlow<List<Video>>(emptyList())
    val videos: StateFlow<List<Video>> = _videos.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    /** Persisted source-folder selection; empty set means "all folders". */
    val selectedFolders: StateFlow<Set<String>> =
        browserPreferences.shortsSourceFolders.stateIn(viewModelScope)
    val lastWatchedPath: StateFlow<String> =
        browserPreferences.lastWatchedShortPath.stateIn(viewModelScope)

    private var loadJob: Job? = null
    private var foldersJob: Job? = null

    init {
        loadFolders()
        // changes() emits the current value on start, so this also performs
        // the initial video load; every later toggle reloads the grid.
        viewModelScope.launch {
            browserPreferences.shortsSourceFolders.changes()
                .distinctUntilChanged()
                .collect { loadVideos() }
        }
    }

    fun refresh() {
        loadFolders()
        loadVideos()
        _currentFolder.value?.let { openFolder(it) }
    }

    private fun loadFolders() {
        foldersJob?.cancel()
        foldersJob = viewModelScope.launch {
            _folders.value = withContext(Dispatchers.IO) {
                runCatching { CoreMediaScanner.getFlatMediaFolders(getApplication()) }.getOrDefault(emptyList())
            }
        }
    }

    private fun loadVideos() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _isLoading.value = true
            val found = LinkedHashMap<String, Video>()
            _videos.value = emptyList()
            try {
                ShortsDiscoveryOps.discoverShortsProgressively(
                    context = getApplication(),
                    shortsMediaDao = shortsMediaDao,
                    metadataCache = metadataCache,
                    browserPreferences = browserPreferences,
                ).collect { video ->
                    if (found.put(video.path, video) == null) {
                        // Newest first, like a media grid; re-sorted as the
                        // progressive passes stream more results in.
                        _videos.value = found.values.sortedByDescending { it.dateModified }
                    }
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun openFolder(folder: MediaFolder) {
        _currentFolder.value = folder
        viewModelScope.launch {
            _isFolderLoading.value = true
            _folderVideos.value = withContext(Dispatchers.IO) {
                runCatching { VideoScanUtils.getVideosInFolder(getApplication(), folder.path).filterNot { it.isAudio } }
                    .getOrDefault(emptyList())
            }
            _isFolderLoading.value = false
        }
    }

    fun closeFolder() {
        _currentFolder.value = null
        _folderVideos.value = emptyList()
    }

    /** True when [folder] currently feeds Shorts (empty selection = all). */
    fun isFolderIncluded(folder: MediaFolder, selected: Set<String>): Boolean =
        selected.isEmpty() || folder.path in selected

    /**
     * Toggle one folder's inclusion, persisted to
     * [BrowserPreferences.shortsSourceFolders]. The pref's "empty = all"
     * semantics mean there is no "no folders" state: deselecting the last
     * selected folder (or selecting every folder) collapses back to empty.
     */
    fun toggleFolder(folder: MediaFolder) {
        val allPaths = _folders.value.map { it.path }.toSet()
        val current = browserPreferences.shortsSourceFolders.get()
        val effective = if (current.isEmpty()) allPaths else current
        val next = if (folder.path in effective) {
            effective - folder.path
        } else {
            effective + folder.path
        }
        browserPreferences.shortsSourceFolders.set(
            when {
                next.isEmpty() -> emptySet()
                allPaths.isNotEmpty() && next.containsAll(allPaths) -> emptySet()
                else -> next
            }
        )
    }

    /** Reset to "all folders" (empty selection). */
    fun selectAllFolders() {
        browserPreferences.shortsSourceFolders.set(emptySet())
    }

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    KinoShortsViewModel(application) as T
            }
    }
}
