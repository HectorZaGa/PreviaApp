package com.previa.app.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.data.CustomDiceRule
import com.previa.app.data.DiceRuleProfile
import com.previa.app.data.DiceRulesRepository
import com.previa.app.data.DiceRulesState
import com.previa.app.data.PreviaScreen
import com.previa.app.data.SharedRulesPayload
import com.previa.app.ui.components.CustomColorPickerBottomSheet
import com.previa.app.ui.components.IconPickerBottomSheet
import com.previa.app.ui.components.PreviaGlassCard
import com.previa.app.ui.components.PreviaGlassChipButton
import com.previa.app.ui.theme.AccentContrastUtils
import com.previa.app.ui.theme.PartyThemePreset
import com.previa.app.ui.theme.PreviaColors
import com.previa.app.ui.theme.PreviaTheme

private val EditIconBlue = Color(0xFF3B82F6)

@Composable
fun RulesManagementScreen(
    themePreset: PartyThemePreset,
    currentSides: Int,
    rulesState: DiceRulesState,
    recentCustomColors: List<String>,
    onRecentColorAdded: (String) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectProfile: (Long) -> Unit,
    onCreateProfile: (String) -> Unit,
    onRenameProfile: (Long, String) -> Unit,
    onDuplicateProfile: (Long) -> Unit,
    onDeleteProfile: (Long) -> Unit,
    onAddRule: () -> CustomDiceRule,
    onDuplicateRule: (CustomDiceRule) -> CustomDiceRule,
    onUpdateRule: (CustomDiceRule) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onClearAll: () -> Unit,
    onImportSharedProfile: (SharedRulesPayload) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var expandedRuleId by remember { mutableStateOf<Long?>(null) }
    var pendingScrollToRuleId by remember { mutableStateOf<Long?>(null) }
    var colorPickerRule by remember { mutableStateOf<CustomDiceRule?>(null) }
    var iconPickerRule by remember { mutableStateOf<CustomDiceRule?>(null) }
    var facePickerRule by remember { mutableStateOf<CustomDiceRule?>(null) }
    var showProfilesSheet by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    val sortedRules = remember(rulesState.rules) {
        rulesState.rules.sortedBy { it.face }
    }

    LaunchedEffect(pendingScrollToRuleId, sortedRules) {
        val targetId = pendingScrollToRuleId ?: return@LaunchedEffect
        val targetIndex = sortedRules.indexOfFirst { it.id == targetId }
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
            pendingScrollToRuleId = null
        }
    }

    BackHandler(onBack = onBack)

    val rootBackground = when {
        PreviaTheme.colors.isPureBlack -> Brush.verticalGradient(listOf(Color.Black, Color.Black))
        !PreviaTheme.colors.isDarkTheme -> Brush.verticalGradient(listOf(Color(0xFFF1F5F9), Color(0xFFE2E8F0)))
        else -> Brush.verticalGradient(
            listOf(themePreset.gradientStart, themePreset.gradientMid, themePreset.gradientEnd)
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
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Volver",
                                    tint = PreviaTheme.colors.textPrimary
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = PreviaColors.Amber,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Reglas",
                                style = MaterialTheme.typography.titleLarge,
                                color = PreviaTheme.colors.textPrimary
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { showImportDialog = true }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Importar reglas",
                                    tint = PreviaTheme.colors.textPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    shareRuleProfile(
                                        context = context,
                                        profile = rulesState.activeProfile,
                                        sides = currentSides
                                    )
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Compartir reglas",
                                    tint = PreviaTheme.colors.textPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = PreviaTheme.colors.cardBorder)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Selector de perfil de reglas guardado
                PreviaGlassCard(
                    onClick = { showProfilesSheet = true },
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderSpecial,
                                contentDescription = null,
                                tint = PreviaTheme.colors.accentContent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "PERFIL DE REGLAS",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = PreviaTheme.colors.textMuted
                                )
                                Text(
                                    text = rulesState.activeProfile.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = PreviaTheme.colors.textPrimary
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${rulesState.profiles.size}",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                color = PreviaTheme.colors.accentContent
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Cambiar perfil",
                                tint = PreviaTheme.colors.textMuted
                            )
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
                                text = "Mostrar retos y tragos al lanzar",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = PreviaTheme.colors.textPrimary
                            )
                            Text(
                                text = "Caras disponibles: 1 al $currentSides (dado de $currentSides caras)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = 0.sp
                                ),
                                color = PreviaTheme.colors.textMuted
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = rulesState.enabled,
                            onCheckedChange = onToggleEnabled,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PreviaTheme.colors.onAccent,
                                checkedTrackColor = PreviaTheme.colors.accent,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = Color(0xFF475569)
                            )
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    if (sortedRules.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            PreviaGlassCard(
                                shape = RoundedCornerShape(24.dp),
                                contentPadding = PaddingValues(28.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(PreviaTheme.colors.buttonSurface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = PreviaTheme.colors.textMuted,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = "Aún no has creado reglas",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PreviaTheme.colors.textPrimary
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Pulsa el botón '+' abajo a la derecha para asignar un reto, color e icono a cualquier cara del 1 al $currentSides.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PreviaTheme.colors.textMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 86.dp)
                        ) {
                            items(sortedRules, key = { it.id }) { rule ->
                                val isExpanded = expandedRuleId == rule.id
                                CollapsibleRuleCard(
                                    rule = rule,
                                    currentSides = currentSides,
                                    expanded = isExpanded,
                                    onExpand = { expandedRuleId = rule.id },
                                    onConfirm = { updated ->
                                        onUpdateRule(updated)
                                        expandedRuleId = null
                                    },
                                    onDuplicate = { draft ->
                                        val copy = onDuplicateRule(draft)
                                        expandedRuleId = copy.id
                                        pendingScrollToRuleId = copy.id
                                    },
                                    onDelete = {
                                        if (expandedRuleId == rule.id) expandedRuleId = null
                                        onDeleteRule(rule.id)
                                    },
                                    onOpenFacePicker = { draft ->
                                        onUpdateRule(draft)
                                        facePickerRule = draft
                                    },
                                    onOpenColorPicker = { draft ->
                                        onUpdateRule(draft)
                                        colorPickerRule = draft
                                    },
                                    onOpenIconPicker = { draft ->
                                        onUpdateRule(draft)
                                        iconPickerRule = draft
                                    },
                                    onLiveUpdate = onUpdateRule
                                )
                            }
                        }
                    }

                    FloatingActionButton(
                        onClick = {
                            val created = onAddRule()
                            expandedRuleId = created.id
                            pendingScrollToRuleId = created.id
                        },
                        shape = CircleShape,
                        containerColor = PreviaTheme.colors.accent,
                        contentColor = PreviaTheme.colors.onAccent,
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Añadir regla",
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = {
                            expandedRuleId = null
                            onClearAll()
                        }) {
                            Text(
                                text = "Vaciar lista",
                                color = Color(0xFFFDA4AF),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${sortedRules.size} ${if (sortedRules.size == 1) "regla" else "reglas"}",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                            color = PreviaTheme.colors.textMuted
                        )
                    }
                }
            }
        }

    facePickerRule?.let { targetRule ->
        val latest = rulesState.rules.firstOrNull { it.id == targetRule.id } ?: targetRule
        FacePickerBottomSheet(
            selectedFace = latest.face,
            maxSides = currentSides,
            accentColor = DiceRulesRepository.parseColor(latest.colorHex),
            onFaceSelected = { face ->
                onUpdateRule(latest.copy(face = face))
                facePickerRule = null
            },
            onDismiss = { facePickerRule = null }
        )
    }

    colorPickerRule?.let { targetRule ->
        val latest = rulesState.rules.firstOrNull { it.id == targetRule.id } ?: targetRule
        CustomColorPickerBottomSheet(
            initialColor = DiceRulesRepository.parseColor(latest.colorHex),
            recentColors = recentCustomColors,
            onColorSelected = { selectedColor ->
                val hex = DiceRulesRepository.colorToHex(selectedColor)
                onRecentColorAdded(hex)
                onUpdateRule(latest.copy(colorHex = hex))
                colorPickerRule = null
            },
            onDismiss = { colorPickerRule = null }
        )
    }

    iconPickerRule?.let { targetRule ->
        val latest = rulesState.rules.firstOrNull { it.id == targetRule.id } ?: targetRule
        IconPickerBottomSheet(
            selectedIconId = latest.iconId,
            accentColor = DiceRulesRepository.parseColor(latest.colorHex),
            onIconSelected = { iconId ->
                onUpdateRule(latest.copy(iconId = iconId))
                iconPickerRule = null
            },
            onDismiss = { iconPickerRule = null }
        )
    }

    if (showProfilesSheet) {
        RuleProfilesBottomSheet(
            profiles = rulesState.profiles,
            activeProfileId = rulesState.activeProfile.id,
            onSelectProfile = { id ->
                expandedRuleId = null
                onSelectProfile(id)
                showProfilesSheet = false
            },
            onCreateProfile = { name ->
                expandedRuleId = null
                onCreateProfile(name)
            },
            onRenameProfile = onRenameProfile,
            onDuplicateProfile = { id ->
                expandedRuleId = null
                onDuplicateProfile(id)
            },
            onShareProfile = { profile ->
                shareRuleProfile(
                    context = context,
                    profile = profile,
                    sides = currentSides
                )
            },
            onOpenImport = {
                showProfilesSheet = false
                showImportDialog = true
            },
            onDeleteProfile = onDeleteProfile,
            onDismiss = { showProfilesSheet = false }
        )
    }

    if (showImportDialog) {
        ImportRulesDialog(
            onImport = { payload ->
                expandedRuleId = null
                onImportSharedProfile(payload)
                showImportDialog = false
            },
            onDismiss = { showImportDialog = false }
        )
    }
}

