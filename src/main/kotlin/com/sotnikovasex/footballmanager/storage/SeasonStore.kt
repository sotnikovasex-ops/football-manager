package com.sotnikovasex.footballmanager.storage

import com.sotnikovasex.footballmanager.domain.Club
import com.sotnikovasex.footballmanager.domain.FixtureResult
import com.sotnikovasex.footballmanager.domain.LeagueTable
import com.sotnikovasex.footballmanager.domain.Player
import com.sotnikovasex.footballmanager.domain.SeasonCalendar
import com.sotnikovasex.footballmanager.domain.SeasonState
import com.sotnikovasex.footballmanager.engine.MatchResult

data class CompletedFixture(
    val fixtureId: String,
    val score: FixtureResult,
    val match: MatchResult
) {
    init {
        require(fixtureId.isNotBlank()) { "Fixture id must not be blank." }
        require(score.fixtureId == fixtureId) { "Fixture score belongs to another fixture." }
        require(match.score.home == score.homeGoals && match.score.away == score.awayGoals) {
            "Fixture score does not match the archived match."
        }
    }
}

interface SeasonStore {
    fun loadClub(clubId: String): Club?
    fun loadPlayer(playerId: String): Player?
    fun loadSeasonCalendar(): SeasonCalendar?
    fun loadSeasonState(): SeasonState?
    fun loadLeagueTable(): LeagueTable?
    fun loadFixtureResults(): List<FixtureResult>

    fun commitMatchday(
        table: LeagueTable,
        state: SeasonState,
        fixtures: List<CompletedFixture>
    )
}
