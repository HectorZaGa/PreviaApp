package com.previa.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.audio.DiceSoundPlayer
import com.previa.app.data.CustomDiceRule
import com.previa.app.data.DiceAppearanceRepository
import com.previa.app.data.DiceAppearanceState
import com.previa.app.data.DiceRulesRepository
import com.previa.app.data.DiceRulesState
import com.previa.app.data.DiceType
import com.previa.app.data.PreviaScreen
import com.previa.app.gl.Dice3DStage
import com.previa.app.multiplayer.RoomState
import com.previa.app.ui.components.DiceAppearanceBottomSheet
import com.previa.app.ui.components.DiceSettingsBottomSheet
import com.previa.app.ui.components.PolyhedralDieView
import com.previa.app.ui.components.PreviaGameTopBar
import com.previa.app.ui.components.PreviaGlassCard
import com.previa.app.ui.components.PreviaGlassChipButton
import com.previa.app.ui.components.PreviaPrimaryButton
import com.previa.app.ui.theme.PreviaColors
import com.previa.app.ui.theme.PreviaTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun DiceGameScreen(
    currentDiceType: DiceType,
    diceCount: Int,
    is3dMode: Boolean,
    appearance: DiceAppearanceState,
    rulesState: DiceRulesState,
    recentCustomColors: List<String>,
    roomState: RoomState? = null,
    onRoomRollRequested: () -> Unit = {},
    onRoomStartTable: () -> Unit = {},
    onNavigateToGame: (PreviaScreen) -> Unit = {},
    onDiceTypeChanged: (DiceType) -> Unit,
    onCountChanged: (Int) -> Unit,
    onIs3dModeChanged: (Boolean) -> Unit,
    onAppearanceChanged: (DiceAppearanceState) -> Unit,
    onRoomPlayerAppearanceChanged: (String, DiceAppearanceState) -> Unit = { _, _ -> },
    onRecentColorAdded: (String) -> Unit,
    onRandomSingleRuleChanged: (Boolean) -> Unit,
    onOpenRulesScreen: () -> Unit,
    onBack: () -> Unit,
    backLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val isMultiplayer = roomState?.isActive == true
    val isRoomOwner = roomState?.isOwner == true
    val activeDiceType = if (isMultiplayer) roomState!!.diceState.diceType else currentDiceType
    val activeDiceCount = if (isMultiplayer) roomState!!.diceState.diceCount else diceCount
    val activeRulesState = if (isMultiplayer) roomState!!.diceState.rulesState else rulesState
    val currentTurnPlayer = if (isMultiplayer) roomState!!.currentTurnPlayer else null
    val isMyTurn = !isMultiplayer || (roomState?.isLocalPlayersTurn == true)

    val displayedAppearance = if (isMultiplayer) {
        val d = roomState!!.diceState
        if (d.lastRollId > 0 && d.lastRollerAppearance != null) {
            d.lastRollerAppearance
        } else {
            currentTurnPlayer?.diceAppearance ?: appearance
        }
    } else {
        appearance
    }

    val currentSides = activeDiceType.sides
    val effectiveCount = if (activeDiceType.isPercentilePair) 2 else activeDiceCount

    var soundEnabled by remember { mutableStateOf(DiceRulesRepository.loadSoundEnabled(context)) }

    // Para tipos normales: valores 1..sides; para d100: indices 0..9 (decenas y unidades)
    var values by remember {
        mutableStateOf(
            if (activeDiceType.isPercentilePair) listOf(0, 0, 0)
            else List(3) { currentSides }
        )
    }
    var isRolling by remember { mutableStateOf(false) }
    var hasRolled by remember { mutableStateOf(false) }
    var rollTrigger by remember { mutableIntStateOf(0) }
    var matchedRules by remember { mutableStateOf<List<CustomDiceRule>>(emptyList()) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var selectedAppearancePlayerId by remember(roomState?.localPlayerId) {
        mutableStateOf(roomState?.localPlayerId)
    }
    var pendingRedirectGame by remember { mutableStateOf<PreviaScreen?>(null) }
    var lastHandledRemoteRollId by remember { mutableIntStateOf(roomState?.diceState?.lastRollId ?: 0) }

    LaunchedEffect(activeDiceType, activeDiceCount) {
        values = if (activeDiceType.isPercentilePair) listOf(0, 0, 0) else List(3) { currentSides }
        hasRolled = false
        matchedRules = emptyList()
    }

    val rotation2dAnim = remember { Animatable(0f) }
    val scale2dAnim = remember { Animatable(1f) }

    // Sincronización de tiradas multiplayer: todos los dispositivos animan los dados del jugador que lanzó
    LaunchedEffect(isMultiplayer, roomState?.diceState?.lastRollId) {
        if (!isMultiplayer) return@LaunchedEffect
        val d = roomState!!.diceState
        if (d.lastRollId <= 0 || d.lastRollId == lastHandledRemoteRollId) return@LaunchedEffect
        lastHandledRemoteRollId = d.lastRollId

        val finalValues = d.lastValues
        isRolling = true
        hasRolled = false
        matchedRules = emptyList()
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)

        if (is3dMode) {
            values = finalValues
            rollTrigger += 1
            repeat(8) {
                if (soundEnabled) DiceSoundPlayer.playTick()
                delay(90)
            }
            delay(120)
        } else {
            launch {
                rotation2dAnim.snapTo(0f)
                rotation2dAnim.animateTo(
                    targetValue = 360f,
                    animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing)
                )
                rotation2dAnim.snapTo(0f)
            }
            launch {
                scale2dAnim.animateTo(1.13f, tween(180))
                scale2dAnim.animateTo(0.95f, tween(160))
                scale2dAnim.animateTo(1f, tween(180))
            }
            repeat(7) {
                values = if (activeDiceType.isPercentilePair) {
                    listOf(Random.nextInt(0, 10), Random.nextInt(0, 10), 0)
                } else {
                    List(3) { Random.nextInt(1, currentSides + 1) }
                }
                if (soundEnabled) DiceSoundPlayer.playTick()
                delay(65)
            }
            values = finalValues
        }

        val finalEval = if (activeDiceType.isPercentilePair) {
            val t = finalValues[0].coerceIn(0, 9)
            val u = finalValues[1].coerceIn(0, 9)
            listOf(if (t == 0 && u == 0) 100 else t * 10 + u)
        } else {
            finalValues.take(effectiveCount)
        }
        val finalTotal = finalEval.sum()
        val isCrit = if (activeDiceType.isPercentilePair) finalTotal == 100
        else finalTotal == currentSides * effectiveCount
        val isFumble = if (activeDiceType.isPercentilePair) finalTotal == 1
        else finalTotal == effectiveCount

        matchedRules = d.lastMatchedRules
        hasRolled = true
        isRolling = false

        val linkedTarget = if (activeRulesState.enabled) {
            d.lastMatchedRules.firstNotNullOfOrNull { PreviaScreen.fromNameOrNull(it.linkedGame) }
        } else null
        if (linkedTarget != null && (!isMultiplayer || isRoomOwner)) {
            pendingRedirectGame = linkedTarget
        }

        if (soundEnabled) {
            DiceSoundPlayer.playResultChime(isCrit = isCrit, isFumble = isFumble)
        }
        haptics.performHapticFeedback(
            if (isCrit || isFumble) HapticFeedbackType.LongPress
            else HapticFeedbackType.TextHandleMove
        )
    }

    val activeValues = values.take(effectiveCount)
    val percentileTotal = if (activeDiceType.isPercentilePair) {
        val tens = activeValues[0].coerceIn(0, 9)
        val units = activeValues[1].coerceIn(0, 9)
        if (tens == 0 && units == 0) 100 else tens * 10 + units
    } else {
        0
    }
    val evalFaces = if (activeDiceType.isPercentilePair) listOf(percentileTotal) else activeValues
    val total = if (activeDiceType.isPercentilePair) percentileTotal else activeValues.sum()
    val allSame = hasRolled && !isRolling && !activeDiceType.isPercentilePair &&
        effectiveCount > 1 && activeValues.all { it == activeValues.first() }

    fun evaluateMatchedRules(facesForRules: List<Int>): List<CustomDiceRule> {
        val uniqueFaces = facesForRules.toSet()
        return if (activeRulesState.randomSingleRule) {
            uniqueFaces.sorted().mapNotNull { face ->
                val candidates = activeRulesState.rules.filter { it.face == face }
                if (candidates.isEmpty()) null else candidates[Random.nextInt(candidates.size)]
            }
        } else {
            activeRulesState.rules.filter { it.face in uniqueFaces }
        }
    }

    fun rollDice() {
        if (isRolling) return
        if (isMultiplayer) {
            if (!isMyTurn) return
            onRoomRollRequested()
            return
        }
        isRolling = true
        hasRolled = false
        matchedRules = emptyList()
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)

        val finalValues = if (activeDiceType.isPercentilePair) {
            listOf(Random.nextInt(0, 10), Random.nextInt(0, 10), 0)
        } else {
            List(3) { Random.nextInt(1, currentSides + 1) }
        }

        scope.launch {
            if (is3dMode) {
                values = finalValues
                rollTrigger += 1

                repeat(8) {
                    if (soundEnabled) DiceSoundPlayer.playTick()
                    delay(90)
                }
                delay(120)
            } else {
                launch {
                    rotation2dAnim.snapTo(0f)
                    rotation2dAnim.animateTo(
                        targetValue = 360f,
                        animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing)
                    )
                    rotation2dAnim.snapTo(0f)
                }
                launch {
                    scale2dAnim.animateTo(1.13f, tween(180))
                    scale2dAnim.animateTo(0.95f, tween(160))
                    scale2dAnim.animateTo(1f, tween(180))
                }

                repeat(7) {
                    values = if (activeDiceType.isPercentilePair) {
                        listOf(Random.nextInt(0, 10), Random.nextInt(0, 10), 0)
                    } else {
                        List(3) { Random.nextInt(1, currentSides + 1) }
                    }
                    if (soundEnabled) DiceSoundPlayer.playTick()
                    delay(65)
                }
                values = finalValues
            }

            val finalEval = if (activeDiceType.isPercentilePair) {
                val t = finalValues[0].coerceIn(0, 9)
                val u = finalValues[1].coerceIn(0, 9)
                listOf(if (t == 0 && u == 0) 100 else t * 10 + u)
            } else {
                finalValues.take(effectiveCount)
            }
            val finalTotal = finalEval.sum()
            val isCrit = if (activeDiceType.isPercentilePair) finalTotal == 100
            else finalTotal == currentSides * effectiveCount
            val isFumble = if (activeDiceType.isPercentilePair) finalTotal == 1
            else finalTotal == effectiveCount

            matchedRules = evaluateMatchedRules(finalEval)
            hasRolled = true
            isRolling = false

            if (activeRulesState.enabled) {
                val linkedTarget = matchedRules.firstNotNullOfOrNull {
                    PreviaScreen.fromNameOrNull(it.linkedGame)
                }
                if (linkedTarget != null) {
                    pendingRedirectGame = linkedTarget
                }
            }

            if (soundEnabled) {
                DiceSoundPlayer.playResultChime(isCrit = isCrit, isFumble = isFumble)
            }
            haptics.performHapticFeedback(
                if (isCrit || isFumble) HapticFeedbackType.LongPress
                else HapticFeedbackType.TextHandleMove
            )
        }
    }

    val dieSize = when (effectiveCount) {
        1 -> 150.dp
        2 -> 118.dp
        else -> 92.dp
    }

    val targetFaceValues3D = when {
        activeDiceType == DiceType.D100 -> listOf(
            activeValues[0].coerceIn(0, 9) * 10,
            activeValues[1].coerceIn(0, 9)
        )
        activeDiceType == DiceType.D10 -> activeValues.map { v -> if (v == 10) 0 else v }
        else -> activeValues
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PreviaGameTopBar(onBack = onBack, backLabel = backLabel) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PreviaGlassChipButton(
                    onClick = {
                        soundEnabled = !soundEnabled
                        DiceRulesRepository.saveSoundEnabled(context, soundEnabled)
                    }
                ) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp
                        else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = if (soundEnabled) "Silenciar" else "Activar sonido",
                        tint = if (soundEnabled) {
                            if (PreviaTheme.colors.isDarkTheme) Color(0xFF67E8F9) else Color(0xFF0284C7)
                        } else PreviaTheme.colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (!isMultiplayer || isRoomOwner) {
                    PreviaGlassChipButton(onClick = onOpenRulesScreen) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = "Reglas",
                            tint = if (PreviaTheme.colors.isDarkTheme) Color(0xFFFCD34D) else Color(0xFFD97706),
                            modifier = Modifier.size(18.dp)
                        )
                        if (activeRulesState.enabled) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(PreviaColors.Amber)
                            )
                        }
                    }
                }

                PreviaGlassChipButton(onClick = { showAppearanceSheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Casino,
                        contentDescription = "Apariencia del dado",
                        tint = PreviaTheme.colors.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (!isMultiplayer || isRoomOwner) {
                    PreviaGlassChipButton(onClick = { showSettingsSheet = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Configurar dados",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (isMultiplayer && roomState!!.diceState.showRosterFirst) {
            // En sala multiplayer, en Dados sale primero la lista de jugadores en orden de turno
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PreviaGlassCard(
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    tint = PreviaTheme.colors.accentContent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Orden de Jugadores",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = PreviaTheme.colors.textPrimary
                                )
                            }
                            Text(
                                text = "Sala ${roomState.roomCode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PreviaTheme.colors.accentContent
                            )
                        }
                        Text(
                            text = if (isRoomOwner) {
                                "Cada jugador puede tocar el icono del dado arriba para personalizar su propio estilo. Tú controlas el tipo de dado y las reglas."
                            } else {
                                "Puedes personalizar el estilo de tu propio dado arriba. El anfitrión controla el tipo de dado, reglas e inicio."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = PreviaTheme.colors.textSecondary
                        )

                        roomState.players.forEachIndexed { idx, player ->
                            val isMe = player.id == roomState.localPlayerId
                            val isOnThisDevice = player.deviceId == roomState.localPlayerId
                            val dieColor = DiceRulesRepository.parseColor(player.diceAppearance.bodyColorHex)
                            val isLightDie = dieColor.luminance() > 0.45f
                            val badgeTextColor = if (isLightDie) Color(0xFF141418) else Color.White
                            val badgeBorderColor = if (isLightDie) Color.Black.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.22f)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isOnThisDevice) PreviaTheme.colors.accentSoft else PreviaTheme.colors.buttonSurface)
                                    .border(
                                        1.dp,
                                        if (isOnThisDevice) PreviaTheme.colors.accent.copy(alpha = 0.5f) else PreviaTheme.colors.cardBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(dieColor)
                                        .border(1.dp, badgeBorderColor, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = badgeTextColor
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = player.name + when {
                                        isMe -> " (Tú)"
                                        isOnThisDevice -> " (Aquí)"
                                        else -> ""
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = PreviaTheme.colors.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (player.isOwner) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = "Anfitrión",
                                        tint = PreviaColors.Amber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(PreviaTheme.colors.buttonSurface)
                        .border(1.dp, PreviaTheme.colors.cardBorder, RoundedCornerShape(16.dp))
                        .clickable { showAppearanceSheet = true }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Casino,
                            contentDescription = null,
                            tint = PreviaTheme.colors.accentContent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (roomState.localPlayers.size > 1) "PERSONALIZAR DADOS (${roomState.localPlayers.size})" else "PERSONALIZAR MI DADO",
                            style = MaterialTheme.typography.labelLarge,
                            color = PreviaTheme.colors.textPrimary
                        )
                    }
                }
            }

            if (isRoomOwner) {
                PreviaPrimaryButton(
                    text = "COMENZAR A LANZAR",
                    icon = Icons.Rounded.PlayArrow,
                    gradientColors = listOf(PreviaTheme.colors.accent, PreviaColors.Purple, PreviaColors.Indigo),
                    onClick = onRoomStartTable
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(PreviaTheme.colors.cardSurface)
                        .border(1.dp, PreviaTheme.colors.cardBorder, RoundedCornerShape(16.dp))
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Esperando a que el anfitrión inicie la mesa...",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = PreviaTheme.colors.textSecondary
                    )
                }
            }
        } else {
            if (isMultiplayer) {
                val room = roomState!!
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    room.players.forEachIndexed { idx, p ->
                        val isTurn = p.id == currentTurnPlayer?.id
                        val isMe = p.id == room.localPlayerId
                        val dieDot = DiceRulesRepository.parseColor(p.diceAppearance.bodyColorHex)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isTurn) PreviaTheme.colors.accent
                                    else PreviaTheme.colors.cardSurface
                                )
                                .border(
                                    1.dp,
                                    if (isTurn) PreviaTheme.colors.accent else PreviaTheme.colors.cardBorder,
                                    RoundedCornerShape(50)
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(dieDot)
                                    .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                            )
                            Text(
                                text = "${idx + 1}. ${p.name}${if (isMe) " (Tú)" else ""}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 0.sp,
                                    fontWeight = if (isTurn) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isTurn) PreviaTheme.colors.onAccent else PreviaTheme.colors.textPrimary
                            )
                        }
                    }
                }
            }

            // Contenedor de dado ("mesa") sin padding interno para que el canvas 3D llene todo el marco redondeado
            PreviaGlassCard(
                shape = RoundedCornerShape(28.dp),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = 0.85f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (is3dMode) {
                        Dice3DStage(
                            diceType = activeDiceType,
                            diceCount = effectiveCount,
                            appearance = displayedAppearance,
                            targetValues = targetFaceValues3D,
                            rollTrigger = rollTrigger,
                            onDieTap = { if (isMyTurn) rollDice() },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(
                                space = if (effectiveCount == 3) 10.dp else 22.dp,
                                alignment = Alignment.CenterHorizontally
                            ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (i in 0 until effectiveCount) {
                                val direction = if (i % 2 == 0) 1f else -1f
                                val resolvedAppearance = DiceAppearanceRepository.resolveFor(
                                    state = displayedAppearance,
                                    diceType = activeDiceType,
                                    dieIndex = i
                                )
                                if (activeDiceType.isPercentilePair) {
                                    val displayStr = if (i == 0) {
                                        if (activeValues[0] == 0) "00" else "${activeValues[0] * 10}"
                                    } else {
                                        activeValues[1].toString()
                                    }
                                    PolyhedralDieView(
                                        value = activeValues[i],
                                        sides = 10,
                                        size = dieSize,
                                        rotationZ = rotation2dAnim.value * direction,
                                        scale = scale2dAnim.value,
                                        customDisplayText = displayStr,
                                        customLabelText = if (i == 0) "d100 (×10)" else "d100 (×1)",
                                        appearance = resolvedAppearance,
                                        onClick = { if (isMyTurn) rollDice() }
                                    )
                                } else {
                                    PolyhedralDieView(
                                        value = activeValues[i],
                                        sides = currentSides,
                                        size = dieSize,
                                        rotationZ = rotation2dAnim.value * direction,
                                        scale = scale2dAnim.value,
                                        usePipsForD6 = activeDiceType.isPips,
                                        appearance = resolvedAppearance,
                                        onClick = { if (isMyTurn) rollDice() }
                                    )
                                }
                            }
                        }
                    }

                    if (effectiveCount > 1 && hasRolled && !isRolling) {
                        val badgeText = if (activeDiceType.isPercentilePair) {
                            val tensStr = if (activeValues[0] == 0) "00" else "${activeValues[0] * 10}"
                            "d100: $percentileTotal ($tensStr + ${activeValues[1]})"
                        } else {
                            "Suma: $total (${activeValues.joinToString(" + ")})"
                        }
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.sp,
                                fontSize = 12.sp
                            ),
                            color = if (PreviaTheme.colors.isDarkTheme) Color(0xFF67E8F9) else Color(0xFF0369A1),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 16.dp)
                                .clip(RoundedCornerShape(50))
                                .background(PreviaColors.Cyan.copy(alpha = if (PreviaTheme.colors.isDarkTheme) 0.16f else 0.14f))
                                .border(1.dp, PreviaColors.Cyan.copy(alpha = if (PreviaTheme.colors.isDarkTheme) 0.32f else 0.42f), RoundedCornerShape(50))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }

                    val lastRollerLabel = if (isMultiplayer && !roomState!!.diceState.lastRollerName.isNullOrBlank()) {
                        " (${roomState.diceState.lastRollerName})"
                    } else ""
                    val footerText = when {
                        isRolling -> if (isMultiplayer && !roomState!!.diceState.lastRollerName.isNullOrBlank()) {
                            "Lanzando dado de ${roomState.diceState.lastRollerName}..."
                        } else "Lanzando..."
                        allSame -> "✨ ¡${if (effectiveCount == 2) "Dobles" else "Triples"} de ${activeValues.first()}!$lastRollerLabel"
                        hasRolled && activeDiceType.isPercentilePair -> "Resultado$lastRollerLabel: $percentileTotal"
                        hasRolled -> "Resultado$lastRollerLabel: ${activeValues.joinToString(" · ")}"
                        isMultiplayer && !isMyTurn -> "Esperando tirada de ${currentTurnPlayer?.name ?: "..."}..."
                        else -> "Toca los dados o pulsa el botón inferior"
                    }
                    Text(
                        text = footerText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (allSame) FontWeight.Bold else FontWeight.Normal,
                            letterSpacing = 0.sp,
                            fontSize = 12.sp
                        ),
                        color = if (allSame) {
                            if (PreviaTheme.colors.isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309)
                        } else PreviaTheme.colors.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = activeRulesState.enabled && !isRolling && hasRolled,
                enter = expandVertically(tween(260)) + fadeIn(tween(220)) + scaleIn(
                    initialScale = 0.94f,
                    animationSpec = tween(260)
                ),
                exit = shrinkVertically(tween(220)) + fadeOut(tween(180))
            ) {
                DiceRulesResultSection(
                    activeResults = evalFaces,
                    matchedRules = matchedRules,
                    canEditRules = !isMultiplayer || isRoomOwner,
                    canRedirectGame = !isMultiplayer || isRoomOwner,
                    onOpenRules = onOpenRulesScreen,
                    onAskRedirectGame = { target -> pendingRedirectGame = target }
                )
            }

            val buttonLabel = when {
                isRolling -> "LANZANDO..."
                isMultiplayer && !isMyTurn -> "TURNO DE ${(currentTurnPlayer?.name ?: "...").uppercase()}"
                isMultiplayer && roomState!!.localPlayers.size > 1 && currentTurnPlayer != null ->
                    "LANZAR (${currentTurnPlayer.name.uppercase()})"
                else -> "LANZAR DADOS"
            }
            PreviaPrimaryButton(
                text = buttonLabel,
                icon = Icons.Rounded.Casino,
                gradientColors = listOf(PreviaTheme.colors.accent, PreviaColors.Purple, PreviaColors.Indigo),
                enabled = !isRolling && isMyTurn,
                onClick = ::rollDice
            )
        }
    }

    if (showSettingsSheet && (!isMultiplayer || isRoomOwner)) {
        DiceSettingsBottomSheet(
            currentDiceType = activeDiceType,
            diceCount = activeDiceCount,
            is3dMode = is3dMode,
            randomSingleRule = activeRulesState.randomSingleRule,
            onDiceTypeChanged = onDiceTypeChanged,
            onCountChanged = onCountChanged,
            onIs3dModeChanged = onIs3dModeChanged,
            onRandomSingleRuleChanged = onRandomSingleRuleChanged,
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showAppearanceSheet) {
        val localPlayers = if (isMultiplayer) roomState!!.localPlayers else emptyList()
        val effectiveTargetId = if (isMultiplayer && localPlayers.isNotEmpty()) {
            localPlayers.firstOrNull { it.id == selectedAppearancePlayerId }?.id
                ?: currentTurnPlayer?.takeIf { roomState!!.isPlayerOnThisDevice(it.id) }?.id
                ?: roomState!!.localPlayerId
        } else {
            null
        }
        val targetAppearance = if (isMultiplayer && effectiveTargetId != null) {
            localPlayers.firstOrNull { it.id == effectiveTargetId }?.diceAppearance ?: appearance
        } else {
            appearance
        }
        DiceAppearanceBottomSheet(
            diceType = activeDiceType,
            effectiveCount = effectiveCount,
            appearance = targetAppearance,
            recentCustomColors = recentCustomColors,
            localPlayers = localPlayers,
            selectedPlayerId = effectiveTargetId,
            onSelectedPlayerChanged = { selectedAppearancePlayerId = it },
            onAppearanceChanged = { updated ->
                if (isMultiplayer && effectiveTargetId != null && effectiveTargetId != roomState!!.localPlayerId) {
                    onRoomPlayerAppearanceChanged(effectiveTargetId, updated)
                } else {
                    onAppearanceChanged(updated)
                }
            },
            onRecentColorAdded = onRecentColorAdded,
            onDismiss = { showAppearanceSheet = false }
        )
    }

    val redirectTarget = pendingRedirectGame
    if (redirectTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingRedirectGame = null },
            containerColor = PreviaTheme.colors.sheetBackground,
            titleContentColor = PreviaTheme.colors.textPrimary,
            textContentColor = PreviaTheme.colors.textSecondary,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.SportsEsports,
                    contentDescription = null,
                    tint = PreviaTheme.colors.accentContent,
                    modifier = Modifier.size(30.dp)
                )
            },
            title = {
                Text(
                    text = "¡Tocó ${redirectTarget.displayName}!",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = if (isMultiplayer && isRoomOwner) {
                        "Esta regla está enlazada a ${redirectTarget.displayName}. ¿Quieres redirigir a toda la sala a este juego?"
                    } else {
                        "Esta regla está enlazada a ${redirectTarget.displayName}. ¿Quieres ir a jugarlo ahora?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRedirectGame = null
                        onNavigateToGame(redirectTarget)
                    }
                ) {
                    Text(
                        text = "Ir a ${redirectTarget.displayName}",
                        fontWeight = FontWeight.Bold,
                        color = PreviaTheme.colors.accentContent
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRedirectGame = null }) {
                    Text("Seguir en Dados", color = PreviaTheme.colors.textMuted)
                }
            }
        )
    }
}

