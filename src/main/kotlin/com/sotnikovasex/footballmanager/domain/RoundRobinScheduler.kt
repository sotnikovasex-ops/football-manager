package com.sotnikovasex.footballmanager.domain

object RoundRobinScheduler {
    fun generate(
        seasonId: String,
        competitionId: String,
        clubIds: List<String>,
        homeAndAway: Boolean
    ): SeasonCalendar {
        require(clubIds.size >= 2) { "At least two clubs are required." }
        require(clubIds.distinct().size == clubIds.size) { "Club ids must be unique." }
        require(clubIds.none(String::isBlank)) { "Club ids must not be blank." }
        require(competitionId.isNotBlank()) { "Competition id must not be blank." }

        val rotating = clubIds.toMutableList<String?>()
        if (rotating.size % 2 != 0) rotating += null

        val roundCount = rotating.size - 1
        val fixtures = mutableListOf<Fixture>()
        var rotation = rotating.toList()

        repeat(roundCount) { round ->
            for (pair in 0 until rotation.size / 2) {
                val first = rotation[pair]
                val second = rotation[rotation.lastIndex - pair]
                if (first != null && second != null) {
                    val (home, away) = if ((round + pair) % 2 == 0) {
                        first to second
                    } else {
                        second to first
                    }
                    fixtures += Fixture(
                        id = "$competitionId-${fixtures.size + 1}",
                        competitionId = competitionId,
                        matchday = round + 1,
                        homeClubId = home,
                        awayClubId = away
                    )
                }
            }
            rotation = listOf(rotation.first(), rotation.last()) +
                rotation.subList(1, rotation.lastIndex)
        }

        if (homeAndAway) {
            val firstLegFixtures = fixtures.toList()
            firstLegFixtures.forEach { fixture ->
                fixtures += Fixture(
                    id = "$competitionId-${fixtures.size + 1}",
                    competitionId = competitionId,
                    matchday = fixture.matchday + roundCount,
                    homeClubId = fixture.awayClubId,
                    awayClubId = fixture.homeClubId
                )
            }
        }

        return SeasonCalendar(seasonId, fixtures)
    }
}
