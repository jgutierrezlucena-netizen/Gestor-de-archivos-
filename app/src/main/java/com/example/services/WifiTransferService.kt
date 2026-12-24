package com.example.services

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.FileEntryEntity
import com.example.ui.util.formatFileSize
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder

data class WifiServerState(
    val isRunning: Boolean = false,
    val url: String = "",
    val ipAddress: String = "",
    val port: Int = 8080,
    val servedRequestsCount: Int = 0,
    val errorMessage: String? = null
)

class WifiTransferService(
    private val filesProvider: () -> List<FileEntryEntity>
) {
    private val _state = MutableStateFlow(WifiServerState())
    val state: StateFlow<WifiServerState> = _state.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null

    fun startServer(scope: CoroutineScope) {
        if (_state.value.isRunning) return
        serverJob = scope.launch(Dispatchers.IO) {
            try {
                val socket = runCatching { ServerSocket(8080) }.getOrElse { ServerSocket(0) }
                serverSocket = socket
                val port = socket.localPort
                val ip = findLocalIpv4Address()
                val url = "http://$ip:$port"
                _state.value = WifiServerState(
                    isRunning = true,
                    url = url,
                    ipAddress = ip,
                    port = port,
                    servedRequestsCount = 0
                )

                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch(Dispatchers.IO) {
                        handleClient(client)
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isRunning = false,
                        errorMessage = "No se pudo iniciar el servidor local: ${e.message}"
                    )
                }
            }
        }
    }

    fun stopServer() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        serverJob?.cancel()
        serverJob = null
        _state.update { it.copy(isRunning = false, url = "") }
    }

    private fun handleClient(client: Socket) {
        client.use { socket ->
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            val path = parts.getOrNull(1) ?: "/"
            val output = socket.getOutputStream()

            val unlockedFiles = filesProvider().filter {
                !it.isFolder && !it.inTrash && !it.inVault && !it.isHidden && !it.isDecoy && it.diskPath != null
            }

            if (path.startsWith("/download/")) {
                val id = URLDecoder.decode(path.removePrefix("/download/"), "UTF-8")
                val entry = unlockedFiles.find { it.id == id }
                val file = entry?.diskPath?.let { File(it) }
                if (entry != null && file != null && file.exists()) {
                    _state.update { it.copy(servedRequestsCount = it.servedRequestsCount + 1) }
                    sendFileResponse(output, entry, file)
                } else {
                    sendHtmlResponse(output, "404 Not Found", "<h1>Archivo no disponible</h1>")
                }
            } else {
                _state.update { it.copy(servedRequestsCount = it.servedRequestsCount + 1) }
                val html = buildPortalHtml(unlockedFiles)
                sendHtmlResponse(output, "200 OK", html)
            }
        }
    }

    private fun sendHtmlResponse(output: OutputStream, status: String, html: String) {
        val body = html.toByteArray(Charsets.UTF_8)
        val headers = buildString {
            append("HTTP/1.1 $status\r\n")
            append("Content-Type: text/html; charset=UTF-8\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(headers.toByteArray(Charsets.US_ASCII))
        output.write(body)
        output.flush()
    }

    private fun sendFileResponse(output: OutputStream, entry: FileEntryEntity, file: File) {
        val headers = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: ${entry.mimeType}\r\n")
            append("Content-Length: ${file.length()}\r\n")
            append("Content-Disposition: attachment; filename=\"${entry.name.replace("\"", "")}\"\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(headers.toByteArray(Charsets.US_ASCII))
        FileInputStream(file).use { input ->
            input.copyTo(output, bufferSize = 16 * 1024)
        }
        output.flush()
    }

    private fun buildPortalHtml(files: List<FileEntryEntity>): String {
        val rows = files.joinToString("\n") { f ->
            """
            <div class="card">
              <div>
                <div class="name">${escapeHtml(f.name)}</div>
                <div class="meta">${formatFileSize(f.sizeBytes)} • ${escapeHtml(f.mimeType)}</div>
              </div>
              <a class="btn" href="/download/${escapeHtml(f.id)}">Descargar</a>
            </div>
            """.trimIndent()
        }
        return """
            <!doctype html>
            <html lang="es">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1" />
              <title>MiGestor • Transferencia Wi-Fi Local</title>
              <style>
                body { background:#020617; color:#f1f5f9; font-family:system-ui,sans-serif; margin:0; padding:24px; }
                .wrap { max-width:760px; margin:0 auto; }
                h1 { color:#818cf8; margin-bottom:6px; }
                p { color:#94a3b8; margin-top:0; }
                .card { display:flex; justify-content:space-between; align-items:center; background:#0f172a; border:1px solid #1e293b; border-radius:14px; padding:14px 16px; margin-bottom:10px; gap:12px; }
                .name { font-weight:600; word-break:break-word; }
                .meta { color:#94a3b8; font-size:13px; margin-top:3px; }
                .btn { background:#6366f1; color:white; text-decoration:none; padding:10px 16px; border-radius:10px; font-weight:600; white-space:nowrap; }
              </style>
            </head>
            <body>
              <div class="wrap">
                <h1>MiGestor • Wi-Fi Local</h1>
                <p>Descarga directa sin cables (${files.size} archivos disponibles)</p>
                $rows
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    fun findLocalIpv4Address(): String {
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces().toList() }.getOrDefault(emptyList())
        for (intf in interfaces) {
            if (!intf.isUp || intf.isLoopback) continue
            for (addr in intf.inetAddresses) {
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    return addr.hostAddress ?: continue
                }
            }
        }
        return "192.168.1.100"
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix[x, y]) Color.rgb(15, 23, 42) else Color.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }
}
