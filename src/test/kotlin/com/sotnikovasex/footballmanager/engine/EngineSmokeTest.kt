package com.sotnikovasex.footballmanager.engine

import com.sotnikovasex.footballmanager.domain.Player
import com.sotnikovasex.footballmanager.domain.PlayerSkills
import com.sotnikovasex.footballmanager.domain.Position
import com.sotnikovasex.footballmanager.domain.Specialty
import com.sotnikovasex.footballmanager.domain.CareerProfile
import com.sotnikovasex.footballmanager.domain.CoachTarget
import com.sotnikovasex.footballmanager.domain.PlayerCareer
import com.sotnikovasex.footballmanager.domain.PlayerCareerStatus

private fun player(id: String, position: Position, skill: Int = 65) = Player(
    id = id,
    name = id,
    position = position,
    skills = PlayerSkills(
        acceleration = skill, sprintSpeed = skill, positioning = skill, finishing = skill,
        shotPower = skill, longShots = skill, volleys = skill, penalties = skill, vision = skill,
        crossing = skill, freeKickAccuracy = skill, shortPassing = skill, longPassing = skill,
        curve = skill, agility = skill, balance = skill, reactions = skill, ballControl = skill,
        dribbling = skill, interceptions = skill, headingAccuracy = skill, marking = skill,
        standingTackle = skill, slidingTackle = skill, jumping = skill, stamina = skill,
        strength = skill, aggression = skill, gkDiving = skill, gkHandling = skill,
        gkKicking = skill, gkPositioning = skill, gkReflexes = skill
    )
)

private fun team(id: String, outfieldSkill: Int, keeperSkill: Int) = Team(
    id = id,
    name = id,
    players = listOf(player("$id-gk", Position.GK, keeperSkill)) +
        (1..10).map { player("$id-$it", Position.CM, outfieldSkill) }
)

fun main() {
    val home = team("home", 72, 68)
    val away = team("away", 64, 70)
    val simulator = MatchSimulator()
    val rules = MatchRules(halfLengthMinutes = 3, extraTimeHalfLengthMinutes = 2)

    val first = simulator.simulate(home, away, rules, seed = 41L)
    val repeat = simulator.simulate(home, away, rules, seed = 41L)
    check(first == repeat) { "A fixed seed must reproduce the same match." }
    check(first.timeline.count { it.type == EventType.MINUTE_TICK } in 6..10)
    check(first.score.home == first.timeline.count { it.type == EventType.GOAL && it.teamId == home.id })
    check(first.score.away == first.timeline.count { it.type == EventType.GOAL && it.teamId == away.id })

    val goalfulMatch = (0L..100L).asSequence()
        .map { simulator.simulate(home, away, rules.copy(requiresWinner = false), seed = it) }
        .first { it.score.home + it.score.away > 0 }
    check(goalfulMatch.timeline.filter { it.type == EventType.GOAL }.all { goal ->
        goalfulMatch.timeline.any {
            it.minute == goal.minute && it.type == EventType.CHANCE_CREATED && it.teamId == goal.teamId
        } && goalfulMatch.timeline.any {
            it.minute == goal.minute && it.type == EventType.SHOT && it.teamId == goal.teamId
        }
    }) { "Every goal must have a chance and a shot in the event chain." }
    check(goalfulMatch.score.home == goalfulMatch.timeline.count {
        it.type == EventType.GOAL && it.teamId == home.id
    })
    check(goalfulMatch.score.away == goalfulMatch.timeline.count {
        it.type == EventType.GOAL && it.teamId == away.id
    })

    val drawOnly = simulator.simulate(
        home,
        away,
        MatchRules(halfLengthMinutes = 1, extraTimeHalfLengthMinutes = 0, requiresWinner = false),
        seed = 8L
    )
    check(drawOnly.decision in setOf(MatchDecision.DRAW, MatchDecision.REGULATION))
    check(drawOnly.penaltyScore == null)

    val shootout = (0L..100L).asSequence()
        .map {
            simulator.simulate(
                home,
                away,
                MatchRules(halfLengthMinutes = 1, extraTimeHalfLengthMinutes = 0, minimumPenaltyAttempts = 1),
                seed = it
            )
        }
        .first { it.decision == MatchDecision.PENALTIES }
    check(shootout.penaltyScore?.home != shootout.penaltyScore?.away)
    check(shootout.timeline.count {
        it.type == EventType.PENALTY_SCORED || it.type == EventType.PENALTY_MISSED
    } >= 2)

    val elite = player("elite", Position.ST, 90)
    check(Specialty.CLINICAL_FINISHER in elite.specialties)
    check(Specialty.POACHER in elite.specialties)

    check(runCatching { player("invalid", Position.ST, 100) }.isFailure)
    check(runCatching {
        CareerProfile(playerCareer = PlayerCareer("career-player")).startCoaching(CoachTarget.Club("club-1"))
    }.isFailure)
    val multiRoleCareer = CareerProfile(playerCareer = PlayerCareer("career-player"))
        .retirePlayer()
        .startCoaching(CoachTarget.Club("club-1"))
        .acquireClub("club-1")
        .acquireClub("club-2")
        .acquireClub("club-3")
        .acquireClub("club-4")
        .acquireClub("club-5")
    check(multiRoleCareer.playerCareer?.status == PlayerCareerStatus.RETIRED)
    check(multiRoleCareer.coachTarget == CoachTarget.Club("club-1"))
    check(multiRoleCareer.ownedClubIds.size == CareerProfile.MAX_OWNED_CLUBS)
    check(runCatching { multiRoleCareer.acquireClub("club-6") }.isFailure)
    check(runCatching { multiRoleCareer.startCoaching(CoachTarget.NationalTeam("national-team")) }.isFailure)
    println("Engine smoke tests passed.")
}
