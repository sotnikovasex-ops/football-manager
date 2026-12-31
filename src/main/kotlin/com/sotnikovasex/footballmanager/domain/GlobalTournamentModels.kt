package com.sotnikovasex.footballmanager.domain

enum class WorldRegion {
    EUROPE,
    SOUTH_AMERICA,
    NORTH_AMERICA,
    AFRICA,
    ASIA_OCEANIA
}

enum class Confederation(val worldRegion: WorldRegion) {
    UEFA(WorldRegion.EUROPE),
    CONMEBOL(WorldRegion.SOUTH_AMERICA),
    CONCACAF(WorldRegion.NORTH_AMERICA),
    CAF(WorldRegion.AFRICA),
    AFC(WorldRegion.ASIA_OCEANIA),
    OFC(WorldRegion.ASIA_OCEANIA)
}

enum class TournamentScope {
    NATIONAL_TEAMS,
    CLUBS
}

enum class GlobalTournamentKind {
    CONTINENTAL_CHAMPIONSHIP,
    WORLD_CUP,
    NATIONS_LEAGUE,
    QUALIFIERS,
    PLAYOFFS,
    CONTINENTAL_CLUB_COMPETITION,
    INTERCONTINENTAL_CLUB_CUP,
    CLUB_WORLD_CUP
}

enum class TournamentEditionStatus {
    PLANNED,
    QUALIFYING,
    ACTIVE,
    COMPLETED
}

data class InternationalTournamentDefinition(
    val id: String,
    val name: String,
    val scope: TournamentScope,
    val kind: GlobalTournamentKind,
    val organizerId: String,
    val worldRegion: WorldRegion?,
    val confederation: Confederation?,
    val cycleYears: Int,
    val anchorYear: Int,
    val cycleStartYearOffset: Int,
    val eventMonth: Int,
    val rulesVersion: String
) {
    init {
        require(id.isNotBlank()) { "Tournament id must not be blank." }
        require(name.isNotBlank()) { "Tournament name must not be blank." }
        require(organizerId.isNotBlank()) { "Tournament organizer must not be blank." }
        require(cycleYears > 0) { "Tournament cycle must be positive." }
        require(anchorYear > 0) { "Tournament anchor year must be positive." }
        require(cycleStartYearOffset <= 0) { "Cycle start must not follow the event year." }
        require(eventMonth in 1..12) { "Event month must be between 1 and 12." }
        require(rulesVersion.isNotBlank()) { "Tournament rules version must not be blank." }
        require(confederation == null || worldRegion == confederation.worldRegion) {
            "Confederation and world region do not match."
        }
        require((organizerId == "FIFA" ||
            kind == GlobalTournamentKind.CLUB_WORLD_CUP ||
            kind == GlobalTournamentKind.INTERCONTINENTAL_CLUB_CUP) ||
            confederation != null
        ) { "Regional tournaments must identify their confederation." }
        require(
            (scope == TournamentScope.NATIONAL_TEAMS &&
                kind !in setOf(
                    GlobalTournamentKind.CONTINENTAL_CLUB_COMPETITION,
                    GlobalTournamentKind.INTERCONTINENTAL_CLUB_CUP,
                    GlobalTournamentKind.CLUB_WORLD_CUP
                )) ||
                (scope == TournamentScope.CLUBS &&
                    kind in setOf(
                        GlobalTournamentKind.CONTINENTAL_CLUB_COMPETITION,
                        GlobalTournamentKind.INTERCONTINENTAL_CLUB_CUP,
                        GlobalTournamentKind.CLUB_WORLD_CUP
                    ))
        ) { "Tournament kind does not match its participant scope." }
    }

    fun isEditionYear(year: Int): Boolean =
        year >= anchorYear && (year - anchorYear) % cycleYears == 0

    fun cycleFor(eventYear: Int): TournamentCycle {
        require(isEditionYear(eventYear)) { "Year is not an edition year for $id." }
        return TournamentCycle(
            tournamentId = id,
            eventYear = eventYear,
            startYear = eventYear + cycleStartYearOffset,
            rulesVersion = rulesVersion
        )
    }
}

data class TournamentCycle(
    val tournamentId: String,
    val eventYear: Int,
    val startYear: Int,
    val rulesVersion: String
) {
    init {
        require(tournamentId.isNotBlank()) { "Tournament id must not be blank." }
        require(eventYear > 0 && startYear > 0 && startYear <= eventYear) {
            "Tournament cycle years are invalid."
        }
        require(rulesVersion.isNotBlank()) { "Rules version must not be blank." }
    }
}

