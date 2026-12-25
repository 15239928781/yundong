package com.yuedong.app.workout

enum class Sport(
    val id: String,
    val label: String,
    val outdoor: Boolean,
    val usesPace: Boolean,
    val met: Double
) {
    OUTDOOR_RUN("outdoor_run", "户外跑步", true, true, 8.0),
    INDOOR_RUN("indoor_run", "室内跑步", false, true, 8.0),
    WALK("walk", "步行", true, true, 3.8),
    RIDE("ride", "骑行", true, false, 6.8),
    HIKE("hike", "徒步", true, true, 6.0);

    companion object {
        fun from(id: String?): Sport = entries.firstOrNull { it.id == id } ?: OUTDOOR_RUN

        fun filterId(label: String): String? = when (label) {
            "跑步" -> "run"
            "步行" -> "walk"
            "骑行" -> "ride"
            "徒步" -> "hike"
            else -> null
        }
    }
}
