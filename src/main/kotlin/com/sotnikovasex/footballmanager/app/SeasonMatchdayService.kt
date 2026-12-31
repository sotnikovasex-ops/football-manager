package com.sotnikovasex.footballmanager.app

import com.sotnikovasex.footballmanager.domain.FixtureResult
import com.sotnikovasex.footballmanager.domain.LeagueTable
import com.sotnikovasex.footballmanager.domain.SeasonStatus
import com.sotnikovasex.footballmanager.engine.MatchResult
import com.sotnikovasex.footballmanager.engine.MatchRules
import com.sotnikovasex.footballmanager.engine.MatchSimulator
import com.sotnikovasex.footballmanager.engine.Team
import com.sotnikovasex.footballmanager.storage.SeasonStore
import com.sotnikovasex.footballmanager.storage.CompletedFixture

data class PlayedFixture(
    val fixtureId: String,
    val match: MatchResult
)

class SeasonMatchdayService(
    private val simulator: MatchSimulator = MatchSimulator()
) {
    fun playCurrentMatchday(
        store: SeasonStore,
        seed: Long,
        rules: MatchRules = MatchRules(requiresWinner = false)
    ): List<PlayedFixture> {
        val calendar = requireNotNull(store.loadSeasonCalendar()) {
            "Season calendar is not initialized."
        }
        val state = requireNotNull(store.loadSeasonState()) {
            "Season state is not initialized."
        }
        val table = requireNotNull(store.loadLeagueTable()) {
            "League table is not initialized."
        }
        require(state.status == SeasonStatus.ACTIVE) { "Season is not active." }
        require(calendar.seasonId == state.seasonId && table.seasonId == state.seasonId) {
            "Season calendar, state and table must belong to the same season."
        }

        val scheduled = calendar.fixturesForMatchday(state.currentMatchday)
        require(scheduled.isNotEmpty()) { "Current matchday has no scheduled fixtures." }
        val alreadyCompleted = state.completedFixtureIds
        val pendingFixtures = scheduled.filterNot { it.id in alreadyCompleted }
        require(pendingFixtures.isNotEmpty()) { "Current matchday is already complete." }

        val played = pendingFixtures.map { fixture ->
            val home = createTeam(store, fixture.homeClubId)
            val away = createTeam(store, fixture.awayClubId)
            val matchSeed = seed xor fixture.id.hashCode().toLong()
            PlayedFixture(
                fixtureId = fixture.id,
                match = simulator.simulate(home, away, rules, matchSeed)
            )
        }

        var nextTable = table
        var nextState = state
        val results = played.map { playedFixture ->
            val fixture = requireNotNull(calendar.fixtures.firstOrNull {
                it.id == playedFixture.fixtureId
            })
            val score = playedFixture.match.score
            nextTable = nextTable.recordResult(fixture, score.home, score.away)
            nextState = nextState.completeFixture(fixture)
            FixtureResult(fixture.id, score.home, score.away)
        }

        if (scheduled.all { it.id in nextState.completedFixtureIds }) {
            nextState = nextState.advanceMatchday(calendar)
        }

        val completions = played.zip(results).map { (playedFixture, result) ->
            CompletedFixture(playedFixture.fixtureId, result, playedFixture.match)
        }
        store.commitMatchday(nextTable, nextState, completions)
        return played
    }

    private fun createTeam(store: SeasonStore, clubId: String): Team {
        val club = requireNotNull(store.loadClub(clubId)) { "Fixture club does not exist: $clubId." }
        val players = club.playerIds.map { playerId ->
            requireNotNull(store.loadPlayer(playerId)) {
                "Club $clubId references missing player $playerId."
            }
        }
        return Team(club.id, club.name, players)
    }
}