data class TournamentEdition(
    val id: String,
    val tournamentId: String,
    val eventYear: Int,
    val status: TournamentEditionStatus,
    val rulesVersion: String,
    val entries: List<TournamentEntry> = emptyList()
) {
    init {
        require(id.isNotBlank()) { "Edition id must not be blank." }
        require(tournamentId.isNotBlank()) { "Tournament id must not be blank." }
        require(eventYear > 0) { "Edition year must be positive." }
        require(rulesVersion.isNotBlank()) { "Rules version must not be blank." }
        require(entries.map { it.participantId }.distinct().size == entries.size) {
            "Tournament participants must be unique."
        }
    }
}

data class TournamentEntry(
    val participantId: String,
    val scope: TournamentScope,
    val qualificationRouteId: String? = null,
    val seed: Int? = null
) {
    init {
        require(participantId.isNotBlank()) { "Tournament participant id must not be blank." }
        require(qualificationRouteId?.isNotBlank() != false) {
            "Qualification route id must not be blank."
        }
        require(seed == null || seed > 0) { "Tournament seed must be positive." }
    }
}

data class QualificationRoute(
    val id: String,
    val sourceTournamentId: String,
    val targetTournamentId: String,
    val ruleId: String,
    val slots: Int? = null
) {
    init {
        require(id.isNotBlank()) { "Qualification route id must not be blank." }
        require(sourceTournamentId.isNotBlank() && targetTournamentId.isNotBlank()) {
            "Qualification tournament ids must not be blank."
        }
        require(sourceTournamentId != targetTournamentId) {
            "A tournament cannot qualify into itself."
        }
        require(ruleId.isNotBlank()) { "Qualification rule id must not be blank." }
        require(slots == null || slots > 0) { "Qualification slots must be positive." }
    }
}

