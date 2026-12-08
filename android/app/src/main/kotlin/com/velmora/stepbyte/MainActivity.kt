package com.velmora.stepbyte

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.navigation.compose.navigation
import com.velmora.stepbyte.velmora.screens.velmoraGraph
import com.velmora.stepbyte.velmora.account.AccountState
import com.velmora.stepbyte.velmora.account.OnboardingDoneKey
import com.velmora.stepbyte.velmora.account.OnboardingGate
import com.velmora.stepbyte.velmora.account.VelmoraAccount
import com.velmora.stepbyte.velmora.account.YouTubeMusicGate
import com.velmora.stepbyte.velmora.account.isYouTubeMusicSignedIn
import com.velmora.stepbyte.velmora.shell.AppMode
import com.velmora.stepbyte.velmora.shell.AppModeKey
import com.velmora.stepbyte.velmora.shell.LocalAppMode
import com.velmora.stepbyte.velmora.shell.LocalSwitchMode
import com.velmora.stepbyte.velmora.shell.MUSIC_GRAPH
import com.velmora.stepbyte.velmora.shell.ModeReveal
import com.velmora.stepbyte.velmora.shell.ModeSwitchPanel
import com.velmora.stepbyte.velmora.shell.ShellActions
import com.velmora.stepbyte.velmora.shell.VELMORA_GRAPH
import com.velmora.stepbyte.velmora.shell.VelmoraQuickPanel
import com.velmora.stepbyte.velmora.shell.VelmoraRoutes
import com.velmora.stepbyte.velmora.shell.VelmoraWordmark
import com.velmora.stepbyte.velmora.shell.rememberModeRevealState
import com.velmora.stepbyte.velmora.shell.rememberReducedMotion
import com.velmora.stepbyte.velmora.shell.switchMode
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.datastore.preferences.core.edit
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import com.velmora.stepbyte.utils.HapticType
import com.velmora.stepbyte.utils.rememberHapticHelper
import com.velmora.stepbyte.innertube.YouTube
import com.velmora.stepbyte.innertube.models.SongItem
import com.velmora.stepbyte.innertube.models.WatchEndpoint
import com.valentinilk.shimmer.LocalShimmerTheme
import dagger.hilt.android.AndroidEntryPoint
import com.velmora.stepbyte.ai.AiRecommendationHelper
import com.velmora.stepbyte.constants.*
import com.velmora.stepbyte.constants.AiRecommendationsKey
import com.velmora.stepbyte.constants.AlbumArtThemeRecoloringKey
import com.velmora.stepbyte.constants.AppBarHeight
import com.velmora.stepbyte.constants.AppLanguageKey
import com.velmora.stepbyte.constants.DarkModeKey
import com.velmora.stepbyte.constants.DefaultOpenTabKey
import com.velmora.stepbyte.constants.DisableScreenshotKey
import com.velmora.stepbyte.constants.EnableHighRefreshRateKey
import com.velmora.stepbyte.constants.FloatingToolbarBottomPadding
import com.velmora.stepbyte.constants.FloatingToolbarHorizontalPadding
import com.velmora.stepbyte.constants.IsMonochromeThemeKey
import com.velmora.stepbyte.constants.LastAiRecommendationUpdateDayKey
import com.velmora.stepbyte.constants.LiquidGlassBlurRadiusKey
import com.velmora.stepbyte.constants.LiquidGlassChromaticAberrationKey
import com.velmora.stepbyte.constants.LiquidGlassDepthEffectKey
import com.velmora.stepbyte.constants.GlassFrostKey
import com.velmora.stepbyte.constants.LiquidGlassGlobalEnabledKey
import com.velmora.stepbyte.constants.LiquidGlassLensAmountKey
import com.velmora.stepbyte.constants.LiquidGlassLensHeightKey
import com.velmora.stepbyte.constants.LiquidGlassMiniPlayerEnabledKey
import com.velmora.stepbyte.constants.LiquidGlassNavBarEnabledKey
import com.velmora.stepbyte.constants.LiquidGlassPlayerEnabledKey
import com.velmora.stepbyte.constants.LiquidGlassSurfaceOpacityKey
import com.velmora.stepbyte.constants.LiquidGlassSurfaceTintColorKey
import com.velmora.stepbyte.constants.LiquidGlassTextColorKey
import com.velmora.stepbyte.constants.LiquidGlassVibrancyKey
import com.velmora.stepbyte.constants.ListenTogetherInTopBarKey
import com.velmora.stepbyte.constants.ListenTogetherUsernameKey
import com.velmora.stepbyte.constants.MiniPlayerBottomSpacing
import com.velmora.stepbyte.constants.MiniPlayerHeight
import com.velmora.stepbyte.constants.MusicFlowEnabledKey
import com.velmora.stepbyte.constants.NavigationBarAnimationSpec
import com.velmora.stepbyte.constants.NavigationBarHeight
import com.velmora.stepbyte.constants.PauseListenHistoryKey
import com.velmora.stepbyte.constants.PauseSearchHistoryKey
import com.velmora.stepbyte.constants.PureBlackKey
import com.velmora.stepbyte.constants.SYSTEM_DEFAULT
import com.velmora.stepbyte.constants.SelectedThemeColorKey
import com.velmora.stepbyte.constants.StopMusicOnTaskClearKey
import com.velmora.stepbyte.constants.UseFloatingNavBarKey
import com.velmora.stepbyte.constants.UseNewMiniPlayerDesignKey
import com.velmora.stepbyte.db.MusicDatabase
import com.velmora.stepbyte.db.entities.SearchHistory
import com.velmora.stepbyte.velmora.AudioDeviceBottomSheet
import com.velmora.stepbyte.velmora.UpdateNotificationHelper
import com.velmora.stepbyte.velmora.updater.checkForUpdate
import com.velmora.stepbyte.velmora.updater.getAutoUpdateCheckSetting
import com.velmora.stepbyte.velmora.updater.getUpdateNotificationsSetting
import com.velmora.stepbyte.velmora.updater.saveUpdateAvailableState
import com.velmora.stepbyte.extensions.toEnum
import com.velmora.stepbyte.models.toMediaMetadata
import com.velmora.stepbyte.playback.DownloadUtil
import com.velmora.stepbyte.playback.MusicService
import com.velmora.stepbyte.playback.MusicService.MusicBinder
import com.velmora.stepbyte.playback.PlayerConnection
import com.velmora.stepbyte.playback.queues.ListQueue
import com.velmora.stepbyte.playback.queues.YouTubeQueue
import com.velmora.stepbyte.ui.component.*
import com.velmora.stepbyte.ui.component.AppFloatingNavBar
import com.velmora.stepbyte.ui.component.GlassEffectConfig
import com.velmora.stepbyte.ui.component.LocalAppBackdrop
import com.velmora.stepbyte.ui.component.LocalGlassAmbient
import com.velmora.stepbyte.ui.component.LocalGlassEffectConfig
import com.velmora.stepbyte.ui.component.RingtoneProgressDialog
import com.velmora.stepbyte.ui.component.RingtoneTrimmerDialog
import com.velmora.stepbyte.ui.component.backdrop.backdrops.layerBackdrop
import com.velmora.stepbyte.ui.component.backdrop.backdrops.rememberLayerBackdrop
import com.velmora.stepbyte.ui.component.floatingtabbar.rememberFloatingTabBarScrollConnection
import com.velmora.stepbyte.ui.component.shimmer.getShimmerTheme
import com.velmora.stepbyte.ui.menu.YouTubeSongMenu
import com.velmora.stepbyte.ui.player.BottomSheetPlayer
import com.velmora.stepbyte.ui.screens.Screens
import com.velmora.stepbyte.ui.screens.SettingDialoge
import com.velmora.stepbyte.ui.screens.WelcomeDialog
import com.velmora.stepbyte.ui.screens.navigationBuilder
import com.velmora.stepbyte.ui.screens.settings.DarkMode
import com.velmora.stepbyte.ui.screens.settings.NavigationTab
import com.velmora.stepbyte.ui.screens.settings.RingtoneViewModel
import com.velmora.stepbyte.ui.theme.ColorSaver
import com.velmora.stepbyte.ui.theme.DefaultThemeColor
import com.velmora.stepbyte.ui.theme.velmoraTheme
import com.velmora.stepbyte.ui.theme.extractThemeColor
import com.velmora.stepbyte.ui.utils.appBarScrollBehavior
import com.velmora.stepbyte.ui.utils.resetHeightOffset
import com.velmora.stepbyte.utils.SyncUtils
import com.velmora.stepbyte.utils.dataStore
import com.velmora.stepbyte.utils.get
import com.velmora.stepbyte.utils.onlinePlaylistRoute
import com.velmora.stepbyte.utils.rememberEnumPreference
import com.velmora.stepbyte.utils.rememberPreference
import com.velmora.stepbyte.utils.reportException
import com.velmora.stepbyte.utils.setAppLocale
import com.velmora.stepbyte.utils.validOnlinePlaylistId
import com.velmora.stepbyte.viewmodels.HomeViewModel
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.dionsegijn.konfetti.compose.KonfettiView
import nl.dionsegijn.konfetti.compose.OnParticleSystemUpdateListener
import nl.dionsegijn.konfetti.core.Party
import nl.dionsegijn.konfetti.core.Position
import nl.dionsegijn.konfetti.core.emitter.Emitter
import timber.log.Timber

val EmphasizedEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

