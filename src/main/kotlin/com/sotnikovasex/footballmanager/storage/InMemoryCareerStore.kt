package com.sotnikovasex.footballmanager.storage

import com.sotnikovasex.footballmanager.domain.CareerProfile
import com.sotnikovasex.footballmanager.domain.Club
import com.sotnikovasex.footballmanager.domain.Competition
import com.sotnikovasex.footballmanager.domain.Player
import com.sotnikovasex.footballmanager.domain.SeasonCalendar
import com.sotnikovasex.footballmanager.domain.SeasonState
import com.sotnikovasex.footballmanager.domain.LeagueTable
import com.sotnikovasex.footballmanager.domain.FixtureResult
import com.sotnikovasex.footballmanager.domain.TransferRecord
import com.sotnikovasex.footballmanager.domain.Contract
import com.sotnikovasex.footballmanager.domain.TrainingPlan
import com.sotnikovasex.footballmanager.domain.TrainingResult
import com.sotnikovasex.footballmanager.domain.ClubManagementState
import com.sotnikovasex.footballmanager.domain.CupBracket
import com.sotnikovasex.footballmanager.domain.NationalTeam
import com.sotnikovasex.footballmanager.domain.TransferWindow
import com.sotnikovasex.footballmanager.domain.CompetitionType
import com.sotnikovasex.footballmanager.domain.InternationalTournamentDefinition
import com.sotnikovasex.footballmanager.domain.QualificationRoute
import com.sotnikovasex.footballmanager.domain.TournamentEdition
import com.sotnikovasex.footballmanager.domain.FootballWorld
import com.sotnikovasex.footballmanager.domain.RegionalRatingSnapshot
import com.sotnikovasex.footballmanager.domain.WorldRegion
import com.sotnikovasex.footballmanager.domain.QualificationSnapshot
import com.sotnikovasex.footballmanager.engine.MatchResult

class InMemoryCareerStore : SeasonStore, WorldCatalogStore {
    private var careerProfile: CareerProfile = CareerProfile()
    private val players = linkedMapOf<String, Player>()
    private val clubs = linkedMapOf<String, Club>()
    private val competitions = linkedMapOf<String, Competition>()
    private var seasonCalendar: SeasonCalendar? = null
    private var seasonState: SeasonState? = null
    private var leagueTable: LeagueTable? = null
    private val matchArchive = mutableListOf<MatchResult>()
    private val fixtureResults = linkedMapOf<String, FixtureResult>()
    private val transferLedger = mutableListOf<TransferRecord>()
    private val transferWindows = linkedMapOf<String, TransferWindow>()
    private val contracts = linkedMapOf<String, Contract>()
    private val trainingPlans = linkedMapOf<String, TrainingPlan>()
    private val trainingResults = mutableListOf<TrainingResult>()
    private val clubManagement = linkedMapOf<String, ClubManagementState>()
    private val cupBrackets = linkedMapOf<String, CupBracket>()
    private val nationalTeams = linkedMapOf<String, NationalTeam>()
    private val internationalTournaments = linkedMapOf<String, InternationalTournamentDefinition>()
    private val qualificationRoutes = linkedMapOf<String, QualificationRoute>()
    private val tournamentEditions = linkedMapOf<String, TournamentEdition>()
    private val qualificationSnapshots = linkedMapOf<String, QualificationSnapshot>()
    private val footballWorlds = linkedMapOf<String, FootballWorld>()
    private var activeWorldVersion: String? = null
    private val regionalRatingSnapshots = linkedMapOf<String, RegionalRatingSnapshot>()

    fun saveCareer(profile: CareerProfile) {
        careerProfile = profile
    }

    fun loadCareer(): CareerProfile = careerProfile

    fun savePlayer(player: Player) {
        players[player.id] = player
    }

    override fun loadPlayer(playerId: String): Player? = players[playerId]

    fun loadPlayers(): List<Player> = players.values.toList()

    fun saveClub(club: Club) {
        require(clubs.values.none { existing ->
            existing.id != club.id && existing.playerIds.any(club.playerIds::contains)
        }) { "A player cannot belong to multiple clubs at the same time." }
        clubs[club.id] = club
    }

    override fun loadClub(clubId: String): Club? = clubs[clubId]

    fun loadClubs(): List<Club> = clubs.values.toList()

