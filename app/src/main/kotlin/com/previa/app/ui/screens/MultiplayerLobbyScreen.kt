package com.previa.app.ui.screens

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.previa.app.data.DiceAppearanceRepository
import com.previa.app.data.DiceAppearanceState
import com.previa.app.data.DiceRulesRepository
import com.previa.app.data.DiceRulesState
import com.previa.app.data.DiceType
import com.previa.app.data.PreviaScreen
import com.previa.app.multiplayer.BluetoothRoomTransport
import com.previa.app.multiplayer.DiscoveredEndpoint
import com.previa.app.multiplayer.NearbyRoomTransport
import com.previa.app.multiplayer.QrCodeUtils
import com.previa.app.multiplayer.RoomManager
import com.previa.app.multiplayer.RoomState
import com.previa.app.multiplayer.RoomTransportType
import com.previa.app.multiplayer.WifiRoomTransport
import com.previa.app.ui.components.PreviaGameTopBar
import com.previa.app.ui.components.PreviaGlassCard
import com.previa.app.ui.components.PreviaPrimaryButton
import com.previa.app.ui.theme.PreviaColors
import com.previa.app.ui.theme.PreviaTheme

@Composable
fun MultiplayerLobbyScreen(
    roomState: RoomState,
    localDiceAppearance: DiceAppearanceState,
    currentDiceType: DiceType,
    diceCount: Int,
    rulesState: DiceRulesState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val themeColors = PreviaTheme.colors

    val nearbyAvailable = remember(context) { NearbyRoomTransport.isAvailable(context) }
    val bluetoothAvailable = remember(context) { BluetoothRoomTransport.isAvailable(context) }
    val discoveredEndpoints by RoomManager.discoveredEndpoints.collectAsState()
    val isDiscovering by RoomManager.isDiscovering.collectAsState()

    var playerName by remember { mutableStateOf(RoomManager.loadSavedPlayerName(context)) }
    var extraLocalPlayerName by remember { mutableStateOf("") }
    var selectedTransport by remember { mutableStateOf(RoomTransportType.WIFI_QR) }
    var manualIp by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf(WifiRoomTransport.DEFAULT_PORT.toString()) }
    var manualCode by remember { mutableStateOf("") }
    var onlineCodeInput by remember { mutableStateOf("") }
    var showManualJoin by remember { mutableStateOf(false) }
    var showQrExpanded by remember { mutableStateOf(true) }
    var showLeaveConfirmDialog by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var pendingPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val denied = results.filterValues { !it }.keys
        if (denied.isEmpty()) {
            localError = null
            val action = pendingPermissionAction
            pendingPermissionAction = null
            action?.invoke()
        } else {
            pendingPermissionAction = null
            localError = "Se necesitan permisos de Bluetooth / dispositivos cercanos para usar este modo."
        }
    }

    val discoverableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { _ -> }

    fun runWithTransportPermissions(transport: RoomTransportType, action: () -> Unit) {
        val required = requiredPermissionsForTransport(transport)
        val missing = required.filter { perm ->
            ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            action()
        } else {
            pendingPermissionAction = action
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    fun launchUniversalQrJoin() {
        val clean = playerName.trim().ifBlank { "Jugador" }
        playerName = clean
        RoomManager.savePlayerName(context, clean)
        localError = null
        QrCodeUtils.launchRoomQrScanner(
            context = context,
            onPayloadScanned = { payload ->
                when (payload.transportType) {
                    RoomTransportType.WIFI_QR -> {
                        RoomManager.joinWifiRoom(
                            hostIp = payload.ip,
                            port = payload.port,
                            roomCode = payload.code,
                            playerName = clean,
                            appearance = localDiceAppearance,
                            candidateIps = payload.candidateIps
                        )
                    }
                    RoomTransportType.ONLINE -> {
                        RoomManager.joinOnlineRoom(
                            roomCode = payload.code,
                            playerName = clean,
                            appearance = localDiceAppearance
                        )
                    }
                    RoomTransportType.NEARBY -> {
                        if (!nearbyAvailable) {
                            localError = "Esta sala usa Google Nearby y este dispositivo no tiene Google Play Services."
                        } else {
                            runWithTransportPermissions(RoomTransportType.NEARBY) {
                                RoomManager.joinNearbyByCode(
                                    context = context,
                                    roomCode = payload.code,
                                    playerName = clean,
                                    appearance = localDiceAppearance
                                )
                            }
                        }
                    }
                    RoomTransportType.BLUETOOTH_CLASSIC -> {
                        if (!bluetoothAvailable) {
                            localError = "Esta sala usa Bluetooth y este dispositivo no tiene adaptador Bluetooth."
                        } else {
                            runWithTransportPermissions(RoomTransportType.BLUETOOTH_CLASSIC) {
                                RoomManager.joinBluetoothByName(
                                    context = context,
                                    btDeviceName = payload.btDeviceName,
                                    roomCode = payload.code,
                                    playerName = clean,
                                    appearance = localDiceAppearance
                                )
                            }
                        }
                    }
                }
            },
            onInvalidQr = {
                localError = "El código QR no corresponde a una sala de PreviaApp."
            },
            onError = { e ->
                localError = "No se pudo abrir el escáner QR de Google (${e.message ?: "error"})."
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            RoomManager.stopDiscovery()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PreviaGameTopBar(onBack = onBack) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(themeColors.accentSoft)
                    .border(1.dp, themeColors.accentContent.copy(alpha = 0.3f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = themeColors.accentContent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (roomState.isActive) "Sala ${roomState.roomCode}" else "Multiplayer",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                    color = themeColors.accentContent
                )
            }
        }

        val combinedError = localError ?: roomState.errorMessage
        if (combinedError != null) {
            PreviaGlassCard(
                shape = RoundedCornerShape(18.dp),
                borderColor = PreviaColors.Rose.copy(alpha = 0.55f),
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = combinedError,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = PreviaColors.Rose,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            localError = null
                            RoomManager.clearError()
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar aviso",
                            tint = PreviaColors.Rose,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (roomState.isConnecting) {
            PreviaGlassCard(
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(28.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(color = themeColors.accent)
                    Text(
                        text = roomState.statusMessage ?: "Conectando a la sala...",
                        style = MaterialTheme.typography.titleMedium,
                        color = themeColors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(themeColors.buttonSurface)
                            .border(1.dp, themeColors.cardBorder, RoundedCornerShape(14.dp))
                            .clickable { RoomManager.leaveRoom() }
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Cancelar",
                            style = MaterialTheme.typography.labelLarge,
                            color = themeColors.textPrimary
                        )
                    }
                }
            }
            return@Column
        }

        if (!roomState.isActive) {
            // --- VISTA PREVIA: CREAR O UNIRSE A UNA SALA ---
            PreviaGlassCard(
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Salas Multiplayer",
                        style = MaterialTheme.typography.headlineMedium,
                        color = themeColors.textPrimary
                    )
                    Text(
                        text = when (selectedTransport) {
                            RoomTransportType.WIFI_QR ->
                                "Conecta varios celulares en la misma red Wi-Fi o Hotspot usando QR. El anfitrión controla turnos y juegos."
                            RoomTransportType.ONLINE ->
                                "Juega desde cualquier lugar usando datos móviles (4G/5G) o distintos Wi-Fi con un código de sala o QR."
                            RoomTransportType.NEARBY ->
                                "Descubrimiento automático sin Wi-Fi ni emparejamiento mediante Google Nearby (combina Bluetooth y Wi-Fi Direct)."
                            RoomTransportType.BLUETOOTH_CLASSIC ->
                                "Conexión directa por Bluetooth clásico sin internet ni Google Play Services (ideal para hasta 6 jugadores)."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = themeColors.textSecondary
                    )

                    OutlinedTextField(
                        value = playerName,
                        onValueChange = { playerName = it },
                        label = { Text("Tu nombre en la sala") },
                        placeholder = { Text("Ej. Héctor, Joss, Mariano...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = themeColors.accentContent
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = themeColors.accent,
                            unfocusedBorderColor = themeColors.cardBorder,
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedLabelColor = themeColors.accentContent,
                            unfocusedLabelColor = themeColors.textMuted
                        )
                    )

                    Text(
                        text = "MEDIO DE CONEXIÓN",
                        style = MaterialTheme.typography.labelSmall,
                        color = themeColors.textMuted
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TransportModeChip(
                                title = "Wi-Fi + QR",
                                subtitle = "Red local",
                                icon = Icons.Rounded.Wifi,
                                selected = selectedTransport == RoomTransportType.WIFI_QR,
                                enabled = true,
                                onClick = {
                                    RoomManager.stopDiscovery()
                                    selectedTransport = RoomTransportType.WIFI_QR
                                    localError = null
                                },
                                modifier = Modifier.weight(1f)
                            )
                            TransportModeChip(
                                title = "Online",
                                subtitle = "4G / 5G",
                                icon = Icons.Rounded.Public,
                                selected = selectedTransport == RoomTransportType.ONLINE,
                                enabled = true,
                                onClick = {
                                    RoomManager.stopDiscovery()
                                    selectedTransport = RoomTransportType.ONLINE
                                    localError = null
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TransportModeChip(
                                title = "Nearby",
                                subtitle = if (nearbyAvailable) "Sin Wi-Fi" else "Sin GMS",
                                icon = Icons.Rounded.Sensors,
                                selected = selectedTransport == RoomTransportType.NEARBY,
                                enabled = nearbyAvailable,
                                onClick = {
                                    if (nearbyAvailable) {
                                        RoomManager.stopDiscovery()
                                        selectedTransport = RoomTransportType.NEARBY
                                        localError = null
                                    } else {
                                        localError = "Google Play Services no está disponible en este dispositivo. Usa Online (4G/5G), Wi-Fi + QR o Bluetooth."
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            TransportModeChip(
                                title = "Bluetooth",
                                subtitle = if (bluetoothAvailable) "Directo" else "No disp.",
                                icon = Icons.Rounded.Bluetooth,
                                selected = selectedTransport == RoomTransportType.BLUETOOTH_CLASSIC,
                                enabled = bluetoothAvailable,
                                onClick = {
                                    if (bluetoothAvailable) {
                                        RoomManager.stopDiscovery()
                                        selectedTransport = RoomTransportType.BLUETOOTH_CLASSIC
                                        localError = null
                                    } else {
                                        localError = "Este dispositivo no tiene adaptador Bluetooth."
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Crear sala como Owner
            PreviaPrimaryButton(
                text = when (selectedTransport) {
                    RoomTransportType.WIFI_QR -> "CREAR SALA WI-FI (QR)"
                    RoomTransportType.ONLINE -> "CREAR SALA ONLINE (4G/5G)"
                    RoomTransportType.NEARBY -> "CREAR SALA NEARBY (QR)"
                    RoomTransportType.BLUETOOTH_CLASSIC -> "CREAR SALA BLUETOOTH (QR)"
                },
                icon = when (selectedTransport) {
                    RoomTransportType.WIFI_QR -> Icons.Rounded.QrCode2
                    RoomTransportType.ONLINE -> Icons.Rounded.Public
                    RoomTransportType.NEARBY -> Icons.Rounded.Sensors
                    RoomTransportType.BLUETOOTH_CLASSIC -> Icons.Rounded.Bluetooth
                },
                gradientColors = listOf(themeColors.accent, PreviaColors.Purple, PreviaColors.Indigo),
                onClick = {
                    val clean = playerName.trim().ifBlank { "Anfitrión" }
                    playerName = clean
                    RoomManager.savePlayerName(context, clean)
                    localError = null
                    when (selectedTransport) {
                        RoomTransportType.WIFI_QR -> {
                            RoomManager.createWifiRoom(
                                ownerName = clean,
                                ownerAppearance = localDiceAppearance,
                                diceType = currentDiceType,
                                diceCount = diceCount,
                                rulesState = rulesState
                            )
                        }
                        RoomTransportType.ONLINE -> {
                            RoomManager.createOnlineRoom(
                                ownerName = clean,
                                ownerAppearance = localDiceAppearance,
                                diceType = currentDiceType,
                                diceCount = diceCount,
                                rulesState = rulesState
                            )
                        }
                        RoomTransportType.NEARBY -> {
                            runWithTransportPermissions(RoomTransportType.NEARBY) {
                                RoomManager.createNearbyRoom(
                                    context = context,
                                    ownerName = clean,
                                    ownerAppearance = localDiceAppearance,
                                    diceType = currentDiceType,
                                    diceCount = diceCount,
                                    rulesState = rulesState
                                )
                            }
                        }
                        RoomTransportType.BLUETOOTH_CLASSIC -> {
                            runWithTransportPermissions(RoomTransportType.BLUETOOTH_CLASSIC) {
                                RoomManager.createBluetoothRoom(
                                    context = context,
                                    ownerName = clean,
                                    ownerAppearance = localDiceAppearance,
                                    diceType = currentDiceType,
                                    diceCount = diceCount,
                                    rulesState = rulesState
                                )
                            }
                        }
                    }
                }
            )

            // Acceso rápido a Zona Wi-Fi (Hotspot) cuando no hay router Wi-Fi disponible
            if (selectedTransport == RoomTransportType.WIFI_QR) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(themeColors.cardSurface)
                        .border(1.dp, themeColors.cardBorder, RoundedCornerShape(16.dp))
                        .clickable { openHotspotSettings(context) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiTethering,
                        contentDescription = null,
                        tint = PreviaColors.Cyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "¿Sin Wi-Fi? Usa Zona Wi-Fi (Hotspot)",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = themeColors.textPrimary
                        )
                        Text(
                            text = "Activa tu Hotspot sin gastar datos móviles y crea la sala con QR.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Normal,
                                letterSpacing = 0.sp
                            ),
                            color = themeColors.textMuted
                        )
                    }
                    Text(
                        text = "Abrir",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = PreviaColors.Cyan
                    )
                }
            }

            // Unirse a una sala
            PreviaGlassCard(
                shape = RoundedCornerShape(22.dp),
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Unirse a una sala",
                        style = MaterialTheme.typography.titleLarge,
                        color = themeColors.textPrimary
                    )

                    Text(
                        text = "Escanea el QR del anfitrión (funciona con Wi-Fi, Online 4G/5G, Nearby y Bluetooth) o conéctate manualmente abajo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = themeColors.textSecondary
                    )

                    PreviaPrimaryButton(
                        text = "ESCANEAR QR",
                        icon = Icons.Rounded.QrCodeScanner,
                        gradientColors = listOf(PreviaColors.Cyan, PreviaColors.Blue),
                        onClick = { launchUniversalQrJoin() }
                    )

                    when (selectedTransport) {
                        RoomTransportType.WIFI_QR -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showManualJoin = !showManualJoin }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (showManualJoin) "Ocultar conexión manual" else "Conectar por IP manualmente",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = themeColors.accentContent
                                )
                                Icon(
                                    imageVector = if (showManualJoin) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = themeColors.accentContent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            if (showManualJoin) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = manualIp,
                                        onValueChange = { manualIp = it },
                                        label = { Text("IP del anfitrión") },
                                        placeholder = { Text("192.168.1.15") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.5f),
                                        shape = RoundedCornerShape(14.dp),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Uri,
                                            imeAction = ImeAction.Next
                                        )
                                    )
                                    OutlinedTextField(
                                        value = manualPort,
                                        onValueChange = { manualPort = it.filter { ch -> ch.isDigit() }.take(5) },
                                        label = { Text("Puerto") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.9f),
                                        shape = RoundedCornerShape(14.dp),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Number,
                                            imeAction = ImeAction.Next
                                        )
                                    )
                                }
                                OutlinedTextField(
                                    value = manualCode,
                                    onValueChange = { manualCode = it.uppercase().take(6) },
                                    label = { Text("Código de sala (opcional)") },
                                    placeholder = { Text("Ej. K7M2P") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        imeAction = ImeAction.Done
                                    )
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(themeColors.accent)
                                        .clickable {
                                            val ip = manualIp.trim()
                                            val port = manualPort.toIntOrNull() ?: WifiRoomTransport.DEFAULT_PORT
                                            if (ip.isEmpty()) {
                                                localError = "Ingresa la IP del anfitrión."
                                            } else {
                                                val clean = playerName.trim().ifBlank { "Jugador" }
                                                playerName = clean
                                                RoomManager.savePlayerName(context, clean)
                                                localError = null
                                                RoomManager.joinWifiRoom(
                                                    hostIp = ip,
                                                    port = port,
                                                    roomCode = manualCode,
                                                    playerName = clean,
                                                    appearance = localDiceAppearance
                                                )
                                            }
                                        }
                                        .padding(vertical = 13.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Login,
                                            contentDescription = null,
                                            tint = themeColors.onAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "UNIRSE A LA SALA",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = themeColors.onAccent
                                        )
                                    }
                                }
                            }
                        }

                        RoomTransportType.ONLINE -> {
                            fun submitOnlineCode() {
                                val code = onlineCodeInput.trim().uppercase()
                                if (code.length < 3) {
                                    localError = "Ingresa el código de 5 letras de la sala Online."
                                } else {
                                    val clean = playerName.trim().ifBlank { "Jugador" }
                                    playerName = clean
                                    RoomManager.savePlayerName(context, clean)
                                    localError = null
                                    RoomManager.joinOnlineRoom(
                                        roomCode = code,
                                        playerName = clean,
                                        appearance = localDiceAppearance
                                    )
                                }
                            }
                            Text(
                                text = "O ingresa el código de sala del anfitrión:",
                                style = MaterialTheme.typography.bodySmall,
                                color = themeColors.textSecondary
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = onlineCodeInput,
                                    onValueChange = { onlineCodeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(8) },
                                    placeholder = {
                                        Text(
                                            text = "Código (ej. T7GZ7)",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { submitOnlineCode() }),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = themeColors.accent,
                                        unfocusedBorderColor = themeColors.cardBorder,
                                        focusedTextColor = themeColors.textPrimary,
                                        unfocusedTextColor = themeColors.textPrimary
                                    )
                                )
                                Box(
                                    modifier = Modifier
                                        .width(96.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (onlineCodeInput.length >= 3) themeColors.accent
                                            else themeColors.buttonSurface
                                        )
                                        .border(
                                            1.dp,
                                            if (onlineCodeInput.length >= 3) themeColors.accent else themeColors.cardBorder,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable(enabled = onlineCodeInput.length >= 3) { submitOnlineCode() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "UNIRSE",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (onlineCodeInput.length >= 3) themeColors.onAccent else themeColors.textMuted
                                    )
                                }
                            }
                        }

                        RoomTransportType.NEARBY -> {
                            Text(
                                text = "Busca salas creadas con Google Nearby cerca de ti y toca una para conectarte.",
                                style = MaterialTheme.typography.bodySmall,
                                color = themeColors.textSecondary
                            )

                            PreviaPrimaryButton(
                                text = if (isDiscovering) "DETENER BÚSQUEDA" else "BUSCAR SALAS CERCANAS",
                                icon = if (isDiscovering) Icons.Rounded.Stop else Icons.Rounded.Radar,
                                gradientColors = if (isDiscovering) {
                                    listOf(PreviaColors.Rose, PreviaColors.Amber)
                                } else {
                                    listOf(PreviaColors.Cyan, PreviaColors.Blue)
                                },
                                onClick = {
                                    if (isDiscovering) {
                                        RoomManager.stopDiscovery()
                                    } else {
                                        localError = null
                                        runWithTransportPermissions(RoomTransportType.NEARBY) {
                                            RoomManager.startNearbyDiscovery(context)
                                        }
                                    }
                                }
                            )

                            val nearbyItems = discoveredEndpoints.filter { it.transportType == RoomTransportType.NEARBY }
                            DiscoveredEndpointsSection(
                                endpoints = nearbyItems,
                                isSearching = isDiscovering,
                                emptyMessage = if (isDiscovering) {
                                    "Buscando salas cercanas con Google Nearby..."
                                } else {
                                    "Pulsa 'Buscar salas cercanas' cuando el anfitrión ya haya creado su sala."
                                },
                                icon = Icons.Rounded.Sensors,
                                onSelect = { endpoint ->
                                    val clean = playerName.trim().ifBlank { "Jugador" }
                                    playerName = clean
                                    RoomManager.savePlayerName(context, clean)
                                    localError = null
                                    runWithTransportPermissions(RoomTransportType.NEARBY) {
                                        RoomManager.joinNearbyRoom(
                                            context = context,
                                            endpoint = endpoint,
                                            playerName = clean,
                                            appearance = localDiceAppearance
                                        )
                                    }
                                }
                            )
                        }

                        RoomTransportType.BLUETOOTH_CLASSIC -> {
                            Text(
                                text = "Conéctate a un celular vinculado o cercano que tenga abierta una sala Bluetooth de PreviaApp.",
                                style = MaterialTheme.typography.bodySmall,
                                color = themeColors.textSecondary
                            )

                            PreviaPrimaryButton(
                                text = if (isDiscovering) "DETENER ESCANEO" else "BUSCAR DISPOSITIVOS BLUETOOTH",
                                icon = if (isDiscovering) Icons.Rounded.Stop else Icons.Rounded.Bluetooth,
                                gradientColors = if (isDiscovering) {
                                    listOf(PreviaColors.Rose, PreviaColors.Amber)
                                } else {
                                    listOf(PreviaColors.Cyan, PreviaColors.Blue)
                                },
                                onClick = {
                                    if (isDiscovering) {
                                        RoomManager.stopDiscovery()
                                    } else {
                                        localError = null
                                        runWithTransportPermissions(RoomTransportType.BLUETOOTH_CLASSIC) {
                                            RoomManager.startBluetoothScan(context)
                                        }
                                    }
                                }
                            )

                            val btItems = discoveredEndpoints.filter { it.transportType == RoomTransportType.BLUETOOTH_CLASSIC }
                            DiscoveredEndpointsSection(
                                endpoints = btItems,
                                isSearching = isDiscovering,
                                emptyMessage = if (isDiscovering) {
                                    "Escaneando dispositivos Bluetooth cercanos..."
                                } else {
                                    "Pulsa 'Buscar dispositivos Bluetooth' para ver celulares vinculados y cercanos."
                                },
                                icon = Icons.Rounded.Bluetooth,
                                onSelect = { endpoint ->
                                    val clean = playerName.trim().ifBlank { "Jugador" }
                                    playerName = clean
                                    RoomManager.savePlayerName(context, clean)
                                    localError = null
                                    runWithTransportPermissions(RoomTransportType.BLUETOOTH_CLASSIC) {
                                        RoomManager.joinBluetoothRoom(
                                            context = context,
                                            endpoint = endpoint,
                                            playerName = clean,
                                            appearance = localDiceAppearance
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        } else {
            // --- DENTRO DE LA SALA (LOBBY ACTIVO) ---
            val qrUri = remember(
                roomState.transportType,
                roomState.hostIp,
                roomState.hostCandidateIps,
                roomState.hostPort,
                roomState.roomCode
            ) {
                QrCodeUtils.buildJoinUri(
                    transportType = roomState.transportType,
                    code = roomState.roomCode,
                    ip = roomState.hostIp,
                    port = roomState.hostPort,
                    candidateIps = roomState.hostCandidateIps,
                    btDeviceName = if (roomState.transportType == RoomTransportType.BLUETOOTH_CLASSIC) roomState.hostIp else ""
                )
            }
            val qrBitmap = remember(qrUri) {
                if (qrUri.isNotBlank()) QrCodeUtils.generateQrBitmap(qrUri, 540) else null
            }

            PreviaGlassCard(
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SALA ${roomState.roomCode}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = themeColors.textPrimary
                            )
                            Text(
                                text = when {
                                    !roomState.isOwner -> "Conectado como ${roomState.localPlayerName} · ${roomState.transportType.label}"
                                    roomState.transportType == RoomTransportType.WIFI_QR ->
                                        "Anfitrión · ${roomState.hostIp}:${roomState.hostPort}"
                                    roomState.transportType == RoomTransportType.ONLINE ->
                                        "Anfitrión · Online (4G/5G)"
                                    roomState.transportType == RoomTransportType.NEARBY ->
                                        "Anfitrión · Visible por Google Nearby"
                                    else ->
                                        "Anfitrión · Bluetooth (${roomState.hostIp.ifBlank { "Activo" }})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = themeColors.textSecondary
                            )
                        }
                        if (roomState.isOwner) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (roomState.transportType == RoomTransportType.BLUETOOTH_CLASSIC) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(themeColors.accentSoft)
                                            .border(1.dp, themeColors.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                            .clickable {
                                                val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                                                    putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
                                                }
                                                runCatching { discoverableLauncher.launch(intent) }
                                            }
                                            .padding(horizontal = 9.dp, vertical = 7.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Visibility,
                                                contentDescription = null,
                                                tint = themeColors.accentContent,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "Visible",
                                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                                color = themeColors.accentContent
                                            )
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(themeColors.buttonSurface)
                                        .border(1.dp, themeColors.cardBorder, RoundedCornerShape(12.dp))
                                        .clickable { showQrExpanded = !showQrExpanded }
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCode2,
                                            contentDescription = null,
                                            tint = themeColors.accentContent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (showQrExpanded) "Ocultar QR" else "Ver QR",
                                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                            color = themeColors.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (roomState.isOwner && showQrExpanded && qrBitmap != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White)
                                    .padding(12.dp)
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Código QR de la sala",
                                    modifier = Modifier.size(196.dp)
                                )
                            }
                            Text(
                                text = when (roomState.transportType) {
                                    RoomTransportType.WIFI_QR ->
                                        "Escanea este QR en el mismo Wi-Fi o Hotspot"
                                    RoomTransportType.ONLINE ->
                                        "Escanea este QR o ingresa el código ${roomState.roomCode} desde cualquier 4G/5G o Wi-Fi"
                                    RoomTransportType.NEARBY ->
                                        "Escanea este QR para conectarte automáticamente por Google Nearby"
                                    RoomTransportType.BLUETOOTH_CLASSIC ->
                                        "Escanea este QR para buscar y conectar por Bluetooth (si no están vinculados, pulsa 'Visible')"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = themeColors.textMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Lista de jugadores conectados (con reordenar y expulsar para el Owner)
            PreviaGlassCard(
                shape = RoundedCornerShape(22.dp),
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Jugadores (${roomState.players.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = themeColors.textPrimary
                        )
                        if (roomState.isOwner) {
                            Text(
                                text = "Orden de turnos",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                color = themeColors.accentContent
                            )
                        }
                    }

                    roomState.players.forEachIndexed { idx, player ->
                        val isMe = player.id == roomState.localPlayerId
                        val isOnThisDevice = player.deviceId == roomState.localPlayerId
                        val dieColor = DiceRulesRepository.parseColor(player.diceAppearance.bodyColorHex)
                        val isLightDie = dieColor.luminance() > 0.45f
                        val badgeTextColor = if (isLightDie) Color(0xFF141418) else Color.White
                        val badgeBorderColor = if (isLightDie) Color.Black.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.22f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isOnThisDevice) themeColors.accentSoft else themeColors.buttonSurface)
                                .border(
                                    1.dp,
                                    if (isOnThisDevice) themeColors.accent.copy(alpha = 0.5f) else themeColors.cardBorder,
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(dieColor)
                                    .border(1.dp, badgeBorderColor, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = badgeTextColor
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = player.name + if (isMe) " (Tú)" else "",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = themeColors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (player.isOwner) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = "Anfitrión",
                                            tint = PreviaColors.Amber,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = when {
                                        player.isOwner && isOnThisDevice -> "Anfitrión · En este celular"
                                        player.isOwner -> "Anfitrión"
                                        isOnThisDevice -> "En este celular"
                                        !player.isDevicePrimary -> "Jugador adicional (otro celular)"
                                        else -> "Conectado"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Normal,
                                        letterSpacing = 0.sp
                                    ),
                                    color = if (isOnThisDevice) themeColors.accentContent else themeColors.textMuted
                                )
                            }

                            if (roomState.isOwner) {
                                IconButton(
                                    onClick = { RoomManager.reorderPlayer(idx, idx - 1) },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "Subir",
                                        tint = if (idx > 0) themeColors.textPrimary else themeColors.textMuted.copy(alpha = 0.35f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { RoomManager.reorderPlayer(idx, idx + 1) },
                                    enabled = idx < roomState.players.lastIndex,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Bajar",
                                        tint = if (idx < roomState.players.lastIndex) themeColors.textPrimary else themeColors.textMuted.copy(alpha = 0.35f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (!player.isOwner) {
                                    IconButton(
                                        onClick = { RoomManager.kickPlayer(player.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonRemove,
                                            contentDescription = if (isOnThisDevice) "Quitar" else "Expulsar",
                                            tint = PreviaColors.Rose,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else if (isOnThisDevice && !player.isDevicePrimary) {
                                IconButton(
                                    onClick = { RoomManager.removeLocalPlayer(player.id) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PersonRemove,
                                        contentDescription = "Quitar jugador local",
                                        tint = PreviaColors.Rose,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Agregar jugadores adicionales que juegan desde este mismo celular
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "JUGADORES EN ESTE CELULAR (${roomState.localPlayers.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = themeColors.textMuted
                    )
                    fun addExtraFromThisPhone() {
                        val trimmed = extraLocalPlayerName.trim()
                        if (trimmed.isEmpty()) return
                        val presets = DiceAppearanceRepository.BODY_COLOR_PRESETS
                        val chosenHex = presets[roomState.players.size % presets.size]
                        val inkHex = if (chosenHex.equals("#F5F1E8", ignoreCase = true) ||
                            chosenHex.equals("#D99B26", ignoreCase = true)
                        ) "#141418" else "#FFFFFF"
                        val customApp = localDiceAppearance.copy(
                            useDefaultPerDie = false,
                            customizePerDie = false,
                            bodyColorHex = chosenHex,
                            inkColorHex = inkHex
                        )
                        RoomManager.addLocalPlayer(trimmed, customApp)
                        extraLocalPlayerName = ""
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = extraLocalPlayerName,
                            onValueChange = { extraLocalPlayerName = it },
                            placeholder = {
                                Text(
                                    text = "Agregar amigo en este celular...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { addExtraFromThisPhone() }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = themeColors.accent,
                                unfocusedBorderColor = themeColors.cardBorder,
                                focusedTextColor = themeColors.textPrimary,
                                unfocusedTextColor = themeColors.textPrimary
                            )
                        )
                        Box(
                            modifier = Modifier
                                .width(54.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (extraLocalPlayerName.isNotBlank()) themeColors.accent
                                    else themeColors.buttonSurface
                                )
                                .border(
                                    1.dp,
                                    if (extraLocalPlayerName.isNotBlank()) themeColors.accent else themeColors.cardBorder,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable(enabled = extraLocalPlayerName.isNotBlank()) {
                                    addExtraFromThisPhone()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = "Agregar jugador en este celular",
                                tint = if (extraLocalPlayerName.isNotBlank()) themeColors.onAccent else themeColors.textMuted,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Selector de juegos (solo Owner) o espera (Invitados)
            if (roomState.isOwner) {
                PreviaGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Elegir Juego para la Sala",
                            style = MaterialTheme.typography.titleLarge,
                            color = themeColors.textPrimary
                        )
                        Text(
                            text = "Al iniciar, todos los celulares conectados abrirán el mismo juego.",
                            style = MaterialTheme.typography.bodySmall,
                            color = themeColors.textSecondary
                        )

                        LobbyGameLaunchCard(
                            title = "Dados de Tragos",
                            subtitle = "Turnos sincronizados · Cada uno edita su propio dado · Tú controlas tipo y reglas",
                            icon = Icons.Rounded.Casino,
                            gradient = listOf(PreviaColors.Fuchsia, PreviaColors.Purple),
                            onClick = { RoomManager.launchGame(PreviaScreen.Dice) }
                        )

                        LobbyGameLaunchCard(
                            title = "Adivina Quién",
                            subtitle = "Usa directamente los jugadores conectados del lobby (sin volver a agregarlos)",
                            icon = Icons.Rounded.PersonSearch,
                            gradient = listOf(PreviaColors.Indigo, PreviaColors.Purple),
                            onClick = { RoomManager.launchGame(PreviaScreen.GuessWho) }
                        )
                    }
                }
            } else {
                PreviaGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = themeColors.accent,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Esperando al anfitrión...",
                            style = MaterialTheme.typography.titleMedium,
                            color = themeColors.textPrimary
                        )
                        Text(
                            text = "Cuando el anfitrión elija un juego, tu pantalla cambiará automáticamente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = themeColors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Botón salir / cerrar sala (con confirmación modal)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PreviaColors.Rose.copy(alpha = 0.16f))
                    .border(1.dp, PreviaColors.Rose.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .clickable { showLeaveConfirmDialog = true }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = PreviaColors.Rose,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (roomState.isOwner) "CERRAR SALA" else "SALIR DE LA SALA",
                        style = MaterialTheme.typography.labelLarge,
                        color = PreviaColors.Rose
                    )
                }
            }
        }
    }

    if (showLeaveConfirmDialog && roomState.isActive) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirmDialog = false },
            containerColor = themeColors.sheetBackground,
            titleContentColor = themeColors.textPrimary,
            textContentColor = themeColors.textSecondary,
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    tint = PreviaColors.Rose,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = if (roomState.isOwner) "¿Cerrar la sala?" else "¿Salir de la sala?",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = if (roomState.isOwner) {
                        "Se cerrará la sala ${roomState.roomCode} y se desconectarán todos los jugadores conectados. ¿Seguro que quieres cerrarla?"
                    } else {
                        "Saldrás de la sala ${roomState.roomCode} y volverás al menú multiplayer. ¿Quieres continuar?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLeaveConfirmDialog = false
                        RoomManager.leaveRoom()
                    }
                ) {
                    Text(
                        text = if (roomState.isOwner) "Sí, cerrar sala" else "Sí, salir",
                        fontWeight = FontWeight.Bold,
                        color = PreviaColors.Rose
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveConfirmDialog = false }) {
                    Text("Cancelar", color = themeColors.textMuted)
                }
            }
        )
    }
}

private fun openHotspotSettings(context: Context) {
    val tetherIntent = Intent(Intent.ACTION_MAIN, null).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
        component = ComponentName("com.android.settings", "com.android.settings.TetherSettings")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    val opened = runCatching { context.startActivity(tetherIntent) }.isSuccess
    if (!opened) {
        val fallback = runCatching {
            context.startActivity(
                Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            )
        }.isSuccess
        if (!fallback) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                )
            }
        }
    }
}

@Composable
private fun TransportModeChip(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeColors = PreviaTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) themeColors.accentSoft else themeColors.buttonSurface)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) themeColors.accent else themeColors.cardBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) themeColors.accentContent else themeColors.textMuted,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 0.sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (enabled) themeColors.textPrimary else themeColors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                letterSpacing = 0.sp,
                fontWeight = FontWeight.Normal
            ),
            color = if (selected) themeColors.accentContent else themeColors.textMuted
        )
    }
}

@Composable
private fun LobbyGameLaunchCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradient: List<Color>,
    onClick: () -> Unit
) {
    val themeColors = PreviaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(themeColors.buttonSurface)
            .border(1.dp, themeColors.cardBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(gradient)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = themeColors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = themeColors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun requiredPermissionsForTransport(transport: RoomTransportType): List<String> = when (transport) {
    RoomTransportType.WIFI_QR, RoomTransportType.ONLINE -> emptyList()
    RoomTransportType.NEARBY -> buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.NEARBY_WIFI_DEVICES)
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
            add(Manifest.permission.BLUETOOTH_CONNECT)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }
    RoomTransportType.BLUETOOTH_CLASSIC -> buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
            add(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }
}

@Composable
private fun DiscoveredEndpointsSection(
    endpoints: List<DiscoveredEndpoint>,
    isSearching: Boolean,
    emptyMessage: String,
    icon: ImageVector,
    onSelect: (DiscoveredEndpoint) -> Unit
) {
    val themeColors = PreviaTheme.colors
    if (endpoints.isEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(themeColors.buttonSurface)
                .border(1.dp, themeColors.cardBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isSearching) {
                CircularProgressIndicator(
                    color = themeColors.accent,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodySmall,
                color = themeColors.textMuted
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isSearching) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = themeColors.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Buscando más dispositivos...",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                        color = themeColors.textMuted
                    )
                }
            }
            endpoints.forEach { ep ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(themeColors.buttonSurface)
                        .border(1.dp, themeColors.cardBorder, RoundedCornerShape(14.dp))
                        .clickable { onSelect(ep) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(themeColors.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = themeColors.accentContent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ep.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = themeColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (ep.subtitle.isNotBlank()) {
                            Text(
                                text = ep.subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = 0.sp
                                ),
                                color = themeColors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = "Unirse",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = themeColors.accentContent
                    )
                }
            }
        }
    }
}
