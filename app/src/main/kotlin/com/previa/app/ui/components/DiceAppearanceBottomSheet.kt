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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.data.DiceAppearanceRepository
import com.previa.app.data.DiceAppearanceState
import com.previa.app.data.DiceSurfaceStyle
import com.previa.app.data.DiceType
import com.previa.app.data.DieSlotAppearance
import com.previa.app.data.MarblePattern
import com.previa.app.ui.theme.PreviaTheme

private enum class ActiveColorTarget {
    BODY,
    INK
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
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = PreviaTheme.colors.accent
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
        containerColor = Color(0xFF13131C),
        contentColor = Color.White,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f))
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
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Apariencia del Dado",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                    Text(
                        text = "Acabado, marmoleado y colores de tinta",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    )
                }
            }

            // Switch apariencia clásica por dado
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(16.dp))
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
                            color = Color.White
                        )
                    )
                    Text(
                        text = "d6 marfil sólido, d4 morado, d6 rojo, d8 oscuro, d10 verde, d12 blanco, d20 azul y d100 dúo",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = Color.White.copy(alpha = 0.58f),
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
                        checkedThumbColor = Color.White,
                        checkedTrackColor = accent,
                        uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
                        uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
                    )
                )
            }

            // Selector individual cuando hay 2 o 3 dados (incluyendo d100)
            if (effectiveCount > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "DADO A PERSONALIZAR",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White.copy(alpha = 0.58f),
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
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
                                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.68f)
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Controles personalizados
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
                            color = Color.White.copy(alpha = 0.58f),
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SurfaceStyleTab(
                            label = "Sólido",
                            selected = editingSlot.surfaceStyle == DiceSurfaceStyle.SOLID,
                            accent = accent,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                applySlotEdit { it.copy(surfaceStyle = DiceSurfaceStyle.SOLID) }
                            }
                        )
                        SurfaceStyleTab(
                            label = "Marmoleado",
                            selected = editingSlot.surfaceStyle == DiceSurfaceStyle.MARBLED,
                            accent = accent,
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
                                color = Color.White.copy(alpha = 0.58f),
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
                    onPresetSelected = { hex ->
                        applySlotEdit { it.copy(inkColorHex = hex) }
                    },
                    onOpenCustomPicker = {
                        activeColorTarget = ActiveColorTarget.INK
                    }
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
                    contentColor = Color.White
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
private fun SurfaceStyleTab(
    label: String,
    selected: Boolean,
    accent: Color,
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
                color = if (selected) Color.White else Color.White.copy(alpha = 0.68f)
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
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(74.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) accent.copy(alpha = 0.16f)
                else Color.White.copy(alpha = 0.04f)
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else Color.White.copy(alpha = 0.10f),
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
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
        ) {
            MarblePreviewSwatch(pattern = pattern, baseColor = tintColor)
        }
        Text(
            text = pattern.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.72f)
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
                // Carrara: fondo luminoso con vetas finas diagonales ramificadas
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
                // Vórtice: espiral fluida central
                drawRect(Brush.radialGradient(listOf(dark, baseColor)))
                val spiral = Path().apply {
                    moveTo(w * 0.1f, h * 0.5f)
                    cubicTo(w * 0.25f, 0f, w * 0.9f, h * 0.15f, w * 0.65f, h * 0.65f)
                    cubicTo(w * 0.45f, h * 0.95f, w * 0.2f, h * 0.65f, w * 0.48f, h * 0.45f)
                }
                drawPath(spiral, light.copy(alpha = 0.85f), style = Stroke(width = 3.6f))
            }
            MarblePattern.D8 -> {
                // Magma: polígonos rotos con grietas brillantes
                drawRect(color = dark)
                val cracks = Path().apply {
                    moveTo(0f, h * 0.28f); lineTo(w * 0.42f, h * 0.48f); lineTo(w, h * 0.20f)
                    moveTo(w * 0.42f, h * 0.48f); lineTo(w * 0.35f, h); moveTo(w * 0.42f, h * 0.48f); lineTo(w * 0.85f, h * 0.90f)
                }
                drawPath(cracks, light, style = Stroke(width = 2.5f))
            }
            MarblePattern.D10 -> {
                // Ágata: anillos concéntricos
                drawRect(color = dark)
                drawCircle(color = baseColor, radius = w * 0.44f, style = Stroke(width = 4f))
                drawCircle(color = light, radius = w * 0.28f, style = Stroke(width = 3.2f))
                drawCircle(color = Color.White.copy(alpha = 0.85f), radius = w * 0.11f)
            }
            MarblePattern.D12 -> {
                // Ónix: contraste ahumado diagonal con nube perlada
                drawRect(Brush.linearGradient(listOf(Color(0xFF111116), dark, baseColor, light)))
                drawCircle(
                    color = light.copy(alpha = 0.65f),
                    radius = w * 0.28f,
                    center = Offset(w * 0.72f, h * 0.72f)
                )
            }
            MarblePattern.D20 -> {
                // Nácar: facetas geométricas / diamantes con brillo distinto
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
                // Estelar: fondo profundo con chispas luminosas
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
    onPresetSelected: (String) -> Unit,
    onOpenCustomPicker: () -> Unit
) {
    val isCustomSelected = presets.none { it.equals(selectedHex, ignoreCase = true) }
    val selectedColor = parseSafeColor(selectedHex, accent)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                color = Color.White.copy(alpha = 0.58f),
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
            val dropperBg = if (isCustomSelected) selectedColor else Color.White.copy(alpha = 0.1f)
            val dropperIconTint = if (isCustomSelected && isLightColor(selectedColor)) {
                Color.Black
            } else {
                Color.White
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(dropperBg)
                    .border(
                        width = if (isCustomSelected) 2.dp else 1.dp,
                        color = if (isCustomSelected) Color.White else Color.White.copy(alpha = 0.25f),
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
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.22f),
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
