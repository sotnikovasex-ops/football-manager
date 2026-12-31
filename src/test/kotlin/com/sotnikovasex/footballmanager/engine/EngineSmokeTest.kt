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
import com.sotnikovasex.footballmanager.domain.TransferRecord
import com.sotnikovasex.footballmanager.domain.FixtureResult
import com.sotnikovasex.footballmanager.domain.TrainingService
import com.sotnikovasex.footballmanager.domain.CareerService
import com.sotnikovasex.footballmanager.app.SeasonMatchdayService
import com.sotnikovasex.footballmanager.storage.CompletedFixture
import com.sotnikovasex.footballmanager.domain.GlobalTournamentCatalog
import com.sotnikovasex.footballmanager.domain.TournamentEdition
import com.sotnikovasex.footballmanager.domain.TournamentEditionStatus
import com.sotnikovasex.footballmanager.domain.TournamentEntry
import com.sotnikovasex.footballmanager.domain.TournamentScope
import com.sotnikovasex.footballmanager.domain.Confederation
import com.sotnikovasex.footballmanager.domain.GlobalTournamentKind
import com.sotnikovasex.footballmanager.domain.WorldRegion
import com.sotnikovasex.footballmanager.domain.FootballAssociation
import com.sotnikovasex.footballmanager.domain.AssociationDivision
import com.sotnikovasex.footballmanager.domain.DivisionRules
import com.sotnikovasex.footballmanager.domain.FootballWorld
import com.sotnikovasex.footballmanager.domain.DivisionMembership
import com.sotnikovasex.footballmanager.domain.PromotionRelegationService
import com.sotnikovasex.footballmanager.domain.ClubStanding
import com.sotnikovasex.footballmanager.domain.LeagueTable
import com.sotnikovasex.footballmanager.domain.ClubSeasonPoints
import com.sotnikovasex.footballmanager.domain.RegionalRatingRules
import com.sotnikovasex.footballmanager.domain.RegionalRankingService
import com.sotnikovasex.footballmanager.domain.RoundRobinScheduler
import com.sotnikovasex.footballmanager.domain.QualificationPolicy
import com.sotnikovasex.footballmanager.domain.QualificationSelection
import com.sotnikovasex.footballmanager.domain.QualificationSourceSnapshot
import com.sotnikovasex.footballmanager.domain.QualificationService
import com.sotnikovasex.footballmanager.storage.WorldCatalogTsvLoader
import java.io.StringReader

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

