package com.sotnikovasex.footballmanager.domain

data class FootballAssociation(
    val id: String,
    val countryCode: String,
    val name: String,
    val region: WorldRegion,
    val confederation: Confederation? = null
) {
    init {
        require(id.isNotBlank()) { "Association id must not be blank." }
        require(countryCode.matches(Regex("[A-Z]{3}"))) {
            "Association country code must be an uppercase ISO alpha-3 code."
        }
        require(id == countryCode.lowercase()) {
            "Association id must be the lowercase country code."
        }
        require(name.isNotBlank()) { "Association name must not be blank." }
        require(confederation == null || confederation.worldRegion == region) {
            "Association confederation does not belong to its region."
        }
    }
}

data class DivisionRules(
    val clubLimit: Int,
    val homeAndAway: Boolean,
    val pointsForWin: Int = 3,
    val pointsForDraw: Int = 1,
    val pointsForLoss: Int = 0,
    val promotionPlaces: Int = 0,
    val relegationPlaces: Int = 0
) {
    init {
        require(clubLimit >= 2) { "A division must contain at least two clubs." }
        require(pointsForWin > pointsForDraw && pointsForDraw >= pointsForLoss && pointsForLoss >= 0) {
            "Division points must satisfy win > draw >= loss >= 0."
        }
        require(promotionPlaces in 0 until clubLimit) {
            "Promotion places must be less than the division size."
        }
        require(relegationPlaces in 0 until clubLimit) {
            "Relegation places must be less than the division size."
        }
    }
}

data class AssociationDivision(
    val id: String,
    val associationId: String,
    val tier: Int,
    val name: String,
    val rules: DivisionRules,
    val promotionTargetDivisionId: String? = null,
    val relegationTargetDivisionId: String? = null
) {
    init {
        require(id.isNotBlank()) { "Division id must not be blank." }
        require(associationId.isNotBlank()) { "Division association id must not be blank." }
        require(tier > 0) { "Division tier must be positive." }
        require(name.isNotBlank()) { "Division name must not be blank." }
        require(promotionTargetDivisionId != id && relegationTargetDivisionId != id) {
            "A division cannot promote or relegate into itself."
        }
        require(rules.promotionPlaces == 0 || promotionTargetDivisionId != null) {
            "Promotion places require a target division."
        }
        require(rules.relegationPlaces == 0 || relegationTargetDivisionId != null) {
            "Relegation places require a target division."
        }
    }

    fun createSchedule(seasonId: String, clubIds: List<String>): SeasonCalendar {
        require(clubIds.size <= rules.clubLimit) {
            "Division exceeds its configured club limit."
        }
        return RoundRobinScheduler.generate(
            seasonId = seasonId,
            competitionId = id,
            clubIds = clubIds,
            homeAndAway = rules.homeAndAway
        )
    }

    fun createTable(seasonId: String, clubIds: Collection<String>): LeagueTable {
        require(clubIds.size <= rules.clubLimit) {
            "Division exceeds its configured club limit."
        }
        require(clubIds.size >= 2 && clubIds.distinct().size == clubIds.size) {
            "A division requires at least two unique clubs."
        }
        return LeagueTable.create(
            seasonId = seasonId,
            clubIds = clubIds,
            pointsForWin = rules.pointsForWin,
            pointsForDraw = rules.pointsForDraw,
            pointsForLoss = rules.pointsForLoss
        )
    }
}

data class FootballWorld(
    val version: String,
    val associations: List<FootballAssociation>,
    val divisions: List<AssociationDivision>
) {
    init {
        require(version.isNotBlank()) { "World data version must not be blank." }
        require(associations.size == TARGET_ASSOCIATION_COUNT) {
            "World catalog must contain exactly $TARGET_ASSOCIATION_COUNT associations."
        }
        require(associations.map { it.id }.distinct().size == associations.size) {
            "Association ids must be unique."
        }
        require(associations.map { it.countryCode }.distinct().size == associations.size) {
            "Association country codes must be unique."
        }
        require(associations.map { it.region }.toSet() == WorldRegion.entries.toSet()) {
            "Every world region must contain at least one association."
        }
        require(divisions.map { it.id }.distinct().size == divisions.size) {
            "Division ids must be unique."
        }
        require(divisions.all { division -> associations.any { it.id == division.associationId } }) {
            "Every division must belong to a known association."
        }

        val divisionsByAssociation = divisions.groupBy { it.associationId }
        associations.forEach { association ->
            val associationDivisions = divisionsByAssociation[association.id].orEmpty()
            require(associationDivisions.isNotEmpty()) {
                "Every association must define at least one division."
            }
            val tiers = associationDivisions.map { it.tier }.sorted()
            require(tiers == (1..tiers.size).toList()) {
                "Association division tiers must be contiguous and start at one."
            }
        }

        val divisionsById = divisions.associateBy { it.id }
        divisions.forEach { division ->
            division.promotionTargetDivisionId?.let { targetId ->
                val target = requireNotNull(divisionsById[targetId]) {
                    "Promotion target division does not exist."
                }
                require(target.associationId == division.associationId && target.tier < division.tier) {
                    "Promotion target must be a higher tier in the same association."
                }
                require(target.relegationTargetDivisionId == division.id &&
                    target.rules.relegationPlaces == division.rules.promotionPlaces
                ) { "Promotion and relegation places must be reciprocal between divisions." }
            }
            division.relegationTargetDivisionId?.let { targetId ->
                val target = requireNotNull(divisionsById[targetId]) {
                    "Relegation target division does not exist."
                }
                require(target.associationId == division.associationId && target.tier > division.tier) {
                    "Relegation target must be a lower tier in the same association."
                }
                require(target.promotionTargetDivisionId == division.id &&
                    target.rules.promotionPlaces == division.rules.relegationPlaces
                ) { "Relegation and promotion places must be reciprocal between divisions." }
            }
        }
    }

    fun association(id: String): FootballAssociation? =
        associations.firstOrNull { it.id == id }

    fun divisionsForAssociation(associationId: String): List<AssociationDivision> =
        divisions.filter { it.associationId == associationId }.sortedBy { it.tier }

    companion object {
        const val TARGET_ASSOCIATION_COUNT = 150
    }
}

