package com.dwip.audio.model

data class AudioFormatSpec(
    val sampleRate: Int,
    val channels: Int,
    val bits: Int,
    val float: Boolean,
    val frameMs: Int
)
EOF