private fun shareRuleProfile(
    context: Context,
    profile: DiceRuleProfile,
    sides: Int
) {
    runCatching {
        val link = DiceRulesRepository.encodeShareLink(profile = profile, sides = sides)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, link)
        }
        val chooser = Intent.createChooser(sendIntent, "Compartir reglas de PreviaApp").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}

@Composable
private fun ImportRulesDialog(
    onImport: (SharedRulesPayload) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val initialClipboard = remember {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        if (DiceRulesRepository.decodeShareText(clip) != null) clip else ""
    }
    var rawText by remember { mutableStateOf(initialClipboard) }
    val parsed = remember(rawText) { DiceRulesRepository.decodeShareText(rawText) }
    val accent = PreviaTheme.colors.accentContent

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PreviaTheme.colors.sheetBackground,
        titleContentColor = PreviaTheme.colors.textPrimary,
        textContentColor = PreviaTheme.colors.textSecondary,
        title = { Text("Importar perfil de reglas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Pega el mensaje completo o el enlace previaapp://rules?... que te compartieron:",
                    style = MaterialTheme.typography.bodySmall,
                    color = PreviaTheme.colors.textSecondary
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholder = {
                        Text("previaapp://rules?p=...", color = PreviaTheme.colors.textMuted, fontSize = 12.sp)
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (clip.isNotBlank()) rawText = clip
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Pegar del portapapeles", color = accent)
                }

                if (parsed != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "Detectado: \"${parsed.profileName}\" (${parsed.rules.size} reglas · dado d${parsed.sides})",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = PreviaTheme.colors.textPrimary
                        )
                    }
                } else if (rawText.isNotBlank()) {
                    Text(
                        text = "No se encontró un enlace válido de PreviaApp en ese texto.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PreviaColors.Rose
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = parsed != null,
                onClick = { parsed?.let(onImport) }
            ) {
                Text("Importar", color = if (parsed != null) accent else PreviaTheme.colors.textMuted, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = PreviaTheme.colors.textMuted)
            }
        }
    )
}

