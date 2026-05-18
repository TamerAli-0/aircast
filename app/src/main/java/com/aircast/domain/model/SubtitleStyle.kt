package com.aircast.domain.model

data class SubtitleStyle(
    val fontSizeSp: Int = 32,
    val colorHex: String = "#FFFFFF",
    val bgColorHex: String = "transparent",
    val positionY: Float = 0.10f  // 10% from bottom; 0.0 = bottom edge, 1.0 = top edge
) {
    companion object {
        val Default = SubtitleStyle()
    }
}
