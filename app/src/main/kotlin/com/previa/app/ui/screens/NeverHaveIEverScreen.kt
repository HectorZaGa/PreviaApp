package com.previa.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.data.GameData
import com.previa.app.ui.components.PreviaGameTopBar
import com.previa.app.ui.components.PreviaGlassCard
import com.previa.app.ui.components.PreviaPrimaryButton
import com.previa.app.ui.theme.PreviaColors

@Composable
fun NeverHaveIEverScreen(
    onBack: () -> Unit,
    backLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var isSpicy by remember { mutableStateOf(false) }
    var index by remember { mutableIntStateOf(0) }

    val prompts = if (isSpicy) GameData.NEVER_SPICY else GameData.NEVER_SOFT
    val currentPrompt = prompts[index % prompts.size]
    val accentColor = if (isSpicy) PreviaColors.Rose else PreviaColors.Cyan

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        PreviaGameTopBar(onBack = onBack, backLabel = backLabel) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(PreviaColors.CardSurface)
                    .border(1.dp, PreviaColors.CardBorder, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(false to "Previa", true to "Picante 🔥").forEach { (spicyMode, label) ->
                    val selected = isSpicy == spicyMode
                    val chipBg = when {
                        selected && spicyMode -> PreviaColors.Rose
                        selected -> PreviaColors.Cyan
                        else -> Color.Transparent
                    }
                    val chipFg = when {
                        selected && spicyMode -> Color.White
                        selected -> Color(0xFF09090B)
                        else -> PreviaColors.TextSecondary
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(chipBg)
                            .clickable {
                                if (isSpicy != spicyMode) {
                                    isSpicy = spicyMode
                                    index = 0
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                            color = chipFg
                        )
                    }
                }
            }
        }

        PreviaGlassCard(
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 34.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 310.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "YO NUNCA NUNCA...",
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accentColor.copy(alpha = 0.18f))
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                )
                Spacer(Modifier.height(26.dp))
                AnimatedContent(
                    targetState = currentPrompt,
                    transitionSpec = {
                        (fadeIn() + scaleIn(initialScale = 0.94f)) togetherWith fadeOut()
                    },
                    label = "neverPrompt"
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 23.sp,
                            lineHeight = 32.sp
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(30.dp))
                HorizontalDivider(
                    modifier = Modifier.fillMaxWidth(0.75f),
                    color = Color.White.copy(alpha = 0.10f)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Quien lo haya hecho, toma 1 trago.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = PreviaColors.TextMuted
                )
            }
        }

        PreviaPrimaryButton(
            text = "SIGUIENTE FRASE",
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            gradientColors = if (isSpicy) {
                listOf(PreviaColors.Rose, PreviaColors.Red)
            } else {
                listOf(PreviaColors.Cyan, PreviaColors.Blue)
            },
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                index = (index + 1) % prompts.size
            }
        )
    }
}
