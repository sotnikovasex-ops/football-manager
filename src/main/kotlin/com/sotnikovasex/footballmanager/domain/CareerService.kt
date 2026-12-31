package com.sotnikovasex.footballmanager.domain

object CareerService {
    fun startAsCoach(profile: CareerProfile, target: CoachTarget): CareerProfile =
        profile.retirePlayer().startCoaching(target)

    fun startOwnership(profile: CareerProfile, clubIds: Collection<String>): CareerProfile {
        var result = profile
        clubIds.forEach { clubId -> result = result.acquireClub(clubId) }
        return result
    }

    fun transferPlayer(
        profile: CareerProfile,
        playerId: String,
        fromClubId: String,
        toClubId: String
    ) {
        require(profile.ownedClubIds.contains(fromClubId) ||
            profile.ownedClubIds.contains(toClubId) ||
            profile.coachTarget?.id == fromClubId ||
            profile.coachTarget?.id == toClubId
        ) { "The active career has no authority over this transfer." }
        require(playerId.isNotBlank() && fromClubId.isNotBlank() && toClubId.isNotBlank()) {
            "Transfer identifiers must not be blank."
        }
    }
}
