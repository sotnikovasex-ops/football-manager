package com.sotnikovasex.footballmanager.storage

import com.sotnikovasex.footballmanager.domain.CareerProfile
import com.sotnikovasex.footballmanager.domain.Club
import com.sotnikovasex.footballmanager.domain.Competition
import com.sotnikovasex.footballmanager.domain.Player
import com.sotnikovasex.footballmanager.domain.SeasonCalendar
import com.sotnikovasex.footballmanager.engine.MatchResult

class InMemoryCareerStore {
    private var careerProfile: CareerProfile = CareerProfile()
    private val players = linkedMapOf<String, Player>()
    private val clubs = linkedMapOf<String, Club>()
    private val competitions = linkedMapOf<String, Competition>()
    private var seasonCalendar: SeasonCalendar? = null
    private val matchArchive = mutableListOf<MatchResult>()

    fun saveCareer(profile: CareerProfile) {
        careerProfile = profile
    }

    fun loadCareer(): CareerProfile = careerProfile

    fun savePlayer(player: Player) {
        require(player.id !in players || players[player.id] == player) {
            "A player id cannot be replaced in the active career."
        }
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
        matchArchive.clear()
    }
}
