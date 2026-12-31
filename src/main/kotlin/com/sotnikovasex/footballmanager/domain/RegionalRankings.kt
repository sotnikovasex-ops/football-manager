package com.sotnikovasex.footballmanager.domain

data class ClubSeasonPoints(
    val clubId: String,
    val associationId: String,
    val region: WorldRegion,
    val seasonYear: Int,
    val points: Int
) {
    init {
        require(clubId.isNotBlank()) { "Club id must not be blank." }
        require(associationId.isNotBlank()) { "Association id must not be blank." }
        require(seasonYear > 0) { "Season year must be positive." }
        require(points >= 0) { "Rating points cannot be negative." }
    }
}

data class RegionalRatingRules(
    val version: String,
    val rollingSeasons: Int = 5,
    val seasonWeightsRecentToOld: List<Int> = listOf(5, 4, 3, 2, 1)
) {
    init {
        require(version.isNotBlank()) { "Rating rules version must not be blank." }
        require(rollingSeasons > 0) { "Rating window must be positive." }
        require(seasonWeightsRecentToOld.size == rollingSeasons) {
            "A weight is required for every season in the rating window."
        }
        require(seasonWeightsRecentToOld.all { it > 0 }) {
            "Season weights must be positive."
        }
    }
}

data class RegionalAssociationRank(
    val associationId: String,
    val coefficientMilliPoints: Long,
    val rank: Int
)

data class RegionalClubRank(
    val clubId: String,
    val associationId: String,
    val coefficientPoints: Long,
    val rank: Int
)

data class RegionalRatingSnapshot(
    val region: WorldRegion,
    val asOfYear: Int,
    val rulesVersion: String,
    val associations: List<RegionalAssociationRank>,
    val clubs: List<RegionalClubRank>
) {
    init {
        require(asOfYear > 0) { "Rating snapshot year must be positive." }
        require(rulesVersion.isNotBlank()) { "Rating rules version must not be blank." }
        require(associations.map { it.associationId }.distinct().size == associations.size) {
            "Association rating entries must be unique."
        }
        require(clubs.map { it.clubId }.distinct().size == clubs.size) {
            "Club rating entries must be unique."
        }
        require(associations.map { it.rank }.sorted() == (1..associations.size).toList()) {
            "Association ranks must be contiguous."
        }
        require(clubs.map { it.rank }.sorted() == (1..clubs.size).toList()) {
            "Club ranks must be contiguous."
        }
    }
}

object RegionalRankingService {
    fun calculate(
        region: WorldRegion,
        asOfYear: Int,
        rules: RegionalRatingRules,
        completedSeasonPoints: Collection<ClubSeasonPoints>
    ): RegionalRatingSnapshot {
        require(asOfYear > 1) { "At least one completed season must precede the snapshot." }
        val firstSeason = asOfYear - rules.rollingSeasons
        val eligible = completedSeasonPoints.filter {
            it.region == region && it.seasonYear in firstSeason until asOfYear
        }
        require(eligible.groupBy { it.seasonYear to it.clubId }.values.all { rows ->
            rows.map { it.associationId }.distinct().size == 1
        }) { "A club cannot earn rating points for multiple associations in one season." }

        val associationSeasonRows = eligible.groupBy { it.associationId to it.seasonYear }
        val associationScores = associationSeasonRows.entries
            .groupBy { it.key.first }
            .mapValues { (_, seasons) ->
                seasons.sumOf { (key, rows) ->
                    val weightIndex = asOfYear - 1 - key.second
                    val weight = rules.seasonWeightsRecentToOld[weightIndex]
                    val averageMilliPoints =
                        rows.sumOf { it.points.toLong() } * 1_000L / rows.size
                    averageMilliPoints * weight
                }
            }

        val clubScores = eligible.groupBy { it.clubId }.mapValues { (_, seasons) ->
            seasons.sumOf { entry ->
                val weightIndex = asOfYear - 1 - entry.seasonYear
                entry.points.toLong() * rules.seasonWeightsRecentToOld[weightIndex]
            }
        }
        val clubAssociations = eligible.groupBy { it.clubId }.mapValues { (_, seasons) ->
            seasons.maxBy { it.seasonYear }.associationId
        }

        val associationRanks = associationScores.entries
            .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
            .mapIndexed { index, entry ->
                RegionalAssociationRank(entry.key, entry.value, index + 1)
            }
        val clubRanks = clubScores.entries
            .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
            .mapIndexed { index, entry ->
                RegionalClubRank(
                    clubId = entry.key,
                    associationId = requireNotNull(clubAssociations[entry.key]),
                    coefficientPoints = entry.value,
                    rank = index + 1
                )
            }

        return RegionalRatingSnapshot(
            region = region,
            asOfYear = asOfYear,
            rulesVersion = rules.version,
            associations = associationRanks,
            clubs = clubRanks
        )
    }
}
