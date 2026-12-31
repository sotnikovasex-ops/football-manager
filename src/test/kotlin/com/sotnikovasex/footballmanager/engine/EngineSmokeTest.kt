package com.sotnikovasex.footballmanager.engine

import com.sotnikovasex.footballmanager.domain.Player
import com.sotnikovasex.footballmanager.domain.PlayerSkills
import com.sotnikovasex.footballmanager.domain.Position
import com.sotnikovasex.footballmanager.domain.Specialty
import com.sotnikovasex.footballmanager.domain.CareerProfile
import com.sotnikovasex.footballmanager.domain.CoachTarget
import com.sotnikovasex.footballmanager.domain.PlayerCareer
import com.sotnikovasex.footballmanager.domain.PlayerCareerStatus
import com.sotnikovasex.footballmanager.domain.Club
import com.sotnikovasex.footballmanager.domain.Competition
import com.sotnikovasex.footballmanager.domain.CompetitionType
import com.sotnikovasex.footballmanager.domain.Fixture
import com.sotnikovasex.footballmanager.domain.SeasonCalendar
import com.sotnikovasex.footballmanager.storage.InMemoryCareerStore
import com.sotnikovasex.footballmanager.app.CareerRole
import com.sotnikovasex.footballmanager.app.DashboardCatalog
import com.sotnikovasex.footballmanager.storage.InitialGameData
import com.sotnikovasex.footballmanager.domain.SeasonStatus
import com.sotnikovasex.footballmanager.domain.FixtureResult
import com.sotnikovasex.footballmanager.domain.TransferRecord
import com.sotnikovasex.footballmanager.domain.TrainingService
import com.sotnikovasex.footballmanager.domain.CareerService
import com.sotnikovasex.footballmanager.domain.ClubFinances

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

    val club = Club("club-1", "Московский клуб")
        .addPlayer("career-player")
        .removePlayer("career-player")
        .addPlayer("career-player")
    check(club.playerIds == setOf("career-player"))
    check(runCatching { club.addPlayer("career-player") }.isFailure)

    val competition = Competition(
        "league-1",
        "Высшая лига",
        CompetitionType.LEAGUE,
        setOf("club-1", "club-2")
    )
    val calendar = SeasonCalendar("season-2026")
        .schedule(Fixture("fixture-1", "league-1", 1, "club-1", "club-2"))
    check(runCatching {
        calendar.schedule(Fixture("fixture-1", "league-1", 2, "club-2", "club-1"))
    }.isFailure)

    val store = InMemoryCareerStore()
    store.saveCareer(multiRoleCareer)
    store.savePlayer(elite)
    store.saveClub(club)
    store.saveCompetition(competition)
    store.saveSeasonCalendar(calendar)
    store.archiveMatch(first)
    check(store.loadCareer() == multiRoleCareer)
    check(store.loadPlayer("elite") == elite)
    check(store.loadClub("club-1") == club)
    check(store.loadCompetition("league-1") == competition)
    check(store.loadSeasonCalendar() == calendar)
    check(store.loadMatchArchive() == listOf(first))

    check(DashboardCatalog.state(CareerRole.PLAYER).titleRu == "Игрок")
    check(DashboardCatalog.state(CareerRole.COACH).actions.all { it.role == CareerRole.COACH })
    check(DashboardCatalog.state(CareerRole.OWNER).actions.size == 4)

    val seededStore = InitialGameData.createStore()
    check(seededStore.loadClubs().size == 6)
    check(seededStore.loadPlayers().size == 66)
    check(seededStore.loadCompetitions().size == 1)
    check(seededStore.loadSeasonCalendar()?.fixtures?.size == 15)
    check(seededStore.loadLeagueTable()?.standings?.size == 6)
    check(seededStore.loadSeasonState()?.status == SeasonStatus.ACTIVE)
    val seedFixture = seededStore.loadSeasonCalendar()?.fixtures?.first()
    check(seedFixture != null)
    val seedTable = seededStore.loadLeagueTable()!!.recordResult(seedFixture, 3, 1)
    val seedWinner = seedTable.standingFor(seedFixture.homeClubId)
    check(seedWinner.played == 1)
    check(seedWinner.points == 3)
    check(seedWinner.goalsFor == 3)
    val seedState = seededStore.loadSeasonState()!!.completeFixture(seedFixture)
        .advanceMatchday()
    seededStore.saveLeagueTable(seedTable)
    seededStore.saveSeasonState(seedState)
    seededStore.archiveFixtureResult(FixtureResult(seedFixture.id, 3, 1))
    check(seededStore.loadFixtureResults().size == 1)
    check(seededStore.loadSeasonState()?.currentMatchday == 2)

    val transferPlayerId = "north-united-player-11"
    val transfer = TransferRecord(
        id = "transfer-1",
        seasonId = "season-2026-27",
        playerId = transferPlayerId,
        fromClubId = "north-united",
        toClubId = "capital-city",
        fee = 4_500_000
    )
    seededStore.transferPlayer(transfer)
    check(seededStore.loadClub("north-united")?.playerIds?.contains(transferPlayerId) == false)
    check(seededStore.loadClub("capital-city")?.playerIds?.contains(transferPlayerId) == true)
    check(seededStore.loadContract(transferPlayerId)?.clubId == "capital-city")
    check(seededStore.loadTransferLedger() == listOf(transfer))

    val trainingPlayer = requireNotNull(seededStore.loadPlayer("north-united-player-01"))
    val trainingPlan = requireNotNull(seededStore.loadTrainingPlan("north-united-balanced-plan"))
    val trainingOutcome = TrainingService.applySession(trainingPlayer, trainingPlan)
    check(trainingOutcome.player.skills.ballControl >= trainingPlayer.skills.ballControl)
    check(trainingOutcome.result.improvement >= 0)
    seededStore.savePlayer(trainingOutcome.player)
    seededStore.archiveTrainingResult(trainingOutcome.result)
    check(seededStore.loadTrainingPlans().size == 6)
    check(seededStore.loadTrainingResults().size == 1)

    check(seededStore.loadClubManagementStates().size == 6)
    val northFinances = seededStore.loadClubManagement("north-united")!!.finances
    val reducedFinances = northFinances.spendTransfer(1_000_000)
    check(reducedFinances.transferBudget == northFinances.transferBudget - 1_000_000)
    check(seededStore.loadCupBracket("national-cup")?.ties?.size == 1)
    val cupBracket = seededStore.loadCupBracket("national-cup")!!
    val cupWinner = cupBracket.completeTie("national-cup-final", "north-united")
    check(cupWinner.winner() == "north-united")
    check(seededStore.loadNationalTeam("national-team")?.playerIds?.size == 18)

    val ownerCareer = CareerService.startOwnership(CareerProfile(), listOf("club-1", "club-2"))
    check(ownerCareer.ownedClubIds.size == 2)
    check(seededStore.loadCareer().playerCareer?.status == PlayerCareerStatus.ACTIVE)
    check(seededStore.loadCareer().ownedClubIds.isEmpty())

    println("Engine smoke tests passed.")
}
