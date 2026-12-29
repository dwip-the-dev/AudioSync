package com.dwip.audio.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.dwip.audio.model.AudioFormatSpec
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentLinkedQueue

class AudioPlayer {
    private var track: AudioTrack? = null
    private val queue = ConcurrentLinkedQueue<ByteArray>()
    private var running = false
    private var thread: Thread? = null

    fun start(spec: AudioFormatSpec) {
        stop()
        val channelMask = if (spec.channels == 1) AudioFormat.CHANNEL_OUT_MONO else AudioFormat.CHANNEL_OUT_STEREO
        val encoding = if (spec.float) AudioFormat.ENCODING_PCM_FLOAT else if (spec.bits == 32) AudioFormat.ENCODING_PCM_32BIT else AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioTrack.getMinBufferSize(spec.sampleRate, channelMask, encoding)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(spec.sampleRate)
                    .setChannelMask(channelMask)
                    .setEncoding(encoding)
                    .build()
            )
            .setBufferSizeInBytes(minBuf.coerceAtLeast(4096) * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        this.track = track
        queue.clear()
        running = true
        track.play()
        val t = Thread {
            while (running) {
                val chunk = queue.poll()
                if (chunk != null) {
                    if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
                        val fb = ByteBuffer.wrap(chunk).order(ByteOrder.nativeOrder()).asFloatBuffer()
                        val arr = FloatArray(chunk.size / 4)
                        fb.get(arr)
                        track.write(arr, 0, arr.size, AudioTrack.WRITE_BLOCKING)
                    } else {
                        track.write(chunk, 0, chunk.size, AudioTrack.WRITE_BLOCKING)
                    }
                } else {
                    Thread.sleep(1)
                }
            }
        }
        t.isDaemon = true
        t.start()
        thread = t
    }

    fun enqueue(data: ByteArray) {
        queue.offer(data)
    }

    fun stop() {
        running = false
        thread?.join(200)
        thread = null
        track?.stop()
        track?.release()
        track = null
        queue.clear()
    }
}
EOF