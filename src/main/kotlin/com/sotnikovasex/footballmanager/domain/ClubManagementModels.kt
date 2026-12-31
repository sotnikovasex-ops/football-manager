package com.sotnikovasex.footballmanager.domain

enum class StaffRole {
    HEAD_COACH,
    ASSISTANT_COACH,
    FITNESS_COACH,
    SCOUT,
    DOCTOR,
    CHIEF_EXECUTIVE
}

enum class FacilityType {
    TRAINING_GROUND,
    YOUTH_ACADEMY,
    MEDICAL_CENTER,
    STADIUM
}

data class ClubFinances(
    val balance: Long,
    val transferBudget: Long,
    val wageBudget: Long
) {
    init {
        require(balance >= 0) { "Club balance cannot be negative." }
        require(transferBudget >= 0) { "Transfer budget cannot be negative." }
        require(wageBudget >= 0) { "Wage budget cannot be negative." }
    }

    fun spendTransfer(amount: Long): ClubFinances {
        require(amount >= 0) { "Spend amount cannot be negative." }
        require(amount <= transferBudget) { "Transfer budget is insufficient." }
        require(amount <= balance) { "Club balance is insufficient." }
        return copy(
            balance = balance - amount,
            transferBudget = transferBudget - amount
        )
    }

    fun receiveTransfer(amount: Long): ClubFinances {
        require(amount >= 0) { "Transfer income cannot be negative." }
        return copy(
            balance = Math.addExact(balance, amount),
            transferBudget = Math.addExact(transferBudget, amount)
        )
    }
}

data class StaffMember(
    val id: String,
    val name: String,
    val role: StaffRole,
    val rating: Int
) {
    init {
        require(id.isNotBlank()) { "Staff id must not be blank." }
        require(name.isNotBlank()) { "Staff name must not be blank." }
        require(rating in 1..99) { "Staff rating must be between 1 and 99." }
    }
}

data class ClubFacility(
    val type: FacilityType,
    val level: Int
) {
    init {
        require(level in 1..5) { "Facility level must be between 1 and 5." }
    }

    fun upgrade(): ClubFacility {
        require(level < 5) { "Facility is already at maximum level." }
        return copy(level = level + 1)
    }
}

data class ClubManagementState(
    val clubId: String,
    val finances: ClubFinances,
    val staff: Set<StaffMember> = emptySet(),
    val facilities: Map<FacilityType, ClubFacility> = emptyMap()
) {
    init {
        require(clubId.isNotBlank()) { "Club id must not be blank." }
        require(staff.map { it.id }.distinct().size == staff.size) {
            "Staff ids must be unique."
        }
        require(facilities.keys.all { facilities[it] != null }) {
            "Facility entries must contain facility states."
        }
    }

    fun hire(member: StaffMember): ClubManagementState {
        require(staff.none { it.id == member.id }) { "Staff member is already hired." }
        return copy(staff = staff + member)
    }

    fun upgradeFacility(type: FacilityType): ClubManagementState {
        val facility = requireNotNull(facilities[type]) { "Facility is not built." }
        return copy(facilities = facilities + (type to facility.upgrade()))
    }
}
