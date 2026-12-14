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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.data.DiceAppearanceRepository
import com.previa.app.data.DiceAppearanceState
import com.previa.app.data.DiceSurfaceStyle
import com.previa.app.data.MarblePattern
import com.previa.app.ui.theme.PreviaTheme

private enum class ActiveColorTarget {
    BODY,
    INK
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiceAppearanceBottomSheet(
    appearance: DiceAppearanceState,
    recentCustomColors: List<String>,
    onAppearanceChanged: (DiceAppearanceState) -> Unit,
    onRecentColorAdded: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = PreviaTheme.colors.accent
    var activeColorTarget by remember { mutableStateOf<ActiveColorTarget?>(null) }

    val bodyColor = remember(appearance.bodyColorHex) { parseSafeColor(appearance.bodyColorHex, Color(0xFF1D4ED8)) }
    val inkColor = remember(appearance.inkColorHex) { parseSafeColor(appearance.inkColorHex, Color.White) }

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
            // Cabecera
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

            // Controles personalizados (atenuados pero interactivos para desactivar modo clásico si el usuario los toca)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (appearance.useDefaultPerDie) 0.52f else 1f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Tipo de textura: Sólido vs Marmoleado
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
                            selected = appearance.surfaceStyle == DiceSurfaceStyle.SOLID,
                            accent = accent,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onAppearanceChanged(
                                    appearance.copy(
                                        useDefaultPerDie = false,
                                        surfaceStyle = DiceSurfaceStyle.SOLID
                                    )
                                )
                            }
                        )
                        SurfaceStyleTab(
                            label = "Marmoleado",
                            selected = appearance.surfaceStyle == DiceSurfaceStyle.MARBLED,
                            accent = accent,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onAppearanceChanged(
                                    appearance.copy(
                                        useDefaultPerDie = false,
                                        surfaceStyle = DiceSurfaceStyle.MARBLED
                                    )
                                )
                            }
                        )
                    }
                }

                // Selector de patrón marmoleado
                AnimatedVisibility(
                    visible = appearance.surfaceStyle == DiceSurfaceStyle.MARBLED,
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
                                    selected = appearance.marblePattern == pattern,
                                    accent = accent,
                                    onClick = {
                                        onAppearanceChanged(
                                            appearance.copy(
                                                useDefaultPerDie = false,
                                                surfaceStyle = DiceSurfaceStyle.MARBLED,
                                                marblePattern = pattern
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // Color del dado
                ColorSelectorSection(
                    title = "COLOR DEL DADO",
                    selectedHex = appearance.bodyColorHex,
                    presets = DiceAppearanceRepository.BODY_COLOR_PRESETS,
                    accent = accent,
                    onPresetSelected = { hex ->
                        onAppearanceChanged(
                            appearance.copy(
                                useDefaultPerDie = false,
                                bodyColorHex = hex
                            )
                        )
                    },
                    onOpenCustomPicker = {
                        activeColorTarget = ActiveColorTarget.BODY
                    }
                )

                // Color de números y puntos
                ColorSelectorSection(
                    title = "COLOR DE NÚMEROS Y PUNTOS",
                    selectedHex = appearance.inkColorHex,
                    presets = DiceAppearanceRepository.INK_COLOR_PRESETS,
                    accent = accent,
                    onPresetSelected = { hex ->
                        onAppearanceChanged(
                            appearance.copy(
                                useDefaultPerDie = false,
                                inkColorHex = hex
                            )
                        )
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
                    ActiveColorTarget.BODY -> onAppearanceChanged(
                        appearance.copy(
                            useDefaultPerDie = false,
                            bodyColorHex = hex
                        )
                    )
                    ActiveColorTarget.INK -> onAppearanceChanged(
                        appearance.copy(
                            useDefaultPerDie = false,
                            inkColorHex = hex
                        )
                    )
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
                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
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

@Composable
private fun MarblePreviewSwatch(
    pattern: MarblePattern,
    baseColor: Color
) {
    val light = Color(
        red = (baseColor.red + (1f - baseColor.red) * 0.45f).coerceIn(0f, 1f),
        green = (baseColor.green + (1f - baseColor.green) * 0.45f).coerceIn(0f, 1f),
        blue = (baseColor.blue + (1f - baseColor.blue) * 0.45f).coerceIn(0f, 1f),
        alpha = 1f
    )
    val dark = Color(
        red = (baseColor.red * 0.48f).coerceIn(0f, 1f),
        green = (baseColor.green * 0.48f).coerceIn(0f, 1f),
        blue = (baseColor.blue * 0.48f).coerceIn(0f, 1f),
        alpha = 1f
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(light, baseColor, dark),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        )
        val seed = pattern.ordinal + 1
        val path = Path().apply {
            moveTo(0f, size.height * (0.25f + (seed % 3) * 0.15f))
            cubicTo(
                size.width * 0.35f, size.height * (0.1f * (seed % 4)),
                size.width * 0.65f, size.height * 0.85f,
                size.width, size.height * (0.3f + (seed % 2) * 0.3f)
            )
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(path = path, color = dark.copy(alpha = 0.35f))

        val vein = Path().apply {
            moveTo(size.width * 0.1f, size.height * 0.85f)
            quadraticTo(
                size.width * (0.45f + (seed % 3) * 0.08f),
                size.height * 0.35f,
                size.width * 0.9f,
                size.height * 0.15f
            )
        }
        drawPath(
            path = vein,
            color = light.copy(alpha = 0.55f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f)
        )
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
            // Botón cuentagotas custom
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