    fun saveCompetition(competition: Competition) {
        require(competition.clubIds.all(clubs::containsKey)) {
            "Every competition club must exist in the career."
        }
        competitions[competition.id] = competition
    }

    fun loadCompetition(competitionId: String): Competition? = competitions[competitionId]

    fun loadCompetitions(): List<Competition> = competitions.values.toList()

    fun saveSeasonCalendar(calendar: SeasonCalendar) {
        require(calendar.fixtures.all { fixture ->
            val competition = competitions[fixture.competitionId]
            competition != null &&
                fixture.homeClubId in competition.clubIds &&
                fixture.awayClubId in competition.clubIds &&
                fixture.homeClubId in clubs &&
                fixture.awayClubId in clubs
        }) { "Every fixture must reference registered competition clubs." }
        seasonCalendar = calendar
    }

    override fun loadSeasonCalendar(): SeasonCalendar? = seasonCalendar

    fun saveSeasonState(state: SeasonState) {
        require(seasonCalendar?.seasonId == state.seasonId) {
            "Season state must match the configured calendar."
        }
        seasonState = state
    }

    override fun loadSeasonState(): SeasonState? = seasonState

    fun saveLeagueTable(table: LeagueTable) {
        val calendar = requireNotNull(seasonCalendar) { "Season calendar is not initialized." }
        val competitionId = calendar.fixtures.firstOrNull()?.competitionId
        if (competitionId != null) {
            val competition = requireNotNull(competitions[competitionId])
            require(table.standings.map { it.clubId }.toSet() == competition.clubIds) {
                "League table clubs must match competition membership."
            }
        }
        require(table.seasonId == calendar.seasonId) {
            "League table must match the configured season."
        }
        leagueTable = table
    }

    override fun loadLeagueTable(): LeagueTable? = leagueTable

    fun archiveFixtureResult(result: FixtureResult) {
        require(result.fixtureId !in fixtureResults) { "Fixture result is already archived." }
        fixtureResults[result.fixtureId] = result
    }

    override fun loadFixtureResults(): List<FixtureResult> = fixtureResults.values.toList()

    override fun commitMatchday(
        table: LeagueTable,
        state: SeasonState,
        fixtures: List<CompletedFixture>
    ) {
        val calendar = requireNotNull(seasonCalendar) { "Season calendar is not initialized." }
        val currentState = requireNotNull(seasonState) { "Season state is not initialized." }
        require(currentState.status == com.sotnikovasex.footballmanager.domain.SeasonStatus.ACTIVE) {
            "Season is not active."
        }
        require(table.seasonId == currentState.seasonId && state.seasonId == currentState.seasonId) {
            "Matchday data belongs to another season."
        }
        require(fixtures.isNotEmpty()) { "At least one completed fixture is required." }
        require(fixtures.map { it.fixtureId }.distinct().size == fixtures.size) {
            "Completed fixtures must be unique."
        }

        val fixturesById = calendar.fixtures.associateBy { it.id }
        fixtures.forEach { completed ->
            require(completed.fixtureId !in fixtureResults) {
                "Fixture result is already archived."
            }
            val fixture = requireNotNull(fixturesById[completed.fixtureId]) {
                "Fixture does not belong to the active calendar."
            }
            require(fixture.matchday == currentState.currentMatchday) {
                "Fixture does not belong to the current matchday."
            }
            require(completed.fixtureId !in currentState.completedFixtureIds) {
                "Fixture is already completed."
            }
            require(completed.match.homeTeamId == fixture.homeClubId &&
                completed.match.awayTeamId == fixture.awayClubId
            ) {
                "Archived match teams do not match the fixture."
            }
        }
        require(state.completedFixtureIds.containsAll(fixtures.map { it.fixtureId })) {
            "Committed season state does not include completed fixtures."
        }

        var expectedState = currentState
        var expectedTable = requireNotNull(leagueTable) { "League table is not initialized." }
        fixtures.forEach { completed ->
            val fixture = requireNotNull(fixturesById[completed.fixtureId])
            expectedState = expectedState.completeFixture(fixture)
            expectedTable = expectedTable.recordResult(
                fixture,
                completed.score.homeGoals,
                completed.score.awayGoals
            )
        }
        val currentMatchdayFixtures = calendar.fixturesForMatchday(currentState.currentMatchday)
        if (currentMatchdayFixtures.all { it.id in expectedState.completedFixtureIds }) {
            expectedState = expectedState.advanceMatchday(calendar)
        }
        require(state == expectedState) { "Season state transition is invalid." }
        require(table == expectedTable) { "League table update is inconsistent with fixture results." }

        fixtures.forEach { completed -> fixtureResults[completed.fixtureId] = completed.score }
        matchArchive.addAll(fixtures.map { it.match })
        this.leagueTable = table
        seasonState = state
    }

