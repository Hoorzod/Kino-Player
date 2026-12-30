package com.hoorzod.kino.shorts.data

/**
 * A Shorts-only collection (Kino feature, separate from upstream Playlists:
 * collections never appear in the Playlists tab).
 *
 * [coverPath] is the path of the most recently added item, or null when the
 * collection is empty. The UI renders its thumbnail as the collection cover.
 */
data class KinoCollection(
  val id: Long,
  val name: String,
  val itemCount: Int,
  val coverPath: String?,
  val updatedAt: Long,
)

/** One video saved into a [KinoCollection], keyed by absolute file [path]. */
data class KinoCollectionItem(
  val collectionId: Long,
  val path: String,
  val addedAt: Long,
)
