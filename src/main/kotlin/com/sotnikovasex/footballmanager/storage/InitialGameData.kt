package com.sotnikovasex.footballmanager.storage

import com.sotnikovasex.footballmanager.domain.CareerProfile
import com.sotnikovasex.footballmanager.domain.Club
import com.sotnikovasex.footballmanager.domain.Competition
import com.sotnikovasex.footballmanager.domain.CompetitionType
import com.sotnikovasex.footballmanager.domain.Fixture
import com.sotnikovasex.footballmanager.domain.Player
import com.sotnikovasex.footballmanager.domain.PlayerCareer
import com.sotnikovasex.footballmanager.domain.PlayerSkills
import com.sotnikovasex.footballmanager.domain.Position
import com.sotnikovasex.footballmanager.domain.SeasonCalendar
import com.sotnikovasex.footballmanager.domain.LeagueTable
import com.sotnikovasex.footballmanager.domain.SeasonState
import com.sotnikovasex.footballmanager.domain.SeasonStatus
import com.sotnikovasex.footballmanager.domain.Contract
import com.sotnikovasex.footballmanager.domain.TrainingFocus
import com.sotnikovasex.footballmanager.domain.TrainingPlan

object InitialGameData {
    private val clubSeeds = listOf(
        ClubSeed("north-united", "North United", 74),
        ClubSeed("capital-city", "Capital City", 72),
        ClubSeed("riverside-fc", "Riverside FC", 70),
        ClubSeed("harbor-athletic", "Harbor Athletic", 68),
        ClubSeed("metro-wanderers", "Metro Wanderers", 66),
        ClubSeed("green-valley", "Green Valley", 64)
    )

    fun createStore(): InMemoryCareerStore {
        val store = InMemoryCareerStore()
        val clubs = clubSeeds.map { seed -> createClub(seed) }

        clubs.forEach(store::saveClub)
        clubs.forEach { club ->
            store.saveTrainingPlan(
                TrainingPlan(
                    id = "${club.id}-balanced-plan",
                    clubId = club.id,
                    focus = TrainingFocus.TECHNICAL,
                    intensityPercent = 70
                )
            )
            club.playerIds.forEach { playerId ->
                store.savePlayer(createPlayer(playerId, club.id))
                store.saveContract(
                    Contract(
                        playerId = playerId,
                        clubId = club.id,
                        expiresSeasonId = "season-2028-29",
                        weeklyWage = 25_000
                    )
                )
            }
        }

        val competition = Competition(
            id = "national-league",
            name = "National League",
            type = CompetitionType.LEAGUE,
            clubIds = clubs.map { it.id }.toSet()
        )
        store.saveCompetition(competition)
        val calendar = createSeasonCalendar(clubs, competition)
        store.saveSeasonCalendar(calendar)
        store.saveLeagueTable(
            LeagueTable.create("season-2026-27", clubs.map { it.id })
        )
        store.saveSeasonState(
            SeasonState(
                seasonId = "season-2026-27",
                status = SeasonStatus.ACTIVE
            )
        )

        val startingPlayerId = "north-united-player-01"
        store.saveCareer(
            CareerProfile(playerCareer = PlayerCareer(startingPlayerId))
        )
        return store
    }

    private fun createClub(seed: ClubSeed): Club {
        val playerIds = (1..11).map { number ->
            "${seed.id}-player-${number.toString().padStart(2, '0')}"
        }.toSet()
        return Club(seed.id, seed.name, playerIds)
    }

    private fun createPlayer(playerId: String, clubId: String): Player {
        val number = playerId.substringAfterLast("-").toInt()
        val position = rosterPositions[number - 1]
        val skill = clubSeeds.first { it.id == clubId }.baseSkill +
            ((number * 3) % 7) - 3
        val balancedSkill = skill.coerceIn(55, 90)
        val isKeeper = position == Position.GK

        return Player(
            id = playerId,
            name = "${clubId.split("-").first().replaceFirstChar { it.uppercaseChar() }} ${playerNames[number - 1]}",
            position = position,
            skills = PlayerSkills(
                acceleration = balancedSkill,
                sprintSpeed = balancedSkill,
                positioning = if (isKeeper) balancedSkill - 8 else balancedSkill,
                finishing = if (isKeeper) balancedSkill - 15 else balancedSkill,
                shotPower = balancedSkill,
                longShots = balancedSkill,
                volleys = balancedSkill,
                penalties = balancedSkill,
                vision = balancedSkill,
                crossing = balancedSkill,
                freeKickAccuracy = balancedSkill,
                shortPassing = balancedSkill,
                longPassing = balancedSkill,
                curve = balancedSkill,
                agility = balancedSkill,
                balance = balancedSkill,
                reactions = balancedSkill,
                ballControl = balancedSkill,
                dribbling = balancedSkill,
                interceptions = if (isKeeper) balancedSkill - 12 else balancedSkill,
                headingAccuracy = balancedSkill,
                marking = if (isKeeper) balancedSkill - 15 else balancedSkill,
                standingTackle = if (isKeeper) balancedSkill - 15 else balancedSkill,
                slidingTackle = if (isKeeper) balancedSkill - 15 else balancedSkill,
                jumping = balancedSkill,
                stamina = balancedSkill,
                strength = balancedSkill,
                aggression = balancedSkill,
                gkDiving = if (isKeeper) balancedSkill else balancedSkill - 20,
                gkHandling = if (isKeeper) balancedSkill else balancedSkill - 20,
                gkKicking = if (isKeeper) balancedSkill else balancedSkill - 20,
                gkPositioning = if (isKeeper) balancedSkill else balancedSkill - 20,
                gkReflexes = if (isKeeper) balancedSkill else balancedSkill - 20
            )
        )
    }

    private fun createSeasonCalendar(
        clubs: List<Club>,
        competition: Competition
    ): SeasonCalendar {
        val fixtures = mutableListOf<Fixture>()
        var matchday = 1

        for (index in clubs.indices) {
            for (opponentIndex in index + 1 until clubs.size) {
                fixtures += Fixture(
                    id = "${competition.id}-m${fixtures.size + 1}",
                    competitionId = competition.id,
                    matchday = matchday,
                    homeClubId = clubs[index].id,
                    awayClubId = clubs[opponentIndex].id
                )
                matchday = if (fixtures.size % 3 == 0) matchday + 1 else matchday
            }
        }

        return SeasonCalendar("season-2026-27", fixtures)
    }

    private data class ClubSeed(
        val id: String,
        val name: String,
        val baseSkill: Int
    )

    private val playerNames = listOf(
        "Dover", "Morgan", "Reed", "Stone", "Lane", "Parker",
        "Blake", "Rowe", "Hayes", "Ellis", "Fox"
    )

    private val rosterPositions = listOf(
        Position.GK,
        Position.CB,
        Position.CB,
        Position.LB,
        Position.RB,
        Position.CDM,
        Position.CM,
        Position.CAM,
        Position.LW,
        Position.RW,
        Position.ST
    )
}
