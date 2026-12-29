package com.previa.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.data.PreviaScreen
import com.previa.app.multiplayer.RoomState
import com.previa.app.ui.components.PreviaGlassCard
import com.previa.app.ui.theme.PreviaColors
import com.previa.app.ui.theme.PreviaTheme

private data class GameMenuItem(
    val screen: PreviaScreen,
    val badge: String,
    val subtitleTag: String?,
    val title: String,
    val description: String,
    val badgeColor: Color,
    val iconGradient: List<Color>,
    val icon: ImageVector,
    val isPrimary: Boolean = false
)

private val MENU_ITEMS = listOf(
    GameMenuItem(
        screen = PreviaScreen.Dice,
        badge = "#1 Principal",
        subtitleTag = "d4 • d6 • d8 • d10 • d12 • d20 • d100",
        title = "Dados de Tragos",
        description = "Lanza 1 o 2 dados poliédricos con castigos dinámicos según el resultado.",
        badgeColor = PreviaColors.Fuchsia,
        iconGradient = listOf(PreviaColors.Fuchsia, PreviaColors.Purple),
        icon = Icons.Rounded.Casino,
        isPrimary = true
    ),
    GameMenuItem(
        screen = PreviaScreen.GuessWho,
        badge = "En la Frente",
        subtitleTag = null,
        title = "Adivina Quién",
        description = "Escribe un personaje secreto, póntelo en la frente y adivina quién eres.",
        badgeColor = PreviaColors.Indigo,
        iconGradient = listOf(PreviaColors.Indigo, PreviaColors.Purple),
        icon = Icons.Rounded.PersonSearch
    ),
    GameMenuItem(
        screen = PreviaScreen.NeverHaveIEver,
        badge = "Clásico Grupal",
        subtitleTag = null,
        title = "Yo Nunca Nunca",
        description = "Confesiones incómodas. Si lo has hecho, te toca beber.",
        badgeColor = PreviaColors.Cyan,
        iconGradient = listOf(PreviaColors.Cyan, PreviaColors.Blue),
        icon = Icons.Rounded.BackHand
    ),
    GameMenuItem(
        screen = PreviaScreen.TruthOrDare,
        badge = "Intenso",
        subtitleTag = null,
        title = "Verdad, Reto o Shot",
        description = "Responde con sinceridad, cumple el desafío o tómate un shot.",
        badgeColor = PreviaColors.Amber,
        iconGradient = listOf(PreviaColors.Amber, PreviaColors.Orange),
        icon = Icons.Rounded.Bolt
    ),
    GameMenuItem(
        screen = PreviaScreen.SpinBottle,
        badge = "Azar Puro",
        subtitleTag = null,
        title = "La Botella Giratoria",
        description = "Coloca el teléfono en el centro, gira y descubre quién bebe.",
        badgeColor = PreviaColors.Emerald,
        iconGradient = listOf(PreviaColors.Emerald, PreviaColors.Teal),
        icon = Icons.Rounded.Explore
    ),
    GameMenuItem(
        screen = PreviaScreen.KingsCup,
        badge = "Baraja Inglesa",
        subtitleTag = null,
        title = "Copa de Reyes (Cartas)",
        description = "Saca una carta por turno; cada valor tiene una regla especial.",
        badgeColor = PreviaColors.Rose,
        iconGradient = listOf(PreviaColors.Rose, PreviaColors.Red),
        icon = Icons.Rounded.WorkspacePremium
    )
)

@Composable
fun HomeMenuScreen(
    onOpenGame: (PreviaScreen) -> Unit,
    roomState: RoomState = RoomState(),
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Banner de bienvenida
        PreviaGlassCard(
            shape = RoundedCornerShape(26.dp),
            contentPadding = PaddingValues(22.dp)
        ) {
            val partyBadgeColor = if (PreviaTheme.colors.isDarkTheme) {
                Color(0xFF67E8F9)
            } else {
                PreviaTheme.colors.accentContent
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (PreviaTheme.colors.isDarkTheme) Color.White.copy(alpha = 0.10f)
                        else PreviaTheme.colors.accentSoft
                    )
                    .border(
                        1.dp,
                        if (PreviaTheme.colors.isDarkTheme) Color.White.copy(alpha = 0.12f)
                        else PreviaTheme.colors.accentContent.copy(alpha = 0.25f),
                        RoundedCornerShape(50)
                    )
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Celebration,
                    contentDescription = null,
                    tint = partyBadgeColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Modo Fiesta Activo",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 0.2.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = partyBadgeColor
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "¿A qué jugamos hoy?",
                style = MaterialTheme.typography.displaySmall,
                color = PreviaTheme.colors.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Elige un juego de la lista, prepara los vasos y recuerda beber con responsabilidad.",
                style = MaterialTheme.typography.bodyMedium,
                color = PreviaTheme.colors.textSecondary
            )
        }

        // Acceso rápido a Salas Multiplayer (QR + Wi-Fi)
        PreviaGlassCard(
            onClick = { onOpenGame(PreviaScreen.MultiplayerLobby) },
            shape = RoundedCornerShape(20.dp),
            borderColor = PreviaTheme.colors.accent.copy(alpha = if (roomState.isActive) 0.65f else 0.35f),
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Brush.linearGradient(listOf(PreviaColors.Cyan, PreviaColors.Indigo))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = "Salas Multiplayer",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (roomState.isActive) "SALA ACTIVA · ${roomState.roomCode}" else "QR · WI-FI · 4G/5G · NEARBY · BT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.4.sp
                        ),
                        color = PreviaTheme.colors.accentContent
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (roomState.isActive) "Volver al Lobby (${roomState.players.size})" else "Salas Multiplayer",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                        color = PreviaTheme.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (roomState.isActive) {
                            if (roomState.isOwner) "Eres anfitrión · Gestiona turnos y lanza juegos"
                            else "Conectado a la sala de tus amigos"
                        } else {
                            "Crea una sala o escanea el QR para jugar sincronizados."
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                        color = PreviaTheme.colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(PreviaTheme.colors.buttonSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = PreviaTheme.colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Encabezado de lista
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "JUEGOS DISPONIBLES (${MENU_ITEMS.size})",
                style = MaterialTheme.typography.labelSmall,
                color = PreviaTheme.colors.onBackgroundMuted
            )
            Text(
                text = "Toca para empezar",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.sp
                ),
                color = PreviaTheme.colors.onBackgroundMuted
            )
        }

        // Tarjetas de juegos
        MENU_ITEMS.forEach { item ->
            PreviaGlassCard(
                onClick = { onOpenGame(item.screen) },
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(item.iconGradient)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.title,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (item.isPrimary) {
                                Text(
                                    text = item.badge.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = item.badgeColor,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(item.badgeColor.copy(alpha = 0.2f))
                                        .border(
                                            1.dp,
                                            item.badgeColor.copy(alpha = 0.35f),
                                            RoundedCornerShape(6.dp)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            } else {
                                Text(
                                    text = item.badge,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 0.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = item.badgeColor
                                )
                            }
                        }
                        if (item.subtitleTag != null) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.subtitleTag,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = 0.sp
                                ),
                                color = PreviaTheme.colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                            color = PreviaTheme.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = PreviaTheme.colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(PreviaTheme.colors.buttonSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = PreviaTheme.colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
