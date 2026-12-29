package com.previa.app.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.data.DiceAppearanceRepository
import com.previa.app.data.DiceAppearanceState
import com.previa.app.data.DiceFontFamily
import com.previa.app.data.DiceRulesRepository
import com.previa.app.data.DiceSurfaceStyle
import com.previa.app.data.DiceType
import com.previa.app.data.DieSlotAppearance
import com.previa.app.data.MarblePattern
import com.previa.app.multiplayer.RoomPlayer
import com.previa.app.ui.theme.PreviaTheme
import kotlin.math.roundToInt

private enum class ActiveColorTarget {
    BODY,
    INK
}

private fun weightLabelFor(weight: Int): String = when {
    weight <= 300 -> "Delgado"
    weight <= 500 -> "Regular"
    weight <= 700 -> "Bold"
    weight <= 800 -> "Extra Bold"
    else -> "Black"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiceAppearanceBottomSheet(
    diceType: DiceType,
    effectiveCount: Int,
    appearance: DiceAppearanceState,
    recentCustomColors: List<String>,
    onAppearanceChanged: (DiceAppearanceState) -> Unit,
    onRecentColorAdded: (String) -> Unit,
    onDismiss: () -> Unit,
    localPlayers: List<RoomPlayer> = emptyList(),
    selectedPlayerId: String? = null,
    onSelectedPlayerChanged: (String) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val themeColors = PreviaTheme.colors
    val accent = themeColors.accent
    val onAccent = themeColors.onAccent
    val accentContent = themeColors.accentContent
    val textPrimary = themeColors.textPrimary
    val textSecondary = themeColors.textSecondary
    val textMuted = themeColors.textMuted
    val panelSurface = themeColors.buttonSurface
    val panelBorder = themeColors.cardBorder

    var activeColorTarget by remember { mutableStateOf<ActiveColorTarget?>(null) }

    // -1 = Todos juntos; 0..2 = Dado individual (o Decenas/Unidades para d100)
    var selectedTargetIdx by remember(effectiveCount) {
        mutableIntStateOf(
            if (effectiveCount > 1 && appearance.customizePerDie) 0 else -1
        )
    }

    val editingSlot: DieSlotAppearance = if (effectiveCount > 1 && selectedTargetIdx >= 0) {
        appearance.slotAt(selectedTargetIdx)
    } else {
        appearance.asSharedSlot()
    }

    fun applySlotEdit(transform: (DieSlotAppearance) -> DieSlotAppearance) {
        val updatedSlot = transform(editingSlot)
        if (effectiveCount > 1 && selectedTargetIdx >= 0) {
            onAppearanceChanged(appearance.withSlotUpdated(selectedTargetIdx, updatedSlot))
        } else {
            onAppearanceChanged(
                appearance.copy(
                    useDefaultPerDie = false,
                    customizePerDie = false,
                    surfaceStyle = updatedSlot.surfaceStyle,
                    marblePattern = updatedSlot.marblePattern,
                    bodyColorHex = updatedSlot.bodyColorHex,
                    inkColorHex = updatedSlot.inkColorHex
                )
            )
        }
    }

    val bodyColor = remember(editingSlot.bodyColorHex) {
        parseSafeColor(editingSlot.bodyColorHex, Color(0xFF1D4ED8))
    }
    val inkColor = remember(editingSlot.inkColorHex) {
        parseSafeColor(editingSlot.inkColorHex, Color.White)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.statusBarsPadding(),
        containerColor = themeColors.sheetBackground,
        contentColor = textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(textMuted.copy(alpha = 0.35f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Casino,
                    contentDescription = null,
                    tint = accentContent,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Apariencia del Dado",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                    )
                    Text(
                        text = "Acabado, marmoleado, tipografía y colores",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = textMuted
                        )
                    )
                }
            }

            if (localPlayers.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "JUGADOR EN ESTE CELULAR",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = textSecondary,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        localPlayers.forEach { p ->
                            val isSelected = p.id == selectedPlayerId
                            val dotColor = DiceRulesRepository.parseColor(p.diceAppearance.bodyColorHex)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) accent.copy(alpha = 0.18f) else panelSurface)
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) accent else panelBorder,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSelectedPlayerChanged(p.id) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                                )
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) textPrimary else textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Switch apariencia clásica por dado
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(panelSurface)
                    .border(1.dp, panelBorder, RoundedCornerShape(16.dp))
                    .clickable {
                        onAppearanceChanged(
                            appearance.copy(useDefaultPerDie = !appearance.useDefaultPerDie)
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "Apariencia clásica por dado",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = textPrimary
                        )
                    )
                    Text(
                        text = "d6 marfil sólido, d4 morado, d6 rojo, d8 oscuro, d10 verde, d12 blanco, d20 azul y d100 dúo",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = textMuted,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp
                        )
                    )
                }
                Switch(
                    checked = appearance.useDefaultPerDie,
                    onCheckedChange = { enabled ->
                        onAppearanceChanged(appearance.copy(useDefaultPerDie = enabled))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = onAccent,
                        checkedTrackColor = accent,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = if (themeColors.isDarkTheme) {
                            Color.White.copy(alpha = 0.16f)
                        } else {
                            Color(0xFF94A3B8)
                        }
                    )
                )
            }

            // Selector individual cuando hay 2 o 3 dados (incluyendo d100)
            if (effectiveCount > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "DADO A PERSONALIZAR",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = textSecondary,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(panelSurface)
                            .border(1.dp, panelBorder, RoundedCornerShape(14.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val targets = buildList {
                            add(-1 to "Todos")
                            for (i in 0 until effectiveCount) {
                                val title = if (diceType.isPercentilePair) {
                                    if (i == 0) "Decenas" else "Unidades"
                                } else {
                                    "Dado ${i + 1}"
                                }
                                add(i to title)
                            }
                        }
                        targets.forEach { (idx, label) ->
                            val isSelected = !appearance.useDefaultPerDie && (
                                (idx == -1 && !appearance.customizePerDie && selectedTargetIdx == -1) ||
                                    (idx >= 0 && selectedTargetIdx == idx)
                                )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) accent else Color.Transparent)
                                    .clickable {
                                        selectedTargetIdx = idx
                                        if (idx == -1) {
                                            onAppearanceChanged(
                                                appearance.copy(
                                                    useDefaultPerDie = false,
                                                    customizePerDie = false
                                                )
                                            )
                                        } else {
                                            onAppearanceChanged(
                                                appearance.copy(
                                                    useDefaultPerDie = false,
                                                    customizePerDie = true
                                                )
                                            )
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) onAccent else textSecondary
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Controles de superficie y color
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (appearance.useDefaultPerDie) 0.52f else 1f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ACABADO DE SUPERFICIE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = textSecondary,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(panelSurface)
                            .border(1.dp, panelBorder, RoundedCornerShape(14.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SurfaceStyleTab(
                            label = "Sólido",
                            selected = editingSlot.surfaceStyle == DiceSurfaceStyle.SOLID,
                            accent = accent,
                            onAccent = onAccent,
                            unselectedColor = textSecondary,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                applySlotEdit { it.copy(surfaceStyle = DiceSurfaceStyle.SOLID) }
                            }
                        )
                        SurfaceStyleTab(
                            label = "Marmoleado",
                            selected = editingSlot.surfaceStyle == DiceSurfaceStyle.MARBLED,
                            accent = accent,
                            onAccent = onAccent,
                            unselectedColor = textSecondary,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                applySlotEdit { it.copy(surfaceStyle = DiceSurfaceStyle.MARBLED) }
                            }
                        )
                    }
                }

                AnimatedVisibility(
                    visible = editingSlot.surfaceStyle == DiceSurfaceStyle.MARBLED,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "TEXTURA DE MARMOLEADO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = textSecondary,
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MarblePattern.entries.forEach { pattern ->
                                MarblePatternChip(
                                    pattern = pattern,
                                    tintColor = bodyColor,
                                    selected = editingSlot.marblePattern == pattern,
                                    accent = accent,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    panelSurface = panelSurface,
                                    panelBorder = panelBorder,
                                    onClick = {
                                        applySlotEdit {
                                            it.copy(
                                                surfaceStyle = DiceSurfaceStyle.MARBLED,
                                                marblePattern = pattern
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                ColorSelectorSection(
                    title = "COLOR DEL DADO",
                    selectedHex = editingSlot.bodyColorHex,
                    presets = DiceAppearanceRepository.BODY_COLOR_PRESETS,
                    accent = accent,
                    textSecondary = textSecondary,
                    panelSurface = panelSurface,
                    panelBorder = panelBorder,
                    selectedBorderColor = if (themeColors.isDarkTheme) Color.White else Color(0xFF0F172A),
                    onPresetSelected = { hex ->
                        applySlotEdit { it.copy(bodyColorHex = hex) }
                    },
                    onOpenCustomPicker = {
                        activeColorTarget = ActiveColorTarget.BODY
                    }
                )

                ColorSelectorSection(
                    title = "COLOR DE NÚMEROS Y PUNTOS",
                    selectedHex = editingSlot.inkColorHex,
                    presets = DiceAppearanceRepository.INK_COLOR_PRESETS,
                    accent = accent,
                    textSecondary = textSecondary,
                    panelSurface = panelSurface,
                    panelBorder = panelBorder,
                    selectedBorderColor = if (themeColors.isDarkTheme) Color.White else Color(0xFF0F172A),
                    onPresetSelected = { hex ->
                        applySlotEdit { it.copy(inkColorHex = hex) }
                    },
                    onOpenCustomPicker = {
                        activeColorTarget = ActiveColorTarget.INK
                    }
                )
            }

            HorizontalDivider(color = panelBorder)

            // Tipografía, grosor e indicadores de suelo (6 y 9)
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TIPOGRAFÍA DE NÚMEROS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = textSecondary,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(panelSurface)
                            .border(1.dp, panelBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FloorNumberPreview(
                            digit = "6",
                            fontFamily = appearance.fontFamily,
                            fontWeight = appearance.fontWeight,
                            fontScale = appearance.fontScale,
                            showDot = appearance.showFloorDot,
                            showBar = appearance.showFloorBar,
                            color = textPrimary
                        )
                        FloorNumberPreview(
                            digit = "9",
                            fontFamily = appearance.fontFamily,
                            fontWeight = appearance.fontWeight,
                            fontScale = appearance.fontScale,
                            showDot = appearance.showFloorDot,
                            showBar = appearance.showFloorBar,
                            color = textPrimary
                        )
                    }
                }

                // Selector de tipo de letra
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DiceFontFamily.entries.forEach { family ->
                        val selected = appearance.fontFamily == family
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) accent else panelSurface)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent else panelBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    onAppearanceChanged(appearance.copy(fontFamily = family))
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            val chipStyle = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = family.toComposeFontFamily(),
                                fontWeight = FontWeight(appearance.fontWeight.coerceIn(200, 900)),
                                fontSize = 17.sp
                            )
                            val chipStroke = when {
                                appearance.fontWeight >= 900 -> 2.8f
                                appearance.fontWeight >= 800 -> 1.4f
                                else -> 0f
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.graphicsLayer {
                                    if (family == DiceFontFamily.CONDENSED) scaleX = 0.82f
                                }
                            ) {
                                if (chipStroke > 0f) {
                                    Text(
                                        text = "Aa",
                                        style = chipStyle.copy(
                                            drawStyle = Stroke(width = chipStroke, join = StrokeJoin.Round)
                                        ),
                                        color = if (selected) onAccent else textPrimary
                                    )
                                }
                                Text(
                                    text = "Aa",
                                    style = chipStyle,
                                    color = if (selected) onAccent else textPrimary
                                )
                            }
                            Text(
                                text = family.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    letterSpacing = 0.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) onAccent else textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Slider de grosor (Delgado -> Regular -> Bold -> Extra Bold)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "GROSOR DEL NÚMERO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = textSecondary,
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Text(
                            text = "${weightLabelFor(appearance.fontWeight)} (${appearance.fontWeight})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.sp,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = accentContent
                        )
                    }
                    Slider(
                        value = appearance.fontWeight.coerceIn(200, 900).toFloat(),
                        onValueChange = { raw ->
                            val snapped = ((raw / 100f).roundToInt() * 100).coerceIn(200, 900)
                            if (snapped != appearance.fontWeight) {
                                onAppearanceChanged(appearance.copy(fontWeight = snapped))
                            }
                        },
                        valueRange = 200f..900f,
                        steps = 6,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = panelBorder,
                            activeTickColor = onAccent.copy(alpha = 0.65f),
                            inactiveTickColor = textMuted.copy(alpha = 0.45f)
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("Delgado", "Regular", "Bold", "Extra", "Black").forEach { lbl ->
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    letterSpacing = 0.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = textMuted
                            )
                        }
                    }
                }

                // Slider de tamaño del número (65% -> 135%)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val scalePct = (appearance.fontScale.coerceIn(0.65f, 1.35f) * 100f).roundToInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TAMAÑO DEL NÚMERO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = textSecondary,
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Text(
                            text = "$scalePct%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.sp,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = accentContent
                        )
                    }
                    Slider(
                        value = appearance.fontScale.coerceIn(0.65f, 1.35f),
                        onValueChange = { raw ->
                            val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.65f, 1.35f)
                            if (kotlin.math.abs(snapped - appearance.fontScale) >= 0.005f) {
                                onAppearanceChanged(appearance.copy(fontScale = snapped))
                            }
                        },
                        valueRange = 0.65f..1.35f,
                        steps = 13,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = panelBorder,
                            activeTickColor = onAccent.copy(alpha = 0.65f),
                            inactiveTickColor = textMuted.copy(alpha = 0.45f)
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("Pequeño", "Normal", "Grande").forEach { lbl ->
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    letterSpacing = 0.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = textMuted
                            )
                        }
                    }
                }

                // Indicadores de suelo (6 y 9): Punto y/o Raya
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "INDICADOR DE SUELO (6 Y 9)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = textSecondary,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FloorIndicatorToggleChip(
                            title = "Punto",
                            sample = "6.",
                            checked = appearance.showFloorDot,
                            accent = accent,
                            onAccent = onAccent,
                            textPrimary = textPrimary,
                            textMuted = textMuted,
                            panelSurface = panelSurface,
                            panelBorder = panelBorder,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onAppearanceChanged(appearance.copy(showFloorDot = !appearance.showFloorDot))
                            }
                        )
                        FloorIndicatorToggleChip(
                            title = "Raya",
                            sample = "6̲",
                            checked = appearance.showFloorBar,
                            accent = accent,
                            onAccent = onAccent,
                            textPrimary = textPrimary,
                            textMuted = textMuted,
                            panelSurface = panelSurface,
                            panelBorder = panelBorder,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onAppearanceChanged(appearance.copy(showFloorBar = !appearance.showFloorBar))
                            }
                        )
                    }
                }
            }

            // Modo contraste: profundiza sombras en caras laterales y resalta la cara superior
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(panelSurface)
                    .border(1.dp, panelBorder, RoundedCornerShape(16.dp))
                    .clickable {
                        onAppearanceChanged(appearance.copy(contrastMode = !appearance.contrastMode))
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Modo contraste",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = textPrimary
                    )
                    Text(
                        text = "Oscurece más las caras laterales para resaltar la cara superior ganadora.",
                        style = MaterialTheme.typography.bodySmall,
                        color = textSecondary
                    )
                }
                Switch(
                    checked = appearance.contrastMode,
                    onCheckedChange = { enabled ->
                        onAppearanceChanged(appearance.copy(contrastMode = enabled))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = onAccent,
                        checkedTrackColor = accent
                    )
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = onAccent
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "LISTO",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                )
            }
        }
    }

    activeColorTarget?.let { target ->
        val initial = when (target) {
            ActiveColorTarget.BODY -> bodyColor
            ActiveColorTarget.INK -> inkColor
        }
        CustomColorPickerBottomSheet(
            initialColor = initial,
            recentColors = recentCustomColors,
            onColorSelected = { color ->
                val hex = String.format("#%06X", 0xFFFFFF and color.toArgb())
                onRecentColorAdded(hex)
                when (target) {
                    ActiveColorTarget.BODY -> applySlotEdit { it.copy(bodyColorHex = hex) }
                    ActiveColorTarget.INK -> applySlotEdit { it.copy(inkColorHex = hex) }
                }
                activeColorTarget = null
            },
            onDismiss = { activeColorTarget = null }
        )
    }
}

