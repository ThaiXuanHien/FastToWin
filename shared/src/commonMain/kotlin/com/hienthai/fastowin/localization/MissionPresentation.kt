package com.hienthai.fastowin.localization

import com.hienthai.fastowin.protocol.*

fun LocalizationService.missionTitle(mission: MissionInstanceView): String {
    val key = TextKey.entries.firstOrNull { it.name == mission.titleKey }
        ?: TextKey.entries.firstOrNull { it.name == "MissionAction${mission.action.name}" }
        ?: return mission.code
    val arguments = mission.titleArguments.toMutableMap().apply {
        // PLAY_TIME targets are seconds; players read minutes.
        put("target", (if (mission.action == MissionAction.PLAY_TIME) mission.target / 60 else mission.target).toString())
        mission.accuracyPercent?.let { put("accuracy", it.toString()) }
        mission.streakThreshold?.let { put("streak", it.toString()) }
    }
    return runCatching { text(key, arguments) }.getOrElse { mission.code }
}

/**
 * Dòng mô tả dưới tiêu đề nhiệm vụ (#196): câu admin ghi đè theo ngôn ngữ nếu có, nếu không thì tự sinh
 * theo loại hành động + điều kiện (loại trận, % chính xác, mốc chuỗi) + cách tính của nhiệm vụ bang.
 */
fun LocalizationService.missionDescription(mission: MissionInstanceView): String {
    val override = when (language) {
        AppLanguage.VIETNAMESE -> mission.descriptionVi
        else -> mission.descriptionEn ?: mission.descriptionVi
    }?.trim()?.takeIf(String::isNotEmpty)
    if (override != null) return override
    val clanStreak = mission.scope == MissionScope.CLAN && mission.action == MissionAction.WIN_STREAK
    val parts = buildList {
        if (clanStreak) {
            add(text(TextKey.MissionDescClanStreak, mapOf("streak" to (mission.streakThreshold ?: mission.target))))
        } else {
            add(text(missionDescriptionKey(mission.action), mapOf("accuracy" to (mission.accuracyPercent ?: 90))))
            if (mission.action in MATCH_TYPE_ACTIONS) when (mission.displayMatchType) {
                MatchType.RANKED -> add(text(TextKey.MissionDescOnlyRanked))
                MatchType.CASUAL -> add(text(TextKey.MissionDescOnlyCasual))
                else -> Unit
            }
            if (mission.scope == MissionScope.CLAN) add(text(TextKey.MissionDescClanShared))
        }
    }
    return parts.joinToString(" ")
}

private val MATCH_TYPE_ACTIONS = setOf(MissionAction.PLAY, MissionAction.WIN, MissionAction.CORRECT, MissionAction.ACCURACY, MissionAction.PERFECT_WIN)

private fun missionDescriptionKey(action: MissionAction): TextKey = when (action) {
    MissionAction.PLAY -> TextKey.MissionDescPLAY
    MissionAction.WIN -> TextKey.MissionDescWIN
    MissionAction.CORRECT -> TextKey.MissionDescCORRECT
    MissionAction.ACCURACY -> TextKey.MissionDescACCURACY
    MissionAction.PERFECT_WIN -> TextKey.MissionDescPERFECT_WIN
    MissionAction.WIN_STREAK -> TextKey.MissionDescWIN_STREAK
    MissionAction.CHECK_IN -> TextKey.MissionDescCHECK_IN
    MissionAction.DONATE_GOLD -> TextKey.MissionDescDONATE_GOLD
    MissionAction.DONATE_GEMS -> TextKey.MissionDescDONATE_GEMS
    MissionAction.WATCH_AD -> TextKey.MissionDescWATCH_AD
    MissionAction.PLAY_TIME -> TextKey.MissionDescPLAY_TIME
}

fun LocalizationService.missionPeriod(mission: MissionInstanceView): String =
    if (mission.isImportedClanMission && mission.periodStart == "1970-01-01") text(TextKey.MissionOngoingClan)
    else text(TextKey.MissionPeriodRange, mapOf("start" to mission.periodStart, "end" to mission.periodEndExclusive))

// Historical imports omit this metadata; the reserved legacy source only records ranked wins.
val MissionInstanceView.displayMatchType: MatchType?
    get() = matchType ?: if (isImportedClanMission) MatchType.RANKED else null
private val MissionInstanceView.isImportedClanMission: Boolean
    get() = scope == MissionScope.CLAN && code == "LEGACY_CLAN_QUEST"