@Composable
private fun DiceRulesResultSection(
    activeResults: List<Int>,
    matchedRules: List<CustomDiceRule>,
    canEditRules: Boolean,
    canRedirectGame: Boolean,
    onOpenRules: () -> Unit,
    onAskRedirectGame: (PreviaScreen) -> Unit
) {
    val uniqueFaces = activeResults.toSet()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (matchedRules.isEmpty()) {
            PreviaGlassCard(
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PreviaTheme.colors.buttonSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RemoveCircleOutline,
                            contentDescription = null,
                            tint = PreviaTheme.colors.textMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sin regla asignada",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = PreviaTheme.colors.textPrimary
                        )
                        Text(
                            text = "Ninguna regla coincide con ${uniqueFaces.sorted().joinToString(", ") { "Cara $it" }}.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Normal,
                                letterSpacing = 0.sp
                            ),
                            color = PreviaTheme.colors.textMuted
                        )
                    }
                    if (canEditRules) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(PreviaTheme.colors.buttonSurface)
                                .clickable(onClick = onOpenRules)
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "+ Regla",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                color = PreviaTheme.colors.textPrimary
                            )
                        }
                    }
                }
            }
        } else {
            matchedRules.forEach { rule ->
                val accentColor = DiceRulesRepository.parseColor(rule.colorHex)
                val iconVector = DiceRulesRepository.iconFor(rule.iconId)
                val occurrences = activeResults.count { it == rule.face }
                val displayTitle = rule.title.ifBlank { "Regla de Cara ${rule.face}" }

                PreviaGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    borderColor = accentColor.copy(alpha = 0.55f),
                    borderWidth = 1.5.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accentColor.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconVector,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CARA ${rule.face}${if (occurrences > 1) " (×$occurrences DADOS)" else ""}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = accentColor
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                                color = PreviaTheme.colors.textPrimary
                            )
                            if (rule.description.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = rule.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PreviaTheme.colors.textSecondary
                                )
                            }
                            val linkedScreen = PreviaScreen.fromNameOrNull(rule.linkedGame)
                            if (linkedScreen != null && canRedirectGame) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(accentColor.copy(alpha = 0.2f))
                                        .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(50))
                                        .clickable { onAskRedirectGame(linkedScreen) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SportsEsports,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Ir a ${linkedScreen.displayName}",
                                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                        color = accentColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