object GlobalTournamentCatalog {
    val definitions: List<InternationalTournamentDefinition> = buildList {
        fun national(
            id: String,
            name: String,
            kind: GlobalTournamentKind,
            organizer: String,
            confederation: Confederation?,
            cycle: Int,
            anchor: Int,
            startOffset: Int = 0,
            month: Int = 6
        ) {
            add(
                InternationalTournamentDefinition(
                    id = id,
                    name = name,
                    scope = TournamentScope.NATIONAL_TEAMS,
                    kind = kind,
                    organizerId = organizer,
                    worldRegion = confederation?.worldRegion,
                    confederation = confederation,
                    cycleYears = cycle,
                    anchorYear = anchor,
                    cycleStartYearOffset = startOffset,
                    eventMonth = month,
                    rulesVersion = "$id-rules-v1"
                )
            )
        }

        fun clubs(id: String, name: String, confederation: Confederation) {
            add(
                InternationalTournamentDefinition(
                    id = id,
                    name = name,
                    scope = TournamentScope.CLUBS,
                    kind = GlobalTournamentKind.CONTINENTAL_CLUB_COMPETITION,
                    organizerId = confederation.name,
                    worldRegion = confederation.worldRegion,
                    confederation = confederation,
                    cycleYears = 1,
                    anchorYear = 2026,
                    cycleStartYearOffset = 0,
                    eventMonth = 6,
                    rulesVersion = "$id-rules-v1"
                )
            )
        }

        national(
            "fifa-world-cup", "FIFA World Cup", GlobalTournamentKind.WORLD_CUP,
            "FIFA", null, 4, 2026, month = 6
        )
        national(
            "fifa-world-cup-playoffs", "FIFA World Cup Play-offs", GlobalTournamentKind.PLAYOFFS,
            "FIFA", null, 4, 2026, startOffset = 0, month = 6
        )
        national(
            "uefa-euro", "UEFA European Championship", GlobalTournamentKind.CONTINENTAL_CHAMPIONSHIP,
            "UEFA", Confederation.UEFA, 4, 2028, startOffset = -2
        )
        national(
            "uefa-euro-qualifiers", "UEFA European Championship Qualifiers",
            GlobalTournamentKind.QUALIFIERS, "UEFA", Confederation.UEFA, 4, 2028, -2, 3
        )
        national(
            "uefa-euro-playoffs", "UEFA European Championship Play-offs",
            GlobalTournamentKind.PLAYOFFS, "UEFA", Confederation.UEFA, 4, 2028, 0, 3
        )
        national(
            "uefa-nations-league", "UEFA Nations League", GlobalTournamentKind.NATIONS_LEAGUE,
            "UEFA", Confederation.UEFA, 2, 2026, month = 9
        )
        national(
            "conmebol-copa-america", "Copa América", GlobalTournamentKind.CONTINENTAL_CHAMPIONSHIP,
            "CONMEBOL", Confederation.CONMEBOL, 4, 2024, startOffset = -1
        )
        national(
            "concacaf-gold-cup", "CONCACAF Gold Cup", GlobalTournamentKind.CONTINENTAL_CHAMPIONSHIP,
            "CONCACAF", Confederation.CONCACAF, 2, 2025
        )
        national(
            "caf-afcon", "Africa Cup of Nations", GlobalTournamentKind.CONTINENTAL_CHAMPIONSHIP,
            "CAF", Confederation.CAF, 2, 2025, month = 1
        )
        national(
            "afc-asian-cup", "AFC Asian Cup", GlobalTournamentKind.CONTINENTAL_CHAMPIONSHIP,
            "AFC", Confederation.AFC, 4, 2027, month = 1
        )
        national(
            "ofc-nations-cup", "OFC Nations Cup", GlobalTournamentKind.CONTINENTAL_CHAMPIONSHIP,
            "OFC", Confederation.OFC, 4, 2024
        )
        national(
            "concacaf-gold-cup-qualifiers", "CONCACAF Gold Cup Qualifiers",
            GlobalTournamentKind.QUALIFIERS, "CONCACAF", Confederation.CONCACAF, 2, 2025, 0, 3
        )
        national(
            "caf-afcon-qualifiers", "Africa Cup of Nations Qualifiers",
            GlobalTournamentKind.QUALIFIERS, "CAF", Confederation.CAF, 2, 2025, -1, 3
        )
        national(
            "afc-asian-cup-qualifiers", "AFC Asian Cup Qualifiers",
            GlobalTournamentKind.QUALIFIERS, "AFC", Confederation.AFC, 4, 2027, -2, 3
        )
        national(
            "ofc-nations-cup-qualifiers", "OFC Nations Cup Qualifiers",
            GlobalTournamentKind.QUALIFIERS, "OFC", Confederation.OFC, 4, 2024, -1, 3
        )
        national(
            "uefa-world-cup-qualifiers", "UEFA World Cup Qualifiers",
            GlobalTournamentKind.QUALIFIERS, "UEFA", Confederation.UEFA, 4, 2026, -2, 3
        )
        national(
            "conmebol-world-cup-qualifiers", "CONMEBOL World Cup Qualifiers",
            GlobalTournamentKind.QUALIFIERS, "CONMEBOL", Confederation.CONMEBOL, 4, 2026, -2, 3
        )
        national(
            "concacaf-world-cup-qualifiers", "CONCACAF World Cup Qualifiers",
            GlobalTournamentKind.QUALIFIERS, "CONCACAF", Confederation.CONCACAF, 4, 2026, -2, 3
        )
        national(
            "caf-world-cup-qualifiers", "CAF World Cup Qualifiers",
            GlobalTournamentKind.QUALIFIERS, "CAF", Confederation.CAF, 4, 2026, -2, 3
        )
        national(
            "afc-world-cup-qualifiers", "AFC World Cup Qualifiers",
            GlobalTournamentKind.QUALIFIERS, "AFC", Confederation.AFC, 4, 2026, -2, 3
        )
        national(
            "ofc-world-cup-qualifiers", "OFC World Cup Qualifiers",
            GlobalTournamentKind.QUALIFIERS, "OFC", Confederation.OFC, 4, 2026, -2, 3
        )
        clubs("uefa-champions-league", "UEFA Champions League", Confederation.UEFA)
        clubs("conmebol-libertadores", "Copa Libertadores", Confederation.CONMEBOL)
        clubs("concacaf-champions-cup", "CONCACAF Champions Cup", Confederation.CONCACAF)
        clubs("caf-champions-league", "CAF Champions League", Confederation.CAF)
        clubs("afc-champions-league", "AFC Champions League", Confederation.AFC)
        clubs("ofc-champions-league", "OFC Champions League", Confederation.OFC)
        add(
            InternationalTournamentDefinition(
                id = "fifa-intercontinental-cup",
                name = "FIFA Intercontinental Cup",
                scope = TournamentScope.CLUBS,
                kind = GlobalTournamentKind.INTERCONTINENTAL_CLUB_CUP,
                organizerId = "FIFA",
                worldRegion = null,
                confederation = null,
                cycleYears = 1,
                anchorYear = 2024,
                cycleStartYearOffset = 0,
                eventMonth = 12,
                rulesVersion = "fifa-intercontinental-cup-rules-v1"
            )
        )
        add(
            InternationalTournamentDefinition(
                id = "fifa-club-world-cup",
                name = "FIFA Club World Cup",
                scope = TournamentScope.CLUBS,
                kind = GlobalTournamentKind.CLUB_WORLD_CUP,
                organizerId = "FIFA",
                worldRegion = null,
                confederation = null,
                cycleYears = 4,
                anchorYear = 2025,
                cycleStartYearOffset = -3,
                eventMonth = 6,
                rulesVersion = "fifa-club-world-cup-rules-v1"
            )
        )
    }

