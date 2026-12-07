package com.velmora.stepbyte.ui.screens

import android.app.Activity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.navArgument
import com.velmora.stepbyte.innertube.pages.PodcastPage
import com.velmora.stepbyte.constants.DarkModeKey
import com.velmora.stepbyte.constants.PureBlackKey
import com.velmora.stepbyte.velmora.changelog.ChangelogScreen
import com.velmora.stepbyte.velmora.commitscreen.CommitScreen
import com.velmora.stepbyte.velmora.updater.UpdateScreen
import com.velmora.stepbyte.ui.screens.ambient.AmbientModeScreen
import com.velmora.stepbyte.ui.screens.artist.ArtistAlbumsScreen
import com.velmora.stepbyte.ui.screens.artist.ArtistItemsScreen
import com.velmora.stepbyte.ui.screens.artist.ArtistScreen
import com.velmora.stepbyte.ui.screens.artist.ArtistSongsScreen
import com.velmora.stepbyte.ui.screens.equalizer.EqScreen
import com.velmora.stepbyte.ui.screens.equalizer.axion.AxionEqScreen
import com.velmora.stepbyte.ui.screens.generate.GenerateScreen
import com.velmora.stepbyte.ui.screens.library.LibraryScreen
import com.velmora.stepbyte.ui.screens.library.LocalSongScreen
import com.velmora.stepbyte.ui.screens.musicflow.MusicFlowScreen
import com.velmora.stepbyte.ui.screens.playlist.AutoPlaylistScreen
import com.velmora.stepbyte.ui.screens.playlist.BottomPlaylistScreen
import com.velmora.stepbyte.ui.screens.playlist.CachePlaylistScreen
import com.velmora.stepbyte.ui.screens.playlist.LocalPlaylistScreen
import com.velmora.stepbyte.ui.screens.playlist.OnlinePlaylistScreen
import com.velmora.stepbyte.ui.screens.playlist.SpotifyPlaylistDetailScreen
import com.velmora.stepbyte.ui.screens.playlist.TopPlaylistScreen
import com.velmora.stepbyte.ui.screens.recognition.RecognitionHistoryScreen
import com.velmora.stepbyte.ui.screens.recognition.RecognitionScreen
import com.velmora.stepbyte.ui.screens.search.OnlineSearchResult
import com.velmora.stepbyte.ui.screens.search.SearchScreen
import com.velmora.stepbyte.ui.screens.settings.AboutScreen
import com.velmora.stepbyte.ui.screens.settings.AccountSettingsScreen
import com.velmora.stepbyte.ui.screens.settings.AiSettings
import com.velmora.stepbyte.ui.screens.settings.AppearanceSettings
import com.velmora.stepbyte.ui.screens.settings.BackupAndRestore
import com.velmora.stepbyte.ui.screens.settings.BlockedArtistsScreen
import com.velmora.stepbyte.ui.screens.settings.ContentSettings
import com.velmora.stepbyte.ui.screens.settings.DarkMode
import com.velmora.stepbyte.ui.screens.settings.DislikedSongsScreen
import com.velmora.stepbyte.ui.screens.settings.EngineLabScreen
import com.velmora.stepbyte.ui.screens.settings.VelmoraConnectSettingsScreen
import com.velmora.stepbyte.ui.screens.settings.GlassEffectSettings
import com.velmora.stepbyte.ui.screens.settings.MusicFlowSettings
import com.velmora.stepbyte.ui.screens.settings.PlayerSettings
import com.velmora.stepbyte.ui.screens.settings.PrivacySettings
import com.velmora.stepbyte.ui.screens.settings.SettingsScreen
import com.velmora.stepbyte.ui.screens.settings.StorageSettings
import com.velmora.stepbyte.ui.screens.settings.ThemeScreen
import com.velmora.stepbyte.ui.screens.settings.UpdateSettings
import com.velmora.stepbyte.ui.screens.settings.UptimeScreen
import com.velmora.stepbyte.ui.screens.settings.integrations.ListenTogetherSettings
import com.velmora.stepbyte.utils.rememberEnumPreference
import com.velmora.stepbyte.utils.rememberPreference

