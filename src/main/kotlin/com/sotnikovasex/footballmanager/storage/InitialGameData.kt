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
import com.sotnikovasex.footballmanager.domain.ClubFinances
import com.sotnikovasex.footballmanager.domain.ClubFacility
import com.sotnikovasex.footballmanager.domain.ClubManagementState
import com.sotnikovasex.footballmanager.domain.FacilityType
import com.sotnikovasex.footballmanager.domain.StaffMember
import com.sotnikovasex.footballmanager.domain.StaffRole
import com.sotnikovasex.footballmanager.domain.CupTie
import com.sotnikovasex.footballmanager.domain.CupStage
import com.sotnikovasex.footballmanager.domain.CupBracket
import com.sotnikovasex.footballmanager.domain.NationalTeam
import com.sotnikovasex.footballmanager.domain.TransferWindow
import com.sotnikovasex.footballmanager.domain.GlobalTournamentCatalog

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
        GlobalTournamentCatalog.validate()
        store.saveInternationalTournamentCatalog(
            GlobalTournamentCatalog.definitions,
            GlobalTournamentCatalog.qualificationRoutes
        )
        val clubs = clubSeeds.map { seed -> createClub(seed) }

        clubs.forEach(store::saveClub)
        clubs.forEach { club ->
            store.saveClubManagement(
                ClubManagementState(
                    clubId = club.id,
                    finances = ClubFinances(
                        balance = 50_000_000,
                        transferBudget = 20_000_000,
                        wageBudget = 500_000
                    ),
                    staff = setOf(
                        StaffMember(
                            id = "${club.id}-head-coach",
                            name = "${club.name} Head Coach",
                            role = StaffRole.HEAD_COACH,
                            rating = clubSeeds.first { it.id == club.id }.baseSkill - 5
                        )
                    ),
                    facilities = mapOf(
                        FacilityType.TRAINING_GROUND to ClubFacility(FacilityType.TRAINING_GROUND, 2),
                        FacilityType.YOUTH_ACADEMY to ClubFacility(FacilityType.YOUTH_ACADEMY, 1),
                        FacilityType.MEDICAL_CENTER to ClubFacility(FacilityType.MEDICAL_CENTER, 2),
                        FacilityType.STADIUM to ClubFacility(FacilityType.STADIUM, 3)
                    )
                )
            )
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
        store.saveCompetition(
            Competition(
                id = "national-cup",
                name = "National Cup",
                type = CompetitionType.CUP,
                clubIds = clubs.map { it.id }.toSet()
            )
        )
        store.saveCupBracket(
            CupBracket(
                competitionId = "national-cup",
                seasonId = "season-2026-27",
                ties = listOf(
                    CupTie(
                        id = "national-cup-final",
                        stage = CupStage.FINAL,
                        firstClubId = clubs[0].id,
                        secondClubId = clubs[1].id
                    )
                )
            )
        )
        val nationalTeam = NationalTeam(
            id = "national-team",
            name = "National Team"
        )
        val calledUpTeam = clubs
            .flatMap { it.playerIds.take(3) }
            .fold(nationalTeam) { team, playerId -> team.callUp(playerId) }
        store.saveNationalTeam(calledUpTeam)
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
        store.saveTransferWindow(
            TransferWindow(
                seasonId = "season-2026-27",
                firstMatchday = 1,
                lastMatchday = 2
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
        var rotation = clubs.indices.toList()

        for (matchday in 1 until clubs.size) {
            for (pair in 0 until clubs.size / 2) {
                val first = rotation[pair]
                val second = rotation[clubs.lastIndex - pair]
                val home = if ((matchday + pair) % 2 == 0) first else second
                val away = if (home == first) second else first
                fixtures += Fixture(
                    id = "${competition.id}-m${fixtures.size + 1}",
                    competitionId = competition.id,
                    matchday = matchday,
                    homeClubId = clubs[home].id,
                    awayClubId = clubs[away].id
                )
            }
            rotation = listOf(rotation.first(), rotation.last()) +
                rotation.subList(1, rotation.lastIndex)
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