    val qualificationRoutes: List<QualificationRoute> = buildList {
        fun route(id: String, source: String, target: String, ruleId: String) {
            add(QualificationRoute(id, source, target, ruleId))
        }

        route(
            "uefa-euro-direct-qualification",
            "uefa-euro-qualifiers",
            "uefa-euro",
            "uefa-euro-qualifier-standings-v1"
        )
        route(
            "uefa-nations-league-to-euro-playoffs",
            "uefa-nations-league",
            "uefa-euro-playoffs",
            "uefa-nations-league-best-unqualified-v1"
        )
        route(
            "uefa-euro-playoffs-to-euro",
            "uefa-euro-playoffs",
            "uefa-euro",
            "uefa-euro-playoff-winners-v1"
        )
        route(
            "concacaf-gold-cup-qualification",
            "concacaf-gold-cup-qualifiers",
            "concacaf-gold-cup",
            "concacaf-gold-cup-qualifier-rules-v1"
        )
        route(
            "caf-afcon-qualification",
            "caf-afcon-qualifiers",
            "caf-afcon",
            "caf-afcon-qualifier-rules-v1"
        )
        route(
            "afc-asian-cup-qualification",
            "afc-asian-cup-qualifiers",
            "afc-asian-cup",
            "afc-asian-cup-qualifier-rules-v1"
        )
        route(
            "ofc-nations-cup-qualification",
            "ofc-nations-cup-qualifiers",
            "ofc-nations-cup",
            "ofc-nations-cup-qualifier-rules-v1"
        )
        route(
            "uefa-world-cup-direct-qualification",
            "uefa-world-cup-qualifiers",
            "fifa-world-cup",
            "uefa-world-cup-qualifier-standings-v1"
        )
        route(
            "uefa-nations-league-to-world-cup-playoffs",
            "uefa-nations-league",
            "fifa-world-cup-playoffs",
            "uefa-nations-league-best-unqualified-v1"
        )
        route(
            "world-cup-playoffs-to-world-cup",
            "fifa-world-cup-playoffs",
            "fifa-world-cup",
            "fifa-playoff-winners-v1"
        )
        listOf("uefa", "conmebol", "concacaf", "caf", "afc", "ofc").forEach { confederation ->
            route(
                "$confederation-world-cup-qualification",
                "$confederation-world-cup-qualifiers",
                "fifa-world-cup",
                "$confederation-world-cup-qualifier-rules-v1"
            )
            route(
                "$confederation-world-cup-playoff-qualification",
                "$confederation-world-cup-qualifiers",
                "fifa-world-cup-playoffs",
                "$confederation-world-cup-playoff-qualifier-rules-v1"
            )
        }
    }

    fun validate() {
        require(definitions.map { it.id }.distinct().size == definitions.size) {
            "Tournament ids must be unique."
        }
        val definitionsById = definitions.associateBy { it.id }
        require(qualificationRoutes.map { it.id }.distinct().size == qualificationRoutes.size) {
            "Qualification route ids must be unique."
        }
        qualificationRoutes.forEach { route ->
            val source = requireNotNull(definitionsById[route.sourceTournamentId]) {
                "Qualification source does not exist: ${route.sourceTournamentId}."
            }
            val target = requireNotNull(definitionsById[route.targetTournamentId]) {
                "Qualification target does not exist: ${route.targetTournamentId}."
            }
            require(source.scope == target.scope) {
                "A qualification route cannot mix clubs and national teams."
            }
        }
    }
}
