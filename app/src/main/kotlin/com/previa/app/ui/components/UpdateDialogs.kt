package com.previa.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.previa.app.BuildConfig
import com.previa.app.ui.theme.PreviaColors
import com.previa.app.ui.theme.PreviaTheme
import com.previa.app.update.AppReleaseInfo
import com.previa.app.update.AppUpdateStatus
import com.previa.app.update.AppUpdateUiState
import kotlin.math.roundToInt

/**
 * Limpia el texto de notas de GitHub Release para mostrar únicamente una descripción
 * amigable dentro de la app (sin "Full Changelog", enlaces compare ni ruido markdown).
 */
private fun formatReleaseNotesForApp(raw: String): String {
    val lines = raw.lineSequence()
        .map { it.trim() }
        .filter { line ->
            if (line.isEmpty()) return@filter false
            val lower = line.lowercase()
            !lower.contains("full changelog") &&
                !lower.contains("github.com/") &&
                !lower.startsWith("http://") &&
                !lower.startsWith("https://") &&
                !lower.startsWith("<!--") &&
                lower != "## what's changed" &&
                lower != "what's changed"
        }
        .map { line ->
            val noMarkdown = line
                .replace(Regex("^#{1,6}\\s*"), "")
                .replace("**", "")
                .replace("__", "")
                .replace(Regex("\\s+by\\s+@[A-Za-z0-9_-]+\\s+in\\s+https?://\\S+"), "")
                .replace(Regex("\\s+in\\s+https?://\\S+"), "")
                .trim()
            when {
                noMarkdown.startsWith("- ") -> "• " + noMarkdown.removePrefix("- ").trim()
                noMarkdown.startsWith("* ") -> "• " + noMarkdown.removePrefix("* ").trim()
                else -> noMarkdown
            }
        }
        .filter { it.isNotBlank() }
        .toList()

    return if (lines.isEmpty()) {
        "Incluye nuevas funciones, mejoras visuales y correcciones de estabilidad para PreviaApp."
    } else {
        lines.joinToString("\n")
    }
}

@Composable
fun UpdateAvailableDialog(
    updateState: AppUpdateUiState,
    onStartUpdate: (AppReleaseInfo) -> Unit,
    onInstallReadyApk: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onRemindLater: () -> Unit
) {
    val release = updateState.availableRelease ?: return
    val colors = PreviaTheme.colors
    val status = updateState.status
    val isDownloading = status is AppUpdateStatus.Downloading
    val isReady = status is AppUpdateStatus.ReadyToInstall
    val cleanNotes = remember(release.releaseNotes) {
        formatReleaseNotesForApp(release.releaseNotes)
    }

    val primaryButtonColors = ButtonDefaults.buttonColors(
        containerColor = colors.accent,
        contentColor = colors.onAccent,
        disabledContainerColor = colors.buttonSurface,
        disabledContentColor = colors.textMuted
    )

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onRemindLater() },
        containerColor = colors.sheetBackground,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textPrimary,
        icon = {
            Icon(
                imageVector = if (updateState.needsInstallPermission) Icons.Rounded.Security else Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = colors.accentContent,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = if (updateState.needsInstallPermission) {
                    "Permiso de instalación"
                } else {
                    "Nueva actualización disponible"
                },
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (updateState.needsInstallPermission) {
                    Text(
                        text = "Para instalar la actualización, habilita \"Permitir desde esta fuente\" para PreviaApp y luego vuelve a tocar Actualizar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                } else {
                    val sizeMb = if (release.sizeBytes > 0L) {
                        String.format(" · %.1f MB", release.sizeBytes / (1024f * 1024f))
                    } else {
                        ""
                    }
                    Text(
                        text = "v${BuildConfig.BASE_VERSION_NAME} → v${release.version}$sizeMb",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.accentContent,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = cleanNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )

                    if (isDownloading) {
                        val progress = (status as AppUpdateStatus.Downloading).progress
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            color = colors.accent,
                            trackColor = colors.buttonSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                        Text(
                            text = "Descargando actualización... ${(progress * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    } else if (isReady) {
                        Text(
                            text = "Descarga completa. Toca Instalar si el instalador no se abrió automáticamente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PreviaColors.Emerald
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isDownloading) {
                    TextButton(
                        onClick = onRemindLater,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Text(
                            text = "Recordar más tarde",
                            color = colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Spacer(modifier = Modifier.width(8.dp))

                when {
                    updateState.needsInstallPermission -> {
                        Button(
                            onClick = onOpenInstallPermission,
                            colors = primaryButtonColors,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 42.dp)
                        ) {
                            Text("Abrir permisos", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    isReady -> {
                        Button(
                            onClick = onInstallReadyApk,
                            colors = primaryButtonColors,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 42.dp)
                        ) {
                            Text("Instalar ahora", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    else -> {
                        Button(
                            onClick = { onStartUpdate(release) },
                            enabled = !isDownloading,
                            colors = primaryButtonColors,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 42.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isDownloading) "Descargando..." else "Actualizar",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    )
}
