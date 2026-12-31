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

data class CupTie(
    val id: String,
    val stage: CupStage,
    val firstClubId: String,
    val secondClubId: String,
    val firstLegPlayed: Boolean = false,
    val secondLegPlayed: Boolean = false,
    val winnerClubId: String? = null
) {
    init {
        require(id.isNotBlank()) { "Cup tie id must not be blank." }
        require(firstClubId.isNotBlank() && secondClubId.isNotBlank()) {
            "Cup clubs must not be blank."
        }
        require(firstClubId != secondClubId) { "A club cannot face itself." }
    }

    fun complete(winnerClubId: String): CupTie {
        require(winnerClubId == firstClubId || winnerClubId == secondClubId) {
            "Winner must be one of the tied clubs."
        }
        return copy(
            firstLegPlayed = true,
            secondLegPlayed = stage != CupStage.FINAL,
            winnerClubId = winnerClubId
        )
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
    val playerIds: Set<String> = emptySet()
) {
    init {
        require(id.isNotBlank()) { "National team id must not be blank." }
        require(name.isNotBlank()) { "National team name must not be blank." }
        require(playerIds.none(String::isBlank)) { "Player ids must not be blank." }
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