@Composable
private fun FloorNumberPreview(
    digit: String,
    fontFamily: DiceFontFamily,
    fontWeight: Int,
    fontScale: Float,
    showDot: Boolean,
    showBar: Boolean,
    color: Color
) {
    val clampedScale = fontScale.coerceIn(0.65f, 1.35f)
    val previewSize = (18f * clampedScale).coerceIn(13f, 24f).sp
    val strokePx = when {
        fontWeight >= 900 -> 2.8f * clampedScale
        fontWeight >= 800 -> 1.4f * clampedScale
        else -> 0f
    }
    val style = MaterialTheme.typography.titleMedium.copy(
        fontFamily = fontFamily.toComposeFontFamily(),
        fontWeight = FontWeight(fontWeight.coerceIn(200, 900)),
        fontSize = previewSize,
        lineHeight = previewSize
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.graphicsLayer {
                if (fontFamily == DiceFontFamily.CONDENSED) scaleX = 0.82f
            }
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (strokePx > 0f) {
                    Text(
                        text = digit,
                        style = style.copy(
                            drawStyle = Stroke(width = strokePx, join = StrokeJoin.Round)
                        ),
                        color = color
                    )
                }
                Text(
                    text = digit,
                    style = style,
                    color = color
                )
            }
            if (showDot) {
                Box(
                    modifier = Modifier
                        .padding(start = 1.dp, bottom = 2.dp)
                        .size((3f * clampedScale).coerceIn(2.5f, 4.5f).dp)
                        .background(color, CircleShape)
                )
            }
        }
        if (showBar) {
            Box(
                modifier = Modifier
                    .width((12f * clampedScale).coerceIn(9f, 17f).dp)
                    .height(2.dp)
                    .background(color, RoundedCornerShape(50))
            )
        }
    }
}