@Suppress("DEPRECATION", "ASSIGNED_BUT_NEVER_ACCESSED_VARIABLE")
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
  companion object {
    private const val EXTRA_VOICE_REQUEST_HANDLED = "com.velmora.stepbyte.voice_request_handled"
    const val ACTION_SEARCH = "com.velmora.stepbyte.action.SEARCH"
    const val ACTION_LIBRARY = "com.velmora.stepbyte.action.LIBRARY"
    const val ACTION_RECOGNITION = "com.velmora.stepbyte.action.RECOGNITION"
    const val ACTION_NOW_PLAYING = "com.velmora.stepbyte.action.NOW_PLAYING"
    const val ACTION_QUEUE = "com.velmora.stepbyte.action.QUEUE"
    const val ACTION_OUTPUT_SWITCHER = "com.velmora.stepbyte.action.OUTPUT_SWITCHER"
    const val ACTION_SONG_OPTIONS = "com.velmora.stepbyte.action.SONG_OPTIONS"
    const val ACTION_LYRICS = "com.velmora.stepbyte.action.LYRICS"
    const val ACTION_MEDIA_OUTPUT = "com.android.settings.panel.action.MEDIA_OUTPUT"
    const val EXTRA_MEDIA_OUTPUT_PACKAGE_NAME = "com.android.settings.panel.extra.PACKAGE_NAME"
    const val EXTRA_AUTO_START_RECOGNITION = "auto_start_recognition"
  }

  @Inject lateinit var database: MusicDatabase
  @Inject lateinit var localTasteEngine: com.velmora.stepbyte.generate.LocalTasteEngine

  @Inject lateinit var downloadUtil: DownloadUtil

  @Inject lateinit var syncUtils: SyncUtils

  @Inject
  lateinit var listenTogetherManager: com.velmora.stepbyte.listentogether.ListenTogetherManager
  private lateinit var navController: NavHostController
  private var pendingIntent: Intent? = null

  private var playerConnection by mutableStateOf<PlayerConnection?>(null)

  /** Voice requests seen so far; only the latest one may start playback. */
  private var voiceRequestCount = 0

  private val serviceConnection =
    object : ServiceConnection {
      override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
        if (service is MusicBinder) {
          try {
            playerConnection =
              PlayerConnection(this@MainActivity, service, database, lifecycleScope)
            Timber.tag("MainActivity").d("PlayerConnection created successfully")

            listenTogetherManager.setPlayerConnection(playerConnection)
          } catch (e: Exception) {
            Timber.tag("MainActivity").e(e, "Failed to create PlayerConnection")

            lifecycleScope.launch {
              delay(500)
              try {
                playerConnection =
                  PlayerConnection(this@MainActivity, service, database, lifecycleScope)
                listenTogetherManager.setPlayerConnection(playerConnection)
              } catch (e2: Exception) {
                Timber.tag("MainActivity").e(e2, "Failed to create PlayerConnection on retry")
              }
            }
          }
        }
      }

      override fun onServiceDisconnected(name: ComponentName?) {

        listenTogetherManager.setPlayerConnection(null)
        playerConnection?.dispose()
        playerConnection = null
      }
    }

  override fun onStart() {
    super.onStart()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      if (
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
          PackageManager.PERMISSION_GRANTED
      ) {
        ActivityCompat.requestPermissions(
          this,
          arrayOf(Manifest.permission.POST_NOTIFICATIONS),
          1000,
        )
      }
    }

    bindService(Intent(this, MusicService::class.java), serviceConnection, BIND_AUTO_CREATE)
  }

  override fun onStop() {
    unbindService(serviceConnection)
    super.onStop()
  }

  override fun onDestroy() {
    super.onDestroy()
    val wasPlaying = playerConnection?.isPlaying?.value == true
    listenTogetherManager.setPlayerConnection(null)
    playerConnection?.dispose()
    if (dataStore.get(StopMusicOnTaskClearKey, false) && wasPlaying && isFinishing) {
      stopService(Intent(this, MusicService::class.java))
      playerConnection = null
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (::navController.isInitialized) {
      handleDeepLinkIntent(intent, navController)
      handleRecognitionIntent(intent, navController)
      handleAssistantSearchIntent(intent, navController)
    } else {
      pendingIntent = intent
    }
  }

  private var isPlaying = false

  override fun startForegroundService(service: Intent): android.content.ComponentName? {
    return try {
      super.startForegroundService(service)
    } catch (e: Exception) {
      if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
          e is android.app.ForegroundServiceStartNotAllowedException
      ) {
        Timber.e(e, "Suppressed ForegroundServiceStartNotAllowedException in MainActivity")
        null
      } else {
        throw e
      }
    }
  }

  @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
  @OptIn(ExperimentalMaterial3Api::class)
  override fun onCreate(savedInstanceState: Bundle?) {
    installSplashScreen()
    super.onCreate(savedInstanceState)
    VelmoraAccount.init(this)
    com.velmora.stepbyte.velmora.library.VelmoraLibrary.init(this)
    com.velmora.stepbyte.velmora.wrapped.WrappedLog.init(this)
    com.velmora.stepbyte.velmora.wrapped.WrappedSync.start()
    com.velmora.stepbyte.velmora.wrapped.share.WrappedReady.schedule(this)
    com.velmora.stepbyte.velmora.downloads.VelmoraDownloads.init(this)
    com.velmora.stepbyte.velmora.theatre.Theatre.start(this)
    com.velmora.stepbyte.velmora.notices.Notices.init(this)
    com.velmora.stepbyte.velmora.privacy.UsageStats.init(this)
    com.velmora.stepbyte.velmora.social.ActivityPoster.init(this)

    try {
      startService(Intent(this, com.velmora.stepbyte.playback.MusicService::class.java))
    } catch (e: Exception) {
      timber.log.Timber.e(e, "Failed to pre-start MusicService for warmup")
    }

    window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LTR
    WindowCompat.setDecorFitsSystemWindows(window, false)

    listenTogetherManager.initialize()

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
      val locale =
        dataStore[AppLanguageKey]
          ?.takeUnless { it == SYSTEM_DEFAULT }
          ?.let { Locale.forLanguageTag(it) } ?: Locale.getDefault()
      setAppLocale(this, locale)
    }

    if (java.io.File(filesDir, "clear_export_state").exists()) {
      lifecycleScope.launch {
        dataStore.edit { preferences ->
          preferences.remove(com.velmora.stepbyte.constants.ExportingSongIdsKey)
          preferences.remove(com.velmora.stepbyte.constants.ExportedSongIdsKey)
          preferences.remove(com.velmora.stepbyte.constants.ExportProgressKey)
        }
        java.io.File(filesDir, "clear_export_state").delete()
      }
    }

    lifecycleScope.launch {
      val aiRecommendationsEnabled =
        dataStore.data.map { it[AiRecommendationsKey] ?: false }.first()
      if (aiRecommendationsEnabled) {
        val lastUpdate = dataStore.data.map { it[LastAiRecommendationUpdateDayKey] ?: 0L }.first()
        val currentDay = System.currentTimeMillis() / (1000 * 60 * 60 * 24)
        if (lastUpdate != currentDay) {
          dataStore.edit { it[LastAiRecommendationUpdateDayKey] = currentDay }
          AiRecommendationHelper.generateRecommendations(this@MainActivity)
        }
      }

      dataStore.data
        .map {
          (try {
            it[DisableScreenshotKey]
          } catch (e: Exception) {
            null
          }) ?: false
        }
        .distinctUntilChanged()
        .collectLatest {
          if (it) {
            window.setFlags(
              WindowManager.LayoutParams.FLAG_SECURE,
              WindowManager.LayoutParams.FLAG_SECURE,
            )
          } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
          }
        }
    }

    lifecycleScope.launch {
      val aiRecommendationsEnabled =
        dataStore.data.map { it[AiRecommendationsKey] ?: false }.first()
      if (aiRecommendationsEnabled) {
        val lastUpdate = dataStore.data.map { it[LastAiRecommendationUpdateDayKey] ?: 0L }.first()
        val currentDay = System.currentTimeMillis() / (1000 * 60 * 60 * 24)
        if (lastUpdate != currentDay) {
          dataStore.edit { it[LastAiRecommendationUpdateDayKey] = currentDay }
          AiRecommendationHelper.generateRecommendations(this@MainActivity)
        }
      }

      dataStore.data
        .map {
          (try {
            it[AiRecommendationsKey]
          } catch (e: Exception) {
            null
          }) ?: false
        }
        .distinctUntilChanged()
        .collectLatest { enabled ->
          try {
            val workManager = androidx.work.WorkManager.getInstance(this@MainActivity)
            if (enabled) {
              val request =
                androidx.work
                  .PeriodicWorkRequestBuilder<com.velmora.stepbyte.ai.AiRecommendationWorker>(
                    1,
                    java.util.concurrent.TimeUnit.DAYS,
                  )
                  .setConstraints(
                    androidx.work.Constraints.Builder()
                      .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                      .build(),
                  )
                  .build()
              workManager.enqueueUniquePeriodicWork(
                "AiRecommendationWorker",
                androidx.work.ExistingPeriodicWorkPolicy.KEEP,
                request,
              )
            } else {
              workManager.cancelUniqueWork("AiRecommendationWorker")
            }
          } catch (e: Exception) {
            Timber.e(e, "Failed to update AiRecommendationWorker schedule")
          }
        }
    }

    setContent {
      velmoraApp(
        playerConnection = playerConnection,
        database = database,
        downloadUtil = downloadUtil,
        syncUtils = syncUtils,
      )
    }
  }

  @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
  @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
  @Composable
  private fun velmoraApp(
    playerConnection: PlayerConnection?,
    database: MusicDatabase,
    downloadUtil: DownloadUtil,
    syncUtils: SyncUtils,
  ) {
    val enableAlbumArtThemeRecoloring by
      rememberPreference(AlbumArtThemeRecoloringKey, defaultValue = false)
    val isEffectivelyPlaying by
      playerConnection?.isEffectivelyPlaying?.collectAsState(initial = false)
        ?: remember { mutableStateOf(false) }
    val enableHighRefreshRate by rememberPreference(EnableHighRefreshRateKey, defaultValue = true)
    val context = LocalContext.current
    var showUpdateDialog by remember { androidx.compose.runtime.mutableStateOf(false) }
    var availableUpdateVersion by remember { androidx.compose.runtime.mutableStateOf("") }
    var availableUpdateChangelog by remember {
      androidx.compose.runtime.mutableStateOf<
        List<com.velmora.stepbyte.velmora.updater.ChangelogSection>,
      >(
        emptyList(),
      )
    }
    var availableUpdateDescription by remember {
      androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    var whatsNewInfo by remember {
      androidx.compose.runtime.mutableStateOf<com.velmora.stepbyte.velmora.updater.WhatsNewInfo?>(
        null,
      )
    }

    LaunchedEffect(Unit) {
      val currentVersion = BuildConfig.VERSION_NAME
      val lastSeenVersion =
        com.velmora.stepbyte.velmora.updater.getLastSeenChangelogVersion(context)

      if (lastSeenVersion.isEmpty() || lastSeenVersion != currentVersion) {
        // Run migrations for fresh installs and updates
        context.dataStore.edit { preferences ->
          preferences[com.velmora.stepbyte.constants.ForceOpusKey] = true
          preferences[com.velmora.stepbyte.constants.EnableCronetKey] = true
        }
      }

      if (lastSeenVersion.isEmpty()) {
        // Fresh install, not an update — nothing "new" to show, so mark this
        // version seen right away rather than waiting on a dialog dismissal.
        com.velmora.stepbyte.velmora.updater.saveLastSeenChangelogVersion(context, currentVersion)
      } else if (lastSeenVersion != currentVersion) {
        // Only mark the version seen once its changelog is actually shown (see
        // onDismiss below) — if the fetch fails here, retry on the next launch
        // instead of losing that version's release notes forever.
        whatsNewInfo = com.velmora.stepbyte.velmora.updater.fetchChangelogForVersion(currentVersion)
      }
    }

    LaunchedEffect(Unit) {
      val prefs = context.dataStore.data.first()

      if (getAutoUpdateCheckSetting(context)) {

        delay(2000L)
        checkForUpdate(
          context = context,
          onSuccess = { latestVersion, isAvailable, changelog, _, _, description, _, _ ->
            val currentVersion = BuildConfig.VERSION_NAME
            Log.d(
              "UpdateCheck",
              "Startup check success. Latest: $latestVersion, Current: $currentVersion, isAvailable: $isAvailable",
            )
            saveUpdateAvailableState(context, isAvailable)

            if (isAvailable) {
              availableUpdateVersion = latestVersion
              availableUpdateChangelog = changelog
              availableUpdateDescription = description
              showUpdateDialog = true
            }

            if (isAvailable && getUpdateNotificationsSetting(context)) {
              Log.d("UpdateCheck", "Posting update notification for $latestVersion")
              UpdateNotificationHelper.showUpdateNotification(context, latestVersion)
            }
          },
          onError = { Log.e("UpdateCheck", "Startup check failed") },
        )
      }
    }

    LaunchedEffect(enableHighRefreshRate) {
      val window = this@MainActivity.window
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val layoutParams = window.attributes
        if (enableHighRefreshRate) {
          layoutParams.preferredDisplayModeId = 0
        } else {
          val modes = window.windowManager.defaultDisplay.supportedModes
          val mode60 =
            modes.firstOrNull { kotlin.math.abs(it.refreshRate - 60f) < 1f }
              ?: modes.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }

          if (mode60 != null) {
            layoutParams.preferredDisplayModeId = mode60.modeId
          }
        }
        window.attributes = layoutParams
      } else {
        val params = window.attributes
        if (enableHighRefreshRate) {
          params.preferredRefreshRate = 0f
        } else {
          params.preferredRefreshRate = 60f
        }
        window.attributes = params
      }
    }

    val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
    val isSystemInDarkTheme = isSystemInDarkTheme()
    val useDarkTheme =
      remember(darkTheme, isSystemInDarkTheme) {
        if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
      }

    LaunchedEffect(useDarkTheme) { setSystemBarAppearance(useDarkTheme) }

    val pureBlackEnabled by rememberPreference(PureBlackKey, defaultValue = false)
    val pureBlack = remember(pureBlackEnabled, useDarkTheme) { pureBlackEnabled && useDarkTheme }
    val isMonochrome by rememberPreference(IsMonochromeThemeKey, defaultValue = false)

    val (selectedThemeColorInt) =
      rememberPreference(SelectedThemeColorKey, defaultValue = DefaultThemeColor.toArgb())
    val selectedThemeColor = Color(selectedThemeColorInt)

    var themeColor by
      rememberSaveable(stateSaver = ColorSaver) { mutableStateOf(selectedThemeColor) }

    LaunchedEffect(
      playerConnection,
      enableAlbumArtThemeRecoloring,
      isEffectivelyPlaying,
      selectedThemeColor,
    ) {
      val connection = playerConnection
      if (!enableAlbumArtThemeRecoloring || !isEffectivelyPlaying || connection == null) {
        themeColor = selectedThemeColor
        return@LaunchedEffect
      }

      connection.service.currentMediaMetadata.collectLatest { song ->
        val artworkThemeColor =
          if (song?.thumbnailUrl != null) {
            try {
              withContext(Dispatchers.IO) {
                val result =
                  imageLoader.execute(
                    ImageRequest.Builder(this@MainActivity)
                      .data(song.thumbnailUrl)
                      .allowHardware(false)
                      .memoryCachePolicy(CachePolicy.ENABLED)
                      .diskCachePolicy(CachePolicy.ENABLED)
                      .networkCachePolicy(CachePolicy.ENABLED)
                      .crossfade(false)
                      .build(),
                  )
                result.image?.toBitmap()?.extractThemeColor()
              }
            } catch (e: CancellationException) {
              throw e
            } catch (e: Exception) {
              null
            }
          } else {
            null
          }

        themeColor = artworkThemeColor ?: selectedThemeColor
      }
    }

    velmoraTheme(
      darkTheme = useDarkTheme,
      pureBlack = pureBlack,
      isMonochrome = isMonochrome,
      themeColor = themeColor,
    ) {
      val hapticHelper = rememberHapticHelper()

      if (showUpdateDialog) {
        com.velmora.stepbyte.velmora.component.UpdateAvailableDialog(
          version = availableUpdateVersion,
          changelog = availableUpdateChangelog,
          description = availableUpdateDescription,
          onDismiss = { showUpdateDialog = false },
        )
      } else {
        whatsNewInfo?.let { info ->
          com.velmora.stepbyte.velmora.updater.WhatsNewDialog(
            version = BuildConfig.VERSION_NAME,
            info = info,
            onDismiss = {
              com.velmora.stepbyte.velmora.updater.saveLastSeenChangelogVersion(
                context,
                BuildConfig.VERSION_NAME,
              )
              whatsNewInfo = null
            },
          )
        }
      }
      BoxWithConstraints(
        modifier =
          Modifier.fillMaxSize()
            .background(if (pureBlack) Color.Black else MaterialTheme.colorScheme.surface)
            .pointerInput(hapticHelper) {
              if (hapticHelper.masterEnabled && hapticHelper.clickEnabled) {
                awaitPointerEventScope {
                  while (true) {
                    val event =
                      awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    if (event.changes.any { it.changedToDown() }) {
                      hapticHelper.performHaptic(HapticType.CLICK)
                    }
                  }
                }
              }
            },
      ) {
        val focusManager = LocalFocusManager.current
        val density = LocalDensity.current
        val configuration = LocalWindowInfo.current
        val cutoutInsets = WindowInsets.displayCutout
        val windowsInsets = WindowInsets.systemBars
        val bottomInset = with(density) { windowsInsets.getBottom(density).toDp() }
        val bottomInsetDp = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

        val navController = rememberNavController()

        // Velmora or Music. The app reopens in the mode it was last in, and
        // each mode keeps its own back stack (see velmora/shell/AppMode.kt).
        var appMode by remember { mutableStateOf(AppMode.from(dataStore[AppModeKey])) }
        val startMode = remember { appMode }
        val revealState = rememberModeRevealState()
        val reduceMotion = rememberReducedMotion()
        var showModeSwitch by remember { mutableStateOf(false) }
        var showVelmoraPanel by remember { mutableStateOf(false) }
        val velmoraAccount by VelmoraAccount.state.collectAsState()
        val (onboardingDone) = rememberPreference(OnboardingDoneKey, defaultValue = false)
        val (youTubeCookie) =
          rememberPreference(com.velmora.stepbyte.constants.InnerTubeCookieKey, defaultValue = "")
        val blockedArtists by
          dataStore.data
            .map { it[BlockedArtistsKey] ?: emptySet() }
            .collectAsState(initial = emptySet())
        LaunchedEffect(blockedArtists) {
          com.velmora.stepbyte.innertube.YouTube.blockedArtists = blockedArtists
        }
        val dislikedSongs by
          dataStore.data
            .map { it[DislikedSongsKey] ?: emptySet() }
            .collectAsState(initial = emptySet())
        LaunchedEffect(dislikedSongs) {
          com.velmora.stepbyte.innertube.YouTube.dislikedSongs = dislikedSongs
        }
        val homeViewModel: HomeViewModel = hiltViewModel()
        val accountImageUrl by homeViewModel.accountImageUrl.collectAsState()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val onRailSearchLongClick: () -> Unit =
          remember(navController) {
            {} // User requested to disable opening the recognize music page on long press
          }

        val (previousTab, setPreviousTab) = rememberSaveable { mutableStateOf("home") }

        val (listenTogetherInTopBar) =
          rememberPreference(ListenTogetherInTopBarKey, defaultValue = true)
        val navigationItems =
          remember(listenTogetherInTopBar, appMode) {
            if (appMode == AppMode.VELMORA) {
              Screens.VelmoraScreens
            } else if (listenTogetherInTopBar) {
              Screens.MainScreens.filter { it != Screens.ListenTogether }
            } else {
              Screens.MainScreens
            }
          }
        val (useNewMiniPlayerDesign) =
          rememberPreference(UseNewMiniPlayerDesignKey, defaultValue = true)
        val (musicFlowEnabled) = rememberPreference(MusicFlowEnabledKey, defaultValue = true)
        val defaultOpenTab = remember {
          dataStore[DefaultOpenTabKey].toEnum(defaultValue = NavigationTab.HOME)
        }
        val tabOpenedFromShortcut = remember {
          when (intent?.action) {
            ACTION_SEARCH -> NavigationTab.LIBRARY
            ACTION_LIBRARY -> NavigationTab.SEARCH
            else -> null
          }
        }

        val topLevelScreens = remember {
          listOf(
            Screens.Home.route,
            Screens.Podcast.route,
            Screens.Library.route,
            Screens.ListenTogether.route,
            "settings",
            Screens.VelmoraHome.route,
            Screens.VelmoraBrowse.route,
            Screens.VelmoraTheatre.route,
            Screens.VelmoraSearch.route,
          )
        }

        val (query, onQueryChange) =
          rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }

        val onSearch: (String) -> Unit = remember {
          { searchQuery ->
            if (searchQuery.isNotEmpty()) {
              navController.navigate("search/${URLEncoder.encode(searchQuery, "UTF-8")}")

              if (dataStore[PauseSearchHistoryKey] != true) {
                lifecycleScope.launch(Dispatchers.IO) {
                  database.query { insert(SearchHistory(query = searchQuery)) }
                }
              }
            }
          }
        }

        val currentRoute by remember { derivedStateOf { navBackStackEntry?.destination?.route } }

        val inSearchScreen by remember {
          derivedStateOf { currentRoute?.startsWith("search/") == true }
        }
        val navigationItemRoutes =
          remember(navigationItems) { navigationItems.map { it.route }.toSet() }

        val shouldShowNavigationBar =
          remember(currentRoute, navigationItemRoutes) {
            currentRoute == null ||
              navigationItemRoutes.contains(currentRoute) ||
              currentRoute!!.startsWith("search/") ||
              currentRoute!!.startsWith("album/") ||
              currentRoute!!.startsWith("online_playlist/") ||
              currentRoute!!.startsWith("local_playlist/") ||
              currentRoute!!.startsWith("spotify_playlist/") ||
              currentRoute!!.startsWith("auto_playlist/") ||
              currentRoute!!.startsWith("cache_playlist/") ||
              currentRoute!!.startsWith("top_playlist/") ||
              currentRoute!!.startsWith("bottom_playlist/") ||
              currentRoute!!.startsWith("artist/") ||
              // Velmora title pages, rows and My List keep the bar, like Echo's album pages.
              // Social is a full page of its own.
              (currentRoute!!.startsWith("v/") && !currentRoute!!.startsWith("v/social"))
          }

        // Unified floating pill navigation toolbar across both portrait and landscape views
        val showRail = maxWidth >= 600.dp

        val navPadding =
          if (shouldShowNavigationBar && !showRail) {
            NavigationBarHeight + FloatingToolbarBottomPadding
          } else {
            0.dp
          }

        val navigationBarHeight by
          animateDpAsState(
            targetValue = if (shouldShowNavigationBar && !showRail) NavigationBarHeight else 0.dp,
            animationSpec = NavigationBarAnimationSpec,
            label = "navBarHeight",
          )

        val (useFloatingNavBar) = rememberPreference(UseFloatingNavBarKey, defaultValue = false)
        val floatingNavBarScrollConnection =
          rememberFloatingTabBarScrollConnection(scrollThreshold = 20.dp)
        val isDefaultNavCollapsed =
          !useFloatingNavBar &&
            !showRail &&
            shouldShowNavigationBar &&
            floatingNavBarScrollConnection.isInline

        val playerBottomSheetState =
          rememberBottomSheetState(
            dismissedBound = 0.dp,
            collapsedBound =
              if (useFloatingNavBar && !showRail && shouldShowNavigationBar) {
                0.dp
              } else if (isDefaultNavCollapsed) {
                bottomInset + FloatingToolbarBottomPadding + MiniPlayerHeight
              } else {
                bottomInset +
                  (if (!showRail && shouldShowNavigationBar) navPadding else 0.dp) +
                  (if (useNewMiniPlayerDesign) MiniPlayerBottomSpacing else 0.dp) +
                  MiniPlayerHeight
              },
            expandedBound = maxHeight,
            collapsedBoundAnimationSpec =
              if (!useFloatingNavBar && !showRail && shouldShowNavigationBar) {
                androidx.compose.animation.core.tween(
                  durationMillis = 220,
                  delayMillis = if (isDefaultNavCollapsed) 25 else 0,
                  easing = androidx.compose.animation.core.FastOutSlowInEasing,
                )
              } else {
                NavigationBarAnimationSpec
              },
          )

        var expandQueueRequested by remember { mutableStateOf(false) }
        var showPlayerMenuRequested by remember { mutableStateOf(false) }
        var showAudioDeviceBottomSheet by remember { mutableStateOf(false) }
        var showLyricsRequested by remember { mutableStateOf(false) }

        val handleWidgetAction: (Intent) -> Unit = remember {
          { targetIntent ->
            when (targetIntent.action) {
              ACTION_NOW_PLAYING -> {
                playerBottomSheetState.expandSoft()
              }
              ACTION_QUEUE -> {
                playerBottomSheetState.expandSoft()
                expandQueueRequested = true
              }
              ACTION_SONG_OPTIONS -> {
                playerBottomSheetState.expandSoft()
                showPlayerMenuRequested = true
              }
              ACTION_OUTPUT_SWITCHER -> {
                var launchedSystemPanel = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                  try {
                    val panelIntent =
                      Intent(ACTION_MEDIA_OUTPUT).apply {
                        putExtra(EXTRA_MEDIA_OUTPUT_PACKAGE_NAME, packageName)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                      }
                    if (packageManager.resolveActivity(panelIntent, 0) != null) {
                      startActivity(panelIntent)
                      launchedSystemPanel = true
                    }
                  } catch (_: Exception) {}
                }
                if (!launchedSystemPanel) {
                  showAudioDeviceBottomSheet = true
                }
              }
              ACTION_LYRICS -> {
                playerBottomSheetState.expandSoft()
                showLyricsRequested = true
              }
            }
          }
        }

        val onShuffleClick: (() -> Unit)? =
          remember(playerConnection, playerBottomSheetState) {
            playerConnection?.let { connection ->
              {
                if (playerBottomSheetState.isExpanded) {
                  playerBottomSheetState.collapseSoft()
                }
                connection.player.shuffleModeEnabled = !connection.player.shuffleModeEnabled
              }
            }
          }
        val shuffleEnabled by
          playerConnection?.shuffleModeEnabled?.collectAsState()
            ?: remember { mutableStateOf(false) }

        val onMusicRecognitionClick: (() -> Unit) =
          remember(navController, playerBottomSheetState) {
            {
              if (playerBottomSheetState.isExpanded) {
                playerBottomSheetState.collapseSoft()
              }
              navController.navigate("recognition") { launchSingleTop = true }
            }
          }

        val mediaMetadata by
          playerConnection?.mediaMetadata?.collectAsState() ?: remember { mutableStateOf(null) }
        val hasDockedPlayerAccessory =
          useFloatingNavBar && mediaMetadata != null && !showRail && shouldShowNavigationBar

        val playerAwareWindowInsets =
          remember(
            bottomInset,
            shouldShowNavigationBar,
            playerBottomSheetState.isDismissed,
            showRail,
            hasDockedPlayerAccessory,
          ) {
            var bottom = bottomInset
            if (shouldShowNavigationBar && !showRail) {
              bottom += NavigationBarHeight
            }
            if (!playerBottomSheetState.isDismissed || hasDockedPlayerAccessory)
              bottom += MiniPlayerHeight
            windowsInsets
              .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
              .add(WindowInsets(top = AppBarHeight, bottom = bottom))
          }
        appBarScrollBehavior(
          canScroll = {
            !inSearchScreen &&
              (playerBottomSheetState.isCollapsed || playerBottomSheetState.isDismissed)
          },
        )

        val topAppBarScrollBehavior =
          appBarScrollBehavior(
            canScroll = {
              !inSearchScreen &&
                (playerBottomSheetState.isCollapsed || playerBottomSheetState.isDismissed)
            },
          )

        LaunchedEffect(navBackStackEntry) {
          if (inSearchScreen) {
            val searchQuery =
              withContext(Dispatchers.IO) {
                val rawQuery = navBackStackEntry?.arguments?.getString("query")!!
                try {
                  URLDecoder.decode(rawQuery, "UTF-8")
                } catch (e: IllegalArgumentException) {
                  rawQuery
                }
              }
            onQueryChange(TextFieldValue(searchQuery, TextRange(searchQuery.length)))
          } else if (
            navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }
          ) {
            onQueryChange(TextFieldValue())
          }

          if (navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }) {
            if (navigationItems.fastAny { it.route == previousTab }) {
              topAppBarScrollBehavior.state.resetHeightOffset()
            }
          }

          topAppBarScrollBehavior.state.resetHeightOffset()

          navController.currentBackStackEntry?.destination?.route?.let { setPreviousTab(it) }
        }

        LaunchedEffect(mediaMetadata) {
          if (mediaMetadata == null) {
            if (!playerBottomSheetState.isDismissed) {
              playerBottomSheetState.dismiss()
            }
          } else {
            if (playerBottomSheetState.isDismissed) {
              playerBottomSheetState.collapseSoft()
            }
          }
        }

        var shouldShowTopBar by rememberSaveable { mutableStateOf(false) }

        // If a mode's main page is showing under the other mode's chrome (a
        // switch that didn't land), the mode follows the page, so the top bar
        // and tabs always match what's on screen. Settings pages are shared by
        // both modes and don't count.
        LaunchedEffect(navBackStackEntry) {
          val dest = navBackStackEntry?.destination
          val route = dest?.route ?: return@LaunchedEffect
          val pageMode = com.velmora.stepbyte.velmora.shell.modeOf(dest) ?: return@LaunchedEffect
          if (pageMode != appMode && route in topLevelScreens && !route.startsWith("settings")) {
            appMode = pageMode
            dataStore.edit { it[AppModeKey] = pageMode.name }
          }
        }

        LaunchedEffect(navBackStackEntry, listenTogetherInTopBar) {
          val currentRoute = navBackStackEntry?.destination?.route
          val isListenTogetherScreen =
            currentRoute == Screens.ListenTogether.route ||
              currentRoute == "listen_together_from_topbar"
          shouldShowTopBar =
            currentRoute in topLevelScreens &&
              currentRoute != "settings" &&
              !(isListenTogetherScreen && listenTogetherInTopBar)
        }

        val coroutineScope = rememberCoroutineScope()

        val switchModeNow: (AppMode) -> Unit = { to ->
          if (to != appMode) {
            if (playerBottomSheetState.isExpanded) playerBottomSheetState.collapseSoft()
            appMode = to
            navController.switchMode(to)
            coroutineScope.launch { dataStore.edit { it[AppModeKey] = to.name } }
          }
        }
        // The download notification opens Downloads, in Velmora mode.
        val openRequest by com.velmora.stepbyte.velmora.downloads.OpenRequests.flow.collectAsState()
        LaunchedEffect(openRequest) {
          val req = openRequest
          if (req == "downloads") {
            com.velmora.stepbyte.velmora.downloads.OpenRequests.flow.value = null
            switchModeNow(AppMode.VELMORA)
            kotlinx.coroutines.delay(250)
            navController.navigate(com.velmora.stepbyte.velmora.shell.VelmoraRoutes.DOWNLOADS) { launchSingleTop = true }
          } else if (req != null && req.startsWith("wrapped:")) {
            // A "Wrapped is ready" notice: the Wrapped of that side.
            com.velmora.stepbyte.velmora.downloads.OpenRequests.flow.value = null
            switchModeNow(AppMode.VELMORA)
            kotlinx.coroutines.delay(250)
            runCatching { navController.navigate("velmora/wrapped/" + req.substringAfter("wrapped:")) { launchSingleTop = true } }
          } else if (req != null && req.startsWith("theatre")) {
            // A Theatre reminder: the tab, and the screening if it's on.
            com.velmora.stepbyte.velmora.downloads.OpenRequests.flow.value = null
            switchModeNow(AppMode.VELMORA)
            kotlinx.coroutines.delay(250)
            navController.navigate(Screens.VelmoraTheatre.route) { launchSingleTop = true }
            req.substringAfter("theatre:", "").takeIf { it.isNotEmpty() }?.let { com.velmora.stepbyte.velmora.theatre.TheatreFocus.requested.value = it }
          }
        }
        // Links into the app: velmora://, the website's Open in Velmora, Social addresses.
        val linkRequest by com.velmora.stepbyte.velmora.social.VelmoraLinks.requests.collectAsState()
        LaunchedEffect(linkRequest) {
          val req = linkRequest ?: return@LaunchedEffect
          com.velmora.stepbyte.velmora.social.VelmoraLinks.requests.value = null
          when (req) {
            is com.velmora.stepbyte.velmora.social.VelmoraLinks.Target.Song -> {
              switchModeNow(AppMode.MUSIC)
              kotlinx.coroutines.delay(250)
              handleDeepLinkIntent(Intent(Intent.ACTION_VIEW, "https://music.youtube.com/watch?v=${req.videoId}".toUri()), navController)
            }
            is com.velmora.stepbyte.velmora.social.VelmoraLinks.Target.Screening ->
              com.velmora.stepbyte.velmora.downloads.OpenRequests.flow.value = "theatre:" + req.id
            is com.velmora.stepbyte.velmora.social.VelmoraLinks.Target.Social -> {
              switchModeNow(AppMode.VELMORA)
              kotlinx.coroutines.delay(250)
              navController.navigate(com.velmora.stepbyte.velmora.social.SocialLinks.route(req.path))
            }
            is com.velmora.stepbyte.velmora.social.VelmoraLinks.Target.Title -> {
              switchModeNow(AppMode.VELMORA)
              val title =
                withContext(Dispatchers.IO) {
                  runCatching { com.velmora.stepbyte.engine.Universe.get(this@MainActivity).tmdbTitles(listOf(req.key)).firstOrNull() }.getOrNull()
                }
              if (title != null) {
                navController.navigate(com.velmora.stepbyte.velmora.screens.VRoutes.title(title))
              } else {
                android.widget.Toast.makeText(this@MainActivity, "Couldn't open that title. Check your connection.", android.widget.Toast.LENGTH_SHORT).show()
              }
            }
          }
        }
        val switchWithReveal: (AppMode, androidx.compose.ui.geometry.Offset) -> Unit = { to, center ->
          showModeSwitch = false
          showVelmoraPanel = false
          coroutineScope.launch { revealState.play(center, to, reduceMotion) { switchModeNow(to) } }
        }
        val screenCenter =
          with(density) { androidx.compose.ui.geometry.Offset(maxWidth.toPx() / 2f, maxHeight.toPx() / 2.6f) }

        var sharedSong: SongItem? by remember { mutableStateOf(null) }
        val snackbarHostState = remember { SnackbarHostState() }
        var showSettingDialoge by remember { mutableStateOf(false) }

        var showWelcomeDialog by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
          val prefs = context.dataStore.data.first()
          val lastOpened = prefs[com.velmora.stepbyte.constants.LastOpenedVersionCodeKey] ?: -1
          if (lastOpened < BuildConfig.VERSION_CODE) {
            showWelcomeDialog = true
          }
        }

        LaunchedEffect(Unit) {
          val activeIntent = pendingIntent ?: intent
          if (activeIntent != null) {
            handleWidgetAction(activeIntent)
          }
          if (pendingIntent != null) {
            handleDeepLinkIntent(pendingIntent!!, navController)
            handleRecognitionIntent(pendingIntent!!, navController)
            handleAssistantSearchIntent(pendingIntent!!, navController)
            pendingIntent = null
          } else if (
            intent != null &&
              (intent.action == Intent.ACTION_VIEW || intent.action == Intent.ACTION_SEND)
          ) {
            handleDeepLinkIntent(intent, navController)
          } else if (intent != null && intent.action == ACTION_RECOGNITION) {
            handleRecognitionIntent(intent, navController)
          } else if (
            intent != null &&
              intent.action == android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH
          ) {
            handleAssistantSearchIntent(intent, navController)
          }
        }

        DisposableEffect(Unit) {
          val listener =
            Consumer<Intent> { newIntent ->
              handleWidgetAction(newIntent)
              if (
                newIntent.action == Intent.ACTION_VIEW || newIntent.action == Intent.ACTION_SEND
              ) {
                handleDeepLinkIntent(newIntent, navController)
              } else if (newIntent.action == ACTION_RECOGNITION) {
                handleRecognitionIntent(newIntent, navController)
              } else if (
                newIntent.action == android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH
              ) {
                handleAssistantSearchIntent(newIntent, navController)
              }
            }

          addOnNewIntentListener(listener)
          onDispose { removeOnNewIntentListener(listener) }
        }

        val currentTitle =
          when (navBackStackEntry?.destination?.route) {
            Screens.Home.route -> "Velmora"
            Screens.Search.route -> stringResource(R.string.search)
            Screens.Library.route -> stringResource(R.string.filter_library)
            Screens.ListenTogether.route -> stringResource(R.string.together)
            Screens.Podcast.route -> stringResource(R.string.podcast)
            else -> ""
          }

        val pauseListenHistory by rememberPreference(PauseListenHistoryKey, defaultValue = false)
        val eventCount by database.eventCount().collectAsState(initial = 0)
        val showHistoryButton =
          remember(pauseListenHistory, eventCount) { !(pauseListenHistory && eventCount == 0) }

        val baseBg = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer

        val (liquidGlassGlobalEnabled) =
          rememberPreference(LiquidGlassGlobalEnabledKey, defaultValue = false)
        val (glassFrost) = rememberPreference(GlassFrostKey, defaultValue = false)
        val (liquidGlassVibrancy) =
          rememberPreference(LiquidGlassVibrancyKey, defaultValue = com.velmora.stepbyte.ui.component.DEFAULT_VIBRANCY)
        val (liquidGlassBlurRadius) =
          rememberPreference(LiquidGlassBlurRadiusKey, defaultValue = com.velmora.stepbyte.ui.component.DEFAULT_BLUR_DP)
        val (liquidGlassLensHeight) =
          rememberPreference(LiquidGlassLensHeightKey, defaultValue = 0.5f)
        val (liquidGlassLensAmount) =
          rememberPreference(LiquidGlassLensAmountKey, defaultValue = 0.5f)
        val (liquidGlassChromaticAberration) =
          rememberPreference(LiquidGlassChromaticAberrationKey, defaultValue = false)
        val (liquidGlassDepthEffect) =
          rememberPreference(LiquidGlassDepthEffectKey, defaultValue = true)
        val (liquidGlassSurfaceTintColorInt) =
          rememberPreference(LiquidGlassSurfaceTintColorKey, defaultValue = 0)
        val (liquidGlassSurfaceOpacity) =
          rememberPreference(LiquidGlassSurfaceOpacityKey, defaultValue = com.velmora.stepbyte.ui.component.DEFAULT_SURFACE_OPACITY)
        val (liquidGlassTextColorInt) =
          rememberPreference(LiquidGlassTextColorKey, defaultValue = 0)
        val (liquidGlassPlayerEnabled) =
          rememberPreference(LiquidGlassPlayerEnabledKey, defaultValue = true)
        val (liquidGlassMiniPlayerEnabled) =
          rememberPreference(LiquidGlassMiniPlayerEnabledKey, defaultValue = true)
        val (liquidGlassNavBarEnabled) =
          rememberPreference(LiquidGlassNavBarEnabledKey, defaultValue = true)

        val glassEffectConfig =
          remember(
            liquidGlassGlobalEnabled,
            glassFrost,
            useFloatingNavBar,
            liquidGlassVibrancy,
            liquidGlassBlurRadius,
            liquidGlassLensHeight,
            liquidGlassLensAmount,
            liquidGlassChromaticAberration,
            liquidGlassDepthEffect,
            liquidGlassSurfaceTintColorInt,
            liquidGlassSurfaceOpacity,
            liquidGlassTextColorInt,
            liquidGlassPlayerEnabled,
            liquidGlassMiniPlayerEnabled,
            liquidGlassNavBarEnabled,
          ) {
            GlassEffectConfig(
              globalEnabled = liquidGlassGlobalEnabled,
              style =
                if (glassFrost) com.velmora.stepbyte.ui.component.GlassStyle.FROST
                else com.velmora.stepbyte.ui.component.GlassStyle.LIQUID,
              vibrancy = liquidGlassVibrancy,
              blurRadius = liquidGlassBlurRadius,
              lensHeight = liquidGlassLensHeight,
              lensAmount = liquidGlassLensAmount,
              chromaticAberration = liquidGlassChromaticAberration,
              depthEffect = liquidGlassDepthEffect,
              surfaceTintColor =
                if (liquidGlassSurfaceTintColorInt == 0) Color.Unspecified
                else Color(liquidGlassSurfaceTintColorInt),
              surfaceOpacity = liquidGlassSurfaceOpacity,
              textColor =
                if (liquidGlassTextColorInt == 0) Color.Unspecified
                else Color(liquidGlassTextColorInt),
              playerEnabled = liquidGlassPlayerEnabled,
              miniPlayerEnabled = liquidGlassMiniPlayerEnabled,
              navBarEnabled = liquidGlassNavBarEnabled,
            )
          }

        val appBackdrop = rememberLayerBackdrop {
          drawRect(baseBg)
          drawContent()
        }

        val ringtoneViewModel: RingtoneViewModel = viewModel()
        val ringtoneUiState by ringtoneViewModel.uiState.collectAsState()

        val customHapticFeedback =
          remember(hapticHelper) {
            object : androidx.compose.ui.hapticfeedback.HapticFeedback {
              override fun performHapticFeedback(
                hapticFeedbackType: androidx.compose.ui.hapticfeedback.HapticFeedbackType,
              ) {
                when (hapticFeedbackType) {
                  androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress ->
                    hapticHelper.performHaptic(HapticType.LONG_PRESS)
                  androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove -> {
                    // Do not invoke hapticHelper for TextHandleMove
                  }
                  else -> hapticHelper.performHaptic(HapticType.CLICK)
                }
              }
            }
          }

        val expandPlayer =
          remember(playerBottomSheetState) { { playerBottomSheetState.expandSoft() } }
        val (lanSyncEnabled) =
          rememberPreference(com.velmora.stepbyte.constants.LanSyncEnabledKey, defaultValue = true)
        val lanSyncManager =
          remember(context) { com.velmora.stepbyte.lansync.LanSyncManager.getInstance(context) }
        LaunchedEffect(playerConnection) {
          lanSyncManager.attachPlayerConnection(playerConnection)
        }
        LaunchedEffect(lanSyncEnabled) {
          if (lanSyncEnabled) lanSyncManager.start() else lanSyncManager.stop()
        }

        CompositionLocalProvider(
          LocalHapticFeedback provides customHapticFeedback,
          LocalGlassEffectConfig provides glassEffectConfig,
          LocalGlassAmbient provides
            com.velmora.stepbyte.ui.component.glass.rememberGlassAmbient(
              if (glassEffectConfig.globalEnabled) mediaMetadata?.thumbnailUrl else null
            ),
          LocalAppBackdrop provides appBackdrop,
          LocalRingtoneViewModel provides ringtoneViewModel,
          LocalDatabase provides database,
          LocalContentColor provides
            if (pureBlack) Color.White else contentColorFor(MaterialTheme.colorScheme.surface),
          LocalPlayerConnection provides playerConnection,
          LocalPlayerAwareWindowInsets provides playerAwareWindowInsets,
          LocalDownloadUtil provides downloadUtil,
          LocalShimmerTheme provides getShimmerTheme(),
          LocalSyncUtils provides syncUtils,
          LocalListenTogetherManager provides listenTogetherManager,
          LocalExpandPlayer provides expandPlayer,
          LocalAppMode provides appMode,
          LocalSwitchMode provides { to -> switchWithReveal(to, screenCenter) },
        ) {
          Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
              AnimatedVisibility(
                visible = shouldShowTopBar,
                enter = fadeIn(animationSpec = tween(durationMillis = 300)),
                exit = fadeOut(animationSpec = tween(durationMillis = 200)),
              ) {
                val topBarGlass = glassOn()
                val topBarInk = glassContentColor()
                val topBarGlassModifier =
                  if (topBarGlass) {
                    // Glass look: the bar blurs the content scrolling under it (the page
                    // already runs behind the bar), and fades out at its lower edge.
                    Modifier.graphicsLayer {
                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                      }
                      .drawWithContent {
                        drawContent()
                        val fade = 14.dp.toPx().coerceAtMost(size.height)
                        if (size.height > 0f) {
                          drawRect(
                            brush =
                              Brush.verticalGradient(
                                colorStops =
                                  *arrayOf(
                                    0f to Color.Black,
                                    ((size.height - fade) / size.height) to Color.Black,
                                    1f to Color.Transparent,
                                  ),
                              ),
                            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                          )
                        }
                      }
                      .liquidGlass(
                        LocalGlassEffectConfig.current,
                        RoundedCornerShape(0.dp),
                        applyEdgeEffects = false,
                      )
                  } else {
                    Modifier
                  }
                Row {
                  TopAppBar(
                    title = {
                      VelmoraWordmark(
                        mode = appMode,
                        onLongPress = { center -> switchWithReveal(appMode.other, center) },
                      )
                    },
                    actions = {
                      // History and Stats live in Music's avatar panel now, so the
                      // bar is the same in both modes: avatar, Downloads, switch.
                      ShellActions(
                        mode = appMode,
                        accountImageUrl = accountImageUrl,
                        velmoraProfile = (velmoraAccount as? AccountState.SignedIn)?.profile,
                        onAvatar = {
                          if (appMode == AppMode.MUSIC) showSettingDialoge = true
                          else showVelmoraPanel = true
                        },
                        onDownloads = {
                          if (appMode == AppMode.MUSIC) {
                            navController.navigate("auto_playlist/downloaded")
                          } else {
                            navController.navigate(VelmoraRoutes.DOWNLOADS) { launchSingleTop = true }
                          }
                        },
                        onSwitch = { showModeSwitch = true },
                      )
                    },
                    scrollBehavior = topAppBarScrollBehavior,
                    colors =
                      if (topBarGlass) {
                        TopAppBarDefaults.topAppBarColors(
                          containerColor = Color.Transparent,
                          scrolledContainerColor = Color.Transparent,
                          titleContentColor = topBarInk,
                          actionIconContentColor = topBarInk,
                          navigationIconContentColor = topBarInk,
                        )
                      } else {
                        TopAppBarDefaults.topAppBarColors(
                          containerColor = MaterialTheme.colorScheme.surface,
                          scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                          titleContentColor = MaterialTheme.colorScheme.onSurface,
                          actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                          navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      },
                    windowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Top),
                    modifier =
                      topBarGlassModifier.windowInsetsPadding(
                        if (showRail) {
                          WindowInsets(left = NavigationBarHeight)
                            .add(cutoutInsets.only(WindowInsetsSides.Start))
                        } else {
                          cutoutInsets.only(WindowInsetsSides.Start + WindowInsetsSides.End)
                        },
                      ),
                  )
                }
              }
            },
            bottomBar = {
              val onNavItemClick: (Screens, Boolean) -> Unit =
                remember(
                  navController,
                  coroutineScope,
                  topAppBarScrollBehavior,
                  playerBottomSheetState,
                ) {
                  { screen: Screens, isSelected: Boolean ->
                    if (playerBottomSheetState.isExpanded) {
                      playerBottomSheetState.collapseSoft()
                    }

                    if (isSelected && navController.currentDestination?.route == screen.route) {
                      navController.currentBackStackEntry
                        ?.savedStateHandle
                        ?.set("scrollToTop", true)
                      coroutineScope.launch { topAppBarScrollBehavior.state.resetHeightOffset() }
                    } else {
                      val popped = navController.popBackStack(screen.route, inclusive = false)
                      if (!popped) {
                        navController.navigate(screen.route) {
                          popUpTo(
                            if (screen in Screens.VelmoraScreens) Screens.VelmoraHome.route
                            else Screens.Home.route,
                          ) {
                            saveState = true
                          }
                          launchSingleTop = true
                          restoreState = true
                        }
                      }
                    }
                  }
                }

              if (
                !showRail &&
                  currentRoute != "update" &&
                  currentRoute != "listen_together/chat" &&
                  currentRoute != "ambient_mode" &&
                  currentRoute != "music_flow" &&
                  currentRoute != "podcast_video" &&
                  currentRoute != "uptime" &&
                  currentRoute != "wrapped" &&
                  currentRoute?.startsWith("velmora/wrapped") != true &&
                  currentRoute?.startsWith("settings") != true
              ) {
                Box {
                  BottomSheetPlayer(
                    state = playerBottomSheetState,
                    navController = navController,
                    pureBlack = pureBlack,
                    expandQueueRequested = expandQueueRequested,
                    onQueueExpanded = { expandQueueRequested = false },
                    showPlayerMenuRequested = showPlayerMenuRequested,
                    onPlayerMenuShown = { showPlayerMenuRequested = false },
                    showLyricsRequested = showLyricsRequested,
                    onLyricsShown = { showLyricsRequested = false },
                    isInlineWithNav = isDefaultNavCollapsed,
                  )

                  val navSlideDistance =
                    bottomInset + FloatingToolbarBottomPadding + NavigationBarHeight

                  val navOffsetY =
                    if (navigationBarHeight == 0.dp) {
                      navSlideDistance
                    } else {
                      val slideOffset =
                        navSlideDistance * playerBottomSheetState.progress.coerceIn(0f, 1f)
                      val hideOffset =
                        navSlideDistance *
                          (1 -
                            navigationBarHeight.coerceAtMost(NavigationBarHeight) /
                              NavigationBarHeight)
                      slideOffset + hideOffset
                    }

                  if (useFloatingNavBar) {
                    AppFloatingNavBar(
                      navigationItems = navigationItems,
                      currentRoute = currentRoute,
                      onItemClick = onNavItemClick,
                      scrollConnection = floatingNavBarScrollConnection,
                      pureBlack = pureBlack,
                      showPlayerAccessory = hasDockedPlayerAccessory,
                      onAccessoryClick = { playerBottomSheetState.expandSoft() },
                      onMusicRecognitionClick =
                        if (appMode == AppMode.MUSIC) onMusicRecognitionClick else null,
                      musicRecognitionContentDescription = stringResource(R.string.recognition),
                      onSearchLongClick = onRailSearchLongClick,
                      modifier =
                        Modifier.align(Alignment.BottomCenter)
                          .padding(horizontal = 16.dp)
                          .padding(bottom = bottomInset + 8.dp)
                          .graphicsLayer {
                            val hiddenOffset = size.height + (bottomInset + 8.dp).toPx()
                            val navBarHeightPx = navigationBarHeight.toPx()
                            translationY =
                              if (navBarHeightPx == 0f) {
                                hiddenOffset
                              } else {
                                val progress = playerBottomSheetState.progress.coerceIn(0f, 1f)
                                val slideOffset = hiddenOffset * progress
                                val hideOffset =
                                  hiddenOffset * (1 - navBarHeightPx / NavigationBarHeight.toPx())
                                slideOffset + hideOffset
                              }
                          },
                    )
                  } else {
                    Box(
                      modifier =
                        Modifier.align(Alignment.BottomCenter)
                          .height(navSlideDistance)
                          .offset(y = navOffsetY),
                    ) {
                      FloatingNavigationToolbar(
                        items = navigationItems,
                        pureBlack = pureBlack,
                        onMusicFlowClick =
                          if (musicFlowEnabled && appMode == AppMode.MUSIC) {
                            { navController.navigate("music_flow") { launchSingleTop = true } }
                          } else null,
                        musicFlowIconRes = R.drawable.swipe_vertical,
                        musicFlowContentDescription = stringResource(R.string.music_flow),
                        onShuffleClick = if (appMode == AppMode.MUSIC) onShuffleClick else null,
                        shuffleEnabled = shuffleEnabled,
                        shuffleIconRes = R.drawable.shuffle,
                        shuffleContentDescription = stringResource(R.string.shuffle),
                        onMusicRecognitionClick =
                          if (appMode == AppMode.MUSIC) onMusicRecognitionClick else null,
                        musicRecognitionContentDescription = stringResource(R.string.recognition),
                        onAiHubClick =
                          if (appMode == AppMode.MUSIC) {
                            { navController.navigate("settings/ai") { launchSingleTop = true } }
                          } else null,
                        aiHubIconRes = R.drawable.ai_pfp,
                        aiHubContentDescription = stringResource(R.string.ai_lyrics_translation),
                        onWrappedClick =
                          if (appMode == AppMode.MUSIC) {
                            { navController.navigate("wrapped") { launchSingleTop = true } }
                          } else null,
                        onSearchLongClick = onRailSearchLongClick,
                        isCollapsed = isDefaultNavCollapsed && playerBottomSheetState.isCollapsed,
                        onExpandClick = { floatingNavBarScrollConnection.expand() },
                        isSelected = { screen ->
                          currentRoute == screen.route ||
                            currentRoute?.startsWith("${screen.route}/") == true
                        },
                        onItemClick = onNavItemClick,
                        modifier =
                          Modifier.align(Alignment.BottomCenter)
                            .padding(
                              start = FloatingToolbarHorizontalPadding,
                              end = FloatingToolbarHorizontalPadding,
                              bottom = bottomInset + FloatingToolbarBottomPadding,
                            )
                            .height(NavigationBarHeight),
                      )
                    }

                    Box(
                      modifier =
                        Modifier.fillMaxWidth()
                          .align(Alignment.BottomCenter)
                          .height(bottomInsetDp)
                          .graphicsLayer {
                            val progress = playerBottomSheetState.progress
                            alpha =
                              if (
                                progress > 0f ||
                                  useFloatingNavBar ||
                                  !shouldShowNavigationBar ||
                                  (useNewMiniPlayerDesign && !shouldShowNavigationBar)
                              )
                                0f
                              else 1f
                          }
                          .background(baseBg),
                    )
                  }
                }
              } else {
                if (
                  currentRoute != "update" &&
                    currentRoute != "listen_together/chat" &&
                    currentRoute != "ambient_mode" &&
                    currentRoute != "music_flow" &&
                    currentRoute != "podcast_video" &&
                    currentRoute != "uptime" &&
                    currentRoute != "wrapped" &&
                  currentRoute?.startsWith("velmora/wrapped") != true &&
                    currentRoute?.startsWith("settings") != true
                ) {
                  BottomSheetPlayer(
                    state = playerBottomSheetState,
                    navController = navController,
                    pureBlack = pureBlack,
                    expandQueueRequested = expandQueueRequested,
                    onQueueExpanded = { expandQueueRequested = false },
                    showPlayerMenuRequested = showPlayerMenuRequested,
                    onPlayerMenuShown = { showPlayerMenuRequested = false },
                    showLyricsRequested = showLyricsRequested,
                    onLyricsShown = { showLyricsRequested = false },
                    isInlineWithNav = isDefaultNavCollapsed,
                  )
                }

                Box(
                  modifier =
                    Modifier.fillMaxWidth()
                      .align(Alignment.BottomCenter)
                      .height(bottomInsetDp)
                      .graphicsLayer {
                        val progress = playerBottomSheetState.progress
                        alpha =
                          if (
                            progress > 0f ||
                              useFloatingNavBar ||
                              !shouldShowNavigationBar ||
                              (useNewMiniPlayerDesign && !shouldShowNavigationBar)
                          )
                            0f
                          else 1f
                      }
                      .background(baseBg),
                )
              }
            },
            modifier =
              Modifier.fillMaxSize()
                .nestedScroll(topAppBarScrollBehavior.nestedScrollConnection)
                .then(
                  if (!showRail && shouldShowNavigationBar) {
                    Modifier.nestedScroll(floatingNavBarScrollConnection)
                  } else {
                    Modifier
                  },
                ),
          ) {
            Row(Modifier.fillMaxSize()) {
              val onRailItemClick: (Screens, Boolean) -> Unit =
                remember(
                  navController,
                  coroutineScope,
                  topAppBarScrollBehavior,
                  playerBottomSheetState,
                ) {
                  { screen: Screens, isSelected: Boolean ->
                    if (playerBottomSheetState.isExpanded) {
                      playerBottomSheetState.collapseSoft()
                    }

                    if (isSelected && navController.currentDestination?.route == screen.route) {
                      navController.currentBackStackEntry
                        ?.savedStateHandle
                        ?.set("scrollToTop", true)
                      coroutineScope.launch { topAppBarScrollBehavior.state.resetHeightOffset() }
                    } else {
                      val popped = navController.popBackStack(screen.route, inclusive = false)
                      if (!popped) {
                        navController.navigate(screen.route) {
                          popUpTo(
                            if (screen in Screens.VelmoraScreens) Screens.VelmoraHome.route
                            else Screens.Home.route,
                          ) {
                            saveState = true
                          }
                          launchSingleTop = true
                          restoreState = true
                        }
                      }
                    }
                  }
                }

              if (showRail && currentRoute != "update") {
                AppNavigationRail(
                  navigationItems = navigationItems,
                  currentRoute = currentRoute,
                  onItemClick = onRailItemClick,
                  pureBlack = pureBlack,
                  onSearchLongClick = onRailSearchLongClick,
                  onMusicRecognitionClick =
                    if (appMode == AppMode.MUSIC) onMusicRecognitionClick else null,
                  musicRecognitionContentDescription = stringResource(R.string.recognition),
                  onMusicFlowClick =
                    if (musicFlowEnabled && appMode == AppMode.MUSIC) {
                      { navController.navigate("music_flow") { launchSingleTop = true } }
                    } else null,
                  musicFlowIconRes = R.drawable.swipe_vertical,
                  musicFlowContentDescription = stringResource(R.string.music_flow),
                  onShuffleClick = if (appMode == AppMode.MUSIC) onShuffleClick else null,
                  shuffleEnabled = shuffleEnabled,
                  shuffleIconRes = R.drawable.shuffle,
                  shuffleContentDescription = stringResource(R.string.shuffle),
                  onAiHubClick =
                    if (appMode == AppMode.MUSIC) {
                      { navController.navigate("settings/ai") { launchSingleTop = true } }
                    } else null,
                  aiHubIconRes = R.drawable.ai_pfp,
                  aiHubContentDescription = stringResource(R.string.ai_lyrics_translation),
                )
              }
              Box(Modifier.weight(1f)) {
                NavHost(
                  navController = navController,
                  startDestination = startMode.graph,
                  enterTransition = {
                    val currentRouteIndex = navigationItems.indexOfFirst {
                      it.route == targetState.destination.route
                    }
                    val previousRouteIndex = navigationItems.indexOfFirst {
                      it.route == initialState.destination.route
                    }

                    if (currentRouteIndex == -1 || currentRouteIndex > previousRouteIndex)
                      slideInHorizontally(animationSpec = tween(400, easing = EmphasizedEasing)) {
                        it / 8
                      } + fadeIn(tween(400, easing = EmphasizedEasing))
                    else
                      slideInHorizontally(animationSpec = tween(400, easing = EmphasizedEasing)) {
                        -it / 8
                      } + fadeIn(tween(400, easing = EmphasizedEasing))
                  },
                  exitTransition = {
                    val currentRouteIndex = navigationItems.indexOfFirst {
                      it.route == initialState.destination.route
                    }
                    val targetRouteIndex = navigationItems.indexOfFirst {
                      it.route == targetState.destination.route
                    }

                    if (targetRouteIndex == -1 || targetRouteIndex > currentRouteIndex)
                      slideOutHorizontally(animationSpec = tween(400, easing = EmphasizedEasing)) {
                        -it / 8
                      } + fadeOut(tween(400, easing = EmphasizedEasing))
                    else
                      slideOutHorizontally(animationSpec = tween(400, easing = EmphasizedEasing)) {
                        it / 8
                      } + fadeOut(tween(400, easing = EmphasizedEasing))
                  },
                  popEnterTransition = {
                    val currentRouteIndex = navigationItems.indexOfFirst {
                      it.route == targetState.destination.route
                    }
                    val previousRouteIndex = navigationItems.indexOfFirst {
                      it.route == initialState.destination.route
                    }

                    if (previousRouteIndex != -1 && previousRouteIndex < currentRouteIndex)
                      slideInHorizontally(animationSpec = tween(400, easing = EmphasizedEasing)) {
                        it / 8
                      } + fadeIn(tween(400, easing = EmphasizedEasing))
                    else
                      slideInHorizontally(animationSpec = tween(400, easing = EmphasizedEasing)) {
                        -it / 8
                      } + fadeIn(tween(400, easing = EmphasizedEasing))
                  },
                  popExitTransition = {
                    val currentRouteIndex = navigationItems.indexOfFirst {
                      it.route == initialState.destination.route
                    }
                    val targetRouteIndex = navigationItems.indexOfFirst {
                      it.route == targetState.destination.route
                    }

                    if (currentRouteIndex != -1 && currentRouteIndex < targetRouteIndex)
                      slideOutHorizontally(animationSpec = tween(400, easing = EmphasizedEasing)) {
                        -it / 8
                      } + fadeOut(tween(400, easing = EmphasizedEasing))
                    else
                      slideOutHorizontally(animationSpec = tween(400, easing = EmphasizedEasing)) {
                        it / 8
                      } + fadeOut(tween(400, easing = EmphasizedEasing))
                  },
                  modifier =
                    Modifier.layerBackdrop(appBackdrop)
                      .nestedScroll(topAppBarScrollBehavior.nestedScrollConnection),
                ) {
                  navigation(route = VELMORA_GRAPH, startDestination = Screens.VelmoraHome.route) {
                    velmoraGraph(navController)
                  }
                  navigation(
                    route = MUSIC_GRAPH,
                    startDestination =
                      when (tabOpenedFromShortcut ?: defaultOpenTab) {
                        NavigationTab.HOME -> Screens.Home
                        NavigationTab.LIBRARY -> Screens.Library
                        else -> Screens.Home
                      }.route,
                  ) {
                    navigationBuilder(
                      navController = navController,
                      scrollBehavior = topAppBarScrollBehavior,
                      activity = this@MainActivity,
                      snackbarHostState = snackbarHostState,
                    )
                  }
                }
              }
            }
          }

          BottomSheetMenu(
            state = LocalMenuState.current,
            modifier = Modifier.align(Alignment.BottomCenter),
          )

          BottomSheetPage(
            state = LocalBottomSheetPageState.current,
            modifier = Modifier.align(Alignment.BottomCenter),
          )

          if (showAudioDeviceBottomSheet) {
            AudioDeviceBottomSheet(onDismiss = { showAudioDeviceBottomSheet = false })
          }

          val incomingPair by lanSyncManager.incomingPairRequest.collectAsState()
          incomingPair?.let { pairReq ->
            var codeInput by remember(pairReq.peer.id, pairReq.expiresAtMs) { mutableStateOf("") }
            androidx.compose.material3.AlertDialog(
              onDismissRequest = { lanSyncManager.dismissIncomingPairRequest() },
              title = { Text("Pair with ${pairReq.peer.name}") },
              text = {
                Column(
                  verticalArrangement =
                    androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    "Enter the 6-digit Velmora Connect code shown on ${pairReq.peer.name} to bind devices and sync.",
                  )
                  androidx.compose.material3.OutlinedTextField(
                    value = codeInput,
                    onValueChange = { next ->
                      if (next.length <= 6 && next.all { it.isDigit() }) {
                        codeInput = next
                      }
                    },
                    label = { Text("6-digit code") },
                    singleLine = true,
                    keyboardOptions =
                      androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                      ),
                    modifier = Modifier.fillMaxWidth(),
                  )
                  if (!pairReq.error.isNullOrBlank()) {
                    Text(
                      text = pairReq.error!!,
                      color = MaterialTheme.colorScheme.error,
                      style = MaterialTheme.typography.bodySmall,
                    )
                  }
                }
              },
              confirmButton = {
                androidx.compose.material3.Button(
                  onClick = { lanSyncManager.submitIncomingPairCode(codeInput) },
                  enabled = !pairReq.busy && codeInput.length == 6,
                ) {
                  Text(if (pairReq.busy) "Pairing..." else "Pair")
                }
              },
              dismissButton = {
                androidx.compose.material3.TextButton(
                  onClick = { lanSyncManager.dismissIncomingPairRequest() },
                ) {
                  Text("Cancel")
                }
              },
            )
          }

          sharedSong?.let { song ->
            playerConnection?.let {
              Dialog(
                onDismissRequest = { sharedSong = null },
                properties = DialogProperties(usePlatformDefaultWidth = false),
              ) {
                Surface(
                  modifier = Modifier.padding(24.dp),
                  shape = RoundedCornerShape(16.dp),
                  color = AlertDialogDefaults.containerColor,
                  tonalElevation = AlertDialogDefaults.TonalElevation,
                ) {
                  Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    YouTubeSongMenu(
                      song = song,
                      navController = navController,
                      onDismiss = { sharedSong = null },
                    )
                  }
                }
              }
            }
          }

          RingtoneTrimmerDialog(
            isVisible = ringtoneUiState.showTrimmer,
            songId = ringtoneUiState.targetSongId,
            songTitle = ringtoneUiState.targetSongTitle,
            duration = ringtoneUiState.targetSongDuration,
            onDismiss = { ringtoneViewModel.hideTrimmer() },
            onResolveStreamUrl = { ringtoneViewModel.getStreamUrl(this@MainActivity, it) },
            onConfirm = { start, end ->
              ringtoneViewModel.setAsRingtone(this@MainActivity, start, end)
            },
          )

          if (ringtoneUiState.showProgress) {
            RingtoneProgressDialog(
              isVisible = ringtoneUiState.showProgress,
              progress = ringtoneUiState.progress,
              statusMessage = ringtoneUiState.statusMessage,
              isComplete = ringtoneUiState.isComplete,
              isSuccess = ringtoneUiState.isSuccess,
              onDismiss = { ringtoneViewModel.dismissProgress() },
              onOpenSettings = { ringtoneViewModel.openRingtoneSettings(this@MainActivity) },
            )
          }

          if (showSettingDialoge) {
            SettingDialoge(
              onDismissRequest = { showSettingDialoge = false },
              onNavigate = { route ->
                showSettingDialoge = false
                navController.navigate(route)
              },
              homeViewModel = homeViewModel,
              onSwitchToVelmora = { switchWithReveal(AppMode.VELMORA, screenCenter) },
            )
          }

          if (showVelmoraPanel) {
            VelmoraQuickPanel(
              onDismissRequest = { showVelmoraPanel = false },
              onNavigate = { route -> navController.navigate(route) },
              onSwitchToMusic = { switchWithReveal(AppMode.MUSIC, screenCenter) },
            )
          }

          ModeSwitchPanel(
            visible = showModeSwitch,
            current = appMode,
            onDismiss = { showModeSwitch = false },
            onCommit = switchWithReveal,
          )

          // Music needs a YouTube Music account (like desktop); Echo's own sign-in
          // page and settings stay reachable.
          val musicGateOpen =
            appMode == AppMode.MUSIC &&
              !isYouTubeMusicSignedIn(youTubeCookie) &&
              currentRoute != "login" &&
              currentRoute?.startsWith("settings") != true
          if (musicGateOpen) {
            YouTubeMusicGate(
              onSignIn = { navController.navigate("login") },
              onBackToVelmora = { switchWithReveal(AppMode.VELMORA, screenCenter) },
            )
          }

          ModeReveal(revealState)

          OnboardingGate()

          if (showWelcomeDialog && onboardingDone) {
            WelcomeDialog(
              onDismissRequest = {
                showWelcomeDialog = false
                coroutineScope.launch {
                  context.dataStore.edit {
                    it[com.velmora.stepbyte.constants.LastOpenedVersionCodeKey] =
                      BuildConfig.VERSION_CODE
                  }
                }
              },
            )
          }

        }
      }
    }
  }

  private fun handleDeepLinkIntent(intent: Intent, navController: NavHostController) {
    if (VelmoraAccount.handleLink(intent.data)) return
    com.velmora.stepbyte.velmora.social.VelmoraLinks.parse(intent.data)?.let {
      intent.data = null
      com.velmora.stepbyte.velmora.social.VelmoraLinks.requests.value = it
      return
    }
    intent.data?.takeIf { it.scheme == com.velmora.stepbyte.BuildConfig.VELMORA_SCHEME && it.host == "theatre" }?.let { link ->
      com.velmora.stepbyte.velmora.downloads.OpenRequests.flow.value = "theatre:" + (link.pathSegments.firstOrNull() ?: "")
      return
    }
    intent.getStringExtra(com.velmora.stepbyte.velmora.wrapped.share.WrappedReady.EXTRA_OPEN)?.let {
      com.velmora.stepbyte.velmora.downloads.OpenRequests.flow.value = "wrapped:$it"
      intent.removeExtra(com.velmora.stepbyte.velmora.wrapped.share.WrappedReady.EXTRA_OPEN)
      return
    }
    intent.getStringExtra("velmora_open")?.let {
      com.velmora.stepbyte.velmora.downloads.OpenRequests.flow.value = it
      intent.removeExtra("velmora_open")
      return
    }
    var uri = intent.data
    if (uri == null) {
      val extraText = intent.extras?.getString(Intent.EXTRA_TEXT)
      if (extraText != null) {
        val urlRegex = "(https?://[^\\s]+)".toRegex()
        val match = urlRegex.find(extraText)
        if (match != null) {
          uri = match.value.toUri()
        }
      }
    }
    if (uri == null) return

    intent.data = null
    intent.removeExtra(Intent.EXTRA_TEXT)
    val coroutineScope = lifecycle.coroutineScope

    val listenCode =
      uri.getQueryParameter("code")
        ?: uri.getQueryParameter("room")
        ?: uri.pathSegments.getOrNull(1)
    val isListenLink =
      uri.pathSegments.firstOrNull() == "listen" ||
        uri.host?.equals("listen", ignoreCase = true) == true
    if (!listenCode.isNullOrBlank() && isListenLink) {
      val username = dataStore.get(ListenTogetherUsernameKey, "").ifBlank { "Guest" }
      listenTogetherManager.joinRoom(listenCode, username)
      return
    }

    when (val path = uri.pathSegments.firstOrNull()) {
      "playlist" -> {
        val playlistId = validOnlinePlaylistId(uri.getQueryParameter("list"))
        if (playlistId == null) {
          android.widget.Toast.makeText(
              this,
              R.string.invalid_playlist_url,
              android.widget.Toast.LENGTH_SHORT,
            )
            .show()
        } else {
          if (playlistId.startsWith("OLAK5uy_")) {
            coroutineScope.launch(Dispatchers.IO) {
              YouTube.albumSongs(playlistId)
                .onSuccess { songs ->
                  songs.firstOrNull()?.album?.id?.let { browseId ->
                    withContext(Dispatchers.Main) {
                      navController.navigate("album/${URLEncoder.encode(browseId, "UTF-8")}")
                    }
                  }
                }
                .onFailure { reportException(it) }
            }
          } else {
            onlinePlaylistRoute(playlistId)?.let { navController.navigate(it) }
          }
        }
      }
      "browse" ->
        uri.lastPathSegment?.let { browseId ->
          navController.navigate("album/${URLEncoder.encode(browseId, "UTF-8")}")
        }
      "channel",
      "c" ->
        uri.lastPathSegment?.let { artistId ->
          navController.navigate("artist/${URLEncoder.encode(artistId, "UTF-8")}")
        }
      "search" -> {
        uri.getQueryParameter("q")?.let {
          navController.navigate("search/${URLEncoder.encode(it, "UTF-8")}")
        }
      }
      else -> {
        val videoId =
          when {
            path == "watch" -> uri.getQueryParameter("v")
            uri.host == "youtu.be" ->
              uri.pathSegments.firstOrNull()
            else -> null
          }

        val playlistId = uri.getQueryParameter("list")

        if (videoId != null) {
          coroutineScope.launch(Dispatchers.IO) {
            YouTube.queue(listOf(videoId), playlistId)
              .onSuccess { queue ->
                withContext(Dispatchers.Main) {
                  var attempts = 0
                  while (playerConnection == null && attempts < 20) {
                    delay(100)
                    attempts++
                  }
                  playerConnection?.playQueue(
                    YouTubeQueue(
                      WatchEndpoint(videoId = queue.firstOrNull()?.id, playlistId = playlistId),
                      queue.firstOrNull()?.toMediaMetadata(),
                    ),
                  )
                }
              }
              .onFailure { reportException(it) }
          }
        } else if (playlistId != null) {
          coroutineScope.launch(Dispatchers.IO) {
            YouTube.queue(null, playlistId)
              .onSuccess { queue ->
                val firstItem = queue.firstOrNull()
                withContext(Dispatchers.Main) {
                  var attempts = 0
                  while (playerConnection == null && attempts < 20) {
                    delay(100)
                    attempts++
                  }
                  playerConnection?.playQueue(
                    YouTubeQueue(
                      WatchEndpoint(videoId = firstItem?.id, playlistId = playlistId),
                      firstItem?.toMediaMetadata(),
                    ),
                  )
                }
              }
              .onFailure { reportException(it) }
          }
        }
      }
    }
  }

  @SuppressLint("ObsoleteSdkInt")
  private fun setSystemBarAppearance(isDark: Boolean) {
    WindowCompat.getInsetsController(window, window.decorView.rootView).apply {
      isAppearanceLightStatusBars = !isDark
      isAppearanceLightNavigationBars = !isDark
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
      window.statusBarColor =
        (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
      window.navigationBarColor =
        (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
    }
  }

  private fun handleRecognitionIntent(
    intent: Intent,
    navController: NavHostController,
  ) {
    if (intent.action != ACTION_RECOGNITION) return
    val autoStart = intent.getBooleanExtra(EXTRA_AUTO_START_RECOGNITION, false)

    intent.removeExtra(EXTRA_AUTO_START_RECOGNITION)
    navController.navigate(if (autoStart) "recognition?autoStart=true" else "recognition") {
      launchSingleTop = true
    }
  }

  private fun handleAssistantSearchIntent(
    intent: Intent,
    navController: NavHostController,
  ) {
    if (intent.action == android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
      // A recreated activity gets the same intent again: play it only once.
      if (intent.getBooleanExtra(EXTRA_VOICE_REQUEST_HANDLED, false)) return
      intent.putExtra(EXTRA_VOICE_REQUEST_HANDLED, true)
      val query = intent.getStringExtra(android.app.SearchManager.QUERY)
      val extras = intent.extras
      val request = ++voiceRequestCount
      lifecycleScope.launch {
        // On a cold start the voice request arrives before the service is connected.
        val connection = snapshotFlow { playerConnection }.filterNotNull().first()
        val queue =
          withContext(Dispatchers.IO) {
            runCatching {
                connection.service.mediaLibrarySessionCallback.voiceSearchQueue(query, extras)
              }
              .onFailure(::reportException)
              .getOrNull()
          }
        queue?.mediaItems?.getOrNull(queue.startIndex)?.let {
          connection.service.warmArtwork(it.mediaMetadata.artworkUri)
        }
        // A later request already took over.
        if (request != voiceRequestCount) return@launch
        when {
          queue != null ->
            connection.playQueue(
              ListQueue(
                items = queue.mediaItems,
                startIndex = queue.startIndex,
                position = queue.startPositionMs.coerceAtLeast(0L),
              ),
            )
          // Nothing to play: at least show what was asked for.
          !query.isNullOrBlank() ->
            navController.navigate("search/${URLEncoder.encode(query, "UTF-8")}")
        }
      }
    }
  }
}

val LocalDatabase = staticCompositionLocalOf<MusicDatabase> { error("No database provided") }
val LocalRingtoneViewModel =
  compositionLocalOf<RingtoneViewModel> { error("No RingtoneViewModel provided") }

val LocalPlayerConnection =
  staticCompositionLocalOf<PlayerConnection?> { error("No PlayerConnection provided") }

val LocalPlayerAwareWindowInsets =
  compositionLocalOf<WindowInsets> { error("No WindowInsets provided") }
val LocalDownloadUtil = staticCompositionLocalOf<DownloadUtil> { error("No DownloadUtil provided") }
val LocalSyncUtils = staticCompositionLocalOf<SyncUtils> { error("No SyncUtils provided") }
val LocalListenTogetherManager =
  staticCompositionLocalOf<com.velmora.stepbyte.listentogether.ListenTogetherManager?> { null }
val LocalIsPlayerExpanded = compositionLocalOf { false }
val LocalExpandPlayer = staticCompositionLocalOf<() -> Unit> { {} }
