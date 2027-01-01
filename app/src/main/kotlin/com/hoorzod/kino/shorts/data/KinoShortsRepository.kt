package com.hoorzod.kino.shorts.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import xyz.mpv.rex.database.MpvExDatabase
import xyz.mpv.rex.database.entities.ShortsMediaEntity

/**
 * Data layer for the Kino Shorts redesign: like/dislike state (on top of the
 * upstream `shorts_media` table — like reuses `isLoved` so existing loved
 * data and feed ordering keep working, dislike is the new `isDisliked`
 * column) and Shorts-only collections (dedicated Kino tables, never shown
 * in the Playlists tab).
 *
 * Videos are keyed by absolute file path, matching the existing Shorts
 * convention. Like and dislike are mutually exclusive: setting one clears
 * the other. Dislike is only a profile list — it does not hide or
 * deprioritise videos in the feed (that remains upstream `isBlocked`).
 */
class KinoShortsRepository(
  private val database: MpvExDatabase,
) {
  private val shortsMediaDao = database.shortsMediaDao()
  private val collectionDao = database.kinoCollectionDao()

  /** Paths of all liked videos. */
  val likedPaths: Flow<Set<String>> =
    shortsMediaDao.observeAllShortsMedia()
      .map { list -> list.filter { it.isLoved }.map { it.path }.toSet() }

  /** Paths of all disliked videos. */
  val dislikedPaths: Flow<Set<String>> =
    shortsMediaDao.observeAllShortsMedia()
      .map { list -> list.filter { it.isDisliked }.map { it.path }.toSet() }

  /** All collections, most recently touched first, with count + cover. */
  val collections: Flow<List<KinoCollection>> = collectionDao.observeCollections()

  /** Items of one collection, most recently added first. */
  fun collectionItems(collectionId: Long): Flow<List<KinoCollectionItem>> =
    collectionDao.observeItems(collectionId)

  /** Ids of every collection containing [path] (empty = not saved anywhere). */
  fun collectionsContaining(path: String): Flow<Set<Long>> =
    collectionDao.observeCollectionIdsContaining(path).map { it.toSet() }

  /**
   * Toggles the liked state of [path] and returns the new state.
   * Liking clears any dislike; unliking leaves the dislike flag untouched.
   * Creates the `shorts_media` row when the video has none yet, preserving
   * the other flags (blocked / manually added) when it does.
   */
  suspend fun toggleLike(path: String): Boolean =
    database.withTransaction {
      val current = shortsMediaDao.getShortsMediaByPath(path)
      val newLiked = !(current?.isLoved ?: false)
      val updated =
        current?.copy(
          isLoved = newLiked,
          isDisliked = if (newLiked) false else current.isDisliked,
        ) ?: ShortsMediaEntity(path = path, isLoved = newLiked)
      shortsMediaDao.upsert(updated)
      newLiked
    }

  /**
   * Toggles the disliked state of [path] and returns the new state.
   * Disliking clears any like; un-disliking leaves the like flag untouched.
   */
  suspend fun toggleDislike(path: String): Boolean =
    database.withTransaction {
      val current = shortsMediaDao.getShortsMediaByPath(path)
      val newDisliked = !(current?.isDisliked ?: false)
      val updated =
        current?.copy(
          isDisliked = newDisliked,
          isLoved = if (newDisliked) false else current.isLoved,
        ) ?: ShortsMediaEntity(path = path, isDisliked = newDisliked)
      shortsMediaDao.upsert(updated)
      newDisliked
    }


  /**
   * Keeps every Shorts reference in sync after a successful filesystem rename or move.
   * The file operation must complete before this method is called.
   */
  suspend fun updateVideoPath(oldPath: String, newPath: String) {
    if (oldPath == newPath) return
    database.withTransaction {
      shortsMediaDao.getShortsMediaByPath(oldPath)?.let { row ->
        shortsMediaDao.deleteByPath(oldPath)
        shortsMediaDao.upsert(row.copy(path = newPath))
      }
      collectionDao.updateItemPath(oldPath, newPath)
    }
  }

  /** Removes all Shorts-only metadata and collection references for a deleted file. */
  suspend fun removeVideoPath(path: String) {
    database.withTransaction {
      collectionDao.deleteItemsByPath(path)
      shortsMediaDao.deleteByPath(path)
    }
  }

  /** Creates an empty collection and returns its id. Name is trimmed. */
  suspend fun createCollection(name: String): Long {
    val now = System.currentTimeMillis()
    return collectionDao.insertCollection(
      KinoCollectionEntity(name = name.trim(), createdAt = now, updatedAt = now),
    )
  }

  /** Renames a collection (name is trimmed) and bumps its updatedAt. */
  suspend fun renameCollection(id: Long, name: String) {
    collectionDao.renameCollection(id, name.trim(), System.currentTimeMillis())
  }

  /** Deletes a collection and, via FK cascade, all of its items. */
  suspend fun deleteCollection(id: Long) {
    collectionDao.deleteCollection(id)
  }

  /**
   * Adds [path] to a collection. Returns false when the video was already
   * in it (duplicate), true when it was added. Bumps the collection's
   * updatedAt on a successful add.
   */
  suspend fun addToCollection(collectionId: Long, path: String): Boolean =
    database.withTransaction {
      val now = System.currentTimeMillis()
      val rowId =
        collectionDao.insertItem(
          KinoCollectionItemEntity(collectionId = collectionId, path = path, addedAt = now),
        )
      if (rowId == -1L) {
        false
      } else {
        collectionDao.touchCollection(collectionId, now)
        true
      }
    }

  /** Removes [path] from a collection; no-op when it was not in it. */
  suspend fun removeFromCollection(collectionId: Long, path: String) {
    database.withTransaction {
      val deleted = collectionDao.deleteItem(collectionId, path)
      if (deleted > 0) {
        collectionDao.touchCollection(collectionId, System.currentTimeMillis())
      }
    }
  }
}
