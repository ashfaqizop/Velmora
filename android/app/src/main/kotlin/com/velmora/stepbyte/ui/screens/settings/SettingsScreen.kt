package com.velmora.stepbyte.ui.screens.settings

import com.velmora.stepbyte.ui.component.glassBar
import com.velmora.stepbyte.ui.component.glassOn
import com.velmora.stepbyte.ui.component.glassPanel
import com.velmora.stepbyte.ui.component.glassContentColor
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.sp
import com.velmora.stepbyte.ui.component.glassTopBarColors
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.velmora.stepbyte.LocalPlayerAwareWindowInsets
import com.velmora.stepbyte.R
import com.velmora.stepbyte.velmora.updater.getUpdateAvailableState
import com.velmora.stepbyte.ui.component.IconButton
import com.velmora.stepbyte.ui.component.Material3SettingsGroup
import com.velmora.stepbyte.ui.component.Material3SettingsItem
import com.velmora.stepbyte.ui.screens.Screens
import com.velmora.stepbyte.ui.utils.backToMain

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  highlightKey: String? = null,
) {
  val uriHandler = LocalUriHandler.current
  val context = LocalContext.current
  val isAndroid12OrLater = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
  val isUpdateAvailable =
    getUpdateAvailableState(context) &&
      com.velmora.stepbyte.velmora.updater.getAutoUpdateCheckSetting(context)

  var searchQuery by rememberSaveable { mutableStateOf("") }
  val searchLower = searchQuery.lowercase()

  val accountText = stringResource(R.string.account)
  val appearanceText = stringResource(R.string.appearance)
  val playerText = stringResource(R.string.player_and_audio)
  val listenTogetherText = stringResource(R.string.listen_together)
  val contentText = stringResource(R.string.content)
  val aiLyricsText = stringResource(R.string.ai_lyrics_translation)
  val privacyText = stringResource(R.string.privacy)
  val storageText = stringResource(R.string.storage)
  val backupText = stringResource(R.string.backup_restore)
  val systemUpdateText = stringResource(R.string.system_update)
  val aboutText = stringResource(R.string.about)

  val accountDesc = stringResource(R.string.setting_desc_account)
  val appearanceDesc = stringResource(R.string.setting_desc_appearance)
  val playerDesc = stringResource(R.string.setting_desc_player)
  val listenTogetherDesc = stringResource(R.string.setting_desc_listen_together)
  val contentDesc = stringResource(R.string.setting_desc_content)
  val aiLyricsDesc = stringResource(R.string.setting_desc_ai)
  val privacyDesc = stringResource(R.string.setting_desc_privacy)
  val storageDesc = stringResource(R.string.setting_desc_storage)
  val backupDesc = stringResource(R.string.setting_desc_backup)
  val systemUpdateDesc = stringResource(R.string.setting_desc_update)
  val aboutDesc = stringResource(R.string.setting_desc_about)

  val scrollState = rememberScrollState()
  Column(
    Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal),
      )
      .verticalScroll(scrollState)
      .padding(horizontal = 16.dp),
  ) {
    Spacer(
      Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top),
      ),
    )
    Text(
      text = stringResource(R.string.settings),
      style =
        if (glassOn()) MaterialTheme.typography.displaySmall.copy(fontFamily = com.velmora.stepbyte.velmora.shell.Brand.Serif, fontSize = 42.sp, lineHeight = 46.sp)
        else MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold),
      color = if (glassOn()) glassContentColor() else MaterialTheme.colorScheme.onBackground,
      modifier = Modifier.padding(start = 8.dp, top = if (glassOn()) 8.dp else 24.dp, bottom = 16.dp),
    )

    TextField(
      value = searchQuery,
      onValueChange = { searchQuery = it },
      placeholder = { Text(stringResource(R.string.search)) },
      leadingIcon = {
        Icon(
          imageVector = Icons.Rounded.Search,
          contentDescription = stringResource(R.string.search),
        )
      },
      trailingIcon = {
        if (searchQuery.isNotEmpty()) {
          IconButton(onClick = { searchQuery = "" }) {
            Icon(imageVector = Icons.Rounded.Clear, contentDescription = "Clear")
          }
        }
      },
      shape = if (glassOn()) CircleShape else RoundedCornerShape(28.dp),
      colors =
        TextFieldDefaults.colors(
          focusedContainerColor = if (glassOn()) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHighest,
          unfocusedContainerColor = if (glassOn()) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHighest,
          focusedTextColor = if (glassOn()) glassContentColor() else MaterialTheme.colorScheme.onSurface,
          unfocusedTextColor = if (glassOn()) glassContentColor() else MaterialTheme.colorScheme.onSurface,
          focusedPlaceholderColor = if (glassOn()) glassContentColor().copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurfaceVariant,
          unfocusedPlaceholderColor = if (glassOn()) glassContentColor().copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurfaceVariant,
          focusedLeadingIconColor = if (glassOn()) glassContentColor() else MaterialTheme.colorScheme.onSurfaceVariant,
          unfocusedLeadingIconColor = if (glassOn()) glassContentColor() else MaterialTheme.colorScheme.onSurfaceVariant,
          focusedTrailingIconColor = if (glassOn()) glassContentColor() else MaterialTheme.colorScheme.onSurfaceVariant,
          unfocusedTrailingIconColor = if (glassOn()) glassContentColor() else MaterialTheme.colorScheme.onSurfaceVariant,
          focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
          unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
          disabledIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
        ),
      modifier =
        Modifier.fillMaxWidth()
          .padding(start = 8.dp, end = 8.dp, bottom = 16.dp)
          .then(if (glassOn()) Modifier.glassPanel(CircleShape) else Modifier),
    )

    // Velmora's own pages, plus Transfer from Echo Music.
    val velmoraItems = buildList {
      com.velmora.stepbyte.velmora.settings.VELMORA_SECTIONS.forEach { s ->
        if (s.title.lowercase().contains(searchLower) || s.description.lowercase().contains(searchLower) || "velmora".contains(searchLower)) {
          add(
            Material3SettingsItem(
              icon = androidx.compose.ui.graphics.vector.rememberVectorPainter(s.icon),
              title = { Text(s.title) },
              description = { Text(s.description) },
              onClick = { navController.navigate(com.velmora.stepbyte.velmora.settings.VelmoraSettingsRoutes.section(s.id)) },
            ),
          )
        }
      }
      if ("transfer from echo music".contains(searchLower) || "echo".contains(searchLower) || "import".contains(searchLower)) {
        add(
          Material3SettingsItem(
            icon = androidx.compose.ui.graphics.vector.rememberVectorPainter(Icons.Rounded.SwapHoriz),
            title = { Text("Transfer from Echo Music") },
            description = { Text("Bring your library, playlists and settings over") },
            onClick = { navController.navigate(com.velmora.stepbyte.velmora.settings.VelmoraSettingsRoutes.TRANSFER) },
          ),
        )
      }
    }

    val itemsList = buildList {
      if (
        accountText.lowercase().contains(searchLower) ||
          accountDesc.lowercase().contains(searchLower)
      ) {
        add(
          Material3SettingsItem(
            isHighlighted = (highlightKey == accountText),
            icon = painterResource(R.drawable.account),
            title = { Text(accountText) },
            description = { Text(accountDesc) },
            onClick = { navController.navigate("settings/account") },
          ),
        )
      }

      if (
        "velmora connect".contains(searchLower) ||
          "sync".contains(searchLower) ||
          "desktop".contains(searchLower)
      ) {
        add(
          Material3SettingsItem(
            isHighlighted = (highlightKey == "Velmora Connect"),
            icon = painterResource(R.drawable.ic_velmora_connect),
            title = { Text("Velmora Connect") },
            description = { Text("Pair with Desktop, sync account, playlists & playback") },
            onClick = { navController.navigate("settings/velmora_connect") },
          ),
        )
      }

      if (
        aiLyricsText.lowercase().contains(searchLower) ||
          aiLyricsDesc.lowercase().contains(searchLower)
      ) {
        add(
          Material3SettingsItem(
            isHighlighted = (highlightKey == aiLyricsText),
            customIcon = {
              Text(
                text = "Ai",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color =
                  if (highlightKey == aiLyricsText) MaterialTheme.colorScheme.onSurface
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            },
            title = { Text(aiLyricsText) },
            description = { Text(aiLyricsDesc) },
            onClick = { navController.navigate("settings/ai") },
          ),
        )
      }

      if ("listening summary".contains(searchLower)) {
        add(
          Material3SettingsItem(
            icon = painterResource(com.velmora.stepbyte.R.drawable.history),
            title = { Text(stringResource(com.velmora.stepbyte.R.string.listening_summary)) },
            description = {
              Text(stringResource(com.velmora.stepbyte.R.string.listening_summary_desc))
            },
            onClick = { navController.navigate("settings/listening_summary") },
          ),
        )
      }

      if (
        "velmora wrapped".contains(searchLower) ||
          "wrapped".contains(searchLower) ||
          "replay".contains(searchLower)
      ) {
        add(
          Material3SettingsItem(
            icon = painterResource(com.velmora.stepbyte.R.drawable.ic_velmora_wrapped),
            title = { Text("Velmora Wrapped") },
            description = { Text("Your year in sound & personal music recap") },
            onClick = { navController.navigate("wrapped") },
          ),
        )
      }

      if (
        appearanceText.lowercase().contains(searchLower) ||
          appearanceDesc.lowercase().contains(searchLower)
      ) {
        add(
          Material3SettingsItem(
            isHighlighted = (highlightKey == appearanceText),
            icon = painterResource(R.drawable.palette),
            title = { Text(appearanceText) },
            description = { Text(appearanceDesc) },
            onClick = { navController.navigate("settings/appearance") },
          ),
        )
      }
      if (
        playerText.lowercase().contains(searchLower) || playerDesc.lowercase().contains(searchLower)
      ) {
        add(
          Material3SettingsItem(
            isHighlighted = (highlightKey == playerText),
            icon = painterResource(R.drawable.play),
            title = { Text(playerText) },
            description = { Text(playerDesc) },
            onClick = { navController.navigate("settings/player") },
          ),
        )
      }
      val musicFlowText = stringResource(R.string.music_flow)
      val musicFlowDesc = stringResource(R.string.music_flow_settings_description)
      if (
        musicFlowText.lowercase().contains(searchLower) ||
          musicFlowDesc.lowercase().contains(searchLower)
      ) {
        add(
          Material3SettingsItem(
            isHighlighted = (highlightKey == musicFlowText),
            icon = painterResource(R.drawable.swipe_vertical),
            title = { Text(musicFlowText) },
            description = { Text(musicFlowDesc) },
            onClick = { navController.navigate("settings/music_flow") },
          ),
        )
      }
      if (
        contentText.lowercase().contains(searchLower) ||
          contentDesc.lowercase().contains(searchLower)
      ) {
        add(
          Material3SettingsItem(
            isHighlighted = (highlightKey == contentText),
            icon = painterResource(R.drawable.language),
            title = { Text(contentText) },
            description = { Text(contentDesc) },
            onClick = { navController.navigate("settings/content") },
          ),
        )
      }

      if (
        privacyText.lowercase().contains(searchLower) ||
          privacyDesc.lowercase().contains(searchLower)
      ) {
        add(
          Material3SettingsItem(
            isHighlighted = (highlightKey == privacyText),
            icon = painterResource(R.drawable.security),
            title = { Text(privacyText) },
            description = { Text(privacyDesc) },
            onClick = { navController.navigate("settings/privacy") },
          ),
        )
      }
      if (
        storageText.lowercase().contains(searchLower) ||
          storageDesc.lowercase().contains(searchLower)
      ) {
        add(
          Material3SettingsItem(
            isHighlighted = (highlightKey == storageText),
            icon = painterResource(R.drawable.storage),
            title = { Text(storageText) },
            description = { Text(storageDesc) },
            onClick = { navController.navigate("settings/storage") },
          ),
        )
      }

      if (
        backupText.lowercase().contains(searchLower) || backupDesc.lowercase().contains(searchLower)
      ) {
        add(
          Material3SettingsItem(
            isHighlighted = (highlightKey == backupText),
            icon = painterResource(R.drawable.restore),
            title = { Text(backupText) },
            description = { Text(backupDesc) },
            onClick = { navController.navigate("settings/backup_restore") },
          ),
        )
      }
      if (
        systemUpdateText.lowercase().contains(searchLower) ||
          systemUpdateDesc.lowercase().contains(searchLower)
      ) {
        add(
          Material3SettingsItem(
            isHighlighted = (highlightKey == systemUpdateText),
            icon =
              painterResource(
                if (isUpdateAvailable) R.drawable.ic_launcher_nobg else R.drawable.update,
              ),
            title = { Text(systemUpdateText) },
            description =
              if (isUpdateAvailable) {
                {
                  Text(
                    text = stringResource(R.string.update_available),
                    color = MaterialTheme.colorScheme.error,
                  )
                }
              } else {
                { Text(systemUpdateDesc) }
              },
            onClick = { navController.navigate("settings/update") },
          ),
        )
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if ("supported links".contains(searchLower)) {
          add(
            Material3SettingsItem(
              isHighlighted = (highlightKey == "supported links"),
              icon = painterResource(R.drawable.link),
              title = { Text("Supported Links") },
              description = { Text("App linking settings") },
              onClick = {
                try {
                  val intent =
                    Intent(
                      Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                      Uri.parse("package:${context.packageName}"),
                    )
                  intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  context.startActivity(intent)
                } catch (e: Exception) {
                  when (e) {
                    is ActivityNotFoundException,
                    is SecurityException -> {
                      Toast.makeText(context, "Cannot open settings", Toast.LENGTH_SHORT).show()
                    }
                    else -> {
                      Toast.makeText(context, "An error occurred", Toast.LENGTH_SHORT).show()
                    }
                  }
                }
              },
            ),
          )
        }
      }
      if (
        aboutText.lowercase().contains(searchLower) || aboutDesc.lowercase().contains(searchLower)
      ) {
        add(
          Material3SettingsItem(
            isHighlighted = (highlightKey == aboutText),
            icon = painterResource(R.drawable.info),
            title = { Text(aboutText) },
            description = { Text(aboutDesc) },
            onClick = { navController.navigate("settings/about") },
          ),
        )
      }
    }

    val finalItemsList =
      if (searchQuery.isNotEmpty()) {
        val subSettings = getAllSearchableSettings()

        val matchedSubSettings =
          subSettings
            .filter {
              it.title.lowercase().contains(searchLower) ||
                (it.description?.lowercase()?.contains(searchLower) == true)
            }
            .map { setting ->
              Material3SettingsItem(
                icon = painterResource(R.drawable.search),
                title = { Text(setting.title) },
                description = {
                  if (setting.description != null) {
                    Text("${setting.category} • ${setting.description}")
                  } else {
                    Text(setting.category)
                  }
                },
                onClick = {
                  val encodedTitle = Uri.encode(setting.title)
                  val finalRoute =
                    if (setting.route.contains("?")) "${setting.route}&highlightKey=$encodedTitle"
                    else "${setting.route}?highlightKey=$encodedTitle"
                  navController.navigate(finalRoute)
                },
              )
            }

        velmoraItems + itemsList + matchedSubSettings
      } else {
        velmoraItems + itemsList
      }

    if (searchQuery.isNotEmpty() && finalItemsList.isEmpty()) {
      Spacer(modifier = Modifier.height(32.dp))
      Text(
        text = "No settings found for \"$searchQuery\"",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      )
    } else if (searchQuery.isNotEmpty()) {
      Spacer(modifier = Modifier.height(16.dp))
      Material3SettingsGroup(scrollState = scrollState, items = finalItemsList)
    } else {
      Spacer(modifier = Modifier.height(16.dp))

      // With no search every item is there, in the order built above:
      // 0 Account (YouTube Music and friends), 1 Velmora Connect, 2 AI lyrics,
      // 3 Listening summary, 4 Wrapped, 5 Appearance, 6 Player, 7 Music Flow,
      // 8 Content, 9 Privacy, 10 Storage, 11 Backup, 12 Update, then Links
      // (Android 12+) and About.
      val musicIdx = setOf(0, 1, 2, 3, 4, 6, 7, 8, 9)
      val musicGroup = itemsList.filterIndexed { i, _ -> i in musicIdx }
      val appGroup = itemsList.filterIndexed { i, _ -> i !in musicIdx }

      Material3SettingsGroup(title = "Velmora", scrollState = scrollState, items = velmoraItems)
      Spacer(modifier = Modifier.height(16.dp))
      if (musicGroup.isNotEmpty()) {
        Material3SettingsGroup(title = "Music", scrollState = scrollState, items = musicGroup)
        Spacer(modifier = Modifier.height(16.dp))
      }
      if (appGroup.isNotEmpty()) {
        Material3SettingsGroup(title = "App", scrollState = scrollState, items = appGroup)
      }
    }

    Spacer(modifier = Modifier.height(50.dp))
    Spacer(
      Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom),
      ),
    )
  }

  TopAppBar(
    colors = glassTopBarColors(),
    modifier = if (glassOn()) Modifier else Modifier.glassBar(),
    title = {
      androidx.compose.animation.AnimatedVisibility(
        visible = scrollState.value > 100 && !glassOn(),
        enter = androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.fadeOut(),
      ) {
        Text(text = stringResource(R.string.settings), style = MaterialTheme.typography.titleLarge)
      }
    },
    navigationIcon = {
      IconButton(onClick = navController::navigateUp, onLongClick = navController::backToMain) {
        Icon(painterResource(R.drawable.arrow_back), contentDescription = null)
      }
    },
  )
}
