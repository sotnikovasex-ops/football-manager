package com.sotnikovasex.footballmanager.storage

import com.sotnikovasex.footballmanager.domain.AssociationDivision
import com.sotnikovasex.footballmanager.domain.Confederation
import com.sotnikovasex.footballmanager.domain.DivisionRules
import com.sotnikovasex.footballmanager.domain.FootballAssociation
import com.sotnikovasex.footballmanager.domain.FootballWorld
import com.sotnikovasex.footballmanager.domain.WorldRegion
import java.io.BufferedReader
import java.io.Reader

object WorldCatalogTsvLoader {
    const val BUNDLED_VERSION = "world-150-v1"
    private const val BUNDLED_RESOURCE = "/world/associations.tsv"

    private val header = listOf(
        "country_code",
        "name",
        "region",
        "affiliation",
        "division_count",
        "clubs_per_division"
    )

    fun load(reader: Reader, version: String): FootballWorld {
        require(version.isNotBlank()) { "World data version must not be blank." }
        val lines = BufferedReader(reader).readLines()
        val content = lines.withIndex()
            .filter { (_, line) -> line.isNotBlank() && !line.startsWith("#") }
        require(content.isNotEmpty()) { "World catalog is empty." }
        require(content.first().value.split('\t') == header) {
            "World catalog header does not match the required TSV schema."
        }

        val associations = mutableListOf<FootballAssociation>()
        val divisions = mutableListOf<AssociationDivision>()
        content.drop(1).forEach { (lineIndex, line) ->
            val fields = line.split('\t')
            require(fields.size == header.size) {
                "World catalog line ${lineIndex + 1} must have ${header.size} columns."
            }
            val countryCode = fields[0]
            val name = fields[1]
            val regionId = fields[2]
            val affiliationId = fields[3]
            val tierText = fields[4]
            val clubLimitText = fields[5]
            val region = enumValue<WorldRegion>(regionId, "region", lineIndex)
            val affiliation = affiliationId
                .takeUnless { it == "-" }
                ?.let { enumValue<Confederation>(it, "affiliation", lineIndex) }
            val tiers = tierText.toIntOrNull()
                ?: error("World catalog line ${lineIndex + 1} has an invalid division count.")
            val clubLimit = clubLimitText.toIntOrNull()
                ?: error("World catalog line ${lineIndex + 1} has an invalid club limit.")

            require(tiers in 1..10) {
                "World catalog line ${lineIndex + 1} division count must be between 1 and 10."
            }
            require(clubLimit >= 2) {
                "World catalog line ${lineIndex + 1} club limit must be at least two."
            }
            val associationId = countryCode.lowercase()
            associations += FootballAssociation(
                id = associationId,
                countryCode = countryCode,
                name = name,
                region = region,
                confederation = affiliation
            )

            for (tier in 1..tiers) {
                val divisionId = "$associationId-d$tier"
                val promotionTarget = if (tier > 1) "$associationId-d${tier - 1}" else null
                val relegationTarget = if (tier < tiers) "$associationId-d${tier + 1}" else null
                divisions += AssociationDivision(
                    id = divisionId,
                    associationId = associationId,
                    tier = tier,
                    name = "$name Division $tier",
                    rules = DivisionRules(
                        clubLimit = clubLimit,
                        homeAndAway = true,
                        promotionPlaces = if (promotionTarget == null) 0 else 2,
                        relegationPlaces = if (relegationTarget == null) 0 else 2
                    ),
                    promotionTargetDivisionId = promotionTarget,
                    relegationTargetDivisionId = relegationTarget
                )
            }
        }
        return FootballWorld(version, associations, divisions)
    }

    fun loadBundled(): FootballWorld {
        val stream = requireNotNull(WorldCatalogTsvLoader::class.java.getResourceAsStream(BUNDLED_RESOURCE)) {
            "Bundled world catalog is missing: $BUNDLED_RESOURCE."
        }
        return stream.bufferedReader().use { reader -> load(reader, BUNDLED_VERSION) }
    }

    private inline fun <reified T : Enum<T>> enumValue(
        value: String,
        field: String,
        lineIndex: Int
    ): T = enumValues<T>().firstOrNull { it.name == value }
        ?: error("World catalog line ${lineIndex + 1} has unknown $field '$value'.")
}