@Composable
private fun FloorIndicatorToggleChip(
    title: String,
    sample: String,
    checked: Boolean,
    accent: Color,
    onAccent: Color,
    textPrimary: Color,
    textMuted: Color,
    panelSurface: Color,
    panelBorder: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (checked) accent.copy(alpha = 0.16f) else panelSurface)
            .border(
                width = if (checked) 1.5.dp else 1.dp,
                color = if (checked) accent else panelBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (checked) accent else panelBorder.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = sample,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    ),
                    color = if (checked) onAccent else textPrimary
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (checked) textPrimary else textMuted
            )
        }
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (checked) accent else Color.Transparent)
                .border(1.5.dp, if (checked) accent else textMuted.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = onAccent,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun SurfaceStyleTab(
    label: String,
    selected: Boolean,
    accent: Color,
    onAccent: Color,
    unselectedColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) onAccent else unselectedColor
            )
        )
    }
}

@Composable
private fun MarblePatternChip(
    pattern: MarblePattern,
    tintColor: Color,
    selected: Boolean,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color,
    panelSurface: Color,
    panelBorder: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(74.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) accent.copy(alpha = 0.16f)
                else panelSurface
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else panelBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .border(1.dp, panelBorder, CircleShape)
        ) {
            MarblePreviewSwatch(pattern = pattern, baseColor = tintColor)
        }
        Text(
            text = pattern.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) textPrimary else textSecondary
            ),
            maxLines = 1
        )
    }
}

