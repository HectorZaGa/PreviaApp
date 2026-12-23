package com.previa.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.data.GameData
import com.previa.app.ui.components.PreviaGameTopBar
import com.previa.app.ui.components.PreviaGlassCard
import com.previa.app.ui.components.PreviaGlassChipButton
import com.previa.app.ui.components.PreviaPrimaryButton
import com.previa.app.ui.theme.PreviaColors
import kotlinx.coroutines.launch

@Composable
fun KingsCupScreen(
    onBack: () -> Unit,
    backLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var deck by remember { mutableStateOf(GameData.createShuffledDeck()) }
    var currentCard by remember {
        mutableStateOf(GameData.PlayingCard(value = "K", suit = "♥", isRed = true))
    }
    var ruleTitle by remember { mutableStateOf("Toca la carta para empezar") }
    var ruleDesc by remember { mutableStateOf("Cada carta de la baraja tiene una regla clásica de fiesta.") }

    val scaleAnim = remember { Animatable(1f) }

    fun resetDeck() {
        deck = GameData.createShuffledDeck()
        ruleTitle = "Baraja mezclada"
        ruleDesc = "Toca la carta para sacar la primera."
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun drawCard() {
        if (deck.isEmpty()) {
            resetDeck()
            return
        }
        val drawn = deck.last()
        deck = deck.dropLast(1)
        val rule = GameData.CARD_RULES[drawn.value]
        currentCard = drawn
        ruleTitle = "${drawn.value} — ${rule?.title.orEmpty()}"
        ruleDesc = rule?.description.orEmpty()
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)

        scope.launch {
            scaleAnim.snapTo(0.88f)
            scaleAnim.animateTo(1f, tween(durationMillis = 220))
        }
    }

    val cardColor = if (currentCard.isRed) Color(0xFFE11D48) else Color(0xFF0F172A)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        PreviaGameTopBar(onBack = onBack, backLabel = backLabel) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Cartas: ${deck.size}/52",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 0.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = PreviaColors.TextSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                )
                PreviaGlassChipButton(onClick = ::resetDeck) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.RotateLeft,
                        contentDescription = "Barajar de nuevo",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        PreviaGlassCard(
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(vertical = 28.dp, horizontal = 22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Carta visual
                Box(
                    modifier = Modifier
                        .size(width = 186.dp, height = 264.dp)
                        .graphicsLayer {
                            scaleX = scaleAnim.value
                            scaleY = scaleAnim.value
                        }
                        .shadow(18.dp, RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White)
                        .border(4.dp, Color(0xFFE2E8F0), RoundedCornerShape(20.dp))
                        .clickable(onClick = ::drawCard)
                        .padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = currentCard.value,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Black
                                ),
                                color = cardColor
                            )
                            Text(
                                text = currentCard.suit,
                                fontSize = 24.sp,
                                color = cardColor
                            )
                        }

                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = currentCard.suit,
                                fontSize = 68.sp,
                                color = cardColor
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer { rotationZ = 180f },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = currentCard.value,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Black
                                ),
                                color = cardColor
                            )
                            Text(
                                text = currentCard.suit,
                                fontSize = 24.sp,
                                color = cardColor
                            )
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))
                Text(
                    text = ruleTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color(0xFFFDA4AF),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = ruleDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PreviaColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        PreviaPrimaryButton(
            text = if (deck.isEmpty()) "BARAJAR DE NUEVO" else "SACAR CARTA",
            icon = Icons.Rounded.Layers,
            gradientColors = listOf(PreviaColors.Rose, PreviaColors.Red),
            onClick = ::drawCard
        )
    }
}
