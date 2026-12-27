package com.example

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.edit
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppTab
import com.example.data.ChangelogEntry
import com.example.data.ChangelogParser
import com.example.data.ChangelogStore
import com.example.data.ClosetRepository
import com.example.data.GeneratedOutfit
import com.example.data.OtpClient
import com.example.data.SavedLook
import com.example.data.StylistMeta
import com.example.data.ToastType
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WardrobeSection
import com.example.data.changeUserPassword
import com.example.data.configureAppCheck
import com.example.data.isEmailPasswordUser
import com.example.data.needsEmailVerification
import com.example.data.requestEmailChange
import com.example.data.signOutUser
import com.example.notifications.NotificationChannels
import com.example.notifications.NotificationSettings
import com.example.notifications.NotificationSettingsStore
import com.example.notifications.NudgeScheduler
import com.example.ui.ClosetViewModel
import com.example.ui.HapticsSettingsStore
import com.example.ui.LocalHapticsManager
import com.example.ui.rememberHapticsManager
import com.example.ui.components.AddPhotoQueueSheet
import com.example.ui.components.ChangeEmailSheet
import com.example.ui.components.ChangePasswordSheet
import com.example.ui.components.ClosetFloatingNavBar
import com.example.ui.components.ClosetToastHost
import com.example.ui.components.LocalHazeState
import com.example.ui.components.ConfirmBulkDeleteSheet
import com.example.ui.components.ConfirmUnsaveFavoriteSheet
import com.example.ui.components.CreateOutfitSheet
import com.example.ui.components.DeleteAccountSheet
import com.example.ui.components.DeleteLookSheet
import com.example.ui.components.EditProfileSheet
import com.example.frost.CalendarDay
import com.example.frost.IslandFrostController
import com.example.frost.SeasonalCalendar
import com.example.frost.UserLocaleInfo
import com.example.ui.components.LocationExplanationDialog
import com.example.ui.components.MomoVoiceSheet
import com.example.ui.components.NotificationExplanationDialog
import com.example.ui.components.OfflineBanner
import com.example.ui.components.OutfitSheet
import com.example.ui.components.WeatherSheet
import com.example.ui.components.WhatsNewSheet
import com.example.data.StyleProfile
import com.example.detection.DetectionMode
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ItemDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ShapeDetectionSheet
import com.example.ui.screens.StyleSurveyScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.WardrobeScreen
import com.example.ui.theme.ClosetStylistTheme
import com.example.weather.CitySearchResult
import com.example.weather.LiveWeatherClient
import com.example.weather.LocationHelper
import com.example.weather.WeatherForecast
import com.example.weather.WeatherMode
import com.example.weather.WeatherPreferencesStore
import com.example.weather.WeatherSelection
import com.example.weather.WeatherUiState
import kotlin.math.abs
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private data class NotificationRouteRequest(
    val targetType: String? = null,
    val itemId: String? = null,
    val lookId: String? = null,
    val screen: String? = null,
    val nonce: Long = System.currentTimeMillis(),
)

private fun stripNotificationExtras(intent: Intent?) {
    intent ?: return
    intent.removeExtra(NotificationChannels.EXTRA_TARGET_TYPE)
    intent.removeExtra(NotificationChannels.EXTRA_ITEM_ID)
    intent.removeExtra(NotificationChannels.EXTRA_LOOK_ID)
    intent.removeExtra(NotificationChannels.EXTRA_SCREEN)
}

private fun extractNotificationRoute(intent: Intent?): NotificationRouteRequest? {
    intent ?: return null
    val targetType = intent.getStringExtra(NotificationChannels.EXTRA_TARGET_TYPE)
    val itemId = intent.getStringExtra(NotificationChannels.EXTRA_ITEM_ID)
    val lookId = intent.getStringExtra(NotificationChannels.EXTRA_LOOK_ID)
    val screen = intent.getStringExtra(NotificationChannels.EXTRA_SCREEN)
    if (targetType == null && itemId == null && lookId == null && screen == null) return null
    return NotificationRouteRequest(
        targetType = targetType,
        itemId = itemId,
        lookId = lookId,
        screen = screen,
        nonce = System.nanoTime(),
    )
}

