package com.sotnikovasex.footballmanager.domain

enum class CompetitionType {
    LEAGUE,
    CUP,
    SUPER_CUP,
    INTERNATIONAL
}

data class Club(
    val id: String,
    val name: String,
    val playerIds: Set<String> = emptySet()
) {
    init {
        require(id.isNotBlank()) { "Club id must not be blank." }
        require(name.isNotBlank()) { "Club name must not be blank." }
        require(playerIds.none(String::isBlank)) { "Player ids must not be blank." }
    }

    fun addPlayer(playerId: String): Club {
        require(playerId.isNotBlank()) { "Player id must not be blank." }
        require(playerId !in playerIds) { "Player is already in the club." }
        return copy(playerIds = playerIds + playerId)
    }

    fun removePlayer(playerId: String): Club {
        require(playerId in playerIds) { "Player is not in the club." }
        return copy(playerIds = playerIds - playerId)
    }
}

data class Competition(
    val id: String,
    val name: String,
    val type: CompetitionType,
    val clubIds: Set<String> = emptySet()
) {
    init {
        require(id.isNotBlank()) { "Competition id must not be blank." }
        require(name.isNotBlank()) { "Competition name must not be blank." }
        require(clubIds.none(String::isBlank)) { "Club ids must not be blank." }
    }
}

data class Fixture(
    val id: String,
    val competitionId: String,
    val matchday: Int,
    val homeClubId: String,
    val awayClubId: String
) {
    init {
        require(id.isNotBlank()) { "Fixture id must not be blank." }
        require(competitionId.isNotBlank()) { "Competition id must not be blank." }
        require(matchday > 0) { "Matchday must be positive." }
        require(homeClubId.isNotBlank()) { "Home club id must not be blank." }
        require(awayClubId.isNotBlank()) { "Away club id must not be blank." }
        require(homeClubId != awayClubId) { "A club cannot play against itself." }
    }
}

data class SeasonCalendar(
    val seasonId: String,
    val fixtures: List<Fixture> = emptyList()
) {
    init {
        require(seasonId.isNotBlank()) { "Season id must not be blank." }
        require(fixtures.map { it.id }.distinct().size == fixtures.size) {
            "Fixture ids must be unique."
        }
        require(fixtures.map { it.competitionId }.distinct().size <= 1) {
            "A season calendar can contain fixtures from only one competition."
        }
        require(fixtures.groupBy { it.matchday }.values.all { matchdayFixtures ->
            matchdayFixtures.flatMap { listOf(it.homeClubId, it.awayClubId) }
                .distinct().size == matchdayFixtures.size * 2
        }) {
            "A club cannot play more than once in the same matchday."
        }
        val matchdays = fixtures.map { it.matchday }.distinct().sorted()
        require(matchdays == (1..(matchdays.lastOrNull() ?: 0)).toList()) {
            "Season matchdays must be contiguous and start at one."
        }
    }

    fun schedule(fixture: Fixture): SeasonCalendar {
        require(fixtures.none { it.id == fixture.id }) { "Fixture is already scheduled." }
        require(fixtures.none {
            it.matchday == fixture.matchday &&
                (it.homeClubId == fixture.homeClubId ||
                    it.awayClubId == fixture.homeClubId ||
                    it.homeClubId == fixture.awayClubId ||
                    it.awayClubId == fixture.awayClubId)
        }) { "A club already has a fixture in this matchday." }
        require(fixtures.isEmpty() || fixtures.first().competitionId == fixture.competitionId) {
            "A season calendar can contain fixtures from only one competition."
        }
        return copy(fixtures = fixtures + fixture)
    }

    fun fixturesForMatchday(matchday: Int): List<Fixture> =
        fixtures.filter { it.matchday == matchday }
}
