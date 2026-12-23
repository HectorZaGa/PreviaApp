package com.previa.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.previa.app.ui.components.PreviaPrimaryButton
import com.previa.app.ui.theme.PreviaColors
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun SpinBottleScreen(
    onBack: () -> Unit,
    backLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val angleAnim = remember { Animatable(0f) }

    var isSpinning by remember { mutableStateOf(false) }
    var actionText by remember { mutableStateOf("Toca la botella o el botón para girar") }

    fun spinBottle() {
        if (isSpinning) return
        isSpinning = true
        actionText = "Girando..."
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)

        val extraSpins = 1440f + Random.nextInt(1080).toFloat()
        scope.launch {
            angleAnim.animateTo(
                targetValue = angleAnim.value + extraSpins,
                animationSpec = tween(
                    durationMillis = 2600,
                    easing = CubicBezierEasing(0.15f, 0.85f, 0.25f, 1f)
                )
            )
            actionText = GameData.BOTTLE_ACTIONS[Random.nextInt(GameData.BOTTLE_ACTIONS.size)]
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            isSpinning = false
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        PreviaGameTopBar(onBack = onBack, backLabel = backLabel) {
            Text(
                text = "Pon el móvil en la mesa",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.sp
                ),
                color = PreviaColors.TextSecondary
            )
        }

        PreviaGlassCard(
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(vertical = 30.dp, horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(276.dp)
                        .border(2.dp, Color.White.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "•",
                        color = PreviaColors.TextMuted,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                    )
                    Text(
                        text = "•",
                        color = PreviaColors.TextMuted,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                    )
                    Text(
                        text = "•",
                        color = PreviaColors.TextMuted,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 12.dp)
                    )
                    Text(
                        text = "•",
                        color = PreviaColors.TextMuted,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 12.dp)
                    )

                    // Botella vectorizada en Canvas
                    Box(
                        modifier = Modifier
                            .size(width = 88.dp, height = 196.dp)
                            .graphicsLayer { rotationZ = angleAnim.value }
                            .clickable(onClick = ::spinBottle),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height

                            // Tapa dorada
                            drawRoundRect(
                                color = Color(0xFFFBBF24),
                                topLeft = Offset(w * 0.40f, h * 0.03f),
                                size = Size(w * 0.20f, h * 0.06f),
                                cornerRadius = CornerRadius(8f, 8f)
                            )

                            // Cuello de botella
                            val neckPath = Path().apply {
                                moveTo(w * 0.41f, h * 0.09f)
                                lineTo(w * 0.59f, h * 0.09f)
                                lineTo(w * 0.64f, h * 0.30f)
                                lineTo(w * 0.36f, h * 0.30f)
                                close()
                            }
                            drawPath(neckPath, color = Color(0xFF10B981))

                            // Cuerpo principal
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color(0xFF34D399), Color(0xFF059669))
                                ),
                                topLeft = Offset(w * 0.28f, h * 0.30f),
                                size = Size(w * 0.44f, h * 0.62f),
                                cornerRadius = CornerRadius(28f, 28f)
                            )
                            drawRoundRect(
                                color = Color(0xFF6EE7B7),
                                topLeft = Offset(w * 0.28f, h * 0.30f),
                                size = Size(w * 0.44f, h * 0.62f),
                                cornerRadius = CornerRadius(28f, 28f),
                                style = Stroke(width = 4f)
                            )

                            // Etiqueta oscura
                            drawRoundRect(
                                color = Color(0xFF064E3B),
                                topLeft = Offset(w * 0.32f, h * 0.48f),
                                size = Size(w * 0.36f, h * 0.24f),
                                cornerRadius = CornerRadius(14f, 14f)
                            )

                            // Reflejo de cristal
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.28f),
                                topLeft = Offset(w * 0.34f, h * 0.35f),
                                size = Size(w * 0.055f, h * 0.50f),
                                cornerRadius = CornerRadius(8f, 8f)
                            )
                        }
                        Text(
                            text = "SHOT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp
                            ),
                            color = Color(0xFFA7F3D0),
                            modifier = Modifier.padding(top = 38.dp)
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = Color(0xFF6EE7B7),
                    textAlign = TextAlign.Center
                )
            }
        }

        PreviaPrimaryButton(
            text = if (isSpinning) "GIRANDO..." else "GIRAR BOTELLA",
            icon = Icons.Rounded.Refresh,
            gradientColors = listOf(PreviaColors.Emerald, PreviaColors.Teal),
            enabled = !isSpinning,
            onClick = ::spinBottle
        )
    }
}
