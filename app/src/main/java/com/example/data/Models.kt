package com.example.data

import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppTab(val title: String) {
    TODAY("Today"),
    WARDROBE("Wardrobe"),
    LOOKS("Looks"),
    PROFILE("Profile"),
}

enum class WardrobeSection(val label: String) {
    ITEMS("Items"),
    OUTFITS("Outfits"),
    FAVORITES("Favorites"),
}

enum class WardrobeSort(val label: String) {
    MOST_RECENT("Most recent"),
    OLDEST("Oldest"),
    MOST_WORN("Most worn"),
    COLOUR("Colour"),
}

enum class OutfitSort(val label: String) {
    MOST_RECENT("Most recent"),
    OCCASION("Occasion"),
}

enum class FavoriteSort(val label: String) {
    RECENTLY_FAVORITED("Recently favorited"),
    OCCASION("Occasion"),
}

enum class MascotMood {
    IDLE,
    THINKING,
    HAPPY,
    SLEEPY,
    SHY,
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val nickname: String = "",
    val styleNotes: String = "",
    val avatarStyle: Int = 0,
    val avatarBase64: String? = null,
    val studioRendersEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SourcePhoto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val photoBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WardrobePhoto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val thumb: String = "",
    val label: String = "",
    val takenAt: Timestamp? = null,
    val itemIds: List<String> = emptyList(),
    val boxesJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ItemImage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cutout: String = "",
    val thumb: String = "",
    val imageVersion: Int = 1,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ClothingItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "Top",
    val subtype: String = "",
    val colour: String = "",
    val pattern: String = "solid",
    val tags: List<String> = emptyList(),
    val lightness: Float = 0.5f,
    val photoIds: List<String> = emptyList(),
    val wornCount: Int = 0,
    val hasImage: Boolean = false,
    val imageVersion: Int = 0,
    val sampleItem: Boolean = false,
    val cutout: Boolean = false,
    val sourcePhotoIds: List<String> = emptyList(),
    val photoBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    /** Unified list of linked gallery photo IDs (new + legacy). */
    val allPhotoIds: List<String>
        get() = (photoIds + sourcePhotoIds).filter { it.isNotBlank() }.distinct()
}

@Keep
@IgnoreExtraProperties
data class SavedLook(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val occasion: String = "Office",
    val weather: String = "",
    val itemIds: List<String> = emptyList(),
    val why: String = "",
    val tip: String = "",
    val favorite: Boolean = false,
    val favoritedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UsageLimits(
    val styleDaily: Int = 15,
    val tagDaily: Int = 30,
    val exemptUids: List<String> = emptyList(),
)

@Keep
@IgnoreExtraProperties
data class UserUsage(
    @DocumentId val dayKey: String = "",
    val style: Int = 0,
    val tag: Int = 0,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class GeneratedOutfit(
    val title: String,
    val itemIds: List<String>,
    val why: String,
    val tip: String,
)

data class WorthAdding(
    val name: String,
    val reason: String,
)

data class StylistMeta(
    val occasion: String,
    val weather: String?,
)

data class NewBuySuggestion(
    val name: String,
    val why: String,
    val priceRange: String,
    val searchPhrase: String,
)

data class StylistResult(
    val outfits: List<GeneratedOutfit>,
    val worthAdding: WorthAdding?,
    val newBuys: List<NewBuySuggestion> = emptyList(),
)

data class TagResult(
    val name: String,
    val category: String,
    val colour: String,
    val tags: List<String>,
)

data class DetectedBoxOverlay(
    val itemId: String,
    val name: String,
    val box2d: List<Int>,
)

data class DetectedPerson(
    val index: Int,
    val box2d: List<Int>,
)

data class DetectedPiece(
    val personIndex: Int = 0,
    val name: String,
    val category: String,
    val subtype: String = "other",
    val colour: String,
    val pattern: String = "solid",
    val tags: List<String>,
    val visibility: String = "full",
    val matchId: String? = null,
    val box2d: List<Int>? = null,
)

data class PhotoDetectionResult(
    val outfitTitle: String,
    val people: List<DetectedPerson>,
    val pieces: List<DetectedPiece>,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class CutoutStatus {
    NONE,
    GENERATING,
    DONE,
    FALLBACK,
}

enum class PhotoQueueStage {
    QUEUED,
    PREPARING,
    DETECTING,
    RATE_LIMITED,
    TAG_LIMIT_REACHED,
    SHARED_DAILY_LIMIT,
    CHOOSE_PERSON,
    REVIEW,
    NO_CLOTHES_FOUND,
    FAILED,
    RATE_LIMIT_EXHAUSTED,
    SAVING,
}

data class ReviewPieceCard(
    val id: String,
    val name: String,
    val category: String,
    val subtype: String = "other",
    val colour: String = "",
    val pattern: String = "solid",
    val tagsText: String = "",
    val visibility: String = "full",
    val box2d: List<Int>? = null,
    val matchItemId: String? = null,
    val matchItemName: String? = null,
    val isMatchDismissed: Boolean = false,
    val cropBitmap: Bitmap? = null,
    val cutoutBitmap: Bitmap? = null,
    val cutoutDataUrl: String? = null,
    val thumbDataUrl: String? = null,
    val lightness: Float = 0.5f,
    val cutoutStatus: CutoutStatus = CutoutStatus.GENERATING,
    val cutoutError: String? = null,
    /** True once the free mannequin render succeeded. New pieces are only saved when this is true. */
    val mannequinDone: Boolean = false,
) {
    val isMatched: Boolean get() = !matchItemId.isNullOrBlank() && !isMatchDismissed
}

data class PhotoQueueItem(
    val id: String,
    val uri: Uri,
    val index: Int,
    val total: Int,
    val stage: PhotoQueueStage = PhotoQueueStage.QUEUED,
    val statusMessage: String? = null,
    val cutoutModelProgress: Float? = null,
    val analysisBitmap: Bitmap? = null,
    val photoThumbDataUrl: String? = null,
    val takenAtMillis: Long = System.currentTimeMillis(),
    val outfitTitle: String = "",
    val people: List<DetectedPerson> = emptyList(),
    val allDetectedPieces: List<DetectedPiece> = emptyList(),
    val selectedPersonIndex: Int? = null,
    val reviewCards: List<ReviewPieceCard> = emptyList(),
    val errorMessage: String? = null,
    val isFlatLay: Boolean = false,
)

enum class ToastType {
    INFO,
    SUCCESS,
    ERROR,
}

data class ToastMessage(
    val id: Long,
    val text: String,
    val type: ToastType = ToastType.INFO,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val durationMs: Long = 2800L,
)
