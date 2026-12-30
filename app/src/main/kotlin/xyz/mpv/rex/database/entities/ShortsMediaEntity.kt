package xyz.mpv.rex.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entity for vertical videos (Shorts/Reels)
 */
@Entity(tableName = "shorts_media")
data class ShortsMediaEntity(
    @PrimaryKey
    val path: String, // Absolute file path
    val isLoved: Boolean = false,
    // Kino Shorts: dislike is a profile list only (does not hide from feed,
    // unlike isBlocked). Mutually exclusive with isLoved, enforced in
    // com.hoorzod.kino.shorts.data.KinoShortsRepository.
    val isDisliked: Boolean = false,
    val isBlocked: Boolean = false,
    val isManuallyAdded: Boolean = false,
    val addedDate: Long = System.currentTimeMillis()
)
