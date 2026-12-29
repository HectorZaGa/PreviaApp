package com.previa.app.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.audio.DiceSoundPlayer
import com.previa.app.data.PreviaScreen
import com.previa.app.multiplayer.RoomGuessWhoAssignment
import com.previa.app.multiplayer.RoomGuessWhoConfig
import com.previa.app.multiplayer.RoomGuessWhoPhase
import com.previa.app.multiplayer.RoomManager
import com.previa.app.multiplayer.RoomPlayer
import com.previa.app.multiplayer.RoomState
import com.previa.app.ui.components.PreviaGameTopBar
import com.previa.app.ui.components.PreviaGlassCard
import com.previa.app.ui.components.PreviaPrimaryButton
import com.previa.app.ui.theme.PreviaColors
import com.previa.app.ui.theme.PreviaTheme
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class GuessWhoPhase(val stepOrder: Int) {
    SETUP(0),
    PLAYERS(1),
    SUBMIT_SHIELD(2),
    SUBMIT_ENTRY(3),
    SHUFFLING(4),
    TURN_PASS(5),
    FOREHEAD_READY(6),
    FOREHEAD_ACTIVE(7),
    OUTCOME_CARD(8),
    SUMMARY(9)
}

private data class GuessWhoSubmission(
    val author: String,
    val prompt: String
)

private data class GuessWhoTurnAssignment(
    val player: String,
    val assignedPrompt: String,
    val writtenBy: String,
    val guessed: Boolean? = null,
    val elapsedMs: Long? = null,
    val rewardOrPenalty: String? = null
)

private val CATEGORY_PRESETS = listOf(
    "Famosos",
    "Amigos del grupo",
    "Películas y Series",
    "Personajes",
    "Objetos",
    "Animales"
)

private val TIMER_OPTIONS_SEC = listOf(30, 60, 90, 120, 180)

private fun normalizePromptKey(value: String): String =
    value.trim().lowercase().replace(Regex("\\s+"), " ")

private const val LINKED_GAME_PREFIX = "__GAME__:"

private fun encodeLinkedGameEntry(screen: PreviaScreen): String = "$LINKED_GAME_PREFIX${screen.name}"

private fun parseLinkedGameEntry(entry: String?): PreviaScreen? {
    if (entry.isNullOrBlank() || !entry.startsWith(LINKED_GAME_PREFIX)) return null
    return PreviaScreen.fromNameOrNull(entry.removePrefix(LINKED_GAME_PREFIX))
}

private fun formatPoolEntryLabel(entry: String): String {
    val linked = parseLinkedGameEntry(entry)
    return if (linked != null) "Jugar: ${linked.displayName}" else entry
}

private data class AssignmentResult(
    val assignments: List<GuessWhoTurnAssignment>,
    val isImpossible: Boolean
)

/**
 * Asigna opciones sin repetir y garantizando:
 * - A ningún jugador le toca lo que él mismo escribió.
 * - Si escribió una opción repetida (cuando se permiten duplicados), tampoco le toca ninguna entrada con ese mismo texto.
 * - Si intentó escribir una opción ya existente cuando estaba bloqueado (>3 jugadores), tampoco le toca esa opción.
 * Si allowSelfOnConflict es false y no existe reparto válido (ej. 2 jugadores ponen "Goku"), devuelve isImpossible = true.
 * Si allowSelfOnConflict es true, permite intercambiar entre jugadores sin repetir asignaciones.
 */
private fun buildFairAssignments(
    submissions: List<GuessWhoSubmission>,
    blockedPromptsByPlayer: Map<String, Set<String>>,
    allowSelfOnConflict: Boolean
): AssignmentResult {
    val n = submissions.size
    if (n < 2) return AssignmentResult(emptyList(), isImpossible = true)

    val authoredByPlayer = HashMap<String, MutableSet<String>>()
    for (sub in submissions) {
        val key = normalizePromptKey(sub.author)
        authoredByPlayer.getOrPut(key) { HashSet() }.add(normalizePromptKey(sub.prompt))
    }

    fun forbiddenFor(player: String): Set<String> {
        val key = normalizePromptKey(player)
        return (authoredByPlayer[key].orEmpty() + blockedPromptsByPlayer[key].orEmpty())
    }

    val indices = (0 until n).toList()
    val chosenSubmissionIdx = IntArray(n) { -1 }

    fun backtrack(pos: Int, used: BooleanArray, order: List<Int>): Boolean {
        if (pos == n) return true
        val receiverIdx = order[pos]
        val receiverName = submissions[receiverIdx].author
        val forbidden = forbiddenFor(receiverName)

        val candidates = indices.shuffled()
        for (candIdx in candidates) {
            if (used[candIdx]) continue
            val candKey = normalizePromptKey(submissions[candIdx].prompt)
            if (candKey in forbidden) continue
            used[candIdx] = true
            chosenSubmissionIdx[receiverIdx] = candIdx
            if (backtrack(pos + 1, used, order)) return true
            used[candIdx] = false
            chosenSubmissionIdx[receiverIdx] = -1
        }
        return false
    }

    val order = indices.shuffled()
    val solved = backtrack(0, BooleanArray(n), order)

    if (solved) {
        val list = indices.shuffled().map { receiverIdx ->
            val card = submissions[chosenSubmissionIdx[receiverIdx]]
            GuessWhoTurnAssignment(
                player = submissions[receiverIdx].author,
                assignedPrompt = card.prompt,
                writtenBy = card.author
            )
        }
        return AssignmentResult(list, isImpossible = false)
    }

    if (!allowSelfOnConflict) {
        return AssignmentResult(emptyList(), isImpossible = true)
    }

    // Intercambio libre cuando hay conflicto imposible (ej. 2 jugadores pusieron "Goku" o mayoría repitió)
    val shuffled = submissions.shuffled()
    val list = List(n) { i ->
        val receiver = shuffled[i]
        val card = shuffled[(i + 1) % n]
        GuessWhoTurnAssignment(
            player = receiver.author,
            assignedPrompt = card.prompt,
            writtenBy = card.author
        )
    }.shuffled()
    return AssignmentResult(list, isImpossible = false)
}

