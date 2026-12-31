package com.sotnikovasex.footballmanager.domain

enum class QualificationSelection {
    RANKED_PLACES,
    BEST_UNQUALIFIED,
    PLAYOFF_WINNERS
}

data class QualificationPolicy(
    val ruleId: String,
    val version: String,
    val selection: QualificationSelection,
    val slots: Int
) {
    init {
        require(ruleId.isNotBlank()) { "Qualification rule id must not be blank." }
        require(version.isNotBlank()) { "Qualification policy version must not be blank." }
        require(slots > 0) { "Qualification slots must be positive." }
    }
}

data class QualificationSourceSnapshot(
    val tournamentId: String,
    val eventYear: Int,
    val completed: Boolean,
    val rankedParticipantIds: List<String>,
    val scope: TournamentScope
) {
    init {
        require(tournamentId.isNotBlank()) { "Source tournament id must not be blank." }
        require(eventYear > 0) { "Source event year must be positive." }
        require(rankedParticipantIds.none(String::isBlank)) {
            "Ranked participant ids must not be blank."
        }
        require(rankedParticipantIds.distinct().size == rankedParticipantIds.size) {
            "Ranked participant ids must be unique."
        }
    }
}

data class QualificationSnapshot(
    val routeId: String,
    val policyVersion: String,
    val sourceTournamentId: String,
    val sourceEventYear: Int,
    val targetTournamentId: String,
    val targetEventYear: Int,
    val entries: List<TournamentEntry>
) {
    init {
        require(routeId.isNotBlank()) { "Qualification route id must not be blank." }
        require(policyVersion.isNotBlank()) { "Qualification policy version must not be blank." }
        require(sourceTournamentId.isNotBlank() && targetTournamentId.isNotBlank()) {
            "Qualification tournament ids must not be blank."
        }
        require(sourceEventYear > 0 && targetEventYear > 0) {
            "Qualification years must be positive."
        }
        require(entries.map { it.participantId }.distinct().size == entries.size) {
            "Qualified participants must be unique."
        }
        require(entries.all { it.qualificationRouteId == routeId }) {
            "Every qualification entry must identify the route that qualified it."
        }
    }
}

data class QualificationOutcome(
    val targetEdition: TournamentEdition,
    val snapshot: QualificationSnapshot
)

object QualificationService {
    fun apply(
        route: QualificationRoute,
        policy: QualificationPolicy,
        source: QualificationSourceSnapshot,
        target: TournamentEdition,
        alreadyQualifiedParticipantIds: Set<String> = emptySet(),
        playoffWinnerIds: List<String> = emptyList()
    ): QualificationOutcome {
        require(route.ruleId == policy.ruleId) {
            "Qualification policy does not match the route."
        }
        require(route.slots == null || policy.slots <= route.slots) {
            "Qualification policy exceeds the route's slot limit."
        }
        require(source.completed) { "Qualification source tournament is not complete." }
        require(source.tournamentId == route.sourceTournamentId) {
            "Qualification source snapshot belongs to another tournament."
        }
        require(target.tournamentId == route.targetTournamentId) {
            "Target edition belongs to another tournament."
        }
        require(target.status in setOf(TournamentEditionStatus.PLANNED, TournamentEditionStatus.QUALIFYING)) {
            "Qualification entries cannot be changed after a tournament starts."
        }
        require(target.eventYear >= source.eventYear) {
            "Target tournament cannot take place before its qualification source."
        }
        require(target.scope == source.scope) {
            "Qualification cannot mix clubs and national teams."
        }
        require(alreadyQualifiedParticipantIds.none(String::isBlank)) {
            "Already-qualified participant ids must not be blank."
        }
        require(playoffWinnerIds.none(String::isBlank) &&
            playoffWinnerIds.distinct().size == playoffWinnerIds.size
        ) { "Playoff winner ids must be nonblank and unique." }
        require(
            policy.selection == QualificationSelection.PLAYOFF_WINNERS || playoffWinnerIds.isEmpty()
        ) { "Playoff winners can only be used by a playoff qualification policy." }
        require(playoffWinnerIds.size <= policy.slots) {
            "Playoff winners exceed the qualification slot limit."
        }
        require(source.rankedParticipantIds.containsAll(alreadyQualifiedParticipantIds)) {
            "Already-qualified teams must appear in the source ranking."
        }
        val existingTargetEntries = target.entries.map { it.participantId }.toSet()
        require(playoffWinnerIds.all { it in source.rankedParticipantIds }) {
            "Every playoff winner must appear in the source participants."
        }
        val selected = when (policy.selection) {
            QualificationSelection.RANKED_PLACES ->
                source.rankedParticipantIds.take(policy.slots)
                    .filterNot { it in alreadyQualifiedParticipantIds }
            QualificationSelection.BEST_UNQUALIFIED ->
                source.rankedParticipantIds
                    .filterNot { it in alreadyQualifiedParticipantIds }
                    .take(policy.slots)
            QualificationSelection.PLAYOFF_WINNERS ->
                playoffWinnerIds.take(policy.slots)
        }.filterNot { it in existingTargetEntries }

        val newEntries = selected.mapIndexed { index, participantId ->
            TournamentEntry(
                participantId = participantId,
                scope = target.scope,
                qualificationRouteId = route.id,
                seed = (target.entries.maxOfOrNull { it.seed ?: 0 } ?: 0) + index + 1
            )
        }
        val updatedTarget = target.copy(entries = target.entries + newEntries)
        val routeEntries = updatedTarget.entries.filter { it.qualificationRouteId == route.id }
        val snapshot = QualificationSnapshot(
            routeId = route.id,
            policyVersion = policy.version,
            sourceTournamentId = source.tournamentId,
            sourceEventYear = source.eventYear,
            targetTournamentId = target.tournamentId,
            targetEventYear = target.eventYear,
            entries = routeEntries
        )
        return QualificationOutcome(updatedTarget, snapshot)
    }
}
