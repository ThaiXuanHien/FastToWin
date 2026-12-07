package com.hienthai.fastowin.localization.catalogs

import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.TextKey

/** Copy for the "Thần Tài" achievement, frame and title (issue #193). */
internal fun godOfWealthTexts(language: AppLanguage): Map<TextKey, String> = if (language == AppLanguage.VIETNAMESE) mapOf(
    TextKey.AchievementGoldEarned100000Title to "Thần Tài",
    TextKey.AchievementGoldEarned100000Description to "Kiếm tổng cộng 100.000 Vàng trong game (trận đấu, nhiệm vụ, quà…). Không tính Vàng mua hay đổi.",
    TextKey.FrameGodOfWealthName to "Thần Tài",
    TextKey.FrameGodOfWealthUnlockDescription to "Kiếm tổng cộng 100.000 Vàng trong game.",
    TextKey.TitleGodOfWealthName to "Thần Tài",
    TextKey.TitleGodOfWealthUnlockDescription to "Kiếm tổng cộng 100.000 Vàng trong game.",
    TextKey.GodOfWealthUnlockedTitle to "MỞ KHOÁ THẦN TÀI!",
    TextKey.GodOfWealthUnlockedBody to "Bạn đã kiếm được 100.000 Vàng. Nhận danh hiệu và khung avatar mới:",
    TextKey.GodOfWealthFrameChip to "Khung",
    TextKey.WearNowCaps to "ĐEO NGAY",
    TextKey.GodOfWealthTitleChipLabel to "Danh hiệu",
    TextKey.GodOfWealthFrameNameChip to "Khung Thần Tài",
) else mapOf(
    TextKey.AchievementGoldEarned100000Title to "God of Wealth",
    TextKey.AchievementGoldEarned100000Description to "Earn 100,000 Gold in total in the game (matches, missions, gifts…). Bought or exchanged Gold does not count.",
    TextKey.FrameGodOfWealthName to "God of Wealth",
    TextKey.FrameGodOfWealthUnlockDescription to "Earn 100,000 Gold in total in the game.",
    TextKey.TitleGodOfWealthName to "God of Wealth",
    TextKey.TitleGodOfWealthUnlockDescription to "Earn 100,000 Gold in total in the game.",
    TextKey.GodOfWealthUnlockedTitle to "GOD OF WEALTH!",
    TextKey.GodOfWealthUnlockedBody to "You have earned 100,000 Gold. Your new title and avatar frame:",
    TextKey.GodOfWealthFrameChip to "Frame",
    TextKey.WearNowCaps to "WEAR NOW",
    TextKey.GodOfWealthTitleChipLabel to "Title",
    TextKey.GodOfWealthFrameNameChip to "God of Wealth frame",
)
