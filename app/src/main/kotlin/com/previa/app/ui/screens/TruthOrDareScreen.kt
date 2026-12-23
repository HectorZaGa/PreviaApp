package com.previa.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import kotlin.random.Random

@Composable
fun TruthOrDareScreen(
    onBack: () -> Unit,
    backLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var badgeText by remember { mutableStateOf("Elige tu destino") }
    var badgeColor by remember { mutableStateOf(PreviaColors.Amber) }
    var promptText by remember {
        mutableStateOf("Selecciona abajo si quieres una Verdad incómoda o un Reto atrevido.")
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        PreviaGameTopBar(onBack = onBack, backLabel = backLabel) {
            Text(
                text = "¿Te niegas? = 1 Shot",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color(0xFFFCD34D),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(PreviaColors.Amber.copy(alpha = 0.16f))
                    .border(1.dp, PreviaColors.Amber.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        PreviaGlassCard(
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 36.dp),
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
                    text = badgeText.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(badgeColor.copy(alpha = 0.2f))
                        .border(1.dp, badgeColor.copy(alpha = 0.35f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                )
                Spacer(Modifier.height(26.dp))
                AnimatedContent(
                    targetState = promptText,
                    transitionSpec = {
                        (fadeIn() + scaleIn(initialScale = 0.94f)) togetherWith fadeOut()
                    },
                    label = "truthPrompt"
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
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PreviaPrimaryButton(
                text = "VERDAD",
                icon = Icons.Rounded.QuestionAnswer,
                gradientColors = listOf(PreviaColors.Indigo, PreviaColors.Blue),
                modifier = Modifier.weight(1f),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    badgeText = "Verdad — Responde con sinceridad"
                    badgeColor = Color(0xFFA5B4FC)
                    promptText = GameData.TRUTHS[Random.nextInt(GameData.TRUTHS.size)]
                }
            )
            PreviaPrimaryButton(
                text = "RETO",
                icon = Icons.Rounded.LocalFireDepartment,
                gradientColors = listOf(PreviaColors.Amber, PreviaColors.Orange),
                modifier = Modifier.weight(1f),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    badgeText = "Reto — Cúmplelo o toma Shot"
                    badgeColor = Color(0xFFFCD34D)
                    promptText = GameData.DARES[Random.nextInt(GameData.DARES.size)]
                }
            )
        }
    }
}
