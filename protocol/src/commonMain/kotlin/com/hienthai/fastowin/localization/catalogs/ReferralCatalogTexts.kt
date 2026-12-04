package com.hienthai.fastowin.localization.catalogs

import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.TextKey

/** Copy for friend invites with rewards (issue #187). */
internal fun referralTexts(language: AppLanguage): Map<TextKey, String> = if (language == AppLanguage.VIETNAMESE) mapOf(
    TextKey.ReferralRewardTitle to "Thưởng mời bạn bè",
    TextKey.ReferralRewardGoldMessage to "Bạn nhận {gold} Vàng từ lời mời bạn bè.",
    TextKey.ReferralRewardGemsMessage to "Bạn nhận {gems} Gem từ lời mời bạn bè.",
    TextKey.ReferralRewardGoldGemsMessage to "Bạn nhận {gold} Vàng và {gems} Gem từ lời mời bạn bè.",
    TextKey.ReferralWalletSource to "Mời bạn bè"
) else mapOf(
    TextKey.ReferralRewardTitle to "Friend invite reward",
    TextKey.ReferralRewardGoldMessage to "You received {gold} Gold from a friend invite.",
    TextKey.ReferralRewardGemsMessage to "You received {gems} Gems from a friend invite.",
    TextKey.ReferralRewardGoldGemsMessage to "You received {gold} Gold and {gems} Gems from a friend invite.",
    TextKey.ReferralWalletSource to "Friend invite"
)
