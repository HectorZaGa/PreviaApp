package com.previa.app

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.data.AppLocaleHelper
import com.previa.app.data.AppSettingsRepository
import com.previa.app.data.AppSettingsState
import com.previa.app.data.AppThemeMode
import com.previa.app.data.CustomDiceRule
import com.previa.app.data.DiceAppearanceRepository
import com.previa.app.data.DiceAppearanceState
import com.previa.app.data.DiceRuleProfile
import com.previa.app.data.DiceRulesRepository
import com.previa.app.data.DiceRulesState
import com.previa.app.data.DiceType
import com.previa.app.data.PreviaScreen
import com.previa.app.data.SharedRulesPayload
import com.previa.app.gl.BabylonDiceLoader
import com.previa.app.multiplayer.RoomKeepAliveService
import com.previa.app.multiplayer.RoomManager
import com.previa.app.ui.components.CustomGradientPickerBottomSheet
import com.previa.app.ui.components.PreviaHeader
import com.previa.app.ui.components.ThemeSelectorBottomSheet
import com.previa.app.ui.components.UpdateAvailableDialog
import com.previa.app.update.AppUpdateManager
import com.previa.app.update.AppUpdateStatus
import com.previa.app.ui.screens.DiceGameScreen
import com.previa.app.ui.screens.GuessWhoScreen
import com.previa.app.ui.screens.HomeMenuScreen
import com.previa.app.ui.screens.KingsCupScreen
import com.previa.app.ui.screens.MultiplayerLobbyScreen
import com.previa.app.ui.screens.NeverHaveIEverScreen
import com.previa.app.ui.screens.RulesManagementScreen
import com.previa.app.ui.screens.SettingsScreen
import com.previa.app.ui.screens.SpinBottleScreen
import com.previa.app.ui.screens.TruthOrDareScreen
import com.previa.app.ui.theme.PreviaAppTheme
import com.previa.app.ui.theme.PreviaTheme
import com.previa.app.ui.theme.expandGradientToStops
import com.previa.app.ui.theme.resolveActivePartyTheme
import com.previa.app.ui.theme.resolveCustomGradientColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var incomingDeepLink by mutableStateOf<SharedRulesPayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        AppLocaleHelper.captureSystemLocaleFromConfiguration(resources.configuration)
        super.onCreate(savedInstanceState)
        incomingDeepLink = DiceRulesRepository.decodeShareLink(intent?.data)

        val initialSettings = AppSettingsRepository.load(this)

        setContent {
            var settings by remember { mutableStateOf(initialSettings) }
            var isGameFullscreen by remember { mutableStateOf(false) }

            val baseContext = LocalContext.current
            val targetLocale = remember(settings.language) {
                AppLocaleHelper.resolveLocale(settings.language, baseContext)
            }
            val localizedContext = remember(baseContext, targetLocale) {
                val config = Configuration(baseContext.resources.configuration).apply {
                    setLocale(targetLocale)
                }
                baseContext.createConfigurationContext(config)
            }

            val darkTheme = when (settings.themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            SideEffect {
                val barStyle = if (darkTheme || isGameFullscreen) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalActivityResultRegistryOwner provides this@MainActivity,
                LocalOnBackPressedDispatcherOwner provides this@MainActivity
            ) {
                PreviaAppTheme(settings = settings) {
                    PreviaRootApp(
                        settings = settings,
                        isGameFullscreen = isGameFullscreen,
                        onGameFullscreenChanged = { isGameFullscreen = it },
                        pendingSharedPayload = incomingDeepLink,
                        onSharedPayloadConsumed = { incomingDeepLink = null },
                        onSettingsChanged = { updated ->
                            settings = updated
                            AppSettingsRepository.save(this@MainActivity, updated)
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        DiceRulesRepository.decodeShareLink(intent.data)?.let {
            incomingDeepLink = it
        }
    }
}

@Composable
private fun PreviaRootApp(
    settings: AppSettingsState,
    isGameFullscreen: Boolean,
    onGameFullscreenChanged: (Boolean) -> Unit,
    pendingSharedPayload: SharedRulesPayload?,
    onSharedPayloadConsumed: () -> Unit,
    onSettingsChanged: (AppSettingsState) -> Unit
) {
    val context = LocalContext.current
    val preset = resolveActivePartyTheme(settings)

    var currentScreen by remember { mutableStateOf(PreviaScreen.Menu) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showCustomBgPicker by remember { mutableStateOf(false) }
    var showSettingsScreen by remember { mutableStateOf(false) }
    var showRulesScreen by remember { mutableStateOf(false) }

    var diceType by remember { mutableStateOf(DiceRulesRepository.loadDiceType(context)) }
    var diceCount by remember { mutableIntStateOf(DiceRulesRepository.loadCount(context)) }
    var diceIs3dMode by remember { mutableStateOf(DiceRulesRepository.loadIs3dMode(context)) }
    var diceAppearance by remember { mutableStateOf(DiceAppearanceRepository.load(context)) }
    var rulesState by remember { mutableStateOf(DiceRulesRepository.loadRules(context)) }

    val roomState by RoomManager.state.collectAsState()
    val updateState by AppUpdateManager.state.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var wasRoomActive by remember { mutableStateOf(false) }
    var lastSyncedRoomScreen by remember { mutableStateOf<PreviaScreen?>(null) }
    var localReturnStack by remember { mutableStateOf<List<PreviaScreen>>(emptyList()) }

    val activeReturnTarget: PreviaScreen? = if (roomState.isActive) {
        roomState.returnTarget
    } else {
        localReturnStack.lastOrNull()
    }

    fun navigateToLinkedGame(origin: PreviaScreen, target: PreviaScreen) {
        onGameFullscreenChanged(false)
        if (roomState.isActive && roomState.isOwner) {
            lastSyncedRoomScreen = target
            RoomManager.launchLinkedGame(target)
            currentScreen = target
        } else if (!roomState.isActive) {
            if (origin != PreviaScreen.Menu && origin != PreviaScreen.MultiplayerLobby && origin != target) {
                if (localReturnStack.lastOrNull() != origin) {
                    localReturnStack = localReturnStack + origin
                }
            }
            currentScreen = target
        }
    }

    fun navigateBackFromGame() {
        onGameFullscreenChanged(false)
        if (roomState.isActive) {
            if (roomState.isOwner) {
                val target = roomState.returnTarget ?: PreviaScreen.MultiplayerLobby
                lastSyncedRoomScreen = target
                if (roomState.returnTarget != null) {
                    RoomManager.returnToPreviousGame()
                } else {
                    RoomManager.returnToLobby()
                }
                currentScreen = target
            } else {
                currentScreen = roomState.returnTarget ?: PreviaScreen.MultiplayerLobby
            }
        } else {
            val prev = localReturnStack.lastOrNull()
            if (prev != null) {
                localReturnStack = localReturnStack.dropLast(1)
                currentScreen = prev
            } else {
                currentScreen = PreviaScreen.Menu
            }
        }
    }

    // Sincronizar la pantalla activa solo cuando entra a la sala o cambia realmente el activeScreen remoto,
    // sin pisar la navegación local al pulsar "← Juegos".
    LaunchedEffect(roomState.isActive, roomState.activeScreen) {
        if (roomState.isActive) {
            if (!wasRoomActive || lastSyncedRoomScreen != roomState.activeScreen) {
                wasRoomActive = true
                lastSyncedRoomScreen = roomState.activeScreen
                onGameFullscreenChanged(false)
                currentScreen = roomState.activeScreen
            }
        } else {
            wasRoomActive = false
            lastSyncedRoomScreen = null
        }
    }

    // Mantener viva la sala multiplayer al minimizar la app (Foreground Service + WifiLock)
    LaunchedEffect(roomState.isActive, roomState.roomCode, roomState.isOwner) {
        if (roomState.isActive) {
            RoomKeepAliveService.start(context, roomState.roomCode, roomState.isOwner)
        } else {
            RoomKeepAliveService.stop(context)
        }
    }

    // Pre-calentar en segundo plano solo lo necesario para el dado activo (sin bloquear la primera tirada)
    LaunchedEffect(Unit) {
        withContext(Dispatchers.Default) {
            runCatching { BabylonDiceLoader.warmUp(context.applicationContext, diceType, diceAppearance) }
        }
    }

    // Comprobar actualizaciones automáticamente al iniciar la app (clon de Cardeck)
    LaunchedEffect(Unit) {
        AppUpdateManager.checkForUpdatesOnStartup(context, BuildConfig.BASE_VERSION_NAME)
    }

    fun persistRules(updated: DiceRulesState) {
        rulesState = updated
        DiceRulesRepository.saveRules(context, updated)
        if (roomState.isActive && roomState.isOwner) {
            RoomManager.updateDiceConfig(diceType, diceCount, updated)
        }
    }

    val isDark = PreviaTheme.colors.isDarkTheme
    val pureBlack = PreviaTheme.colors.isPureBlack
    val customStops = resolveCustomGradientColors(settings)

    val targetStops = when {
        pureBlack -> List(5) { Color.Black }
        !isDark -> listOf(Color(0xFFF1F5F9), Color(0xFFE9EEF5), Color(0xFFE2E8F0), Color(0xFFEEF2F6), Color(0xFFF8FAFC))
        settings.backgroundThemeId == AppSettingsRepository.CUSTOM_BG_THEME_ID -> expandGradientToStops(customStops, 5)
        else -> expandGradientToStops(listOf(preset.gradientStart, preset.gradientMid, preset.gradientEnd), 5)
    }

    val bgStop0 by animateColorAsState(targetStops[0], tween(500), label = "bg0")
    val bgStop1 by animateColorAsState(targetStops[1], tween(500), label = "bg1")
    val bgStop2 by animateColorAsState(targetStops[2], tween(500), label = "bg2")
    val bgStop3 by animateColorAsState(targetStops[3], tween(500), label = "bg3")
    val bgStop4 by animateColorAsState(targetStops[4], tween(500), label = "bg4")

    BackHandler(enabled = currentScreen != PreviaScreen.Menu && !showRulesScreen && !showSettingsScreen) {
        if (currentScreen == PreviaScreen.MultiplayerLobby) {
            currentScreen = PreviaScreen.Menu
        } else {
            navigateBackFromGame()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(bgStop0, bgStop1, bgStop2, bgStop3, bgStop4)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isGameFullscreen) Modifier else Modifier.navigationBarsPadding())
        ) {
            // En pantalla principal: Configuración; dentro de los juegos: solo icono de Fondo
            if (!isGameFullscreen) {
                PreviaHeader(
                    showSettingsButton = currentScreen == PreviaScreen.Menu,
                    onLogoClick = {
                        onGameFullscreenChanged(false)
                        currentScreen = PreviaScreen.Menu
                    },
                    onActionClick = {
                        if (currentScreen == PreviaScreen.Menu) {
                            showSettingsScreen = true
                        } else {
                            showThemeSheet = true
                        }
                    }
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = {
                        if (targetState == PreviaScreen.Menu) {
                            (fadeIn(tween(220)) + slideInHorizontally { -it / 6 }) togetherWith
                                (fadeOut(tween(180)) + slideOutHorizontally { it / 6 })
                        } else {
                            (fadeIn(tween(220)) + slideInHorizontally { it / 6 }) togetherWith
                                (fadeOut(tween(180)) + slideOutHorizontally { -it / 6 })
                        }
                    },
                    label = "screenTransition"
                ) { screen ->
                    if (screen == PreviaScreen.MultiplayerLobby) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            MultiplayerLobbyScreen(
                                roomState = roomState,
                                localDiceAppearance = diceAppearance,
                                currentDiceType = diceType,
                                diceCount = diceCount,
                                rulesState = rulesState,
                                onBack = { currentScreen = PreviaScreen.Menu },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else if (screen == PreviaScreen.GuessWho) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    horizontal = if (isGameFullscreen) 0.dp else 16.dp,
                                    vertical = if (isGameFullscreen) 0.dp else 14.dp
                                )
                        ) {
                            GuessWhoScreen(
                                onFullscreenChanged = onGameFullscreenChanged,
                                onBack = { navigateBackFromGame() },
                                backLabel = activeReturnTarget?.displayName,
                                returnTarget = activeReturnTarget,
                                onReturnToOriginGame = { navigateBackFromGame() },
                                onNavigateToGame = { target ->
                                    navigateToLinkedGame(PreviaScreen.GuessWho, target)
                                },
                                roomState = if (roomState.isActive) roomState else null,
                                roomPlayers = roomState.players.map { it.name },
                                isMultiplayer = roomState.isActive,
                                isRoomOwner = roomState.isOwner,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else if (screen == PreviaScreen.Dice) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            DiceGameScreen(
                                currentDiceType = diceType,
                                diceCount = diceCount,
                                is3dMode = diceIs3dMode,
                                appearance = diceAppearance,
                                rulesState = rulesState,
                                recentCustomColors = settings.recentCustomColors,
                                roomState = if (roomState.isActive) roomState else null,
                                onRoomRollRequested = { RoomManager.requestDiceRoll() },
                                onRoomStartTable = { RoomManager.startDiceTable() },
                                onNavigateToGame = { target ->
                                    navigateToLinkedGame(PreviaScreen.Dice, target)
                                },
                                onDiceTypeChanged = { newType ->
                                    diceType = newType
                                    DiceRulesRepository.saveDiceType(context, newType)
                                    // Fix no destructivo: conservar intacta la cara original de las reglas
                                    // al bajar de caras (ej. d6 -> d4) para que vuelvan a activarse al subir.
                                    if (roomState.isActive && roomState.isOwner) {
                                        RoomManager.updateDiceConfig(newType, diceCount, rulesState)
                                    }
                                },
                                onCountChanged = { newCount ->
                                    diceCount = newCount
                                    DiceRulesRepository.saveCount(context, newCount)
                                    if (roomState.isActive && roomState.isOwner) {
                                        RoomManager.updateDiceConfig(diceType, newCount, rulesState)
                                    }
                                },
                                onIs3dModeChanged = { is3d ->
                                    diceIs3dMode = is3d
                                    DiceRulesRepository.saveIs3dMode(context, is3d)
                                },
                                onAppearanceChanged = { updatedAppearance ->
                                    diceAppearance = updatedAppearance
                                    DiceAppearanceRepository.save(context, updatedAppearance)
                                    if (roomState.isActive) {
                                        RoomManager.updateMyDiceAppearance(updatedAppearance)
                                    }
                                },
                                onRoomPlayerAppearanceChanged = { targetPlayerId, updatedAppearance ->
                                    if (roomState.isActive) {
                                        RoomManager.updateMyDiceAppearance(updatedAppearance, targetPlayerId = targetPlayerId)
                                    }
                                },
                                onRecentColorAdded = { hex ->
                                    onSettingsChanged(
                                        settings.copy(
                                            recentCustomColors = AppSettingsRepository.addRecentColor(
                                                settings.recentCustomColors,
                                                hex
                                            )
                                        )
                                    )
                                },
                                onRandomSingleRuleChanged = { randomSingle ->
                                    persistRules(rulesState.copy(randomSingleRule = randomSingle))
                                },
                                onOpenRulesScreen = { showRulesScreen = true },
                                onBack = { navigateBackFromGame() },
                                backLabel = activeReturnTarget?.displayName,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.footer_responsible),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = 0.sp,
                                    fontSize = 11.sp
                                ),
                                color = PreviaTheme.colors.textMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        val scrollState = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .padding(horizontal = 16.dp, vertical = 16.dp)
                        ) {
                            when (screen) {
                                PreviaScreen.Menu -> HomeMenuScreen(
                                    onOpenGame = {
                                        localReturnStack = emptyList()
                                        currentScreen = it
                                    },
                                    roomState = roomState
                                )
                                PreviaScreen.NeverHaveIEver -> NeverHaveIEverScreen(
                                    onBack = { navigateBackFromGame() },
                                    backLabel = activeReturnTarget?.displayName
                                )
                                PreviaScreen.TruthOrDare -> TruthOrDareScreen(
                                    onBack = { navigateBackFromGame() },
                                    backLabel = activeReturnTarget?.displayName
                                )
                                PreviaScreen.SpinBottle -> SpinBottleScreen(
                                    onBack = { navigateBackFromGame() },
                                    backLabel = activeReturnTarget?.displayName
                                )
                                PreviaScreen.KingsCup -> KingsCupScreen(
                                    onBack = { navigateBackFromGame() },
                                    backLabel = activeReturnTarget?.displayName
                                )
                                PreviaScreen.MultiplayerLobby, PreviaScreen.Dice, PreviaScreen.GuessWho -> Unit
                            }

                            Spacer(Modifier.height(22.dp))
                            Text(
                                text = stringResource(R.string.footer_responsible),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = 0.sp,
                                    fontSize = 11.sp
                                ),
                                color = PreviaTheme.colors.textMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Pantalla lateral de Configuración
        AnimatedVisibility(
            visible = showSettingsScreen,
            enter = slideInHorizontally(animationSpec = tween(260)) { it } + fadeIn(tween(180)),
            exit = slideOutHorizontally(animationSpec = tween(220)) { it } + fadeOut(tween(150))
        ) {
            SettingsScreen(
                settings = settings,
                updateState = updateState,
                onSettingsChanged = onSettingsChanged,
                onCheckUpdatesClick = {
                    scope.launch {
                        val res = AppUpdateManager.checkForUpdates(
                            context = context,
                            currentVersion = BuildConfig.BASE_VERSION_NAME,
                            openModalIfFound = true
                        )
                        when (res) {
                            is AppUpdateStatus.UpToDate ->
                                snackbarHostState.showSnackbar("Ya tienes la última versión (v${res.checkedVersion})")
                            is AppUpdateStatus.NoReleasesYet ->
                                snackbarHostState.showSnackbar("Aún no hay releases publicados en GitHub")
                            is AppUpdateStatus.Error ->
                                snackbarHostState.showSnackbar("Error al buscar actualizaciones: ${res.message}")
                            else -> Unit
                        }
                    }
                },
                onOpenUpdateModalClick = {
                    AppUpdateManager.openUpdateModal()
                },
                onBack = { showSettingsScreen = false }
            )
        }

        // Pantalla lateral de Reglas por Cara
        AnimatedVisibility(
            visible = showRulesScreen,
            enter = slideInHorizontally(animationSpec = tween(260)) { it } + fadeIn(tween(180)),
            exit = slideOutHorizontally(animationSpec = tween(220)) { it } + fadeOut(tween(150))
        ) {
            RulesManagementScreen(
                themePreset = preset,
                currentSides = diceType.sides,
                rulesState = rulesState,
                recentCustomColors = settings.recentCustomColors,
                onRecentColorAdded = { hex ->
                    onSettingsChanged(
                        settings.copy(
                            recentCustomColors = AppSettingsRepository.addRecentColor(
                                settings.recentCustomColors,
                                hex
                            )
                        )
                    )
                },
                onToggleEnabled = { enabled ->
                    persistRules(rulesState.copy(enabled = enabled))
                },
                onSelectProfile = { profileId ->
                    persistRules(rulesState.copy(activeProfileId = profileId))
                },
                onCreateProfile = { name ->
                    val newProfile = DiceRuleProfile(
                        id = System.currentTimeMillis(),
                        name = name,
                        rules = emptyList()
                    )
                    persistRules(
                        rulesState.copy(
                            activeProfileId = newProfile.id,
                            profiles = rulesState.profiles + newProfile
                        )
                    )
                },
                onRenameProfile = { id, newName ->
                    persistRules(
                        rulesState.copy(
                            profiles = rulesState.profiles.map {
                                if (it.id == id) it.copy(name = newName) else it
                            }
                        )
                    )
                },
                onDuplicateProfile = { id ->
                    val source = rulesState.profiles.firstOrNull { it.id == id }
                    if (source != null) {
                        val now = System.currentTimeMillis()
                        val copiedRules = source.rules.mapIndexed { idx, r ->
                            r.copy(id = now + idx + 1)
                        }
                        val copyProfile = DiceRuleProfile(
                            id = now,
                            name = "${source.name} (copia)",
                            rules = copiedRules
                        )
                        persistRules(
                            rulesState.copy(
                                activeProfileId = copyProfile.id,
                                profiles = rulesState.profiles + copyProfile
                            )
                        )
                    }
                },
                onDeleteProfile = { id ->
                    if (rulesState.profiles.size > 1) {
                        val remaining = rulesState.profiles.filterNot { it.id == id }
                        val nextActive = if (rulesState.activeProfileId == id) {
                            remaining.first().id
                        } else {
                            rulesState.activeProfileId
                        }
                        persistRules(
                            rulesState.copy(
                                activeProfileId = nextActive,
                                profiles = remaining
                            )
                        )
                    }
                },
                onAddRule = {
                    val idx = rulesState.rules.size
                    val colorHex = DiceRulesRepository.colorToHex(
                        DiceRulesRepository.RULE_COLORS[idx % DiceRulesRepository.RULE_COLORS.size].color
                    )
                    val iconId = DiceRulesRepository.RULE_ICONS[idx % DiceRulesRepository.RULE_ICONS.size].id
                    val nextId = maxOf(
                        System.currentTimeMillis(),
                        (rulesState.rules.maxOfOrNull { it.id } ?: 0L) + 1L
                    )
                    val created = CustomDiceRule(
                        id = nextId,
                        face = 1,
                        title = "",
                        description = "",
                        colorHex = colorHex,
                        iconId = iconId
                    )
                    persistRules(rulesState.updateActiveRules(rulesState.rules + created))
                    created
                },
                onDuplicateRule = { source ->
                    val nextId = maxOf(
                        System.currentTimeMillis(),
                        (rulesState.rules.maxOfOrNull { it.id } ?: 0L) + 1L
                    )
                    val copy = source.copy(id = nextId)
                    persistRules(rulesState.updateActiveRules(rulesState.rules + copy))
                    copy
                },
                onUpdateRule = { updated ->
                    persistRules(
                        rulesState.updateActiveRules(
                            rulesState.rules.map { if (it.id == updated.id) updated else it }
                        )
                    )
                },
                onDeleteRule = { id ->
                    persistRules(rulesState.updateActiveRules(rulesState.rules.filterNot { it.id == id }))
                },
                onClearAll = {
                    persistRules(rulesState.updateActiveRules(emptyList()))
                },
                onImportSharedProfile = { payload ->
                    val importedProfile = DiceRuleProfile(
                        id = System.currentTimeMillis(),
                        name = payload.profileName,
                        rules = payload.rules
                    )
                    diceType = DiceType.fromSides(payload.sides)
                    DiceRulesRepository.saveDiceType(context, diceType)
                    persistRules(
                        rulesState.copy(
                            enabled = true,
                            activeProfileId = importedProfile.id,
                            profiles = rulesState.profiles + importedProfile
                        )
                    )
                },
                onBack = { showRulesScreen = false }
            )
        }

        pendingSharedPayload?.let { payload ->
            AlertDialog(
                onDismissRequest = onSharedPayloadConsumed,
                containerColor = PreviaTheme.colors.sheetBackground,
                titleContentColor = PreviaTheme.colors.textPrimary,
                textContentColor = PreviaTheme.colors.textSecondary,
                title = { Text("Importar perfil de reglas") },
                text = {
                    Text(
                        "¿Quieres importar el perfil \"${payload.profileName}\" (${payload.rules.size} reglas, dado d${payload.sides})?"
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val importedProfile = DiceRuleProfile(
                                id = System.currentTimeMillis(),
                                name = payload.profileName,
                                rules = payload.rules
                            )
                            diceType = DiceType.fromSides(payload.sides)
                            DiceRulesRepository.saveDiceType(context, diceType)
                            persistRules(
                                rulesState.copy(
                                    enabled = true,
                                    activeProfileId = importedProfile.id,
                                    profiles = rulesState.profiles + importedProfile
                                )
                            )
                            currentScreen = PreviaScreen.Dice
                            showRulesScreen = true
                            onSharedPayloadConsumed()
                        }
                    ) {
                        Text("Importar", color = PreviaTheme.colors.accentContent, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onSharedPayloadConsumed) {
                        Text("Cancelar", color = PreviaTheme.colors.textMuted)
                    }
                }
            )
        }

        if (showThemeSheet) {
            ThemeSelectorBottomSheet(
                currentThemeId = settings.backgroundThemeId,
                customGradientColors = customStops,
                onSelectTheme = { selected ->
                    onSettingsChanged(settings.copy(backgroundThemeId = selected.id))
                    showThemeSheet = false
                },
                onSelectCustomTheme = {
                    onSettingsChanged(settings.copy(backgroundThemeId = AppSettingsRepository.CUSTOM_BG_THEME_ID))
                    showThemeSheet = false
                    showCustomBgPicker = true
                },
                onDismiss = { showThemeSheet = false }
            )
        }

        if (showCustomBgPicker) {
            CustomGradientPickerBottomSheet(
                initialGradientColors = settings.customBackgroundColors,
                onGradientSelected = { chosen ->
                    onSettingsChanged(
                        settings.copy(
                            backgroundThemeId = AppSettingsRepository.CUSTOM_BG_THEME_ID,
                            customBackgroundColors = chosen
                        )
                    )
                    showCustomBgPicker = false
                },
                onDismiss = { showCustomBgPicker = false }
            )
        }

        if (updateState.showModal && updateState.hasUpdateAvailable) {
            UpdateAvailableDialog(
                updateState = updateState,
                onStartUpdate = { release ->
                    scope.launch { AppUpdateManager.downloadAndInstall(context, release) }
                },
                onInstallReadyApk = {
                    val ready = updateState.status as? AppUpdateStatus.ReadyToInstall
                    if (ready != null) {
                        AppUpdateManager.launchApkInstaller(context, ready.apkFile)
                    }
                },
                onOpenInstallPermission = {
                    AppUpdateManager.clearInstallPermissionPrompt()
                    AppUpdateManager.openInstallUnknownAppsSettings(context)
                },
                onRemindLater = { AppUpdateManager.dismissModalRemindLater() }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        )
    }
}
