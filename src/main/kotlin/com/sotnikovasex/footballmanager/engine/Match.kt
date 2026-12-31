package com.sotnikovasex.footballmanager.engine

import com.sotnikovasex.footballmanager.domain.Player

data class Team(
    val id: String,
    val name: String,
    val players: List<Player>
) {
    init {
        require(id.isNotBlank()) { "Team id must not be blank." }
        require(name.isNotBlank()) { "Team name must not be blank." }
        require(players.isNotEmpty()) { "A team must have at least one player." }
        require(players.map { it.id }.distinct().size == players.size) { "Player ids must be unique within a team." }
    }
}
data class MatchRules(
    val halfLengthMinutes: Int = 45,
    val extraTimeHalfLengthMinutes: Int = 15,
    val requiresWinner: Boolean = true,
    val minimumPenaltyAttempts: Int = 5
) {
    init {
        require(halfLengthMinutes > 0) { "Half length must be positive." }
        require(extraTimeHalfLengthMinutes >= 0) { "Extra time length cannot be negative." }
        require(minimumPenaltyAttempts > 0) { "Penalty attempts must be positive." }
    }
}

enum class MatchPhase { FIRST_HALF, SECOND_HALF, EXTRA_TIME_FIRST_HALF, EXTRA_TIME_SECOND_HALF, PENALTIES }
enum class EventType {
    MINUTE_TICK, CHANCE_CREATED, SHOT, SHOT_SAVED, SHOT_MISSED, GOAL,
    HALF_TIME, FULL_TIME, EXTRA_TIME_START, PENALTY_SCORED, PENALTY_MISSED
}
enum class MatchDecision { REGULATION, EXTRA_TIME, PENALTIES, DRAW }

data class Score(val home: Int, val away: Int)

data class MatchEvent(
    val minute: Int,
    val phase: MatchPhase,
    val type: EventType,
    val teamId: String? = null,
    val score: Score
)

data class MatchResult(
    val homeTeamId: String,
    val awayTeamId: String,
    val score: Score,
    val decision: MatchDecision,
    val penaltyScore: Score?,
    val timeline: List<MatchEvent>
)
