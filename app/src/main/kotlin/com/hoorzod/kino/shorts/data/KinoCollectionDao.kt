package com.hoorzod.kino.shorts.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface KinoCollectionDao {
  /**
   * All collections, most recently touched first, with item count and cover
   * (path of the most recently added item, null when empty).
   */
  @Query(
    """
    SELECT c.id AS id, c.name AS name, COUNT(i.id) AS itemCount,
      (SELECT i2.path FROM kino_shorts_collection_items i2
        WHERE i2.collectionId = c.id
        ORDER BY i2.addedAt DESC, i2.id DESC LIMIT 1) AS coverPath,
      c.updatedAt AS updatedAt
    FROM kino_shorts_collections c
    LEFT JOIN kino_shorts_collection_items i ON i.collectionId = c.id
    GROUP BY c.id
    ORDER BY c.updatedAt DESC, c.id DESC
    """,
  )
  fun observeCollections(): Flow<List<KinoCollection>>

  /** Items of one collection, most recently added first. */
  @Query(
    """
    SELECT collectionId, path, addedAt FROM kino_shorts_collection_items
    WHERE collectionId = :collectionId
    ORDER BY addedAt DESC, id DESC
    """,
  )
  fun observeItems(collectionId: Long): Flow<List<KinoCollectionItem>>

  /** Ids of every collection containing [path] (drives save checkmarks). */
  @Query("SELECT collectionId FROM kino_shorts_collection_items WHERE path = :path")
  fun observeCollectionIdsContaining(path: String): Flow<List<Long>>

  @Insert
  suspend fun insertCollection(collection: KinoCollectionEntity): Long

  @Query("UPDATE kino_shorts_collections SET name = :name, updatedAt = :updatedAt WHERE id = :id")
  suspend fun renameCollection(id: Long, name: String, updatedAt: Long)

  /** Items are removed by the FK cascade. */
  @Query("DELETE FROM kino_shorts_collections WHERE id = :id")
  suspend fun deleteCollection(id: Long)

  /**
   * Inserts an item, ignoring the unique (collectionId, path) conflict.
   * Returns the new row id, or -1 when the video was already in the
   * collection. Throws on FK violation if the collection does not exist.
   */
  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertItem(item: KinoCollectionItemEntity): Long

  @Query("DELETE FROM kino_shorts_collection_items WHERE path = :path")
  suspend fun deleteItemsByPath(path: String): Int

  @Query("UPDATE kino_shorts_collection_items SET path = :newPath WHERE path = :oldPath")
  suspend fun updateItemPath(oldPath: String, newPath: String): Int

  /** Returns the number of rows deleted (0 when the item was not present). */
  @Query("DELETE FROM kino_shorts_collection_items WHERE collectionId = :collectionId AND path = :path")
  suspend fun deleteItem(collectionId: Long, path: String): Int

  @Query("UPDATE kino_shorts_collections SET updatedAt = :updatedAt WHERE id = :id")
  suspend fun touchCollection(id: Long, updatedAt: Long)
}
