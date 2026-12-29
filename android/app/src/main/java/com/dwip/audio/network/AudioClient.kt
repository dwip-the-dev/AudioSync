package com.dwip.audio.network

import com.dwip.audio.audio.AudioPlayer
import com.dwip.audio.model.AudioFormatSpec
import com.dwip.audio.model.Quality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.Socket

class AudioClient {
    private var socket: Socket? = null
    private var running = false

    suspend fun stream(
        ip: String,
        port: Int,
        quality: Quality,
        player: AudioPlayer,
        onStatus: (String) -> Unit,
        onFormat: (AudioFormatSpec) -> Unit
    ) = withContext(Dispatchers.IO) {
        running = true
        try {
            val s = Socket(ip, port)
            s.tcpNoDelay = true
            socket = s
            val out = PrintWriter(s.getOutputStream(), true)
            val reader = BufferedReader(InputStreamReader(s.getInputStream()))
            out.println(JSONObject().put("type", "Hello").put("device", android.os.Build.MODEL).put("app_version", "0.1.0").toString())
            out.println(JSONObject().put("type", "Start").put("quality", quality.wire).toString())

            // read format line
            var format: AudioFormatSpec? = null
            while (running) {
                val line = reader.readLine() ?: break
                val j = JSONObject(line)
                when (j.optString("type")) {
                    "Format" -> {
                        format = AudioFormatSpec(
                            sampleRate = j.getInt("sample_rate"),
                            channels = j.getInt("channels"),
                            bits = j.getInt("bits"),
                            float = j.getBoolean("float"),
                            frameMs = j.getInt("frame_ms")
                        )
                        onFormat(format)
                        player.start(format)
                        onStatus("Streaming")
                        break
                    }
                    "Error" -> {
                        onStatus("Error: ${j.optString("message")}")
                        return@withContext
                    }
                }
            }

            // read binary frames
            val input = s.getInputStream()
            val header = ByteArray(20)
            while (running && format != null) {
                readFully(input, header)
                // magic not strictly validated to keep stream resilient
                // parse payload len at offset 16
                val len = (header[16].toInt() and 0xFF) or ((header[17].toInt() and 0xFF) shl 8) or ((header[18].toInt() and 0xFF) shl 16) or ((header[19].toInt() and 0xFF) shl 24)
                val payload = ByteArray(len)
                readFully(input, payload)
                player.enqueue(payload)
            }
        } catch (e: Exception) {
            onStatus("Disconnected: ${e.message}")
        } finally {
            stop()
        }
    }

    private fun readFully(input: java.io.InputStream, buf: ByteArray) {
        var off = 0
        while (off < buf.size) {
            val r = input.read(buf, off, buf.size - off)
            if (r < 0) throw java.io.EOFException()
            off += r
        }
    }

    fun stop() {
        running = false
        try { socket?.close() } catch (_: Exception) {}
        socket = null
    }
}
EOF