package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.core.content.edit
import androidx.core.graphics.scale
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiStylistService
import com.example.data.AiUsageHelper
import com.example.data.AppTab
import com.example.data.BOOP_LINES
import com.example.data.CATEGORIES
import com.example.data.ClosetRepository
import com.example.data.ClothingItem
import com.example.data.CutoutStatus
import com.example.data.DeferredPhotoQueueStore
import com.example.data.DetectedPiece
import com.example.data.FavoriteSort
import com.example.data.GeneratedOutfit
import com.example.data.ImageUtils
import com.example.data.ItemImage
import com.example.data.LocalImageCache
import com.example.data.MannequinRenderer
import com.example.data.NewBuySuggestion
import com.example.data.OnDeviceCutoutEngine
import com.example.data.OutfitSort
import com.example.data.PerMinuteRateLimitException
import com.example.data.PhotoQueueItem
import com.example.data.PhotoQueueStage
import com.example.data.RateLimitExhaustedException
import com.example.data.RenderClient
import com.example.data.ReviewPieceCard
import com.example.data.SavedLook
import com.example.data.SharedDailyLimitException
import com.example.data.StyleProfile
import com.example.data.StylistMeta
import com.example.data.SuggestionFilter
import com.example.data.ToastMessage
import com.example.data.ToastType
import com.example.data.UiState
import com.example.data.UsageKind
import com.example.data.UsageLimits
import com.example.data.UserDailyLimitException
import com.example.data.UserProfile
import com.example.data.UserUsage
import com.example.data.WardrobeAccessorySubFilter
import com.example.data.WardrobeCategoryTab
import com.example.data.WardrobeFilterChip
import com.example.data.WardrobePhoto
import com.example.data.WardrobeSection
import com.example.data.WardrobeSort
import com.example.data.WardrobeWearFilter
import com.example.data.WorthAdding
import com.example.data.cleanItemName
import com.example.data.cleanTagsFromCsv
import com.example.data.outfitKey
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class StudioRenderUndo(
    val itemId: String,
    val previousCutoutDataUrl: String,
    val previousThumbDataUrl: String,
    val previousLightness: Float,
)