    fun saveContract(contract: Contract) {
        require(loadPlayer(contract.playerId) != null) { "Contract player does not exist." }
        val club = requireNotNull(loadClub(contract.clubId)) { "Contract club does not exist." }
        require(contract.playerId in club.playerIds) {
            "Contract player is not registered at the contract club."
        }
        contracts[contract.playerId] = contract
    }

    fun loadContract(playerId: String): Contract? = contracts[playerId]

    fun saveTransferWindow(window: TransferWindow) {
        require(seasonState?.seasonId == window.seasonId) {
            "Transfer window must match the active season."
        }
        val lastScheduledMatchday = requireNotNull(seasonCalendar) {
            "Season calendar is not initialized."
        }.fixtures.maxOfOrNull { it.matchday }
        require(lastScheduledMatchday != null && window.lastMatchday <= lastScheduledMatchday) {
            "Transfer window extends beyond the season calendar."
        }
        transferWindows[window.seasonId] = window
    }

    fun loadTransferWindow(seasonId: String): TransferWindow? = transferWindows[seasonId]

    fun transferPlayer(record: TransferRecord) {
        require(transferLedger.none { it.id == record.id }) { "Transfer is already recorded." }

        val activeSeason = requireNotNull(seasonState) { "Season state is not initialized." }
        require(activeSeason.status == com.sotnikovasex.footballmanager.domain.SeasonStatus.ACTIVE) {
            "Transfers are only allowed during an active season."
        }
        require(activeSeason.seasonId == record.seasonId) {
            "Transfer belongs to another season."
        }
        val window = requireNotNull(transferWindows[record.seasonId]) {
            "No transfer window is configured for this season."
        }
        require(window.isOpen(activeSeason.currentMatchday)) { "Transfer window is closed." }

        val player = requireNotNull(loadPlayer(record.playerId)) { "Player does not exist." }
        val source = requireNotNull(loadClub(record.fromClubId)) { "Source club does not exist." }
        val destination = requireNotNull(loadClub(record.toClubId)) { "Destination club does not exist." }
        val sourceManagement = requireNotNull(clubManagement[record.fromClubId]) {
            "Source club management state does not exist."
        }
        val destinationManagement = requireNotNull(clubManagement[record.toClubId]) {
            "Destination club management state does not exist."
        }
        val sourceFinances = sourceManagement.finances.receiveTransfer(record.fee)
        val destinationFinances = destinationManagement.finances.spendTransfer(record.fee)
        val existingContract = requireNotNull(contracts[player.id]) {
            "Player has no active contract."
        }

        require(record.playerId in source.playerIds) { "Player is not in the source club." }
        require(record.playerId !in destination.playerIds) { "Player is already in the destination club." }
        require(existingContract.clubId == record.fromClubId) {
            "Player contract does not match the source club."
        }

        saveClub(source.removePlayer(record.playerId))
        saveClub(destination.addPlayer(record.playerId))
        saveClubManagement(sourceManagement.copy(finances = sourceFinances))
        saveClubManagement(destinationManagement.copy(finances = destinationFinances))
        saveContract(
            Contract(
                playerId = player.id,
                clubId = record.toClubId,
                expiresSeasonId = existingContract.expiresSeasonId,
                weeklyWage = existingContract.weeklyWage
            )
        )
        transferLedger += record
    }

    fun loadTransferLedger(): List<TransferRecord> = transferLedger.toList()

    fun saveTrainingPlan(plan: TrainingPlan) {
        require(clubs.containsKey(plan.clubId)) { "Training plan club does not exist." }
        trainingPlans[plan.id] = plan
    }

    fun loadTrainingPlan(planId: String): TrainingPlan? = trainingPlans[planId]

    fun loadTrainingPlans(): List<TrainingPlan> = trainingPlans.values.toList()

    fun archiveTrainingResult(result: TrainingResult) {
        trainingResults += result
    }

