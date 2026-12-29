package com.dwip.audio.model

data class DiscoveredPc(
    val name: String,
    val ip: String,
    val port: Int = 45455,
    val version: String = ""
)
EOF