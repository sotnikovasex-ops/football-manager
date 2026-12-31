package com.sotnikovasex.footballmanager.domain

enum class TrainingFocus {
    TECHNICAL,
    PHYSICAL,
    FINISHING,
    DEFENDING,
    TACTICAL
}

data class TrainingPlan(
    val id: String,
    val clubId: String,
    val focus: TrainingFocus,
    val intensityPercent: Int
) {
    init {
        require(id.isNotBlank()) { "Training plan id must not be blank." }
        require(clubId.isNotBlank()) { "Club id must not be blank." }
        require(intensityPercent in 1..100) {
            "Training intensity must be between 1 and 100."
        }
    }
}

data class TrainingResult(
    val playerId: String,
    val planId: String,
    val focus: TrainingFocus,
    val overallBefore: Int,
    val overallAfter: Int
) {
    val improvement: Int
        get() = overallAfter - overallBefore
}
