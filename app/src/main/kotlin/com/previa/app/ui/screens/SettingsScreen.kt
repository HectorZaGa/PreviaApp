package com.previa.app.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.BuildConfig
import com.previa.app.R
import com.previa.app.update.AppUpdateStatus
import com.previa.app.update.AppUpdateUiState
import com.previa.app.data.AppSettingsRepository
import com.previa.app.data.AppSettingsState
import com.previa.app.data.AppThemeMode
import com.previa.app.data.DiceRulesRepository
import com.previa.app.ui.components.CustomColorPickerBottomSheet
import com.previa.app.ui.components.CustomGradientPickerBottomSheet
import com.previa.app.ui.components.LanguageBottomSheet
import com.previa.app.ui.components.PreviaGlassCard
import com.previa.app.ui.theme.PartyThemePreset
import com.previa.app.ui.theme.PartyThemes
import com.previa.app.ui.theme.PreviaTheme
import com.previa.app.ui.theme.resolveActivePartyTheme
import com.previa.app.ui.theme.resolveCustomGradientColors

@Composable
fun SettingsScreen(
    settings: AppSettingsState,
    updateState: AppUpdateUiState,
    onSettingsChanged: (AppSettingsState) -> Unit,
    onCheckUpdatesClick: () -> Unit,
    onOpenUpdateModalClick: () -> Unit,
    onBack: () -> Unit
) {
    var showColorPicker by remember { mutableStateOf(false) }
    var showGradientPicker by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }

    val preset = resolveActivePartyTheme(settings)
    val customStops = resolveCustomGradientColors(settings)
    val isDarkActive = settings.themeMode == AppThemeMode.DARK ||
        (settings.themeMode == AppThemeMode.SYSTEM && isSystemInDarkTheme())
    val pureBlack = isDarkActive && settings.pureBlackBackground

    val accent = PreviaTheme.colors.accent
    val accentContent = PreviaTheme.colors.accentContent

    val languageLabel = when (settings.language) {
        "es" -> stringResource(R.string.language_spanish)
        "en" -> stringResource(R.string.language_english)
        else -> stringResource(R.string.language_system)
    }

    BackHandler(onBack = onBack)

    val rootBackground = when {
        pureBlack -> Brush.verticalGradient(listOf(Color.Black, Color.Black))
        !isDarkActive -> Brush.verticalGradient(listOf(Color(0xFFF1F5F9), Color(0xFFE2E8F0)))
        settings.backgroundThemeId == AppSettingsRepository.CUSTOM_BG_THEME_ID -> Brush.verticalGradient(customStops)
        else -> Brush.verticalGradient(
            listOf(preset.gradientStart, preset.gradientMid, preset.gradientEnd)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(rootBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            // Header cubre hasta arriba incluyendo barra de notificaciones
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = PreviaTheme.colors.headerSurface,
                tonalElevation = 0.dp
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = PreviaTheme.colors.textPrimary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = accentContent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = PreviaTheme.colors.textPrimary
                        )
                    }
                    HorizontalDivider(color = PreviaTheme.colors.cardBorder)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. Tema de la aplicación
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionTitle(stringResource(R.string.settings_section_theme))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ThemeModeTile(
                            icon = Icons.Rounded.BrightnessAuto,
                            label = stringResource(R.string.theme_system),
                            selected = settings.themeMode == AppThemeMode.SYSTEM,
                            onClick = { onSettingsChanged(settings.copy(themeMode = AppThemeMode.SYSTEM)) },
                            modifier = Modifier.weight(1f)
                        )
                        ThemeModeTile(
                            icon = Icons.Rounded.LightMode,
                            label = stringResource(R.string.theme_light),
                            selected = settings.themeMode == AppThemeMode.LIGHT,
                            onClick = { onSettingsChanged(settings.copy(themeMode = AppThemeMode.LIGHT)) },
                            modifier = Modifier.weight(1f)
                        )
                        ThemeModeTile(
                            icon = Icons.Rounded.DarkMode,
                            label = stringResource(R.string.theme_dark),
                            selected = settings.themeMode == AppThemeMode.DARK,
                            onClick = { onSettingsChanged(settings.copy(themeMode = AppThemeMode.DARK)) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    AnimatedVisibility(
                        visible = isDarkActive,
                        enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                        exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
                    ) {
                        PreviaGlassCard(
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            SettingsSwitchRow(
                                title = stringResource(R.string.pure_black_title),
                                description = stringResource(R.string.pure_black_desc),
                                checked = settings.pureBlackBackground,
                                onCheckedChange = {
                                    onSettingsChanged(settings.copy(pureBlackBackground = it))
                                }
                            )
                        }
                    }
                }

                // 2. Color de acento
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionTitle(stringResource(R.string.settings_section_accent))

                    PreviaGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            // Opción: Color según el fondo (desactiva dinámicos y personalizados)
                            SettingsSwitchRow(
                                title = stringResource(R.string.accent_from_bg_title),
                                description = stringResource(R.string.accent_from_bg_desc),
                                checked = settings.accentFromBackground,
                                onCheckedChange = { enabled ->
                                    onSettingsChanged(
                                        settings.copy(
                                            accentFromBackground = enabled,
                                            dynamicColors = if (enabled) false else settings.dynamicColors
                                        )
                                    )
                                }
                            )

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                HorizontalDivider(color = PreviaTheme.colors.cardBorder)
                                // Opción: Colores dinámicos (desactiva por fondo y personalizados)
                                SettingsSwitchRow(
                                    title = stringResource(R.string.dynamic_colors_title),
                                    description = stringResource(R.string.dynamic_colors_desc),
                                    checked = settings.dynamicColors,
                                    onCheckedChange = { enabled ->
                                        onSettingsChanged(
                                            settings.copy(
                                                dynamicColors = enabled,
                                                accentFromBackground = if (enabled) false else settings.accentFromBackground
                                            )
                                        )
                                    }
                                )
                            }

                            HorizontalDivider(color = PreviaTheme.colors.cardBorder)

                            // Colores personalizados (presets + picker; elegir uno desactiva dynamic y fromBackground)
                            Text(
                                text = stringResource(R.string.custom_colors_label),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = PreviaTheme.colors.textPrimary
                            )

                            val customActive = !settings.dynamicColors && !settings.accentFromBackground
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppSettingsRepository.ACCENT_PRESETS.forEach { (presetColor, hex) ->
                                    val selected = customActive && settings.accentHex.equals(hex, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(presetColor.copy(alpha = if (customActive) 1f else 0.45f))
                                            .border(
                                                width = if (selected) 2.5.dp else 0.dp,
                                                color = if (selected) PreviaTheme.colors.textPrimary else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                onSettingsChanged(
                                                    settings.copy(
                                                        dynamicColors = false,
                                                        accentFromBackground = false,
                                                        accentHex = hex
                                                    )
                                                )
                                            }
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(PreviaTheme.colors.buttonSurface)
                                        .border(1.dp, PreviaTheme.colors.buttonBorder, CircleShape)
                                        .clickable { showColorPicker = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.custom_color_title),
                                        tint = PreviaTheme.colors.textPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            HorizontalDivider(color = PreviaTheme.colors.cardBorder)

                            // Protección automática de contraste
                            SettingsSwitchRow(
                                title = stringResource(R.string.adaptive_contrast_title),
                                description = stringResource(R.string.adaptive_contrast_desc),
                                checked = settings.adaptiveContrast,
                                onCheckedChange = {
                                    onSettingsChanged(settings.copy(adaptiveContrast = it))
                                }
                            )
                        }
                    }
                }

                // 3. Fondo (7 ambientes + Personalizado)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionTitle(stringResource(R.string.settings_section_background))

                    PreviaGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        val allBgItems = PartyThemes.map { it as PartyThemePreset? } + listOf<PartyThemePreset?>(null)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            allBgItems.chunked(2).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowItems.forEach { bg ->
                                        if (bg != null) {
                                            BackgroundPresetChip(
                                                preset = bg,
                                                selected = bg.id == settings.backgroundThemeId,
                                                onClick = {
                                                    onSettingsChanged(settings.copy(backgroundThemeId = bg.id))
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        } else {
                                            CustomBackgroundChip(
                                                stops = customStops,
                                                selected = settings.backgroundThemeId == AppSettingsRepository.CUSTOM_BG_THEME_ID,
                                                onClick = {
                                                    onSettingsChanged(
                                                        settings.copy(
                                                            backgroundThemeId = AppSettingsRepository.CUSTOM_BG_THEME_ID
                                                        )
                                                    )
                                                    showGradientPicker = true
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Idioma
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionTitle(stringResource(R.string.settings_section_language))

                    PreviaGlassCard(
                        onClick = { showLanguageSheet = true },
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.language_title),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = PreviaTheme.colors.textPrimary
                                )
                                Text(
                                    text = languageLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Normal,
                                        letterSpacing = 0.sp
                                    ),
                                    color = accentContent
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = PreviaTheme.colors.textMuted
                            )
                        }
                    }
                }

                // 5. Actualizaciones
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionTitle("Actualizaciones")

                    val status = updateState.status
                    val statusDescription = when (status) {
                        is AppUpdateStatus.Idle -> "Versión instalada: v${BuildConfig.BASE_VERSION_NAME}"
                        is AppUpdateStatus.Checking -> "Buscando nuevas versiones en GitHub..."
                        is AppUpdateStatus.UpToDate -> "Estás al día (v${status.checkedVersion})"
                        is AppUpdateStatus.UpdateAvailable -> "Nueva versión v${status.release.version} disponible"
                        is AppUpdateStatus.Downloading -> "Descargando v${status.release.version} (${(status.progress * 100).toInt()}%)..."
                        is AppUpdateStatus.ReadyToInstall -> "v${status.release.version} lista para instalar"
                        is AppUpdateStatus.NoReleasesYet -> "Aún no hay releases publicados en GitHub"
                        is AppUpdateStatus.Error -> "Error al comprobar: ${status.message}"
                    }

                    PreviaGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Column {
                            if (updateState.hasUpdateAvailable && updateState.availableRelease != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenUpdateModalClick() }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(PreviaTheme.colors.accentSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SystemUpdate,
                                            contentDescription = null,
                                            tint = accentContent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "Actualizar a v${updateState.availableRelease!!.version}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = PreviaTheme.colors.textPrimary
                                        )
                                        Text(
                                            text = statusDescription,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Normal,
                                                letterSpacing = 0.sp,
                                                lineHeight = 15.sp
                                            ),
                                            color = accentContent
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = accentContent
                                    )
                                }
                                HorizontalDivider(color = PreviaTheme.colors.cardBorder)
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = status !is AppUpdateStatus.Checking && status !is AppUpdateStatus.Downloading) {
                                        onCheckUpdatesClick()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(PreviaTheme.colors.accentSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (status is AppUpdateStatus.Checking) {
                                        CircularProgressIndicator(
                                            color = accentContent,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = accentContent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Buscar actualización",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = PreviaTheme.colors.textPrimary
                                    )
                                    Text(
                                        text = statusDescription,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Normal,
                                            letterSpacing = 0.sp,
                                            lineHeight = 15.sp
                                        ),
                                        color = if (updateState.hasUpdateAvailable) accentContent else PreviaTheme.colors.textMuted
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "PreviaApp v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Normal,
                            letterSpacing = 0.sp
                        ),
                        color = PreviaTheme.colors.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                }
            }
        }
    }

    if (showColorPicker) {
        CustomColorPickerBottomSheet(
            initialColor = accent,
            recentColors = settings.recentCustomColors,
            onColorSelected = { selectedColor ->
                val hex = DiceRulesRepository.colorToHex(selectedColor)
                onSettingsChanged(
                    settings.copy(
                        dynamicColors = false,
                        accentFromBackground = false,
                        accentHex = hex,
                        recentCustomColors = AppSettingsRepository.addRecentColor(
                            settings.recentCustomColors,
                            hex
                        )
                    )
                )
                showColorPicker = false
            },
            onDismiss = { showColorPicker = false }
        )
    }

    if (showGradientPicker) {
        CustomGradientPickerBottomSheet(
            initialGradientColors = settings.customBackgroundColors,
            onGradientSelected = { chosenStops ->
                onSettingsChanged(
                    settings.copy(
                        backgroundThemeId = AppSettingsRepository.CUSTOM_BG_THEME_ID,
                        customBackgroundColors = chosenStops
                    )
                )
                showGradientPicker = false
            },
            onDismiss = { showGradientPicker = false }
        )
    }

    if (showLanguageSheet) {
        LanguageBottomSheet(
            currentLanguage = settings.language,
            onLanguageSelected = { code ->
                onSettingsChanged(settings.copy(language = code))
                showLanguageSheet = false
            },
            onDismiss = { showLanguageSheet = false }
        )
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = PreviaTheme.colors.accentContent,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun ThemeModeTile(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = PreviaTheme.colors.accentContent
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) PreviaTheme.colors.accentSoft
                else PreviaTheme.colors.cardSurface
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else PreviaTheme.colors.cardBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) accent else PreviaTheme.colors.textSecondary,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.sp
            ),
            color = if (selected) accent else PreviaTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = PreviaTheme.colors.textPrimary
            )
            Text(
                text = description,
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
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PreviaTheme.colors.onAccent,
                checkedTrackColor = PreviaTheme.colors.accent,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFF475569)
            )
        )
    }
}

@Composable
private fun BackgroundPresetChip(
    preset: PartyThemePreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) PreviaTheme.colors.accentSoft
                else PreviaTheme.colors.buttonSurface
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) PreviaTheme.colors.accentContent else PreviaTheme.colors.cardBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    Brush.linearGradient(
                        listOf(preset.gradientStart, preset.gradientMid, preset.gradientEnd)
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
        )
        Text(
            text = preset.name,
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 0.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = PreviaTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CustomBackgroundChip(
    stops: List<Color>,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) PreviaTheme.colors.accentSoft
                else PreviaTheme.colors.buttonSurface
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) PreviaTheme.colors.accentContent else PreviaTheme.colors.cardBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Brush.linearGradient(stops))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = stringResource(R.string.custom_bg_title),
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 0.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = PreviaTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