@OptIn(ExperimentalMaterial3Api::class)
fun NavGraphBuilder.navigationBuilder(
  navController: NavHostController,
  scrollBehavior: TopAppBarScrollBehavior,
  activity: Activity,
  snackbarHostState: SnackbarHostState,
) {
  composable(Screens.Home.route) {
    HomeScreen(navController = navController, snackbarHostState = snackbarHostState)
  }

  composable(Screens.Podcast.route) {
    com.velmora.stepbyte.ui.screens.podcast.PodcastsScreen(navController = navController)
  }

  composable(Screens.Search.route) {
    val pureBlackEnabled by rememberPreference(PureBlackKey, defaultValue = false)
    val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
    val isSystemInDarkTheme = isSystemInDarkTheme()
    val useDarkTheme =
      remember(darkTheme, isSystemInDarkTheme) {
        if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
      }
    val pureBlack = remember(pureBlackEnabled, useDarkTheme) { pureBlackEnabled && useDarkTheme }
    SearchScreen(navController = navController, pureBlack = pureBlack)
  }

  composable(Screens.Library.route) { LibraryScreen(navController) }


  composable("history") { HistoryScreen(navController) }

  composable("ambient_mode") { AmbientModeScreen(navController) }

  composable("music_flow") { MusicFlowScreen(navController) }

  composable(
    route = "podcast_video",
    enterTransition = { fadeIn(tween(300)) },
    exitTransition = { fadeOut(tween(300)) },
    popEnterTransition = { fadeIn(tween(300)) },
    popExitTransition = { fadeOut(tween(300)) },
  ) {
    com.velmora.stepbyte.ui.screens.podcast.PodcastVideoScreen(navController)
  }

  composable("local_songs") { LocalSongScreen(navController) }

  composable("stats") { StatsScreen(navController) }

  // Echo's old Wrapped is replaced: every way in opens Velmora's, on the music side.
  // (The Velmora-mode route, velmora/wrapped/{side}, lives in velmoraGraph.)
  composable("wrapped") { com.velmora.stepbyte.velmora.wrapped.ui.WrappedScreen(navController, "music") }

  composable("mood_and_genres") { MoodAndGenresScreen(navController, scrollBehavior) }

  composable("account") { AccountScreen(navController, scrollBehavior) }

  composable("new_release") { NewReleaseScreen(navController, scrollBehavior) }

  composable("charts_screen") { ChartsScreen(navController) }

  composable(
    route = "browse/{browseId}",
    arguments = listOf(navArgument("browseId") { type = NavType.StringType }),
  ) {
    BrowseScreen(navController, scrollBehavior, it.arguments?.getString("browseId"))
  }

  composable(
    route = "search/{query}",
    arguments = listOf(navArgument("query") { type = NavType.StringType }),
    enterTransition = { fadeIn(tween(250)) },
    exitTransition = {
      if (targetState.destination.route?.startsWith("search/") == true) {
        fadeOut(tween(200))
      } else {
        fadeOut(tween(200)) + slideOutHorizontally { -it / 2 }
      }
    },
    popEnterTransition = {
      if (initialState.destination.route?.startsWith("search/") == true) {
        fadeIn(tween(250))
      } else {
        fadeIn(tween(250)) + slideInHorizontally { -it / 2 }
      }
    },
    popExitTransition = { fadeOut(tween(200)) },
  ) {
    OnlineSearchResult(navController)
  }

  composable(
    route = "album/{albumId}",
    arguments = listOf(navArgument("albumId") { type = NavType.StringType }),
  ) {
    AlbumScreen(navController, scrollBehavior)
  }

  composable(
    route = "artist/{artistId}",
    arguments = listOf(navArgument("artistId") { type = NavType.StringType }),
  ) { backStackEntry ->
    // A podcast episode's "artist" is its show (an MPSP browse id), which is a playlist.
    val artistId = backStackEntry.arguments?.getString("artistId")
    if (PodcastPage.isShowBrowseId(artistId)) {
      LaunchedEffect(artistId) {
        navController.navigate("online_playlist/${PodcastPage.showId(artistId!!)}") {
          popUpTo(backStackEntry.destination.id) { inclusive = true }
        }
      }
    } else {
      ArtistScreen(navController, scrollBehavior)
    }
  }

  composable(
    route = "artist/{artistId}/songs",
    arguments = listOf(navArgument("artistId") { type = NavType.StringType }),
  ) {
    ArtistSongsScreen(navController, scrollBehavior)
  }

  composable(
    route = "artist/{artistId}/albums",
    arguments = listOf(navArgument("artistId") { type = NavType.StringType }),
  ) {
    ArtistAlbumsScreen(navController, scrollBehavior)
  }

  composable(
    route = "artist/{artistId}/items?browseId={browseId}?params={params}",
    arguments =
      listOf(
        navArgument("artistId") { type = NavType.StringType },
        navArgument("browseId") {
          type = NavType.StringType
          nullable = true
        },
        navArgument("params") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) {
    ArtistItemsScreen(navController, scrollBehavior)
  }

  composable(
    route = "online_playlist/{playlistId}",
    arguments = listOf(navArgument("playlistId") { type = NavType.StringType }),
  ) {
    OnlinePlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "spotify_playlist/{playlistId}?title={title}&cover={cover}",
    arguments =
      listOf(
        navArgument("playlistId") { type = NavType.StringType },
        navArgument("title") {
          type = NavType.StringType
          defaultValue = "Playlist"
        },
        navArgument("cover") {
          type = NavType.StringType
          defaultValue = ""
        },
      ),
  ) { backStackEntry ->
    val playlistId = backStackEntry.arguments?.getString("playlistId") ?: return@composable
    val title = backStackEntry.arguments?.getString("title") ?: "Playlist"
    val cover = backStackEntry.arguments?.getString("cover") ?: ""
    SpotifyPlaylistDetailScreen(
      navController = navController,
      scrollBehavior = scrollBehavior,
      playlistId = playlistId,
      playlistTitle = title,
      playlistCover = cover,
    )
  }

  composable(
    route = "local_playlist/{playlistId}",
    arguments = listOf(navArgument("playlistId") { type = NavType.StringType }),
  ) {
    LocalPlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "auto_playlist/{playlist}",
    arguments = listOf(navArgument("playlist") { type = NavType.StringType }),
  ) {
    AutoPlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "cache_playlist/{playlist}",
    arguments = listOf(navArgument("playlist") { type = NavType.StringType }),
  ) {
    CachePlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "top_playlist/{top}",
    arguments = listOf(navArgument("top") { type = NavType.StringType }),
  ) {
    TopPlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "bottom_playlist/{bottom}",
    arguments = listOf(navArgument("bottom") { type = NavType.StringType }),
  ) {
    BottomPlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "youtube_browse/{browseId}?params={params}",
    arguments =
      listOf(
        navArgument("browseId") {
          type = NavType.StringType
          nullable = true
        },
        navArgument("params") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) {
    YouTubeBrowseScreen(navController)
  }

  composable("settings") { SettingsScreen(navController, scrollBehavior) }
  composable("blocked_artists") { BlockedArtistsScreen(navController) }
  composable("disliked_songs") { DislikedSongsScreen(navController) }

  composable(
    route = "settings/update?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    UpdateSettings(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable(
    route = com.velmora.stepbyte.velmora.settings.VelmoraSettingsRoutes.ROUTE,
    arguments = listOf(androidx.navigation.navArgument("section") { type = androidx.navigation.NavType.StringType }),
  ) { entry ->
    com.velmora.stepbyte.velmora.settings.VelmoraSettingsScreen(entry.arguments?.getString("section") ?: "account", navController)
  }

  composable(route = com.velmora.stepbyte.velmora.settings.VelmoraSettingsRoutes.TRANSFER) {
    com.velmora.stepbyte.velmora.settings.EchoTransferScreen(navController)
  }

  composable(
    route = "settings/velmora_connect",
  ) {
    VelmoraConnectSettingsScreen(navController, scrollBehavior)
  }

  composable(
    route = "settings/account?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    AccountSettingsScreen(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable(
    route = "settings/integrations?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    AccountSettingsScreen(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey") ?: "Integrations",
    )
  }

  composable("ambient_settings") {
    com.velmora.stepbyte.ui.screens.settings.AmbientSettingsScreen(navController)
  }
  composable("settings/ambient") {
    com.velmora.stepbyte.ui.screens.settings.AmbientSettingsScreen(navController)
  }

  composable(
    route = "settings/appearance?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    AppearanceSettings(
      navController,
      scrollBehavior,
      activity,
      snackbarHostState,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable("settings/appearance/theme") { ThemeScreen(navController) }
  composable("settings/music_flow") { MusicFlowSettings(navController, scrollBehavior) }
  composable(
    route = "settings/appearance/haptics?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    com.velmora.stepbyte.ui.screens.settings.HapticsSettings(
      navController = navController,
      scrollBehavior = scrollBehavior,
      activity = activity,
      snackbarHostState = snackbarHostState,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }


  composable("settings/appearance/font") {
    com.velmora.stepbyte.ui.screens.settings.FontSelectionScreen(navController, scrollBehavior)
  }

  composable("settings/listening_summary") {
    com.velmora.stepbyte.ui.screens.ListeningSummaryScreen(navController)
  }

  composable(
    route = "detailed_listening_history/{startTimestamp}",
    arguments = listOf(navArgument("startTimestamp") { type = NavType.StringType }),
  ) {
    com.velmora.stepbyte.ui.screens.DetailedListeningHistoryScreen(navController)
  }

  composable("settings/appearance/liquidglass") {
    GlassEffectSettings(navController, scrollBehavior)
  }

  composable(
    route = "settings/content?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    ContentSettings(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable("uptime") { UptimeScreen(navController, scrollBehavior) }

  composable(
    route = "settings/ai?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    AiSettings(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable(
    route = "settings/player?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    PlayerSettings(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable(
    route =
      "settings/storage?autoOpenExportPicker={autoOpenExportPicker}&highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("autoOpenExportPicker") {
          type = NavType.BoolType
          defaultValue = false
        },
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    val autoOpenExportPicker = backStackEntry.arguments?.getBoolean("autoOpenExportPicker") ?: false
    StorageSettings(
      navController = navController,
      scrollBehavior = scrollBehavior,
      autoOpenExportPicker = autoOpenExportPicker,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable("settings/equalizer") { AxionEqScreen(onBackClick = { navController.navigateUp() }) }

  composable(
    route = "settings/privacy?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    PrivacySettings(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable(
    route = "settings/backup_restore?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    BackupAndRestore(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable("settings/extensions") {
    com.velmora.stepbyte.ui.screens.settings.ExtensionSettingsScreen(
      navController = navController,
      scrollBehavior = scrollBehavior,
    )
  }
  composable("settings/discord") {
    com.velmora.stepbyte.ui.screens.settings.DiscordSettings(navController, scrollBehavior)
  }

  composable("settings/lastfm") {
    com.velmora.stepbyte.ui.screens.settings.LastFMSettingsScreen(navController)
  }

  composable("settings/discord/experimental") {
    com.velmora.stepbyte.ui.screens.settings.DiscordExperimental(navController)
  }

  composable("settings/spotify_import") { SpotifyImportScreen(navController) }

  composable("settings/spotify_login") { backStackEntry ->
    val parentEntry =
      remember(backStackEntry) {
        runCatching { navController.getBackStackEntry("settings/spotify_import") }.getOrNull()
      }
    val viewModel: com.velmora.stepbyte.spotifyimport.SpotifyImportViewModel =
      if (parentEntry != null) {
        androidx.hilt.navigation.compose.hiltViewModel(parentEntry)
      } else {
        androidx.hilt.navigation.compose.hiltViewModel()
      }
    SpotifyLoginScreen(
      navController = navController,
      onCookiesCaptured = { spDc, spKey ->
        viewModel.connectWithCookies(spDc = spDc, spKey = spKey)
      },
    )
  }


  // Hidden: seven taps on the logo in About.
  composable("settings/engine-lab") { EngineLabScreen(navController) }

  composable(
    route = "settings/about?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    AboutScreen(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable("update") { UpdateScreen(navController) }

  composable("login") { LoginScreen(navController) }

  dialog("equalizer") { EqScreen(navController = navController) }

  composable("recognition") { RecognitionScreen(navController) }

  composable("recognition_history") { RecognitionHistoryScreen(navController) }
  composable("settings/changelog") { ChangelogScreen(navController, scrollBehavior) }
  composable("settings/commits") { CommitScreen(navController, scrollBehavior) }
  composable("generate") { GenerateScreen(navController) }

  composable("settings/navidrome_login") {
    val context = androidx.compose.ui.platform.LocalContext.current
    val entryPoint =
      dagger.hilt.android.EntryPointAccessors.fromApplication(
        context.applicationContext,
        com.velmora.stepbyte.cloud.CloudEntryPoint::class.java,
      )
    com.velmora.stepbyte.ui.screens.settings.cloud.NavidromeLoginScreen(
      navController,
      entryPoint.navidromeRepository(),
    )
  }

  composable("settings/navidrome_dashboard") {
    val context = androidx.compose.ui.platform.LocalContext.current
    val entryPoint =
      dagger.hilt.android.EntryPointAccessors.fromApplication(
        context.applicationContext,
        com.velmora.stepbyte.cloud.CloudEntryPoint::class.java,
      )
    com.velmora.stepbyte.ui.screens.settings.cloud.NavidromeDashboardScreen(
      navController,
      entryPoint.navidromeRepository(),
    )
  }

  composable("settings/jellyfin_login") {
    val context = androidx.compose.ui.platform.LocalContext.current
    val entryPoint =
      dagger.hilt.android.EntryPointAccessors.fromApplication(
        context.applicationContext,
        com.velmora.stepbyte.cloud.CloudEntryPoint::class.java,
      )
    com.velmora.stepbyte.ui.screens.settings.cloud.JellyfinLoginScreen(
      navController,
      entryPoint.jellyfinRepository(),
    )
  }

  composable("settings/jellyfin_dashboard") {
    val context = androidx.compose.ui.platform.LocalContext.current
    val entryPoint =
      dagger.hilt.android.EntryPointAccessors.fromApplication(
        context.applicationContext,
        com.velmora.stepbyte.cloud.CloudEntryPoint::class.java,
      )
    com.velmora.stepbyte.ui.screens.settings.cloud.JellyfinDashboardScreen(
      navController,
      entryPoint.jellyfinRepository(),
    )
  }
}