@Composable
fun GuessWhoScreen(
    onFullscreenChanged: (Boolean) -> Unit,
    onBack: () -> Unit,
    backLabel: String? = null,
    returnTarget: PreviaScreen? = null,
    onReturnToOriginGame: () -> Unit = {},
    onNavigateToGame: (PreviaScreen) -> Unit = {},
    roomState: RoomState? = null,
    roomPlayers: List<String> = emptyList(),
    isMultiplayer: Boolean = false,
    isRoomOwner: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (roomState != null && roomState.isActive) {
        MultiplayerGuessWhoScreen(
            roomState = roomState,
            onFullscreenChanged = onFullscreenChanged,
            onBack = onBack,
            backLabel = backLabel,
            returnTarget = returnTarget,
            onReturnToOriginGame = onReturnToOriginGame,
            onNavigateToGame = onNavigateToGame,
            modifier = modifier
        )
        return
    }

    val haptics = LocalHapticFeedback.current

    var phase by remember { mutableStateOf(GuessWhoPhase.SETUP) }
    var previousStepOrder by remember { mutableIntStateOf(GuessWhoPhase.SETUP.stepOrder) }

    // Configuración de partida
    var useCategory by remember { mutableStateOf(false) }
    var categoryText by remember { mutableStateOf("Famosos") }
    var useTimer by remember { mutableStateOf(true) }
    var timerSeconds by remember { mutableIntStateOf(60) }
    var customTimerInput by remember { mutableStateOf("60") }

    // Opciones repetidas y reparto en conflicto (activables/desactivables)
    var allowDuplicates by remember { mutableStateOf(false) }
    var allowSelfOnConflict by remember { mutableStateOf(false) }
    var impossibleDraw by remember { mutableStateOf(false) }
    val blockedPromptsByPlayer = remember { mutableStateMapOf<String, MutableSet<String>>() }

    // Castigos y Premios (vacíos por defecto)
    var usePenalties by remember { mutableStateOf(true) }
    val penaltyPool = remember { mutableStateListOf<String>() }
    var newPenaltyInput by remember { mutableStateOf("") }
    var penaltyError by remember { mutableStateOf<String?>(null) }

    var useRewards by remember { mutableStateOf(false) }
    val rewardPool = remember { mutableStateListOf<String>() }
    var newRewardInput by remember { mutableStateOf("") }
    var rewardError by remember { mutableStateOf<String?>(null) }

    // Lista de jugadores (en sala multiplayer se alimenta directo de los usuarios conectados)
    val players = remember { mutableStateListOf<String>().apply { addAll(roomPlayers) } }
    var newPlayerName by remember { mutableStateOf("") }
    var playerError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isMultiplayer, roomPlayers) {
        if (isMultiplayer && roomPlayers.isNotEmpty()) {
            players.clear()
            players.addAll(roomPlayers)
        }
    }

    // Carga secreta
    var submitIndex by remember { mutableIntStateOf(0) }
    var currentSecretText by remember { mutableStateOf("") }
    var secretError by remember { mutableStateOf<String?>(null) }
    val submissions = remember { mutableStateListOf<GuessWhoSubmission>() }

    // Turnos y resultados
    var assignments by remember { mutableStateOf<List<GuessWhoTurnAssignment>>(emptyList()) }
    var currentTurnIndex by remember { mutableIntStateOf(0) }
    var shufflePreviewName by remember { mutableStateOf("") }
    var remainingMs by remember { mutableLongStateOf(60_000L) }
    var revealStartedAtMs by remember { mutableLongStateOf(0L) }
    var timeExpired by remember { mutableStateOf(false) }
    var pendingOutcomeGuessed by remember { mutableStateOf<Boolean?>(null) }
    var pendingOutcomeText by remember { mutableStateOf<String?>(null) }
    var pendingOutcomePrompt by remember { mutableStateOf("") }

    fun goToPhase(next: GuessWhoPhase) {
        previousStepOrder = phase.stepOrder
        phase = next
    }

    val isFullscreen = phase == GuessWhoPhase.FOREHEAD_READY ||
        phase == GuessWhoPhase.FOREHEAD_ACTIVE ||
        phase == GuessWhoPhase.OUTCOME_CARD

    LaunchedEffect(isFullscreen) {
        onFullscreenChanged(isFullscreen)
    }

    DisposableEffect(Unit) {
        onDispose { onFullscreenChanged(false) }
    }

    BackHandler(enabled = phase != GuessWhoPhase.SETUP) {
        when (phase) {
            GuessWhoPhase.PLAYERS -> goToPhase(GuessWhoPhase.SETUP)
            GuessWhoPhase.SUBMIT_SHIELD, GuessWhoPhase.SUBMIT_ENTRY -> {
                submissions.clear()
                submitIndex = 0
                currentSecretText = ""
                secretError = null
                goToPhase(GuessWhoPhase.PLAYERS)
            }
            GuessWhoPhase.FOREHEAD_READY, GuessWhoPhase.FOREHEAD_ACTIVE -> {
                goToPhase(GuessWhoPhase.TURN_PASS)
            }
            GuessWhoPhase.OUTCOME_CARD -> {
                if (currentTurnIndex + 1 < assignments.size) {
                    currentTurnIndex += 1
                    goToPhase(GuessWhoPhase.TURN_PASS)
                } else {
                    goToPhase(GuessWhoPhase.SUMMARY)
                }
            }
            GuessWhoPhase.TURN_PASS, GuessWhoPhase.SUMMARY -> {
                goToPhase(GuessWhoPhase.SETUP)
            }
            GuessWhoPhase.SHUFFLING -> Unit
            GuessWhoPhase.SETUP -> onBack()
        }
    }

    // Animación de "chocolateada"
    LaunchedEffect(phase) {
        if (phase == GuessWhoPhase.SHUFFLING) {
            impossibleDraw = false
            val result = buildFairAssignments(
                submissions = submissions.toList(),
                blockedPromptsByPlayer = blockedPromptsByPlayer.mapValues { it.value.toSet() },
                allowSelfOnConflict = allowSelfOnConflict
            )
            if (result.isImpossible) {
                impossibleDraw = true
                assignments = emptyList()
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                DiceSoundPlayer.playTimeUpHorn()
                goToPhase(GuessWhoPhase.SUMMARY)
                return@LaunchedEffect
            }
            assignments = result.assignments
            currentTurnIndex = 0
            val names = result.assignments.map { it.player }
            repeat(14) { step ->
                shufflePreviewName = names[step % names.size]
                DiceSoundPlayer.playTick()
                delay(70L + step * 8L)
            }
            shufflePreviewName = result.assignments.firstOrNull()?.player.orEmpty()
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            DiceSoundPlayer.playResultChime(isCrit = true, isFumble = false)
            delay(380L)
            goToPhase(GuessWhoPhase.TURN_PASS)
        }
    }

    fun pickRandomFromPool(enabled: Boolean, pool: List<String>): String? {
        if (!enabled) return null
        val valid = pool.map { it.trim() }.filter { it.isNotEmpty() }
        if (valid.isEmpty()) return null
        return valid[Random.nextInt(valid.size)]
    }

    fun finishCurrentTurn(guessed: Boolean) {
        haptics.performHapticFeedback(
            if (guessed) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress
        )
        val elapsed = if (revealStartedAtMs > 0L) {
            (SystemClock.elapsedRealtime() - revealStartedAtMs).coerceAtLeast(0L)
        } else {
            null
        }
        val outcomeText = if (guessed) {
            pickRandomFromPool(useRewards, rewardPool)
        } else {
            pickRandomFromPool(usePenalties, penaltyPool)
        }
        DiceSoundPlayer.playResultChime(isCrit = guessed, isFumble = !guessed)
        assignments = assignments.mapIndexed { idx, item ->
            if (idx == currentTurnIndex) {
                item.copy(
                    guessed = guessed,
                    elapsedMs = if (guessed) elapsed else null,
                    rewardOrPenalty = outcomeText
                )
            } else {
                item
            }
        }
        pendingOutcomeGuessed = guessed
        pendingOutcomeText = outcomeText
        pendingOutcomePrompt = assignments.getOrNull(currentTurnIndex)?.assignedPrompt.orEmpty()
        timeExpired = false
        remainingMs = timerSeconds * 1000L
        if (outcomeText == null) {
            // Si no hay premio o castigo configurado, omitir la pantalla intermedia
            pendingOutcomeGuessed = null
            pendingOutcomeText = null
            pendingOutcomePrompt = ""
            if (currentTurnIndex + 1 < assignments.size) {
                currentTurnIndex += 1
                goToPhase(GuessWhoPhase.TURN_PASS)
            } else {
                goToPhase(GuessWhoPhase.SUMMARY)
            }
        } else {
            goToPhase(GuessWhoPhase.OUTCOME_CARD)
        }
    }

    // Cronómetro de alta precisión en modo frente activo (3, 2, 1 uno por segundo + aviso 10% solo si >= 10s)
    LaunchedEffect(phase, currentTurnIndex, useTimer, timerSeconds) {
        if (phase == GuessWhoPhase.FOREHEAD_ACTIVE && useTimer) {
            val totalMs = timerSeconds * 1000L
            remainingMs = totalMs
            timeExpired = false
            val startAt = SystemClock.elapsedRealtime()
            var tenPctPlayed = false
            var lastTenSecTick = 11
            var lastCountdownStep = 4

            while (remainingMs > 0L) {
                delay(40L)
                val elapsed = SystemClock.elapsedRealtime() - startAt
                val next = (totalMs - elapsed).coerceAtLeast(0L)
                remainingMs = next

                val tenPctThresholdMs = (totalMs * 0.10f).toLong()
                val showTenPctEffect = tenPctThresholdMs >= 10_000L
                if (showTenPctEffect && !tenPctPlayed && next <= tenPctThresholdMs && next > 3000L) {
                    tenPctPlayed = true
                    DiceSoundPlayer.playTenPercentWarning()
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }

                val secCeil = ceil(next / 1000.0).toInt()
                if (next in 3001L..10_000L && secCeil in 4..10 && secCeil < lastTenSecTick) {
                    lastTenSecTick = secCeil
                    DiceSoundPlayer.playTenSecondTick(secCeil)
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }

                if (next in 1L..3000L) {
                    val step = when {
                        next > 2000L -> 3
                        next > 1000L -> 2
                        else -> 1
                    }
                    if (step < lastCountdownStep) {
                        lastCountdownStep = step
                        DiceSoundPlayer.playCountdownBeat(step)
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
            }
            timeExpired = true
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            DiceSoundPlayer.playTimeUpHorn()
        } else if (phase == GuessWhoPhase.FOREHEAD_ACTIVE) {
            remainingMs = timerSeconds * 1000L
            timeExpired = false
        }
    }

    if (isFullscreen) {
        val activeTurn = assignments.getOrNull(currentTurnIndex)
        if (activeTurn != null) {
            if (phase == GuessWhoPhase.OUTCOME_CARD) {
                OutcomeLandscapeOverlay(
                    playerName = activeTurn.player,
                    assignedPrompt = pendingOutcomePrompt.ifBlank { activeTurn.assignedPrompt },
                    guessed = pendingOutcomeGuessed == true,
                    outcomeText = pendingOutcomeText,
                    canRedirectGame = !isMultiplayer || isRoomOwner,
                    isLastTurn = currentTurnIndex + 1 >= assignments.size,
                    onRedirectToGame = { target ->
                        onFullscreenChanged(false)
                        onNavigateToGame(target)
                    },
                    onNext = {
                        pendingOutcomeGuessed = null
                        pendingOutcomeText = null
                        pendingOutcomePrompt = ""
                        if (currentTurnIndex + 1 < assignments.size) {
                            currentTurnIndex += 1
                            goToPhase(GuessWhoPhase.TURN_PASS)
                        } else {
                            goToPhase(GuessWhoPhase.SUMMARY)
                        }
                    }
                )
            } else {
                ForeheadLandscapeOverlay(
                    playerName = activeTurn.player,
                    category = if (useCategory) categoryText.trim().ifBlank { null } else null,
                    prompt = activeTurn.assignedPrompt,
                    isRevealed = phase == GuessWhoPhase.FOREHEAD_ACTIVE,
                    useTimer = useTimer,
                    totalSeconds = timerSeconds,
                    remainingMs = remainingMs,
                    timeExpired = timeExpired,
                    onReveal = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        DiceSoundPlayer.playRevealCue()
                        revealStartedAtMs = SystemClock.elapsedRealtime()
                        timeExpired = false
                        goToPhase(GuessWhoPhase.FOREHEAD_ACTIVE)
                    },
                    onMarkGuessed = { finishCurrentTurn(true) },
                    onMarkFailed = { finishCurrentTurn(false) },
                    onClose = {
                        timeExpired = false
                        goToPhase(GuessWhoPhase.TURN_PASS)
                    }
                )
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PreviaGameTopBar(onBack = onBack, backLabel = backLabel) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(PreviaTheme.colors.accentSoft)
                    .border(1.dp, PreviaTheme.colors.accentContent.copy(alpha = 0.3f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonSearch,
                    contentDescription = null,
                    tint = PreviaTheme.colors.accentContent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Adivina Quién",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                    color = PreviaTheme.colors.accentContent
                )
            }
        }

        // Slide horizontal solo en el contenido (debajo de la barra de juegos y Adivina Quién)
        AnimatedContent(
            targetState = phase,
            transitionSpec = {
                val forward = targetState.stepOrder >= previousStepOrder
                if (forward) {
                    (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it } + fadeOut(tween(180)))
                } else {
                    (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(180)))
                }
            },
            label = "guessWhoContentSlide"
        ) { currentPhase ->
            when (currentPhase) {
                GuessWhoPhase.SETUP -> {
                    GuessWhoSetupStep(
                        useCategory = useCategory,
                        categoryText = categoryText,
                        useTimer = useTimer,
                        timerSeconds = timerSeconds,
                        customTimerInput = customTimerInput,
                        allowDuplicates = allowDuplicates,
                        allowSelfOnConflict = allowSelfOnConflict,
                        usePenalties = usePenalties,
                        penalties = penaltyPool,
                        newPenaltyInput = newPenaltyInput,
                        penaltyError = penaltyError,
                        useRewards = useRewards,
                        rewards = rewardPool,
                        newRewardInput = newRewardInput,
                        rewardError = rewardError,
                        onUseCategoryChanged = { useCategory = it },
                        onCategoryChanged = { categoryText = it },
                        onUseTimerChanged = { useTimer = it },
                        onTimerSecondsChanged = { sec ->
                            timerSeconds = sec
                            customTimerInput = sec.toString()
                        },
                        onCustomTimerInputChanged = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(3)
                            customTimerInput = digits
                            val parsed = digits.toIntOrNull()
                            if (parsed != null && parsed in 10..600) {
                                timerSeconds = parsed
                            }
                        },
                        onAllowDuplicatesChanged = { allowDuplicates = it },
                        onAllowSelfOnConflictChanged = { allowSelfOnConflict = it },
                        onUsePenaltiesChanged = { usePenalties = it },
                        onNewPenaltyInputChanged = {
                            newPenaltyInput = it
                            penaltyError = null
                        },
                        onAddPenalty = {
                            val trimmed = newPenaltyInput.trim()
                            if (trimmed.isEmpty()) {
                                penaltyError = "Escribe un castigo para agregar."
                            } else {
                                penaltyPool.add(trimmed)
                                newPenaltyInput = ""
                                penaltyError = null
                            }
                        },
                        onRemovePenalty = { idx ->
                            if (idx in penaltyPool.indices) penaltyPool.removeAt(idx)
                        },
                        onAddLinkedPenaltyGame = { target ->
                            val encoded = encodeLinkedGameEntry(target)
                            if (encoded !in penaltyPool) penaltyPool.add(encoded)
                            penaltyError = null
                        },
                        onUseRewardsChanged = { useRewards = it },
                        onNewRewardInputChanged = {
                            newRewardInput = it
                            rewardError = null
                        },
                        onAddReward = {
                            val trimmed = newRewardInput.trim()
                            if (trimmed.isEmpty()) {
                                rewardError = "Escribe un premio para agregar."
                            } else {
                                rewardPool.add(trimmed)
                                newRewardInput = ""
                                rewardError = null
                            }
                        },
                        onRemoveReward = { idx ->
                            if (idx in rewardPool.indices) rewardPool.removeAt(idx)
                        },
                        onAddLinkedRewardGame = { target ->
                            val encoded = encodeLinkedGameEntry(target)
                            if (encoded !in rewardPool) rewardPool.add(encoded)
                            rewardError = null
                        },
                        onNext = {
                            if (isMultiplayer) {
                                // En sala multiplayer no hay pantalla de agregar usuarios: se usa la lista de conectados
                                if (players.size >= 2) {
                                    submissions.clear()
                                    blockedPromptsByPlayer.clear()
                                    submitIndex = 0
                                    currentSecretText = ""
                                    secretError = null
                                    goToPhase(GuessWhoPhase.SUBMIT_SHIELD)
                                } else {
                                    goToPhase(GuessWhoPhase.PLAYERS)
                                }
                            } else {
                                goToPhase(GuessWhoPhase.PLAYERS)
                            }
                        }
                    )
                }

                GuessWhoPhase.PLAYERS -> {
                    GuessWhoPlayersStep(
                        players = players,
                        newPlayerName = newPlayerName,
                        errorMessage = playerError,
                        isReadOnlyRoomRoster = isMultiplayer,
                        onNewPlayerNameChanged = {
                            newPlayerName = it
                            playerError = null
                        },
                        onAddPlayer = {
                            val trimmed = newPlayerName.trim()
                            when {
                                trimmed.isEmpty() -> playerError = "Escribe un nombre para agregar."
                                players.any { it.equals(trimmed, ignoreCase = true) } ->
                                    playerError = "Ese jugador ya está en la lista."
                                else -> {
                                    players.add(trimmed)
                                    newPlayerName = ""
                                    playerError = null
                                }
                            }
                        },
                        onRemovePlayer = { index ->
                            if (index in players.indices) players.removeAt(index)
                        },
                        onBackStep = { goToPhase(GuessWhoPhase.SETUP) },
                        onStartSubmissions = {
                            submissions.clear()
                            blockedPromptsByPlayer.clear()
                            submitIndex = 0
                            currentSecretText = ""
                            secretError = null
                            goToPhase(GuessWhoPhase.SUBMIT_SHIELD)
                        }
                    )
                }

                GuessWhoPhase.SUBMIT_SHIELD -> {
                    val currentPlayer = players.getOrNull(submitIndex).orEmpty()
                    GuessWhoSubmitShieldStep(
                        playerName = currentPlayer,
                        stepIndex = submitIndex + 1,
                        totalPlayers = players.size,
                        onReady = {
                            currentSecretText = ""
                            secretError = null
                            goToPhase(GuessWhoPhase.SUBMIT_ENTRY)
                        }
                    )
                }

                GuessWhoPhase.SUBMIT_ENTRY -> {
                    val currentPlayer = players.getOrNull(submitIndex).orEmpty()
                    val isLast = submitIndex >= players.lastIndex
                    GuessWhoSubmitEntryStep(
                        playerName = currentPlayer,
                        stepIndex = submitIndex + 1,
                        totalPlayers = players.size,
                        category = if (useCategory) categoryText.trim().ifBlank { null } else null,
                        value = currentSecretText,
                        errorMessage = secretError,
                        isLastPlayer = isLast,
                        onValueChanged = {
                            currentSecretText = it
                            secretError = null
                        },
                        onSubmit = {
                            val cleaned = currentSecretText.trim()
                            val key = normalizePromptKey(cleaned)
                            val alreadyExists = submissions.any { normalizePromptKey(it.prompt) == key }
                            when {
                                cleaned.isEmpty() -> secretError = "Escribe un personaje u opción."
                                !allowDuplicates && alreadyExists -> {
                                    if (players.size > 3) {
                                        val playerKey = normalizePromptKey(currentPlayer)
                                        blockedPromptsByPlayer.getOrPut(playerKey) { HashSet() }.add(key)
                                        secretError = "Una persona ya ha escrito esta opción (no te tocará en el sorteo)."
                                    } else {
                                        submissions.add(GuessWhoSubmission(currentPlayer, cleaned))
                                        currentSecretText = ""
                                        secretError = null
                                        if (isLast) goToPhase(GuessWhoPhase.SHUFFLING)
                                        else {
                                            submitIndex += 1
                                            goToPhase(GuessWhoPhase.SUBMIT_SHIELD)
                                        }
                                    }
                                }
                                else -> {
                                    submissions.add(GuessWhoSubmission(currentPlayer, cleaned))
                                    currentSecretText = ""
                                    secretError = null
                                    if (isLast) {
                                        goToPhase(GuessWhoPhase.SHUFFLING)
                                    } else {
                                        submitIndex += 1
                                        goToPhase(GuessWhoPhase.SUBMIT_SHIELD)
                                    }
                                }
                            }
                        }
                    )
                }

                GuessWhoPhase.SHUFFLING -> {
                    GuessWhoShufflingStep(previewName = shufflePreviewName)
                }

                GuessWhoPhase.TURN_PASS -> {
                    val turn = assignments.getOrNull(currentTurnIndex)
                    if (turn != null) {
                        GuessWhoTurnPassStep(
                            playerName = turn.player,
                            turnNumber = currentTurnIndex + 1,
                            totalTurns = assignments.size,
                            category = if (useCategory) categoryText.trim().ifBlank { null } else null,
                            useTimer = useTimer,
                            timerSeconds = timerSeconds,
                            onReady = { goToPhase(GuessWhoPhase.FOREHEAD_READY) }
                        )
                    }
                }

                GuessWhoPhase.SUMMARY -> {
                    GuessWhoSummaryStep(
                        assignments = assignments,
                        impossibleDraw = impossibleDraw,
                        allowSelfOnConflict = allowSelfOnConflict,
                        canControl = true,
                        returnTarget = returnTarget,
                        onReturnToOriginGame = onReturnToOriginGame,
                        onEnableFreeSwapAndRetry = {
                            allowSelfOnConflict = true
                            impossibleDraw = false
                            goToPhase(GuessWhoPhase.SHUFFLING)
                        },
                        onPlayAgainSamePlayers = {
                            submissions.clear()
                            blockedPromptsByPlayer.clear()
                            impossibleDraw = false
                            submitIndex = 0
                            currentSecretText = ""
                            secretError = null
                            goToPhase(GuessWhoPhase.SUBMIT_SHIELD)
                        },
                        onBackToSetup = {
                            submissions.clear()
                            blockedPromptsByPlayer.clear()
                            impossibleDraw = false
                            submitIndex = 0
                            goToPhase(GuessWhoPhase.SETUP)
                        }
                    )
                }

                GuessWhoPhase.FOREHEAD_READY, GuessWhoPhase.FOREHEAD_ACTIVE, GuessWhoPhase.OUTCOME_CARD -> Unit
            }
        }
    }
}

