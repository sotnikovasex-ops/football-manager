package com.sotnikovasex.footballmanager.app

enum class CareerRole {
    PLAYER,
    COACH,
    OWNER
}

data class DashboardAction(
    val id: String,
    val labelRu: String,
    val role: CareerRole
) {
    init {
        require(id.isNotBlank()) { "Action id must not be blank." }
        require(labelRu.isNotBlank()) { "Russian action label must not be blank." }
    }
}

data class DashboardState(
    val role: CareerRole,
    val titleRu: String,
    val actions: List<DashboardAction>
) {
    init {
        require(titleRu.isNotBlank()) { "Russian dashboard title must not be blank." }
        require(actions.map { it.id }.distinct().size == actions.size) {
            "Dashboard action ids must be unique."
        }
        require(actions.all { it.role == role }) {
            "A dashboard action must belong to the active role."
        }
    }
}

object DashboardCatalog {
    private val player = DashboardState(
        CareerRole.PLAYER,
        "Игрок",
        listOf(
            DashboardAction("training", "Тренировка", CareerRole.PLAYER),
            DashboardAction("match", "Матч", CareerRole.PLAYER),
            DashboardAction("career", "Карьера", CareerRole.PLAYER)
        )
    )

    private val coach = DashboardState(
        CareerRole.COACH,
        "Тренер",
        listOf(
            DashboardAction("training", "Тренировка", CareerRole.COACH),
            DashboardAction("tactics", "Тактика", CareerRole.COACH),
            DashboardAction("lineup", "Состав", CareerRole.COACH),
            DashboardAction("contract", "Контракт", CareerRole.COACH)
        )
    )

    private val owner = DashboardState(
        CareerRole.OWNER,
        "Владелец",
        listOf(
            DashboardAction("clubs", "Клубы", CareerRole.OWNER),
            DashboardAction("finances", "Финансы", CareerRole.OWNER),
            DashboardAction("staff", "Персонал", CareerRole.OWNER),
            DashboardAction("facilities", "База", CareerRole.OWNER)
        )
    )

    fun state(role: CareerRole): DashboardState = when (role) {
        CareerRole.PLAYER -> player
        CareerRole.COACH -> coach
        CareerRole.OWNER -> owner
    }
}
