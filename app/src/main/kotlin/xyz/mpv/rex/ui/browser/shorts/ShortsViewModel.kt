package xyz.mpv.rex.ui.browser.shorts

import android.app.Application
import android.graphics.Bitmap
import com.hoorzod.kino.shorts.ui.kinoVideoFromPath
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import xyz.mpv.rex.database.dao.ShortsMediaDao
import xyz.mpv.rex.database.entities.ShortsMediaEntity
import xyz.mpv.rex.database.repository.VideoMetadataCacheRepository
import xyz.mpv.rex.domain.media.model.Video
import xyz.mpv.rex.domain.thumbnail.ThumbnailRepository
import xyz.mpv.rex.preferences.BrowserPreferences
import xyz.mpv.rex.utils.media.MediaFormatter
import xyz.mpv.rex.utils.media.ShortsDiscoveryOps
import `is`.xyz.mpv.MPVLib
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class ShortsViewModel(
    application: Application
) : AndroidViewModel(application), KoinComponent {

    private val shortsMediaDao: ShortsMediaDao by inject()
    private val browserPreferences: BrowserPreferences by inject()
    private val metadataCache: VideoMetadataCacheRepository by inject()
    private val thumbnailRepository: ThumbnailRepository by inject()

    private val _shorts = MutableStateFlow<List<Video>>(emptyList())
    val shorts: StateFlow<List<Video>> = _shorts.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _totalShortsCount = MutableStateFlow(0)
    val totalShortsCount: StateFlow<Int> = _totalShortsCount.asStateFlow()

    val lovedPaths: StateFlow<Set<String>> = shortsMediaDao.observeAllShortsMedia()
        .map { list -> list.filter { it.isLoved }.map { it.path }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val blockedPaths: StateFlow<Set<String>> = shortsMediaDao.observeAllShortsMedia()
        .map { list -> list.filter { it.isBlocked }.map { it.path }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val autoSwipe: StateFlow<Boolean> = browserPreferences.autoSwipeShorts.changes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), browserPreferences.autoSwipeShorts.get())

    private val _currentSpeed = MutableStateFlow(1.0)
    val currentSpeed: StateFlow<Double> = _currentSpeed.asStateFlow()

    private var currentLoadedBlockedOnly: Boolean? = null
    private var currentRestrictedPaths: Set<String>? = null
    private var loadJob: Job? = null

    fun loadShorts(
        initialVideoPath: String? = null,
        blockedOnly: Boolean = false,
        forceRefresh: Boolean = false,
        restrictedPaths: List<String>? = null,
    ) {
        val restrictedSet = restrictedPaths?.toSet()
        val sameFeed = currentLoadedBlockedOnly == blockedOnly && currentRestrictedPaths == restrictedSet
        if (!forceRefresh && sameFeed && _shorts.value.isNotEmpty()) {
            if (initialVideoPath == null) return
            if (discoveryComplete && !blockedOnly && restrictedSet == null) {
                val pinned = _shorts.value.firstOrNull { it.path == initialVideoPath }
                    ?: runCatching {
                        val file = java.io.File(initialVideoPath)
                        if (file.isFile) kinoVideoFromPath(initialVideoPath) else null
                    }.getOrNull()
                if (pinned != null) {
                    _shorts.value = listOf(pinned) + _shorts.value.filterNot { it.path == initialVideoPath }
                    _totalShortsCount.value = _shorts.value.size
                }
                return
            }
        }

        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _isLoading.value = true
            currentLoadedBlockedOnly = blockedOnly
            currentRestrictedPaths = restrictedSet
            val startVideo = if (!blockedOnly && restrictedSet == null && initialVideoPath != null) {
                runCatching {
                    val file = java.io.File(initialVideoPath)
                    if (file.isFile) kinoVideoFromPath(initialVideoPath) else null
                }.getOrNull()
            } else null
            pendingInitialVideo = startVideo
            _shorts.value = startVideo?.let { listOf(it) } ?: emptyList()
            _totalShortsCount.value = _shorts.value.size
            _isLoading.value = startVideo == null
            discoveryComplete = false

            if (forceRefresh) {
                browserPreferences.lastWatchedShortPath.set("")
            }

            try {
                val received = mutableListOf<Video>()

                if (blockedOnly) {
                    val blockedShorts = loadBlockedShorts()
                    _totalShortsCount.value = blockedShorts.size
                    _shorts.value = blockedShorts
                    return@launch
                }

                if (restrictedSet != null) {
                    val restrictedVideos = loadRestrictedShorts(restrictedSet)
                    val ordered = if (initialVideoPath != null) {
                        val initial = restrictedVideos.firstOrNull { it.path == initialVideoPath }
                        if (initial != null) listOf(initial) + restrictedVideos.filterNot { it.path == initialVideoPath }
                        else restrictedVideos
                    } else {
                        restrictedVideos
                    }
                    _shorts.value = ordered
                    _totalShortsCount.value = ordered.size
                    return@launch
                }

                ShortsDiscoveryOps.discoverShortsProgressively(
                    getApplication(),
                    shortsMediaDao,
                    metadataCache,
                    browserPreferences,
                ).collect { video ->
                    // The first item must be able to render before discovery finishes,
                    // otherwise the spinner from #450 comes straight back.
                    if (received.isEmpty()) {
                        _isLoading.value = false
                    }

                    // The tapped video is already visible at page 0. Replace its
                    // lightweight seed with discovered metadata, and never add it twice.
                    if (initialVideoPath != null && video.path == initialVideoPath) {
                        pendingInitialVideo = video
                        _shorts.value = withInitialFirst(received)
                        _totalShortsCount.value = received.size + 1
                        return@collect
                    }
                    if (received.none { it.path == video.path }) received.add(video)
                    _shorts.value = withInitialFirst(received)
                    _totalShortsCount.value = received.size + if (pendingInitialVideo != null) 1 else 0
                }

                // Discovery done: pin the requested video to the front, then interleave
                // loved items through the remaining feed.
                val initial = pendingInitialVideo
                pendingInitialVideo = null
                val ordered = if (initial != null) {
                    listOf(initial) + interleave(received.filter { it.path != initial.path })
                } else {
                    interleave(received)
                }
                _shorts.value = ordered
                _totalShortsCount.value = ordered.size
                discoveryComplete = true
            } finally {
                _isLoading.value = false
            }
        }
    }

    private var pendingInitialVideo: Video? = null
    private var discoveryComplete: Boolean = false

    /**
     * Keeps the requested start video in front while more discoveries land, so the
     * pager does not jump once discovery finishes.
     */
    private fun withInitialFirst(received: List<Video>): List<Video> {
        val pending = pendingInitialVideo ?: return received
        return listOf(pending) + received
    }

    /** Applies the loved/other elastic ordering once the feed is complete. */
    private fun interleave(videos: List<Video>): List<Video> {
        val loved = videos.filter { lovedPaths.value.contains(it.path) }.shuffled().toMutableList()
        val others = videos.filter { !lovedPaths.value.contains(it.path) }.shuffled().toMutableList()
        return buildElasticFeed(loved, others)
    }

    /**
     * Builds a feed from an explicit set of paths. This bypasses the selected
     * source-folder filter so Liked, Disliked and Collection grids always
     * play exactly the set the user opened.
     */
    private suspend fun loadRestrictedShorts(paths: Set<String>): List<Video> {
        val videos = paths.mapNotNull { path ->
            val file = java.io.File(path)
            if (file.isFile) runCatching { kinoVideoFromPath(path) }.getOrNull() else null
        }
        val fileTriples = videos.map { video ->
            Triple(java.io.File(video.path), video.uri, video.displayName)
        }
        val metadataMap = metadataCache.getOrExtractMetadataBatch(fileTriples)
        return videos.map { video ->
            val metadata = metadataMap[video.path]
            if (metadata != null) {
                video.copy(
                    duration = metadata.durationMs,
                    durationFormatted = MediaFormatter.formatDuration(metadata.durationMs),
                    width = metadata.width,
                    height = metadata.height,
                    fps = metadata.fps,
                    resolution = MediaFormatter.formatResolutionWithFps(metadata.width, metadata.height, metadata.fps),
                    hasEmbeddedSubtitles = metadata.hasEmbeddedSubtitles,
                    subtitleCodec = metadata.subtitleCodec,
                )
            } else {
                video
            }
        }
    }

    /** Blocked-only feed; inherently a full scan, so it stays a single pass. */
    private suspend fun loadBlockedShorts(): List<Video> {
        val blockedInDb = shortsMediaDao.getAllShortsMedia().filter { it.isBlocked }
        val configuredFoldersSet = browserPreferences.shortsSourceFolders.get()
        val flatFolders = xyz.mpv.rex.utils.storage.CoreMediaScanner.getFlatMediaFolders(getApplication())
        val filteredFolders = if (configuredFoldersSet.isNotEmpty()) {
            flatFolders.filter { it.path in configuredFoldersSet }
        } else {
            flatFolders
        }
        val allVideos = filteredFolders.flatMap { folder ->
            xyz.mpv.rex.utils.storage.VideoScanUtils.getVideosInFolder(getApplication(), folder.path)
        }.filter { !it.isAudio }

        val blockedPathsSet = blockedInDb.map { it.path }.toSet()
        val blockedVideos = allVideos.filter { it.path in blockedPathsSet }

        val fileTriples = blockedVideos.mapNotNull { video ->
            val file = java.io.File(video.path)
            if (file.exists()) Triple(file, video.uri, video.displayName) else null
        }
        val metadataMap = metadataCache.getOrExtractMetadataBatch(fileTriples)
        return blockedVideos.map { video ->
            val metadata = metadataMap[video.path]
            if (metadata != null) {
                video.copy(
                    duration = metadata.durationMs,
                    durationFormatted = MediaFormatter.formatDuration(metadata.durationMs),
                    width = metadata.width,
                    height = metadata.height,
                    fps = metadata.fps,
                    resolution = MediaFormatter.formatResolutionWithFps(metadata.width, metadata.height, metadata.fps),
                    hasEmbeddedSubtitles = metadata.hasEmbeddedSubtitles,
                    subtitleCodec = metadata.subtitleCodec
                )
            } else {
                video
            }
        }
    }

    fun getInitialPageIndex(initialVideoPath: String? = null): Int {
        val currentShorts = _shorts.value
        if (currentShorts.isEmpty()) return 0
        if (initialVideoPath != null) {
            val idx = currentShorts.indexOfFirst { it.path == initialVideoPath }
            if (idx != -1) return idx
        }
        val lastWatchedPath = browserPreferences.lastWatchedShortPath.get()
        if (lastWatchedPath.isNotBlank()) {
            val idx = currentShorts.indexOfFirst { it.path == lastWatchedPath }
            if (idx != -1) return idx
        }
        return 0
    }

    private fun buildElasticFeed(
        loved: MutableList<Video>,
        others: MutableList<Video>,
        targetOthersPerLoved: Int = 2
    ): List<Video> {
        if (loved.isEmpty()) return others.shuffled()
        if (others.isEmpty()) return loved.shuffled()

        val interleaved = mutableListOf<Video>()
        
        // Calculate dynamic ratio based on pool sizes
        val effectiveRatio = if (others.size >= loved.size * targetOthersPerLoved) {
            targetOthersPerLoved
        } else {
            // Gracefully degrade to 1:1 if we don't have enough "others"
            maxOf(1, others.size / loved.size)
        }

        while (loved.isNotEmpty() || others.isNotEmpty()) {
            val othersToTake = minOf(effectiveRatio, others.size)
            repeat(othersToTake) { interleaved.add(others.removeAt(0)) }

            if (loved.isNotEmpty()) interleaved.add(loved.removeAt(0))

            // If others are exhausted, dump the rest of the loved videos
            if (others.isEmpty() && loved.isNotEmpty()) {
                interleaved.addAll(loved.shuffled())
                loved.clear()
            }
        }
        return interleaved
    }
    
    fun onShortSettled(video: Video) {
        browserPreferences.lastWatchedShortPath.set(video.path)
    }

    suspend fun getThumbnail(video: Video): Bitmap? {
        return thumbnailRepository.getThumbnail(video, 540, 960, forceFirstFrame = true)
    }

    fun syncPlaybackSpeed() {
        MPVLib.setPropertyDouble("speed", _currentSpeed.value)
    }

    fun setPlaybackSpeed(speed: Double) {
        MPVLib.setPropertyDouble("speed", speed)
        _currentSpeed.value = speed
    }

    fun cycleSpeed() {
        val speeds = listOf(1.0, 1.5, 2.0, 0.5)
        val current = _currentSpeed.value
        val nextIndex = (speeds.indexOf(current) + 1) % speeds.size
        setPlaybackSpeed(speeds[nextIndex])
    }

    fun toggleAutoSwipe() {
        val newState = !browserPreferences.autoSwipeShorts.get()
        browserPreferences.autoSwipeShorts.set(newState)
    }

    fun toggleLove(video: Video) {
        viewModelScope.launch {
            val current = shortsMediaDao.getShortsMediaByPath(video.path)
            val isLoved = current?.isLoved ?: false
            val newEntity = current?.copy(isLoved = !isLoved) 
                ?: ShortsMediaEntity(path = video.path, isLoved = true)
            shortsMediaDao.upsert(newEntity)
        }
    }

    fun toggleBlock(video: Video) {
        viewModelScope.launch {
            val current = shortsMediaDao.getShortsMediaByPath(video.path)
            val isBlocked = current?.isBlocked ?: false
            val newEntity = current?.copy(isBlocked = !isBlocked)
                ?: ShortsMediaEntity(path = video.path, isBlocked = true, addedDate = System.currentTimeMillis())
            shortsMediaDao.upsert(newEntity)
        }
    }

    fun deleteShort(video: Video) {
        viewModelScope.launch {
            val currentList = _shorts.value
            val updatedList = currentList.filter { it.path != video.path }
            _shorts.value = updatedList
            _totalShortsCount.value = updatedList.size
            shortsMediaDao.deleteByPath(video.path)

            withContext(NonCancellable + Dispatchers.IO) {
                delay(1000)
                val file = java.io.File(video.path)
                if (file.exists()) {
                    file.delete()
                }
            }
        }
    }

    companion object {
        fun factory(application: Application) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = ShortsViewModel(application) as T
        }
    }
}