@Composable
private fun GuessWhoSetupStep(
    useCategory: Boolean,
    categoryText: String,
    useTimer: Boolean,
    timerSeconds: Int,
    customTimerInput: String,
    allowDuplicates: Boolean,
    allowSelfOnConflict: Boolean,
    usePenalties: Boolean,
    penalties: List<String>,
    newPenaltyInput: String,
    penaltyError: String?,
    useRewards: Boolean,
    rewards: List<String>,
    newRewardInput: String,
    rewardError: String?,
    onUseCategoryChanged: (Boolean) -> Unit,
    onCategoryChanged: (String) -> Unit,
    onUseTimerChanged: (Boolean) -> Unit,
    onTimerSecondsChanged: (Int) -> Unit,
    onCustomTimerInputChanged: (String) -> Unit,
    onAllowDuplicatesChanged: (Boolean) -> Unit,
    onAllowSelfOnConflictChanged: (Boolean) -> Unit,
    onUsePenaltiesChanged: (Boolean) -> Unit,
    onNewPenaltyInputChanged: (String) -> Unit,
    onAddPenalty: () -> Unit,
    onRemovePenalty: (Int) -> Unit,
    onAddLinkedPenaltyGame: (PreviaScreen) -> Unit,
    onUseRewardsChanged: (Boolean) -> Unit,
    onNewRewardInputChanged: (String) -> Unit,
    onAddReward: () -> Unit,
    onRemoveReward: (Int) -> Unit,
    onAddLinkedRewardGame: (PreviaScreen) -> Unit,
    nextButtonText: String = "SIGUIENTE: JUGADORES",
    nextEnabled: Boolean = true,
    onNext: () -> Unit
) {
    val themeColors = PreviaTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PreviaGlassCard(
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Crear Partida",
                    style = MaterialTheme.typography.headlineMedium,
                    color = themeColors.textPrimary
                )
                Text(
                    text = "Cada jugador escribe un personaje u opción en secreto. Luego se sortean sin repetir y nadie recibe lo que escribió.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = themeColors.textSecondary
                )
            }
        }

        // Categoría
        PreviaGlassCard(
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Category,
                            contentDescription = null,
                            tint = themeColors.accentContent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Categoría",
                                style = MaterialTheme.typography.titleMedium,
                                color = themeColors.textPrimary
                            )
                            Text(
                                text = if (useCategory) "Todos escriben dentro de esta temática" else "Temática libre (cualquier cosa)",
                                style = MaterialTheme.typography.bodySmall,
                                color = themeColors.textMuted
                            )
                        }
                    }
                    Switch(
                        checked = useCategory,
                        onCheckedChange = onUseCategoryChanged,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = themeColors.onAccent,
                            checkedTrackColor = themeColors.accent
                        )
                    )
                }

                if (useCategory) {
                    val presetScrollState = rememberScrollState()
                    val showRightHint = presetScrollState.maxValue > 0 &&
                        presetScrollState.value < presetScrollState.maxValue - 8
                    val hintTransition = rememberInfiniteTransition(label = "categoryHint")
                    val hintOffset by hintTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 5f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "categoryHintOffset"
                    )
                    val fadeBaseColor = themeColors.sheetBackground

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(presetScrollState)
                                .padding(end = if (showRightHint) 52.dp else 0.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CATEGORY_PRESETS.forEach { preset ->
                                val selected = categoryText.equals(preset, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) themeColors.accent else themeColors.buttonSurface)
                                        .border(
                                            1.dp,
                                            if (selected) themeColors.accent else themeColors.cardBorder,
                                            RoundedCornerShape(50)
                                        )
                                        .clickable { onCategoryChanged(preset) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = preset,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            letterSpacing = 0.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                        ),
                                        color = if (selected) themeColors.onAccent else themeColors.textPrimary
                                    )
                                }
                            }
                        }

                        if (showRightHint) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(56.dp)
                                    .height(44.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(Color.Transparent, fadeBaseColor)
                                        )
                                    ),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Más categorías",
                                    tint = themeColors.accentContent,
                                    modifier = Modifier
                                        .padding(end = 2.dp)
                                        .size(22.dp)
                                        .graphicsLayer { translationX = hintOffset }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = categoryText,
                        onValueChange = onCategoryChanged,
                        label = { Text("Nombre de categoría") },
                        placeholder = { Text("Ej. Cantantes, Amigos, Anime...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = themeColors.accent,
                            unfocusedBorderColor = themeColors.cardBorder,
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedLabelColor = themeColors.accentContent,
                            unfocusedLabelColor = themeColors.textMuted
                        )
                    )
                }
            }
        }

        // Opciones repetidas
        PreviaGlassCard(
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "Permitir opciones repetidas",
                        style = MaterialTheme.typography.titleMedium,
                        color = themeColors.textPrimary
                    )
                    Text(
                        text = if (allowDuplicates) {
                            "Se pueden escribir repetidos; al sortear, no te tocará el texto que escribiste."
                        } else {
                            "Bloquea repetidos (con +3 jugadores avisa y excluye esa opción para quien intentó escribirla)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = themeColors.textMuted
                    )
                }
                Switch(
                    checked = allowDuplicates,
                    onCheckedChange = onAllowDuplicatesChanged,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = themeColors.onAccent,
                        checkedTrackColor = themeColors.accent
                    )
                )
            }
        }

        // Reparto en conflicto si hay repetidos imposibles (ej. 2 jugadores ponen Goku)
        PreviaGlassCard(
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "Intercambio libre si es imposible",
                        style = MaterialTheme.typography.titleMedium,
                        color = themeColors.textPrimary
                    )
                    Text(
                        text = if (allowSelfOnConflict) {
                            "Si todos repiten y no hay reparto sin choque, permite que te toque el texto de otro jugador aunque coincida con el tuyo."
                        } else {
                            "Si el reparto es matemáticamente imposible (ej. 2 ponen Goku), avisa que el juego es imposible."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = themeColors.textMuted
                    )
                }
                Switch(
                    checked = allowSelfOnConflict,
                    onCheckedChange = onAllowSelfOnConflictChanged,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = themeColors.onAccent,
                        checkedTrackColor = themeColors.accent
                    )
                )
            }
        }

        // Cronómetro
        PreviaGlassCard(
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = PreviaColors.Cyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Cronómetro por turno",
                                style = MaterialTheme.typography.titleMedium,
                                color = themeColors.textPrimary
                            )
                            Text(
                                text = if (useTimer) "Tiempo límite para adivinar" else "Sin límite de tiempo",
                                style = MaterialTheme.typography.bodySmall,
                                color = themeColors.textMuted
                            )
                        }
                    }
                    Switch(
                        checked = useTimer,
                        onCheckedChange = onUseTimerChanged,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = themeColors.onAccent,
                            checkedTrackColor = themeColors.accent
                        )
                    )
                }

                if (useTimer) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TIMER_OPTIONS_SEC.forEach { sec ->
                            val selected = timerSeconds == sec
                            val label = if (sec >= 60 && sec % 60 == 0) "${sec / 60}m" else "${sec}s"
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) themeColors.accent else themeColors.buttonSurface)
                                    .border(
                                        1.dp,
                                        if (selected) themeColors.accent else themeColors.cardBorder,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onTimerSecondsChanged(sec) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (selected) themeColors.onAccent else themeColors.textPrimary
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = customTimerInput,
                        onValueChange = onCustomTimerInputChanged,
                        label = { Text("Segundos personalizados (10–600)") },
                        placeholder = { Text("Ej. 45, 75, 100") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = themeColors.accent,
                            unfocusedBorderColor = themeColors.cardBorder,
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedLabelColor = themeColors.accentContent,
                            unfocusedLabelColor = themeColors.textMuted
                        )
                    )
                }
            }
        }

        // Lista de castigos (vacía por defecto)
        PoolEditorCard(
            title = "Lista de castigos",
            subtitle = if (usePenalties) "Aleatorio al fallar o acabarse el tiempo" else "Sin castigos al fallar",
            placeholder = "Agregar castigo...",
            emptyHint = "Lista vacía: agrega castigos si quieres castigos aleatorios.",
            enabled = usePenalties,
            items = penalties,
            inputValue = newPenaltyInput,
            errorMessage = penaltyError,
            accentColor = PreviaColors.Rose,
            icon = Icons.Rounded.WarningAmber,
            onToggle = onUsePenaltiesChanged,
            onInputChanged = onNewPenaltyInputChanged,
            onAdd = onAddPenalty,
            onRemove = onRemovePenalty,
            onAddLinkedGame = onAddLinkedPenaltyGame
        )

        // Lista de premios (vacía por defecto)
        PoolEditorCard(
            title = "Lista de premios",
            subtitle = if (useRewards) "Aleatorio al adivinar" else "Sin premios al adivinar",
            placeholder = "Agregar premio...",
            emptyHint = "Lista vacía: agrega premios si quieres premios aleatorios.",
            enabled = useRewards,
            items = rewards,
            inputValue = newRewardInput,
            errorMessage = rewardError,
            accentColor = PreviaColors.Emerald,
            icon = Icons.Rounded.EmojiEvents,
            onToggle = onUseRewardsChanged,
            onInputChanged = onNewRewardInputChanged,
            onAdd = onAddReward,
            onRemove = onRemoveReward,
            onAddLinkedGame = onAddLinkedRewardGame
        )

        PreviaPrimaryButton(
            text = nextButtonText,
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            gradientColors = listOf(PreviaColors.Indigo, PreviaColors.Purple, themeColors.accent),
            enabled = nextEnabled,
            onClick = onNext
        )
    }
}

