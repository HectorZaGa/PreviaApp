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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Layers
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.data.GameData
import com.previa.app.ui.theme.PreviaColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiceSettingsBottomSheet(
    currentSides: Int,
    diceCount: Int,
    is3dMode: Boolean,
    randomSingleRule: Boolean,
    onSidesChanged: (Int) -> Unit,
    onCountChanged: (Int) -> Unit,
    onIs3dModeChanged: (Boolean) -> Unit,
    onRandomSingleRuleChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF141418),
        contentColor = PreviaColors.TextPrimary,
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
                    tint = PreviaColors.Fuchsia,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Configuración de Dados",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
            }

            // Cantidad: 1, 2 o 3 dados
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        color = PreviaColors.TextSecondary
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .border(1.dp, PreviaColors.CardBorder, RoundedCornerShape(16.dp))
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1 to "1 Dado", 2 to "2 Dados", 3 to "3 Dados").forEach { (count, label) ->
                        val selected = diceCount == count
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) Color.White else Color.Transparent)
                                .clickable { onCountChanged(count) }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = if (selected) Color(0xFF09090B) else PreviaColors.TextSecondary
                            )
                        }
                    }
                }
            }

            // Caras: icono geométrico del dado con solo el número en el centro
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CARAS DEL DADO",
                        style = MaterialTheme.typography.labelSmall,
                        color = PreviaColors.TextSecondary
                    )
                    Text(
                        text = "Rango: $diceCount – ${currentSides * diceCount}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.sp,
                            fontSize = 11.sp
                        ),
                        color = Color(0xFFF0ABFC),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(PreviaColors.Fuchsia.copy(alpha = 0.16f))
                            .border(1.dp, PreviaColors.Fuchsia.copy(alpha = 0.3f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GameData.DICE_SIDES.chunked(4).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { sides ->
                                val selected = sides == currentSides
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) PreviaColors.Fuchsia
                                            else Color.White.copy(alpha = 0.06f)
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) PreviaColors.Fuchsia else PreviaColors.CardBorder,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable { onSidesChanged(sides) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PolyhedralDieIconBadge(
                                        sides = sides,
                                        selected = selected,
                                        size = 40.dp
                                    )
                                }
                            }
                            repeat(4 - rowItems.size) {
                                Spacer(Modifier.weight(1f))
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
                    color = PreviaColors.TextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .border(1.dp, PreviaColors.CardBorder, RoundedCornerShape(16.dp))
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
                                color = if (selected) Color(0xFF09090B) else PreviaColors.TextSecondary
                            )
                        }
                    }
                }
            }

            // Switch: Reto aleatorio cuando hay múltiples reglas en una misma cara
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
                            color = Color.White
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
                            color = PreviaColors.TextMuted
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = randomSingleRule,
                        onCheckedChange = onRandomSingleRuleChanged,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PreviaColors.Fuchsia,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFF334155)
                        )
                    )
                }
            }

            HorizontalDivider(color = PreviaColors.CardBorder)

            PreviaPrimaryButton(
                text = "LISTO",
                icon = Icons.Rounded.AutoAwesome,
                gradientColors = listOf(PreviaColors.Fuchsia, PreviaColors.Purple),
                onClick = onDismiss
            )
        }
    }
}