class MainActivity : ComponentActivity() {
    private var launchIntentData by mutableStateOf<Uri?>(null)
    private var notificationRoute by mutableStateOf<NotificationRouteRequest?>(null)
    private var activeFrostController: IslandFrostController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)
        NotificationChannels.ensureChannels(this)
        launchIntentData = intent?.data
        // Only route a notification on a fresh launch. After rotation or other configuration
        // changes the activity keeps the same intent, which used to replay the deep link (QA-21).
        notificationRoute = if (savedInstanceState == null) extractNotificationRoute(intent) else null
        stripNotificationExtras(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }

        setContent {
            ClosetStylistTheme {
                ClosetAppRoot(
                    intentData = launchIntentData,
                    onConsumeIntentData = { launchIntentData = null },
                    notificationRoute = notificationRoute,
                    onConsumeNotificationRoute = { notificationRoute = null },
                    onRegisterFrostController = { activeFrostController = it },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val appContext = applicationContext
        lifecycleScope.launch {
            NotificationSettingsStore(appContext).recordAppOpen()
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        activeFrostController?.recordUserInteraction()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.let { launchIntentData = it }
        extractNotificationRoute(intent)?.let { notificationRoute = it }
        stripNotificationExtras(intent)
    }
}

@Composable
private fun ClosetAppRoot(
    intentData: Uri? = null,
    onConsumeIntentData: () -> Unit = {},
    notificationRoute: NotificationRouteRequest? = null,
    onConsumeNotificationRoute: () -> Unit = {},
    onRegisterFrostController: (IslandFrostController?) -> Unit = {},
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var serverOtpVerifiedUid by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val hapticsStore = remember(context) { HapticsSettingsStore(context) }
    val hapticsEnabled by hapticsStore.hapticsEnabledFlow.collectAsStateWithLifecycle(initialValue = true)
    val hapticsManager = rememberHapticsManager(enabled = hapticsEnabled)

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser == null) {
                serverOtpVerifiedUid = null
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val requiresVerification = user != null &&
        needsEmailVerification(user) &&
        serverOtpVerifiedUid != user.uid

    // If the OTP Worker is configured and Firebase emailVerified isn't updated yet (Mode B),
    // verify the account's status with the Worker on startup.
    LaunchedEffect(user?.uid, requiresVerification) {
        val uid = user?.uid ?: return@LaunchedEffect
        if (requiresVerification && OtpClient.isConfigured) {
            val verified = OtpClient.checkVerifiedStatus().getOrDefault(false)
            if (verified) {
                serverOtpVerifiedUid = uid
            }
        }
    }

    CompositionLocalProvider(LocalHapticsManager provides hapticsManager) {
        if (user == null || requiresVerification) {
            AuthScreen(
                pendingVerificationEmail = if (requiresVerification) user?.email else null,
                onAuthSuccess = {
                    val refreshed = Firebase.auth.currentUser
                    currentUser = refreshed
                    if (refreshed != null && !needsEmailVerification(refreshed)) {
                        serverOtpVerifiedUid = refreshed.uid
                    }
                },
                onEmailVerified = {
                    val refreshed = Firebase.auth.currentUser
                    serverOtpVerifiedUid = refreshed?.uid
                    currentUser = refreshed
                },
                onSignOutPending = {
                    signOutUser(credentialManager, scope) {
                        serverOtpVerifiedUid = null
                        currentUser = null
                    }
                },
            )
        } else {
            key(user.uid) {
                ClosetAppShell(
                    uid = user.uid,
                    email = user.email.orEmpty(),
                    hapticsEnabled = hapticsEnabled,
                    onToggleHaptics = { enabled ->
                        scope.launch { hapticsStore.setHapticsEnabled(enabled) }
                    },
                    intentData = intentData,
                    onConsumeIntentData = onConsumeIntentData,
                    notificationRoute = notificationRoute,
                    onConsumeNotificationRoute = onConsumeNotificationRoute,
                    onRegisterFrostController = onRegisterFrostController,
                )
            }
        }
    }
}

private data class OutfitDetailTarget(
    val title: String,
    val occasion: String,
    val weather: String?,
    val why: String,
    val tip: String,
    val itemIds: List<String>,
    val lookIdToDelete: String? = null,
    val outfitForFavorite: GeneratedOutfit? = null,
)

@Composable
private fun ClosetAppShell(
    uid: String,
    email: String,
    hapticsEnabled: Boolean = true,
    onToggleHaptics: (Boolean) -> Unit = {},
    intentData: Uri? = null,
    onConsumeIntentData: () -> Unit = {},
    notificationRoute: NotificationRouteRequest? = null,
    onConsumeNotificationRoute: () -> Unit = {},
    onRegisterFrostController: (IslandFrostController?) -> Unit = {},
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticsManager.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val notificationStore = remember(context) { NotificationSettingsStore(context) }
    val notificationSettingsOrNull by notificationStore.settingsFlow.collectAsStateWithLifecycle(
        initialValue = null,
    )
    val notificationSettings = notificationSettingsOrNull ?: NotificationSettings()
    var hasNotificationPermission by remember {
        mutableStateOf(NotificationChannels.hasNotificationPermission(context))
    }
    var showNotifExplanationDialog by rememberSaveable { mutableStateOf(false) }
    var isPostSignUpPrompt by rememberSaveable { mutableStateOf(false) }
    var lastPermissionLaunchAtMs by remember { mutableStateOf(0L) }
    var pendingActionAfterPermission by remember { mutableStateOf<(() -> Unit)?>(null) }

    val weatherStore = remember(context) { WeatherPreferencesStore(context) }
    val storedWeatherOrNull by weatherStore.stateFlow.collectAsStateWithLifecycle(initialValue = null)
    var hasLocationPermission by remember {
        mutableStateOf(LocationHelper.hasCoarseLocationPermission(context))
    }
    var showWeatherSheet by rememberSaveable { mutableStateOf(false) }
    var showLocationExplanationDialog by rememberSaveable { mutableStateOf(false) }
    var liveForecast by remember { mutableStateOf<WeatherForecast?>(null) }
    var weatherLoading by remember { mutableStateOf(false) }
    var weatherFromCache by remember { mutableStateOf(false) }
    var weatherError by remember { mutableStateOf<String?>(null) }
    var citySuggestions by remember { mutableStateOf<List<CitySearchResult>>(emptyList()) }
    var citySearchLoading by remember { mutableStateOf(false) }
    var citySearchError by remember { mutableStateOf<String?>(null) }
    var weatherRefreshTick by remember { mutableStateOf(0) }
    var forceNextWeatherRefresh by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = NotificationChannels.hasNotificationPermission(context)
                hasNotificationPermission = granted
                if (granted) {
                    scope.launch { notificationStore.setPermissionDenied(false) }
                }
                hasLocationPermission = LocationHelper.hasCoarseLocationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val vm: ClosetViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                ClosetViewModel(
                    application = application,
                    repository = ClosetRepository(application),
                )
            }
        },
    )

    val currentTab by vm.currentTab.collectAsStateWithLifecycle()
    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val styleProfileState by vm.styleProfileState.collectAsStateWithLifecycle()
    val itemsState by vm.itemsState.collectAsStateWithLifecycle()
    val looksState by vm.looksState.collectAsStateWithLifecycle()
    val photosState by vm.photosState.collectAsStateWithLifecycle()
    val wardrobeCategoryTab by vm.wardrobeCategoryTab.collectAsStateWithLifecycle()
    val wardrobeAccessorySubFilter by vm.wardrobeAccessorySubFilter.collectAsStateWithLifecycle()
    val wardrobeColourFilter by vm.wardrobeColourFilter.collectAsStateWithLifecycle()
    val wardrobePatternFilter by vm.wardrobePatternFilter.collectAsStateWithLifecycle()
    val wardrobeWearFilter by vm.wardrobeWearFilter.collectAsStateWithLifecycle()
    val outfitOccasionFilter by vm.outfitOccasionFilter.collectAsStateWithLifecycle()
    val wardrobeSearch by vm.wardrobeSearch.collectAsStateWithLifecycle()
    val wardrobeSection by vm.wardrobeSection.collectAsStateWithLifecycle()
    val wardrobeSort by vm.wardrobeSort.collectAsStateWithLifecycle()
    val outfitSort by vm.outfitSort.collectAsStateWithLifecycle()
    val favoriteSort by vm.favoriteSort.collectAsStateWithLifecycle()
    val wardrobeListView by vm.wardrobeListView.collectAsStateWithLifecycle()
    val requiredPieceId by vm.requiredPieceId.collectAsStateWithLifecycle()
    val occasion by vm.occasion.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val outfits by vm.outfits.collectAsStateWithLifecycle()
    val worthAdding by vm.worthAdding.collectAsStateWithLifecycle()
    val includeNewBuys by vm.includeNewBuys.collectAsStateWithLifecycle()
    val newBuys by vm.newBuys.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val stylistLoading by vm.stylistLoading.collectAsStateWithLifecycle()
    val regeneratingIndex by vm.regeneratingIndex.collectAsStateWithLifecycle()
    val savingOutfitKey by vm.savingOutfitKey.collectAsStateWithLifecycle()
    val boopLine by vm.boopLine.collectAsStateWithLifecycle()
    val addingSample by vm.addingSample.collectAsStateWithLifecycle()
    val photoQueue by vm.photoQueue.collectAsStateWithLifecycle()
    val showBlankCardForm by vm.showBlankCardForm.collectAsStateWithLifecycle()
    val studioRendersEnabled by vm.studioRendersEnabled.collectAsStateWithLifecycle()
    val itemProcessingId by vm.itemProcessingId.collectAsStateWithLifecycle()
    val studioRenderUndo by vm.studioRenderUndo.collectAsStateWithLifecycle()
    val scrollToResultsTick by vm.scrollToResultsTick.collectAsStateWithLifecycle()
    val isOnline by vm.isOnline.collectAsStateWithLifecycle()
    val toast by vm.toast.collectAsStateWithLifecycle()
    val usageLimits by vm.usageLimits.collectAsStateWithLifecycle()
    val todayUsage by vm.todayUsage.collectAsStateWithLifecycle()
    val isSelecting by vm.isSelecting.collectAsStateWithLifecycle()
    val selectedItemIds by vm.selectedItemIds.collectAsStateWithLifecycle()
    val selectedLookIds by vm.selectedLookIds.collectAsStateWithLifecycle()
    val pendingDeleteItemIds by vm.pendingDeleteItemIds.collectAsStateWithLifecycle()
    val pendingDeleteLookIds by vm.pendingDeleteLookIds.collectAsStateWithLifecycle()
    val sharedDailyLimitMessage by vm.sharedDailyLimitMessage.collectAsStateWithLifecycle()

    val isExempt = remember(usageLimits, uid) { vm.isCurrentUserExempt(usageLimits) }
    val styleRemaining = remember(usageLimits, todayUsage) { vm.styleRemaining(usageLimits, todayUsage) }
    val tagRemaining = remember(usageLimits, todayUsage) { vm.tagRemaining(usageLimits, todayUsage) }
    val resetTimeLabel = remember(todayUsage) { vm.resetTimeLabel() }
    var navBarVisible by rememberSaveable { mutableStateOf(true) }
    val uiPrefs = remember(context) {
        context.getSharedPreferences("closet_ui_prefs", android.content.Context.MODE_PRIVATE)
    }
    var holidayAnimationsEnabled by remember {
        mutableStateOf(uiPrefs.getBoolean("holiday_animations_enabled", true))
    }
    val frostController = remember(uid) { IslandFrostController() }
    val festivals = remember(context) { SeasonalCalendar.loadFestivalsFromAssets(context) }
    var seasonalToday by remember { mutableStateOf(CalendarDay.today()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(SeasonalCalendar.millisUntilNextMidnight())
            seasonalToday = CalendarDay.today()
        }
    }
    DisposableEffect(frostController) {
        onRegisterFrostController(frostController)
        onDispose { onRegisterFrostController(null) }
    }

    // Deep link handling for wardrobe?view=items|outfits|favorites
    LaunchedEffect(intentData) {
        val uri = intentData ?: return@LaunchedEffect
        val target = (uri.host ?: uri.lastPathSegment)?.lowercase()
        val viewParam = uri.getQueryParameter("view")?.lowercase()
        if (target == "wardrobe" || uri.path?.contains("wardrobe", ignoreCase = true) == true) {
            navBarVisible = true
            when (viewParam) {
                "favorites" -> vm.openFavoritesSection()
                "outfits" -> {
                    vm.setWardrobeSection(WardrobeSection.OUTFITS)
                    vm.selectTab(AppTab.WARDROBE)
                }
                else -> {
                    vm.setWardrobeSection(WardrobeSection.ITEMS)
                    vm.selectTab(AppTab.WARDROBE)
                }
            }
            onConsumeIntentData()
        }
    }

    // Sheet & full-screen route states
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var showVoiceSheet by rememberSaveable { mutableStateOf(false) }
    var showCreateOutfitSheet by rememberSaveable { mutableStateOf(false) }
    var selectedItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var outfitDetail by remember { mutableStateOf<OutfitDetailTarget?>(null) }
    var lookToDelete by remember { mutableStateOf<SavedLook?>(null) }
    var deletingLookBusy by remember { mutableStateOf(false) }
    var pendingBulkDeleteItems by rememberSaveable { mutableStateOf(false) }
    var pendingBulkDeleteLooks by rememberSaveable { mutableStateOf(false) }
    var outfitToConfirmUnsave by remember { mutableStateOf<GeneratedOutfit?>(null) }
    var editingProfile by remember { mutableStateOf<UserProfile?>(null) }
    var showDeleteAccountSheet by rememberSaveable { mutableStateOf(false) }
    var deletingAccountBusy by remember { mutableStateOf(false) }
    var showChangeEmailSheet by rememberSaveable { mutableStateOf(false) }
    var changingEmailBusy by remember { mutableStateOf(false) }
    var showChangePasswordSheet by rememberSaveable { mutableStateOf(false) }
    var changingPasswordBusy by remember { mutableStateOf(false) }
    var showStyleSurvey by rememberSaveable { mutableStateOf(false) }
    var styleSurveyFromProfile by rememberSaveable { mutableStateOf(false) }
    var savingStyleSurvey by remember { mutableStateOf(false) }
    var activeProfileDetectionMode by remember { mutableStateOf<DetectionMode?>(null) }
    var styleSurveyCompletedLocal by rememberSaveable(uid) { mutableStateOf(false) }
    var shownAutoPromptThisLaunch by rememberSaveable(uid) { mutableStateOf(false) }
    val changelogStore = remember(context) { ChangelogStore(context) }
    val changelogEntries = remember(context) { ChangelogParser.loadFromAssets(context) }
    val lastSeenVersionCodeOrLoading by remember(changelogStore) {
        changelogStore.lastSeenVersionCodeFlow.map { it ?: -1 }
    }.collectAsStateWithLifecycle(initialValue = null)
    var whatsNewEntriesToShow by remember { mutableStateOf<List<ChangelogEntry>>(emptyList()) }
    var whatsNewTitleVersion by remember { mutableStateOf(BuildConfig.VERSION_NAME) }
    var showWhatsNewSheet by rememberSaveable { mutableStateOf(false) }
    var handledAutoWhatsNewThisLaunch by rememberSaveable(uid) { mutableStateOf(false) }
    val hasEmailAuth = remember(uid) { isEmailPasswordUser() }

    val itemsList = (itemsState as? UiState.Success)?.data.orEmpty()
    val looksList = (looksState as? UiState.Success)?.data.orEmpty()
    val photosList = (photosState as? UiState.Success)?.data.orEmpty()
    val currentProfileData = (profileState as? UiState.Success)?.data
    val profileNeedsSetup = profileState is UiState.Success && (
        currentProfileData == null ||
            currentProfileData.nickname.isBlank() ||
            currentProfileData.styleNotes.isBlank()
        )
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val wasPostSignUp = isPostSignUpPrompt
        val elapsedMs = System.currentTimeMillis() - lastPermissionLaunchAtMs
        isPostSignUpPrompt = false
        hasNotificationPermission = granted
        if (granted) {
            scope.launch { notificationStore.setPermissionDenied(false) }
            val action = pendingActionAfterPermission
            pendingActionAfterPermission = null
            action?.invoke()
        } else {
            pendingActionAfterPermission = null
            scope.launch { notificationStore.setPermissionDenied(true) }
            val activity = context as? Activity
            val permanentlyDenied = activity != null &&
                elapsedMs in 0L..450L &&
                !ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.POST_NOTIFICATIONS,
                )
            if (!wasPostSignUp && permanentlyDenied) {
                vm.showToast(
                    "Notifications are turned off. Tap Open notification settings to enable them.",
                    ToastType.INFO,
                )
            }
        }
    }

    val requestNotificationsWithExplanation: (() -> Unit) -> Unit = { onGranted ->
        if (NotificationChannels.hasNotificationPermission(context)) {
            hasNotificationPermission = true
            scope.launch { notificationStore.setPermissionDenied(false) }
            onGranted()
        } else {
            pendingActionAfterPermission = onGranted
            isPostSignUpPrompt = false
            showNotifExplanationDialog = true
        }
    }

    // Keep FCM topic subscriptions synced while signed in (wait for DataStore load)
    LaunchedEffect(uid, notificationSettingsOrNull?.trendsEnabled) {
        val loaded = notificationSettingsOrNull ?: return@LaunchedEffect
        NudgeScheduler.syncFcmTopics(
            signedIn = true,
            trendsEnabled = loaded.trendsEnabled,
        )
    }

    // Keep WorkManager schedule synced automatically when enabled and permission is granted
    LaunchedEffect(
        notificationSettingsOrNull?.nudgesEnabled,
        notificationSettingsOrNull?.frequency,
        notificationSettingsOrNull?.smartHour,
        notificationSettingsOrNull?.smartMinute,
        notificationSettingsOrNull?.smartActiveWeekdays,
        hasNotificationPermission,
    ) {
        val loaded = notificationSettingsOrNull ?: return@LaunchedEffect
        if (loaded.nudgesEnabled && hasNotificationPermission) {
            NudgeScheduler.schedulePeriodic(context, loaded)
        } else {
            NudgeScheduler.cancelPeriodic(context)
        }
    }

    // Handle notification tap routing (nudge item/look/today & FCM screen extra)
    LaunchedEffect(notificationRoute, itemsList, looksList) {
        val route = notificationRoute ?: return@LaunchedEffect
        navBarVisible = true
        when {
            route.targetType == NotificationChannels.TARGET_ITEM && !route.itemId.isNullOrBlank() -> {
                if (itemsList.any { it.id == route.itemId }) {
                    selectedItemId = route.itemId
                    onConsumeNotificationRoute()
                } else if (itemsState is UiState.Success) {
                    vm.selectTab(AppTab.WARDROBE)
                    onConsumeNotificationRoute()
                }
            }
            route.targetType == NotificationChannels.TARGET_LOOK && !route.lookId.isNullOrBlank() -> {
                val look = looksList.firstOrNull { it.id == route.lookId }
                if (look != null) {
                    outfitDetail = OutfitDetailTarget(
                        title = look.title,
                        occasion = look.occasion,
                        weather = look.weather.ifBlank { null },
                        why = look.why,
                        tip = look.tip,
                        itemIds = look.itemIds,
                        lookIdToDelete = look.id,
                    )
                    onConsumeNotificationRoute()
                } else if (looksState is UiState.Success) {
                    vm.setWardrobeSection(WardrobeSection.OUTFITS)
                    vm.selectTab(AppTab.WARDROBE)
                    onConsumeNotificationRoute()
                }
            }
            !route.screen.isNullOrBlank() -> {
                when (route.screen.lowercase()) {
                    "wardrobe" -> {
                        vm.setWardrobeSection(WardrobeSection.ITEMS)
                        vm.selectTab(AppTab.WARDROBE)
                    }
                    "looks" -> {
                        vm.setWardrobeSection(WardrobeSection.OUTFITS)
                        vm.selectTab(AppTab.WARDROBE)
                    }
                    "favorites" -> vm.openFavoritesSection()
                    "profile" -> vm.selectTab(AppTab.PROFILE)
                    else -> vm.selectTab(AppTab.TODAY)
                }
                onConsumeNotificationRoute()
            }
            else -> {
                vm.selectTab(AppTab.TODAY)
                onConsumeNotificationRoute()
            }
        }
    }

    // Open Style profile survey automatically right after sign-up, or once on next launch
    // for existing users without a saved style profile.
    val styleSurveyPrefKey = "style_survey_prompted_$uid"
    val surveyResolved = styleProfileState is UiState.Success && (
        (styleProfileState as UiState.Success).data != null ||
            styleSurveyCompletedLocal ||
            uiPrefs.getBoolean(styleSurveyPrefKey, false)
        )
    LaunchedEffect(styleProfileState) {
        val loaded = styleProfileState as? UiState.Success ?: return@LaunchedEffect
        if (loaded.data == null && !showStyleSurvey && !styleSurveyCompletedLocal && !uiPrefs.getBoolean(styleSurveyPrefKey, false)) {
            styleSurveyFromProfile = false
            showStyleSurvey = true
        }
    }

    val isNotificationPromptPending = remember(
        notificationSettingsOrNull,
        hasNotificationPermission,
    ) {
        val loaded = notificationSettingsOrNull ?: return@remember false
        NotificationSettingsStore.shouldShowPostSignUpNotificationPrompt(
            isAndroid13Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
            hasPermission = hasNotificationPermission,
            settings = loaded,
        )
    }

    // On Android 13+, ask once AFTER the style survey is saved or skipped (never on AuthScreen, never stacked).
    LaunchedEffect(
        surveyResolved,
        isNotificationPromptPending,
        hasNotificationPermission,
        showStyleSurvey,
        showLocationExplanationDialog,
        showWeatherSheet,
        shownAutoPromptThisLaunch,
    ) {
        if (!surveyResolved || showStyleSurvey || showLocationExplanationDialog || showWeatherSheet || shownAutoPromptThisLaunch) {
            return@LaunchedEffect
        }
        val loadedSettings = notificationSettingsOrNull ?: return@LaunchedEffect
        if (isNotificationPromptPending) {
            delay(700L)
            val stillNeedsPrompt = !showStyleSurvey &&
                !showLocationExplanationDialog &&
                !showWeatherSheet &&
                !shownAutoPromptThisLaunch &&
                NotificationSettingsStore.shouldShowPostSignUpNotificationPrompt(
                    isAndroid13Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
                    hasPermission = NotificationChannels.hasNotificationPermission(context),
                    settings = loadedSettings,
                )
            if (stillNeedsPrompt) {
                shownAutoPromptThisLaunch = true
                pendingActionAfterPermission = {
                    scope.launch {
                        notificationStore.setPermissionDenied(false)
                        notificationStore.setNudgesEnabled(true)
                    }
                }
                isPostSignUpPrompt = true
                showNotifExplanationDialog = true
                scope.launch { notificationStore.setAskedPostSignUpPrompt(true) }
            }
        }
    }

    val activeWeatherSelection = storedWeatherOrNull?.selection ?: WeatherSelection()
    val effectiveForecast = liveForecast ?: storedWeatherOrNull?.cachedForecast
    val weatherUiState = remember(
        activeWeatherSelection,
        effectiveForecast,
        weatherLoading,
        weatherFromCache,
        isOnline,
        weatherError,
        hasLocationPermission,
        citySuggestions,
        citySearchLoading,
        citySearchError,
    ) {
        WeatherUiState(
            selection = activeWeatherSelection,
            forecast = effectiveForecast,
            isLoading = weatherLoading,
            isFromCache = weatherFromCache,
            isOffline = !isOnline,
            errorMessage = weatherError,
            locationPermissionGranted = hasLocationPermission,
            citySuggestions = citySuggestions,
            citySearchLoading = citySearchLoading,
            citySearchError = citySearchError,
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasLocationPermission = granted
        if (granted) {
            weatherError = null
            forceNextWeatherRefresh = true
            weatherRefreshTick++
        } else {
            weatherError = "Location denied — search for your city instead."
            showWeatherSheet = true
        }
    }

    // Keep ViewModel synced with live weather summary + rich Gemini prompt text
    LaunchedEffect(weatherUiState.summaryText, weatherUiState.stylistPromptText) {
        vm.setLiveWeather(weatherUiState.summaryText, weatherUiState.stylistPromptText)
    }

    // Resolve device region/hemisphere for seasonal scenes when permission is granted
    // even if the user switched weather to a custom trip city or manual text.
    val storedDeviceLocation = storedWeatherOrNull?.deviceLocation
    LaunchedEffect(hasLocationPermission, storedDeviceLocation?.hasCoordinates, storedDeviceLocation?.countryCode) {
        if (!hasLocationPermission) return@LaunchedEffect
        if (storedDeviceLocation?.hasCoordinates == true && storedDeviceLocation.countryCode.isNotBlank()) {
            return@LaunchedEffect
        }
        val loc = LocationHelper.getApproximateLocation(context) ?: return@LaunchedEffect
        val code = SeasonalCalendar.normalizeCountryCode(loc.countryCode, loc.countryName)
        weatherStore.saveDeviceLocation(
            latitude = loc.latitude,
            longitude = loc.longitude,
            countryCode = code,
            region = loc.region,
        )
    }

    val activeSeasonalState = remember(
        seasonalToday,
        festivals,
        hasLocationPermission,
        storedDeviceLocation,
    ) {
        val localeInfo = if (hasLocationPermission && storedDeviceLocation != null && storedDeviceLocation.hasCoordinates) {
            UserLocaleInfo(
                latitude = storedDeviceLocation.latitude,
                longitude = storedDeviceLocation.longitude,
                countryCode = storedDeviceLocation.countryCode,
                region = storedDeviceLocation.region,
                hasLocation = true,
            )
        } else {
            UserLocaleInfo(
                latitude = null,
                longitude = null,
                countryCode = java.util.Locale.getDefault().country,
                region = "",
                hasLocation = false,
            )
        }
        SeasonalCalendar.resolve(
            today = seasonalToday,
            locale = localeInfo,
            festivals = festivals,
        )
    }

    LaunchedEffect(activeSeasonalState.activeTheme, frostController) {
        frostController.updateActiveTheme(activeSeasonalState.activeTheme)
    }

    // First time Today loads, ask once for approximate location (only after survey & notifications; never back-to-back).
    LaunchedEffect(
        currentTab,
        surveyResolved,
        isNotificationPromptPending,
        storedWeatherOrNull?.selection?.mode,
        storedWeatherOrNull?.selection?.askedLocationPermission,
        hasLocationPermission,
        showNotifExplanationDialog,
        showStyleSurvey,
        showWeatherSheet,
        isPostSignUpPrompt,
        shownAutoPromptThisLaunch,
    ) {
        if (!surveyResolved || showStyleSurvey || showNotifExplanationDialog || showWeatherSheet || isPostSignUpPrompt || isNotificationPromptPending || shownAutoPromptThisLaunch) {
            return@LaunchedEffect
        }
        val loaded = storedWeatherOrNull ?: return@LaunchedEffect
        if (
            currentTab == AppTab.TODAY &&
            loaded.selection.mode == WeatherMode.AUTO &&
            !loaded.selection.askedLocationPermission &&
            !hasLocationPermission
        ) {
            delay(700L)
            if (
                currentTab == AppTab.TODAY &&
                !showStyleSurvey &&
                !showNotifExplanationDialog &&
                !showWeatherSheet &&
                !isPostSignUpPrompt &&
                !shownAutoPromptThisLaunch &&
                !LocationHelper.hasCoarseLocationPermission(context)
            ) {
                shownAutoPromptThisLaunch = true
                showLocationExplanationDialog = true
                scope.launch { weatherStore.setAskedLocationPermission(true) }
            }
        }
    }

    // Fetch / refresh live weather with 30-minute DataStore cache and offline fallback
    LaunchedEffect(
        storedWeatherOrNull?.selection?.mode,
        storedWeatherOrNull?.selection?.latitude,
        storedWeatherOrNull?.selection?.longitude,
        storedWeatherOrNull?.selection?.cityName,
        hasLocationPermission,
        isOnline,
        weatherRefreshTick,
    ) {
        val loaded = storedWeatherOrNull ?: return@LaunchedEffect
        val sel = loaded.selection
        val cached = liveForecast ?: loaded.cachedForecast
        val force = forceNextWeatherRefresh
        forceNextWeatherRefresh = false

        when (sel.mode) {
            WeatherMode.MANUAL -> {
                weatherLoading = false
                weatherError = null
                weatherFromCache = false
            }

            WeatherMode.CUSTOM_CITY -> {
                if (!sel.hasCoords) {
                    weatherLoading = false
                    return@LaunchedEffect
                }
                val cacheMatches = cached != null &&
                    abs(cached.latitude - sel.latitude) < 0.05 &&
                    abs(cached.longitude - sel.longitude) < 0.05
                if (!force && cacheMatches && LiveWeatherClient.isCacheFresh(cached.fetchedAtMs)) {
                    liveForecast = cached
                    weatherFromCache = true
                    weatherError = null
                    weatherLoading = false
                    return@LaunchedEffect
                }
                if (!isOnline) {
                    if (cacheMatches) {
                        liveForecast = cached
                        weatherFromCache = true
                        weatherError = null
                    } else {
                        weatherError = "You're offline. Connect to load weather for ${sel.cityName}."
                    }
                    weatherLoading = false
                    return@LaunchedEffect
                }
                weatherLoading = true
                weatherError = null
                val res = LiveWeatherClient.fetchForecast(sel.cityName, sel.latitude, sel.longitude)
                weatherLoading = false
                res.onSuccess { forecast ->
                    liveForecast = forecast
                    weatherFromCache = false
                    weatherError = null
                    weatherStore.saveCachedForecast(forecast)
                }.onFailure { err ->
                    if (cacheMatches) {
                        liveForecast = cached
                        weatherFromCache = true
                    }
                    weatherError = err.message ?: "Couldn't load live weather."
                }
            }

            WeatherMode.AUTO -> {
                if (!hasLocationPermission) {
                    weatherLoading = false
                    return@LaunchedEffect
                }
                if (!force && cached != null && LiveWeatherClient.isCacheFresh(cached.fetchedAtMs)) {
                    liveForecast = cached
                    weatherFromCache = true
                    weatherError = null
                    weatherLoading = false
                    return@LaunchedEffect
                }
                if (!isOnline) {
                    if (cached != null) {
                        liveForecast = cached
                        weatherFromCache = true
                        weatherError = null
                    } else {
                        weatherError = "You're offline. Connect to load live weather."
                    }
                    weatherLoading = false
                    return@LaunchedEffect
                }
                weatherLoading = true
                weatherError = null
                val loc = LocationHelper.getApproximateLocation(context)
                if (loc == null) {
                    weatherLoading = false
                    weatherError = "Couldn't detect your approximate area. Pick a city instead."
                    return@LaunchedEffect
                }
                weatherStore.saveDeviceLocation(
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    countryCode = SeasonalCalendar.normalizeCountryCode(loc.countryCode, loc.countryName),
                    region = loc.region,
                )
                val res = LiveWeatherClient.fetchForecast(loc.cityName, loc.latitude, loc.longitude)
                weatherLoading = false
                res.onSuccess { forecast ->
                    liveForecast = forecast
                    weatherFromCache = false
                    weatherError = null
                    weatherStore.saveCachedForecast(forecast)
                }.onFailure { err ->
                    if (cached != null) {
                        liveForecast = cached
                        weatherFromCache = true
                    }
                    weatherError = err.message ?: "Couldn't load live weather."
                }
            }
        }
    }

    val anySheetOpen = showAddSheet ||
        showVoiceSheet ||
        photoQueue.isNotEmpty() ||
        showCreateOutfitSheet ||
        outfitDetail != null ||
        lookToDelete != null ||
        pendingBulkDeleteItems ||
        pendingBulkDeleteLooks ||
        outfitToConfirmUnsave != null ||
        editingProfile != null ||
        showDeleteAccountSheet ||
        showChangeEmailSheet ||
        showChangePasswordSheet ||
        showNotifExplanationDialog ||
        showLocationExplanationDialog ||
        showWeatherSheet ||
        showWhatsNewSheet
    val selectedItem = remember(selectedItemId, itemsList) {
        selectedItemId?.let { id -> itemsList.firstOrNull { it.id == id } }
    }

    // Play a subtle reject haptic whenever an error toast is shown.
    LaunchedEffect(toast?.id) {
        if (toast?.type == ToastType.ERROR) {
            haptics?.reject()
        }
    }

    // "What's new" popup: never show on fresh installs (just record current version),
    // and after updates show once on Today after survey and permission prompts are done.
    LaunchedEffect(
        lastSeenVersionCodeOrLoading,
        surveyResolved,
        isNotificationPromptPending,
        showStyleSurvey,
        showNotifExplanationDialog,
        showLocationExplanationDialog,
        showWeatherSheet,
        shownAutoPromptThisLaunch,
        currentTab,
        selectedItem,
        activeProfileDetectionMode,
        anySheetOpen,
        handledAutoWhatsNewThisLaunch,
    ) {
        val lastSeen = lastSeenVersionCodeOrLoading ?: return@LaunchedEffect
        val installed = BuildConfig.VERSION_CODE
        if (lastSeen == -1) {
            changelogStore.saveLastSeenVersionCode(installed)
            handledAutoWhatsNewThisLaunch = true
            return@LaunchedEffect
        }
        if (installed <= lastSeen || handledAutoWhatsNewThisLaunch) {
            return@LaunchedEffect
        }
        val newerEntries = ChangelogParser.entriesToShowAfterUpdate(changelogEntries, lastSeen, installed)
        if (newerEntries.isEmpty()) {
            changelogStore.saveLastSeenVersionCode(installed)
            handledAutoWhatsNewThisLaunch = true
            return@LaunchedEffect
        }
        if (
            !surveyResolved ||
            showStyleSurvey ||
            isNotificationPromptPending ||
            showNotifExplanationDialog ||
            showLocationExplanationDialog ||
            showWeatherSheet ||
            shownAutoPromptThisLaunch ||
            currentTab != AppTab.TODAY ||
            selectedItem != null ||
            activeProfileDetectionMode != null ||
            anySheetOpen
        ) {
            return@LaunchedEffect
        }
        delay(500L)
        if (
            !showStyleSurvey &&
            !showNotifExplanationDialog &&
            !showLocationExplanationDialog &&
            !showWeatherSheet &&
            currentTab == AppTab.TODAY &&
            selectedItem == null &&
            activeProfileDetectionMode == null &&
            !showWhatsNewSheet &&
            !handledAutoWhatsNewThisLaunch
        ) {
            handledAutoWhatsNewThisLaunch = true
            whatsNewTitleVersion = newerEntries.first().versionName
            whatsNewEntriesToShow = newerEntries
            showWhatsNewSheet = true
        }
    }

    // Highlight Looks tab when Wardrobe is showing Outfits or Favorites
    val highlightedTab = if (currentTab == AppTab.WARDROBE && wardrobeSection != WardrobeSection.ITEMS) {
        AppTab.LOOKS
    } else {
        currentTab
    }

    BackHandler(enabled = selectedItem == null && !isSelecting && currentTab != AppTab.TODAY) {
        navBarVisible = true
        vm.selectTab(AppTab.TODAY)
    }

    val hazeState = rememberHazeState()

    CompositionLocalProvider(LocalHazeState provides hazeState) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 480.dp),
            ) {
                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = {
                        (fadeIn(tween(180)) +
                            slideInVertically(spring(stiffness = 320f, dampingRatio = 0.85f)) { 28 } +
                            scaleIn(initialScale = 0.985f, animationSpec = tween(220))) togetherWith
                            fadeOut(tween(120))
                    },
                    label = "tabContent",
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState),
                ) { tab ->
                when (tab) {
                    AppTab.TODAY -> TodayScreen(
                        nickname = (profileState as? UiState.Success)?.data?.nickname.orEmpty(),
                        isOnline = isOnline,
                        items = itemsList,
                        savedLooks = looksList,
                        itemsLoaded = itemsState is UiState.Success,
                        occasion = occasion,
                        weather = weather,
                        notes = notes,
                        requiredPieceId = requiredPieceId,
                        outfits = outfits,
                        worthAdding = worthAdding,
                        meta = meta,
                        isLoading = stylistLoading,
                        regeneratingIndex = regeneratingIndex,
                        savingOutfitKey = savingOutfitKey,
                        boopLine = boopLine,
                        scrollToResultsTick = scrollToResultsTick,
                        navBarVisible = navBarVisible,
                        anySheetOpen = anySheetOpen,
                        imageCache = vm.imageCache,
                        loadImageDoc = vm::loadItemImageDoc,
                        onNavBarVisibilityChange = { navBarVisible = it },
                        onSelectOccasion = vm::setOccasion,
                        weatherState = weatherUiState,
                        onOpenWeatherSheet = { showWeatherSheet = true },
                        onRetryWeather = {
                            forceNextWeatherRefresh = true
                            weatherRefreshTick++
                        },
                        onNotesChange = vm::setNotes,
                        onClearRequiredPiece = vm::clearRequiredPiece,
                        onBoopMomo = vm::boopMomo,
                        onGoToWardrobe = {
                            navBarVisible = true
                            vm.selectTab(AppTab.WARDROBE)
                        },
                        onStyleMe = vm::styleMe,
                        onSaveToggle = { outfit ->
                            val existing = vm.savedLookForOutfit(outfit)
                            if (existing != null && existing.favorite) {
                                outfitToConfirmUnsave = outfit
                            } else {
                                vm.toggleSaveOutfit(outfit)
                            }
                        },
                        onFavoriteToggle = vm::toggleFavoriteOutfit,
                        onTryAnother = vm::tryAnother,
                        onOpenOutfit = { outfit: GeneratedOutfit, activeMeta: StylistMeta ->
                            outfitDetail = OutfitDetailTarget(
                                title = outfit.title,
                                occasion = activeMeta.occasion,
                                weather = activeMeta.weather,
                                why = outfit.why,
                                tip = outfit.tip,
                                itemIds = outfit.itemIds,
                                outfitForFavorite = outfit,
                            )
                        },
                        onOpenFavoriteLook = { look ->
                            outfitDetail = OutfitDetailTarget(
                                title = look.title,
                                occasion = look.occasion,
                                weather = look.weather.ifBlank { null },
                                why = look.why,
                                tip = look.tip,
                                itemIds = look.itemIds,
                                lookIdToDelete = look.id,
                            )
                        },
                        onSeeAllFavorites = {
                            navBarVisible = true
                            vm.openFavoritesSection()
                        },
                        styleRemaining = styleRemaining,
                        isExempt = isExempt,
                        resetTimeLabel = resetTimeLabel,
                        sharedDailyLimitMessage = sharedDailyLimitMessage,
                        onTalkToMomo = {
                            frostController.triggerEarlyThaw()
                            showVoiceSheet = true
                        },
                        onVoiceError = { msg -> vm.showToast(msg, ToastType.ERROR) },
                        includeNewBuys = includeNewBuys,
                        onToggleIncludeNewBuys = vm::setIncludeNewBuys,
                        newBuys = newBuys,
                        userCountryCode = remember(
                            activeWeatherSelection.country,
                            activeWeatherSelection.mode,
                            storedDeviceLocation?.countryCode,
                            context,
                        ) {
                            val weatherCityCountry = when (activeWeatherSelection.mode) {
                                com.example.weather.WeatherMode.CUSTOM_CITY ->
                                    activeWeatherSelection.country.ifBlank { storedDeviceLocation?.countryCode.orEmpty() }
                                else ->
                                    storedDeviceLocation?.countryCode.orEmpty()
                            }
                            val tm = runCatching {
                                context.getSystemService(android.telephony.TelephonyManager::class.java)
                            }.getOrNull()
                            com.example.data.resolveShoppingCountryCode(
                                weatherCityCountry = weatherCityCountry,
                                simCountry = runCatching { tm?.simCountryIso }.getOrNull(),
                                networkCountry = runCatching { tm?.networkCountryIso }.getOrNull(),
                                localeCountry = java.util.Locale.getDefault().country,
                            )
                        },
                    )

                    AppTab.WARDROBE, AppTab.LOOKS -> WardrobeScreen(
                        itemsState = itemsState,
                        looksState = looksState,
                        section = wardrobeSection,
                        sortOrder = wardrobeSort,
                        outfitSort = outfitSort,
                        favoriteSort = favoriteSort,
                        itemsListView = wardrobeListView,
                        selectedCategoryTab = wardrobeCategoryTab,
                        selectedAccessorySubFilter = wardrobeAccessorySubFilter,
                        selectedColourFilter = wardrobeColourFilter,
                        selectedPatternFilter = wardrobePatternFilter,
                        selectedWearFilter = wardrobeWearFilter,
                        selectedOutfitOccasion = outfitOccasionFilter,
                        searchQuery = wardrobeSearch,
                        addingSample = addingSample,
                        navBarVisible = navBarVisible,
                        anySheetOpen = anySheetOpen,
                        isSelecting = isSelecting,
                        selectedItemIds = selectedItemIds,
                        selectedLookIds = selectedLookIds,
                        pendingDeleteItemIds = pendingDeleteItemIds,
                        pendingDeleteLookIds = pendingDeleteLookIds,
                        imageCache = vm.imageCache,
                        loadImageDoc = vm::loadItemImageDoc,
                        onNavBarVisibilityChange = { navBarVisible = it },
                        onSectionSelect = vm::setWardrobeSection,
                        onCycleSort = vm::cycleWardrobeSort,
                        onSortSelect = vm::setWardrobeSort,
                        onCycleOutfitSort = vm::cycleOutfitSort,
                        onCycleFavoriteSort = vm::cycleFavoriteSort,
                        onToggleItemsView = vm::toggleWardrobeListView,
                        onCategoryTabSelect = vm::setWardrobeCategoryTab,
                        onAccessorySubFilterSelect = vm::setWardrobeAccessorySubFilter,
                        onColourFilterSelect = vm::setWardrobeColourFilter,
                        onPatternFilterSelect = vm::setWardrobePatternFilter,
                        onWearFilterSelect = vm::setWardrobeWearFilter,
                        onOutfitOccasionSelect = vm::setOutfitOccasionFilter,
                        onClearFilters = vm::clearWardrobeFilters,
                        onSearchChange = vm::setWardrobeSearch,
                        onAddPiece = { showAddSheet = true },
                        onAddSampleWardrobe = vm::addSampleWardrobe,
                        onRemoveSampleItems = vm::removeSampleItems,
                        onItemClick = { selectedItemId = it.id },
                        onLookClick = { look ->
                            outfitDetail = OutfitDetailTarget(
                                title = look.title,
                                occasion = look.occasion,
                                weather = look.weather.ifBlank { null },
                                why = look.why,
                                tip = look.tip,
                                itemIds = look.itemIds,
                                lookIdToDelete = look.id,
                            )
                        },
                        onRemixLook = { look ->
                            navBarVisible = true
                            vm.remixLook(look)
                        },
                        onToggleFavoriteLook = vm::toggleFavoriteLook,
                        onEnterSelectionMode = vm::enterSelectionMode,
                        onExitSelectionMode = vm::exitSelectionMode,
                        onToggleItemSelected = vm::toggleItemSelected,
                        onSelectItemId = vm::selectItemId,
                        onSetItemsSelectedBatch = vm::setItemsSelectedBatch,
                        onToggleLookSelected = vm::toggleLookSelected,
                        onSetLooksSelectedBatch = vm::setLooksSelectedBatch,
                        onRequestBulkDeleteItems = {
                            if (selectedItemIds.isNotEmpty()) pendingBulkDeleteItems = true
                        },
                        onRequestBulkDeleteLooks = {
                            if (selectedLookIds.isNotEmpty()) pendingBulkDeleteLooks = true
                        },
                        onBulkSetFavorites = vm::bulkSetLooksFavorite,
                        onCreateOutfit = { showCreateOutfitSheet = true },
                        onGoToStylist = {
                            navBarVisible = true
                            vm.selectTab(AppTab.TODAY)
                        },
                        onBack = {
                            navBarVisible = true
                            vm.selectTab(AppTab.TODAY)
                        },
                    )

                    AppTab.PROFILE -> ProfileScreen(
                        email = email,
                        hasEmailPasswordAuth = hasEmailAuth,
                        profileState = profileState,
                        itemsState = itemsState,
                        looksState = looksState,
                        anySheetOpen = anySheetOpen,
                        onNavBarVisibilityChange = { navBarVisible = it },
                        onEditProfile = { editingProfile = it },
                        onSaveStyleNotes = vm::saveStyleNotes,
                        onRemoveSampleItems = vm::removeSampleItems,
                        onChangeEmail = { showChangeEmailSheet = true },
                        onChangePassword = { showChangePasswordSheet = true },
                        onSignOut = { signOutUser(credentialManager, scope) },
                        onDeleteAccount = { showDeleteAccountSheet = true },
                        onOpenFavorites = {
                            navBarVisible = true
                            vm.openFavoritesSection()
                        },
                        onOpenItem = { itemId ->
                            selectedItemId = itemId
                        },
                        isExempt = isExempt,
                        styleUsed = todayUsage.style,
                        styleLimit = usageLimits.styleDaily,
                        tagUsed = todayUsage.tag,
                        tagLimit = usageLimits.tagDaily,
                        resetTimeLabel = resetTimeLabel,
                        holidayAnimationsEnabled = holidayAnimationsEnabled,
                        onToggleHolidayAnimations = { enabled ->
                            holidayAnimationsEnabled = enabled
                            uiPrefs.edit { putBoolean("holiday_animations_enabled", enabled) }
                        },
                        seasonalScenesSubtitle = activeSeasonalState.subtitle,
                        onPreviewSeasonalScene = {
                            frostController.triggerPreview()
                        },
                        hapticsEnabled = hapticsEnabled,
                        onToggleHaptics = onToggleHaptics,
                        onOpenWhatsNew = {
                            val entries = ChangelogParser.entriesForCurrentVersion(
                                changelogEntries,
                                BuildConfig.VERSION_CODE,
                            )
                            whatsNewTitleVersion = entries.firstOrNull()?.versionName ?: BuildConfig.VERSION_NAME
                            whatsNewEntriesToShow = entries
                            showWhatsNewSheet = true
                        },
                        styleProfileSummary = (styleProfileState as? UiState.Success)?.data?.summaryLine()
                            ?: "Tell Momo your fit, styles & colours",
                        styleProfile = (styleProfileState as? UiState.Success)?.data,
                        onOpenStyleSurvey = {
                            styleSurveyFromProfile = true
                            showStyleSurvey = true
                        },
                        onDetectBodyType = {
                            activeProfileDetectionMode = DetectionMode.BODY_TYPE
                        },
                        onDetectFaceShape = {
                            activeProfileDetectionMode = DetectionMode.FACE_SHAPE
                        },
                        onVoiceError = { msg -> vm.showToast(msg, ToastType.ERROR) },
                        notificationSettings = notificationSettings,
                        notificationPermissionDenied = !hasNotificationPermission && notificationSettings.permissionDenied,
                        notificationPermissionGranted = hasNotificationPermission,
                        onToggleNudges = { enabled ->
                            if (enabled) {
                                requestNotificationsWithExplanation {
                                    scope.launch {
                                        notificationStore.setPermissionDenied(false)
                                        notificationStore.setNudgesEnabled(true)
                                    }
                                }
                            } else {
                                scope.launch {
                                    notificationStore.setNudgesEnabled(false)
                                }
                            }
                        },
                        onSelectNudgeFrequency = { freq ->
                            scope.launch { notificationStore.setFrequency(freq) }
                        },
                        onToggleAiNudges = { enabled ->
                            scope.launch { notificationStore.setAiNudgesEnabled(enabled) }
                        },
                        onToggleTrendAlerts = { enabled ->
                            scope.launch { notificationStore.setTrendsEnabled(enabled) }
                        },
                        onSendTestNudge = {
                            requestNotificationsWithExplanation {
                                NudgeScheduler.enqueueTestNudge(context)
                                vm.showToast("Test nudge sent!", ToastType.INFO)
                            }
                        },
                        onOpenNotificationSettings = {
                            NotificationChannels.openNotificationSettings(context)
                        },
                        onBack = {
                            navBarVisible = true
                            vm.selectTab(AppTab.TODAY)
                        },
                    )
                }
            }

            // Floating island bottom navigation bar (hidden during multi-select mode)
            ClosetFloatingNavBar(
                currentTab = highlightedTab,
                isVisible = (navBarVisible || anySheetOpen) && !isSelecting,
                pendingPhotoCount = photoQueue.size,
                profileNeedsSetup = profileNeedsSetup,
                avatarStyleIndex = currentProfileData?.avatarStyle ?: 0,
                avatarBase64 = currentProfileData?.avatarBase64,
                frostController = frostController,
                holidayAnimationsEnabled = holidayAnimationsEnabled && selectedItem == null && !anySheetOpen && !isSelecting && !showStyleSurvey && activeProfileDetectionMode == null,
                onSelectTab = { tab ->
                    navBarVisible = true
                    // QA-39: switching tabs closes an open item page instead of leaving it on top.
                    selectedItemId = null
                    if (tab == AppTab.WARDROBE) {
                        vm.setWardrobeSection(WardrobeSection.ITEMS)
                    }
                    vm.selectTab(tab)
                },
                onAddClick = {
                    showAddSheet = true
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            )

            // Full-screen Item page sliding in from the right (spring 320/30 -> ~0.85 damping)
            AnimatedVisibility(
                visible = selectedItem != null,
                enter = slideInHorizontally(spring(stiffness = 320f, dampingRatio = 0.85f)) { it } + fadeIn(tween(150)),
                exit = slideOutHorizontally(spring(stiffness = 320f, dampingRatio = 0.90f)) { it } + fadeOut(tween(120)),
                modifier = Modifier.fillMaxSize(),
            ) {
                selectedItem?.let { item ->
                    ItemDetailScreen(
                        item = item,
                        allItems = itemsList,
                        allPhotos = photosList,
                        allLooks = looksList,
                        imageCache = vm.imageCache,
                        loadImageDoc = vm::loadItemImageDoc,
                        isProcessing = itemProcessingId == item.id,
                        studioRendersEnabled = studioRendersEnabled,
                        canUndoStudioRender = studioRenderUndo?.itemId == item.id,
                        onBack = { selectedItemId = null },
                        onStyleIt = {
                            selectedItemId = null
                            vm.styleAroundPiece(item.id)
                        },
                        onUpdateItem = { name, category, colour, tagsCsv, onDone ->
                            vm.updateItem(item.id, name, category, colour, tagsCsv, onDone)
                        },
                        onDeleteItem = {
                            vm.deleteItem(item) { selectedItemId = null }
                        },
                        onReplaceImageUri = { uri -> vm.replaceItemImageFromUri(item, uri) },
                        onRecutFromPhoto = { photo -> vm.recutItemFromPhoto(item, photo) },
                        onMakeStudioRender = { vm.makeStudioRenderForItem(item) },
                        onUndoStudioRender = { vm.undoStudioRender(item) },
                        onOpenLook = { look ->
                            outfitDetail = OutfitDetailTarget(
                                title = look.title,
                                occasion = look.occasion,
                                weather = look.weather.ifBlank { null },
                                why = look.why,
                                tip = look.tip,
                                itemIds = look.itemIds,
                                lookIdToDelete = look.id,
                            )
                        },
                        onToggleFavoriteLook = vm::toggleFavoriteLook,
                        onShareUnavailable = { vm.showToast("Add an image first to share this piece.", ToastType.INFO) },
                    )
                }
            }

            // Offline banner
            OfflineBanner(
                isOnline = isOnline,
                modifier = Modifier.align(Alignment.TopCenter),
            )

            // Top-center Toast notifications
            ClosetToastHost(
                toast = toast,
                onDismiss = vm::dismissToast,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            }
        }
    }

    // ---- Modal Bottom Sheets ----

    if (showVoiceSheet) {
        MomoVoiceSheet(
            nickname = currentProfileData?.nickname.orEmpty(),
            items = itemsList,
            styleNotes = currentProfileData?.styleNotes.orEmpty(),
            onDismiss = { showVoiceSheet = false },
            onBeforeStart = { vm.reserveVoiceSession() },
        )
    }

    if (showAddSheet || photoQueue.isNotEmpty()) {
        AddPhotoQueueSheet(
            queue = photoQueue,
            showBlankForm = showBlankCardForm,
            onDismissRequest = {
                vm.cancelAndClearQueue()
                showAddSheet = false
            },
            onEnqueuePhotos = vm::enqueuePhotoUris,
            onOpenBlankForm = vm::openBlankCardForm,
            onCloseBlankForm = vm::closeBlankCardForm,
            onSaveManualItem = { n, c, col, tags ->
                vm.saveManualItem(n, c, col, tags) {
                    haptics?.confirm()
                    showAddSheet = false
                }
            },
            onSelectPerson = vm::selectPersonForActivePhoto,
            onUpdateReviewCard = vm::updateReviewCardFields,
            onDismissCardMatch = vm::dismissCardMatch,
            onRemoveReviewCard = vm::removeReviewCard,
            onRetryCutout = vm::retryCutoutForReviewCard,
            onRetryActivePhoto = vm::retryActivePhoto,
            onSaveActiveReview = {
                vm.saveActivePhotoReview {
                    haptics?.confirm()
                    showAddSheet = false
                }
            },
            onSkipActivePhoto = {
                vm.skipActivePhoto { showAddSheet = false }
            },
            onShowError = { msg -> vm.showToast(msg, ToastType.ERROR) },
            tagRemaining = tagRemaining,
            isExempt = isExempt,
            resetTimeLabel = resetTimeLabel,
            onKeepForLater = {
                vm.keepQueueForLater()
                showAddSheet = false
            },
            onAddWithoutAi = vm::switchActivePhotoToManual,
        )
    }

    if (showCreateOutfitSheet) {
        CreateOutfitSheet(
            items = itemsList,
            imageCache = vm.imageCache,
            loadImageDoc = vm::loadItemImageDoc,
            onDismiss = { showCreateOutfitSheet = false },
            onSaveOutfit = { title, occ, ids ->
                vm.saveCustomOutfit(title, occ, ids) {
                    showCreateOutfitSheet = false
                }
            },
        )
    }

    outfitDetail?.let { detail ->
        val itemMap = remember(itemsList) { itemsList.associateBy { it.id } }
        val resolved = detail.itemIds.mapNotNull { itemMap[it] }
        val missingCount = (detail.itemIds.size - resolved.size).coerceAtLeast(0)
        val liveSavedLook = detail.lookIdToDelete?.let { delId -> looksList.firstOrNull { it.id == delId } }
            ?: detail.outfitForFavorite?.let { vm.savedLookForOutfit(it) }
        val isDetailFavorite = liveSavedLook?.favorite ?: false
        val onToggleDetailFavorite: (() -> Unit)? = when {
            liveSavedLook != null -> { { vm.toggleFavoriteLook(liveSavedLook) } }
            detail.outfitForFavorite != null -> { { vm.toggleFavoriteOutfit(detail.outfitForFavorite) } }
            else -> null
        }
        OutfitSheet(
            title = detail.title,
            occasion = detail.occasion,
            weather = detail.weather,
            why = detail.why,
            tip = detail.tip,
            items = resolved,
            missingCount = missingCount,
            imageCache = vm.imageCache,
            loadImageDoc = vm::loadItemImageDoc,
            onDismiss = { outfitDetail = null },
            onOpenItem = { piece ->
                outfitDetail = null
                selectedItemId = piece.id
            },
            onDeleteLook = detail.lookIdToDelete?.let { delId ->
                {
                    lookToDelete = looksList.firstOrNull { it.id == delId }
                        ?: SavedLook(id = delId, title = detail.title)
                }
            },
            isFavorite = if (onToggleDetailFavorite != null) isDetailFavorite else null,
            onToggleFavorite = onToggleDetailFavorite,
        )
    }

    lookToDelete?.let { look ->
        DeleteLookSheet(
            title = look.title,
            isBusy = deletingLookBusy,
            onDismiss = { if (!deletingLookBusy) lookToDelete = null },
            onConfirmDelete = {
                deletingLookBusy = true
                vm.deleteLook(look.id) {
                    deletingLookBusy = false
                    lookToDelete = null
                    outfitDetail = null
                }
            },
        )
    }

    if (pendingBulkDeleteItems) {
        val affectedOutfitsCount = remember(looksList, selectedItemIds) {
            looksList.count { look -> look.itemIds.any { it in selectedItemIds } }
        }
        ConfirmBulkDeleteSheet(
            count = selectedItemIds.size,
            isItems = true,
            affectedOutfitsCount = affectedOutfitsCount,
            onDismiss = { pendingBulkDeleteItems = false },
            onConfirmDelete = {
                val ids = selectedItemIds
                pendingBulkDeleteItems = false
                vm.scheduleBulkDeleteItems(ids)
            },
        )
    }

    if (pendingBulkDeleteLooks) {
        ConfirmBulkDeleteSheet(
            count = selectedLookIds.size,
            isItems = false,
            onDismiss = { pendingBulkDeleteLooks = false },
            onConfirmDelete = {
                val ids = selectedLookIds
                pendingBulkDeleteLooks = false
                vm.scheduleBulkDeleteLooks(ids)
            },
        )
    }

    outfitToConfirmUnsave?.let { outfit ->
        ConfirmUnsaveFavoriteSheet(
            title = outfit.title,
            onDismiss = { outfitToConfirmUnsave = null },
            onConfirmRemove = {
                outfitToConfirmUnsave = null
                vm.toggleSaveOutfit(outfit, forceRemoveFavorite = true)
            },
        )
    }

    editingProfile?.let { prof ->
        EditProfileSheet(
            profile = prof,
            onDismiss = { editingProfile = null },
            onCompressAvatar = vm::compressAvatarUri,
            onSave = { nick, style, base64 ->
                vm.saveProfile(nick, style, base64) {
                    editingProfile = null
                }
            },
            onShowError = { msg -> vm.showToast(msg, ToastType.ERROR) },
        )
    }

    if (showDeleteAccountSheet) {
        DeleteAccountSheet(
            isBusy = deletingAccountBusy,
            onDismiss = { if (!deletingAccountBusy) showDeleteAccountSheet = false },
            onConfirmDelete = {
                deletingAccountBusy = true
                vm.deleteAccount(
                    onComplete = {
                        deletingAccountBusy = false
                        showDeleteAccountSheet = false
                        vm.showToast("Your account was deleted", ToastType.INFO)
                        signOutUser(credentialManager, scope)
                    },
                    onError = { msg ->
                        deletingAccountBusy = false
                        vm.showToast(msg, ToastType.ERROR)
                    },
                )
            },
        )
    }

    if (showChangeEmailSheet) {
        ChangeEmailSheet(
            currentEmail = email,
            isBusy = changingEmailBusy,
            onDismiss = { if (!changingEmailBusy) showChangeEmailSheet = false },
            onSubmit = { newEmail ->
                if (newEmail.equals(email, ignoreCase = true)) {
                    vm.showToast("That's already your email.", ToastType.INFO)
                    return@ChangeEmailSheet
                }
                changingEmailBusy = true
                scope.launch {
                    requestEmailChange(newEmail)
                        .onSuccess {
                            changingEmailBusy = false
                            showChangeEmailSheet = false
                            vm.showToast(
                                "Confirmation link sent to $newEmail. Your email changes once you open it.",
                                ToastType.SUCCESS,
                            )
                        }
                        .onFailure { err ->
                            changingEmailBusy = false
                            vm.showToast(err.message ?: "Couldn't send confirmation link.", ToastType.ERROR)
                        }
                }
            },
        )
    }

    if (showChangePasswordSheet) {
        ChangePasswordSheet(
            isBusy = changingPasswordBusy,
            onDismiss = { if (!changingPasswordBusy) showChangePasswordSheet = false },
            onSubmit = { currentPassword, newPassword ->
                if (currentPassword == newPassword) {
                    vm.showToast("Choose a password you haven't been using.", ToastType.INFO)
                    return@ChangePasswordSheet
                }
                changingPasswordBusy = true
                scope.launch {
                    changeUserPassword(currentPassword, newPassword)
                        .onSuccess {
                            changingPasswordBusy = false
                            showChangePasswordSheet = false
                            vm.showToast("Password changed", ToastType.SUCCESS)
                        }
                        .onFailure { err ->
                            changingPasswordBusy = false
                            vm.showToast(err.message ?: "Couldn't change password.", ToastType.ERROR)
                        }
                }
            },
        )
    }

    if (showNotifExplanationDialog) {
        NotificationExplanationDialog(
            onConfirm = {
                showNotifExplanationDialog = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    lastPermissionLaunchAtMs = System.currentTimeMillis()
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    isPostSignUpPrompt = false
                    val action = pendingActionAfterPermission
                    pendingActionAfterPermission = null
                    action?.invoke()
                }
            },
            onDismiss = {
                showNotifExplanationDialog = false
                isPostSignUpPrompt = false
                pendingActionAfterPermission = null
                scope.launch { notificationStore.setNudgesEnabled(false) }
            },
        )
    }

    if (showLocationExplanationDialog) {
        LocationExplanationDialog(
            onAllow = {
                showLocationExplanationDialog = false
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            },
            onEnterCityInstead = {
                showLocationExplanationDialog = false
                showWeatherSheet = true
            },
        )
    }

    if (showWeatherSheet) {
        WeatherSheet(
            state = weatherUiState,
            onDismiss = {
                showWeatherSheet = false
                citySuggestions = emptyList()
                citySearchError = null
            },
            onSearchCities = { query ->
                if (query.length < 2) {
                    citySuggestions = emptyList()
                    citySearchError = null
                    citySearchLoading = false
                } else {
                    citySearchLoading = true
                    citySearchError = null
                    scope.launch {
                        LiveWeatherClient.searchCities(query)
                            .onSuccess { results ->
                                citySearchLoading = false
                                citySuggestions = results
                            }
                            .onFailure { err ->
                                citySearchLoading = false
                                citySuggestions = emptyList()
                                citySearchError = err.message
                            }
                    }
                }
            },
            onSelectCity = { city ->
                citySuggestions = emptyList()
                citySearchError = null
                scope.launch {
                    weatherStore.selectCustomCity(city, activeWeatherSelection.dateOffsetDays)
                    forceNextWeatherRefresh = true
                    weatherRefreshTick++
                }
            },
            onSelectDateOffset = { offset ->
                scope.launch {
                    weatherStore.setDateOffset(offset)
                }
            },
            onSaveManualWeather = { manual ->
                scope.launch {
                    weatherStore.setManualWeather(manual)
                    showWeatherSheet = false
                }
            },
            onUseMyLocation = {
                scope.launch {
                    weatherStore.selectAutoMode(dateOffsetDays = 0)
                    if (LocationHelper.hasCoarseLocationPermission(context)) {
                        hasLocationPermission = true
                        forceNextWeatherRefresh = true
                        weatherRefreshTick++
                    } else {
                        showWeatherSheet = false
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                }
            },
            onRetry = {
                forceNextWeatherRefresh = true
                weatherRefreshTick++
            },
        )
    }

    if (showStyleSurvey) {
        val initialStyleProfile = (styleProfileState as? UiState.Success)?.data ?: StyleProfile(userId = uid)
        StyleSurveyScreen(
            initialProfile = initialStyleProfile,
            isEditingFromProfile = styleSurveyFromProfile,
            saving = savingStyleSurvey,
            onSave = { updated ->
                savingStyleSurvey = true
                styleSurveyCompletedLocal = true
                uiPrefs.edit { putBoolean(styleSurveyPrefKey, true) }
                vm.saveStyleProfile(updated) { ok ->
                    savingStyleSurvey = false
                    if (ok) {
                        haptics?.confirm()
                        showStyleSurvey = false
                        vm.showToast("Style profile saved!", ToastType.SUCCESS)
                    }
                }
            },
            onSkipAll = { skippedDraft ->
                savingStyleSurvey = true
                styleSurveyCompletedLocal = true
                uiPrefs.edit { putBoolean(styleSurveyPrefKey, true) }
                vm.saveStyleProfile(skippedDraft) {
                    savingStyleSurvey = false
                    showStyleSurvey = false
                }
            },
            onClose = {
                styleSurveyCompletedLocal = true
                uiPrefs.edit { putBoolean(styleSurveyPrefKey, true) }
                showStyleSurvey = false
            },
        )
    }

    activeProfileDetectionMode?.let { mode ->
        val currentStyle = (styleProfileState as? UiState.Success)?.data ?: StyleProfile(userId = uid)
        ShapeDetectionSheet(
            mode = mode,
            gender = currentStyle.gender,
            currentValue = if (mode == DetectionMode.BODY_TYPE) currentStyle.bodyType else currentStyle.faceShape,
            onConfirm = { shape, source ->
                val updated = if (mode == DetectionMode.BODY_TYPE) {
                    currentStyle.copy(userId = uid, bodyType = shape, bodyTypeSource = source)
                } else {
                    currentStyle.copy(userId = uid, faceShape = shape, faceShapeSource = source)
                }
                activeProfileDetectionMode = null
                vm.saveStyleProfile(updated) { ok ->
                    if (ok) {
                        val label = if (mode == DetectionMode.BODY_TYPE) "Body type" else "Face shape"
                        vm.showToast("$label saved!", ToastType.SUCCESS)
                    }
                }
            },
            onDismiss = {
                activeProfileDetectionMode = null
            },
        )
    }

    if (showWhatsNewSheet) {
        WhatsNewSheet(
            titleVersionName = whatsNewTitleVersion,
            entries = whatsNewEntriesToShow,
            onDismiss = {
                showWhatsNewSheet = false
                scope.launch { changelogStore.saveLastSeenVersionCode(BuildConfig.VERSION_CODE) }
            },
        )
    }
}