@Composable
private fun PoolEditorCard(
    title: String,
    subtitle: String,
    placeholder: String,
    emptyHint: String,
    enabled: Boolean,
    items: List<String>,
    inputValue: String,
    errorMessage: String?,
    accentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onToggle: (Boolean) -> Unit,
    onInputChanged: (String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (Int) -> Unit,
    onAddLinkedGame: (PreviaScreen) -> Unit
) {
    val themeColors = PreviaTheme.colors
    PreviaGlassCard(
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = themeColors.textPrimary
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = themeColors.textMuted
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = themeColors.onAccent,
                        checkedTrackColor = themeColors.accent
                    )
                )
            }

            if (enabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = inputValue,
                        onValueChange = onInputChanged,
                        placeholder = {
                            Text(
                                text = placeholder,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { onAdd() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = themeColors.accent,
                            unfocusedBorderColor = themeColors.cardBorder,
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary
                        )
                    )
                    Box(
                        modifier = Modifier
                            .width(54.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .background(themeColors.accent)
                            .clickable(onClick = onAdd),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Agregar",
                            tint = themeColors.onAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                        color = PreviaColors.Rose
                    )
                }

                // Agregar otro juego como opción en la lista
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "O AGREGAR OTRO JUEGO:",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = themeColors.textMuted
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PreviaScreen.linkableGames(exclude = PreviaScreen.GuessWho).forEach { game ->
                            val alreadyAdded = encodeLinkedGameEntry(game) in items
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (alreadyAdded) accentColor.copy(alpha = 0.22f) else themeColors.buttonSurface)
                                    .border(
                                        1.dp,
                                        if (alreadyAdded) accentColor else themeColors.cardBorder,
                                        RoundedCornerShape(50)
                                    )
                                    .clickable { onAddLinkedGame(game) }
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "+ ${game.displayName}",
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                    color = if (alreadyAdded) accentColor else themeColors.textPrimary
                                )
                            }
                        }
                    }
                }

                if (items.isEmpty()) {
                    Text(
                        text = emptyHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = themeColors.textMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items.forEachIndexed { idx, entry ->
                            val isGame = parseLinkedGameEntry(entry) != null
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(themeColors.buttonSurface)
                                    .border(1.dp, themeColors.cardBorder, RoundedCornerShape(12.dp))
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (isGame) {
                                        Icon(
                                            imageVector = Icons.Rounded.SportsEsports,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isGame) formatPoolEntryLabel(entry) else "• $entry",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = themeColors.textPrimary,
                                            fontWeight = if (isGame) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    )
                                }
                                IconButton(onClick = { onRemove(idx) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Quitar",
                                        tint = themeColors.textMuted,
                                        modifier = Modifier.size(17.dp)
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

@Composable
private fun GuessWhoPlayersStep(
    players: List<String>,
    newPlayerName: String,
    errorMessage: String?,
    isReadOnlyRoomRoster: Boolean = false,
    onNewPlayerNameChanged: (String) -> Unit,
    onAddPlayer: () -> Unit,
    onRemovePlayer: (Int) -> Unit,
    onBackStep: () -> Unit,
    onStartSubmissions: () -> Unit
) {
    val themeColors = PreviaTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PreviaGlassCard(
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                            imageVector = Icons.Rounded.Group,
                            contentDescription = null,
                            tint = themeColors.accentContent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Lista de Jugadores",
                            style = MaterialTheme.typography.titleLarge,
                            color = themeColors.textPrimary
                        )
                    }
                    Text(
                        text = "${players.size} añadidos",
                        style = MaterialTheme.typography.labelSmall,
                        color = themeColors.accentContent
                    )
                }

                Text(
                    text = if (isReadOnlyRoomRoster) {
                        "Jugadores conectados desde la sala (se requieren al menos 2 para iniciar)."
                    } else {
                        "Agrega todos los jugadores que quieran participar (mínimo 2, sin límite)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = themeColors.textMuted
                )

                if (!isReadOnlyRoomRoster) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newPlayerName,
                            onValueChange = onNewPlayerNameChanged,
                            placeholder = {
                                Text(
                                    text = "Nombre del jugador",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { onAddPlayer() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = themeColors.accent,
                                unfocusedBorderColor = themeColors.cardBorder,
                                focusedTextColor = themeColors.textPrimary,
                                unfocusedTextColor = themeColors.textPrimary
                            )
                        )
                        Box(
                            modifier = Modifier
                                .width(54.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(14.dp))
                                .background(themeColors.accent)
                                .clickable(onClick = onAddPlayer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Agregar jugador",
                                tint = themeColors.onAccent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                        color = PreviaColors.Rose
                    )
                }

                if (players.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(themeColors.buttonSurface)
                            .padding(vertical = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Aún no hay jugadores. ¡Agrega al primero!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = themeColors.textMuted
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        players.forEachIndexed { idx, name ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(themeColors.buttonSurface)
                                    .border(1.dp, themeColors.cardBorder, RoundedCornerShape(14.dp))
                                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(themeColors.accentSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = themeColors.accentContent
                                        )
                                    }
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = themeColors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!isReadOnlyRoomRoster) {
                                    IconButton(onClick = { onRemovePlayer(idx) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Quitar",
                                            tint = themeColors.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .height(54.dp)
                    .width(58.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(themeColors.buttonSurface)
                    .border(1.dp, themeColors.cardBorder, RoundedCornerShape(16.dp))
                    .clickable(onClick = onBackStep),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Atrás",
                    tint = themeColors.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                PreviaPrimaryButton(
                    text = "SIGUIENTE",
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    gradientColors = listOf(PreviaColors.Indigo, PreviaColors.Purple, themeColors.accent),
                    enabled = players.size >= 2,
                    onClick = onStartSubmissions
                )
            }
        }
    }
}

@Composable
private fun GuessWhoSubmitShieldStep(
    playerName: String,
    stepIndex: Int,
    totalPlayers: Int,
    onReady: () -> Unit
) {
    val themeColors = PreviaTheme.colors
    PreviaGlassCard(
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(26.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "JUGADOR $stepIndex DE $totalPlayers",
                style = MaterialTheme.typography.labelSmall,
                color = themeColors.accentContent
            )
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(themeColors.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = null,
                    tint = themeColors.accentContent,
                    modifier = Modifier.size(36.dp)
                )
            }
            Text(
                text = "Pasa el celular a",
                style = MaterialTheme.typography.bodyMedium,
                color = themeColors.textSecondary
            )
            Text(
                text = playerName,
                style = MaterialTheme.typography.displaySmall,
                color = themeColors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Nadie más mire la pantalla para que su personaje siga en secreto.",
                style = MaterialTheme.typography.bodyMedium,
                color = themeColors.textMuted,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            PreviaPrimaryButton(
                text = "LISTO, SOY ${playerName.uppercase()}",
                icon = Icons.Rounded.Person,
                gradientColors = listOf(PreviaColors.Indigo, PreviaColors.Purple),
                onClick = onReady
            )
        }
    }
}

@Composable
private fun GuessWhoSubmitEntryStep(
    playerName: String,
    stepIndex: Int,
    totalPlayers: Int,
    category: String?,
    value: String,
    errorMessage: String?,
    isLastPlayer: Boolean,
    onValueChanged: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val themeColors = PreviaTheme.colors
    PreviaGlassCard(
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Turno de $playerName",
                    style = MaterialTheme.typography.titleLarge,
                    color = themeColors.textPrimary
                )
                Text(
                    text = "$stepIndex / $totalPlayers",
                    style = MaterialTheme.typography.labelSmall,
                    color = themeColors.textMuted
                )
            }

            Text(
                text = "Escribe el personaje, persona u objeto que le tocará adivinar a otro jugador:",
                style = MaterialTheme.typography.bodyMedium,
                color = themeColors.textSecondary
            )

            if (category != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(themeColors.accentSoft)
                        .border(
                            1.dp,
                            themeColors.accentContent.copy(alpha = 0.35f),
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Category,
                        contentDescription = null,
                        tint = themeColors.accentContent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Categoría: $category",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.sp
                        ),
                        color = themeColors.accentContent
                    )
                }
            }

            OutlinedTextField(
                value = value,
                onValueChange = onValueChanged,
                placeholder = { Text("Ej. Goku, Messi, Una licuadora...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = themeColors.accent,
                    unfocusedBorderColor = themeColors.cardBorder,
                    focusedTextColor = themeColors.textPrimary,
                    unfocusedTextColor = themeColors.textPrimary
                )
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                    color = PreviaColors.Rose
                )
            }

            PreviaPrimaryButton(
                text = if (isLastPlayer) "¡COMENZAR Y CHOCOLATEAR!" else "GUARDAR Y PASAR",
                icon = if (isLastPlayer) Icons.Rounded.AutoAwesome else Icons.AutoMirrored.Rounded.ArrowForward,
                gradientColors = listOf(themeColors.accent, PreviaColors.Purple, PreviaColors.Indigo),
                onClick = onSubmit
            )
        }
    }
}

