package com.sotnikovasex.footballmanager.domain

enum class CupStage {
    ROUND_OF_32,
    ROUND_OF_16,
    QUARTER_FINAL,
    SEMI_FINAL,
    FINAL
}

enum class NationalTeamRole {
    REGULAR,
    STARTER,
    CAPTAIN
}

data class CupScore(val homeGoals: Int, val awayGoals: Int) {
    init {
        require(homeGoals >= 0 && awayGoals >= 0) { "Cup goals cannot be negative." }
    }
}

data class CupTie(
    val id: String,
    val stage: CupStage,
    val firstClubId: String,
    val secondClubId: String,
    val firstLegPlayed: Boolean = false,
    val secondLegPlayed: Boolean = false,
    val winnerClubId: String? = null,
    val firstLegScore: CupScore? = null,
    val secondLegScore: CupScore? = null
) {
    init {
        require(id.isNotBlank()) { "Cup tie id must not be blank." }
        require(firstClubId.isNotBlank() && secondClubId.isNotBlank()) {
            "Cup clubs must not be blank."
        }
        require(firstClubId != secondClubId) { "A club cannot face itself." }
        require(firstLegPlayed == (firstLegScore != null)) {
            "First-leg state and score must agree."
        }
        require(secondLegPlayed == (secondLegScore != null)) {
            "Second-leg state and score must agree."
        }
        require(!secondLegPlayed || firstLegPlayed) {
            "A second leg cannot be played before the first leg."
        }
        require(winnerClubId == null || winnerClubId == firstClubId || winnerClubId == secondClubId) {
            "Winner must be one of the tied clubs."
        }
    }

    fun complete(winnerClubId: String): CupTie {
        require(winnerClubId == firstClubId || winnerClubId == secondClubId) {
            "Winner must be one of the tied clubs."
        }
        require(this.winnerClubId == null) { "Cup tie already has a winner." }
        require(firstLegPlayed) { "Cup tie cannot be decided before the first leg." }
        require(stage == CupStage.FINAL || secondLegPlayed) {
            "Both legs must be played before deciding this tie."
        }
        val aggregate = aggregateScore()
        if (aggregate.first != aggregate.second) {
            val expectedWinner = if (aggregate.first > aggregate.second) firstClubId else secondClubId
            require(winnerClubId == expectedWinner) {
                "Winner does not match the aggregate score."
            }
        }
        return copy(winnerClubId = winnerClubId)
    }

    fun recordLeg(homeGoals: Int, awayGoals: Int, secondLeg: Boolean = false): CupTie {
        val score = CupScore(homeGoals, awayGoals)
        if (stage == CupStage.FINAL) {
            require(!secondLeg) { "The final is played over one leg." }
            require(!firstLegPlayed) { "Final has already been played." }
            val updated = copy(firstLegPlayed = true, firstLegScore = score)
            return if (homeGoals == awayGoals) updated else
                updated.copy(winnerClubId = if (homeGoals > awayGoals) firstClubId else secondClubId)
        }

        if (secondLeg) {
            require(firstLegPlayed) { "First leg must be played before the second leg." }
            require(!secondLegPlayed) { "Second leg has already been played." }
            val updated = copy(secondLegPlayed = true, secondLegScore = score)
            val (firstAggregate, secondAggregate) = updated.aggregateScore()
            return if (firstAggregate == secondAggregate) updated else updated.copy(
                winnerClubId = if (firstAggregate > secondAggregate) firstClubId else secondClubId
            )
        }

        require(!firstLegPlayed) { "First leg has already been played." }
        return copy(firstLegPlayed = true, firstLegScore = score)
    }

    private fun aggregateScore(): Pair<Int, Int> {
        val firstLeg = requireNotNull(firstLegScore) { "First-leg score is missing." }
        if (stage == CupStage.FINAL) return firstLeg.homeGoals to firstLeg.awayGoals
        val secondLeg = requireNotNull(secondLegScore) { "Second-leg score is missing." }
        return (firstLeg.homeGoals + secondLeg.awayGoals) to
            (firstLeg.awayGoals + secondLeg.homeGoals)
    }
}

data class CupBracket(
    val competitionId: String,
    val seasonId: String,
    val ties: List<CupTie>
) {
    init {
        require(competitionId.isNotBlank()) { "Competition id must not be blank." }
        require(seasonId.isNotBlank()) { "Season id must not be blank." }
        require(ties.map { it.id }.distinct().size == ties.size) {
            "Cup tie ids must be unique."
        }
        require(ties.count { it.stage == CupStage.FINAL } <= 1) {
            "A cup bracket can have at most one final."
        }
        require(ties.groupBy { it.stage }.values.all { stageTies ->
            stageTies.flatMap { listOf(it.firstClubId, it.secondClubId) }
                .distinct().size == stageTies.size * 2
        }) {
            "A club can appear only once in each cup stage."
        }
    }

    fun completeTie(tieId: String, winnerClubId: String): CupBracket {
        val tieIndex = ties.indexOfFirst { it.id == tieId }
        require(tieIndex >= 0) { "Cup tie does not exist." }
        val updated = ties.toMutableList()
        updated[tieIndex] = updated[tieIndex].complete(winnerClubId)
        return copy(ties = updated)
    }

    fun winner(): String? =
        ties.filter { it.stage == CupStage.FINAL }
            .singleOrNull()
            ?.winnerClubId
}

data class NationalTeam(
    val id: String,
    val name: String,
    val playerIds: Set<String> = emptySet(),
    val associationId: String? = null
) {
    init {
        require(id.isNotBlank()) { "National team id must not be blank." }
        require(name.isNotBlank()) { "National team name must not be blank." }
        require(playerIds.none(String::isBlank)) { "Player ids must not be blank." }
        require(associationId?.isNotBlank() != false) {
            "Association id must not be blank."
        }
    }

    fun callUp(playerId: String): NationalTeam {
        require(playerId.isNotBlank()) { "Player id must not be blank." }
        require(playerId !in playerIds) { "Player is already called up." }
        require(playerIds.size < 26) { "National team cannot have more than 26 players." }
        return copy(playerIds = playerIds + playerId)
    }

    fun release(playerId: String): NationalTeam {
        require(playerId in playerIds) { "Player is not called up." }
        return copy(playerIds = playerIds - playerId)
    }
}
