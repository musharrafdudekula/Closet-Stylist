package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import kotlin.math.abs

data class BulkDeleteResult(
    val succeededIds: List<String>,
    val failedIds: List<String>,
)

class ClosetRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

    private fun profileDoc(uid: String) = db.collection("users").document(uid)
    private fun styleProfileDoc(uid: String) = db.collection("users").document(uid).collection("profile").document("style")
    private fun itemsCollection(uid: String) = db.collection("users").document(uid).collection("items")
    private fun itemImagesCollection(uid: String) = db.collection("users").document(uid).collection("itemImages")
    private fun photosCollection(uid: String) = db.collection("users").document(uid).collection("photos")
    private fun looksCollection(uid: String) = db.collection("users").document(uid).collection("looks")
    private fun sourcePhotosCollection(uid: String) = db.collection("users").document(uid).collection("sourcePhotos")
    private fun usageCollection(uid: String) = db.collection("users").document(uid).collection("usage")
    private fun limitsDoc() = db.collection("config").document("limits")

    private fun defaultAvatarStyle(uid: String): Int = abs(uid.hashCode()) % AVATAR_PRESETS.size

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            profileDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        UserProfile(
                            userId = uid,
                            nickname = auth.currentUser?.displayName?.let(::cleanNickname).orEmpty(),
                            styleNotes = "",
                            avatarStyle = defaultAvatarStyle(uid),
                        )
                    } else {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: UserProfile(userId = uid, avatarStyle = defaultAvatarStyle(uid))
                    }
                }
                .catch { error -> unwrapFlowError(error, uid, OperationType.GET, path) },
        )
    }

    fun observeStyleProfile(): Flow<StyleProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/profile/style"
        emitAll(
            styleProfileDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(StyleProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                .catch { error -> unwrapFlowError(error, uid, OperationType.GET, path) },
        )
    }

    fun observeItems(): Flow<List<ClothingItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/items"
        emitAll(
            itemsCollection(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ClothingItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> unwrapFlowError(error, uid, OperationType.LIST, path) },
        )
    }

    fun observeLooks(): Flow<List<SavedLook>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/looks"
        emitAll(
            looksCollection(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SavedLook::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> unwrapFlowError(error, uid, OperationType.LIST, path) },
        )
    }

    fun observePhotos(): Flow<List<WardrobePhoto>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/photos"
        emitAll(
            photosCollection(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(WardrobePhoto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> unwrapFlowError(error, uid, OperationType.LIST, path) },
        )
    }

    fun observeSourcePhotos(): Flow<List<SourcePhoto>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sourcePhotos"
        emitAll(
            sourcePhotosCollection(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SourcePhoto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> unwrapFlowError(error, uid, OperationType.LIST, path) },
        )
    }

    fun observeUsageLimits(): Flow<UsageLimits> = flow {
        val uid = requireUserId()
        emitAll(
            limitsDoc()
                .snapshots()
                .map { snapshot -> parseUsageLimits(snapshot) }
                .catch { emit(UsageLimits()) },
        )
    }

    fun observeTodayUsage(dayKey: String): Flow<UserUsage> = flow {
        val uid = requireUserId()
        emitAll(
            usageCollection(uid).document(dayKey)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        UserUsage(dayKey = dayKey, style = 0, tag = 0)
                    } else {
                        UserUsage(
                            dayKey = snapshot.id,
                            style = (snapshot.getLong("style") ?: 0L).toInt().coerceAtLeast(0),
                            tag = (snapshot.getLong("tag") ?: 0L).toInt().coerceAtLeast(0),
                            updatedAt = snapshot.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                        )
                    }
                }
                .catch { emit(UserUsage(dayKey = dayKey, style = 0, tag = 0)) },
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseUsageLimits(snapshot: DocumentSnapshot?): UsageLimits {
        if (snapshot == null || !snapshot.exists()) return UsageLimits()
        val style = (snapshot.getLong("styleDaily") ?: AiUsageHelper.DEFAULT_STYLE_DAILY.toLong()).toInt().coerceAtLeast(1)
        val tag = (snapshot.getLong("tagDaily") ?: AiUsageHelper.DEFAULT_TAG_DAILY.toLong()).toInt().coerceAtLeast(1)
        val exempt = (snapshot.get("exemptUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        return UsageLimits(styleDaily = style, tagDaily = tag, exemptUids = exempt)
    }

    suspend fun pruneOldUsageDocs(daysToKeep: Int = AiUsageHelper.USAGE_RETENTION_DAYS) {
        try {
            val uid = auth.currentUser?.uid ?: return
            val cutoff = AiUsageHelper.cutoffDayKey(daysToKeep)
            val snap = usageCollection(uid).get().await()
            val oldDocs = snap.documents.filter { it.id < cutoff }
            oldDocs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort cleanup
        }
    }

    /**
     * Atomically checks the user's daily cap (against config/limits) and increments
     * the requested counter by +1 in a Firestore transaction before calling Gemini.
     */
    suspend fun incrementUsageOrThrow(
        kind: UsageKind,
        dayKey: String = AiUsageHelper.currentPacificDayKey(),
    ): Result<Int> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val usageRef = usageCollection(uid).document(dayKey)
            val limitsRef = limitsDoc()
            path = usageRef.path

            val newValue = db.runTransaction { tx ->
                val limitsSnap = runCatching { tx.get(limitsRef) }.getOrNull()
                val limits = parseUsageLimits(limitsSnap)
                val isExempt = uid in limits.exemptUids
                val cap = if (kind == UsageKind.STYLE) limits.styleDaily else limits.tagDaily

                val usageSnap = tx.get(usageRef)
                val currentStyle = if (usageSnap.exists()) (usageSnap.getLong("style") ?: 0L).toInt() else 0
                val currentTag = if (usageSnap.exists()) (usageSnap.getLong("tag") ?: 0L).toInt() else 0
                val currentCount = if (kind == UsageKind.STYLE) currentStyle else currentTag

                if (!isExempt && currentCount >= cap) {
                    throw UserDailyLimitException(
                        kind = kind,
                        limit = cap,
                        resetTime = AiUsageHelper.formatLocalResetTime(),
                    )
                }

                val nextCount = currentCount + 1
                if (!usageSnap.exists()) {
                    tx.set(
                        usageRef,
                        mapOf(
                            "style" to if (kind == UsageKind.STYLE) 1 else 0,
                            "tag" to if (kind == UsageKind.TAG) 1 else 0,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                } else {
                    val field = if (kind == UsageKind.STYLE) "style" else "tag"
                    tx.update(
                        usageRef,
                        mapOf(
                            field to nextCount,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                nextCount
            }.await()

            Result.success(newValue)
        } catch (e: CancellationException) {
            throw e
        } catch (e: UserDailyLimitException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            // Surface as daily limit if rules rejected due to cap
            if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                Result.failure(
                    UserDailyLimitException(
                        kind = kind,
                        limit = if (kind == UsageKind.STYLE) AiUsageHelper.DEFAULT_STYLE_DAILY else AiUsageHelper.DEFAULT_TAG_DAILY,
                        resetTime = AiUsageHelper.formatLocalResetTime(),
                    ),
                )
            } else {
                Result.failure(e)
            }
        }
    }

    private suspend fun unwrapFlowError(
        error: Throwable,
        uid: String,
        op: OperationType,
        path: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, op, path)
        }
        throw error
    }

    suspend fun fetchItemImage(itemId: String): ItemImage? {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = itemImagesCollection(uid).document(itemId)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) null
            else snap.toObject(ItemImage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            null
        }
    }

    suspend fun ensureProfileExists(): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = profileDoc(uid)
            path = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                val displayName = auth.currentUser?.displayName?.let(::cleanNickname).orEmpty()
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "nickname" to displayName,
                        "styleNotes" to "",
                        "avatarStyle" to defaultAvatarStyle(uid),
                        "studioRendersEnabled" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStudioRendersEnabled(enabled: Boolean): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = profileDoc(uid)
            path = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "studioRendersEnabled" to enabled,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "nickname" to auth.currentUser?.displayName?.let(::cleanNickname).orEmpty(),
                        "styleNotes" to "",
                        "avatarStyle" to defaultAvatarStyle(uid),
                        "studioRendersEnabled" to enabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStyleNotes(notes: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = profileDoc(uid)
            path = ref.path
            val trimmed = notes.trim().take(600)
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "styleNotes" to trimmed,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "nickname" to auth.currentUser?.displayName?.let(::cleanNickname).orEmpty(),
                        "styleNotes" to trimmed,
                        "avatarStyle" to defaultAvatarStyle(uid),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProfile(
        nickname: String,
        avatarStyle: Int,
        avatarBase64: String?,
        existingStyleNotes: String,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = profileDoc(uid)
            path = ref.path
            val safeNick = cleanNickname(nickname)
            val safeStyle = avatarStyle.coerceIn(0, AVATAR_PRESETS.lastIndex)
            val safeAvatar = avatarBase64?.takeIf { it.isNotBlank() && it.length <= 120_000 }
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "nickname" to safeNick,
                        "avatarStyle" to safeStyle,
                        "avatarBase64" to safeAvatar,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "nickname" to safeNick,
                    "styleNotes" to existingStyleNotes.trim().take(600),
                    "avatarStyle" to safeStyle,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (safeAvatar != null) payload["avatarBase64"] = safeAvatar
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStyleProfile(profile: StyleProfile): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = styleProfileDoc(uid)
            path = ref.path
            val payload = profile.toFirestoreMap(uid).toMutableMap()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addPhoto(
        thumbDataUrl: String,
        label: String,
        takenAtMillis: Long,
        itemIds: List<String>,
        boxesJson: String,
    ): Result<String> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val safeThumb = thumbDataUrl.takeIf { it.isNotBlank() && it.length <= 100_000 }
                ?: return Result.failure(IllegalArgumentException("Photo thumbnail is empty or too large."))
            val ref = photosCollection(uid).document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "thumb" to safeThumb,
                    "label" to label.trim().take(100),
                    "takenAt" to Timestamp(Date(takenAtMillis.coerceAtMost(System.currentTimeMillis()))),
                    "itemIds" to itemIds.distinct().take(30),
                    "boxesJson" to boxesJson.take(4000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePhotoItems(photoId: String, itemIds: List<String>, boxesJson: String? = null): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = photosCollection(uid).document(photoId)
            path = ref.path
            val updates = mutableMapOf<String, Any>(
                "itemIds" to itemIds.distinct().take(30),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (boxesJson != null) updates["boxesJson"] = boxesJson.take(4000)
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addItemWithSplitImage(
        name: String,
        category: String,
        subtype: String,
        colour: String,
        pattern: String,
        tags: List<String>,
        lightness: Float,
        photoIds: List<String>,
        cutoutDataUrl: String?,
        thumbDataUrl: String?,
        sampleItem: Boolean = false,
    ): Result<String> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val safeName = cleanItemName(name)
            require(safeName.isNotEmpty()) { "Give this piece a name first." }
            val safeCategory = if (category in CATEGORIES) category else "Top"
            val safeSubtype = subtype.trim().lowercase().take(40)
            val safeColour = colour.trim().take(30)
            val safePattern = pattern.trim().lowercase().take(30).ifBlank { "solid" }
            val safeTags = cleanTags(tags, maxCount = 8)
            val safePhotoIds = photoIds.filter { it.isNotBlank() }.distinct().take(50)
            val hasImg = !cutoutDataUrl.isNullOrBlank() && !thumbDataUrl.isNullOrBlank()
            val imageVersion = if (hasImg) 1 else 0

            val itemRef = itemsCollection(uid).document()
            path = itemRef.path
            val batch = db.batch()
            batch.set(
                itemRef,
                mapOf(
                    "userId" to uid,
                    "name" to safeName,
                    "category" to safeCategory,
                    "subtype" to safeSubtype,
                    "colour" to safeColour,
                    "pattern" to safePattern,
                    "tags" to safeTags,
                    "lightness" to lightness.coerceIn(0f, 1f).toDouble(),
                    "photoIds" to safePhotoIds,
                    "wornCount" to safePhotoIds.size,
                    "hasImage" to hasImg,
                    "imageVersion" to imageVersion,
                    "sampleItem" to sampleItem,
                    "cutout" to hasImg,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (hasImg && cutoutDataUrl != null && thumbDataUrl != null) {
                val imgRef = itemImagesCollection(uid).document(itemRef.id)
                batch.set(
                    imgRef,
                    mapOf(
                        "userId" to uid,
                        "cutout" to cutoutDataUrl.take(200_000),
                        "thumb" to thumbDataUrl.take(60_000),
                        "imageVersion" to imageVersion,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(itemRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun linkPhotoToExistingItem(item: ClothingItem, photoId: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = itemsCollection(uid).document(item.id)
            path = ref.path
            val newPhotos = (item.photoIds + photoId).distinct().take(50)
            ref.update(
                mapOf(
                    "photoIds" to newPhotos,
                    "wornCount" to maxOf(item.wornCount, newPhotos.size),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun replaceItemImage(
        itemId: String,
        currentVersion: Int,
        cutoutDataUrl: String,
        thumbDataUrl: String,
        lightness: Float,
    ): Result<Int> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val nextVersion = currentVersion + 1
            val itemRef = itemsCollection(uid).document(itemId)
            val imgRef = itemImagesCollection(uid).document(itemId)
            path = imgRef.path

            val existingImg = imgRef.get().await()
            val batch = db.batch()
            if (existingImg.exists()) {
                batch.update(
                    imgRef,
                    mapOf(
                        "cutout" to cutoutDataUrl.take(200_000),
                        "thumb" to thumbDataUrl.take(60_000),
                        "imageVersion" to nextVersion,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            } else {
                batch.set(
                    imgRef,
                    mapOf(
                        "userId" to uid,
                        "cutout" to cutoutDataUrl.take(200_000),
                        "thumb" to thumbDataUrl.take(60_000),
                        "imageVersion" to nextVersion,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.update(
                itemRef,
                mapOf(
                    "hasImage" to true,
                    "cutout" to true,
                    "imageVersion" to nextVersion,
                    "lightness" to lightness.coerceIn(0f, 1f).toDouble(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(nextVersion)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateItem(
        itemId: String,
        name: String,
        category: String,
        colour: String,
        tags: List<String>,
        subtype: String? = null,
        pattern: String? = null,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Item ID must not be blank." }
            val safeName = cleanItemName(name)
            require(safeName.isNotEmpty()) { "Give this piece a name." }
            val safeCategory = if (category in CATEGORIES) category else "Top"
            val safeColour = colour.trim().take(30)
            val safeTags = cleanTags(tags, maxCount = 8)

            val ref = itemsCollection(uid).document(itemId)
            path = ref.path
            val updates = mutableMapOf<String, Any>(
                "name" to safeName,
                "category" to safeCategory,
                "colour" to safeColour,
                "tags" to safeTags,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (subtype != null) updates["subtype"] = subtype.trim().lowercase().take(40)
            if (pattern != null) updates["pattern"] = pattern.trim().lowercase().take(30)
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteItem(item: ClothingItem): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = itemsCollection(uid).document(item.id)
            path = ref.path
            val batch = db.batch()
            batch.delete(ref)
            batch.delete(itemImagesCollection(uid).document(item.id))

            // Remove itemId from every linked photo
            val photosSnap = photosCollection(uid).whereArrayContains("itemIds", item.id).get().await()
            photosSnap.documents.forEach { doc ->
                @Suppress("UNCHECKED_CAST")
                val ids = (doc.get("itemIds") as? List<String>).orEmpty().filterNot { it == item.id }
                batch.update(
                    doc.reference,
                    mapOf(
                        "itemIds" to ids,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePhoto(photoId: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = photosCollection(uid).document(photoId)
            path = ref.path
            val batch = db.batch()
            batch.delete(ref)
            val itemsSnap = itemsCollection(uid).whereArrayContains("photoIds", photoId).get().await()
            itemsSnap.documents.forEach { doc ->
                @Suppress("UNCHECKED_CAST")
                val ids = (doc.get("photoIds") as? List<String>).orEmpty().filterNot { it == photoId }
                batch.update(
                    doc.reference,
                    mapOf(
                        "photoIds" to ids,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addSampleWardrobe(): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val col = itemsCollection(uid)
            path = col.path
            val batch = db.batch()
            SAMPLE_WARDROBE.forEach { seed ->
                val ref = col.document()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "name" to seed.name,
                        "category" to seed.category,
                        "subtype" to "",
                        "colour" to seed.colour,
                        "pattern" to "solid",
                        "tags" to seed.tags,
                        "lightness" to 0.5,
                        "photoIds" to emptyList<String>(),
                        "wornCount" to 0,
                        "hasImage" to false,
                        "imageVersion" to 0,
                        "sampleItem" to true,
                        "cutout" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeSampleItems(sampleItemIds: List<String>): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            if (sampleItemIds.isEmpty()) return Result.success(Unit)
            val col = itemsCollection(uid)
            val imgCol = itemImagesCollection(uid)
            path = col.path
            val batch = db.batch()
            sampleItemIds.forEach { id ->
                batch.delete(col.document(id))
                batch.delete(imgCol.document(id))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveLook(
        outfit: GeneratedOutfit,
        occasion: String,
        weather: String?,
        favorite: Boolean = false,
    ): Result<String> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val safeOccasion = if (occasion in OCCASION_LABELS) occasion else "Office"
            val safeWeather = weather?.takeIf { it in WEATHER_LABELS }.orEmpty()
            val safeIds = outfit.itemIds.distinct().take(12)
            require(safeIds.isNotEmpty()) { "Outfit must include at least one piece." }
            val ref = looksCollection(uid).document()
            path = ref.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to outfit.title.trim().take(100).ifBlank { "Styled look" },
                "occasion" to safeOccasion,
                "weather" to safeWeather,
                "itemIds" to safeIds,
                "why" to outfit.why.trim().take(1000),
                "tip" to outfit.tip.trim().take(500),
                "favorite" to favorite,
                "favoritedAt" to if (favorite) FieldValue.serverTimestamp() else null,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun setLookFavorite(lookId: String, favorite: Boolean): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = looksCollection(uid).document(lookId)
            path = ref.path
            ref.update(
                mapOf(
                    "favorite" to favorite,
                    "favoritedAt" to if (favorite) FieldValue.serverTimestamp() else null,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun bulkSetLooksFavorite(lookIds: List<String>, favorite: Boolean): Result<Int> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val unique = lookIds.filter { it.isNotBlank() }.distinct()
            if (unique.isEmpty()) return Result.success(0)
            path = "users/$uid/looks"
            val col = looksCollection(uid)
            unique.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.update(
                        col.document(id),
                        mapOf(
                            "favorite" to favorite,
                            "favoritedAt" to if (favorite) FieldValue.serverTimestamp() else null,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                batch.commit().await()
            }
            Result.success(unique.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLook(lookId: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = looksCollection(uid).document(lookId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun bulkDeleteItems(itemIds: List<String>): BulkDeleteResult {
        val unique = itemIds.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) return BulkDeleteResult(emptyList(), emptyList())
        val uid = try {
            requireUserId()
        } catch (_: Exception) {
            return BulkDeleteResult(emptyList(), unique)
        }

        val succeeded = mutableListOf<String>()
        val failed = mutableListOf<String>()
        val deleteSet = unique.toSet()

        // Fetch photos once to determine which photo docs reference deleted items
        val photoDocs = try {
            val photosSnap = photosCollection(uid).get().await()
            photosSnap.documents.mapNotNull { doc ->
                @Suppress("UNCHECKED_CAST")
                val ids = (doc.get("itemIds") as? List<String>).orEmpty()
                if (ids.any { it in deleteSet }) doc.reference to ids else null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }

        // Batch item + itemImage deletes (2 ops per item => chunk size <= 200 to stay well under 450 ops)
        unique.chunked(200).forEach { chunk ->
            try {
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.delete(itemsCollection(uid).document(id))
                    batch.delete(itemImagesCollection(uid).document(id))
                }
                batch.commit().await()
                succeeded.addAll(chunk)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, "users/$uid/items")
                // Fall back to individual deletes for this chunk so partial successes still stick
                chunk.forEach { id ->
                    try {
                        val single = db.batch()
                        single.delete(itemsCollection(uid).document(id))
                        single.delete(itemImagesCollection(uid).document(id))
                        single.commit().await()
                        succeeded.add(id)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        failed.add(id)
                    }
                }
            }
        }

        // Update linked photos in sequential batches <= 450 ops, removing only succeeded IDs
        if (succeeded.isNotEmpty() && photoDocs.isNotEmpty()) {
            val succeededSet = succeeded.toSet()
            photoDocs.chunked(450).forEach { chunk ->
                try {
                    val batch = db.batch()
                    chunk.forEach { (ref, origIds) ->
                        val remaining = origIds.filterNot { it in succeededSet }
                        if (remaining.size != origIds.size) {
                            batch.update(
                                ref,
                                mapOf(
                                    "itemIds" to remaining,
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                ),
                            )
                        }
                    }
                    batch.commit().await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Photo cleanup is secondary; items are already deleted
                }
            }
        }

        return BulkDeleteResult(succeededIds = succeeded, failedIds = failed)
    }

    suspend fun bulkDeleteLooks(lookIds: List<String>): BulkDeleteResult {
        val unique = lookIds.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) return BulkDeleteResult(emptyList(), emptyList())
        val uid = try {
            requireUserId()
        } catch (_: Exception) {
            return BulkDeleteResult(emptyList(), unique)
        }

        val succeeded = mutableListOf<String>()
        val failed = mutableListOf<String>()
        val col = looksCollection(uid)

        unique.chunked(450).forEach { chunk ->
            try {
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(col.document(id)) }
                batch.commit().await()
                succeeded.addAll(chunk)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, "users/$uid/looks")
                chunk.forEach { id ->
                    try {
                        col.document(id).delete().await()
                        succeeded.add(id)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        failed.add(id)
                    }
                }
            }
        }
        return BulkDeleteResult(succeededIds = succeeded, failedIds = failed)
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docsToDelete = buildList {
                addAll(itemsCollection(uid).get().await().documents)
                addAll(itemImagesCollection(uid).get().await().documents)
                addAll(photosCollection(uid).get().await().documents)
                addAll(looksCollection(uid).get().await().documents)
                addAll(sourcePhotosCollection(uid).get().await().documents)
                addAll(usageCollection(uid).get().await().documents)
            }
            docsToDelete.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            runCatching { styleProfileDoc(uid).delete().await() }
            profileDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