data class DivisionMembership(
    val seasonId: String,
    val divisionId: String,
    val clubId: String
) {
    init {
        require(seasonId.isNotBlank()) { "Season id must not be blank." }
        require(divisionId.isNotBlank()) { "Division id must not be blank." }
        require(clubId.isNotBlank()) { "Club id must not be blank." }
    }
}

data class DivisionMovement(
    val clubId: String,
    val fromDivisionId: String,
    val toDivisionId: String
)

data class PromotionRelegationResult(
    val seasonId: String,
    val nextSeasonId: String,
    val memberships: List<DivisionMembership>,
    val movements: List<DivisionMovement>
)

object PromotionRelegationService {
    fun resolve(
        world: FootballWorld,
        seasonId: String,
        nextSeasonId: String,
        memberships: List<DivisionMembership>,
        finalTables: Map<String, LeagueTable>
    ): PromotionRelegationResult {
        require(seasonId.isNotBlank() && nextSeasonId.isNotBlank()) {
            "Season ids must not be blank."
        }
        require(seasonId != nextSeasonId) { "Next season must have a different id." }
        require(memberships.isNotEmpty()) { "Division memberships are required." }
        require(memberships.all { it.seasonId == seasonId }) {
            "Memberships must belong to the completed season."
        }
        require(memberships.map { it.clubId }.distinct().size == memberships.size) {
            "A club can belong to only one division in a season."
        }
        val divisionById = world.divisions.associateBy { it.id }
        val membershipsByDivision = memberships.groupBy { it.divisionId }
        require(memberships.all { it.divisionId in divisionById }) {
            "Membership references an unknown division."
        }

        world.divisions.forEach { division ->
            val divisionMemberships = membershipsByDivision[division.id].orEmpty()
            require(divisionMemberships.isNotEmpty()) {
                "Every scheduled division must have memberships."
            }
            require(divisionMemberships.size <= division.rules.clubLimit) {
                "Division exceeds its configured club limit."
            }
            val table = requireNotNull(finalTables[division.id]) {
                "Final table is missing for division ${division.id}."
            }
            require(table.seasonId == seasonId) {
                "Final table belongs to another season."
            }
            require(table.standings.map { it.clubId }.toSet() ==
                divisionMemberships.map { it.clubId }.toSet()
            ) { "Final table clubs do not match division memberships." }
        }
        require(finalTables.keys == world.divisions.map { it.id }.toSet()) {
            "Final tables must contain every division and no unknown division."
        }

        val movements = mutableListOf<DivisionMovement>()
        world.divisions.forEach { division ->
            val standings = requireNotNull(finalTables[division.id]).rankedStandings()
            division.promotionTargetDivisionId?.let { targetId ->
                val places = division.rules.promotionPlaces
                standings.take(places).forEach { standing ->
                    movements += DivisionMovement(standing.clubId, division.id, targetId)
                }
            }
            division.relegationTargetDivisionId?.let { targetId ->
                val places = division.rules.relegationPlaces
                standings.takeLast(places).forEach { standing ->
                    movements += DivisionMovement(standing.clubId, division.id, targetId)
                }
            }
        }
        require(movements.map { it.clubId }.distinct().size == movements.size) {
            "A club cannot be promoted and relegated in the same season."
        }

        val nextDivisionByClub = memberships.associate { it.clubId to it.divisionId }.toMutableMap()
        movements.forEach { movement -> nextDivisionByClub[movement.clubId] = movement.toDivisionId }
        val nextMemberships = memberships.map { membership ->
            DivisionMembership(
                seasonId = nextSeasonId,
                divisionId = nextDivisionByClub.getValue(membership.clubId),
                clubId = membership.clubId
            )
        }
        require(nextMemberships.groupBy { it.divisionId }.all { (divisionId, entries) ->
            entries.size <= requireNotNull(divisionById[divisionId]).rules.clubLimit
        }) { "Promotion and relegation exceed a division's club limit." }

        return PromotionRelegationResult(seasonId, nextSeasonId, nextMemberships, movements)
    }
}
