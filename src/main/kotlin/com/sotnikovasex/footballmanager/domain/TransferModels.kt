package com.sotnikovasex.footballmanager.domain

data class TransferRecord(
    val id: String,
    val seasonId: String,
    val playerId: String,
    val fromClubId: String,
    val toClubId: String,
    val fee: Long
) {
    init {
        require(id.isNotBlank()) { "Transfer id must not be blank." }
        require(seasonId.isNotBlank()) { "Season id must not be blank." }
        require(playerId.isNotBlank()) { "Player id must not be blank." }
        require(fromClubId.isNotBlank()) { "Source club id must not be blank." }
        require(toClubId.isNotBlank()) { "Destination club id must not be blank." }
        require(fromClubId != toClubId) { "A player cannot be transferred between the same club." }
        require(fee >= 0) { "Transfer fee cannot be negative." }
    }
}

data class Contract(
    val playerId: String,
    val clubId: String,
    val expiresSeasonId: String,
    val weeklyWage: Int
) {
    init {
        require(playerId.isNotBlank()) { "Player id must not be blank." }
        require(clubId.isNotBlank()) { "Club id must not be blank." }
        require(expiresSeasonId.isNotBlank()) { "Season id must not be blank." }
        require(weeklyWage >= 0) { "Weekly wage cannot be negative." }
    }
}