    fun loadTrainingResults(): List<TrainingResult> = trainingResults.toList()

    fun saveClubManagement(state: ClubManagementState) {
        require(clubs.containsKey(state.clubId)) { "Managed club does not exist." }
        clubManagement[state.clubId] = state
    }

    fun loadClubManagement(clubId: String): ClubManagementState? = clubManagement[clubId]

    fun loadClubManagementStates(): List<ClubManagementState> = clubManagement.values.toList()

    fun saveCupBracket(bracket: CupBracket) {
        val competition = requireNotNull(competitions[bracket.competitionId]) {
            "Cup competition does not exist."
        }
        require(competition.type == CompetitionType.CUP) {
            "Cup bracket must reference a cup competition."
        }
        require(bracket.ties.all {
            it.firstClubId in competition.clubIds && it.secondClubId in competition.clubIds
        }) { "Every cup tie club must be registered in the competition." }
        cupBrackets[bracket.competitionId] = bracket
    }

    fun loadCupBracket(competitionId: String): CupBracket? = cupBrackets[competitionId]

    fun saveNationalTeam(team: NationalTeam) {
        require(team.playerIds.all(players::containsKey)) {
            "Every national team player must exist in the career."
        }
        require(team.associationId == null ||
            loadFootballWorld()?.association(team.associationId) != null
        ) { "National team association does not exist in the world catalog." }
        require(team.associationId == null || nationalTeams.values.none {
            it.id != team.id && it.associationId == team.associationId
        }) { "An association can have only one national team." }
        nationalTeams[team.id] = team
    }

    fun loadNationalTeam(teamId: String): NationalTeam? = nationalTeams[teamId]

    fun loadNationalTeams(): List<NationalTeam> = nationalTeams.values.toList()

    fun callUpPlayer(teamId: String, playerId: String) {
        require(loadPlayer(playerId) != null) { "Player does not exist." }
        val team = requireNotNull(loadNationalTeam(teamId)) { "National team does not exist." }
        saveNationalTeam(team.callUp(playerId))
    }

    fun releasePlayer(teamId: String, playerId: String) {
        val team = requireNotNull(loadNationalTeam(teamId)) { "National team does not exist." }
        saveNationalTeam(team.release(playerId))
    }

    fun saveInternationalTournamentCatalog(
        definitions: Collection<InternationalTournamentDefinition>,
        routes: Collection<QualificationRoute>
    ) {
        require(definitions.map { it.id }.distinct().size == definitions.size) {
            "Tournament ids must be unique."
        }
        require(routes.map { it.id }.distinct().size == routes.size) {
            "Qualification route ids must be unique."
        }
        val definitionsById = definitions.associateBy { it.id }
        routes.forEach { route ->
            val source = requireNotNull(definitionsById[route.sourceTournamentId]) {
                "Qualification source does not exist: ${route.sourceTournamentId}."
            }
            val target = requireNotNull(definitionsById[route.targetTournamentId]) {
                "Qualification target does not exist: ${route.targetTournamentId}."
            }
            require(source.scope == target.scope) {
                "Qualification cannot mix club and national-team tournaments."
            }
        }
        internationalTournaments.clear()
        internationalTournaments.putAll(definitionsById)
        qualificationRoutes.clear()
        routes.forEach { qualificationRoutes[it.id] = it }
    }

    fun loadInternationalTournaments(): List<InternationalTournamentDefinition> =
        internationalTournaments.values.toList()

    fun loadQualificationRoutes(): List<QualificationRoute> =
        qualificationRoutes.values.toList()

    fun saveTournamentEdition(edition: TournamentEdition) {
        val definition = requireNotNull(internationalTournaments[edition.tournamentId]) {
            "Tournament definition does not exist."
        }
        require(definition.isEditionYear(edition.eventYear)) {
            "Edition year does not match the tournament cycle."
        }
        require(definition.rulesVersion == edition.rulesVersion) {
            "Edition must pin the configured rules version."
        }
        require(edition.scope == definition.scope) {
            "Tournament edition scope does not match tournament definition."
        }
        require(edition.entries.all { entry ->
            entry.qualificationRouteId == null ||
                qualificationRoutes[entry.qualificationRouteId]?.targetTournamentId == definition.id
        }) { "Tournament entry references an invalid qualification route." }
        tournamentEditions[edition.id] = edition
    }