class ClosetViewModel(
    application: Application,
    private val repository: ClosetRepository,
    private val aiService: AiStylistService = AiStylistService(),
) : AndroidViewModel(application) {

    val imageCache = LocalImageCache(application)
    private val cutoutEngine = OnDeviceCutoutEngine(application)
    private val deferredQueueStore = DeferredPhotoQueueStore(application)
    private val prefs = application.getSharedPreferences("closet_stylist_prefs", Context.MODE_PRIVATE)

    // Active tab & filters
    private val _currentTab = MutableStateFlow(AppTab.TODAY)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _wardrobeFilterChip = MutableStateFlow(WardrobeFilterChip.ALL)
    val wardrobeFilterChip: StateFlow<WardrobeFilterChip> = _wardrobeFilterChip.asStateFlow()

    private val _wardrobeCategoryTab = MutableStateFlow(WardrobeCategoryTab.ALL)
    val wardrobeCategoryTab: StateFlow<WardrobeCategoryTab> = _wardrobeCategoryTab.asStateFlow()

    private val _wardrobeAccessorySubFilter = MutableStateFlow(WardrobeAccessorySubFilter.ALL)
    val wardrobeAccessorySubFilter: StateFlow<WardrobeAccessorySubFilter> = _wardrobeAccessorySubFilter.asStateFlow()

    private val _wardrobeColourFilter = MutableStateFlow<String?>(null)
    val wardrobeColourFilter: StateFlow<String?> = _wardrobeColourFilter.asStateFlow()

    private val _wardrobePatternFilter = MutableStateFlow<String?>(null)
    val wardrobePatternFilter: StateFlow<String?> = _wardrobePatternFilter.asStateFlow()

    private val _wardrobeWearFilter = MutableStateFlow(WardrobeWearFilter.ALL)
    val wardrobeWearFilter: StateFlow<WardrobeWearFilter> = _wardrobeWearFilter.asStateFlow()

    private val _outfitOccasionFilter = MutableStateFlow<String?>(null)
    val outfitOccasionFilter: StateFlow<String?> = _outfitOccasionFilter.asStateFlow()

    private val _wardrobeSearch = MutableStateFlow("")
    val wardrobeSearch: StateFlow<String> = _wardrobeSearch.asStateFlow()

    private val _wardrobeSection = MutableStateFlow(WardrobeSection.ITEMS)
    val wardrobeSection: StateFlow<WardrobeSection> = _wardrobeSection.asStateFlow()

    private val _wardrobeSort = MutableStateFlow(WardrobeSort.MOST_RECENT)
    val wardrobeSort: StateFlow<WardrobeSort> = _wardrobeSort.asStateFlow()

    private val _outfitSort = MutableStateFlow(OutfitSort.MOST_RECENT)
    val outfitSort: StateFlow<OutfitSort> = _outfitSort.asStateFlow()

    private val _favoriteSort = MutableStateFlow(FavoriteSort.RECENTLY_FAVORITED)
    val favoriteSort: StateFlow<FavoriteSort> = _favoriteSort.asStateFlow()

    private val _wardrobeListView = MutableStateFlow(false)
    val wardrobeListView: StateFlow<Boolean> = _wardrobeListView.asStateFlow()

    // Multi-select state (Wardrobe Items / Outfits / Favorites)
    private val _isSelecting = MutableStateFlow(false)
    val isSelecting: StateFlow<Boolean> = _isSelecting.asStateFlow()

    private val _selectedItemIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedItemIds: StateFlow<Set<String>> = _selectedItemIds.asStateFlow()

    private val _selectedLookIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedLookIds: StateFlow<Set<String>> = _selectedLookIds.asStateFlow()

    // Pending undoable deletions (hidden immediately, committed after 5s window)
    private val _pendingDeleteItemIds = MutableStateFlow<Set<String>>(emptySet())
    val pendingDeleteItemIds: StateFlow<Set<String>> = _pendingDeleteItemIds.asStateFlow()

    private val _pendingDeleteLookIds = MutableStateFlow<Set<String>>(emptySet())
    val pendingDeleteLookIds: StateFlow<Set<String>> = _pendingDeleteLookIds.asStateFlow()

    private var pendingDeleteItemsJob: Job? = null
    private var pendingDeleteLooksJob: Job? = null

    // Shared daily AI limit notice (if Gemini itself returns RPD 429)
    private val _sharedDailyLimitMessage = MutableStateFlow<String?>(null)
    val sharedDailyLimitMessage: StateFlow<String?> = _sharedDailyLimitMessage.asStateFlow()

    // Deferred queue auto-resume prompt / state
    private val _hasDeferredPhotosWaiting = MutableStateFlow(deferredQueueStore.load() != null)
    val hasDeferredPhotosWaiting: StateFlow<Boolean> = _hasDeferredPhotosWaiting.asStateFlow()

    private val _requiredPieceId = MutableStateFlow<String?>(null)
    val requiredPieceId: StateFlow<String?> = _requiredPieceId.asStateFlow()

    // Stylist state
    private val _occasion = MutableStateFlow("Office")
    val occasion: StateFlow<String> = _occasion.asStateFlow()

    private val _weather = MutableStateFlow<String?>(null)
    val weather: StateFlow<String?> = _weather.asStateFlow()
    private var weatherPromptText: String? = null

    private val _notes = MutableStateFlow("")
    val notes: StateFlow<String> = _notes.asStateFlow()

    private val _outfits = MutableStateFlow<List<GeneratedOutfit>>(emptyList())
    val outfits: StateFlow<List<GeneratedOutfit>> = _outfits.asStateFlow()

    private val _worthAdding = MutableStateFlow<WorthAdding?>(null)
    val worthAdding: StateFlow<WorthAdding?> = _worthAdding.asStateFlow()

    private val _includeNewBuys = MutableStateFlow(false)
    val includeNewBuys: StateFlow<Boolean> = _includeNewBuys.asStateFlow()

    private val _newBuys = MutableStateFlow<List<NewBuySuggestion>>(emptyList())
    val newBuys: StateFlow<List<NewBuySuggestion>> = _newBuys.asStateFlow()

    private val _meta = MutableStateFlow<StylistMeta?>(null)
    val meta: StateFlow<StylistMeta?> = _meta.asStateFlow()

    private val _stylistLoading = MutableStateFlow(false)
    val stylistLoading: StateFlow<Boolean> = _stylistLoading.asStateFlow()

    private val _regeneratingIndex = MutableStateFlow<Int?>(null)
    val regeneratingIndex: StateFlow<Int?> = _regeneratingIndex.asStateFlow()

    private val _savingOutfitKey = MutableStateFlow<String?>(null)
    val savingOutfitKey: StateFlow<String?> = _savingOutfitKey.asStateFlow()

    private val _boopLine = MutableStateFlow<String?>(null)
    val boopLine: StateFlow<String?> = _boopLine.asStateFlow()
    private var boopIndex = 0

    private val _addingSample = MutableStateFlow(false)
    val addingSample: StateFlow<Boolean> = _addingSample.asStateFlow()

    // Free Cloudflare Worker mannequin render toggle
    private val _studioRendersEnabled = MutableStateFlow(true)
    val studioRendersEnabled: StateFlow<Boolean> = _studioRendersEnabled.asStateFlow()

    private val _itemProcessingId = MutableStateFlow<String?>(null)
    val itemProcessingId: StateFlow<String?> = _itemProcessingId.asStateFlow()

    private val _studioRenderUndo = MutableStateFlow<StudioRenderUndo?>(null)
    val studioRenderUndo: StateFlow<StudioRenderUndo?> = _studioRenderUndo.asStateFlow()

    // Sequential photo queue pipeline
    private val _photoQueue = MutableStateFlow<List<PhotoQueueItem>>(emptyList())
    val photoQueue: StateFlow<List<PhotoQueueItem>> = _photoQueue.asStateFlow()
    private var queueJob: Job? = null
    private var queueAddedCount = 0
    private var queueLinkedCount = 0
    private var queueTotalAtBatchStart = 0

    // Blank manual item creation card inside Add sheet
    private val _showBlankCardForm = MutableStateFlow(false)
    val showBlankCardForm: StateFlow<Boolean> = _showBlankCardForm.asStateFlow()

    // Scroll trigger
    private val _scrollToResultsTick = MutableStateFlow(0)
    val scrollToResultsTick: StateFlow<Int> = _scrollToResultsTick.asStateFlow()

    // Connectivity
    private val _isOnline = MutableStateFlow(checkIsOnline(application))
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    // Toasts
    private val _toast = MutableStateFlow<ToastMessage?>(null)
    val toast: StateFlow<ToastMessage?> = _toast.asStateFlow()
    private var toastSeq = 0L

    // Real-time Firestore flows
    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile()
        .map<UserProfile?, UiState<UserProfile?>> { prof -> UiState.Success(prof) }
        .catch { error -> unwrapUiStateError(error, "Couldn't load profile.") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val styleProfileState: StateFlow<UiState<StyleProfile?>> = repository.observeStyleProfile()
        .map<StyleProfile?, UiState<StyleProfile?>> { prof -> UiState.Success(prof) }
        .catch { error -> unwrapUiStateError(error, "Couldn't load style profile.") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val itemsState: StateFlow<UiState<List<ClothingItem>>> = repository.observeItems()
        .map<List<ClothingItem>, UiState<List<ClothingItem>>> { UiState.Success(it) }
        .catch { error -> unwrapUiStateError(error, "Your wardrobe couldn't be loaded.") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val looksState: StateFlow<UiState<List<SavedLook>>> = repository.observeLooks()
        .map<List<SavedLook>, UiState<List<SavedLook>>> { UiState.Success(it) }
        .catch { error -> unwrapUiStateError(error, "Your looks couldn't be loaded.") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val photosState: StateFlow<UiState<List<WardrobePhoto>>> = repository.observePhotos()
        .map<List<WardrobePhoto>, UiState<List<WardrobePhoto>>> { UiState.Success(it) }
        .catch { error -> unwrapUiStateError(error, "Couldn't load photos.") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _currentDayKey = MutableStateFlow(AiUsageHelper.currentPacificDayKey())
    val currentDayKey: StateFlow<String> = _currentDayKey.asStateFlow()

    val usageLimits: StateFlow<UsageLimits> = repository.observeUsageLimits()
        .catch { emit(UsageLimits()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UsageLimits())

    val todayUsage: StateFlow<UserUsage> = repository.observeTodayUsage(AiUsageHelper.currentPacificDayKey())
        .catch { emit(UserUsage(dayKey = _currentDayKey.value)) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            UserUsage(dayKey = _currentDayKey.value),
        )

    /**
     * QA-06: each Momo voice session uses one styling request, so voice chat can't drain the
     * shared Gemini quota without limit. Returns a failure carrying a user-facing message.
     */
    suspend fun reserveVoiceSession(): Result<Unit> {
        val res = repository.incrementUsageOrThrow(UsageKind.STYLE, AiUsageHelper.currentPacificDayKey())
        if (res.isSuccess) return Result.success(Unit)
        val err = res.exceptionOrNull()
        val message = if (err is UserDailyLimitException) {
            err.message ?: "That's all the styling for today. Momo is back tomorrow."
        } else {
            "Couldn't check your daily limit. Check your connection and try again."
        }
        return Result.failure(IllegalStateException(message))
    }

    fun isCurrentUserExempt(limits: UsageLimits = usageLimits.value): Boolean {
        val uid = Firebase.auth.currentUser?.uid ?: return false
        return uid in limits.exemptUids
    }

    fun styleRemaining(
        limits: UsageLimits = usageLimits.value,
        usage: UserUsage = todayUsage.value,
    ): Int {
        if (isCurrentUserExempt(limits)) return Int.MAX_VALUE
        return (limits.styleDaily - usage.style).coerceAtLeast(0)
    }

    fun tagRemaining(
        limits: UsageLimits = usageLimits.value,
        usage: UserUsage = todayUsage.value,
    ): Int {
        if (isCurrentUserExempt(limits)) return Int.MAX_VALUE
        return (limits.tagDaily - usage.tag).coerceAtLeast(0)
    }

    fun resetTimeLabel(): String = AiUsageHelper.formatLocalResetTime()

    private suspend fun <T> kotlinx.coroutines.flow.FlowCollector<UiState<T>>.unwrapUiStateError(
        error: Throwable,
        fallback: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(UiState.Error((firestoreError ?: error).message ?: fallback))
    }

    private val connectivityManager =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { _isOnline.value = true }
        override fun onLost(network: Network) { _isOnline.value = checkIsOnline(getApplication()) }
    }

    init {
        runCatching { connectivityManager.registerDefaultNetworkCallback(networkCallback) }
        viewModelScope.launch {
            repository.ensureProfileExists()
            repository.pruneOldUsageDocs(AiUsageHelper.USAGE_RETENTION_DAYS)
            checkDeferredPhotoQueueOnStart()
        }
    }

    private fun checkDeferredPhotoQueueOnStart() {
        val todayKey = AiUsageHelper.currentPacificDayKey()
        _currentDayKey.value = todayKey
        val urisToResume = deferredQueueStore.shouldAutoResume(todayKey)
        if (!urisToResume.isNullOrEmpty()) {
            deferredQueueStore.clear()
            _hasDeferredPhotosWaiting.value = false
            enqueuePhotoUris(urisToResume)
            showToast(
                "Resuming ${urisToResume.size} saved ${if (urisToResume.size == 1) "photo" else "photos"} from yesterday",
                ToastType.INFO,
            )
        } else {
            _hasDeferredPhotosWaiting.value = deferredQueueStore.load() != null
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
    }

    private fun checkIsOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun loadItemImageDoc(itemId: String): ItemImage? = repository.fetchItemImage(itemId)

    fun showToast(
        text: String,
        type: ToastType = ToastType.INFO,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
        durationMs: Long = 2800L,
    ) {
        val id = ++toastSeq
        _toast.value = ToastMessage(
            id = id,
            text = text,
            type = type,
            actionLabel = actionLabel,
            onAction = onAction,
            durationMs = durationMs,
        )
        viewModelScope.launch {
            delay(durationMs)
            if (_toast.value?.id == id) _toast.value = null
        }
    }

    fun dismissToast() { _toast.value = null }

    fun selectTab(tab: AppTab) {
        if (tab == AppTab.LOOKS) {
            // Looks tab opens Wardrobe with Outfits view selected (§4)
            _wardrobeSection.value = WardrobeSection.OUTFITS
            _currentTab.value = AppTab.WARDROBE
        } else {
            _currentTab.value = tab
        }
    }

    fun setWardrobeFilterChip(chip: WardrobeFilterChip) { _wardrobeFilterChip.value = chip }

    fun setWardrobeCategoryTab(tab: WardrobeCategoryTab) {
        _wardrobeCategoryTab.value = tab
        if (tab != WardrobeCategoryTab.ACCESSORIES) {
            _wardrobeAccessorySubFilter.value = WardrobeAccessorySubFilter.ALL
        }
    }

    fun setWardrobeAccessorySubFilter(sub: WardrobeAccessorySubFilter) {
        _wardrobeAccessorySubFilter.value = sub
    }

    fun setWardrobeColourFilter(colour: String?) {
        _wardrobeColourFilter.value = if (_wardrobeColourFilter.value.equals(colour, ignoreCase = true)) null else colour
    }

    fun setWardrobePatternFilter(pattern: String?) {
        _wardrobePatternFilter.value = if (_wardrobePatternFilter.value.equals(pattern, ignoreCase = true)) null else pattern
    }

    fun setWardrobeWearFilter(filter: WardrobeWearFilter) {
        _wardrobeWearFilter.value = filter
    }

    fun setOutfitOccasionFilter(occasion: String?) {
        _outfitOccasionFilter.value = if (_outfitOccasionFilter.value == occasion) null else occasion
    }

    fun setWardrobeSort(sort: WardrobeSort) {
        _wardrobeSort.value = sort
    }

    fun clearWardrobeFilters() {
        _wardrobeCategoryTab.value = WardrobeCategoryTab.ALL
        _wardrobeAccessorySubFilter.value = WardrobeAccessorySubFilter.ALL
        _wardrobeFilterChip.value = WardrobeFilterChip.ALL
        _wardrobeColourFilter.value = null
        _wardrobePatternFilter.value = null
        _wardrobeWearFilter.value = WardrobeWearFilter.ALL
        _outfitOccasionFilter.value = null
        _wardrobeSearch.value = ""
    }

    fun setWardrobeSearch(query: String) { _wardrobeSearch.value = query }
    fun setWardrobeSection(section: WardrobeSection) {
        if (_wardrobeSection.value != section) {
            exitSelectionMode()
        }
        _wardrobeSection.value = section
    }

    fun openFavoritesSection() {
        exitSelectionMode()
        _wardrobeSection.value = WardrobeSection.FAVORITES
        _currentTab.value = AppTab.WARDROBE
    }

    fun cycleWardrobeSort() {
        val values = WardrobeSort.entries
        _wardrobeSort.value = values[(values.indexOf(_wardrobeSort.value) + 1) % values.size]
    }

    fun cycleOutfitSort() {
        val values = OutfitSort.entries
        _outfitSort.value = values[(values.indexOf(_outfitSort.value) + 1) % values.size]
    }

    fun cycleFavoriteSort() {
        val values = FavoriteSort.entries
        _favoriteSort.value = values[(values.indexOf(_favoriteSort.value) + 1) % values.size]
    }

    fun toggleWardrobeListView() { _wardrobeListView.value = !_wardrobeListView.value }

    // ---- Multi-select actions ----

    fun enterSelectionMode() {
        _isSelecting.value = true
    }

    fun exitSelectionMode() {
        _isSelecting.value = false
        _selectedItemIds.value = emptySet()
        _selectedLookIds.value = emptySet()
    }

    fun toggleItemSelected(itemId: String) {
        _isSelecting.value = true
        _selectedItemIds.update { set -> if (itemId in set) set - itemId else set + itemId }
    }

    fun selectItemId(itemId: String) {
        _isSelecting.value = true
        _selectedItemIds.update { it + itemId }
    }

    fun setItemsSelectedBatch(visibleIds: List<String>, selectAll: Boolean) {
        _isSelecting.value = true
        _selectedItemIds.value = if (selectAll) visibleIds.toSet() else emptySet()
    }

    fun toggleLookSelected(lookId: String) {
        _isSelecting.value = true
        _selectedLookIds.update { set -> if (lookId in set) set - lookId else set + lookId }
    }

    fun setLooksSelectedBatch(visibleIds: List<String>, selectAll: Boolean) {
        _isSelecting.value = true
        _selectedLookIds.value = if (selectAll) visibleIds.toSet() else emptySet()
    }

    fun scheduleBulkDeleteItems(ids: Set<String>) {
        if (ids.isEmpty()) return
        val count = ids.size
        // Cancel any previously pending item deletion by committing it first
        val prevPending = _pendingDeleteItemIds.value
        pendingDeleteItemsJob?.cancel()
        if (prevPending.isNotEmpty()) {
            viewModelScope.launch { commitBulkDeleteItems(prevPending) }
        }

        _pendingDeleteItemIds.value = ids
        exitSelectionMode()

        val label = if (count == 1) "1 deleted" else "$count deleted"
        showToast(
            text = label,
            type = ToastType.INFO,
            actionLabel = "Undo",
            onAction = {
                pendingDeleteItemsJob?.cancel()
                pendingDeleteItemsJob = null
                _pendingDeleteItemIds.value = emptySet()
                showToast("Restored", ToastType.INFO)
            },
            durationMs = 5_000L,
        )

        pendingDeleteItemsJob = viewModelScope.launch {
            delay(5_000L)
            val toDelete = _pendingDeleteItemIds.value
            if (toDelete.isEmpty()) return@launch
            _pendingDeleteItemIds.value = emptySet()
            commitBulkDeleteItems(toDelete)
        }
    }

    private suspend fun commitBulkDeleteItems(ids: Set<String>) {
        val result = repository.bulkDeleteItems(ids.toList())
        result.succeededIds.forEach { id ->
            imageCache.removeItemImages(id)
            if (_requiredPieceId.value == id) _requiredPieceId.value = null
        }
        if (result.failedIds.isNotEmpty()) {
            _wardrobeSection.value = WardrobeSection.ITEMS
            _selectedItemIds.value = result.failedIds.toSet()
            _isSelecting.value = true
            showToast("Couldn't delete everything. ${result.failedIds.size} left.", ToastType.ERROR)
        }
    }

    fun scheduleBulkDeleteLooks(ids: Set<String>) {
        if (ids.isEmpty()) return
        val count = ids.size
        val prevPending = _pendingDeleteLookIds.value
        pendingDeleteLooksJob?.cancel()
        if (prevPending.isNotEmpty()) {
            viewModelScope.launch { commitBulkDeleteLooks(prevPending) }
        }

        _pendingDeleteLookIds.value = ids
        exitSelectionMode()

        val label = if (count == 1) "1 deleted" else "$count deleted"
        showToast(
            text = label,
            type = ToastType.INFO,
            actionLabel = "Undo",
            onAction = {
                pendingDeleteLooksJob?.cancel()
                pendingDeleteLooksJob = null
                _pendingDeleteLookIds.value = emptySet()
                showToast("Restored", ToastType.INFO)
            },
            durationMs = 5_000L,
        )

        pendingDeleteLooksJob = viewModelScope.launch {
            delay(5_000L)
            val toDelete = _pendingDeleteLookIds.value
            if (toDelete.isEmpty()) return@launch
            _pendingDeleteLookIds.value = emptySet()
            commitBulkDeleteLooks(toDelete)
        }
    }

    private suspend fun commitBulkDeleteLooks(ids: Set<String>) {
        val result = repository.bulkDeleteLooks(ids.toList())
        if (result.failedIds.isNotEmpty()) {
            _selectedLookIds.value = result.failedIds.toSet()
            _isSelecting.value = true
            showToast("Couldn't delete everything. ${result.failedIds.size} left.", ToastType.ERROR)
        }
    }

    fun bulkSetLooksFavorite(ids: Set<String>, favorite: Boolean) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.bulkSetLooksFavorite(ids.toList(), favorite)
                .onSuccess {
                    showToast(
                        if (favorite) "Added to Favorites" else "Removed from Favorites",
                        ToastType.SUCCESS,
                    )
                    exitSelectionMode()
                }
                .onFailure {
                    showToast("Couldn't update favorites. Please try again.", ToastType.ERROR)
                }
        }
    }

    fun setOccasion(value: String) {
        if (_occasion.value != value) {
            _occasion.value = value
            _boopLine.value = null
        }
    }

    fun toggleWeather(value: String) {
        _weather.value = if (_weather.value == value) null else value
        weatherPromptText = _weather.value
        _boopLine.value = null
    }

    fun setLiveWeather(displaySummary: String?, promptDetails: String?) {
        _weather.value = displaySummary
        weatherPromptText = promptDetails ?: displaySummary
    }

    fun setNotes(value: String) { _notes.value = value.take(300) }

    fun setIncludeNewBuys(include: Boolean) {
        _includeNewBuys.value = include
    }

    fun styleAroundPiece(itemId: String) {
        _requiredPieceId.value = itemId
        _currentTab.value = AppTab.TODAY
        _boopLine.value = null
    }

    fun remixLook(look: SavedLook) {
        val firstId = look.itemIds.firstOrNull()
        _requiredPieceId.value = firstId
        _occasion.value = look.occasion
        _weather.value = look.weather.ifBlank { null }
        weatherPromptText = _weather.value
        _notes.value = "Remix this look: ${look.title}"
        _currentTab.value = AppTab.TODAY
        _boopLine.value = "Let's remix ${look.title}!"
    }

    fun clearRequiredPiece() {
        _requiredPieceId.value = null
        _boopLine.value = null
    }

    fun boopMomo() {
        _boopLine.value = BOOP_LINES[boopIndex % BOOP_LINES.size]
        boopIndex++
    }

    fun currentItemsList(): List<ClothingItem> = (itemsState.value as? UiState.Success)?.data.orEmpty()
    fun currentLooksList(): List<SavedLook> = (looksState.value as? UiState.Success)?.data.orEmpty()
    fun currentPhotosList(): List<WardrobePhoto> = (photosState.value as? UiState.Success)?.data.orEmpty()
    fun currentProfile(): UserProfile? = (profileState.value as? UiState.Success)?.data
    fun currentStyleProfile(): StyleProfile? = (styleProfileState.value as? UiState.Success)?.data

    fun saveStyleProfile(
        profile: StyleProfile,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val res = repository.saveStyleProfile(profile.copy(surveyCompleted = true))
            if (res.isSuccess) {
                onComplete(true)
            } else {
                showToast("Couldn't save your style profile. Try again.", ToastType.ERROR)
                onComplete(false)
            }
        }
    }

    fun savedLookIdForOutfit(outfit: GeneratedOutfit): String? {
        val targetKey = outfitKey(outfit.itemIds)
        return currentLooksList().firstOrNull { outfitKey(it.itemIds) == targetKey }?.id
    }

    fun savedLookForOutfit(outfit: GeneratedOutfit): SavedLook? {
        val targetKey = outfitKey(outfit.itemIds)
        return currentLooksList().firstOrNull { outfitKey(it.itemIds) == targetKey }
    }

    fun setStudioRendersEnabled(enabled: Boolean) {
        _studioRendersEnabled.value = enabled
        prefs.edit { putBoolean(KEY_STUDIO_RENDERS, enabled) }
        viewModelScope.launch {
            repository.saveStudioRendersEnabled(enabled)
                .onFailure { showToast("Saved locally; couldn't sync setting.", ToastType.INFO) }
        }
    }

    // ---- Stylist actions ----

    fun styleMe() {
        if (!_isOnline.value) {
            showToast("The stylist couldn't be reached. Check your connection and try again.", ToastType.ERROR)
            return
        }
        val items = currentItemsList()
        if (itemsState.value is UiState.Error) {
            showToast("I couldn't open your wardrobe. Please try again.", ToastType.ERROR)
            return
        }
        if (styleRemaining() <= 0) {
            val resetTime = resetTimeLabel()
            showToast("That's all the styling for today. I'll be fresh again at $resetTime.", ToastType.INFO)
            return
        }
        val currentOccasion = _occasion.value
        val currentWeather = _weather.value
        val currentWeatherForPrompt = weatherPromptText ?: currentWeather
        val currentNotes = _notes.value
        val reqId = _requiredPieceId.value
        val profile = currentProfile()
        val styleProf = currentStyleProfile()
        val recentLooks = currentLooksList()
        val useNewBuys = _includeNewBuys.value

        _stylistLoading.value = true
        _boopLine.value = null
        _sharedDailyLimitMessage.value = null
        _scrollToResultsTick.value += 1

        viewModelScope.launch {
            val result = aiService.suggestOutfits(
                items = items,
                savedLooks = recentLooks,
                occasion = currentOccasion,
                weather = currentWeatherForPrompt,
                notes = currentNotes,
                nickname = profile?.nickname.orEmpty(),
                styleNotes = profile?.styleNotes.orEmpty(),
                count = 3,
                requiredItemId = reqId,
                styleProfilePrompt = styleProf?.toStylistPromptBlock().orEmpty(),
                includeNewBuys = useNewBuys,
                budgetHint = styleProf?.budget.orEmpty(),
            )
            _stylistLoading.value = false
            result.onSuccess { res ->
                _meta.value = StylistMeta(occasion = currentOccasion, weather = currentWeather)
                _outfits.value = res.outfits
                _worthAdding.value = if (useNewBuys) null else res.worthAdding
                _newBuys.value = if (useNewBuys) res.newBuys else emptyList()
                _boopLine.value = null
                // Count against daily styling quota ONLY after a valid outfit response succeeds.
                repository.incrementUsageOrThrow(UsageKind.STYLE, AiUsageHelper.currentPacificDayKey())
            }.onFailure { err ->
                if (err is SharedDailyLimitException) {
                    _sharedDailyLimitMessage.value = err.message
                }
                showToast(err.message ?: "The stylist couldn't finish that. Please try again.", ToastType.ERROR)
            }
        }
    }

    fun tryAnother(index: Int) {
        if (!_isOnline.value) {
            showToast("The stylist couldn't be reached. Check your connection and try again.", ToastType.ERROR)
            return
        }
        if (_regeneratingIndex.value != null || _stylistLoading.value) return
        if (styleRemaining() <= 0) {
            val resetTime = resetTimeLabel()
            showToast("That's all the styling for today. I'll be fresh again at $resetTime.", ToastType.INFO)
            return
        }
        val currentList = _outfits.value
        if (index !in currentList.indices) return
        val activeMeta = _meta.value ?: StylistMeta(_occasion.value, _weather.value)
        val items = currentItemsList()
        val profile = currentProfile()
        val styleProf = currentStyleProfile()
        val recentLooks = currentLooksList()
        val avoid = currentList.map { it.title to it.itemIds }

        _regeneratingIndex.value = index
        viewModelScope.launch {
            val result = aiService.suggestOutfits(
                items = items,
                savedLooks = recentLooks,
                occasion = activeMeta.occasion,
                weather = weatherPromptText ?: activeMeta.weather,
                notes = _notes.value,
                nickname = profile?.nickname.orEmpty(),
                styleNotes = profile?.styleNotes.orEmpty(),
                count = 1,
                requiredItemId = _requiredPieceId.value,
                avoidLists = avoid,
                styleProfilePrompt = styleProf?.toStylistPromptBlock().orEmpty(),
                includeNewBuys = false,
                budgetHint = styleProf?.budget.orEmpty(),
            )
            _regeneratingIndex.value = null
            result.onSuccess { res ->
                val replacement = res.outfits.firstOrNull() ?: return@onSuccess
                val updatedOutfits = currentList.toMutableList().apply { if (index in indices) this[index] = replacement }
                _outfits.value = updatedOutfits
                val outfitIds = updatedOutfits.flatMap { it.itemIds }.toSet()
                if (_includeNewBuys.value) {
                    _worthAdding.value = null
                    _newBuys.value = SuggestionFilter.filterNewBuys(
                        candidates = _newBuys.value,
                        ownedItems = items,
                        outfitItemIds = outfitIds,
                        maxCount = 3,
                    )
                } else {
                    _newBuys.value = emptyList()
                    _worthAdding.value = SuggestionFilter.filterWorthAdding(
                        worthAdding = _worthAdding.value,
                        ownedItems = items,
                        outfitItemIds = outfitIds,
                    )
                }
                // Count against daily styling quota ONLY after a valid outfit response succeeds.
                repository.incrementUsageOrThrow(UsageKind.STYLE, AiUsageHelper.currentPacificDayKey())
            }.onFailure { err ->
                if (err is SharedDailyLimitException) {
                    _sharedDailyLimitMessage.value = err.message
                }
                showToast(err.message ?: "The stylist couldn't finish that. Please try again.", ToastType.ERROR)
            }
        }
    }

    fun toggleSaveOutfit(outfit: GeneratedOutfit, forceRemoveFavorite: Boolean = false) {
        val key = outfitKey(outfit.itemIds)
        if (_savingOutfitKey.value == key) return
        val existingLook = savedLookForOutfit(outfit)
        if (existingLook != null && existingLook.favorite && !forceRemoveFavorite) {
            // Caller should show confirmation dialog ("Remove from Favorites and Looks?")
            return
        }
        _savingOutfitKey.value = key

        viewModelScope.launch {
            if (existingLook != null) {
                repository.deleteLook(existingLook.id)
                    .onSuccess { showToast("Removed from Outfits", ToastType.INFO) }
                    .onFailure { showToast("Couldn't update your saved outfits. Please try again.", ToastType.ERROR) }
            } else {
                val activeMeta = _meta.value ?: StylistMeta(_occasion.value, _weather.value)
                repository.saveLook(outfit, activeMeta.occasion, activeMeta.weather, favorite = false)
                    .onSuccess { showToast("Saved to Outfits", ToastType.SUCCESS) }
                    .onFailure { showToast("Couldn't update your saved outfits. Please try again.", ToastType.ERROR) }
            }
            _savingOutfitKey.value = null
        }
    }

    fun toggleFavoriteOutfit(outfit: GeneratedOutfit) {
        val key = outfitKey(outfit.itemIds)
        if (_savingOutfitKey.value == key) return
        val existingLook = savedLookForOutfit(outfit)
        _savingOutfitKey.value = key

        viewModelScope.launch {
            if (existingLook != null) {
                val nextFav = !existingLook.favorite
                repository.setLookFavorite(existingLook.id, nextFav)
                    .onSuccess {
                        showToast(
                            if (nextFav) "Added to Favorites" else "Removed from Favorites",
                            ToastType.SUCCESS,
                        )
                    }
                    .onFailure { showToast("Couldn't update Favorites. Please try again.", ToastType.ERROR) }
            } else {
                // Favoriting an unsaved Today outfit saves it as a look AND marks favorite=true in one write
                val activeMeta = _meta.value ?: StylistMeta(_occasion.value, _weather.value)
                repository.saveLook(outfit, activeMeta.occasion, activeMeta.weather, favorite = true)
                    .onSuccess { showToast("Added to Favorites", ToastType.SUCCESS) }
                    .onFailure { showToast("Couldn't update Favorites. Please try again.", ToastType.ERROR) }
            }
            _savingOutfitKey.value = null
        }
    }

    fun toggleFavoriteLook(look: SavedLook) {
        val nextFav = !look.favorite
        viewModelScope.launch {
            repository.setLookFavorite(look.id, nextFav)
                .onSuccess {
                    showToast(
                        if (nextFav) "Added to Favorites" else "Removed from Favorites",
                        ToastType.SUCCESS,
                    )
                }
                .onFailure { showToast("Couldn't update Favorites. Please try again.", ToastType.ERROR) }
        }
    }

    // ---- Wardrobe CRUD ----

    fun addSampleWardrobe() {
        if (_addingSample.value) return
        _addingSample.value = true
        viewModelScope.launch {
            repository.addSampleWardrobe()
                .onSuccess { showToast("Sample wardrobe added", ToastType.SUCCESS) }
                .onFailure { showToast("Couldn't add the sample wardrobe. Please try again.", ToastType.ERROR) }
            _addingSample.value = false
        }
    }

    fun removeSampleItems() {
        val sampleIds = currentItemsList().filter { it.sampleItem }.map { it.id }
        if (sampleIds.isEmpty()) return
        viewModelScope.launch {
            repository.removeSampleItems(sampleIds)
                .onSuccess {
                    sampleIds.forEach { imageCache.removeItemImages(it) }
                    showToast("Sample items removed", ToastType.SUCCESS)
                }
                .onFailure { showToast("Couldn't remove sample items. Please try again.", ToastType.ERROR) }
        }
    }

    fun saveManualItem(
        name: String,
        category: String,
        colour: String,
        tagsCsv: String,
        onDone: () -> Unit,
    ) {
        val safeName = cleanItemName(name)
        if (safeName.isBlank()) {
            showToast("Give this piece a name first.", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.addItemWithSplitImage(
                name = safeName,
                category = category,
                subtype = "",
                colour = colour,
                pattern = "solid",
                tags = cleanTagsFromCsv(tagsCsv, maxCount = 8),
                lightness = 0.5f,
                photoIds = emptyList(),
                cutoutDataUrl = null,
                thumbDataUrl = null,
            ).onSuccess {
                _showBlankCardForm.value = false
                showToast("Added to your wardrobe", ToastType.SUCCESS)
                onDone()
            }.onFailure {
                showToast("Couldn't save this piece. Please try again.", ToastType.ERROR)
            }
        }
    }

    fun openBlankCardForm() { _showBlankCardForm.value = true }
    fun closeBlankCardForm() { _showBlankCardForm.value = false }

    fun updateItem(
        itemId: String,
        name: String,
        category: String,
        colour: String,
        tagsCsv: String,
        onSuccess: () -> Unit = {},
    ) {
        val safeName = cleanItemName(name)
        if (safeName.isBlank()) {
            showToast("Give this piece a name.", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.updateItem(
                itemId = itemId,
                name = safeName,
                category = category,
                colour = colour,
                tags = cleanTagsFromCsv(tagsCsv, maxCount = 8),
            ).onSuccess {
                showToast("Saved", ToastType.SUCCESS)
                onSuccess()
            }.onFailure {
                showToast("Couldn't save your changes. Please try again.", ToastType.ERROR)
            }
        }
    }

    fun deleteItem(item: ClothingItem, onSuccess: () -> Unit) {
        viewModelScope.launch {
            repository.deleteItem(item)
                .onSuccess {
                    imageCache.removeItemImages(item.id)
                    if (_requiredPieceId.value == item.id) _requiredPieceId.value = null
                    showToast("Removed from your wardrobe", ToastType.SUCCESS)
                    onSuccess()
                }
                .onFailure {
                    showToast("Couldn't delete this piece. Please try again.", ToastType.ERROR)
                }
        }
    }

    fun deletePhoto(photoId: String) {
        viewModelScope.launch {
            repository.deletePhoto(photoId)
                .onSuccess {
                    imageCache.removePhoto(photoId)
                    showToast("Photo removed", ToastType.INFO)
                }
                .onFailure { showToast("Couldn't remove photo.", ToastType.ERROR) }
        }
    }

    fun deleteLook(lookId: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            repository.deleteLook(lookId)
                .onSuccess {
                    showToast("Outfit deleted", ToastType.SUCCESS)
                    onSuccess()
                }
                .onFailure { showToast("Couldn't delete this outfit. Please try again.", ToastType.ERROR) }
        }
    }

    fun saveCustomOutfit(
        title: String,
        occasion: String,
        itemIds: List<String>,
        onSuccess: () -> Unit,
    ) {
        val safeIds = itemIds.distinct()
        if (safeIds.size < 2) {
            showToast("Pick at least 2 pieces for an outfit.", ToastType.ERROR)
            return
        }
        val cleanTitle = title.trim().take(100).ifBlank { "Custom outfit" }
        val outfit = GeneratedOutfit(title = cleanTitle, itemIds = safeIds, why = "", tip = "")
        viewModelScope.launch {
            repository.saveLook(outfit, occasion, null)
                .onSuccess {
                    showToast("Outfit saved", ToastType.SUCCESS)
                    _wardrobeSection.value = WardrobeSection.OUTFITS
                    onSuccess()
                }
                .onFailure { showToast("Couldn't save outfit. Please try again.", ToastType.ERROR) }
        }
    }

    // ---- Item page image replacement / re-cut / optional Blaze studio render ----

    fun replaceItemImageFromUri(item: ClothingItem, uri: Uri) {
        if (_itemProcessingId.value != null) return
        _itemProcessingId.value = item.id
        viewModelScope.launch {
            try {
                val prepared = ImageUtils.preparePhoto(getApplication(), uri)
                val rawCutout = cutoutEngine.createCutout(
                    cropBitmap = prepared.analysisBitmap,
                    category = item.category,
                    subtype = item.subtype,
                    isFlatLay = true,
                )
                var usedFallback = false
                var fallbackMsg: String? = null
                val cutoutRes = rawCutout.getOrNull()?.let { cut ->
                    if (RenderClient.isConfigured) {
                        val rendered = MannequinRenderer.render(
                            cut, item.name, item.category, item.subtype, item.colour, item.pattern, item.tags,
                        )
                        if (rendered.isSuccess) {
                            rendered
                        } else {
                            usedFallback = true
                            fallbackMsg = rendered.exceptionOrNull()?.let { MannequinRenderer.errorMessage(it) }
                            rawCutout
                        }
                    } else {
                        rawCutout
                    }
                } ?: rawCutout
                cutoutRes.onSuccess { result ->
                    repository.replaceItemImage(
                        itemId = item.id,
                        currentVersion = item.imageVersion,
                        cutoutDataUrl = result.cutoutDataUrl,
                        thumbDataUrl = result.thumbDataUrl,
                        lightness = result.lightness,
                    ).onSuccess { newVersion ->
                        imageCache.putItemImages(
                            item.id,
                            newVersion,
                            result.cutoutDataUrl,
                            result.thumbDataUrl,
                            result.cutoutBitmap,
                        )
                        val msg = if (usedFallback && !fallbackMsg.isNullOrBlank()) {
                            "Saved on-device cutout ($fallbackMsg)"
                        } else {
                            "Image updated"
                        }
                        showToast(msg, if (usedFallback) ToastType.INFO else ToastType.SUCCESS)
                    }.onFailure {
                        showToast("Couldn't save new image.", ToastType.ERROR)
                    }
                }.onFailure { err ->
                    showToast(err.message?.ifBlank { null } ?: "Couldn't cut out that photo cleanly.", ToastType.ERROR)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                showToast("Couldn't read that image.", ToastType.ERROR)
            } finally {
                _itemProcessingId.value = null
            }
        }
    }

    fun recutItemFromPhoto(item: ClothingItem, photo: WardrobePhoto) {
        if (_itemProcessingId.value != null) return
        _itemProcessingId.value = item.id
        viewModelScope.launch {
            try {
                val bmp = imageCache.getOrDecodePhoto(photo.id, photo.thumb)
                if (bmp == null) {
                    showToast("Couldn't load photo.", ToastType.ERROR)
                    return@launch
                }
                val box = parseBoxesJson(photo.boxesJson).firstOrNull { it.itemId == item.id }?.box2d
                val crop = if (box != null) ImageUtils.cropNormalizedBox(bmp, box, 0.08f) else bmp
                val rawCutout = cutoutEngine.createCutout(
                    cropBitmap = crop,
                    category = item.category,
                    subtype = item.subtype,
                    isFlatLay = false,
                )
                var renderedMannequin = false
                var usedFallback = false
                var fallbackMsg: String? = null
                val rendered = rawCutout.getOrNull()?.let { cut ->
                    if (RenderClient.isConfigured) {
                        val r = MannequinRenderer.render(
                            cut, item.name, item.category, item.subtype, item.colour, item.pattern, item.tags,
                        )
                        if (r.isSuccess) {
                            renderedMannequin = true
                            r
                        } else {
                            usedFallback = true
                            fallbackMsg = r.exceptionOrNull()?.let { MannequinRenderer.errorMessage(it) }
                            rawCutout
                        }
                    } else {
                        rawCutout
                    }
                } ?: rawCutout
                rendered.onSuccess { result ->
                    repository.replaceItemImage(
                        itemId = item.id,
                        currentVersion = item.imageVersion,
                        cutoutDataUrl = result.cutoutDataUrl,
                        thumbDataUrl = result.thumbDataUrl,
                        lightness = result.lightness,
                    ).onSuccess { newVersion ->
                        imageCache.putItemImages(
                            item.id,
                            newVersion,
                            result.cutoutDataUrl,
                            result.thumbDataUrl,
                            result.cutoutBitmap,
                        )
                        val msg = when {
                            renderedMannequin -> "Mannequin view saved"
                            usedFallback && !fallbackMsg.isNullOrBlank() -> "Saved on-device cutout ($fallbackMsg)"
                            else -> "Image re-cut saved"
                        }
                        showToast(msg, if (usedFallback) ToastType.INFO else ToastType.SUCCESS)
                    }.onFailure {
                        showToast("Couldn't save re-cut.", ToastType.ERROR)
                    }
                }.onFailure { err ->
                    showToast(err.message?.ifBlank { null } ?: "Couldn't cut out that photo cleanly.", ToastType.ERROR)
                }
            } finally {
                _itemProcessingId.value = null
            }
        }
    }

    /**
     * Optional paid Blaze-only studio render (never called automatically).
     */
    fun makeStudioRenderForItem(item: ClothingItem) {
        if (_itemProcessingId.value != null) return
        if (!RenderClient.isConfigured) {
            showToast("Mannequin views aren't available yet.", ToastType.INFO)
            return
        }
        if (!_isOnline.value) {
            showToast("Check your connection first.", ToastType.ERROR)
            return
        }
        _itemProcessingId.value = item.id
        viewModelScope.launch {
            try {
                val existingDoc = repository.fetchItemImage(item.id)
                val sourceBmp = imageCache.getOrDecodeCutout(item.id, item.imageVersion) { existingDoc?.cutout }
                    ?: ImageUtils.getCachedBitmap(item.id, item.photoBase64)
                if (sourceBmp == null) {
                    showToast("Add an image to this piece first.", ToastType.ERROR)
                    return@launch
                }
                val renderRes = MannequinRenderer.render(
                    source = sourceBmp,
                    lightness = item.lightness,
                    name = item.name,
                    category = item.category,
                    subtype = item.subtype,
                    colour = item.colour,
                    pattern = item.pattern,
                    tags = item.tags,
                ).map { it.cutoutBitmap }
                renderRes.onSuccess { renderedBmp ->
                    val thumbBmp = renderedBmp.scale(300, 300)
                    val outPixels = IntArray(renderedBmp.width * renderedBmp.height)
                    renderedBmp.getPixels(outPixels, 0, renderedBmp.width, 0, 0, renderedBmp.width, renderedBmp.height)
                    val newLightness = com.example.data.CutoutMaskMath.computeAverageLightness(outPixels)
                    val cutoutUrl = ImageUtils.compressWebpDataUrl(renderedBmp, 120 * 1024, 85)
                    val thumbUrl = ImageUtils.compressWebpDataUrl(thumbBmp, 25 * 1024, 80)

                    repository.replaceItemImage(
                        itemId = item.id,
                        currentVersion = item.imageVersion,
                        cutoutDataUrl = cutoutUrl,
                        thumbDataUrl = thumbUrl,
                        lightness = newLightness,
                    ).onSuccess { newVersion ->
                        if (existingDoc != null) {
                            _studioRenderUndo.value = StudioRenderUndo(
                                itemId = item.id,
                                previousCutoutDataUrl = existingDoc.cutout,
                                previousThumbDataUrl = existingDoc.thumb,
                                previousLightness = item.lightness,
                            )
                        }
                        imageCache.putItemImages(item.id, newVersion, cutoutUrl, thumbUrl, renderedBmp)
                        showToast("Mannequin view ready", ToastType.SUCCESS)
                    }.onFailure {
                        showToast("Couldn't save the mannequin view.", ToastType.ERROR)
                    }
                }.onFailure { err ->
                    showToast(MannequinRenderer.errorMessage(err), ToastType.ERROR)
                }
            } finally {
                _itemProcessingId.value = null
            }
        }
    }

    fun undoStudioRender(item: ClothingItem) {
        val undo = _studioRenderUndo.value ?: return
        if (undo.itemId != item.id || _itemProcessingId.value != null) return
        _itemProcessingId.value = item.id
        viewModelScope.launch {
            try {
                repository.replaceItemImage(
                    itemId = item.id,
                    currentVersion = item.imageVersion,
                    cutoutDataUrl = undo.previousCutoutDataUrl,
                    thumbDataUrl = undo.previousThumbDataUrl,
                    lightness = undo.previousLightness,
                ).onSuccess { newVersion ->
                    imageCache.putItemImages(
                        item.id,
                        newVersion,
                        undo.previousCutoutDataUrl,
                        undo.previousThumbDataUrl,
                    )
                    _studioRenderUndo.value = null
                    showToast("Reverted to the previous image", ToastType.INFO)
                }
            } finally {
                _itemProcessingId.value = null
            }
        }
    }

    // ---- Profile actions ----

    fun saveStyleNotes(notes: String) {
        viewModelScope.launch {
            repository.saveStyleNotes(notes)
                .onSuccess { showToast("Style notes saved", ToastType.SUCCESS) }
                .onFailure { showToast("Couldn't save your style notes. Please try again.", ToastType.ERROR) }
        }
    }

    fun saveProfile(
        nickname: String,
        avatarStyle: Int,
        avatarBase64: String?,
        onSuccess: () -> Unit,
    ) {
        val currentNotes = currentProfile()?.styleNotes.orEmpty()
        viewModelScope.launch {
            repository.saveProfile(nickname, avatarStyle, avatarBase64, currentNotes)
                .onSuccess {
                    showToast("Profile updated", ToastType.SUCCESS)
                    onSuccess()
                }
                .onFailure { showToast("Couldn't save your profile. Please try again.", ToastType.ERROR) }
        }
    }

    suspend fun compressAvatarUri(uri: Uri): Result<String> = try {
        val bmp = ImageUtils.decodeOrientedBitmap(getApplication(), uri, maxLongSide = 512)
        val encoded = ImageUtils.compressToBase64(bmp, initialMaxSide = 280, maxBase64Chars = 100_000)
        Result.success(encoded)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun deleteAccount(onComplete: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            repository.deleteAllUserData()
                .onSuccess {
                    imageCache.clearAll()
                    ImageUtils.clearCache()
                    onComplete()
                }
                .onFailure { onError("We couldn't delete your account. Please try again.") }
        }
    }

    // ---- Sequential Gallery Photo Detection Queue (§1) ----

    fun enqueuePhotoUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val wasEmpty = _photoQueue.value.isEmpty()
        if (wasEmpty) {
            queueAddedCount = 0
            queueLinkedCount = 0
            queueTotalAtBatchStart = uris.size
        } else {
            queueTotalAtBatchStart += uris.size
        }
        val existingCount = _photoQueue.value.size
        val newEntries = uris.mapIndexed { idx, uri ->
            PhotoQueueItem(
                id = UUID.randomUUID().toString(),
                uri = uri,
                index = existingCount + idx + 1,
                total = queueTotalAtBatchStart,
                stage = PhotoQueueStage.QUEUED,
            )
        }
        _photoQueue.update { list ->
            val updated = list.map { it.copy(total = queueTotalAtBatchStart) } + newEntries
            updated
        }
        processNextQueuedPhotoIfIdle()
    }

    private fun processNextQueuedPhotoIfIdle() {
        if (queueJob?.isActive == true) return
        val next = _photoQueue.value.firstOrNull() ?: return
        if (next.stage != PhotoQueueStage.QUEUED) return
        queueJob = viewModelScope.launch {
            processPhotoItem(next.id)
        }
    }

    private suspend fun processPhotoItem(photoQueueId: String) {
        val current = _photoQueue.value.firstOrNull { it.id == photoQueueId } ?: return
        try {
            updateQueueItem(photoQueueId) {
                it.copy(
                    stage = PhotoQueueStage.PREPARING,
                    statusMessage = "Reading photo ${it.index} of ${it.total}…",
                    errorMessage = null,
                )
            }
            val prepared = ImageUtils.preparePhoto(getApplication(), current.uri)
            updateQueueItem(photoQueueId) {
                it.copy(
                    analysisBitmap = prepared.analysisBitmap,
                    photoThumbDataUrl = prepared.photoThumbDataUrl,
                    takenAtMillis = prepared.takenAtMillis,
                    stage = PhotoQueueStage.DETECTING,
                    statusMessage = "Spotting what you're wearing…",
                )
            }

            // Atomic daily tag cap check & +1 increment before calling Gemini
            val quotaRes = repository.incrementUsageOrThrow(UsageKind.TAG, AiUsageHelper.currentPacificDayKey())
            if (quotaRes.isFailure) {
                val err = quotaRes.exceptionOrNull()
                if (err is UserDailyLimitException) {
                    val resetTime = err.resetTime
                    updateQueueItem(photoQueueId) {
                        it.copy(
                            stage = PhotoQueueStage.TAG_LIMIT_REACHED,
                            statusMessage = "You've used today's ${err.limit} photo reads. The rest will continue after $resetTime.",
                            errorMessage = null,
                        )
                    }
                    return
                } else {
                    updateQueueItem(photoQueueId) {
                        it.copy(
                            stage = PhotoQueueStage.FAILED,
                            errorMessage = "Couldn't check your daily limit. Please try again.",
                        )
                    }
                    return
                }
            }

            val detectRes = aiService.detectClothesWithBackoff(
                bitmap = prepared.analysisBitmap,
                wardrobe = currentItemsList(),
                onRateLimitWait = { _, _ ->
                    updateQueueItem(photoQueueId) {
                        it.copy(
                            stage = PhotoQueueStage.RATE_LIMITED,
                            statusMessage = "Taking a short break to stay within free limits…",
                        )
                    }
                },
            )

            detectRes.onSuccess { detection ->
                val people = detection.people
                val allPieces = detection.pieces
                val isFlatLay = people.isEmpty()

                if (allPieces.isEmpty() && !isFlatLay) {
                    updateQueueItem(photoQueueId) {
                        it.copy(
                            stage = PhotoQueueStage.NO_CLOTHES_FOUND,
                            statusMessage = "I couldn't spot any clothes in this photo.",
                        )
                    }
                    return@onSuccess
                }

                // Flat-lay / hanger fallback if Gemini saw no person and no boxes
                val resolvedPieces = if (isFlatLay && allPieces.isEmpty()) {
                    listOf(
                        DetectedPiece(
                            personIndex = 0,
                            name = "New garment",
                            category = "Top",
                            subtype = "other",
                            colour = "",
                            pattern = "solid",
                            tags = emptyList(),
                            visibility = "full",
                            matchId = null,
                            box2d = null,
                        ),
                    )
                } else {
                    allPieces
                }

                if (people.size > 1) {
                    updateQueueItem(photoQueueId) {
                        it.copy(
                            stage = PhotoQueueStage.CHOOSE_PERSON,
                            outfitTitle = detection.outfitTitle,
                            people = people,
                            allDetectedPieces = resolvedPieces,
                            isFlatLay = false,
                            statusMessage = "Which one is you?",
                        )
                    }
                } else {
                    val chosenIdx = if (people.size == 1) 0 else null
                    val filteredPieces = if (chosenIdx != null) {
                        resolvedPieces.filter { it.personIndex == chosenIdx }.ifEmpty { resolvedPieces }
                    } else {
                        resolvedPieces
                    }
                    beginReviewAndCutouts(
                        photoQueueId = photoQueueId,
                        outfitTitle = detection.outfitTitle,
                        pieces = filteredPieces,
                        analysisBitmap = prepared.analysisBitmap,
                        isFlatLay = isFlatLay,
                    )
                }
            }.onFailure { err ->
                when (err) {
                    is SharedDailyLimitException -> {
                        _sharedDailyLimitMessage.value = err.message
                        updateQueueItem(photoQueueId) {
                            it.copy(
                                stage = PhotoQueueStage.SHARED_DAILY_LIMIT,
                                statusMessage = err.message,
                                errorMessage = err.message,
                            )
                        }
                    }
                    is PerMinuteRateLimitException -> {
                        updateQueueItem(photoQueueId) {
                            it.copy(
                                stage = PhotoQueueStage.RATE_LIMIT_EXHAUSTED,
                                errorMessage = err.message ?: "Try again in a minute",
                            )
                        }
                    }
                    is RateLimitExhaustedException -> {
                        updateQueueItem(photoQueueId) {
                            it.copy(
                                stage = PhotoQueueStage.RATE_LIMIT_EXHAUSTED,
                                errorMessage = "Try again later",
                            )
                        }
                    }
                    else -> {
                        updateQueueItem(photoQueueId) {
                            it.copy(
                                stage = PhotoQueueStage.FAILED,
                                errorMessage = err.message ?: "Couldn't read this photo",
                            )
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            updateQueueItem(photoQueueId) {
                it.copy(
                    stage = PhotoQueueStage.FAILED,
                    errorMessage = "Couldn't read this photo",
                )
            }
        }
    }

    fun keepQueueForLater() {
        val remainingUris = _photoQueue.value.map { it.uri }
        if (remainingUris.isNotEmpty()) {
            deferredQueueStore.save(remainingUris, AiUsageHelper.currentPacificDayKey())
            _hasDeferredPhotosWaiting.value = true
            showToast("Saved ${remainingUris.size} ${if (remainingUris.size == 1) "photo" else "photos"} for after ${resetTimeLabel()}", ToastType.INFO)
        }
        cancelAndClearQueue()
    }

    fun switchActivePhotoToManual() {
        val active = _photoQueue.value.firstOrNull() ?: return
        val bmp = active.analysisBitmap
        if (bmp == null) {
            _showBlankCardForm.value = true
            return
        }
        val manualPiece = DetectedPiece(
            personIndex = 0,
            name = "New piece",
            category = "Top",
            subtype = "other",
            colour = "",
            pattern = "solid",
            tags = emptyList(),
            visibility = "full",
            matchId = null,
            box2d = null,
        )
        viewModelScope.launch {
            beginReviewAndCutouts(
                photoQueueId = active.id,
                outfitTitle = "New piece",
                pieces = listOf(manualPiece),
                analysisBitmap = bmp,
                isFlatLay = true,
            )
        }
    }

    fun selectPersonForActivePhoto(personIndex: Int) {
        val active = _photoQueue.value.firstOrNull() ?: return
        val bitmap = active.analysisBitmap ?: return
        val keptPieces = active.allDetectedPieces.filter { it.personIndex == personIndex }
        if (keptPieces.isEmpty()) {
            updateQueueItem(active.id) {
                it.copy(stage = PhotoQueueStage.NO_CLOTHES_FOUND, statusMessage = "I couldn't spot any clothes in this photo.")
            }
            return
        }
        viewModelScope.launch {
            beginReviewAndCutouts(
                photoQueueId = active.id,
                outfitTitle = active.outfitTitle,
                pieces = keptPieces,
                analysisBitmap = bitmap,
                isFlatLay = false,
            )
        }
    }

    private suspend fun beginReviewAndCutouts(
        photoQueueId: String,
        outfitTitle: String,
        pieces: List<DetectedPiece>,
        analysisBitmap: Bitmap,
        isFlatLay: Boolean,
    ) {
        val itemMap = currentItemsList().associateBy { it.id }
        val cards = pieces.map { p ->
            val matched = p.matchId?.let { itemMap[it] }
            val crop = if (p.box2d != null) {
                ImageUtils.cropNormalizedBox(analysisBitmap, p.box2d, paddingFraction = 0.08f)
            } else {
                analysisBitmap
            }
            ReviewPieceCard(
                id = UUID.randomUUID().toString(),
                name = p.name,
                category = if (p.category in CATEGORIES) p.category else "Top",
                subtype = p.subtype,
                colour = p.colour,
                pattern = p.pattern,
                tagsText = p.tags.joinToString(", "),
                visibility = p.visibility,
                box2d = p.box2d,
                matchItemId = matched?.id,
                matchItemName = matched?.name,
                cropBitmap = crop,
                cutoutStatus = CutoutStatus.GENERATING,
            )
        }
        updateQueueItem(photoQueueId) {
            it.copy(
                stage = PhotoQueueStage.REVIEW,
                outfitTitle = outfitTitle,
                reviewCards = cards,
                isFlatLay = isFlatLay,
                statusMessage = null,
            )
        }

        // Run free on-device cutouts for each card
        cards.forEach { card ->
            runOnDeviceCutoutForCard(photoQueueId, card.id)
        }
    }

    private suspend fun runOnDeviceCutoutForCard(photoQueueId: String, cardId: String) {
        val queueItem = _photoQueue.value.firstOrNull { it.id == photoQueueId } ?: return
        val card = queueItem.reviewCards.firstOrNull { it.id == cardId } ?: return
        val crop = card.cropBitmap ?: return

        updateReviewCard(photoQueueId, cardId) {
            it.copy(cutoutStatus = CutoutStatus.GENERATING, cutoutError = null)
        }

        val res = cutoutEngine.createCutout(
            cropBitmap = crop,
            category = card.category,
            subtype = card.subtype,
            isFlatLay = queueItem.isFlatLay,
            onModelProgress = { msg, progress ->
                updateQueueItem(photoQueueId) {
                    it.copy(
                        statusMessage = msg.ifBlank { null },
                        cutoutModelProgress = progress,
                    )
                }
            },
        )
        val cutout = res.getOrNull()
        if (cutout == null) {
            updateReviewCard(photoQueueId, cardId) {
                it.copy(
                    cutoutStatus = CutoutStatus.FALLBACK,
                    cutoutError = res.exceptionOrNull()?.message ?: "Couldn't isolate this piece.",
                )
            }
            return
        }

        // Pieces already in the wardrobe only link the photo; if no Worker URL is configured,
        // save the clean on-device cutout right away.
        val latestCard = _photoQueue.value.firstOrNull { it.id == photoQueueId }
            ?.reviewCards?.firstOrNull { it.id == cardId } ?: card
        if (latestCard.isMatched || !RenderClient.isConfigured) {
            updateReviewCard(photoQueueId, cardId) {
                it.copy(
                    cutoutBitmap = cutout.cutoutBitmap,
                    cutoutDataUrl = cutout.cutoutDataUrl,
                    thumbDataUrl = cutout.thumbDataUrl,
                    lightness = cutout.lightness,
                    cutoutStatus = CutoutStatus.DONE,
                    cutoutError = null,
                    mannequinDone = false,
                )
            }
            return
        }

        updateQueueItem(photoQueueId) { it.copy(statusMessage = "Making the mannequin view of ${latestCard.name}…") }
        val rendered = MannequinRenderer.render(
            cutout = cutout,
            name = latestCard.name,
            category = latestCard.category,
            subtype = latestCard.subtype,
            colour = latestCard.colour,
            pattern = latestCard.pattern,
            tags = cleanTagsFromCsv(latestCard.tagsText, maxCount = 5),
        )
        updateQueueItem(photoQueueId) { it.copy(statusMessage = null) }

        rendered.onSuccess { r ->
            updateReviewCard(photoQueueId, cardId) {
                it.copy(
                    cutoutBitmap = r.cutoutBitmap,
                    cutoutDataUrl = r.cutoutDataUrl,
                    thumbDataUrl = r.thumbDataUrl,
                    lightness = r.lightness,
                    cutoutStatus = CutoutStatus.DONE,
                    cutoutError = null,
                    mannequinDone = true,
                )
            }
        }.onFailure { err ->
            // Keep the clean on-device cutout so the user can still save or tap Retry.
            updateReviewCard(photoQueueId, cardId) {
                it.copy(
                    cutoutBitmap = cutout.cutoutBitmap,
                    cutoutDataUrl = cutout.cutoutDataUrl,
                    thumbDataUrl = cutout.thumbDataUrl,
                    lightness = cutout.lightness,
                    cutoutStatus = CutoutStatus.FALLBACK,
                    cutoutError = MannequinRenderer.errorMessage(err),
                    mannequinDone = false,
                )
            }
        }
    }

    fun retryCutoutForReviewCard(photoQueueId: String, cardId: String) {
        viewModelScope.launch {
            runOnDeviceCutoutForCard(photoQueueId, cardId)
        }
    }

    fun retryActivePhoto() {
        val active = _photoQueue.value.firstOrNull() ?: return
        updateQueueItem(active.id) {
            it.copy(stage = PhotoQueueStage.QUEUED, errorMessage = null, statusMessage = null)
        }
        queueJob?.cancel()
        queueJob = viewModelScope.launch { processPhotoItem(active.id) }
    }

    fun updateReviewCardFields(
        cardId: String,
        name: String? = null,
        category: String? = null,
        colour: String? = null,
    ) {
        val active = _photoQueue.value.firstOrNull() ?: return
        updateReviewCard(active.id, cardId) { card ->
            card.copy(
                name = name ?: card.name,
                category = category ?: card.category,
                colour = colour ?: card.colour,
            )
        }
    }

    fun dismissCardMatch(cardId: String) {
        val active = _photoQueue.value.firstOrNull() ?: return
        updateReviewCard(active.id, cardId) { it.copy(isMatchDismissed = true) }
        val card = active.reviewCards.firstOrNull { it.id == cardId } ?: return
        if (card.cutoutStatus != CutoutStatus.DONE || (RenderClient.isConfigured && !card.mannequinDone)) {
            viewModelScope.launch { runOnDeviceCutoutForCard(active.id, cardId) }
        }
    }

    fun removeReviewCard(cardId: String) {
        val active = _photoQueue.value.firstOrNull() ?: return
        updateQueueItem(active.id) { q ->
            q.copy(reviewCards = q.reviewCards.filterNot { it.id == cardId })
        }
    }

    fun skipActivePhoto(onQueueDone: () -> Unit) {
        advanceQueueAfterCurrent(onQueueDone)
    }

    fun saveActivePhotoReview(onQueueDone: () -> Unit) {
        val active = _photoQueue.value.firstOrNull() ?: return
        if (active.reviewCards.isEmpty()) {
            advanceQueueAfterCurrent(onQueueDone)
            return
        }
        val invalidNew = active.reviewCards.any { !it.isMatched && cleanItemName(it.name).isBlank() }
        if (invalidNew) {
            showToast("Give every new piece a name first.", ToastType.ERROR)
            return
        }
        if (active.reviewCards.any { it.cutoutStatus == CutoutStatus.GENERATING }) {
            showToast(
                if (RenderClient.isConfigured) {
                    "Wait a moment for the mannequin views to finish."
                } else {
                    "Wait a moment for the cutouts to finish."
                },
                ToastType.INFO,
            )
            return
        }

        updateQueueItem(active.id) { it.copy(stage = PhotoQueueStage.SAVING) }
        viewModelScope.launch {
            val existingItemsMap = currentItemsList().associateBy { it.id }
            val thumbUrl = active.photoThumbDataUrl
            var photoId: String? = null
            if (!thumbUrl.isNullOrBlank()) {
                photoId = repository.addPhoto(
                    thumbDataUrl = thumbUrl,
                    label = active.outfitTitle,
                    takenAtMillis = active.takenAtMillis,
                    itemIds = emptyList(),
                    boxesJson = "[]",
                ).getOrNull()
            }

            val savedItemIds = mutableListOf<String>()
            val boxesArray = JSONArray()
            var newAdded = 0
            var matchedLinked = 0

            active.reviewCards.forEach { card ->
                val targetItemId: String? = if (card.isMatched && card.matchItemId != null) {
                    val existing = existingItemsMap[card.matchItemId]
                    if (existing != null && photoId != null) {
                        if (repository.linkPhotoToExistingItem(existing, photoId).isSuccess) {
                            matchedLinked++
                        }
                    }
                    card.matchItemId
                } else {
                    val fallbackCutoutUrl = card.cutoutDataUrl ?: card.cropBitmap?.let {
                        ImageUtils.compressWebpDataUrl(it, 120 * 1024, 82)
                    }
                    val fallbackThumbUrl = card.thumbDataUrl ?: card.cropBitmap?.let {
                        val t = ImageUtils.scaleDownIfNeeded(it, 300)
                        ImageUtils.compressWebpDataUrl(t, 25 * 1024, 76)
                    }
                    val createRes = repository.addItemWithSplitImage(
                        name = cleanItemName(card.name),
                        category = if (card.category in CATEGORIES) card.category else "Top",
                        subtype = card.subtype,
                        colour = card.colour,
                        pattern = card.pattern,
                        tags = cleanTagsFromCsv(card.tagsText, maxCount = 8),
                        lightness = card.lightness,
                        photoIds = listOfNotNull(photoId),
                        cutoutDataUrl = fallbackCutoutUrl,
                        thumbDataUrl = fallbackThumbUrl,
                    )
                    val newId = createRes.getOrNull()
                    if (newId != null) {
                        newAdded++
                        if (fallbackCutoutUrl != null && fallbackThumbUrl != null) {
                            imageCache.putItemImages(newId, 1, fallbackCutoutUrl, fallbackThumbUrl, card.cutoutBitmap)
                        }
                    }
                    newId
                }

                if (targetItemId != null) {
                    savedItemIds.add(targetItemId)
                    card.box2d?.takeIf { it.size == 4 }?.let { b ->
                        boxesArray.put(
                            JSONObject().apply {
                                put("itemId", targetItemId)
                                put("name", card.name)
                                put("box_2d", JSONArray(b))
                            },
                        )
                    }
                }
            }

            if (photoId != null) {
                repository.updatePhotoItems(photoId, savedItemIds, boxesArray.toString())
            }

            // Auto-create an Outfit board if 2+ pieces came from the same photo
            if (savedItemIds.distinct().size >= 2) {
                val outfit = GeneratedOutfit(
                    title = active.outfitTitle.ifBlank {
                        active.reviewCards.take(2).joinToString(" and ") { it.name }
                .let { s -> if (s.length <= 80) s else s.take(79).substringBeforeLast(' ').trimEnd() + "…" } // QA-12
                    },
                    itemIds = savedItemIds.distinct().take(12),
                    why = "Spotted together in your gallery photo.",
                    tip = "Tap any piece in Items to style it in new outfits.",
                )
                repository.saveLook(outfit, "Casual day out", null)
            }

            queueAddedCount += newAdded
            queueLinkedCount += matchedLinked
            advanceQueueAfterCurrent(onQueueDone)
        }
    }

    private fun advanceQueueAfterCurrent(onQueueDone: () -> Unit) {
        _photoQueue.update { list -> if (list.isNotEmpty()) list.drop(1) else list }
        queueJob = null
        if (_photoQueue.value.isEmpty()) {
            if (queueAddedCount > 0 || queueLinkedCount > 0) {
                val pieceWord = if (queueAddedCount == 1) "1 new piece added" else "$queueAddedCount new pieces added"
                val linkWord = if (queueLinkedCount == 1) "1 photo linked" else "$queueLinkedCount photos linked"
                showToast("$pieceWord · $linkWord", ToastType.SUCCESS)
            }
            queueAddedCount = 0
            queueLinkedCount = 0
            queueTotalAtBatchStart = 0
            onQueueDone()
        } else {
            processNextQueuedPhotoIfIdle()
        }
    }

    fun cancelAndClearQueue() {
        queueJob?.cancel()
        queueJob = null
        _photoQueue.value = emptyList()
        _showBlankCardForm.value = false
        queueAddedCount = 0
        queueLinkedCount = 0
        queueTotalAtBatchStart = 0
    }

    private fun updateQueueItem(id: String, transform: (PhotoQueueItem) -> PhotoQueueItem) {
        _photoQueue.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private fun updateReviewCard(
        photoQueueId: String,
        cardId: String,
        transform: (ReviewPieceCard) -> ReviewPieceCard,
    ) {
        updateQueueItem(photoQueueId) { q ->
            q.copy(reviewCards = q.reviewCards.map { if (it.id == cardId) transform(it) else it })
        }
    }

    companion object {
        private const val KEY_STUDIO_RENDERS = "studio_renders_enabled"

        fun parseBoxesJson(boxesJson: String): List<com.example.data.DetectedBoxOverlay> {
            if (boxesJson.isBlank()) return emptyList()
            return try {
                val arr = JSONArray(boxesJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val bArr = obj.optJSONArray("box_2d") ?: continue
                        if (bArr.length() != 4) continue
                        add(
                            com.example.data.DetectedBoxOverlay(
                                itemId = obj.optString("itemId"),
                                name = obj.optString("name"),
                                box2d = listOf(
                                    bArr.optInt(0, 0),
                                    bArr.optInt(1, 0),
                                    bArr.optInt(2, 1000),
                                    bArr.optInt(3, 1000),
                                ),
                            ),
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
