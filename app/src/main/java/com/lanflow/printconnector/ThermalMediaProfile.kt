package com.lanflow.printconnector

enum class ThermalMediaProfile(
    val mediaId: String,
    val label: String,
    val printableWidthDots: Int,
) {
    PAPER_58_MM("LANFLOW_58X200_MM", "58 × 200 mm", 384),
    PAPER_80_MM("LANFLOW_80X200_MM", "80 × 200 mm", 576);

    companion object {
        fun fromMediaId(mediaId: String?): ThermalMediaProfile? =
            entries.firstOrNull { it.mediaId == mediaId }
    }
}
