package com.sotnikovasex.footballmanager.engine

import com.sotnikovasex.footballmanager.domain.Player
import com.sotnikovasex.footballmanager.domain.Position
import java.util.Random

class MatchSimulator {
    fun simulate(
        home: Team,
        away: Team,
        rules: MatchRules = MatchRules(),
        seed: Long
    ): MatchResult {
        require(home.id != away.id) { "A team cannot play against itself." }

        val random = Random(seed)
        val events = ArrayList<MatchEvent>(rules.halfLengthMinutes * 4 + rules.extraTimeHalfLengthMinutes * 4 + 16)
        var homeGoals = 0
        var awayGoals = 0

        fun score() = Score(homeGoals, awayGoals)
        fun event(minute: Int, phase: MatchPhase, type: EventType, team: Team? = null) {
            events += MatchEvent(minute, phase, type, team?.id, score())
        }
        fun addGoal(team: Team) {
            if (team.id == home.id) homeGoals++ else awayGoals++
        }
        fun playPeriod(startMinute: Int, length: Int, phase: MatchPhase) {
            for (offset in 1..length) {
                val minute = startMinute + offset
                event(minute, phase, EventType.MINUTE_TICK)
                val homeFirst = random.nextBoolean()
                if (homeFirst) {
                    tryAttack(home, away, minute, phase, random, ::event, ::addGoal)
                    tryAttack(away, home, minute, phase, random, ::event, ::addGoal)
                } else {
                    tryAttack(away, home, minute, phase, random, ::event, ::addGoal)
                    tryAttack(home, away, minute, phase, random, ::event, ::addGoal)
                }
            }
        }

        playPeriod(0, rules.halfLengthMinutes, MatchPhase.FIRST_HALF)
        event(rules.halfLengthMinutes, MatchPhase.FIRST_HALF, EventType.HALF_TIME)
        playPeriod(rules.halfLengthMinutes, rules.halfLengthMinutes, MatchPhase.SECOND_HALF)
        val regulationEnd = rules.halfLengthMinutes * 2
        event(regulationEnd, MatchPhase.SECOND_HALF, EventType.FULL_TIME)

        var decision = if (homeGoals == awayGoals) MatchDecision.DRAW else MatchDecision.REGULATION
        var penaltyScore: Score? = null

        if (homeGoals == awayGoals && rules.requiresWinner) {
            if (rules.extraTimeHalfLengthMinutes > 0) {
                event(regulationEnd, MatchPhase.EXTRA_TIME_FIRST_HALF, EventType.EXTRA_TIME_START)
                playPeriod(
                    regulationEnd,
                    rules.extraTimeHalfLengthMinutes,
                    MatchPhase.EXTRA_TIME_FIRST_HALF
                )
                val extraHalfEnd = regulationEnd + rules.extraTimeHalfLengthMinutes
                event(extraHalfEnd, MatchPhase.EXTRA_TIME_FIRST_HALF, EventType.HALF_TIME)
                playPeriod(
                    extraHalfEnd,
                    rules.extraTimeHalfLengthMinutes,
                    MatchPhase.EXTRA_TIME_SECOND_HALF
                )
                event(
                    regulationEnd + rules.extraTimeHalfLengthMinutes * 2,
                    MatchPhase.EXTRA_TIME_SECOND_HALF,
                    EventType.FULL_TIME
                )
            }

            if (homeGoals == awayGoals) {
                penaltyScore = runShootout(
                    home,
                    away,
                    regulationEnd + rules.extraTimeHalfLengthMinutes * 2,
                    rules.minimumPenaltyAttempts,
                    random,
                    ::event
                )
                decision = MatchDecision.PENALTIES
            } else {
                decision = MatchDecision.EXTRA_TIME
            }
        }

        return MatchResult(home.id, away.id, score(), decision, penaltyScore, events.toList())
    }