    fun loadTournamentEdition(editionId: String): TournamentEdition? =
        tournamentEditions[editionId]

    fun loadTournamentEditions(): List<TournamentEdition> = tournamentEditions.values.toList()

    fun saveQualificationSnapshot(snapshot: QualificationSnapshot) {
        val route = requireNotNull(qualificationRoutes[snapshot.routeId]) {
            "Qualification route does not exist."
        }
        require(route.sourceTournamentId == snapshot.sourceTournamentId &&
            route.targetTournamentId == snapshot.targetTournamentId
        ) { "Qualification snapshot does not match its route." }
        val sourceDefinition = requireNotNull(internationalTournaments[snapshot.sourceTournamentId]) {
            "Qualification source tournament does not exist."
        }
        val targetDefinition = requireNotNull(internationalTournaments[snapshot.targetTournamentId]) {
            "Qualification target tournament does not exist."
        }
        require(sourceDefinition.isEditionYear(snapshot.sourceEventYear) &&
            targetDefinition.isEditionYear(snapshot.targetEventYear)
        ) { "Qualification snapshot years do not match tournament cycles." }
        require(sourceDefinition.scope == targetDefinition.scope &&
            snapshot.entries.all { it.scope == targetDefinition.scope }
        ) { "Qualification snapshot has an invalid participant scope." }
        require(tournamentEditions.values.any {
            it.tournamentId == snapshot.targetTournamentId &&
                it.eventYear == snapshot.targetEventYear &&
                it.entries.containsAll(snapshot.entries)
        }) { "Qualification snapshot entries must be present in the target edition." }
        val key = "${snapshot.routeId}:${snapshot.targetEventYear}:${snapshot.policyVersion}"
        val existing = qualificationSnapshots[key]
        require(existing == null || existing == snapshot) {
            "Qualification snapshots are immutable."
        }
        qualificationSnapshots[key] = snapshot
    }

    fun loadQualificationSnapshot(
        routeId: String,
        targetEventYear: Int,
        policyVersion: String
    ): QualificationSnapshot? =
        qualificationSnapshots["$routeId:$targetEventYear:$policyVersion"]

    override fun saveFootballWorld(world: FootballWorld) {
        val existing = footballWorlds[world.version]
        require(existing == null || existing == world) {
            "World catalog versions are immutable."
        }
        footballWorlds[world.version] = world
        activeWorldVersion = world.version
    }

    override fun loadFootballWorld(): FootballWorld? =
        activeWorldVersion?.let(footballWorlds::get)

    fun loadFootballWorld(version: String): FootballWorld? = footballWorlds[version]

    override fun saveRegionalRatingSnapshot(snapshot: RegionalRatingSnapshot) {
        val key = "${snapshot.region}:${snapshot.asOfYear}:${snapshot.rulesVersion}"
        val existing = regionalRatingSnapshots[key]
        require(existing == null || existing == snapshot) {
            "Regional rating snapshots are immutable."
        }
        regionalRatingSnapshots[key] = snapshot
    }

    override fun loadRegionalRatingSnapshot(
        region: WorldRegion,
        asOfYear: Int,
        rulesVersion: String
    ): RegionalRatingSnapshot? =
        regionalRatingSnapshots["$region:$asOfYear:$rulesVersion"]

    fun loadRegionalRatingSnapshots(): List<RegionalRatingSnapshot> =
        regionalRatingSnapshots.values.toList()

    fun archiveMatch(result: MatchResult) {
        matchArchive += result
    }

    fun loadMatchArchive(): List<MatchResult> = matchArchive.toList()

    fun clear() {
        careerProfile = CareerProfile()
        players.clear()
        clubs.clear()
        competitions.clear()
        seasonCalendar = null
        seasonState = null
        leagueTable = null
        matchArchive.clear()
        fixtureResults.clear()
        transferLedger.clear()
        transferWindows.clear()
        contracts.clear()
        trainingPlans.clear()
        trainingResults.clear()
        clubManagement.clear()
        cupBrackets.clear()
        nationalTeams.clear()
        internationalTournaments.clear()
        qualificationRoutes.clear()
        tournamentEditions.clear()
        qualificationSnapshots.clear()
        footballWorlds.clear()
        activeWorldVersion = null
        regionalRatingSnapshots.clear()
    }
}
