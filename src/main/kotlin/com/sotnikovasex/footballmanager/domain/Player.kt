package com.sotnikovasex.footballmanager.domain

enum class Position {
    GK, CB, LB, RB, LWB, RWB, CDM, CM, CAM, LM, RM, LW, RW, CF, ST
}
data class PlayerSkills(
    val acceleration: Int,
    val sprintSpeed: Int,
    val positioning: Int,
    val finishing: Int,
    val shotPower: Int,
    val longShots: Int,
    val volleys: Int,
    val penalties: Int,
    val vision: Int,
    val crossing: Int,
    val freeKickAccuracy: Int,
    val shortPassing: Int,
    val longPassing: Int,
    val curve: Int,
    val agility: Int,
    val balance: Int,
    val reactions: Int,
    val ballControl: Int,
    val dribbling: Int,
    val interceptions: Int,
    val headingAccuracy: Int,
    val marking: Int,
    val standingTackle: Int,
    val slidingTackle: Int,
    val jumping: Int,
    val stamina: Int,
    val strength: Int,
    val aggression: Int,
    val gkDiving: Int,
    val gkHandling: Int,
    val gkKicking: Int,
    val gkPositioning: Int,
    val gkReflexes: Int
) {
    init {
        require(all().all { it in 0..99 }) { "Player skills must be between 0 and 99." }
    }

    fun all(): IntArray = intArrayOf(
        acceleration, sprintSpeed, positioning, finishing, shotPower, longShots, volleys, penalties,
        vision, crossing, freeKickAccuracy, shortPassing, longPassing, curve, agility, balance,
        reactions, ballControl, dribbling, interceptions, headingAccuracy, marking, standingTackle,
        slidingTackle, jumping, stamina, strength, aggression, gkDiving, gkHandling, gkKicking,
        gkPositioning, gkReflexes
    )
}

enum class Specialty {
    ACROBAT, AERIAL_THREAT, CLINICAL_FINISHER, COMPLETE_DEFENDER, COMPLETE_MIDFIELDER,
    DISTANCE_SHOOTER, DRIBBLER, ENGINE, FK_SPECIALIST, PLAYMAKER, POACHER, SPEEDSTER,
    STRENGTH, TACTICIAN, TIRELESS_RUNNER
}

enum class Trait {
    FLAIR, LEADERSHIP, LONG_THROW_IN, OUTSIDE_FOOT_SHOT, POWER_FREE_KICK,
    TEAM_PLAYER, CHIP_SHOT, EARLY_CROSSER, GK_LONG_THROW
}

data class Player(
    val id: String,
    val name: String,
    val position: Position,
    val skills: PlayerSkills,
    val traits: Set<Trait> = emptySet(),
    val condition: PlayerCondition = PlayerCondition()
) {
    init {
        require(id.isNotBlank()) { "Player id must not be blank." }
        require(name.isNotBlank()) { "Player name must not be blank." }
    }

    val specialties: Set<Specialty>
        get() = SpecialtyCatalog.derive(position, skills)
}

object SpecialtyCatalog {
    fun derive(position: Position, s: PlayerSkills): Set<Specialty> = buildSet {
        if (s.agility >= 80 && s.balance >= 80 && s.jumping >= 75) add(Specialty.ACROBAT)
        if (s.headingAccuracy >= 80 && s.jumping >= 80 && s.strength >= 75) add(Specialty.AERIAL_THREAT)
        if (s.finishing >= 85 && s.positioning >= 80 && s.reactions >= 80) add(Specialty.CLINICAL_FINISHER)
        if (position in setOf(Position.CB, Position.LB, Position.RB, Position.LWB, Position.RWB) &&
            s.marking >= 78 && s.standingTackle >= 78 && s.slidingTackle >= 75
        ) add(Specialty.COMPLETE_DEFENDER)
        if (position in setOf(Position.CDM, Position.CM, Position.CAM) &&
            s.shortPassing >= 78 && s.longPassing >= 75 && s.vision >= 78 && s.stamina >= 75
        ) add(Specialty.COMPLETE_MIDFIELDER)
        if (s.longShots >= 82 && s.shotPower >= 82 && s.curve >= 72) add(Specialty.DISTANCE_SHOOTER)
        if (s.dribbling >= 84 && s.ballControl >= 82 && s.agility >= 78) add(Specialty.DRIBBLER)
        if (s.stamina >= 86 && s.shortPassing >= 75 && s.aggression >= 65) add(Specialty.ENGINE)
        if (s.freeKickAccuracy >= 84 && s.curve >= 78) add(Specialty.FK_SPECIALIST)
        if (s.vision >= 84 && s.shortPassing >= 82 && s.longPassing >= 78) add(Specialty.PLAYMAKER)
        if (position in setOf(Position.CF, Position.ST) &&
            s.positioning >= 84 && s.finishing >= 82 && s.reactions >= 78
        ) add(Specialty.POACHER)
        if (s.acceleration >= 86 && s.sprintSpeed >= 86 && s.agility >= 75) add(Specialty.SPEEDSTER)
        if (s.strength >= 86 && s.aggression >= 78 && s.balance >= 72) add(Specialty.STRENGTH)
        if (s.interceptions >= 82 && s.marking >= 80 && s.reactions >= 78) add(Specialty.TACTICIAN)
        if (s.stamina >= 90 && s.acceleration >= 75) add(Specialty.TIRELESS_RUNNER)
    }
}