@Composable
private fun GuessWhoTurnPassStep(
    playerName: String,
    turnNumber: Int,
    totalTurns: Int,
    category: String?,
    useTimer: Boolean,
    timerSeconds: Int,
    onReady: () -> Unit
) {
    val themeColors = PreviaTheme.colors
    PreviaGlassCard(
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(26.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "TURNO $turnNumber DE $totalTurns",
                style = MaterialTheme.typography.labelSmall,
                color = themeColors.accentContent
            )
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(PreviaColors.Indigo, PreviaColors.Purple))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ScreenRotation,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }
            Text(
                text = if (turnNumber == 1) "¡Le toca primero a" else "Ahora es el turno de",
                style = MaterialTheme.typography.bodyMedium,
                color = themeColors.textSecondary
            )
            Text(
                text = playerName,
                style = MaterialTheme.typography.displaySmall,
                color = themeColors.textPrimary,
                textAlign = TextAlign.Center
            )
            if (category != null) {
                Text(
                    text = "Categoría: $category",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                    color = themeColors.accentContent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(themeColors.accentSoft)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
            Text(
                text = buildString {
                    append("Pásale el celular a $playerName. Cuando esté listo, deberá colocarlo echado en su frente y tocar la pantalla para revelar su personaje")
                    if (useTimer) append(" (${timerSeconds}s).") else append(".")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = themeColors.textMuted,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            PreviaPrimaryButton(
                text = "ESTOY LISTO",
                icon = Icons.Rounded.PlayArrow,
                gradientColors = listOf(themeColors.accent, PreviaColors.Purple, PreviaColors.Indigo),
                onClick = onReady
            )
        }
    }
}

/**
 * Pantalla intermedia en horizontal (rotada 90°) para mostrar Premio o Castigo tras deslizar o perder.
 */
@Composable
private fun OutcomeLandscapeOverlay(
    playerName: String,
    assignedPrompt: String,
    guessed: Boolean,
    outcomeText: String?,
    canRedirectGame: Boolean,
    isLastTurn: Boolean,
    onRedirectToGame: (PreviaScreen) -> Unit,
    onNext: () -> Unit
) {
    val density = LocalDensity.current
    val statusTopDp = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val navBottomDp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val swipeThresholdPx = with(density) { 105.dp.toPx() }

    val linkedGame = parseLinkedGameEntry(outcomeText)
    var dragX by remember(playerName, assignedPrompt, guessed) { mutableFloatStateOf(0f) }
    var dragY by remember(playerName, assignedPrompt, guessed) { mutableFloatStateOf(0f) }
    var nextTriggered by remember(playerName, assignedPrompt, guessed) { mutableStateOf(false) }

    val bgBrush = if (guessed) {
        Brush.linearGradient(listOf(Color(0xFF064E3B), Color(0xFF065F46), Color(0xFF09090B)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF7F1D1D), Color(0xFF450A0A), Color(0xFF09090B)))
    }
    val accentColor = if (guessed) PreviaColors.Emerald else PreviaColors.Rose

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .then(
                if (linkedGame == null) {
                    Modifier.clickable(enabled = !nextTriggered) {
                        nextTriggered = true
                        onNext()
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        val portraitW = maxWidth
        val portraitH = maxHeight

        Box(
            modifier = Modifier
                .requiredSize(width = portraitH, height = portraitW)
                .graphicsLayer { rotationZ = 90f }
                .then(
                    if (linkedGame == null) {
                        Modifier.pointerInput(playerName, assignedPrompt, guessed) {
                            detectDragGestures(
                                onDragEnd = {
                                    if (!nextTriggered && hypot(dragX, dragY) >= swipeThresholdPx) {
                                        nextTriggered = true
                                        onNext()
                                    } else {
                                        dragX = 0f
                                        dragY = 0f
                                    }
                                },
                                onDragCancel = {
                                    dragX = 0f
                                    dragY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragX += dragAmount.x
                                    dragY += dragAmount.y
                                    if (!nextTriggered && hypot(dragX, dragY) >= swipeThresholdPx * 1.25f) {
                                        nextTriggered = true
                                        onNext()
                                    }
                                }
                            )
                        }
                    } else {
                        Modifier
                    }
                )
                .padding(
                    start = statusTopDp + 20.dp,
                    end = navBottomDp + 20.dp,
                    top = 20.dp,
                    bottom = 20.dp
                )
        ) {
            Text(
                text = playerName.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.90f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.14f))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = when {
                        linkedGame != null -> Icons.Rounded.SportsEsports
                        guessed -> Icons.Rounded.EmojiEvents
                        else -> Icons.Rounded.WarningAmber
                    },
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(52.dp)
                )
                Text(
                    text = if (guessed) "¡PREMIO!" else "¡CASTIGO!",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Black
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                val bodyMsg = if (linkedGame != null) {
                    "¡Toca jugar ${linkedGame.displayName}!"
                } else {
                    outcomeText.orEmpty()
                }
                Text(
                    text = bodyMsg,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White.copy(alpha = 0.94f),
                    textAlign = TextAlign.Center
                )
                if (linkedGame != null) {
                    Text(
                        text = "¿Quieres redirigirte a ${linkedGame.displayName} ahora?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                }
                if (assignedPrompt.isNotBlank()) {
                    Text(
                        text = "Te había tocado: $assignedPrompt",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(if (linkedGame != null) 0.82f else 0.65f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (linkedGame != null && canRedirectGame) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                                .clickable(enabled = !nextTriggered) {
                                    nextTriggered = true
                                    onNext()
                                }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isLastTurn) "VER RESUMEN" else "SEGUIR AQUÍ",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.25f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(accentColor)
                                .clickable(enabled = !nextTriggered) {
                                    nextTriggered = true
                                    onRedirectToGame(linkedGame)
                                }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsEsports,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "IR A ${linkedGame.displayName.uppercase()}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(accentColor)
                            .clickable(enabled = !nextTriggered) {
                                nextTriggered = true
                                onNext()
                            }
                            .padding(vertical = 15.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isLastTurn) "VER RESUMEN" else "SIGUIENTE",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = "Toca o desliza para continuar",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }
        }
    }
}

/**
 * Pantalla completa rotada 90° (landscape) para sostener el celular echado en la frente.
 * No reinicia la Activity ni parpadea.
 */
@Composable
private fun ForeheadLandscapeOverlay(
    playerName: String,
    category: String?,
    prompt: String,
    isRevealed: Boolean,
    useTimer: Boolean,
    totalSeconds: Int,
    remainingMs: Long,
    timeExpired: Boolean,
    onReveal: () -> Unit,
    onMarkGuessed: () -> Unit,
    onMarkFailed: () -> Unit,
    onClose: () -> Unit
) {
    val density = LocalDensity.current
    val statusTopDp = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val navBottomDp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val swipeThresholdPx = with(density) { 105.dp.toPx() }

    var dragX by remember(prompt, isRevealed) { mutableFloatStateOf(0f) }
    var dragY by remember(prompt, isRevealed) { mutableFloatStateOf(0f) }
    var swipeTriggered by remember(prompt, isRevealed) { mutableStateOf(false) }

    val dragDistance = hypot(dragX, dragY)
    val swipeProgress = (dragDistance / swipeThresholdPx).coerceIn(0f, 1f)

    val totalMs = (totalSeconds.coerceAtLeast(1) * 1000L).toFloat()
    val tenPctThresholdMs = (totalMs * 0.10f).toLong()
    val showTenPctEffect = tenPctThresholdMs >= 10_000L

    val inCountdown321 = isRevealed && useTimer && !timeExpired && remainingMs in 1L..3000L
    val inLastTenSec = isRevealed && useTimer && !timeExpired && remainingMs in 1L..10_000L
    val inLastTenPercent = showTenPctEffect && isRevealed && useTimer && !timeExpired && remainingMs <= tenPctThresholdMs

    val bgBrush = when {
        !isRevealed -> Brush.linearGradient(listOf(Color(0xFF1E1B4B), Color(0xFF3B0764), Color(0xFF09090B)))
        timeExpired -> Brush.linearGradient(listOf(Color(0xFF991B1B), Color(0xFF450A0A), Color(0xFF18181B)))
        else -> Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF09090B)))
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .then(
                when {
                    !isRevealed -> Modifier.clickable(onClick = onReveal)
                    timeExpired -> Modifier.clickable(onClick = onMarkFailed)
                    else -> Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        val portraitW = maxWidth
        val portraitH = maxHeight

        Box(
            modifier = Modifier
                .requiredSize(width = portraitH, height = portraitW)
                .graphicsLayer { rotationZ = 90f }
                .then(
                    if (isRevealed && !timeExpired && !swipeTriggered) {
                        Modifier.pointerInput(prompt, isRevealed) {
                            detectDragGestures(
                                onDragEnd = {
                                    if (!swipeTriggered && hypot(dragX, dragY) >= swipeThresholdPx) {
                                        swipeTriggered = true
                                        onMarkGuessed()
                                    } else {
                                        dragX = 0f
                                        dragY = 0f
                                    }
                                },
                                onDragCancel = {
                                    dragX = 0f
                                    dragY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragX += dragAmount.x
                                    dragY += dragAmount.y
                                    if (!swipeTriggered && hypot(dragX, dragY) >= swipeThresholdPx * 1.25f) {
                                        swipeTriggered = true
                                        onMarkGuessed()
                                    }
                                }
                            )
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            if (isRevealed && !timeExpired && swipeProgress > 0.02f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PreviaColors.Emerald.copy(alpha = 0.38f * swipeProgress))
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = statusTopDp + 18.dp,
                        end = navBottomDp + 18.dp,
                        top = 18.dp,
                        bottom = 18.dp
                    )
            ) {
                Row(
                    modifier = Modifier.align(Alignment.TopStart),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = playerName.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.90f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                    if (category != null) {
                        Text(
                            text = category,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF67E8F9),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(PreviaColors.Cyan.copy(alpha = 0.18f))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                if (isRevealed && useTimer && !timeExpired && !inCountdown321) {
                    val displaySeconds = ceil(remainingMs / 1000.0).toInt().coerceAtLeast(0)
                    val mins = displaySeconds / 60
                    val secs = displaySeconds % 60
                    val timeLabel = String.format("%d:%02d", mins, secs)

                    val tenSecUrgency = if (inLastTenSec) {
                        (1f - (remainingMs.toFloat() / 10_000f)).coerceIn(0f, 1f)
                    } else 0f
                    val subSecondPulse = if (inLastTenSec) {
                        val frac = (remainingMs % 1000L) / 1000f
                        (frac * frac) * 0.12f
                    } else 0f

                    val timerScale = when {
                        inLastTenSec -> 1.20f + tenSecUrgency * 0.56f + subSecondPulse
                        inLastTenPercent -> 1.15f
                        else -> 1.0f
                    }
                    val timerColor = when {
                        inLastTenSec -> lerp(Color(0xFFFBBF24), Color(0xFFFF3B30), tenSecUrgency)
                        inLastTenPercent -> Color(0xFFFCD34D)
                        else -> Color.White
                    }
                    val timerBg = when {
                        inLastTenSec -> lerp(
                            Color(0xFFF59E0B).copy(alpha = 0.25f),
                            Color(0xFFDC2626).copy(alpha = 0.48f),
                            tenSecUrgency
                        )
                        inLastTenPercent -> Color(0xFFF59E0B).copy(alpha = 0.22f)
                        else -> Color.White.copy(alpha = 0.16f)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .graphicsLayer {
                                scaleX = timerScale
                                scaleY = timerScale
                            }
                            .clip(RoundedCornerShape(50))
                            .background(timerBg)
                            .border(
                                width = if (inLastTenSec) 1.5.dp else 1.dp,
                                color = timerColor.copy(alpha = if (inLastTenSec) 0.75f else 0.25f),
                                shape = RoundedCornerShape(50)
                            )
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = timerColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Black
                            ),
                            color = timerColor
                        )
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.TopEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isRevealed && !useTimer) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(PreviaColors.Rose.copy(alpha = 0.24f))
                                .border(1.dp, PreviaColors.Rose.copy(alpha = 0.5f), RoundedCornerShape(50))
                                .clickable(onClick = onMarkFailed)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Me rindo",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                                color = Color(0xFFFCA5A5)
                            )
                        }
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Salir",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (!isRevealed) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = Color(0xFFF0ABFC),
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "PONTE EL CELULAR EN LA FRENTE",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Cuando todos puedan ver la pantalla, toca en cualquier lugar para revelar",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        SwipeToGuessHintAnimation()
                    }
                } else {
                    val promptSize = when {
                        prompt.length <= 10 -> 68.sp
                        prompt.length <= 18 -> 52.sp
                        prompt.length <= 28 -> 40.sp
                        else -> 32.sp
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset {
                                IntOffset(
                                    x = (dragX * 0.45f).roundToInt(),
                                    y = (dragY * 0.45f).roundToInt()
                                )
                            }
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = promptSize,
                                lineHeight = (promptSize.value * 1.12f).sp,
                                fontWeight = FontWeight.Black
                            ),
                            color = Color.White.copy(alpha = if (inCountdown321 || timeExpired) 0.16f else 1f),
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (swipeProgress > 0.12f && !timeExpired) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(PreviaColors.Emerald.copy(alpha = 0.25f + 0.65f * swipeProgress))
                                    .padding(horizontal = 16.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (swipeProgress >= 0.9f) "¡SUELTA PARA CONFIRMAR!" else "¡ADIVINÓ!",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    if (!inCountdown321 && !timeExpired && swipeProgress < 0.12f) {
                        Text(
                            text = "Desliza hacia cualquier lado si adivinaste",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }

            // Flash 3, 2, 1 (uno por cada segundo final) y luego ¡PERDISTE!
            if (inCountdown321) {
                val flashDigit = when {
                    remainingMs > 2000L -> "3"
                    remainingMs > 1000L -> "2"
                    else -> "1"
                }
                val beatPhase = ((remainingMs - 1L) % 1000L) / 1000f
                val flashAlpha = 0.25f + 0.58f * beatPhase
                val digitScale = 0.94f + 0.48f * beatPhase

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFDC2626).copy(alpha = flashAlpha)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = flashDigit,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 148.sp,
                            fontWeight = FontWeight.Black
                        ),
                        color = Color.White,
                        modifier = Modifier.graphicsLayer {
                            scaleX = digitScale
                            scaleY = digitScale
                        }
                    )
                }
            } else if (timeExpired) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFDC2626).copy(alpha = 0.92f))
                        .clickable(onClick = onMarkFailed),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Text(
                            text = "¡PERDISTE!",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 72.sp,
                                fontWeight = FontWeight.Black
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Se acabó el tiempo",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.92f),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Te había tocado: $prompt",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Toca o desliza para ir al castigo",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeToGuessHintAnimation() {
    val infiniteTransition = rememberInfiniteTransition(label = "swipeHint")
    val slideOffset by infiniteTransition.animateFloat(
        initialValue = -30f,
        targetValue = 30f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "swipeOffset"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "swipeGlow"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, PreviaColors.Emerald.copy(alpha = 0.35f + 0.35f * glowAlpha), RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .width(86.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(50))
                .background(PreviaColors.Emerald.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = null,
                    tint = Color(0xFF6EE7B7).copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp)
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = Color(0xFF6EE7B7).copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Box(
                modifier = Modifier
                    .offset(x = slideOffset.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(PreviaColors.Emerald),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Swipe,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Column {
            Text(
                text = "¿Adivinaste?",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF6EE7B7)
            )
            Text(
                text = "Desliza hacia cualquier lado",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun GuessWhoSummaryStep(
    assignments: List<GuessWhoTurnAssignment>,
    impossibleDraw: Boolean,
    allowSelfOnConflict: Boolean,
    canControl: Boolean = true,
    returnTarget: PreviaScreen? = null,
    onReturnToOriginGame: () -> Unit = {},
    onEnableFreeSwapAndRetry: () -> Unit,
    onPlayAgainSamePlayers: () -> Unit,
    onBackToSetup: () -> Unit
) {
    val themeColors = PreviaTheme.colors

    if (impossibleDraw) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PreviaGlassCard(
                shape = RoundedCornerShape(24.dp),
                borderColor = PreviaColors.Rose.copy(alpha = 0.55f),
                contentPadding = PaddingValues(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(PreviaColors.Rose.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = PreviaColors.Rose,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Text(
                        text = "Juego imposible de repartir",
                        style = MaterialTheme.typography.headlineMedium,
                        color = themeColors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Con las opciones escritas no hay forma de repartir sin que a alguien le toque lo que escribió o una opción bloqueada (por ejemplo, todos pusieron lo mismo).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = themeColors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (canControl) {
                if (!allowSelfOnConflict) {
                    PreviaPrimaryButton(
                        text = "ACTIVAR INTERCAMBIO LIBRE Y REINTENTAR",
                        icon = Icons.Rounded.Shuffle,
                        gradientColors = listOf(PreviaColors.Amber, PreviaColors.Orange),
                        onClick = onEnableFreeSwapAndRetry
                    )
                }

                PreviaPrimaryButton(
                    text = "VOLVER A ESCRIBIR OPCIONES",
                    icon = Icons.Rounded.Refresh,
                    gradientColors = listOf(themeColors.accent, PreviaColors.Purple, PreviaColors.Indigo),
                    onClick = onPlayAgainSamePlayers
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(themeColors.buttonSurface)
                        .border(1.dp, themeColors.cardBorder, RoundedCornerShape(16.dp))
                        .clickable(onClick = onBackToSetup)
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cambiar configuración",
                        style = MaterialTheme.typography.labelLarge,
                        color = themeColors.textPrimary
                    )
                }
            } else {
                Text(
                    text = "Esperando al anfitrión para reintentar...",
                    style = MaterialTheme.typography.bodySmall,
                    color = themeColors.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        return
    }

    val sortedAssignments = remember(assignments) {
        assignments.sortedWith(
            compareBy<GuessWhoTurnAssignment> { if (it.guessed == true) 0 else 1 }
                .thenBy { it.elapsedMs ?: Long.MAX_VALUE }
        )
    }
    val winners = sortedAssignments.count { it.guessed == true }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PreviaGlassCard(
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "¡Ronda Terminada!",
                    style = MaterialTheme.typography.headlineMedium,
                    color = themeColors.textPrimary
                )
                Text(
                    text = "$winners de ${sortedAssignments.size} adivinaron su personaje",
                    style = MaterialTheme.typography.bodyMedium,
                    color = themeColors.textSecondary
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            sortedAssignments.forEachIndexed { rankIdx, item ->
                val ok = item.guessed == true
                val statusColor = if (ok) PreviaColors.Emerald else PreviaColors.Rose
                val timeText = item.elapsedMs?.let { ms ->
                    val totalSec = ms / 1000.0
                    if (totalSec < 60.0) String.format("%.1fs", totalSec)
                    else {
                        val m = (ms / 60_000L).toInt()
                        val s = ((ms % 60_000L) / 1000.0)
                        String.format("%dm %.1fs", m, s)
                    }
                }
                PreviaGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    borderColor = statusColor.copy(alpha = 0.45f),
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "#${rankIdx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ok) PreviaColors.Amber else themeColors.textMuted
                                )
                                Text(
                                    text = item.player,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = themeColors.textPrimary
                                )
                                if (ok && timeText != null) {
                                    Text(
                                        text = timeText,
                                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                        color = PreviaColors.Cyan,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(PreviaColors.Cyan.copy(alpha = 0.16f))
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Le tocó: \"${item.assignedPrompt}\"",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = themeColors.accentContent
                            )
                            Text(
                                text = "Escrito por ${item.writtenBy}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = 0.sp
                                ),
                                color = themeColors.textMuted
                            )
                            if (item.rewardOrPenalty != null) {
                                Spacer(Modifier.height(4.dp))
                                val formattedOutcome = formatPoolEntryLabel(item.rewardOrPenalty)
                                Text(
                                    text = if (ok) "Premio: $formattedOutcome" else "Castigo: $formattedOutcome",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (ok) PreviaColors.Emerald else PreviaColors.Amber
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(statusColor.copy(alpha = 0.16f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (ok) "Adivinó" else "Falló",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                color = statusColor
                            )
                        }
                    }
                }
            }
        }

        if (returnTarget != null && canControl) {
            PreviaPrimaryButton(
                text = "VOLVER A ${returnTarget.displayName.uppercase()}",
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                gradientColors = listOf(PreviaColors.Cyan, PreviaColors.Blue),
                onClick = onReturnToOriginGame
            )
        }

        if (canControl) {
            PreviaPrimaryButton(
                text = "NUEVA RONDA (MISMOS JUGADORES)",
                icon = Icons.Rounded.Refresh,
                gradientColors = listOf(themeColors.accent, PreviaColors.Purple, PreviaColors.Indigo),
                onClick = onPlayAgainSamePlayers
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(themeColors.buttonSurface)
                    .border(1.dp, themeColors.cardBorder, RoundedCornerShape(16.dp))
                    .clickable(onClick = onBackToSetup)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Cambiar configuración o jugadores",
                    style = MaterialTheme.typography.labelLarge,
                    color = themeColors.textPrimary
                )
            }
        } else {
            PreviaGlassCard(
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Esperando a que el anfitrión decida el siguiente paso...",
                    style = MaterialTheme.typography.bodySmall,
                    color = themeColors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun GuessWhoShufflingStep(
    previewName: String
) {
    PreviaGlassCard(
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(28.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(PreviaTheme.colors.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    tint = PreviaTheme.colors.accentContent,
                    modifier = Modifier.size(36.dp)
                )
            }
            Text(
                text = "Chocolateando turnos...",
                style = MaterialTheme.typography.titleLarge,
                color = PreviaTheme.colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = previewName.ifBlank { "..." },
                style = MaterialTheme.typography.displaySmall,
                color = PreviaTheme.colors.accentContent,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Mezclando opciones sin repetir y asegurando que a nadie le toque la suya.",
                style = MaterialTheme.typography.bodyMedium,
                color = PreviaTheme.colors.textMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

// =================================================================================================
// ADIVINA QUIÉN — MODO MULTIJUGADOR EN TIEMPO REAL
// =================================================================================================

@Composable
private fun MultiplayerGuessWhoScreen(
    roomState: RoomState,
    onFullscreenChanged: (Boolean) -> Unit,
    onBack: () -> Unit,
    backLabel: String?,
    returnTarget: PreviaScreen?,
    onReturnToOriginGame: () -> Unit,
    onNavigateToGame: (PreviaScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val gw = roomState.guessWhoState
    val cfg = gw.config
    val isOwner = roomState.isOwner
    val localPlayers = roomState.localPlayers
    val activeTurn = gw.activeAssignment
    val isMyTurn = activeTurn != null && roomState.isPlayerOnThisDevice(activeTurn.playerId)

    // Inputs locales para edición en Setup (solo Owner)
    var customTimerInput by remember(cfg.timerSeconds) { mutableStateOf(cfg.timerSeconds.toString()) }
    var newPenaltyInput by remember { mutableStateOf("") }
    var penaltyError by remember { mutableStateOf<String?>(null) }
    var newRewardInput by remember { mutableStateOf("") }
    var rewardError by remember { mutableStateOf<String?>(null) }

    // Input local para escribir personaje en SUBMIT_AND_READY (soporta 1 o varios jugadores en el mismo celular)
    var myPromptText by remember(gw.phase, gw.shuffleNonce) { mutableStateOf("") }
    var editingMyPrompt by remember(gw.phase, gw.shuffleNonce) { mutableStateOf(true) }
    var unlockedLocalSubmitterId by remember(gw.phase, gw.shuffleNonce) { mutableStateOf<String?>(null) }
    var editingLocalPlayerId by remember(gw.phase, gw.shuffleNonce) { mutableStateOf<String?>(null) }
    var handoffConfirmedForTurn by remember(gw.shuffleNonce) { mutableIntStateOf(-1) }

    // Animación de chocolateo
    var shufflePreviewName by remember { mutableStateOf("") }
    LaunchedEffect(gw.phase, gw.shuffleNonce) {
        if (gw.phase == RoomGuessWhoPhase.SHUFFLING) {
            val names = roomState.players.map { it.name }.ifEmpty { listOf("...") }
            repeat(16) { step ->
                shufflePreviewName = names[step % names.size]
                DiceSoundPlayer.playTick()
                delay(75L + step * 6L)
            }
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            DiceSoundPlayer.playResultChime(isCrit = true, isFumble = false)
        }
    }

    // Cronómetro local sincronizado cuando entra a TURN_ACTIVE
    var remainingMs by remember(gw.currentTurnIndex, cfg.timerSeconds) {
        mutableLongStateOf(cfg.timerSeconds * 1000L)
    }
    var timeExpired by remember(gw.currentTurnIndex, gw.phase) { mutableStateOf(false) }

    LaunchedEffect(gw.phase, gw.currentTurnIndex, gw.turnStartedElapsedMs, cfg.useTimer, cfg.timerSeconds) {
        if (gw.phase == RoomGuessWhoPhase.TURN_ACTIVE && cfg.useTimer) {
            val totalMs = cfg.timerSeconds * 1000L
            remainingMs = totalMs
            timeExpired = false
            val startAt = SystemClock.elapsedRealtime()
            var tenPctPlayed = false
            var lastTenSecTick = 11
            var lastCountdownStep = 4

            while (remainingMs > 0L) {
                delay(40L)
                val elapsed = SystemClock.elapsedRealtime() - startAt
                val next = (totalMs - elapsed).coerceAtLeast(0L)
                remainingMs = next

                if (isMyTurn) {
                    val tenPctThresholdMs = (totalMs * 0.10f).toLong()
                    val showTenPctEffect = tenPctThresholdMs >= 10_000L
                    if (showTenPctEffect && !tenPctPlayed && next <= tenPctThresholdMs && next > 3000L) {
                        tenPctPlayed = true
                        DiceSoundPlayer.playTenPercentWarning()
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    val secCeil = ceil(next / 1000.0).toInt()
                    if (next in 3001L..10_000L && secCeil in 4..10 && secCeil < lastTenSecTick) {
                        lastTenSecTick = secCeil
                        DiceSoundPlayer.playTenSecondTick(secCeil)
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    if (next in 1L..3000L) {
                        val step = when {
                            next > 2000L -> 3
                            next > 1000L -> 2
                            else -> 1
                        }
                        if (step < lastCountdownStep) {
                            lastCountdownStep = step
                            DiceSoundPlayer.playCountdownBeat(step)
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                }
            }
            timeExpired = true
            if (isMyTurn) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                DiceSoundPlayer.playTimeUpHorn()
            }
        } else {
            remainingMs = cfg.timerSeconds * 1000L
            timeExpired = false
        }
    }

    val needsLocalTurnHandoff = isMyTurn &&
        localPlayers.size > 1 &&
        gw.phase == RoomGuessWhoPhase.TURN_READY &&
        handoffConfirmedForTurn != gw.currentTurnIndex

    val isFullscreen = isMyTurn && !needsLocalTurnHandoff && (
        gw.phase == RoomGuessWhoPhase.TURN_READY ||
            gw.phase == RoomGuessWhoPhase.TURN_ACTIVE ||
            gw.phase == RoomGuessWhoPhase.OUTCOME
        )

    LaunchedEffect(isFullscreen) {
        onFullscreenChanged(isFullscreen)
    }
    DisposableEffect(Unit) {
        onDispose { onFullscreenChanged(false) }
    }

    if (isFullscreen) {
        val turn = activeTurn ?: return
        if (gw.phase == RoomGuessWhoPhase.OUTCOME) {
            OutcomeLandscapeOverlay(
                playerName = turn.playerName,
                assignedPrompt = gw.pendingOutcomePrompt.ifBlank { turn.assignedPrompt },
                guessed = gw.pendingOutcomeGuessed == true,
                outcomeText = gw.pendingOutcomeText,
                canRedirectGame = isOwner,
                isLastTurn = gw.currentTurnIndex + 1 >= gw.assignments.size,
                onRedirectToGame = { target ->
                    onFullscreenChanged(false)
                    onNavigateToGame(target)
                },
                onNext = { RoomManager.nextGuessWhoTurn() }
            )
        } else {
            ForeheadLandscapeOverlay(
                playerName = turn.playerName,
                category = if (cfg.useCategory) cfg.categoryText.trim().ifBlank { null } else null,
                prompt = turn.assignedPrompt,
                isRevealed = gw.phase == RoomGuessWhoPhase.TURN_ACTIVE,
                useTimer = cfg.useTimer,
                totalSeconds = cfg.timerSeconds,
                remainingMs = remainingMs,
                timeExpired = timeExpired,
                onReveal = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    DiceSoundPlayer.playRevealCue()
                    RoomManager.revealGuessWhoTurn()
                },
                onMarkGuessed = { RoomManager.finishGuessWhoTurn(true) },
                onMarkFailed = { RoomManager.finishGuessWhoTurn(false) },
                onClose = {
                    if (isOwner) RoomManager.restartGuessWhoNewRound(backToSetup = true)
                }
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PreviaGameTopBar(onBack = onBack, backLabel = backLabel) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(PreviaTheme.colors.accentSoft)
                    .border(1.dp, PreviaTheme.colors.accentContent.copy(alpha = 0.3f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonSearch,
                    contentDescription = null,
                    tint = PreviaTheme.colors.accentContent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Sala ${roomState.roomCode}",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                    color = PreviaTheme.colors.accentContent
                )
            }
        }

        when (gw.phase) {
            RoomGuessWhoPhase.SETUP -> {
                if (isOwner) {
                    if (roomState.players.size < 2) {
                        PreviaGlassCard(
                            shape = RoundedCornerShape(18.dp),
                            borderColor = PreviaColors.Amber.copy(alpha = 0.55f),
                            contentPadding = PaddingValues(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Se necesitan al menos 2 jugadores conectados en la sala para crear la partida (actualmente: ${roomState.players.size}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = PreviaColors.Amber
                            )
                        }
                    }
                    GuessWhoSetupStep(
                        useCategory = cfg.useCategory,
                        categoryText = cfg.categoryText,
                        useTimer = cfg.useTimer,
                        timerSeconds = cfg.timerSeconds,
                        customTimerInput = customTimerInput,
                        allowDuplicates = cfg.allowDuplicates,
                        allowSelfOnConflict = cfg.allowSelfOnConflict,
                        usePenalties = cfg.usePenalties,
                        penalties = cfg.penalties,
                        newPenaltyInput = newPenaltyInput,
                        penaltyError = penaltyError,
                        useRewards = cfg.useRewards,
                        rewards = cfg.rewards,
                        newRewardInput = newRewardInput,
                        rewardError = rewardError,
                        onUseCategoryChanged = { RoomManager.updateGuessWhoConfig(cfg.copy(useCategory = it)) },
                        onCategoryChanged = { RoomManager.updateGuessWhoConfig(cfg.copy(categoryText = it)) },
                        onUseTimerChanged = { RoomManager.updateGuessWhoConfig(cfg.copy(useTimer = it)) },
                        onTimerSecondsChanged = { sec ->
                            customTimerInput = sec.toString()
                            RoomManager.updateGuessWhoConfig(cfg.copy(timerSeconds = sec))
                        },
                        onCustomTimerInputChanged = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(3)
                            customTimerInput = digits
                            val parsed = digits.toIntOrNull()
                            if (parsed != null && parsed in 10..600) {
                                RoomManager.updateGuessWhoConfig(cfg.copy(timerSeconds = parsed))
                            }
                        },
                        onAllowDuplicatesChanged = { RoomManager.updateGuessWhoConfig(cfg.copy(allowDuplicates = it)) },
                        onAllowSelfOnConflictChanged = { RoomManager.updateGuessWhoConfig(cfg.copy(allowSelfOnConflict = it)) },
                        onUsePenaltiesChanged = { RoomManager.updateGuessWhoConfig(cfg.copy(usePenalties = it)) },
                        onNewPenaltyInputChanged = {
                            newPenaltyInput = it
                            penaltyError = null
                        },
                        onAddPenalty = {
                            val trimmed = newPenaltyInput.trim()
                            if (trimmed.isEmpty()) {
                                penaltyError = "Escribe un castigo para agregar."
                            } else {
                                RoomManager.updateGuessWhoConfig(cfg.copy(penalties = cfg.penalties + trimmed))
                                newPenaltyInput = ""
                                penaltyError = null
                            }
                        },
                        onRemovePenalty = { idx ->
                            if (idx in cfg.penalties.indices) {
                                RoomManager.updateGuessWhoConfig(
                                    cfg.copy(penalties = cfg.penalties.filterIndexed { i, _ -> i != idx })
                                )
                            }
                        },
                        onAddLinkedPenaltyGame = { target ->
                            val encoded = encodeLinkedGameEntry(target)
                            if (encoded !in cfg.penalties) {
                                RoomManager.updateGuessWhoConfig(cfg.copy(penalties = cfg.penalties + encoded))
                            }
                            penaltyError = null
                        },
                        onUseRewardsChanged = { RoomManager.updateGuessWhoConfig(cfg.copy(useRewards = it)) },
                        onNewRewardInputChanged = {
                            newRewardInput = it
                            rewardError = null
                        },
                        onAddReward = {
                            val trimmed = newRewardInput.trim()
                            if (trimmed.isEmpty()) {
                                rewardError = "Escribe un premio para agregar."
                            } else {
                                RoomManager.updateGuessWhoConfig(cfg.copy(rewards = cfg.rewards + trimmed))
                                newRewardInput = ""
                                rewardError = null
                            }
                        },
                        onRemoveReward = { idx ->
                            if (idx in cfg.rewards.indices) {
                                RoomManager.updateGuessWhoConfig(
                                    cfg.copy(rewards = cfg.rewards.filterIndexed { i, _ -> i != idx })
                                )
                            }
                        },
                        onAddLinkedRewardGame = { target ->
                            val encoded = encodeLinkedGameEntry(target)
                            if (encoded !in cfg.rewards) {
                                RoomManager.updateGuessWhoConfig(cfg.copy(rewards = cfg.rewards + encoded))
                            }
                            rewardError = null
                        },
                        nextButtonText = "CREAR PARTIDA (${roomState.players.size} JUGADORES)",
                        nextEnabled = roomState.players.size >= 2,
                        onNext = { RoomManager.openGuessWhoSubmissions() }
                    )
                } else {
                    MultiplayerGuestWaitingSetupCard(
                        config = cfg,
                        players = roomState.players
                    )
                }
            }

            RoomGuessWhoPhase.SUBMIT_AND_READY -> {
                val allReady = roomState.players.size >= 2 && roomState.players.all { p ->
                    p.id in gw.submittedPlayerIds && p.id in gw.readyPlayerIds
                }

                if (localPlayers.size > 1) {
                    val pendingSubmitter = localPlayers.firstOrNull { it.id !in gw.submittedPlayerIds }
                    val activeSubmitter = localPlayers.firstOrNull { it.id == editingLocalPlayerId } ?: pendingSubmitter
                    val allLocalSubmitted = localPlayers.all { it.id in gw.submittedPlayerIds }
                    val allLocalReady = allLocalSubmitted && localPlayers.all { it.id in gw.readyPlayerIds }

                    MultiplayerSubmitAndReadyStep(
                        category = if (cfg.useCategory) cfg.categoryText.trim().ifBlank { null } else null,
                        players = roomState.players,
                        localPlayerId = roomState.localPlayerId,
                        localPlayerIds = roomState.localPlayerIds,
                        activeSubmitterName = activeSubmitter?.name,
                        needsShieldUnlock = activeSubmitter != null && unlockedLocalSubmitterId != activeSubmitter.id,
                        submittedPlayerIds = gw.submittedPlayerIds,
                        readyPlayerIds = gw.readyPlayerIds,
                        myPromptText = myPromptText,
                        hasSubmitted = allLocalSubmitted,
                        isEditingPrompt = activeSubmitter != null,
                        isReady = allLocalReady,
                        submitError = gw.localSubmitError,
                        isOwner = isOwner,
                        allReady = allReady,
                        onUnlockShield = {
                            if (activeSubmitter != null) {
                                myPromptText = ""
                                RoomManager.clearGuessWhoLocalError()
                                unlockedLocalSubmitterId = activeSubmitter.id
                            }
                        },
                        onPromptChanged = {
                            myPromptText = it
                            RoomManager.clearGuessWhoLocalError()
                        },
                        onSubmitPrompt = {
                            val targetId = activeSubmitter?.id ?: roomState.localPlayerId
                            RoomManager.submitGuessWhoPrompt(myPromptText, playerId = targetId)
                            if (myPromptText.trim().isNotEmpty()) {
                                myPromptText = ""
                                unlockedLocalSubmitterId = null
                                editingLocalPlayerId = null
                            }
                        },
                        onEditPromptAgain = {
                            val firstLocal = localPlayers.firstOrNull()
                            if (firstLocal != null) {
                                editingLocalPlayerId = firstLocal.id
                                unlockedLocalSubmitterId = null
                                myPromptText = ""
                                localPlayers.forEach { lp ->
                                    if (lp.id in gw.readyPlayerIds) {
                                        RoomManager.toggleGuessWhoReady(false, playerId = lp.id)
                                    }
                                }
                            }
                        },
                        onToggleReady = {
                            val nextReady = !allLocalReady
                            localPlayers.forEach { lp ->
                                RoomManager.toggleGuessWhoReady(nextReady, playerId = lp.id)
                            }
                        },
                        onStartShuffle = { RoomManager.startGuessWhoShuffle() }
                    )
                } else {
                    val hasSubmitted = roomState.localPlayerId in gw.submittedPlayerIds
                    val isReady = roomState.localPlayerId in gw.readyPlayerIds

                    MultiplayerSubmitAndReadyStep(
                        category = if (cfg.useCategory) cfg.categoryText.trim().ifBlank { null } else null,
                        players = roomState.players,
                        localPlayerId = roomState.localPlayerId,
                        localPlayerIds = roomState.localPlayerIds,
                        activeSubmitterName = null,
                        needsShieldUnlock = false,
                        submittedPlayerIds = gw.submittedPlayerIds,
                        readyPlayerIds = gw.readyPlayerIds,
                        myPromptText = myPromptText,
                        hasSubmitted = hasSubmitted,
                        isEditingPrompt = !hasSubmitted || editingMyPrompt,
                        isReady = isReady,
                        submitError = gw.localSubmitError,
                        isOwner = isOwner,
                        allReady = allReady,
                        onUnlockShield = {},
                        onPromptChanged = {
                            myPromptText = it
                            RoomManager.clearGuessWhoLocalError()
                        },
                        onSubmitPrompt = {
                            RoomManager.submitGuessWhoPrompt(myPromptText)
                            if (myPromptText.trim().isNotEmpty()) {
                                editingMyPrompt = false
                            }
                        },
                        onEditPromptAgain = {
                            editingMyPrompt = true
                            if (isReady) RoomManager.toggleGuessWhoReady(false)
                        },
                        onToggleReady = { RoomManager.toggleGuessWhoReady(!isReady) },
                        onStartShuffle = { RoomManager.startGuessWhoShuffle() }
                    )
                }
            }

            RoomGuessWhoPhase.SHUFFLING -> {
                GuessWhoShufflingStep(previewName = shufflePreviewName)
            }

            RoomGuessWhoPhase.TURN_READY, RoomGuessWhoPhase.TURN_ACTIVE -> {
                if (activeTurn != null) {
                    if (needsLocalTurnHandoff) {
                        GuessWhoTurnPassStep(
                            playerName = activeTurn.playerName,
                            turnNumber = gw.currentTurnIndex + 1,
                            totalTurns = gw.assignments.size,
                            category = if (cfg.useCategory) cfg.categoryText.trim().ifBlank { null } else null,
                            useTimer = cfg.useTimer,
                            timerSeconds = cfg.timerSeconds,
                            onReady = {
                                handoffConfirmedForTurn = gw.currentTurnIndex
                            }
                        )
                    } else {
                        MultiplayerSpectatorTurnStep(
                            assignment = activeTurn,
                            turnIndex = gw.currentTurnIndex,
                            totalTurns = gw.assignments.size,
                            category = if (cfg.useCategory) cfg.categoryText.trim().ifBlank { null } else null,
                            isActive = gw.phase == RoomGuessWhoPhase.TURN_ACTIVE,
                            useTimer = cfg.useTimer,
                            remainingMs = remainingMs,
                            timeExpired = timeExpired,
                            isOwner = isOwner,
                            onOwnerMarkGuessed = { RoomManager.finishGuessWhoTurn(true) },
                            onOwnerMarkFailed = { RoomManager.finishGuessWhoTurn(false) }
                        )
                    }
                }
            }

            RoomGuessWhoPhase.OUTCOME -> {
                if (activeTurn != null) {
                    MultiplayerSpectatorOutcomeStep(
                        playerName = activeTurn.playerName,
                        assignedPrompt = gw.pendingOutcomePrompt.ifBlank { activeTurn.assignedPrompt },
                        guessed = gw.pendingOutcomeGuessed == true,
                        outcomeText = gw.pendingOutcomeText,
                        isOwner = isOwner,
                        isLastTurn = gw.currentTurnIndex + 1 >= gw.assignments.size,
                        onNavigateToGame = onNavigateToGame,
                        onOwnerNext = { RoomManager.nextGuessWhoTurn() }
                    )
                }
            }

            RoomGuessWhoPhase.IMPOSSIBLE -> {
                GuessWhoSummaryStep(
                    assignments = emptyList(),
                    impossibleDraw = true,
                    allowSelfOnConflict = cfg.allowSelfOnConflict,
                    canControl = isOwner,
                    returnTarget = returnTarget,
                    onReturnToOriginGame = onReturnToOriginGame,
                    onEnableFreeSwapAndRetry = { RoomManager.enableSelfOnConflictAndReshuffle() },
                    onPlayAgainSamePlayers = { RoomManager.restartGuessWhoNewRound(backToSetup = false) },
                    onBackToSetup = { RoomManager.restartGuessWhoNewRound(backToSetup = true) }
                )
            }

            RoomGuessWhoPhase.SUMMARY -> {
                val localAssignments = gw.assignments.map { a ->
                    GuessWhoTurnAssignment(
                        player = a.playerName,
                        assignedPrompt = a.assignedPrompt,
                        writtenBy = a.writtenByName,
                        guessed = a.guessed,
                        elapsedMs = a.elapsedMs,
                        rewardOrPenalty = a.rewardOrPenalty
                    )
                }
                GuessWhoSummaryStep(
                    assignments = localAssignments,
                    impossibleDraw = false,
                    allowSelfOnConflict = cfg.allowSelfOnConflict,
                    canControl = isOwner,
                    returnTarget = returnTarget,
                    onReturnToOriginGame = onReturnToOriginGame,
                    onEnableFreeSwapAndRetry = {},
                    onPlayAgainSamePlayers = { RoomManager.restartGuessWhoNewRound(backToSetup = false) },
                    onBackToSetup = { RoomManager.restartGuessWhoNewRound(backToSetup = true) }
                )
            }
        }
    }
}

@Composable
private fun MultiplayerGuestWaitingSetupCard(
    config: RoomGuessWhoConfig,
    players: List<RoomPlayer>
) {
    val themeColors = PreviaTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PreviaGlassCard(
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    color = themeColors.accent,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = "Creando partida...",
                    style = MaterialTheme.typography.headlineMedium,
                    color = themeColors.textPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "El anfitrión está eligiendo las reglas. En cuanto cree la partida, podrás escribir tu personaje.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = themeColors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        PreviaGlassCard(
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ESPECIFICACIONES EN VIVO",
                    style = MaterialTheme.typography.labelSmall,
                    color = themeColors.accentContent
                )
                SpecSummaryRow(
                    label = "Categoría",
                    value = if (config.useCategory) config.categoryText.ifBlank { "Personalizada" } else "Libre"
                )
                SpecSummaryRow(
                    label = "Tiempo límite",
                    value = if (config.useTimer) "${config.timerSeconds} segundos" else "Sin límite"
                )
                SpecSummaryRow(
                    label = "Opciones repetidas",
                    value = if (config.allowDuplicates) "Permitidas" else "No permitidas"
                )
                SpecSummaryRow(
                    label = "Intercambio libre en conflicto",
                    value = if (config.allowSelfOnConflict) "Activado" else "Desactivado"
                )
                SpecSummaryRow(
                    label = "Castigos",
                    value = if (config.usePenalties && config.penalties.isNotEmpty()) {
                        "${config.penalties.size} configurados"
                    } else "Sin castigos"
                )
                SpecSummaryRow(
                    label = "Premios",
                    value = if (config.useRewards && config.rewards.isNotEmpty()) {
                        "${config.rewards.size} configurados"
                    } else "Sin premios"
                )
                SpecSummaryRow(
                    label = "Jugadores en sala",
                    value = players.joinToString(", ") { it.name }
                )
            }
        }
    }
}

@Composable
private fun SpecSummaryRow(label: String, value: String) {
    val themeColors = PreviaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(themeColors.buttonSurface)
            .border(1.dp, themeColors.cardBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = themeColors.textMuted
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            color = themeColors.textPrimary,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MultiplayerSubmitAndReadyStep(
    category: String?,
    players: List<RoomPlayer>,
    localPlayerId: String,
    localPlayerIds: Set<String>,
    activeSubmitterName: String?,
    needsShieldUnlock: Boolean,
    submittedPlayerIds: Set<String>,
    readyPlayerIds: Set<String>,
    myPromptText: String,
    hasSubmitted: Boolean,
    isEditingPrompt: Boolean,
    isReady: Boolean,
    submitError: String?,
    isOwner: Boolean,
    allReady: Boolean,
    onUnlockShield: () -> Unit,
    onPromptChanged: (String) -> Unit,
    onSubmitPrompt: () -> Unit,
    onEditPromptAgain: () -> Unit,
    onToggleReady: () -> Unit,
    onStartShuffle: () -> Unit
) {
    val themeColors = PreviaTheme.colors
    val isMultiLocal = localPlayerIds.size > 1

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PreviaGlassCard(
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = when {
                        activeSubmitterName != null && needsShieldUnlock -> "Pasa el celular a $activeSubmitterName"
                        activeSubmitterName != null -> "Turno de $activeSubmitterName"
                        else -> "Escribe tu personaje secreto"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = themeColors.textPrimary
                )
                if (category != null) {
                    Text(
                        text = "Categoría: $category",
                        style = MaterialTheme.typography.labelMedium,
                        color = themeColors.accentContent
                    )
                }

                if (isEditingPrompt && needsShieldUnlock && activeSubmitterName != null) {
                    Text(
                        text = "Asegúrate de que nadie más esté mirando la pantalla antes de escribir el personaje de $activeSubmitterName.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = themeColors.textSecondary
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(themeColors.accent)
                            .clickable(onClick = onUnlockShield)
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "SOY ${activeSubmitterName.uppercase()}, ESCRIBIR",
                            style = MaterialTheme.typography.labelLarge,
                            color = themeColors.onAccent
                        )
                    }
                } else if (isEditingPrompt) {
                    OutlinedTextField(
                        value = myPromptText,
                        onValueChange = onPromptChanged,
                        label = { Text("Personaje, famoso o palabra") },
                        placeholder = { Text("Ej. Shakira, Batman, tu ex...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { onSubmitPrompt() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = themeColors.accent,
                            unfocusedBorderColor = themeColors.cardBorder,
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary
                        )
                    )

                    if (submitError != null) {
                        Text(
                            text = submitError,
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                            color = PreviaColors.Rose
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(themeColors.accent)
                            .clickable(onClick = onSubmitPrompt)
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (hasSubmitted) "ACTUALIZAR PERSONAJE" else "ENVIAR PERSONAJE",
                            style = MaterialTheme.typography.labelLarge,
                            color = themeColors.onAccent
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(PreviaColors.Emerald.copy(alpha = 0.14f))
                            .border(1.dp, PreviaColors.Emerald.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = PreviaColors.Emerald,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (isMultiLocal) "Todos en este celular enviaron su personaje" else "Tu personaje ya fue enviado",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = themeColors.textPrimary
                            )
                        }
                        Text(
                            text = "Cambiar",
                            style = MaterialTheme.typography.labelMedium,
                            color = themeColors.accentContent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onEditPromptAgain)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Lista en vivo de quién ya escribió y quién confirmó estar listo
        PreviaGlassCard(
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val readyCount = players.count { it.id in submittedPlayerIds && it.id in readyPlayerIds }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Estado de jugadores",
                        style = MaterialTheme.typography.titleMedium,
                        color = themeColors.textPrimary
                    )
                    Text(
                        text = "$readyCount / ${players.size} listos",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (allReady) PreviaColors.Emerald else themeColors.accentContent
                    )
                }

                players.forEach { p ->
                    val wrote = p.id in submittedPlayerIds
                    val confirmed = p.id in readyPlayerIds
                    val isMe = p.id == localPlayerId
                    val isOnThisPhone = p.id in localPlayerIds
                    val statusColor = when {
                        wrote && confirmed -> PreviaColors.Emerald
                        wrote -> PreviaColors.Amber
                        else -> themeColors.textMuted
                    }
                    val statusLabel = when {
                        wrote && confirmed -> "Listo"
                        wrote -> "Escribió · Falta listo"
                        else -> "Escribiendo..."
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isOnThisPhone) themeColors.accentSoft else themeColors.buttonSurface)
                            .border(
                                1.dp,
                                if (wrote && confirmed) PreviaColors.Emerald.copy(alpha = 0.4f) else themeColors.cardBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = p.name + when {
                                isMe -> " (Tú)"
                                isOnThisPhone -> " (Aquí)"
                                else -> ""
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = themeColors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    wrote && confirmed -> Icons.Rounded.CheckCircle
                                    wrote -> Icons.Rounded.Check
                                    else -> Icons.Rounded.HourglassEmpty
                                },
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                color = statusColor
                            )
                        }
                    }
                }
            }
        }

        // Botón personal de confirmación "Estoy listo"
        if (hasSubmitted) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isReady) PreviaColors.Emerald.copy(alpha = 0.2f)
                        else PreviaColors.Emerald
                    )
                    .border(
                        1.5.dp,
                        PreviaColors.Emerald,
                        RoundedCornerShape(16.dp)
                    )
                    .clickable(onClick = onToggleReady)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (isReady) PreviaColors.Emerald else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = when {
                            isReady && isMultiLocal -> "ESTAMOS LISTOS ✓ (TOCAR PARA CANCELAR)"
                            isReady -> "ESTOY LISTO ✓ (TOCAR PARA CANCELAR)"
                            isMultiLocal -> "CONFIRMAR QUE ESTAMOS LISTOS"
                            else -> "CONFIRMAR QUE ESTOY LISTO"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isReady) PreviaColors.Emerald else Color.White
                    )
                }
            }
        }

        if (isOwner) {
            PreviaPrimaryButton(
                text = if (allReady) "COMENZAR (CHOCOLATEAR)" else "ESPERANDO A TODOS LISTOS...",
                icon = Icons.Rounded.Shuffle,
                gradientColors = listOf(PreviaColors.Indigo, PreviaColors.Purple, themeColors.accent),
                enabled = allReady,
                onClick = onStartShuffle
            )
        }
    }
}

@Composable
private fun MultiplayerSpectatorTurnStep(
    assignment: RoomGuessWhoAssignment,
    turnIndex: Int,
    totalTurns: Int,
    category: String?,
    isActive: Boolean,
    useTimer: Boolean,
    remainingMs: Long,
    timeExpired: Boolean,
    isOwner: Boolean,
    onOwnerMarkGuessed: () -> Unit,
    onOwnerMarkFailed: () -> Unit
) {
    val themeColors = PreviaTheme.colors
    val secDisplay = ceil(remainingMs / 1000.0).toInt().coerceAtLeast(0)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PreviaGlassCard(
            shape = RoundedCornerShape(24.dp),
            borderColor = themeColors.accent.copy(alpha = 0.5f),
            contentPadding = PaddingValues(22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(themeColors.accentSoft)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = themeColors.accentContent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "TURNO ${turnIndex + 1} DE $totalTurns · ${assignment.playerName.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = themeColors.accentContent
                    )
                }

                Text(
                    text = "A ${assignment.playerName} le tocó:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = themeColors.textSecondary
                )

                Text(
                    text = assignment.assignedPrompt,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Black,
                        fontSize = 36.sp
                    ),
                    color = themeColors.textPrimary,
                    textAlign = TextAlign.Center
                )

                if (category != null) {
                    Text(
                        text = "Categoría: $category",
                        style = MaterialTheme.typography.labelMedium,
                        color = themeColors.textMuted
                    )
                }

                Text(
                    text = "Escrito por ${assignment.writtenByName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = themeColors.textMuted
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            when {
                                !isActive -> themeColors.buttonSurface
                                timeExpired -> PreviaColors.Rose.copy(alpha = 0.2f)
                                else -> PreviaColors.Cyan.copy(alpha = 0.16f)
                            }
                        )
                        .padding(vertical = 12.dp, horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when {
                            !isActive -> "Esperando a que ${assignment.playerName} ponga el celular en su frente..."
                            timeExpired -> "¡Se acabó el tiempo!"
                            useTimer -> "Tiempo restante: ${secDisplay}s · ¡Dale pistas!"
                            else -> "¡Turno activo! Dale pistas sin decir la palabra."
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = when {
                            !isActive -> themeColors.textSecondary
                            timeExpired -> PreviaColors.Rose
                            else -> PreviaColors.Cyan
                        },
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        if (isOwner && isActive) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(PreviaColors.Rose.copy(alpha = 0.18f))
                        .border(1.dp, PreviaColors.Rose.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .clickable(onClick = onOwnerMarkFailed)
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "MARCAR FALLÓ",
                        style = MaterialTheme.typography.labelLarge,
                        color = PreviaColors.Rose
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(PreviaColors.Emerald.copy(alpha = 0.18f))
                        .border(1.dp, PreviaColors.Emerald.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .clickable(onClick = onOwnerMarkGuessed)
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "MARCAR ADIVINÓ",
                        style = MaterialTheme.typography.labelLarge,
                        color = PreviaColors.Emerald
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiplayerSpectatorOutcomeStep(
    playerName: String,
    assignedPrompt: String,
    guessed: Boolean,
    outcomeText: String?,
    isOwner: Boolean,
    isLastTurn: Boolean,
    onNavigateToGame: (PreviaScreen) -> Unit,
    onOwnerNext: () -> Unit
) {
    val themeColors = PreviaTheme.colors
    val statusColor = if (guessed) PreviaColors.Emerald else PreviaColors.Rose
    val linkedGame = parseLinkedGameEntry(outcomeText)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PreviaGlassCard(
            shape = RoundedCornerShape(24.dp),
            borderColor = statusColor.copy(alpha = 0.6f),
            contentPadding = PaddingValues(22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = when {
                        linkedGame != null -> Icons.Rounded.SportsEsports
                        guessed -> Icons.Rounded.EmojiEvents
                        else -> Icons.Rounded.WarningAmber
                    },
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = if (guessed) "¡PREMIO PARA ${playerName.uppercase()}!" else "¡CASTIGO PARA ${playerName.uppercase()}!",
                    style = MaterialTheme.typography.titleLarge,
                    color = statusColor,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (linkedGame != null) "¡Toca jugar ${linkedGame.displayName}!" else outcomeText.orEmpty(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = themeColors.textPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Le había tocado: $assignedPrompt",
                    style = MaterialTheme.typography.bodySmall,
                    color = themeColors.textMuted
                )
            }
        }

        if (isOwner) {
            if (linkedGame != null) {
                PreviaPrimaryButton(
                    text = "IR A ${linkedGame.displayName.uppercase()}",
                    icon = Icons.Rounded.SportsEsports,
                    gradientColors = listOf(statusColor, themeColors.accent),
                    onClick = { onNavigateToGame(linkedGame) }
                )
            }
            PreviaPrimaryButton(
                text = if (isLastTurn) "VER RESUMEN" else "SIGUIENTE TURNO",
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                gradientColors = listOf(themeColors.accent, PreviaColors.Purple, PreviaColors.Indigo),
                onClick = onOwnerNext
            )
        }
    }
}
