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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.previa.app.gl.Dice3DStage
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
    onDiceTypeChanged: (DiceType) -> Unit,
    onCountChanged: (Int) -> Unit,
    onIs3dModeChanged: (Boolean) -> Unit,
    onAppearanceChanged: (DiceAppearanceState) -> Unit,
    onRecentColorAdded: (String) -> Unit,
    onRandomSingleRuleChanged: (Boolean) -> Unit,
    onOpenRulesScreen: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val currentSides = currentDiceType.sides
    val effectiveCount = if (currentDiceType.isPercentilePair) 2 else diceCount

    var soundEnabled by remember { mutableStateOf(DiceRulesRepository.loadSoundEnabled(context)) }

    // Para tipos normales: valores 1..sides; para d100: indices 0..9 (decenas y unidades)
    var values by remember {
        mutableStateOf(
            if (currentDiceType.isPercentilePair) listOf(0, 0, 0)
            else List(3) { currentSides }
        )
    }
    var isRolling by remember { mutableStateOf(false) }
    var hasRolled by remember { mutableStateOf(false) }
    var rollTrigger by remember { mutableIntStateOf(0) }
    var matchedRules by remember { mutableStateOf<List<CustomDiceRule>>(emptyList()) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }

    LaunchedEffect(currentDiceType, diceCount) {
        values = if (currentDiceType.isPercentilePair) listOf(0, 0, 0) else List(3) { currentSides }
        hasRolled = false
        matchedRules = emptyList()
    }

    val rotation2dAnim = remember { Animatable(0f) }
    val scale2dAnim = remember { Animatable(1f) }

    val activeValues = values.take(effectiveCount)
    val percentileTotal = if (currentDiceType.isPercentilePair) {
        val tens = activeValues[0].coerceIn(0, 9)
        val units = activeValues[1].coerceIn(0, 9)
        if (tens == 0 && units == 0) 100 else tens * 10 + units
    } else {
        0
    }
    val evalFaces = if (currentDiceType.isPercentilePair) listOf(percentileTotal) else activeValues
    val total = if (currentDiceType.isPercentilePair) percentileTotal else activeValues.sum()
    val allSame = hasRolled && !isRolling && !currentDiceType.isPercentilePair &&
        effectiveCount > 1 && activeValues.all { it == activeValues.first() }

    fun evaluateMatchedRules(facesForRules: List<Int>): List<CustomDiceRule> {
        val uniqueFaces = facesForRules.toSet()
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

        val finalValues = if (currentDiceType.isPercentilePair) {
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
                    values = if (currentDiceType.isPercentilePair) {
                        listOf(Random.nextInt(0, 10), Random.nextInt(0, 10), 0)
                    } else {
                        List(3) { Random.nextInt(1, currentSides + 1) }
                    }
                    if (soundEnabled) DiceSoundPlayer.playTick()
                    delay(65)
                }
                values = finalValues
            }

            val finalEval = if (currentDiceType.isPercentilePair) {
                val t = finalValues[0].coerceIn(0, 9)
                val u = finalValues[1].coerceIn(0, 9)
                listOf(if (t == 0 && u == 0) 100 else t * 10 + u)
            } else {
                finalValues.take(effectiveCount)
            }
            val finalTotal = finalEval.sum()
            val isCrit = if (currentDiceType.isPercentilePair) finalTotal == 100
            else finalTotal == currentSides * effectiveCount
            val isFumble = if (currentDiceType.isPercentilePair) finalTotal == 1
            else finalTotal == effectiveCount

            matchedRules = evaluateMatchedRules(finalEval)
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

    val dieSize = when (effectiveCount) {
        1 -> 150.dp
        2 -> 118.dp
        else -> 92.dp
    }

    val targetFaceValues3D = when {
        currentDiceType == DiceType.D100 -> listOf(
            activeValues[0].coerceIn(0, 9) * 10,
            activeValues[1].coerceIn(0, 9)
        )
        currentDiceType == DiceType.D10 -> activeValues.map { v -> if (v == 10) 0 else v }
        else -> activeValues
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
                        tint = if (soundEnabled) {
                            if (PreviaTheme.colors.isDarkTheme) Color(0xFF67E8F9) else Color(0xFF0284C7)
                        } else PreviaTheme.colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                PreviaGlassChipButton(onClick = onOpenRulesScreen) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = "Reglas",
                        tint = if (PreviaTheme.colors.isDarkTheme) Color(0xFFFCD34D) else Color(0xFFD97706),
                        modifier = Modifier.size(18.dp)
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

                PreviaGlassChipButton(onClick = { showAppearanceSheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Casino,
                        contentDescription = "Apariencia del dado",
                        tint = PreviaTheme.colors.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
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
                        diceType = currentDiceType,
                        diceCount = effectiveCount,
                        appearance = appearance,
                        targetValues = targetFaceValues3D,
                        rollTrigger = rollTrigger,
                        onDieTap = ::rollDice,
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
                                state = appearance,
                                diceType = currentDiceType,
                                dieIndex = i
                            )
                            if (currentDiceType.isPercentilePair) {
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
                                    onClick = ::rollDice
                                )
                            } else {
                                PolyhedralDieView(
                                    value = activeValues[i],
                                    sides = currentSides,
                                    size = dieSize,
                                    rotationZ = rotation2dAnim.value * direction,
                                    scale = scale2dAnim.value,
                                    usePipsForD6 = currentDiceType.isPips,
                                    appearance = resolvedAppearance,
                                    onClick = ::rollDice
                                )
                            }
                        }
                    }
                }

                if (effectiveCount > 1 && hasRolled && !isRolling) {
                    val badgeText = if (currentDiceType.isPercentilePair) {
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

                val footerText = when {
                    isRolling -> "Lanzando..."
                    allSame -> "✨ ¡${if (effectiveCount == 2) "Dobles" else "Triples"} de ${activeValues.first()}!"
                    hasRolled && currentDiceType.isPercentilePair -> "Resultado obtenido: $percentileTotal"
                    hasRolled -> "Resultado obtenido: ${activeValues.joinToString(" · ")}"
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
            visible = rulesState.enabled && !isRolling && hasRolled,
            enter = expandVertically(tween(260)) + fadeIn(tween(220)) + scaleIn(
                initialScale = 0.94f,
                animationSpec = tween(260)
            ),
            exit = shrinkVertically(tween(220)) + fadeOut(tween(180))
        ) {
            DiceRulesResultSection(
                activeResults = evalFaces,
                matchedRules = matchedRules,
                onOpenRules = onOpenRulesScreen
            )
        }

        PreviaPrimaryButton(
            text = if (isRolling) "LANZANDO..." else "LANZAR DADOS",
            icon = Icons.Rounded.Casino,
            gradientColors = listOf(PreviaTheme.colors.accent, PreviaColors.Purple, PreviaColors.Indigo),
            enabled = !isRolling,
            onClick = ::rollDice
        )
    }

    if (showSettingsSheet) {
        DiceSettingsBottomSheet(
            currentDiceType = currentDiceType,
            diceCount = diceCount,
            is3dMode = is3dMode,
            randomSingleRule = rulesState.randomSingleRule,
            onDiceTypeChanged = onDiceTypeChanged,
            onCountChanged = onCountChanged,
            onIs3dModeChanged = onIs3dModeChanged,
            onRandomSingleRuleChanged = onRandomSingleRuleChanged,
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showAppearanceSheet) {
        DiceAppearanceBottomSheet(
            diceType = currentDiceType,
            effectiveCount = effectiveCount,
            appearance = appearance,
            recentCustomColors = recentCustomColors,
            onAppearanceChanged = onAppearanceChanged,
            onRecentColorAdded = onRecentColorAdded,
            onDismiss = { showAppearanceSheet = false }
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
