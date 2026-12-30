package com.hoorzod.kino.shorts.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Shorts-only collection. Deliberately NOT reusing upstream PlaylistEntity:
 * Tim decided collections stay inside Shorts and must not show up in the
 * Playlists tab, and a marker flag on playlists would need filtering in every
 * upstream playlist query (and could leak on upstream syncs). Dedicated
 * tables keep the feature fully isolated in the Kino package; the only
 * upstream touch-points are registration in MpvExDatabase and the migration.
 */
@Entity(tableName = "kino_shorts_collections")
data class KinoCollectionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val createdAt: Long,
  val updatedAt: Long,
)

/**
 * One saved video in a collection. Unique (collectionId, path) makes
 * duplicate saves impossible at the DB level; deleting a collection cascades
 * to its items. The path index backs "which collections contain this video".
 */
@Entity(
  tableName = "kino_shorts_collection_items",
  foreignKeys = [
    ForeignKey(
      entity = KinoCollectionEntity::class,
      parentColumns = ["id"],
      childColumns = ["collectionId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [
    Index(value = ["collectionId", "path"], unique = true),
    Index(value = ["path"]),
  ],
)
data class KinoCollectionItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val collectionId: Long,
  val path: String,
  val addedAt: Long,
)
