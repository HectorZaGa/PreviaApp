package com.previa.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.audio.DiceSoundPlayer
import com.previa.app.data.CustomDiceRule
import com.previa.app.data.DiceRulesRepository
import com.previa.app.data.DiceRulesState
import com.previa.app.ui.components.DiceSettingsBottomSheet
import com.previa.app.ui.components.Die3DView
import com.previa.app.ui.components.PolyhedralDieView
import com.previa.app.ui.components.PreviaGameTopBar
import com.previa.app.ui.components.PreviaGlassCard
import com.previa.app.ui.components.PreviaGlassChipButton
import com.previa.app.ui.components.PreviaPrimaryButton
import com.previa.app.ui.theme.PreviaColors
import com.previa.app.ui.theme.PreviaTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun DiceGameScreen(
    currentSides: Int,
    diceCount: Int,
    is3dMode: Boolean,
    rulesState: DiceRulesState,
    onSidesChanged: (Int) -> Unit,
    onCountChanged: (Int) -> Unit,
    onIs3dModeChanged: (Boolean) -> Unit,
    onRandomSingleRuleChanged: (Boolean) -> Unit,
    onOpenRulesScreen: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var soundEnabled by remember { mutableStateOf(DiceRulesRepository.loadSoundEnabled(context)) }
    var values by remember { mutableStateOf(List(3) { currentSides }) }
    var isRolling by remember { mutableStateOf(false) }
    var hasRolled by remember { mutableStateOf(false) }
    var matchedRules by remember { mutableStateOf<List<CustomDiceRule>>(emptyList()) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var arenaHeightPx by remember { mutableFloatStateOf(720f) }

    LaunchedEffect(currentSides, diceCount) {
        values = List(3) { currentSides }
        hasRolled = false
        matchedRules = emptyList()
    }

    // Animaciones 2D
    val rotation2dAnim = remember { Animatable(0f) }
    val scale2dAnim = remember { Animatable(1f) }

    // Animaciones 3D: progreso del lanzamiento desde abajo hacia el centro (0f..1f)
    val throw3dAnim = remember { Animatable(1f) }
    val rotX3dAnim = remember { Animatable(14f) }
    val rotY3dAnim = remember { Animatable(-14f) }
    val rotZ3dAnim = remember { Animatable(0f) }

    val activeResults = values.take(diceCount)
    val total = activeResults.sum()
    val allSame = hasRolled && !isRolling && diceCount > 1 && activeResults.all { it == activeResults.first() }

    fun evaluateMatchedRules(results: List<Int>): List<CustomDiceRule> {
        val uniqueFaces = results.toSet()
        return if (rulesState.randomSingleRule) {
            uniqueFaces.sorted().mapNotNull { face ->
                val candidates = rulesState.rules.filter { it.face == face }
                if (candidates.isEmpty()) null else candidates[Random.nextInt(candidates.size)]
            }
        } else {
            rulesState.rules.filter { it.face in uniqueFaces }
        }
    }

    fun rollDice() {
        if (isRolling) return
        isRolling = true
        hasRolled = false
        matchedRules = emptyList()
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)

        scope.launch {
            if (is3dMode) {
                launch {
                    throw3dAnim.snapTo(0f)
                    throw3dAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 720, easing = LinearOutSlowInEasing)
                    )
                }
                launch {
                    rotX3dAnim.snapTo(14f)
                    rotX3dAnim.animateTo(
                        targetValue = 374f,
                        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
                    )
                    rotX3dAnim.snapTo(14f)
                }
                launch {
                    rotY3dAnim.snapTo(-14f)
                    rotY3dAnim.animateTo(
                        targetValue = 346f,
                        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
                    )
                    rotY3dAnim.snapTo(-14f)
                }
                launch {
                    rotZ3dAnim.snapTo(0f)
                    rotZ3dAnim.animateTo(
                        targetValue = 360f,
                        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
                    )
                    rotZ3dAnim.snapTo(0f)
                }

                repeat(8) {
                    values = List(3) { Random.nextInt(1, currentSides + 1) }
                    if (soundEnabled) DiceSoundPlayer.playTick()
                    delay(75)
                }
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
                    values = List(3) { Random.nextInt(1, currentSides + 1) }
                    if (soundEnabled) DiceSoundPlayer.playTick()
                    delay(65)
                }
            }

            val finalValues = List(3) { Random.nextInt(1, currentSides + 1) }
            values = finalValues
            val finalActive = finalValues.take(diceCount)
            val finalTotal = finalActive.sum()
            val isCrit = finalTotal == currentSides * diceCount
            val isFumble = finalTotal == diceCount

            matchedRules = evaluateMatchedRules(finalActive)
            hasRolled = true
            isRolling = false

            if (soundEnabled) {
                DiceSoundPlayer.playResultChime(isCrit = isCrit, isFumble = isFumble)
            }
            haptics.performHapticFeedback(
                if (isCrit || isFumble) HapticFeedbackType.LongPress
                else HapticFeedbackType.TextHandleMove
            )
        }
    }

    val dieSize = when (diceCount) {
        1 -> 150.dp
        2 -> 118.dp
        else -> 92.dp
    }

    // Cálculo de física 3D (sale desde abajo del contenedor y cae al centro con arco y rebote)
    val t3d = throw3dAnim.value.coerceIn(0f, 1f)
    val liftFactor = sin(t3d * PI).toFloat().coerceIn(0f, 1f)
    val throwOffsetY = if (isRolling && is3dMode) {
        val startY = arenaHeightPx * 0.56f
        val baseLinear = startY * (1f - t3d) * (1f - t3d)
        val arcLift = -liftFactor * (arenaHeightPx * 0.08f)
        baseLinear + arcLift
    } else {
        0f
    }
    val scale3d = if (isRolling && is3dMode) {
        0.78f + 0.44f * liftFactor + 0.22f * t3d
    } else {
        1f
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PreviaGameTopBar(onBack = onBack) {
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
                        tint = if (soundEnabled) Color(0xFF67E8F9) else PreviaTheme.colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                PreviaGlassChipButton(onClick = onOpenRulesScreen) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = "Reglas",
                        tint = Color(0xFFFCD34D),
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Reglas",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    )
                    if (rulesState.enabled) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(PreviaColors.Amber)
                        )
                    }
                }

                PreviaGlassChipButton(onClick = { showSettingsSheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Configurar dados",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Contenedor de dado ("mesa") con tamaño animado suavemente al crecer/achicarse
        PreviaGlassCard(
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 22.dp),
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { arenaHeightPx = it.height.toFloat().coerceAtLeast(320f) }
            ) {
                if (diceCount > 1 && hasRolled && !isRolling) {
                    Text(
                        text = "Suma: $total (${activeResults.joinToString(" + ")})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.sp,
                            fontSize = 12.sp
                        ),
                        color = Color(0xFF67E8F9),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .clip(RoundedCornerShape(50))
                            .background(PreviaColors.Cyan.copy(alpha = 0.16f))
                            .border(1.dp, PreviaColors.Cyan.copy(alpha = 0.32f), RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                // Dados centrados en la mesa
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(
                        space = if (diceCount == 3) 4.dp else 16.dp,
                        alignment = Alignment.CenterHorizontally
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 0 until diceCount) {
                        val direction = if (i % 2 == 0) 1f else -1f
                        if (is3dMode) {
                            val spreadX = if (isRolling && diceCount > 1) {
                                (i - (diceCount - 1) / 2f) * 24f * liftFactor
                            } else {
                                0f
                            }
                            Die3DView(
                                value = values[i],
                                sides = currentSides,
                                size = dieSize,
                                rotXDeg = rotX3dAnim.value,
                                rotYDeg = rotY3dAnim.value * direction,
                                rotZDeg = rotZ3dAnim.value * direction,
                                throwOffsetX = spreadX,
                                throwOffsetY = throwOffsetY,
                                scale = scale3d,
                                liftFactor = liftFactor,
                                accentColor = PreviaTheme.colors.accent,
                                onClick = ::rollDice
                            )
                        } else {
                            PolyhedralDieView(
                                value = values[i],
                                sides = currentSides,
                                size = dieSize,
                                rotationZ = rotation2dAnim.value * direction,
                                scale = scale2dAnim.value,
                                onClick = ::rollDice
                            )
                        }
                    }
                }

                val footerText = when {
                    isRolling -> "Lanzando..."
                    allSame -> "✨ ¡${if (diceCount == 2) "Dobles" else "Triples"} de ${activeResults.first()}!"
                    hasRolled -> "Resultado obtenido: ${activeResults.joinToString(" · ")}"
                    else -> "Toca los dados o pulsa el botón inferior"
                }
                Text(
                    text = footerText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (allSame) FontWeight.Bold else FontWeight.Normal,
                        letterSpacing = 0.sp,
                        fontSize = 12.sp
                    ),
                    color = if (allSame) Color(0xFFFCD34D) else PreviaTheme.colors.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        // Reto con animación de aparición y desaparición
        AnimatedVisibility(
            visible = rulesState.enabled && !isRolling && hasRolled,
            enter = expandVertically(tween(260)) + fadeIn(tween(220)) + scaleIn(
                initialScale = 0.94f,
                animationSpec = tween(260)
            ),
            exit = shrinkVertically(tween(220)) + fadeOut(tween(180))
        ) {
            DiceRulesResultSection(
                activeResults = activeResults,
                matchedRules = matchedRules,
                onOpenRules = onOpenRulesScreen
            )
        }

        PreviaPrimaryButton(
            text = if (isRolling) "LANZANDO..." else "LANZAR DADOS",
            icon = Icons.Rounded.Casino,
            gradientColors = listOf(PreviaColors.Fuchsia, PreviaColors.Purple, PreviaColors.Indigo),
            enabled = !isRolling,
            onClick = ::rollDice
        )
    }

    if (showSettingsSheet) {
        DiceSettingsBottomSheet(
            currentSides = currentSides,
            diceCount = diceCount,
            is3dMode = is3dMode,
            randomSingleRule = rulesState.randomSingleRule,
            onSidesChanged = onSidesChanged,
            onCountChanged = onCountChanged,
            onIs3dModeChanged = onIs3dModeChanged,
            onRandomSingleRuleChanged = onRandomSingleRuleChanged,
            onDismiss = { showSettingsSheet = false }
        )
    }
}

@Composable
private fun DiceRulesResultSection(
    activeResults: List<Int>,
    matchedRules: List<CustomDiceRule>,
    onOpenRules: () -> Unit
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
                        }
                    }
                }
            }
        }
    }
}
