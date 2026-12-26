package com.example.services

import android.content.Context
import android.media.MediaScannerConnection
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import com.example.data.model.FileEntryEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.UUID

enum class DirectRadarMode {
    SEND,
    RECEIVE
}

data class DiscoveredPeer(
    val id: String,
    val name: String,
    val host: String,
    val port: Int,
    val lastSeenMs: Long = System.currentTimeMillis()
)

data class DirectTransferState(
    val isActive: Boolean = false,
    val mode: DirectRadarMode = DirectRadarMode.SEND,
    val deviceName: String = "",
    val localIp: String = "",
    val listeningPort: Int = 0,
    val discoveredPeers: List<DiscoveredPeer> = emptyList(),
    val isTransferring: Boolean = false,
    val transferDirection: DirectRadarMode = DirectRadarMode.SEND,
    val transferFileName: String = "",
    val transferProgress: Float = 0f,
    val transferredBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val statusText: String = "",
    val lastCompletedMessage: String? = null,
    val errorMessage: String? = null,
    val needsAllFilesPermission: Boolean = false
)

/**
 * Peer-to-peer LAN direct file transfer service using Android NSD (_migestor._tcp.)
 * plus UDP broadcast beacon discovery (hotspot friendly) and raw TCP streaming.
 */
class DirectTransferService(
    private val context: Context,
    private val onFilesReceived: (savedFiles: List<File>, senderName: String) -> Unit = { _, _ -> }
) {
    companion object {
        const val SERVICE_TYPE = "_migestor._tcp."
        const val UDP_DISCOVERY_PORT = 45454
        private const val PROTOCOL_MAGIC = "MGXFER1"
        private const val BUFFER_SIZE = 32 * 1024
        private const val PEER_STALE_MS = 12_000L
    }

    private val instanceId: String = UUID.randomUUID().toString().take(8)
    private val deviceDisplayName: String = buildFriendlyDeviceName()
    private val nsdManager: NsdManager? = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager: WifiManager? = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val _state = MutableStateFlow(DirectTransferState(deviceName = deviceDisplayName))
    val state: StateFlow<DirectTransferState> = _state.asStateFlow()

    private var multicastLock: WifiManager.MulticastLock? = null
    private var serverSocket: ServerSocket? = null
    private var udpSocket: DatagramSocket? = null
    private var activeTransferSocket: Socket? = null
    private var receiveJob: Job? = null
    private var discoveryJob: Job? = null
    private var transferJob: Job? = null
    private var registeredServiceName: String? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private var onFilesReceivedListener: ((savedFiles: List<File>, senderName: String) -> Unit)? = onFilesReceived

    fun setOnFilesReceivedListener(listener: (savedFiles: List<File>, senderName: String) -> Unit) {
        onFilesReceivedListener = listener
    }

    fun start(scope: CoroutineScope, initialMode: DirectRadarMode) {
        stop()
        acquireMulticastLock()
        val ip = findLocalIpv4Address()
        val missingAllFilesPerm = initialMode == DirectRadarMode.RECEIVE &&
            StoragePermissionHelper.isAndroid11OrAbove() &&
            !StoragePermissionHelper.hasAllFilesAccess(context)
        _state.value = DirectTransferState(
            isActive = true,
            mode = initialMode,
            deviceName = deviceDisplayName,
            localIp = ip,
            needsAllFilesPermission = missingAllFilesPerm,
            errorMessage = if (missingAllFilesPerm) {
                "Se requiere Acceso a todos los archivos para guardar en Download/MiGestor"
            } else null,
            statusText = when {
                initialMode == DirectRadarMode.SEND -> "Buscando dispositivos con MiGestor en la red..."
                missingAllFilesPerm -> "Concede Acceso a todos los archivos para recibir en Download/MiGestor"
                else -> "Visible para recibir en Download/MiGestor"
            }
        )
        if (initialMode == DirectRadarMode.SEND) {
            startSenderDiscovery(scope)
        } else {
            startReceiverServer(scope)
        }
    }

    fun switchMode(scope: CoroutineScope, newMode: DirectRadarMode) {
        if (_state.value.isTransferring) {
            cancelActiveTransfer()
        }
        start(scope, newMode)
    }

    fun stop() {
        cancelActiveTransfer()
        unregisterNsdService()
        stopNsdDiscovery()
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { udpSocket?.close() }
        udpSocket = null
        receiveJob?.cancel()
        receiveJob = null
        discoveryJob?.cancel()
        discoveryJob = null
        releaseMulticastLock()
        _state.update {
            it.copy(
                isActive = false,
                discoveredPeers = emptyList(),
                isTransferring = false,
                transferProgress = 0f,
                listeningPort = 0
            )
        }
    }

    fun clearFeedback() {
        _state.update { it.copy(lastCompletedMessage = null, errorMessage = null, needsAllFilesPermission = false) }
    }

    fun sendFilesToPeer(
        scope: CoroutineScope,
        peer: DiscoveredPeer,
        entries: List<FileEntryEntity>
    ) {
        val validFiles = entries.mapNotNull { entry ->
            val path = entry.diskPath ?: return@mapNotNull null
            val f = File(path)
            if (f.exists() && f.isFile) entry to f else null
        }
        if (validFiles.isEmpty()) {
            _state.update { it.copy(errorMessage = "Selecciona al menos un archivo válido para enviar") }
            return
        }

        cancelActiveTransfer()
        val totalBytes = validFiles.sumOf { it.second.length().coerceAtLeast(0L) }
        _state.update {
            it.copy(
                isTransferring = true,
                transferDirection = DirectRadarMode.SEND,
                transferFileName = validFiles.first().first.name,
                transferProgress = 0f,
                transferredBytes = 0L,
                totalBytes = totalBytes,
                errorMessage = null,
                lastCompletedMessage = null,
                statusText = "Conectando con ${peer.name}..."
            )
        }

        transferJob = scope.launch(Dispatchers.IO) {
            var socket: Socket? = null
            val wakeLock = AppNotificationHelper.acquireTemporaryWakeLock(context, "DirectSend")
            try {
                socket = Socket().apply {
                    connect(java.net.InetSocketAddress(peer.host, peer.port), 10_000)
                    soTimeout = 30_000
                }
                activeTransferSocket = socket

                val out = DataOutputStream(BufferedOutputStream(socket.getOutputStream(), BUFFER_SIZE))
                val inp = DataInputStream(BufferedInputStream(socket.getInputStream()))

                out.writeUTF(PROTOCOL_MAGIC)
                out.writeUTF(deviceDisplayName)
                out.writeInt(validFiles.size)

                var sentTotal = 0L
                val buffer = ByteArray(BUFFER_SIZE)

                validFiles.forEach { (entry, file) ->
                    val fileLen = file.length()
                    out.writeUTF(entry.name)
                    out.writeUTF(entry.mimeType.ifBlank { "*/*" })
                    out.writeLong(fileLen)

                    _state.update {
                        it.copy(
                            transferFileName = entry.name,
                            statusText = "Enviando ${entry.name} a ${peer.name}..."
                        )
                    }

                    FileInputStream(file).use { fis ->
                        var read: Int
                        while (fis.read(buffer).also { read = it } != -1) {
                            if (!isActive) throw CancellationException("Transferencia cancelada")
                            out.write(buffer, 0, read)
                            sentTotal += read
                            val prog = if (totalBytes > 0L) (sentTotal.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 1f
                            _state.update {
                                it.copy(
                                    transferredBytes = sentTotal,
                                    transferProgress = prog
                                )
                            }
                        }
                    }
                }
                out.flush()

                val ack = runCatching { inp.readUTF() }.getOrDefault("OK")
                if (ack != "OK") {
                    throw IllegalStateException("El receptor respondió con un estado inesperado: $ack")
                }

                val summary = if (validFiles.size == 1) {
                    "Enviado «${validFiles.first().first.name}» a ${peer.name}"
                } else {
                    "Enviados ${validFiles.size} archivos a ${peer.name}"
                }
                _state.update {
                    it.copy(
                        isTransferring = false,
                        transferProgress = 1f,
                        lastCompletedMessage = summary,
                        statusText = summary
                    )
                }
                AppNotificationHelper.vibrateShort(context)
                AppNotificationHelper.postCompletionNotification(
                    context = context,
                    notificationId = 2001,
                    title = "Envío completado",
                    body = summary
                )
            } catch (ce: CancellationException) {
                _state.update {
                    it.copy(
                        isTransferring = false,
                        transferProgress = 0f,
                        statusText = "Envío cancelado"
                    )
                }
                throw ce
            } catch (e: Exception) {
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                _state.update {
                    it.copy(
                        isTransferring = false,
                        transferProgress = 0f,
                        errorMessage = "Error al enviar a ${peer.name}: $detail",
                        statusText = "No se completó el envío"
                    )
                }
            } finally {
                activeTransferSocket = null
                runCatching { socket?.close() }
                AppNotificationHelper.releaseWakeLock(wakeLock)
            }
        }
    }

    fun cancelActiveTransfer() {
        runCatching { activeTransferSocket?.close() }
        activeTransferSocket = null
        transferJob?.cancel()
        transferJob = null
        _state.update {
            if (it.isTransferring) {
                it.copy(
                    isTransferring = false,
                    transferProgress = 0f,
                    statusText = "Transferencia cancelada"
                )
            } else it
        }
    }

    private fun startReceiverServer(scope: CoroutineScope) {
        receiveJob = scope.launch(Dispatchers.IO) {
            try {
                val server = ServerSocket(0)
                serverSocket = server
                val port = server.localPort
                val ip = findLocalIpv4Address()

                _state.update {
                    it.copy(
                        listeningPort = port,
                        localIp = ip,
                        statusText = "Esperando envíos en $ip:$port"
                    )
                }

                registerNsdService(port)

                // Start UDP responder/beacon so mobile hotspot peers discover us even without mDNS
                launch(Dispatchers.IO) {
                    runReceiverUdpBeacon(port)
                }

                while (isActive && !server.isClosed) {
                    val client = runCatching { server.accept() }.getOrNull() ?: break
                    handleIncomingClient(client)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                _state.update {
                    it.copy(
                        errorMessage = "Error en modo recibir: $detail",
                        statusText = "No se pudo abrir el puerto receptor"
                    )
                }
            }
        }
    }

    private fun handleIncomingClient(client: Socket) {
        activeTransferSocket = client
        val wakeLock = AppNotificationHelper.acquireTemporaryWakeLock(context, "DirectReceive")
        try {
            client.soTimeout = 30_000
            val inp = DataInputStream(BufferedInputStream(client.getInputStream(), BUFFER_SIZE))
            val out = DataOutputStream(BufferedOutputStream(client.getOutputStream()))

            val magic = inp.readUTF()
            if (magic != PROTOCOL_MAGIC) {
                throw IllegalStateException("Protocolo no compatible")
            }
            val senderName = inp.readUTF().ifBlank { "Dispositivo cercano" }
            val fileCount = inp.readInt().coerceIn(0, 500)
            if (fileCount <= 0) {
                out.writeUTF("EMPTY")
                out.flush()
                return
            }

            val destDir = resolveDownloadsMiGestorDir()
            val savedFiles = ArrayList<File>()
            val buffer = ByteArray(BUFFER_SIZE)

            _state.update {
                it.copy(
                    isTransferring = true,
                    transferDirection = DirectRadarMode.RECEIVE,
                    transferProgress = 0f,
                    transferredBytes = 0L,
                    totalBytes = 0L,
                    errorMessage = null,
                    statusText = "Recibiendo $fileCount archivo(s) de $senderName..."
                )
            }

            for (i in 0 until fileCount) {
                val rawName = inp.readUTF()
                inp.readUTF() // mimeType
                val fileSize = inp.readLong().coerceAtLeast(0L)
                val safeName = sanitizeFileName(rawName)
                val targetFile = deduplicateFile(destDir, safeName)

                _state.update {
                    it.copy(
                        transferFileName = targetFile.name,
                        totalBytes = fileSize,
                        transferredBytes = 0L,
                        transferProgress = 0f,
                        statusText = "Recibiendo ${targetFile.name} (${i + 1}/$fileCount) de $senderName"
                    )
                }

                var received = 0L
                FileOutputStream(targetFile).use { fos ->
                    while (received < fileSize) {
                        val toRead = minOf(buffer.size.toLong(), fileSize - received).toInt()
                        val read = inp.read(buffer, 0, toRead)
                        if (read == -1) throw IllegalStateException("Conexión interrumpida")
                        fos.write(buffer, 0, read)
                        received += read
                        val prog = if (fileSize > 0L) (received.toFloat() / fileSize.toFloat()).coerceIn(0f, 1f) else 1f
                        _state.update {
                            it.copy(
                                transferredBytes = received,
                                transferProgress = prog
                            )
                        }
                    }
                    fos.flush()
                    runCatching { fos.fd.sync() }
                }
                savedFiles.add(targetFile)
            }

            // Immediately index received files in Android MediaStore
            if (savedFiles.isNotEmpty()) {
                runCatching {
                    MediaScannerConnection.scanFile(
                        context,
                        savedFiles.map { it.absolutePath }.toTypedArray(),
                        null,
                        null
                    )
                }
            }

            out.writeUTF("OK")
            out.flush()

            val msg = if (savedFiles.size == 1) {
                "Recibido «${savedFiles.first().name}» en Download/MiGestor"
            } else {
                "Recibidos ${savedFiles.size} archivos en Download/MiGestor"
            }
            _state.update {
                it.copy(
                    isTransferring = false,
                    transferProgress = 1f,
                    lastCompletedMessage = msg,
                    statusText = msg,
                    needsAllFilesPermission = false
                )
            }
            AppNotificationHelper.vibrateShort(context)
            AppNotificationHelper.postCompletionNotification(
                context = context,
                notificationId = 2002,
                title = "Archivos recibidos",
                body = msg
            )
            onFilesReceivedListener?.invoke(savedFiles, senderName)
        } catch (pe: AllFilesAccessRequiredException) {
            _state.update {
                it.copy(
                    isTransferring = false,
                    transferProgress = 0f,
                    needsAllFilesPermission = true,
                    errorMessage = "Se requiere Acceso a todos los archivos para guardar en Download/MiGestor",
                    statusText = "Permiso requerido para guardar archivos recibidos"
                )
            }
        } catch (e: Exception) {
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            _state.update {
                it.copy(
                    isTransferring = false,
                    transferProgress = 0f,
                    errorMessage = "Error al recibir: $detail",
                    statusText = "Esperando envíos..."
                )
            }
        } finally {
            activeTransferSocket = null
            runCatching { client.close() }
            AppNotificationHelper.releaseWakeLock(wakeLock)
        }
    }

    private fun startSenderDiscovery(scope: CoroutineScope) {
        startNsdDiscovery()
        discoveryJob = scope.launch(Dispatchers.IO) {
            // Listen for UDP announcements and broadcast periodic discovery pings
            launch(Dispatchers.IO) {
                listenForUdpPeers()
            }
            while (isActive) {
                sendUdpDiscoveryPing()
                pruneStalePeers()
                delay(2_200L)
            }
        }
    }

    private fun startNsdDiscovery() {
        val manager = nsdManager ?: return
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceType != SERVICE_TYPE && !serviceInfo.serviceType.contains("_migestor")) return
                if (serviceInfo.serviceName.endsWith("-$instanceId")) return
                runCatching {
                    @Suppress("DEPRECATION")
                    manager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                        override fun onServiceResolved(resolved: NsdServiceInfo) {
                            @Suppress("DEPRECATION")
                            val host = resolved.host?.hostAddress ?: return
                            val port = resolved.port
                            val cleanName = resolved.serviceName
                                .removePrefix("MiGestor-")
                                .substringBeforeLast("-$instanceId")
                                .substringBeforeLast("-")
                                .ifBlank { "MiGestor" }
                            if (resolved.serviceName.endsWith("-$instanceId")) return
                            upsertPeer(
                                DiscoveredPeer(
                                    id = "${host}:$port",
                                    name = cleanName,
                                    host = host,
                                    port = port
                                )
                            )
                        }
                    })
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        }
        discoveryListener = listener
        runCatching { manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    private fun stopNsdDiscovery() {
        val manager = nsdManager ?: return
        discoveryListener?.let { listener ->
            runCatching { manager.stopServiceDiscovery(listener) }
        }
        discoveryListener = null
    }

    private fun registerNsdService(port: Int) {
        val manager = nsdManager ?: return
        val cleanName = "MiGestor-${deviceDisplayName.replace(Regex("[^A-Za-z0-9 ]"), "").take(18)}-$instanceId"
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = cleanName
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                registeredServiceName = info.serviceName
            }
            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceUnregistered(info: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) = Unit
        }
        registrationListener = listener
        runCatching { manager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    private fun unregisterNsdService() {
        val manager = nsdManager ?: return
        registrationListener?.let { listener ->
            runCatching { manager.unregisterService(listener) }
        }
        registrationListener = null
        registeredServiceName = null
    }

    private suspend fun runReceiverUdpBeacon(tcpPort: Int) {
        try {
            val socket = DatagramSocket(UDP_DISCOVERY_PORT).apply {
                reuseAddress = true
                broadcast = true
                soTimeout = 1_500
            }
            udpSocket = socket
            val payloadBytes = JSONObject().apply {
                put("type", "MIGESTOR_PEER")
                put("id", instanceId)
                put("name", deviceDisplayName)
                put("port", tcpPort)
            }.toString().toByteArray(Charsets.UTF_8)

            val recvBuf = ByteArray(1024)
            var lastBroadcastMs = 0L
            while (!socket.isClosed) {
                val now = System.currentTimeMillis()
                if (now - lastBroadcastMs > 2_000L) {
                    lastBroadcastMs = now
                    runCatching {
                        val bcast = InetAddress.getByName("255.255.255.255")
                        socket.send(DatagramPacket(payloadBytes, payloadBytes.size, bcast, UDP_DISCOVERY_PORT))
                    }
                }
                try {
                    val pkt = DatagramPacket(recvBuf, recvBuf.size)
                    socket.receive(pkt)
                    val msg = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                    if (msg.contains("MIGESTOR_PING")) {
                        socket.send(DatagramPacket(payloadBytes, payloadBytes.size, pkt.address, pkt.port))
                    }
                } catch (_: SocketTimeoutException) {
                    // Normal periodic timeout for re-broadcast
                }
            }
        } catch (_: Exception) {
            // Port may be busy; NSD remains active
        }
    }

    private fun listenForUdpPeers() {
        try {
            val socket = DatagramSocket(null).apply {
                reuseAddress = true
                bind(java.net.InetSocketAddress(UDP_DISCOVERY_PORT))
                broadcast = true
                soTimeout = 2_000
            }
            udpSocket = socket
            val buf = ByteArray(1024)
            while (!socket.isClosed) {
                try {
                    val pkt = DatagramPacket(buf, buf.size)
                    socket.receive(pkt)
                    val text = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                    if (!text.contains("MIGESTOR_PEER")) continue
                    val json = JSONObject(text)
                    val id = json.optString("id")
                    if (id == instanceId) continue
                    val name = json.optString("name").ifBlank { "MiGestor" }
                    val port = json.optInt("port", 0)
                    val host = pkt.address?.hostAddress ?: continue
                    if (port in 1..65535) {
                        upsertPeer(DiscoveredPeer(id = "$host:$port", name = name, host = host, port = port))
                    }
                } catch (_: SocketTimeoutException) {
                    // Continue scanning
                }
            }
        } catch (_: Exception) {
            // NSD discovery remains active
        }
    }

    private fun sendUdpDiscoveryPing() {
        val sock = udpSocket ?: return
        runCatching {
            val pingBytes = """{"type":"MIGESTOR_PING","id":"$instanceId"}""".toByteArray(Charsets.UTF_8)
            val bcast = InetAddress.getByName("255.255.255.255")
            sock.send(DatagramPacket(pingBytes, pingBytes.size, bcast, UDP_DISCOVERY_PORT))
        }
    }

    private fun upsertPeer(peer: DiscoveredPeer) {
        _state.update { current ->
            val updated = current.discoveredPeers
                .filterNot { it.id == peer.id || (it.host == peer.host && it.port == peer.port) }
                .plus(peer.copy(lastSeenMs = System.currentTimeMillis()))
            current.copy(
                discoveredPeers = updated,
                statusText = if (current.mode == DirectRadarMode.SEND && !current.isTransferring) {
                    "${updated.size} dispositivo(s) encontrado(s). Toca para enviar."
                } else current.statusText
            )
        }
    }

    private fun pruneStalePeers() {
        val cutoff = System.currentTimeMillis() - PEER_STALE_MS
        _state.update { current ->
            val kept = current.discoveredPeers.filter { it.lastSeenMs >= cutoff }
            if (kept.size != current.discoveredPeers.size) {
                current.copy(discoveredPeers = kept)
            } else current
        }
    }

    private fun resolveDownloadsMiGestorDir(): File {
        if (StoragePermissionHelper.isAndroid11OrAbove() && !StoragePermissionHelper.hasAllFilesAccess(context)) {
            throw AllFilesAccessRequiredException()
        }
        val publicDownloads = runCatching {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        }.getOrNull() ?: throw java.io.IOException("No se encontró la carpeta pública Descargas")
        val candidate = File(publicDownloads, "MiGestor")
        if (!candidate.exists() && !candidate.mkdirs()) {
            throw java.io.IOException("No se pudo crear ${candidate.absolutePath}. Verifica el permiso de almacenamiento.")
        }
        if (!candidate.canWrite()) {
            throw java.io.IOException("Sin permiso de escritura en ${candidate.absolutePath}")
        }
        return candidate
    }

    private fun sanitizeFileName(raw: String): String {
        val base = File(raw).name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        return base.ifEmpty { "archivo_recibido" }
    }

    private fun deduplicateFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val dot = fileName.lastIndexOf('.')
        val stem = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        var i = 1
        while (candidate.exists() && i < 999) {
            candidate = File(dir, "$stem ($i)$ext")
            i++
        }
        return candidate
    }

    private fun acquireMulticastLock() {
        runCatching {
            if (multicastLock == null) {
                multicastLock = wifiManager?.createMulticastLock("migestor_nsd_lock")?.apply {
                    setReferenceCounted(false)
                }
            }
            multicastLock?.takeIf { !it.isHeld }?.acquire()
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            multicastLock?.takeIf { it.isHeld }?.release()
        }
    }

    private fun buildFriendlyDeviceName(): String {
        val mfg = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        return when {
            model.startsWith(mfg, ignoreCase = true) && model.isNotBlank() -> model
            mfg.isNotBlank() && model.isNotBlank() -> "${mfg.replaceFirstChar { it.uppercase() }} $model"
            model.isNotBlank() -> model
            else -> "Teléfono Android"
        }
    }

    private fun findLocalIpv4Address(): String {
        return runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
                ?.hostAddress
                ?: "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }
}