private fun sampleWorldCatalogTest(store: InMemoryCareerStore) {
    val bundledWorld = WorldCatalogTsvLoader.loadBundled()
    check(bundledWorld.version == WorldCatalogTsvLoader.BUNDLED_VERSION)
    check(bundledWorld.associations.size == 150)
    check(bundledWorld.associations.map { it.countryCode }.distinct().size == 150)
    check(WorldRegion.entries.all { region -> bundledWorld.associations.any { it.region == region } })
    check(bundledWorld.associations.filter { it.region == WorldRegion.ASIA_OCEANIA }
        .map { it.confederation }.toSet() == setOf(Confederation.AFC, Confederation.OFC))
    check(bundledWorld.divisions.size > bundledWorld.associations.size)
    check(bundledWorld.divisions.all { it.rules.clubLimit >= 2 })

    val oddClubSchedule = RoundRobinScheduler.generate(
        "odd-season",
        "odd-league",
        (1..5).map { "odd-club-$it" },
        homeAndAway = true
    )
    check(oddClubSchedule.fixtures.size == 20)
    check(oddClubSchedule.fixtures.map { it.matchday }.distinct().size == 10)
    check(oddClubSchedule.fixtures.groupBy { it.matchday }.values.all { matchday ->
        matchday.flatMap { listOf(it.homeClubId, it.awayClubId) }.distinct().size ==
            matchday.size * 2
    })
    val homeAwayPairs = oddClubSchedule.fixtures.groupBy {
        setOf(it.homeClubId, it.awayClubId)
    }
    check(homeAwayPairs.size == 10)
    check(homeAwayPairs.values.all { pair ->
        pair.size == 2 &&
            pair[0].homeClubId == pair[1].awayClubId &&
            pair[0].awayClubId == pair[1].homeClubId
    })
    check(runCatching {
        RoundRobinScheduler.generate("duplicate-season", "league", listOf("a", "a"), false)
    }.isFailure)

    fun countryCode(index: Int): String = buildString(3) {
        append(('A'.code + index / (26 * 26)).toChar())
        append(('A'.code + index / 26 % 26).toChar())
        append(('A'.code + index % 26).toChar())
    }

    val associations = (0 until FootballWorld.TARGET_ASSOCIATION_COUNT).map { index ->
        val code = countryCode(index)
        val region = WorldRegion.entries[index % WorldRegion.entries.size]
        val confederation = when (region) {
            WorldRegion.EUROPE -> Confederation.UEFA
            WorldRegion.SOUTH_AMERICA -> Confederation.CONMEBOL
            WorldRegion.NORTH_AMERICA -> Confederation.CONCACAF
            WorldRegion.AFRICA -> Confederation.CAF
            WorldRegion.ASIA_OCEANIA ->
                if (index % 2 == 0) Confederation.AFC else Confederation.OFC
        }
        FootballAssociation(
            id = code.lowercase(),
            countryCode = code,
            name = "Fixture Association ${index + 1}",
            region = region,
            confederation = confederation
        )
    }

    val divisions = mutableListOf<AssociationDivision>()
    associations.forEachIndexed { index, association ->
        val topDivisionId = "${association.id}-division-1"
        val hasSecondTier = index == 0
        divisions += AssociationDivision(
            id = topDivisionId,
            associationId = association.id,
            tier = 1,
            name = "Division 1",
            rules = DivisionRules(
                clubLimit = 4,
                homeAndAway = true,
                relegationPlaces = if (hasSecondTier) 1 else 0
            ),
            relegationTargetDivisionId = if (hasSecondTier) "${association.id}-division-2" else null
        )
        if (hasSecondTier) {
            divisions += AssociationDivision(
                id = "${association.id}-division-2",
                associationId = association.id,
                tier = 2,
                name = "Division 2",
                rules = DivisionRules(clubLimit = 4, homeAndAway = true, promotionPlaces = 1),
                promotionTargetDivisionId = topDivisionId
            )
        }
    }
    val world = FootballWorld("test-world-v1", associations, divisions)
    check(world.associations.size == 150)
    check(WorldRegion.entries.all { region -> world.associations.any { it.region == region } })
    check(world.divisionsForAssociation(associations.first().id).size == 2)
    val topDivision = world.divisionsForAssociation(associations.first().id).first()
    val configuredClubIds = (0 until 4).map { "configured-club-$it" }
    val configuredSchedule = topDivision.createSchedule("configured-season", configuredClubIds)
    check(configuredSchedule.fixtures.size == 12)
    check(topDivision.createTable("configured-season", configuredClubIds).pointsForWin == 3)
    check(runCatching {
        topDivision.createSchedule("oversized-season", configuredClubIds + "extra-club")
    }.isFailure)
    check(runCatching {
        FootballWorld("invalid-world", associations.dropLast(1), divisions)
    }.isFailure)
    store.saveFootballWorld(world)
    check(store.loadFootballWorld() == world)
    check(runCatching {
        val changedAssociations = world.associations.toMutableList()
        changedAssociations[0] = changedAssociations[0].copy(name = "Changed association name")
        store.saveFootballWorld(world.copy(associations = changedAssociations))
    }.isFailure)
    store.saveFootballWorld(world.copy(version = "test-world-v2"))
    check(store.loadFootballWorld()?.version == "test-world-v2")
    check(store.loadFootballWorld("test-world-v1") == world)

    val seedTsv = buildString {
        appendLine("country_code\tname\tregion\taffiliation\tdivision_count\tclubs_per_division")
        associations.forEachIndexed { index, association ->
            appendLine(
                listOf(
                    association.countryCode,
                    association.name,
                    association.region.name,
                    association.confederation?.name ?: "-",
                    if (index == 0) "2" else "1",
                    "4"
                ).joinToString("\t")
            )
        }
    }
    val importedWorld = WorldCatalogTsvLoader.load(StringReader(seedTsv), "imported-v1")
    check(importedWorld.associations == associations)
    check(importedWorld.divisions.size == associations.size + 1)
    check(importedWorld.divisionsForAssociation(associations.first().id)
        .map { it.tier } == listOf(1, 2))
    check(runCatching {
        WorldCatalogTsvLoader.load(
            StringReader(seedTsv.replaceFirst("${associations.first().countryCode}\t", "bad-code\t")),
            "invalid-v1"
        )
    }.isFailure)
    check(runCatching {
        WorldCatalogTsvLoader.load(StringReader(seedTsv.substringBefore('\n')), "empty-v1")
    }.isFailure)

    val customPointsTable = LeagueTable.create(
        "custom-points-season",
        listOf("custom-home", "custom-away"),
        pointsForWin = 5,
        pointsForDraw = 2,
        pointsForLoss = 0
    ).recordResult(
        Fixture("custom-match", "custom-league", 1, "custom-home", "custom-away"),
        homeGoals = 2,
        awayGoals = 0
    )
    check(customPointsTable.pointsFor(customPointsTable.standingFor("custom-home")) == 5)
    check(customPointsTable.rankedStandings().first().clubId == "custom-home")

    val memberships = mutableListOf<DivisionMembership>()
    val tables = linkedMapOf<String, LeagueTable>()
    divisions.forEach { division ->
        val clubCount = if (division.associationId == associations.first().id) 4 else 2
        val clubs = (0 until clubCount).map { index ->
            "${division.id}-club-$index"
        }
        memberships += clubs.map {
            DivisionMembership("test-season", division.id, it)
        }
        val standings = when {
            division.associationId == associations.first().id && division.tier == 1 ->
                listOf(
                    ClubStanding(clubs[0], played = 3, won = 3),
                    ClubStanding(clubs[1], played = 3, won = 2, drawn = 1),
                    ClubStanding(clubs[2], played = 3, won = 1, drawn = 1, lost = 1),
                    ClubStanding(clubs[3], played = 3, lost = 3)
                )
            division.associationId == associations.first().id && division.tier == 2 ->
                listOf(
                    ClubStanding(clubs[0], played = 3, won = 3),
                    ClubStanding(clubs[1], played = 3, won = 2, drawn = 1),
                    ClubStanding(clubs[2], played = 3, won = 1, drawn = 1, lost = 1),
                    ClubStanding(clubs[3], played = 3, lost = 3)
                )
            else -> clubs.map { ClubStanding(it) }
        }
        tables[division.id] = LeagueTable("test-season", standings)
    }
    val movement = PromotionRelegationService.resolve(
        world,
        "test-season",
        "next-season",
        memberships,
        tables
    )
    check(movement.movements.size == 2)
    check(movement.movements.count { it.toDivisionId == "${associations.first().id}-division-1" } == 1)
    check(movement.movements.count { it.toDivisionId == "${associations.first().id}-division-2" } == 1)
    check(movement.memberships.size == memberships.size)
    check(movement.memberships.all { it.seasonId == "next-season" })

    val asiaAssociations = associations.filter { it.region == WorldRegion.ASIA_OCEANIA }
    val points = (2025..2029).flatMap { seasonYear ->
        listOf(
            ClubSeasonPoints(
                "asia-club-a",
                asiaAssociations[0].id,
                WorldRegion.ASIA_OCEANIA,
                seasonYear,
                100
            ),
            ClubSeasonPoints(
                "asia-club-o",
                asiaAssociations[1].id,
                WorldRegion.ASIA_OCEANIA,
                seasonYear,
                70
            )
        )
    }
    val rating = RegionalRankingService.calculate(
        WorldRegion.ASIA_OCEANIA,
        2030,
        RegionalRatingRules("regional-coefficient-v1"),
        points
    )
    check(rating.associations.first().associationId == asiaAssociations.first().id)
    check(rating.clubs.first().clubId == "asia-club-a")
    store.saveRegionalRatingSnapshot(rating)
    check(
        store.loadRegionalRatingSnapshot(
            WorldRegion.ASIA_OCEANIA,
            2030,
            "regional-coefficient-v1"
        ) == rating
    )
    check(runCatching {
        store.saveRegionalRatingSnapshot(rating.copy(associations = rating.associations.reversed()))
    }.isFailure)
}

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
    store.saveClub(Club("club-2", "Second Club"))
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
    check(seededStore.loadFootballWorld()?.associations?.size == 150)
    check(seededStore.loadNationalTeams().count { it.associationId != null } == 150)
    sampleWorldCatalogTest(InMemoryCareerStore())
    check(seededStore.loadClubs().size == 6)
    check(seededStore.loadPlayers().size == 66)
    check(seededStore.loadCompetitions().size == 2)
    check(seededStore.loadInternationalTournaments().size ==
        GlobalTournamentCatalog.definitions.size)
    check(seededStore.loadQualificationRoutes().size ==
        GlobalTournamentCatalog.qualificationRoutes.size)
    check(seededStore.loadInternationalTournaments().map { it.worldRegion }
        .filterNotNull().distinct().size == 5)
    check(Confederation.entries.size == 6)
    check(Confederation.entries.map { it.worldRegion }.distinct().size == 5)
    check(com.sotnikovasex.footballmanager.domain.WorldRegion.entries.size == 5)
    check(com.sotnikovasex.footballmanager.domain.WorldRegion.entries.all { region ->
        seededStore.loadInternationalTournaments().any {
            it.kind == GlobalTournamentKind.CONTINENTAL_CHAMPIONSHIP &&
                it.worldRegion == region
        } && seededStore.loadInternationalTournaments().any {
            it.kind == GlobalTournamentKind.QUALIFIERS &&
                it.worldRegion == region &&
                it.id.endsWith("world-cup-qualifiers")
        }
    })
    val asiaOceaniaCup = requireNotNull(
        seededStore.loadInternationalTournaments().firstOrNull { it.id == "asia-oceania-cup" }
    )
    check(asiaOceaniaCup.worldRegion ==
        com.sotnikovasex.footballmanager.domain.WorldRegion.ASIA_OCEANIA)
    check(asiaOceaniaCup.participatingConfederations == setOf(Confederation.AFC, Confederation.OFC))
    check(seededStore.loadInternationalTournaments().none {
        it.id == "ofc-nations-cup" || it.id == "ofc-champions-league"
    })
    val nationsLeague = requireNotNull(
        seededStore.loadInternationalTournaments().firstOrNull { it.id == "uefa-nations-league" }
    )
    check(nationsLeague.isEditionYear(2026))
    check(nationsLeague.isEditionYear(2028))
    check(nationsLeague.isEditionYear(2024))
    check(!nationsLeague.isEditionYear(2027))
    check(seededStore.loadQualificationRoutes().any {
        it.sourceTournamentId == "uefa-nations-league" &&
            it.targetTournamentId == "uefa-euro-playoffs"
    })
    check(seededStore.loadQualificationRoutes().any {
        it.sourceTournamentId == "uefa-nations-league" &&
            it.targetTournamentId == "uefa-world-cup-playoffs"
    })
    val clubWorldCup = requireNotNull(
        seededStore.loadInternationalTournaments().firstOrNull { it.id == "fifa-club-world-cup" }
    )
    check(clubWorldCup.isEditionYear(2025))
    check(clubWorldCup.isEditionYear(2029))
    check(!clubWorldCup.isEditionYear(2028))
    val intercontinentalCup = requireNotNull(
        seededStore.loadInternationalTournaments()
            .firstOrNull { it.id == "fifa-intercontinental-cup" }
    )
    check(intercontinentalCup.isEditionYear(2026))
    check(intercontinentalCup.isEditionYear(2027))
    val euroDefinition = requireNotNull(
        seededStore.loadInternationalTournaments().firstOrNull { it.id == "uefa-euro" }
    )
    val euroEdition = TournamentEdition(
        id = "uefa-euro-2028",
        tournamentId = euroDefinition.id,
        eventYear = 2028,
        status = TournamentEditionStatus.PLANNED,
        rulesVersion = euroDefinition.rulesVersion,
        entries = listOf(
            TournamentEntry("country-example", TournamentScope.NATIONAL_TEAMS)
        )
    )
    seededStore.saveTournamentEdition(euroEdition)
    check(seededStore.loadTournamentEdition(euroEdition.id) == euroEdition)
    check(runCatching {
        seededStore.saveTournamentEdition(euroEdition.copy(eventYear = 2029))
    }.isFailure)
    val nationsLeagueRoute = requireNotNull(
        seededStore.loadQualificationRoutes().firstOrNull {
            it.id == "uefa-nations-league-to-euro-playoffs"
        }
    )
    val euroPlayoffDefinition = requireNotNull(
        seededStore.loadInternationalTournaments().firstOrNull {
            it.id == nationsLeagueRoute.targetTournamentId
        }
    )
    val euroPlayoffEdition = TournamentEdition(
        id = "uefa-euro-playoffs-2028",
        tournamentId = euroPlayoffDefinition.id,
        eventYear = 2028,
        status = TournamentEditionStatus.PLANNED,
        rulesVersion = euroPlayoffDefinition.rulesVersion
    )
    val nationsLeagueResults = QualificationSourceSnapshot(
        tournamentId = "uefa-nations-league",
        eventYear = 2026,
        completed = true,
        rankedParticipantIds = listOf("country-a", "country-b", "country-c", "country-d"),
        scope = TournamentScope.NATIONAL_TEAMS
    )
    val nationsLeaguePolicy = QualificationPolicy(
        ruleId = nationsLeagueRoute.ruleId,
        version = "uefa-nations-league-playoff-v1",
        selection = QualificationSelection.BEST_UNQUALIFIED,
        slots = 2
    )
    val qualifiedByNationsLeague = QualificationService.apply(
        route = nationsLeagueRoute,
        policy = nationsLeaguePolicy,
        source = nationsLeagueResults,
        target = euroPlayoffEdition,
        alreadyQualifiedParticipantIds = setOf("country-a", "country-c")
    )
    check(qualifiedByNationsLeague.targetEdition.entries.map { it.participantId } ==
        listOf("country-b", "country-d"))
    check(qualifiedByNationsLeague.snapshot.entries.all {
        it.qualificationRouteId == nationsLeagueRoute.id
    })
    seededStore.saveTournamentEdition(qualifiedByNationsLeague.targetEdition)
    seededStore.saveQualificationSnapshot(qualifiedByNationsLeague.snapshot)
    check(
        seededStore.loadQualificationSnapshot(
            nationsLeagueRoute.id,
            2028,
            nationsLeaguePolicy.version
        ) == qualifiedByNationsLeague.snapshot
    )
    val repeatedQualification = QualificationService.apply(
        route = nationsLeagueRoute,
        policy = nationsLeaguePolicy,
        source = nationsLeagueResults,
        target = qualifiedByNationsLeague.targetEdition,
        alreadyQualifiedParticipantIds = setOf("country-a", "country-c")
    )
    check(repeatedQualification.snapshot == qualifiedByNationsLeague.snapshot)
    check(runCatching {
        QualificationService.apply(
            route = nationsLeagueRoute,
            policy = nationsLeaguePolicy,
            source = nationsLeagueResults.copy(completed = false),
            target = euroPlayoffEdition
        )
    }.isFailure)
    check(seededStore.loadSeasonCalendar()?.fixtures?.size == 15)
    check(seededStore.loadLeagueTable()?.standings?.size == 6)
    check(seededStore.loadSeasonState()?.status == SeasonStatus.ACTIVE)
    val seedCalendar = seededStore.loadSeasonCalendar()!!
    check(seedCalendar.fixtures.map { it.matchday }.distinct().size == 5)
    check(seedCalendar.fixtures.groupBy { it.matchday }.values.all { fixtures ->
        fixtures.size == 3 &&
            fixtures.flatMap { listOf(it.homeClubId, it.awayClubId) }.distinct().size == 6
    })
    val seedFixture = seedCalendar.fixtures.first()
    val seedTable = seededStore.loadLeagueTable()!!.recordResult(seedFixture, 3, 1)
    val seedWinner = seedTable.standingFor(seedFixture.homeClubId)
    check(seedWinner.played == 1)
    check(seedWinner.points == 3)
    check(seedWinner.goalsFor == 3)
    check(runCatching {
        seededStore.loadLeagueTable()!!.recordResult(
            Fixture("invalid", "national-league", 1, "unknown-club", seedFixture.awayClubId),
            1,
            0
        )
    }.isFailure)

    val repeatedStore = InitialGameData.createStore()
    val matchdayService = SeasonMatchdayService()
    val firstMatchday = matchdayService.playCurrentMatchday(seededStore, seed = 919L)
    val repeatedMatchday = matchdayService.playCurrentMatchday(repeatedStore, seed = 919L)
    check(firstMatchday == repeatedMatchday)
    val committedTable = seededStore.loadLeagueTable()
    val committedState = seededStore.loadSeasonState()
    check(runCatching {
        seededStore.commitMatchday(
            committedTable!!,
            committedState!!,
            firstMatchday.map {
                CompletedFixture(
                    it.fixtureId,
                    FixtureResult(it.fixtureId, it.match.score.home, it.match.score.away),
                    it.match
                )
            }
        )
    }.isFailure)
    check(seededStore.loadLeagueTable() == committedTable)
    check(seededStore.loadSeasonState() == committedState)
    check(seededStore.loadMatchArchive().size == firstMatchday.size)

    val transferPlayerId = "north-united-player-11"
    val transfer = TransferRecord(
        id = "transfer-1",
        seasonId = "season-2026-27",
        playerId = transferPlayerId,
        fromClubId = "north-united",
        toClubId = "capital-city",
        fee = 4_500_000
    )
    val buyerBalanceBefore = seededStore.loadClubManagement("capital-city")!!.finances.balance
    val sellerBalanceBefore = seededStore.loadClubManagement("north-united")!!.finances.balance
    seededStore.transferPlayer(transfer)
    check(seededStore.loadClub("north-united")?.playerIds?.contains(transferPlayerId) == false)
    check(seededStore.loadClub("capital-city")?.playerIds?.contains(transferPlayerId) == true)
    check(seededStore.loadContract(transferPlayerId)?.clubId == "capital-city")
    check(seededStore.loadTransferLedger() == listOf(transfer))
    check(seededStore.loadClubManagement("capital-city")!!.finances.balance ==
        buyerBalanceBefore - transfer.fee)
    check(seededStore.loadClubManagement("north-united")!!.finances.balance ==
        sellerBalanceBefore + transfer.fee)
    repeatedStore.transferPlayer(transfer)
    val failedTransferBalance = seededStore.loadClubManagement("capital-city")!!.finances.balance
    check(runCatching {
        seededStore.transferPlayer(
            transfer.copy(id = "transfer-too-expensive", playerId = "north-united-player-10", fee = 100_000_000)
        )
    }.isFailure)
    check(seededStore.loadClubManagement("capital-city")!!.finances.balance == failedTransferBalance)
    check(seededStore.loadTransferLedger().size == 1)

    while (seededStore.loadSeasonState()?.status == SeasonStatus.ACTIVE) {
        matchdayService.playCurrentMatchday(
            seededStore,
            seed = 919L + seededStore.loadSeasonState()!!.currentMatchday
        )
    }
    while (repeatedStore.loadSeasonState()?.status == SeasonStatus.ACTIVE) {
        matchdayService.playCurrentMatchday(
            repeatedStore,
            seed = 919L + repeatedStore.loadSeasonState()!!.currentMatchday
        )
    }
    check(seededStore.loadSeasonState()?.status == SeasonStatus.FINISHED)
    check(seededStore.loadSeasonState() == repeatedStore.loadSeasonState())
    check(seededStore.loadFixtureResults().size == 15)
    check(seededStore.loadFixtureResults() == repeatedStore.loadFixtureResults())
    check(seededStore.loadMatchArchive().size == 15)
    check(seededStore.loadMatchArchive() == repeatedStore.loadMatchArchive())
    check(seededStore.loadLeagueTable() == repeatedStore.loadLeagueTable())
    check(seededStore.loadLeagueTable()?.standings?.all { it.played == 5 } == true)
    check(runCatching {
        seededStore.transferPlayer(
            transfer.copy(id = "transfer-after-window", playerId = "north-united-player-10", fee = 1)
        )
    }.isFailure)
    check(seededStore.loadTransferLedger().size == 1)

    val trainingPlayer = requireNotNull(seededStore.loadPlayer("north-united-player-01"))
    val trainingPlan = requireNotNull(seededStore.loadTrainingPlan("north-united-balanced-plan"))
    val trainingOutcome = TrainingService.applySession(trainingPlayer, trainingPlan)
    check(trainingOutcome.player.skills.ballControl >= trainingPlayer.skills.ballControl)
    check(trainingOutcome.result.improvement >= 0)
    check(trainingOutcome.result.fitnessAfter < trainingOutcome.result.fitnessBefore)
    check(TrainingService.recover(trainingOutcome.player, restDays = 2).condition.fitness >
        trainingOutcome.player.condition.fitness)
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
    check(runCatching {
        cupBracket.completeTie("national-cup-final", "north-united")
    }.isFailure)
    val completedFinal = cupBracket.ties.single().recordLeg(2, 0)
    check(cupBracket.copy(ties = listOf(completedFinal)).winner() == "north-united")
    val drawnFinal = cupBracket.ties.single().recordLeg(1, 1)
    check(drawnFinal.complete("north-united").winnerClubId == "north-united")
    val twoLeggedTie = com.sotnikovasex.footballmanager.domain.CupTie(
        id = "cup-semi",
        stage = com.sotnikovasex.footballmanager.domain.CupStage.SEMI_FINAL,
        firstClubId = "north-united",
        secondClubId = "capital-city"
    ).recordLeg(1, 0).recordLeg(1, 0, secondLeg = true)
    check(twoLeggedTie.winnerClubId == null)
    check(twoLeggedTie.complete("capital-city").winnerClubId == "capital-city")
    check(seededStore.loadNationalTeam("national-team")?.playerIds?.size == 18)
    seededStore.callUpPlayer("national-team", transferPlayerId)
    check(seededStore.loadNationalTeam("national-team")?.playerIds?.contains(transferPlayerId) == true)
    check(runCatching {
        seededStore.callUpPlayer("national-team", "missing-player")
    }.isFailure)

    val ownerCareer = CareerService.startOwnership(CareerProfile(), listOf("club-1", "club-2"))
    check(ownerCareer.ownedClubIds.size == 2)
    check(seededStore.loadCareer().playerCareer?.status == PlayerCareerStatus.ACTIVE)
    check(seededStore.loadCareer().ownedClubIds.isEmpty())

    println("Engine smoke tests passed.")
}
