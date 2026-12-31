package com.sotnikovasex.footballmanager.domain

enum class PlayerCareerStatus { ACTIVE, RETIRED }

data class PlayerCareer(
    val playerId: String,
    val status: PlayerCareerStatus = PlayerCareerStatus.ACTIVE
) {
    init {
        require(playerId.isNotBlank()) { "Player id must not be blank." }
    }
}
sealed interface CoachTarget {
    val id: String

    data class Club(override val id: String) : CoachTarget
    data class NationalTeam(override val id: String) : CoachTarget
}

data class CareerProfile(
    val playerCareer: PlayerCareer? = null,
    val coachTarget: CoachTarget? = null,
    val ownedClubIds: Set<String> = emptySet()
) {
    init {
        require(ownedClubIds.size <= MAX_OWNED_CLUBS) { "A career can own at most $MAX_OWNED_CLUBS clubs." }
        require(ownedClubIds.none(String::isBlank)) { "Owned club ids must not be blank." }
        require(
            coachTarget == null || playerCareer?.status != PlayerCareerStatus.ACTIVE
        ) { "A player must retire before starting a coaching career." }
        require(coachTarget?.id?.isNotBlank() != false) { "Coach target id must not be blank." }
    }

    fun retirePlayer(): CareerProfile {
        val career = requireNotNull(playerCareer) { "There is no active player career to retire." }
        require(career.status == PlayerCareerStatus.ACTIVE) { "Player career is already retired." }
        return copy(playerCareer = career.copy(status = PlayerCareerStatus.RETIRED))
    }

    fun startCoaching(target: CoachTarget): CareerProfile {
        require(coachTarget == null) { "Only one coaching position can be held at a time." }
        return copy(coachTarget = target)
    }

    fun acquireClub(clubId: String): CareerProfile {
        require(clubId.isNotBlank()) { "Club id must not be blank." }
        require(clubId !in ownedClubIds) { "Club is already owned." }
        require(ownedClubIds.size < MAX_OWNED_CLUBS) { "A career can own at most $MAX_OWNED_CLUBS clubs." }
        return copy(ownedClubIds = ownedClubIds + clubId)
    }

    fun sellClub(clubId: String): CareerProfile {
        require(clubId in ownedClubIds) { "Club is not owned." }
        return copy(ownedClubIds = ownedClubIds - clubId)
    }

    fun leaveCoaching(): CareerProfile = copy(coachTarget = null)

    companion object {
        const val MAX_OWNED_CLUBS = 5
    }
}
