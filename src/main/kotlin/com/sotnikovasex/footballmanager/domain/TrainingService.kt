package com.sotnikovasex.footballmanager.domain

object TrainingService {
    fun applySession(player: Player, plan: TrainingPlan): TrainingOutcome {
        require(plan.intensityPercent in 1..100) {
            "Training intensity must be between 1 and 100."
        }

        val before = player.skills.all().average().toInt()
        val unit = when {
            plan.intensityPercent >= 80 -> 2
            plan.intensityPercent >= 50 -> 1
            else -> 0
        }
        val adjusted = adjustedSkills(player.skills, plan.focus, unit)
        val trained = player.copy(
            skills = adjusted,
            condition = player.condition.afterTraining(plan.intensityPercent)
        )
        val after = adjusted.all().average().toInt()

        return TrainingOutcome(
            player = trained,
            result = TrainingResult(
                playerId = player.id,
                planId = plan.id,
                focus = plan.focus,
                overallBefore = before,
                overallAfter = after,
                fitnessBefore = player.condition.fitness,
                fitnessAfter = trained.condition.fitness
            )
        )
    }

    fun recover(player: Player, restDays: Int = 1): Player =
        player.copy(condition = player.condition.recover(restDays))

    private fun adjustedSkills(
        skills: PlayerSkills,
        focus: TrainingFocus,
        unit: Int
    ): PlayerSkills {
        val technical = focus == TrainingFocus.TECHNICAL
        val physical = focus == TrainingFocus.PHYSICAL
        val finishing = focus == TrainingFocus.FINISHING
        val defending = focus == TrainingFocus.DEFENDING
        val tactical = focus == TrainingFocus.TACTICAL

        fun increase(value: Int, enabled: Boolean) =
            (value + if (enabled) unit else 0).coerceIn(0, 99)

        return PlayerSkills(
            acceleration = increase(skills.acceleration, physical),
            sprintSpeed = increase(skills.sprintSpeed, physical),
            positioning = increase(skills.positioning, finishing || tactical),
            finishing = increase(skills.finishing, finishing),
            shotPower = increase(skills.shotPower, finishing),
            longShots = increase(skills.longShots, finishing),
            volleys = increase(skills.volleys, finishing),
            penalties = increase(skills.penalties, finishing),
            vision = increase(skills.vision, technical || tactical),
            crossing = increase(skills.crossing, technical),
            freeKickAccuracy = increase(skills.freeKickAccuracy, technical),
            shortPassing = increase(skills.shortPassing, technical || tactical),
            longPassing = increase(skills.longPassing, technical || tactical),
            curve = increase(skills.curve, technical),
            agility = increase(skills.agility, physical),
            balance = increase(skills.balance, physical),
            reactions = increase(skills.reactions, tactical),
            ballControl = increase(skills.ballControl, technical),
            dribbling = increase(skills.dribbling, technical),
            interceptions = increase(skills.interceptions, defending),
            headingAccuracy = increase(skills.headingAccuracy, defending),
            marking = increase(skills.marking, defending),
            standingTackle = increase(skills.standingTackle, defending),
            slidingTackle = increase(skills.slidingTackle, defending),
            jumping = increase(skills.jumping, physical),
            stamina = increase(skills.stamina, physical),
            strength = increase(skills.strength, physical),
            aggression = increase(skills.aggression, physical),
            gkDiving = increase(skills.gkDiving, defending),
            gkHandling = increase(skills.gkHandling, defending),
            gkKicking = increase(skills.gkKicking, technical),
            gkPositioning = increase(skills.gkPositioning, defending),
            gkReflexes = increase(skills.gkReflexes, defending)
        )
    }
}

data class TrainingOutcome(
    val player: Player,
    val result: TrainingResult
)
