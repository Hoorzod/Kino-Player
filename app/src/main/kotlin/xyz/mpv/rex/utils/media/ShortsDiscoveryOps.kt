package xyz.mpv.rex.utils.media

import android.content.Context
import android.util.Log
import xyz.mpv.rex.database.dao.ShortsMediaDao
import xyz.mpv.rex.database.repository.VideoMetadataCacheRepository
import xyz.mpv.rex.domain.media.model.Video
import xyz.mpv.rex.preferences.BrowserPreferences
import xyz.mpv.rex.utils.storage.CoreMediaScanner
import xyz.mpv.rex.utils.storage.VideoScanUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import java.io.File

/**
 * Operations for discovering and filtering vertical videos (Shorts).
 */
object ShortsDiscoveryOps {
    private const val TAG = "ShortsDiscoveryOps"

    /**
     * Discovers all vertical videos across all scanned media folders.
     *
     * Kept for callers that need the complete list at once; prefer
     * [discoverShortsProgressively] when the result feeds UI, so the first item can be
     * shown before the whole library has been probed.
     */
    suspend fun discoverShorts(
        context: Context,
        shortsMediaDao: ShortsMediaDao,
        metadataCache: VideoMetadataCacheRepository,
        browserPreferences: BrowserPreferences
    ): List<Video> {
        val result = mutableListOf<Video>()
        discoverShortsProgressively(context, shortsMediaDao, metadataCache, browserPreferences)
            .collect { result.add(it) }
        return result
    }

    /**
     * Discovers vertical videos, emitting each one as soon as its metadata is known.
     *
     * Previously the entire library was probed with MediaInfo before the first page
     * could render, so a cold cache meant a spinner for minutes. Results are now
     * produced in three passes, cheapest first:
     *
     * 1. rows whose MediaStore resolution already proves they are shorts,
     * 2. rows with a store duration but no usable resolution (cheap retriever probe),
     * 3. everything else, via MediaInfo.
     */
    fun discoverShortsProgressively(
        context: Context,
        shortsMediaDao: ShortsMediaDao,
        metadataCache: VideoMetadataCacheRepository,
        browserPreferences: BrowserPreferences,
    ): Flow<Video> = channelFlow {
        val configuredFoldersSet = browserPreferences.shortsSourceFolders.get()
        val flatFolders = CoreMediaScanner.getFlatMediaFolders(context)
        val filteredFolders = if (configuredFoldersSet.isNotEmpty()) {
            flatFolders.filter { it.path in configuredFoldersSet }
        } else {
            flatFolders
        }
        val blocked = shortsMediaDao.getAllShortsMedia()
            .filter { it.isBlocked }
            .map { it.path }
            .toSet()

        // Shorts now includes every video, regardless of aspect ratio or duration.
        // Emit the MediaStore row immediately to keep cold-start latency low.
        for (folder in filteredFolders) {
            for (video in VideoScanUtils.getVideosInFolder(context, folder.path)) {
                if (!video.isAudio && video.path !in blocked) {
                    trySend(video)
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    /** Applies extracted metadata to a store-scanned row. */
    private fun enrich(video: Video, metadata: MediaInfoOps.VideoMetadata): Video = video.copy(
        duration = metadata.durationMs,
        durationFormatted = MediaFormatter.formatDuration(metadata.durationMs),
        width = metadata.width,
        height = metadata.height,
        fps = metadata.fps,
        resolution = MediaFormatter.formatResolutionWithFps(metadata.width, metadata.height, metadata.fps),
        hasEmbeddedSubtitles = metadata.hasEmbeddedSubtitles,
        subtitleCodec = metadata.subtitleCodec,
    )

    /** Applies display rotation: 90/270 degree rotations swap the axes. */
    private fun displayDimensions(width: Int, height: Int, rotation: Int): Pair<Int, Int> =
        if (rotation % 180 == 0) width to height else height to width

    /** Pure eligibility rules shared by every discovery pass. */
    private class SelectionRules(
        private val includeHorizontal: Boolean,
        private val maxHorizontalMs: Long,
        private val manuallyAdded: Set<String>,
        private val blocked: Set<String>,
    ) {
        fun isAccepted(path: String, width: Int, height: Int, durationMs: Long): Boolean {
            if (path in blocked) return false

            val isVertical = height > width && height > 0
            val isShortHorizontal = width > 0 &&
                height <= width &&
                includeHorizontal &&
                durationMs > 0 &&
                durationMs <= maxHorizontalMs

            return isVertical || path in manuallyAdded || isShortHorizontal
        }
    }
}
