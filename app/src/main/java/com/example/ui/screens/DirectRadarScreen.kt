package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FileEntryEntity
import com.example.services.DirectRadarMode
import com.example.services.DirectTransferState
import com.example.services.DiscoveredPeer
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Rose500
import com.example.ui.util.formatFileSize

@Composable
fun DirectRadarScreen(
    state: DirectTransferState,
    queuedFiles: List<FileEntryEntity>,
    onBack: () -> Unit,
    onSwitchMode: (DirectRadarMode) -> Unit,
    onSendToPeer: (DiscoveredPeer) -> Unit,
    onCancelTransfer: () -> Unit,
    onPickFilesClick: () -> Unit,
    onShareViaAndroidSheet: () -> Unit,
    onOpenQrIpFallback: () -> Unit,
    onClearFeedback: () -> Unit,
    hasAllFilesAccess: Boolean = true,
    onRequestAllFilesAccess: () -> Unit = {}
) {
    BackHandler { onBack() }

    val primary = MaterialTheme.colorScheme.primary
    val primarySoft = MaterialTheme.colorScheme.primaryContainer
    val isSendMode = state.mode == DirectRadarMode.SEND

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("direct_radar_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Solid themed top bar
            Surface(
                color = primary,
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("radar_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSendMode) "Enviar archivo" else "Recibir archivo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (state.localIp.isNotBlank() && state.localIp != "127.0.0.1") {
                                "${state.deviceName} • ${state.localIp}"
                            } else {
                                state.deviceName
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isSendMode) {
                        IconButton(
                            onClick = onPickFilesClick,
                            modifier = Modifier.testTag("radar_pick_files_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Elegir archivos",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // Main scrollable body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Queued files chip in Send mode
                if (isSendMode) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = primarySoft.copy(alpha = 0.72f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, primary.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                            .clickable { onPickFilesClick() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when (queuedFiles.size) {
                                        0 -> "Ningún archivo seleccionado"
                                        1 -> queuedFiles.first().name
                                        else -> "${queuedFiles.size} archivos listos para enviar"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (queuedFiles.isEmpty()) {
                                        "Toca aquí para elegir archivos del dispositivo"
                                    } else {
                                        "Total: ${formatFileSize(queuedFiles.sumOf { it.sizeBytes })} • Toca para cambiar"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = if (queuedFiles.isEmpty()) Icons.Default.Add else Icons.Default.Send,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = primarySoft.copy(alpha = 0.72f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, primary.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Visible en la red local",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Se guardarán en Download/MiGestor",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // Animated Circular Radar
                Box(
                    modifier = Modifier
                        .widthIn(max = 260.dp)
                        .fillMaxWidth(0.72f)
                        .aspectRatio(1f),
                    contentAlignment = Alignment.Center
                ) {
                    RadarSweepCanvas(
                        accentColor = primary,
                        isReceiveMode = !isSendMode
                    )
                    Surface(
                        shape = CircleShape,
                        color = primary,
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(66.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSendMode) Icons.Default.Radar else Icons.Default.WifiTethering,
                                contentDescription = if (isSendMode) "Buscando dispositivos" else "Esperando envíos",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = state.statusText.ifBlank {
                        if (isSendMode) "Buscando dispositivos con MiGestor..."
                        else "Listo para recibir archivos en la misma Wi-Fi o hotspot"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                // Active transfer progress bar card
                AnimatedVisibility(visible = state.isTransferring) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                            .border(1.dp, primary.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
                            .testTag("radar_transfer_progress_card")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = state.transferFileName.ifBlank { "Transfiriendo..." },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${(state.transferProgress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = primary
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { state.transferProgress },
                                color = primary,
                                trackColor = primarySoft,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (state.totalBytes > 0L) {
                                        "${formatFileSize(state.transferredBytes)} / ${formatFileSize(state.totalBytes)}"
                                    } else {
                                        formatFileSize(state.transferredBytes)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = onCancelTransfer,
                                    modifier = Modifier.testTag("radar_cancel_transfer_button")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp), tint = Rose500)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Cancelar", color = Rose500)
                                }
                            }
                        }
                    }
                }

                // Success or error banner
                state.lastCompletedMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Emerald500.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onClearFeedback() }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Emerald500, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        }
                    }
                }
                val showPermBanner = state.needsAllFilesPermission || (!isSendMode && !hasAllFilesAccess)
                if (showPermBanner) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Rose500.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Rose500.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Rose500, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = state.errorMessage ?: "Se requiere Acceso a todos los archivos para guardar en Download/MiGestor",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Rose500,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = onRequestAllFilesAccess,
                                colors = ButtonDefaults.buttonColors(containerColor = Rose500, contentColor = Color.White),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("radar_grant_all_files_button")
                            ) {
                                Text("Conceder acceso a todos los archivos")
                            }
                        }
                    }
                } else state.errorMessage?.let { err ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Rose500.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onClearFeedback() }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Rose500, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(err, style = MaterialTheme.typography.bodySmall, color = Rose500, modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Discovered peers list (Send mode)
                if (isSendMode) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = if (state.discoveredPeers.isEmpty()) {
                            "Asegúrate de que el otro teléfono tenga MiGestor abierto en modo «Recibir» en la misma red Wi-Fi o hotspot."
                        } else {
                            "Dispositivos cercanos (${state.discoveredPeers.size})"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (state.discoveredPeers.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (state.discoveredPeers.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(state.discoveredPeers, key = { it.id }) { peer ->
                                PeerBubbleCard(
                                    peer = peer,
                                    enabled = !state.isTransferring && queuedFiles.isNotEmpty(),
                                    onClick = { onSendToPeer(peer) }
                                )
                            }
                        }
                    }
                }
            }

            // Bottom mode toggle + fallback share buttons
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Send / Receive segmented switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isSendMode) {
                            Button(
                                onClick = { onSwitchMode(DirectRadarMode.SEND) },
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("radar_mode_send_button")
                            ) {
                                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Enviar")
                            }
                            OutlinedButton(
                                onClick = { onSwitchMode(DirectRadarMode.RECEIVE) },
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("radar_mode_receive_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Recibir")
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onSwitchMode(DirectRadarMode.SEND) },
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("radar_mode_send_button")
                            ) {
                                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Enviar")
                            }
                            Button(
                                onClick = { onSwitchMode(DirectRadarMode.RECEIVE) },
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("radar_mode_receive_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Recibir")
                            }
                        }
                    }

                    // Fallback row: normal Android Share Sheet + QR / local IP
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TextButton(
                            onClick = onShareViaAndroidSheet,
                            modifier = Modifier.testTag("radar_android_share_fallback")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(17.dp), tint = primary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Selector Android", color = primary, style = MaterialTheme.typography.labelLarge)
                        }
                        TextButton(
                            onClick = onOpenQrIpFallback,
                            modifier = Modifier.testTag("radar_qr_ip_fallback")
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(17.dp), tint = primary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("QR / IP local", color = primary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadarSweepCanvas(
    accentColor: Color,
    isReceiveMode: Boolean
) {
    val transition = rememberInfiniteTransition(label = "radar_anim")
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isReceiveMode) 3200 else 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_sweep"
    )
    val pulse1 by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_pulse_1"
    )
    val pulse2 by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, delayMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_pulse_2"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxRadius = size.minDimension / 2f

        // Soft ambient radar backdrop
        drawCircle(
            color = accentColor.copy(alpha = 0.06f),
            radius = maxRadius,
            center = center
        )

        // Static concentric rings
        listOf(0.35f, 0.65f, 0.96f).forEach { fraction ->
            drawCircle(
                color = accentColor.copy(alpha = 0.18f),
                radius = maxRadius * fraction,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )
        }

        // Subtle crosshair grid lines
        drawLine(
            color = accentColor.copy(alpha = 0.12f),
            start = Offset(center.x - maxRadius, center.y),
            end = Offset(center.x + maxRadius, center.y),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = accentColor.copy(alpha = 0.12f),
            start = Offset(center.x, center.y - maxRadius),
            end = Offset(center.x, center.y + maxRadius),
            strokeWidth = 1.dp.toPx()
        )

        // Expanding animated concentric pulse waves
        drawCircle(
            color = accentColor.copy(alpha = (1f - pulse1) * 0.42f),
            radius = maxRadius * pulse1,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )
        drawCircle(
            color = accentColor.copy(alpha = (1f - pulse2) * 0.42f),
            radius = maxRadius * pulse2,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )

        // Continuous rotating sweep wedge
        rotate(degrees = sweepAngle, pivot = center) {
            drawCircle(
                brush = Brush.sweepGradient(
                    0.0f to Color.Transparent,
                    0.72f to Color.Transparent,
                    0.96f to accentColor.copy(alpha = 0.30f),
                    1.0f to accentColor.copy(alpha = 0.55f),
                    center = center
                ),
                radius = maxRadius * 0.96f,
                center = center
            )
            drawLine(
                color = accentColor.copy(alpha = 0.72f),
                start = center,
                end = Offset(center.x + maxRadius * 0.96f, center.y),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun PeerBubbleCard(
    peer: DiscoveredPeer,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val soft = MaterialTheme.colorScheme.primaryContainer
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier
            .width(126.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(1.2.dp, primary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(vertical = 12.dp, horizontal = 10.dp)
            .testTag("radar_peer_${peer.id}")
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(soft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PhoneAndroid,
                    contentDescription = peer.name,
                    tint = primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = peer.name,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (enabled) "Tocar para enviar" else peer.host,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