/**
 * Icono/muestra distintiva para cada textura:
 * Auto (oleaje clásico), Carrara (vetas finas), Vórtice (espiral), Magma (grietas Voronoi),
 * Ágata (anillos), Ónix (humo bipartito), Nácar (facetas cristalinas), Estelar (chispas metálicas).
 */
@Composable
private fun MarblePreviewSwatch(
    pattern: MarblePattern,
    baseColor: Color
) {
    val light = Color(
        red = (baseColor.red + (1f - baseColor.red) * 0.52f).coerceIn(0f, 1f),
        green = (baseColor.green + (1f - baseColor.green) * 0.52f).coerceIn(0f, 1f),
        blue = (baseColor.blue + (1f - baseColor.blue) * 0.52f).coerceIn(0f, 1f),
        alpha = 1f
    )
    val dark = Color(
        red = (baseColor.red * 0.42f).coerceIn(0f, 1f),
        green = (baseColor.green * 0.42f).coerceIn(0f, 1f),
        blue = (baseColor.blue * 0.42f).coerceIn(0f, 1f),
        alpha = 1f
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        when (pattern) {
            MarblePattern.AUTO -> {
                drawRect(Brush.linearGradient(listOf(light, baseColor, dark)))
                val wave = Path().apply {
                    moveTo(0f, h * 0.4f)
                    cubicTo(w * 0.35f, h * 0.1f, w * 0.65f, h * 0.85f, w, h * 0.45f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(wave, dark.copy(alpha = 0.42f))
            }
            MarblePattern.D4 -> {
                drawRect(color = light)
                val v1 = Path().apply {
                    moveTo(0f, h * 0.85f); lineTo(w * 0.45f, h * 0.50f); lineTo(w * 0.90f, h * 0.10f)
                    moveTo(w * 0.45f, h * 0.50f); lineTo(w * 0.80f, h * 0.62f)
                }
                drawPath(v1, dark.copy(alpha = 0.85f), style = Stroke(width = 2.6f))
                val v2 = Path().apply {
                    moveTo(w * 0.10f, h * 0.35f); lineTo(w * 0.55f, h * 0.18f)
                }
                drawPath(v2, baseColor, style = Stroke(width = 1.8f))
            }
            MarblePattern.D6 -> {
                drawRect(Brush.radialGradient(listOf(dark, baseColor)))
                val spiral = Path().apply {
                    moveTo(w * 0.1f, h * 0.5f)
                    cubicTo(w * 0.25f, 0f, w * 0.9f, h * 0.15f, w * 0.65f, h * 0.65f)
                    cubicTo(w * 0.45f, h * 0.95f, w * 0.2f, h * 0.65f, w * 0.48f, h * 0.45f)
                }
                drawPath(spiral, light.copy(alpha = 0.85f), style = Stroke(width = 3.6f))
            }
            MarblePattern.D8 -> {
                drawRect(color = dark)
                val cracks = Path().apply {
                    moveTo(0f, h * 0.28f); lineTo(w * 0.42f, h * 0.48f); lineTo(w, h * 0.20f)
                    moveTo(w * 0.42f, h * 0.48f); lineTo(w * 0.35f, h); moveTo(w * 0.42f, h * 0.48f); lineTo(w * 0.85f, h * 0.90f)
                }
                drawPath(cracks, light, style = Stroke(width = 2.5f))
            }
            MarblePattern.D10 -> {
                drawRect(color = dark)
                drawCircle(color = baseColor, radius = w * 0.44f, style = Stroke(width = 4f))
                drawCircle(color = light, radius = w * 0.28f, style = Stroke(width = 3.2f))
                drawCircle(color = Color.White.copy(alpha = 0.85f), radius = w * 0.11f)
            }
            MarblePattern.D12 -> {
                drawRect(Brush.linearGradient(listOf(Color(0xFF111116), dark, baseColor, light)))
                drawCircle(
                    color = light.copy(alpha = 0.65f),
                    radius = w * 0.28f,
                    center = Offset(w * 0.72f, h * 0.72f)
                )
            }
            MarblePattern.D20 -> {
                drawRect(color = baseColor)
                val f1 = Path().apply {
                    moveTo(w * 0.5f, 0f); lineTo(w, h * 0.5f); lineTo(w * 0.5f, h * 0.5f); close()
                }
                val f2 = Path().apply {
                    moveTo(0f, h * 0.5f); lineTo(w * 0.5f, h * 0.5f); lineTo(w * 0.5f, h); close()
                }
                val f3 = Path().apply {
                    moveTo(w * 0.5f, 0f); lineTo(w * 0.5f, h * 0.5f); lineTo(0f, h * 0.5f); close()
                }
                drawPath(f1, light.copy(alpha = 0.88f))
                drawPath(f2, dark.copy(alpha = 0.65f))
                drawPath(f3, Color.White.copy(alpha = 0.35f))
            }
            MarblePattern.D100 -> {
                drawRect(Brush.radialGradient(listOf(baseColor, dark)))
                listOf(
                    Offset(w * 0.25f, h * 0.30f) to 2.6f,
                    Offset(w * 0.72f, h * 0.24f) to 2.2f,
                    Offset(w * 0.52f, h * 0.55f) to 3.0f,
                    Offset(w * 0.30f, h * 0.74f) to 2.0f,
                    Offset(w * 0.78f, h * 0.68f) to 2.5f
                ).forEach { (pt, r) ->
                    drawCircle(color = Color.White, radius = r, center = pt)
                }
            }
        }
    }
}

@Composable
private fun ColorSelectorSection(
    title: String,
    selectedHex: String,
    presets: List<String>,
    accent: Color,
    textSecondary: Color,
    panelSurface: Color,
    panelBorder: Color,
    selectedBorderColor: Color,
    onPresetSelected: (String) -> Unit,
    onOpenCustomPicker: () -> Unit
) {
    val isCustomSelected = presets.none { it.equals(selectedHex, ignoreCase = true) }
    val selectedColor = parseSafeColor(selectedHex, accent)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                color = textSecondary,
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.SemiBold
            )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dropperBg = if (isCustomSelected) selectedColor else panelSurface
            val dropperIconTint = if (isCustomSelected) {
                if (isLightColor(selectedColor)) Color.Black else Color.White
            } else {
                PreviaTheme.colors.textPrimary
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(dropperBg)
                    .border(
                        width = if (isCustomSelected) 2.dp else 1.dp,
                        color = if (isCustomSelected) selectedBorderColor else panelBorder,
                        shape = CircleShape
                    )
                    .clickable(onClick = onOpenCustomPicker),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Colorize,
                    contentDescription = "Color personalizado",
                    tint = dropperIconTint,
                    modifier = Modifier.size(18.dp)
                )
            }

            presets.forEach { hex ->
                val color = parseSafeColor(hex, Color.White)
                val isSelected = selectedHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) selectedBorderColor else panelBorder,
                            shape = CircleShape
                        )
                        .clickable { onPresetSelected(hex) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (isLightColor(color)) Color.Black else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun parseSafeColor(hex: String, fallback: Color): Color {
    return try {
        Color(AndroidColor.parseColor(hex))
    } catch (_: Throwable) {
        fallback
    }
}

private fun isLightColor(color: Color): Boolean {
    val luminance = 0.299f * color.red + 0.587f * color.green + 0.114f * color.blue
    return luminance > 0.62f
}
