package com.sotnikovasex.footballmanager.domain

enum class SeasonStatus {
    PLANNED,
    ACTIVE,
    FINISHED
}

data class FixtureResult(
    val fixtureId: String,
    val homeGoals: Int,
    val awayGoals: Int
) {
    init {
        require(fixtureId.isNotBlank()) { "Fixture id must not be blank." }
        require(homeGoals >= 0) { "Home goals cannot be negative." }
        require(awayGoals >= 0) { "Away goals cannot be negative." }
    }
}

data class ClubStanding(
    val clubId: String,
    val played: Int = 0,
    val won: Int = 0,
    val drawn: Int = 0,
    val lost: Int = 0,
    val goalsFor: Int = 0,
    val goalsAgainst: Int = 0
) {
    init {
        require(clubId.isNotBlank()) { "Club id must not be blank." }
        require(played >= 0 && won >= 0 && drawn >= 0 && lost >= 0) {
            "Standing values cannot be negative."
        }
        require(goalsFor >= 0 && goalsAgainst >= 0) {
            "Goal values cannot be negative."
        }
        require(won + drawn + lost == played) {
            "Standing match totals must equal played matches."
        }
    }

    val points: Int
        get() = won * 3 + drawn

    val goalDifference: Int
        get() = goalsFor - goalsAgainst
}

data class LeagueTable(
    val seasonId: String,
    val standings: List<ClubStanding>,
    val pointsForWin: Int = 3,
    val pointsForDraw: Int = 1,
    val pointsForLoss: Int = 0
) {
    init {
        require(seasonId.isNotBlank()) { "Season id must not be blank." }
        require(pointsForWin > pointsForDraw && pointsForDraw >= pointsForLoss && pointsForLoss >= 0) {
            "League points must satisfy win > draw >= loss >= 0."
        }
        require(standings.map { it.clubId }.distinct().size == standings.size) {
            "A club can appear in the table only once."
        }
    }

    fun rankedStandings(): List<ClubStanding> = sorted(
        standings,
        pointsForWin,
        pointsForDraw,
        pointsForLoss
    )

    fun pointsFor(standing: ClubStanding): Int =
        standing.won * pointsForWin + standing.drawn * pointsForDraw +
            standing.lost * pointsForLoss

    fun recordResult(
        fixture: Fixture,
        homeGoals: Int,
        awayGoals: Int
    ): LeagueTable {
        require(homeGoals >= 0 && awayGoals >= 0) { "Goals cannot be negative." }
        require(fixture.homeClubId != fixture.awayClubId) {
            "A club cannot play against itself."
        }
        require(standings.any { it.clubId == fixture.homeClubId }) {
            "Home club is not part of this league table."
        }
        require(standings.any { it.clubId == fixture.awayClubId }) {
            "Away club is not part of this league table."
        }
        val home = standingFor(fixture.homeClubId)
        val away = standingFor(fixture.awayClubId)
        val homeUpdated = updateStanding(home, fixture, homeGoals, awayGoals, isHome = true)
        val awayUpdated = updateStanding(away, fixture, awayGoals, homeGoals, isHome = false)
        val updated = standings
            .map { standing ->
                when (standing.clubId) {
                    fixture.homeClubId -> homeUpdated
                    fixture.awayClubId -> awayUpdated
                    else -> standing
                }
            }
        return copy(
            standings = sorted(updated, pointsForWin, pointsForDraw, pointsForLoss)
        )
    }

    fun standingFor(clubId: String): ClubStanding =
        standings.firstOrNull { it.clubId == clubId }
            ?: ClubStanding(clubId)

    private fun updateStanding(
        standing: ClubStanding,
        fixture: Fixture,
        goalsFor: Int,
        goalsAgainst: Int,
        isHome: Boolean
    ): ClubStanding {
        require(isHome || fixture.awayClubId == standing.clubId)
        require(!isHome || fixture.homeClubId == standing.clubId)
        val (won, drawn, lost) = when {
            goalsFor > goalsAgainst -> Triple(1, 0, 0)
            goalsFor == goalsAgainst -> Triple(0, 1, 0)
            else -> Triple(0, 0, 1)
        }
        return standing.copy(
            played = standing.played + 1,
            won = standing.won + won,
            drawn = standing.drawn + drawn,
            lost = standing.lost + lost,
            goalsFor = standing.goalsFor + goalsFor,
            goalsAgainst = standing.goalsAgainst + goalsAgainst
        )
    }

    companion object {
        fun create(
            seasonId: String,
            clubIds: Collection<String>,
            pointsForWin: Int = 3,
            pointsForDraw: Int = 1,
            pointsForLoss: Int = 0
        ): LeagueTable =
            LeagueTable(
                seasonId,
                sorted(
                    clubIds.map(::ClubStanding),
                    pointsForWin,
                    pointsForDraw,
                    pointsForLoss
                ),
                pointsForWin,
                pointsForDraw,
                pointsForLoss
            )

        fun sorted(
            standings: Collection<ClubStanding>,
            pointsForWin: Int = 3,
            pointsForDraw: Int = 1,
            pointsForLoss: Int = 0
        ): List<ClubStanding> =
            standings.sortedWith(
                compareByDescending<ClubStanding> {
                    it.won * pointsForWin + it.drawn * pointsForDraw + it.lost * pointsForLoss
                }
                    .thenByDescending { it.goalDifference }
                    .thenByDescending { it.goalsFor }
                    .thenBy { it.clubId }
            )
    }
}