@Composable
private fun CollapsibleRuleCard(
    rule: CustomDiceRule,
    currentSides: Int,
    expanded: Boolean,
    onExpand: () -> Unit,
    onConfirm: (CustomDiceRule) -> Unit,
    onDuplicate: (CustomDiceRule) -> Unit,
    onDelete: () -> Unit,
    onOpenFacePicker: (CustomDiceRule) -> Unit,
    onOpenColorPicker: (CustomDiceRule) -> Unit,
    onOpenIconPicker: (CustomDiceRule) -> Unit,
    onLiveUpdate: (CustomDiceRule) -> Unit
) {
    val accentColor = DiceRulesRepository.parseColor(rule.colorHex)
    val iconVector = DiceRulesRepository.iconFor(rule.iconId)
    val displayTitle = rule.title.ifBlank { "Regla de Cara ${rule.face}" }
    val isOutOfRange = rule.face > currentSides

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accentColor,
        unfocusedBorderColor = PreviaTheme.colors.cardBorder,
        focusedTextColor = PreviaTheme.colors.textPrimary,
        unfocusedTextColor = PreviaTheme.colors.textPrimary,
        focusedContainerColor = PreviaTheme.colors.buttonSurface,
        unfocusedContainerColor = PreviaTheme.colors.buttonSurface,
        cursorColor = accentColor
    )

    PreviaGlassCard(
        shape = RoundedCornerShape(18.dp),
        borderColor = accentColor.copy(alpha = if (expanded) 0.65f else 0.42f),
        borderWidth = 1.5.dp,
        containerColor = PreviaTheme.colors.cardSurface,
        contentPadding = PaddingValues(14.dp)
    ) {
        if (!expanded) {
            // Vista comprimida: icono editar azul SIN contenedor
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (isOutOfRange) 0.62f else 1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "CARA ${rule.face}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = accentColor
                        )
                        if (isOutOfRange) {
                            Text(
                                text = "Fuera de d$currentSides",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.sp
                                ),
                                color = PreviaTheme.colors.textMuted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(PreviaTheme.colors.buttonSurface)
                                    .padding(horizontal = 7.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = PreviaTheme.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (rule.description.isNotBlank()) {
                        Text(
                            text = rule.description,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Normal,
                                letterSpacing = 0.sp
                            ),
                            color = PreviaTheme.colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val linkedTarget = PreviaScreen.fromNameOrNull(rule.linkedGame)
                    if (linkedTarget != null) {
                        Spacer(Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SportsEsports,
                                contentDescription = null,
                                tint = PreviaColors.Cyan,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Redirige a ${linkedTarget.displayName}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    letterSpacing = 0.sp
                                ),
                                color = PreviaColors.Cyan
                            )
                        }
                    }
                }
                IconButton(onClick = onExpand) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Editar regla",
                        tint = EditIconBlue,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Fila superior: selector cómodo de cara + confirmar y borrar SIN contenedores
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(accentColor.copy(alpha = 0.16f))
                            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .clickable { onOpenFacePicker(rule) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Cara ${rule.face}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = accentColor
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Elegir cara",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onConfirm(rule) }) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Confirmar cambios",
                                tint = PreviaColors.Emerald,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        IconButton(onClick = { onDuplicate(rule) }) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Duplicar regla",
                                tint = PreviaColors.Cyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Eliminar regla",
                                tint = Color(0xFFFDA4AF),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Inputs con mayúscula automática en la primera letra
                OutlinedTextField(
                    value = rule.title,
                    onValueChange = { onLiveUpdate(rule.copy(title = it)) },
                    placeholder = {
                        Text("Título de la regla (ej. Toma 2 tragos)", color = PreviaTheme.colors.textMuted, fontSize = 13.sp)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = rule.description,
                    onValueChange = { onLiveUpdate(rule.copy(description = it)) },
                    placeholder = {
                        Text("Descripción o detalle del reto...", color = PreviaTheme.colors.textMuted, fontSize = 12.sp)
                    },
                    maxLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                // Enlazar otro juego (opcional): al tocar esta cara preguntará si redirigir
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            tint = PreviaTheme.colors.accentContent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "ENLAZAR OTRO JUEGO (OPCIONAL)",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = PreviaTheme.colors.textMuted
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val noneSelected = rule.linkedGame.isNullOrBlank()
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (noneSelected) accentColor else PreviaTheme.colors.buttonSurface)
                                .border(
                                    1.dp,
                                    if (noneSelected) accentColor else PreviaTheme.colors.cardBorder,
                                    RoundedCornerShape(50)
                                )
                                .clickable { onLiveUpdate(rule.copy(linkedGame = null)) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Ninguno",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                color = if (noneSelected) Color.White else PreviaTheme.colors.textPrimary
                            )
                        }
                        PreviaScreen.linkableGames(exclude = PreviaScreen.Dice).forEach { target ->
                            val selected = rule.linkedGame == target.name
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) accentColor else PreviaTheme.colors.buttonSurface)
                                    .border(
                                        1.dp,
                                        if (selected) accentColor else PreviaTheme.colors.cardBorder,
                                        RoundedCornerShape(50)
                                    )
                                    .clickable {
                                        val autoTitle = if (rule.title.isBlank()) "Jugar ${target.displayName}" else rule.title
                                        onLiveUpdate(rule.copy(title = autoTitle, linkedGame = target.name))
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = target.displayName,
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                    color = if (selected) Color.White else PreviaTheme.colors.textPrimary
                                )
                            }
                        }
                    }
                }

                // 1) Selector de Icono (arriba de los colores)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PreviaTheme.colors.buttonSurface)
                        .border(1.dp, PreviaTheme.colors.cardBorder, RoundedCornerShape(12.dp))
                        .clickable { onOpenIconPicker(rule) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(accentColor.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconVector,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "Icono: ${DiceRulesRepository.iconLabelFor(rule.iconId)}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = PreviaTheme.colors.textPrimary
                        )
                    }
                    Text(
                        text = "Cambiar",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                        color = accentColor
                    )
                }

                // 2) Colores debajo del icono, más grandes + círculo cuentagotas teñido con el color elegido
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DiceRulesRepository.RULE_COLORS.forEach { preset ->
                        val presetHex = DiceRulesRepository.colorToHex(preset.color)
                        val selected = presetHex.equals(rule.colorHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(preset.color.copy(alpha = if (selected) 1f else 0.78f))
                                .border(
                                    width = if (selected) 2.5.dp else 0.dp,
                                    color = if (selected) PreviaTheme.colors.textPrimary else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { onLiveUpdate(rule.copy(colorHex = presetHex)) }
                        )
                    }

                    // Círculo Custom con cuentagotas teñido con el color elegido
                    val isCustomColor = DiceRulesRepository.RULE_COLORS.none {
                        DiceRulesRepository.colorToHex(it.color).equals(rule.colorHex, ignoreCase = true)
                    }
                    val dropperTint = AccentContrastUtils.pickContrastingOnColor(accentColor)
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                            .border(
                                width = if (isCustomColor) 2.5.dp else 1.5.dp,
                                color = if (isCustomColor) PreviaTheme.colors.textPrimary else Color.White.copy(alpha = 0.35f),
                                shape = CircleShape
                            )
                            .clickable { onOpenColorPicker(rule) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Colorize,
                            contentDescription = "Color personalizado",
                            tint = dropperTint,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FacePickerBottomSheet(
    selectedFace: Int,
    maxSides: Int,
    accentColor: Color,
    onFaceSelected: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val faces = remember(maxSides) { (1..maxSides).toList() }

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Elegir cara (1 – $maxSides)",
                style = MaterialTheme.typography.titleLarge,
                color = PreviaTheme.colors.textPrimary
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
            ) {
                items(faces, key = { it }) { face ->
                    val selected = face == selectedFace
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) accentColor else PreviaTheme.colors.buttonSurface
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) accentColor else PreviaTheme.colors.cardBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onFaceSelected(face) }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = face.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                            color = if (selected) AccentContrastUtils.pickContrastingOnColor(accentColor)
                            else PreviaTheme.colors.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RuleProfilesBottomSheet(
    profiles: List<DiceRuleProfile>,
    activeProfileId: Long,
    onSelectProfile: (Long) -> Unit,
    onCreateProfile: (String) -> Unit,
    onRenameProfile: (Long, String) -> Unit,
    onDuplicateProfile: (Long) -> Unit,
    onShareProfile: (DiceRuleProfile) -> Unit,
    onOpenImport: () -> Unit,
    onDeleteProfile: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newName by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var editingText by remember { mutableStateOf("") }
    val accent = PreviaTheme.colors.accentContent

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accent,
        unfocusedBorderColor = PreviaTheme.colors.cardBorder,
        focusedTextColor = PreviaTheme.colors.textPrimary,
        unfocusedTextColor = PreviaTheme.colors.textPrimary,
        focusedContainerColor = PreviaTheme.colors.buttonSurface,
        unfocusedContainerColor = PreviaTheme.colors.buttonSurface,
        cursorColor = accent
    )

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Perfiles de reglas",
                    style = MaterialTheme.typography.titleLarge,
                    color = PreviaTheme.colors.textPrimary
                )
                TextButton(onClick = onOpenImport) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Importar", color = accent, fontWeight = FontWeight.SemiBold)
                }
            }

            // Crear nuevo perfil: botón "+" del mismo alto (56.dp) que el input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = {
                        Text("Nombre del nuevo perfil...", color = PreviaTheme.colors.textMuted, fontSize = 13.sp)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(PreviaTheme.colors.buttonSurface)
                        .border(1.dp, PreviaTheme.colors.buttonBorder, RoundedCornerShape(14.dp))
                        .clickable {
                            val trimmed = newName.trim()
                            if (trimmed.isNotEmpty()) {
                                onCreateProfile(trimmed)
                                newName = ""
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Crear perfil",
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(profiles, key = { it.id }) { profile ->
                    val selected = profile.id == activeProfileId
                    val isEditing = editingId == profile.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) PreviaTheme.colors.accentSoft
                                else PreviaTheme.colors.buttonSurface
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) accent else PreviaTheme.colors.cardBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable(enabled = !isEditing) { onSelectProfile(profile.id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (isEditing) {
                            OutlinedTextField(
                                value = editingText,
                                onValueChange = { editingText = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                shape = RoundedCornerShape(10.dp),
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val trimmed = editingText.trim()
                                        if (trimmed.isNotEmpty()) {
                                            onRenameProfile(profile.id, trimmed)
                                        }
                                        editingId = null
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Confirmar",
                                        tint = PreviaColors.Emerald
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onDuplicateProfile(profile.id)
                                        editingId = null
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Duplicar perfil",
                                        tint = PreviaColors.Cyan,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                if (profiles.size > 1) {
                                    IconButton(
                                        onClick = {
                                            onDeleteProfile(profile.id)
                                            editingId = null
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Eliminar perfil",
                                            tint = Color(0xFFFDA4AF),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) accent else PreviaTheme.colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${profile.rules.size} ${if (profile.rules.size == 1) "regla" else "reglas"}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Normal,
                                        letterSpacing = 0.sp
                                    ),
                                    color = PreviaTheme.colors.textMuted
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        editingId = profile.id
                                        editingText = profile.name
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Editar perfil",
                                        tint = EditIconBlue,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                IconButton(onClick = { onShareProfile(profile) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "Compartir perfil",
                                        tint = PreviaTheme.colors.textPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
