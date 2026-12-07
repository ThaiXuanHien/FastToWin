package com.hienthai.fastowin.localization

import com.hienthai.fastowin.protocol.*
import kotlin.test.*

class MissionPresentationTest {
    @Test fun `admin targets and explicit accuracy and clan streak render in every language`() {
        for(language in AppLanguage.entries) {
            val l=LocalizationService(language)
            val accuracy=MissionInstanceView("id","CUSTOM",MissionScope.PERSONAL,MissionAction.ACCURACY,MissionCadence.DAILY,MissionDifficulty.NORMAL,"2026-10-24","2026-10-25",27,3,3,MissionReward(),MissionClaimState.IN_PROGRESS,"MissionActionACCURACY",mapOf("target" to "27","accuracy" to "87"),MatchType.RANKED,87)
            assertTrue(l.missionTitle(accuracy).contains("27")); assertTrue(l.missionTitle(accuracy).contains("87")); assertFalse(l.missionTitle(accuracy).contains("{"))
            val streak=accuracy.copy(scope=MissionScope.CLAN,action=MissionAction.WIN_STREAK,titleKey="MissionClanStreak",titleArguments=mapOf("target" to "27","streak" to "9"),accuracyPercent=null,streakThreshold=9)
            assertTrue(l.missionTitle(streak).contains("27")); assertTrue(l.missionTitle(streak).contains("9"))
        }
    }
    @Test fun `legacy dynamic title without arguments uses truthful snapshot fallback`() {
        val legacy=MissionSnapshot(code="CUSTOM",title="Reach 87% accuracy in 27 matches",progress=3,target=27,completed=false,rewardXp=0,rewardGold=0,titleKey="MissionActionACCURACY")
        val l=LocalizationService(AppLanguage.ENGLISH)
        assertEquals("Reach 87% accuracy in 27 matches",l.missionTitle(legacy))
    }
    @Test fun `legacy clan sentinel is ongoing without exposing a fabricated 1970 deadline`() {
        val legacy=MissionInstanceView("legacy-instance","LEGACY_CLAN_QUEST",MissionScope.CLAN,MissionAction.WIN,MissionCadence.WEEKLY,
            MissionDifficulty.NORMAL,"1970-01-01","1970-01-05",350,261,86,MissionReward(gold=5000),MissionClaimState.IN_PROGRESS,
            "MissionActionWIN",mapOf("target" to "350"),MatchType.RANKED)
        assertEquals("Ongoing clan mission",LocalizationService(AppLanguage.ENGLISH).missionPeriod(legacy))
        val regular=legacy.copy(code="CUSTOM",periodStart="2026-10-19",periodEndExclusive="2026-10-26")
        assertEquals("2026-10-19 → before 2026-10-26 · 00:00 Vietnam time (UTC+7)",
            LocalizationService(AppLanguage.ENGLISH).missionPeriod(regular))
    }
    @Test fun `imported clan wins keep ranked eligibility even when historical DTO omits match type`() {
        val legacy=MissionInstanceView("legacy-instance","LEGACY_CLAN_QUEST",MissionScope.CLAN,MissionAction.WIN,MissionCadence.WEEKLY,
            MissionDifficulty.NORMAL,"1970-01-01","1970-01-05",350,261,86,MissionReward(gold=5000),MissionClaimState.IN_PROGRESS,
            "MissionActionWIN",mapOf("target" to "350"))
        assertEquals(MatchType.RANKED,legacy.displayMatchType)
        assertNull(legacy.copy(code="CUSTOM").displayMatchType)
    }
    @Test fun `description is generated from action, match type and clan rules unless the admin overrides it`() {
        val win=MissionInstanceView("id","WIN3",MissionScope.PERSONAL,MissionAction.WIN,MissionCadence.DAILY,MissionDifficulty.NORMAL,"2026-12-05","2026-12-06",3,0,0,MissionReward(),MissionClaimState.IN_PROGRESS,"MissionActionWIN",mapOf("target" to "3"),MatchType.RANKED)
        val vi=LocalizationService(AppLanguage.VIETNAMESE); val en=LocalizationService(AppLanguage.ENGLISH)
        assertEquals("Thắng trận online. Không tính trận với máy. Chỉ tính trận Đấu hạng.",vi.missionDescription(win))
        assertEquals("Win online matches. Matches against bots do not count. Only ranked matches count.",en.missionDescription(win))
        assertEquals("Thắng trận online mà không chọn sai số nào.",vi.missionDescription(win.copy(action=MissionAction.PERFECT_WIN,matchType=null)))
        assertEquals("Một trận được tính khi tỉ lệ chọn đúng của bạn từ 80% trở lên.",vi.missionDescription(win.copy(action=MissionAction.ACCURACY,matchType=null,accuracyPercent=80)))
        assertTrue(vi.missionDescription(win.copy(scope=MissionScope.CLAN,matchType=null)).endsWith("mỗi thành viên tự nhận thưởng 1 lần."))
        assertEquals("Mỗi người tự thắng liên tiếp 4 trận (Đấu thường + Đấu hạng). Không cộng chuỗi của nhiều người.",
            vi.missionDescription(win.copy(scope=MissionScope.CLAN,action=MissionAction.WIN_STREAK,matchType=null,streakThreshold=4)))
        val custom=win.copy(descriptionVi="Câu riêng",descriptionEn=null)
        assertEquals("Câu riêng",vi.missionDescription(custom))
        assertEquals("Câu riêng",en.missionDescription(custom))
        assertEquals("Own line",en.missionDescription(custom.copy(descriptionEn="Own line")))
        for(language in AppLanguage.entries) for(action in MissionAction.entries) assertFalse(LocalizationService(language).missionDescription(win.copy(action=action)).contains("{"))
    }
}
