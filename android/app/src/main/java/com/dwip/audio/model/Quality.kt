package com.dwip.audio.model

enum class Quality(val wire: String, val label: String) {
    LOW("Low", "Low (22k/mono/16)"),
    MEDIUM("Medium", "Medium (44k/stereo/16)"),
    HIGH("High", "High (48k/stereo/16)"),
    ULTRA("Ultra", "Ultra (96k/stereo/16)"),
    INSANE("Insane", "Insane (96k/stereo/32f)");

    companion object {
        fun fromWire(s: String): Quality = entries.firstOrNull { it.wire.equals(s, true) } ?: HIGH
    }
}
EOF