data class SeasonState(
    val seasonId: String,
    val status: SeasonStatus = SeasonStatus.PLANNED,
    val currentMatchday: Int = 1,
    val completedFixtureIds: Set<String> = emptySet()
) {
    init {
        require(seasonId.isNotBlank()) { "Season id must not be blank." }
        require(currentMatchday > 0) { "Matchday must be positive." }
        require(completedFixtureIds.none(String::isBlank)) {
            "Completed fixture ids must not be blank."
        }
    }

    fun start(): SeasonState {
        require(status == SeasonStatus.PLANNED) { "Season is already started or finished." }
        return copy(status = SeasonStatus.ACTIVE)
    }

    fun completeFixture(fixture: Fixture): SeasonState {
        require(status == SeasonStatus.ACTIVE) { "Season is not active." }
        require(fixture.matchday == currentMatchday) {
            "Fixture belongs to matchday ${fixture.matchday}, not $currentMatchday."
        }
        require(fixture.id !in completedFixtureIds) { "Fixture is already completed." }
        return copy(completedFixtureIds = completedFixtureIds + fixture.id)
    }

    fun advanceMatchday(calendar: SeasonCalendar): SeasonState {
        require(status == SeasonStatus.ACTIVE) { "Season is not active." }
        require(calendar.seasonId == seasonId) { "Calendar belongs to another season." }
        val currentFixtures = calendar.fixturesForMatchday(currentMatchday)
        require(currentFixtures.isNotEmpty()) { "Current matchday has no fixtures." }
        require(currentFixtures.all { it.id in completedFixtureIds }) {
            "All fixtures in the current matchday must be completed."
        }
        val nextMatchday = calendar.fixtures
            .filter { it.id !in completedFixtureIds }
            .minOfOrNull { it.matchday }
        return if (nextMatchday == null) copy(status = SeasonStatus.FINISHED)
        else copy(currentMatchday = nextMatchday)
    }

    fun finish(calendar: SeasonCalendar): SeasonState {
        require(status == SeasonStatus.ACTIVE) { "Season is not active." }
        require(calendar.seasonId == seasonId) { "Calendar belongs to another season." }
        require(calendar.fixtures.all { it.id in completedFixtureIds }) {
            "Every season fixture must be completed before finishing."
        }
        return copy(status = SeasonStatus.FINISHED)
    }
}
