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
import com.sotnikovasex.footballmanager.engine.MatchResult

class InMemoryCareerStore {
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
    private val contracts = linkedMapOf<String, Contract>()
    private val trainingPlans = linkedMapOf<String, TrainingPlan>()
    private val trainingResults = mutableListOf<TrainingResult>()
    private val clubManagement = linkedMapOf<String, ClubManagementState>()
    private val cupBrackets = linkedMapOf<String, CupBracket>()
    private val nationalTeams = linkedMapOf<String, NationalTeam>()

    fun saveCareer(profile: CareerProfile) {
        careerProfile = profile
    }

    fun loadCareer(): CareerProfile = careerProfile

    fun savePlayer(player: Player) {
        players[player.id] = player
    }

    fun loadPlayer(playerId: String): Player? = players[playerId]

    fun loadPlayers(): List<Player> = players.values.toList()

    fun saveClub(club: Club) {
        clubs[club.id] = club
    }

    fun loadClub(clubId: String): Club? = clubs[clubId]

    fun loadClubs(): List<Club> = clubs.values.toList()

    fun saveCompetition(competition: Competition) {
        competitions[competition.id] = competition
    }

    fun loadCompetition(competitionId: String): Competition? = competitions[competitionId]

    fun loadCompetitions(): List<Competition> = competitions.values.toList()

    fun saveSeasonCalendar(calendar: SeasonCalendar) {
        seasonCalendar = calendar
    }

    fun loadSeasonCalendar(): SeasonCalendar? = seasonCalendar

    fun saveSeasonState(state: SeasonState) {
        seasonState = state
    }

    fun loadSeasonState(): SeasonState? = seasonState

    fun saveLeagueTable(table: LeagueTable) {
        leagueTable = table
    }

    fun loadLeagueTable(): LeagueTable? = leagueTable

    fun archiveFixtureResult(result: FixtureResult) {
        require(result.fixtureId !in fixtureResults) { "Fixture result is already archived." }
        fixtureResults[result.fixtureId] = result
    }

    fun loadFixtureResults(): List<FixtureResult> = fixtureResults.values.toList()

    fun saveContract(contract: Contract) {
        contracts[contract.playerId] = contract
    }

    fun loadContract(playerId: String): Contract? = contracts[playerId]

    fun transferPlayer(record: TransferRecord) {
        require(transferLedger.none { it.id == record.id }) { "Transfer is already recorded." }

        val player = requireNotNull(loadPlayer(record.playerId)) { "Player does not exist." }
        val source = requireNotNull(loadClub(record.fromClubId)) { "Source club does not exist." }
        val destination = requireNotNull(loadClub(record.toClubId)) { "Destination club does not exist." }

        require(record.playerId in source.playerIds) { "Player is not in the source club." }
        require(record.playerId !in destination.playerIds) { "Player is already in the destination club." }
        require(contracts[record.playerId]?.clubId == record.fromClubId) {
            "Player contract does not match the source club."
        }

        saveClub(source.removePlayer(record.playerId))
        saveClub(destination.addPlayer(record.playerId))
        val existingContract = requireNotNull(contracts[player.id])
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
        trainingPlans[plan.id] = plan
    }

    fun loadTrainingPlan(planId: String): TrainingPlan? = trainingPlans[planId]

    fun loadTrainingPlans(): List<TrainingPlan> = trainingPlans.values.toList()

    fun archiveTrainingResult(result: TrainingResult) {
        trainingResults += result
    }

    fun loadTrainingResults(): List<TrainingResult> = trainingResults.toList()

    fun saveClubManagement(state: ClubManagementState) {
        clubManagement[state.clubId] = state
    }

    fun loadClubManagement(clubId: String): ClubManagementState? = clubManagement[clubId]

    fun loadClubManagementStates(): List<ClubManagementState> = clubManagement.values.toList()

    fun saveCupBracket(bracket: CupBracket) {
        cupBrackets[bracket.competitionId] = bracket
    }

    fun loadCupBracket(competitionId: String): CupBracket? = cupBrackets[competitionId]

    fun saveNationalTeam(team: NationalTeam) {
        nationalTeams[team.id] = team
    }

    fun loadNationalTeam(teamId: String): NationalTeam? = nationalTeams[teamId]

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
        contracts.clear()
        trainingPlans.clear()
        trainingResults.clear()
        clubManagement.clear()
        cupBrackets.clear()
        nationalTeams.clear()
    }
}
