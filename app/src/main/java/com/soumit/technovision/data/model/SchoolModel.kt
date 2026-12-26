package com.soumit.technovision.data.model

data class SchoolModel(
    val id: String = "",
    val name: String = "",
    val board: String = "",
    val sessionCycle: String = SessionCycle.APR_MAR.name,
    val currentSessionYear: String = "",
    val isActive: Boolean = true,
    val updatedAt: Long = 0L
) {
    val cycleEnum: SessionCycle
        get() = SessionCycle.entries.firstOrNull { it.name == sessionCycle } ?: SessionCycle.APR_MAR

    fun isEndingSoon(currentMonth1Based: Int): Boolean = when (cycleEnum) {
        SessionCycle.JAN_DEC -> currentMonth1Based == 12 || currentMonth1Based == 1
        SessionCycle.APR_MAR -> currentMonth1Based == 3 || currentMonth1Based == 4
    }
}

fun SessionCycle.defaultNextSessionYear(currentYear: Int, currentMonth1Based: Int = 12): String =
    if (this == SessionCycle.JAN_DEC) {
        if (currentMonth1Based <= 3) "$currentYear" else "${currentYear + 1}"
    } else {
        if (currentMonth1Based <= 6) {
            "$currentYear-${(currentYear + 1) % 100}"
        } else {
            "${currentYear + 1}-${(currentYear + 2) % 100}"
        }
    }

val DEFAULT_SCHOOLS: List<SchoolModel> = listOf(
    // Jan – Dec cycle
    SchoolModel(id = "mc_william_high_school_hs", name = "Mc William High School (HS)", sessionCycle = SessionCycle.JAN_DEC.name),
    SchoolModel(id = "balika_siksha_mandir_hs", name = "Balika Siksha Mandir (HS)", sessionCycle = SessionCycle.JAN_DEC.name),
    SchoolModel(id = "alipurduar_girls_high_school", name = "Alipurduar Girls High School", sessionCycle = SessionCycle.JAN_DEC.name),
    SchoolModel(id = "gobinda_high_school_hs", name = "Gobinda High School (HS)", sessionCycle = SessionCycle.JAN_DEC.name),
    SchoolModel(id = "newtown_girls_high_school", name = "Newtown Girls High School", sessionCycle = SessionCycle.JAN_DEC.name),
    SchoolModel(id = "sukanta_high_school", name = "Sukanta High School", sessionCycle = SessionCycle.JAN_DEC.name),
    // Apr – Mar cycle
    SchoolModel(id = "railway_higher_secondary_school", name = "Railway Higher Secondary School", sessionCycle = SessionCycle.APR_MAR.name),
    SchoolModel(id = "kendriya_vidyalaya", name = "Kendriya Vidyalaya", sessionCycle = SessionCycle.APR_MAR.name),
    SchoolModel(id = "st_xaviers_school", name = "St. Xavier's School", sessionCycle = SessionCycle.APR_MAR.name),
    SchoolModel(id = "stepping_stone_model_school", name = "Stepping Stone Model School", sessionCycle = SessionCycle.APR_MAR.name),
    SchoolModel(id = "little_flowers_english_school", name = "Little Flowers English School", sessionCycle = SessionCycle.APR_MAR.name),
    SchoolModel(id = "techno_india_group_public_school", name = "Techno India Group Public School", sessionCycle = SessionCycle.APR_MAR.name)
)

fun resolveSchoolByName(name: String): SchoolModel? =
    DEFAULT_SCHOOLS.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }

fun resolveSchoolById(id: String): SchoolModel? =
    DEFAULT_SCHOOLS.firstOrNull { it.id == id.trim() }