    private fun tryAttack(
        attacking: Team,
        defending: Team,
        minute: Int,
        phase: MatchPhase,
        random: Random,
        event: (Int, MatchPhase, EventType, Team?) -> Unit,
        addGoal: (Team) -> Unit
    ) {
        val attack = attacking.attackRating(minute)
        val defense = defending.defenseRating(minute)
        val chanceProbability = (8 + (attack - defense) / 8).coerceIn(3, 14)
        if (random.nextInt(100) >= chanceProbability) return

        event(minute, phase, EventType.CHANCE_CREATED, attacking)
        event(minute, phase, EventType.SHOT, attacking)
        if (random.nextInt(100) >= 70) {
            event(minute, phase, EventType.SHOT_MISSED, attacking)
            return
        }

        val keeper = defending.goalkeeperRating()
        val finishing = attacking.averageOutfield { it.skills.finishing }
        val shotPower = attacking.averageOutfield { it.skills.shotPower }
        val goalProbability = (42 + (finishing + shotPower) / 6 - keeper / 5).coerceIn(8, 78)
        if (random.nextInt(100) < goalProbability) {
            addGoal(attacking)
            event(minute, phase, EventType.GOAL, attacking)
            return
        }

        event(minute, phase, EventType.SHOT_SAVED, defending)
    }

    private fun runShootout(
        home: Team,
        away: Team,
        minute: Int,
        attempts: Int,
        random: Random,
        event: (Int, MatchPhase, EventType, Team?) -> Unit
    ): Score {
        var homePens = 0
        var awayPens = 0

        fun kick(team: Team, opponent: Team): Boolean {
            val kickerSkill = team.players.maxOf { it.skills.penalties }
            val keeperSkill = opponent.goalkeeperRating()
            return random.nextInt(100) < (70 + kickerSkill / 8 - keeperSkill / 12).coerceIn(55, 92)
        }

        fun record(team: Team, scored: Boolean) {
            if (scored) {
                if (team.id == home.id) homePens++ else awayPens++
            }
            event(
                minute,
                MatchPhase.PENALTIES,
                if (scored) EventType.PENALTY_SCORED else EventType.PENALTY_MISSED,
                team
            )
        }

        for (round in 1..attempts) {
            record(home, kick(home, away))
            if (homePens > awayPens + (attempts - round)) return Score(homePens, awayPens)
            record(away, kick(away, home))
            if (awayPens > homePens + (attempts - round)) return Score(homePens, awayPens)
        }

        while (homePens == awayPens) {
            record(home, kick(home, away))
            record(away, kick(away, home))
        }
        return Score(homePens, awayPens)
    }
}

private fun Team.attackRating(minute: Int): Int = averageOutfield { player ->
    val skills = player.skills
    (skills.finishing + skills.positioning + skills.shotPower + skills.ballControl +
        skills.dribbling + skills.shortPassing + skills.vision + skills.acceleration +
        skills.sprintSpeed) / 9
} - fatiguePenalty(minute)

private fun Team.defenseRating(minute: Int): Int = averageOutfield { player ->
    val skills = player.skills
    (skills.interceptions + skills.marking + skills.standingTackle + skills.slidingTackle +
        skills.headingAccuracy + skills.reactions + skills.strength) / 7
} - fatiguePenalty(minute)

private fun Team.goalkeeperRating(): Int {
    val keepers = players.filter { it.position == Position.GK }
    if (keepers.isEmpty()) return averageOutfield { it.skills.reactions }
    return keepers.sumOf {
        (it.skills.gkDiving + it.skills.gkHandling + it.skills.gkPositioning + it.skills.gkReflexes) / 4
    } / keepers.size
}

private fun Team.fatiguePenalty(minute: Int): Int {
    if (minute <= 45) return 0
    val averageStamina = players.sumOf { it.skills.stamina } / players.size
    return ((minute - 45) * (99 - averageStamina) / 600).coerceAtMost(8)
}

private inline fun Team.averageOutfield(skill: (Player) -> Int): Int {
    val outfieldPlayers = players.filter { it.position != Position.GK }
    val squad = if (outfieldPlayers.isEmpty()) players else outfieldPlayers
    return squad.sumOf(skill) / squad.size
}
