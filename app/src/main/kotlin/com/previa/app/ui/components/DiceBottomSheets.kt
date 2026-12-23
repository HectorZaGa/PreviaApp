package com.previa.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.data.DiceType
import com.previa.app.ui.theme.PreviaColors
import com.previa.app.ui.theme.PreviaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiceSettingsBottomSheet(
    currentDiceType: DiceType,
    diceCount: Int,
    is3dMode: Boolean,
    randomSingleRule: Boolean,
    onDiceTypeChanged: (DiceType) -> Unit,
    onCountChanged: (Int) -> Unit,
    onIs3dModeChanged: (Boolean) -> Unit,
    onRandomSingleRuleChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isPercentileLocked = currentDiceType.isPercentilePair
    val effectiveCount = if (isPercentileLocked) 2 else diceCount
    val rangeMin = if (isPercentileLocked) 1 else effectiveCount
    val rangeMax = if (isPercentileLocked) 100 else currentDiceType.sides * effectiveCount

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.statusBarsPadding(),
        containerColor = PreviaTheme.colors.sheetBackground,
        contentColor = PreviaTheme.colors.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = PreviaTheme.colors.accentContent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Configuración de Dados",
                    style = MaterialTheme.typography.titleLarge,
                    color = PreviaTheme.colors.textPrimary
                )
            }

            // Cantidad: 1, 2 o 3 dados (bloqueado en 2 dados cuando es d100)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = PreviaColors.Cyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "CANTIDAD DE DADOS",
                            style = MaterialTheme.typography.labelSmall,
                            color = PreviaTheme.colors.textSecondary
                        )
                    }

                    if (isPercentileLocked) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = PreviaColors.Amber,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "d100 usa 2 dados",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 0.sp,
                                    fontSize = 11.sp
                                ),
                                color = PreviaColors.Amber
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (isPercentileLocked) 0.55f else 1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .border(1.dp, PreviaTheme.colors.cardBorder, RoundedCornerShape(16.dp))
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1 to "1 Dado", 2 to "2 Dados", 3 to "3 Dados").forEach { (count, label) ->
                        val selected = effectiveCount == count
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) Color.White else Color.Transparent)
                                .clickable(enabled = !isPercentileLocked) { onCountChanged(count) }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = if (selected) Color(0xFF09090B) else PreviaTheme.colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Tipo de dado: D6 puntos (default), D4, D6 números, D8, D10, D12, D20, D100
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TIPO DE DADO",
                        style = MaterialTheme.typography.labelSmall,
                        color = PreviaTheme.colors.textSecondary
                    )
                    Text(
                        text = "Rango: $rangeMin – $rangeMax",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.sp,
                            fontSize = 11.sp
                        ),
                        color = PreviaTheme.colors.accentContent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(PreviaTheme.colors.accentSoft)
                            .border(1.dp, PreviaTheme.colors.accentContent.copy(alpha = 0.35f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DiceType.entries.chunked(4).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { type ->
                                val selected = type == currentDiceType
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) PreviaTheme.colors.accent
                                            else PreviaTheme.colors.buttonSurface
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) PreviaTheme.colors.accent else PreviaTheme.colors.cardBorder,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable { onDiceTypeChanged(type) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PolyhedralDieIconBadge(
                                        sides = type.sides,
                                        selected = selected,
                                        showPips = type.isPips,
                                        size = 40.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Estilo visual: Dados 2D o Dados 3D
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ESTILO VISUAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = PreviaTheme.colors.textSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .border(1.dp, PreviaTheme.colors.cardBorder, RoundedCornerShape(16.dp))
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(false to "Dados 2D", true to "Dados 3D").forEach { (mode3d, label) ->
                        val selected = is3dMode == mode3d
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) Color.White else Color.Transparent)
                                .clickable { onIs3dModeChanged(mode3d) }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = if (selected) Color(0xFF09090B) else PreviaTheme.colors.textSecondary
                            )
                        }
                    }
                }
            }

            PreviaGlassCard(
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reto aleatorio por cara",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = PreviaTheme.colors.textPrimary
                        )
                        Text(
                            text = if (randomSingleRule) {
                                "Si una cara tiene varias reglas, elige solo 1 al azar (misma probabilidad)."
                            } else {
                                "Muestra todas las reglas asignadas a la cara obtenida."
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Normal,
                                letterSpacing = 0.sp,
                                lineHeight = 15.sp
                            ),
                            color = PreviaTheme.colors.textMuted
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = randomSingleRule,
                        onCheckedChange = onRandomSingleRuleChanged,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PreviaTheme.colors.onAccent,
                            checkedTrackColor = PreviaTheme.colors.accent,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFF334155)
                        )
                    )
                }
            }

            HorizontalDivider(color = PreviaTheme.colors.cardBorder)

            PreviaPrimaryButton(
                text = "LISTO",
                icon = Icons.Rounded.AutoAwesome,
                gradientColors = listOf(PreviaTheme.colors.accent, PreviaColors.Purple),
                onClick = onDismiss
            )
        }
    }
}
