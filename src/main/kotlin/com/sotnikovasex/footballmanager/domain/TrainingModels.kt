package com.sotnikovasex.footballmanager.domain

enum class TrainingFocus {
    TECHNICAL,
    PHYSICAL,
    FINISHING,
    DEFENDING,
    TACTICAL
}

data class PlayerCondition(
    val fitness: Int = 100,
    val sharpness: Int = 50
) {
    init {
        require(fitness in 0..100) { "Fitness must be between 0 and 100." }
        require(sharpness in 0..100) { "Sharpness must be between 0 and 100." }
    }

    fun afterTraining(intensityPercent: Int): PlayerCondition {
        require(intensityPercent in 1..100) {
            "Training intensity must be between 1 and 100."
        }
        val fitnessCost = (intensityPercent + 9) / 10
        val sharpnessGain = (intensityPercent + 24) / 25
        return copy(
            fitness = (fitness - fitnessCost).coerceAtLeast(0),
            sharpness = (sharpness + sharpnessGain).coerceAtMost(100)
        )
    }

    fun recover(restDays: Int): PlayerCondition {
        require(restDays > 0) { "Rest days must be positive." }
        return copy(fitness = (fitness + restDays * 12).coerceAtMost(100))
    }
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
    val overallAfter: Int,
    val fitnessBefore: Int,
    val fitnessAfter: Int
) {
    val improvement: Int
        get() = overallAfter - overallBefore
}
