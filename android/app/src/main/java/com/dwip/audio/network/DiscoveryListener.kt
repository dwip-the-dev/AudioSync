package com.dwip.audio.network

import com.dwip.audio.model.DiscoveredPc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress

class DiscoveryListener {
    fun listen(): Flow<DiscoveredPc> = callbackFlow {
        val socket = DatagramSocket(null)
        socket.reuseAddress = true
        socket.bind(InetSocketAddress(45454))
        val buf = ByteArray(2048)
        val thread = Thread {
            while (!isClosedForSend) {
                try {
                    val pkt = DatagramPacket(buf, buf.size)
                    socket.receive(pkt)
                    val text = String(pkt.data, 0, pkt.length)
                    val json = JSONObject(text)
                    if (json.optString("type") == "announce") {
                        trySend(
                            DiscoveredPc(
                                name = json.optString("name", "PC"),
                                ip = json.optString("ip"),
                                port = json.optInt("port", 45455),
                                version = json.optString("version")
                            )
                        )
                    }
                } catch (_: Exception) { }
            }
        }
        thread.isDaemon = true
        thread.start()
        awaitClose { socket.close() }
    }.flowOn(Dispatchers.IO)
}
EOF