package com.previa.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.R
import com.previa.app.data.DiceRulesRepository
import com.previa.app.ui.theme.AccentContrastUtils
import com.previa.app.ui.theme.PreviaTheme

/**
 * Selector de Color Personalizado adaptado de CustomColorPickerDialog de nfc-bridge-android,
 * incluyendo almacenamiento y selección rápida de colores recientes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomColorPickerBottomSheet(
    initialColor: Color,
    recentColors: List<String> = emptyList(),
    onColorSelected: (Color) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val density = LocalDensity.current

    val initialHsv = remember(initialColor) {
        FloatArray(3).also {
            android.graphics.Color.colorToHSV(initialColor.toArgb(), it)
        }
    }

    var hue by remember(initialColor) {
        mutableFloatStateOf(if (initialHsv[0] == 0f && initialHsv[1] == 0f) 300f else initialHsv[0])
    }
    var saturation by remember(initialColor) { mutableFloatStateOf(initialHsv[1].coerceIn(0f, 1f)) }
    var value by remember(initialColor) { mutableFloatStateOf(initialHsv[2].coerceIn(0f, 1f)) }

    val currentColor = remember(hue, saturation, value) { Color.hsv(hue, saturation, value) }
    val hexString = remember(currentColor) { DiceRulesRepository.colorToHex(currentColor) }
    val argb = currentColor.toArgb()
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF

    var satValBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var hueSliderSize by remember { mutableStateOf(IntSize.Zero) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PreviaTheme.colors.sheetBackground,
        contentColor = PreviaTheme.colors.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.custom_color_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = PreviaTheme.colors.textPrimary
                )
                Text(
                    text = stringResource(R.string.custom_color_reset),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                    color = PreviaTheme.colors.accentContent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            hue = 292f
                            saturation = 0.72f
                            value = 0.94f
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            // Caja 2D Saturación / Valor
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .onSizeChanged { satValBoxSize = it }
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.White, Color.hsv(hue, 1f, 1f))
                        )
                    )
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black)
                        )
                    )
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val w = satValBoxSize.width.toFloat()
                            val h = satValBoxSize.height.toFloat()
                            if (w > 0f && h > 0f) {
                                saturation = (offset.x / w).coerceIn(0f, 1f)
                                value = (1f - (offset.y / h)).coerceIn(0f, 1f)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val w = satValBoxSize.width.toFloat()
                            val h = satValBoxSize.height.toFloat()
                            if (w > 0f && h > 0f) {
                                saturation = (change.position.x / w).coerceIn(0f, 1f)
                                value = (1f - (change.position.y / h)).coerceIn(0f, 1f)
                            }
                        }
                    }
            ) {
                if (satValBoxSize.width > 0 && satValBoxSize.height > 0) {
                    val thumbRadiusPx = with(density) { 12.dp.toPx() }
                    val maxXPx = (satValBoxSize.width - 2 * thumbRadiusPx).coerceAtLeast(0f)
                    val maxYPx = (satValBoxSize.height - 2 * thumbRadiusPx).coerceAtLeast(0f)
                    val offsetX = ((saturation * satValBoxSize.width) - thumbRadiusPx).coerceIn(0f, maxXPx)
                    val offsetY = (((1f - value) * satValBoxSize.height) - thumbRadiusPx).coerceIn(0f, maxYPx)

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetX.toInt(), offsetY.toInt()) }
                            .size(24.dp)
                            .clip(CircleShape)
                            .border(2.5.dp, Color.White, CircleShape)
                            .background(currentColor)
                    )
                }
            }

            // Slider de tono arcoíris
            val rainbowColors = remember {
                listOf(
                    Color.Red, Color(0xFFFF7F00), Color.Yellow, Color.Green,
                    Color.Cyan, Color.Blue, Color(0xFF8B00FF), Color.Magenta, Color.Red
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(CircleShape)
                    .onSizeChanged { hueSliderSize = it }
                    .background(Brush.horizontalGradient(rainbowColors))
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val w = hueSliderSize.width.toFloat()
                            if (w > 0f) hue = (offset.x / w * 360f).coerceIn(0f, 360f)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val w = hueSliderSize.width.toFloat()
                            if (w > 0f) hue = (change.position.x / w * 360f).coerceIn(0f, 360f)
                        }
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                if (hueSliderSize.width > 0) {
                    val thumbRadiusPx = with(density) { 11.dp.toPx() }
                    val maxXPx = (hueSliderSize.width - 2 * thumbRadiusPx).coerceAtLeast(0f)
                    val offsetX = ((hue / 360f * hueSliderSize.width) - thumbRadiusPx).coerceIn(0f, maxXPx)

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetX.toInt(), 0) }
                            .size(22.dp)
                            .clip(CircleShape)
                            .border(2.dp, Color.White, CircleShape)
                            .background(Color.hsv(hue, 1f, 1f))
                    )
                }
            }

            // Muestra, HEX y RGB
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(currentColor)
                        .border(1.5.dp, PreviaTheme.colors.cardBorder, RoundedCornerShape(10.dp))
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PreviaTheme.colors.buttonSurface)
                        .border(1.dp, PreviaTheme.colors.cardBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text("HEX", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = PreviaTheme.colors.textMuted)
                    Text(
                        text = hexString,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        ),
                        color = PreviaTheme.colors.textPrimary
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1.2f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PreviaTheme.colors.buttonSurface)
                        .border(1.dp, PreviaTheme.colors.cardBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text("RGB", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = PreviaTheme.colors.textMuted)
                    Text(
                        text = "$r, $g, $b",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        ),
                        color = PreviaTheme.colors.textPrimary
                    )
                }
            }

            // Últimos colores personalizados usados
            if (recentColors.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.custom_color_recent),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                        color = PreviaTheme.colors.textMuted
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        recentColors.forEach { hex ->
                            val c = DiceRulesRepository.parseColor(hex)
                            val isSelected = hexString.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) PreviaTheme.colors.textPrimary else PreviaTheme.colors.cardBorder,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        val hsv = FloatArray(3)
                                        android.graphics.Color.colorToHSV(c.toArgb(), hsv)
                                        hue = hsv[0]
                                        saturation = hsv[1]
                                        value = hsv[2]
                                    }
                            )
                        }
                    }
                }
            }

            val onCurrentColor = AccentContrastUtils.pickContrastingOnColor(currentColor)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.custom_color_cancel), color = PreviaTheme.colors.textSecondary)
                }
                Button(
                    onClick = { onColorSelected(currentColor) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = currentColor,
                        contentColor = onCurrentColor
                    )
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.custom_color_apply), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconPickerBottomSheet(
    selectedIconId: String,
    accentColor: Color,
    onIconSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PreviaTheme.colors.sheetBackground,
        contentColor = PreviaTheme.colors.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Elegir icono del reto",
                style = MaterialTheme.typography.titleLarge,
                color = PreviaTheme.colors.textPrimary
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
            ) {
                items(DiceRulesRepository.RULE_ICONS, key = { it.id }) { item ->
                    val selected = item.id == selectedIconId
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) accentColor.copy(alpha = 0.22f)
                                else PreviaTheme.colors.buttonSurface
                            )
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) accentColor else PreviaTheme.colors.cardBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onIconSelected(item.id) }
                            .padding(vertical = 12.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = item.vector,
                            contentDescription = item.label,
                            tint = if (selected) accentColor else PreviaTheme.colors.textSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                letterSpacing = 0.sp
                            ),
                            color = if (selected) PreviaTheme.colors.textPrimary else PreviaTheme.colors.textMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
