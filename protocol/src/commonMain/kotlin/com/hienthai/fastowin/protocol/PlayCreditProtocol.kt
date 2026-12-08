package com.hienthai.fastowin.protocol

import kotlinx.serialization.Serializable

@Serializable
data class PlayCreditOffer(val id: String, val gems: Int, val plays: Int)

/** Gem packs the app offers: 2 Gems buy one ranked play. */
val PLAY_CREDIT_OFFERS = listOf(
    PlayCreditOffer("plays_5_g10", 10, 5),
    PlayCreditOffer("plays_15_g30", 30, 15),
    PlayCreditOffer("plays_30_g60", 60, 30)
)

/** Packs shown by apps up to 1.0.31. The server still accepts them at the price those apps displayed. */
val LEGACY_PLAY_CREDIT_OFFERS = listOf(PlayCreditOffer("plays_5", 20, 5), PlayCreditOffer("plays_15", 50, 15))

fun playCreditOffer(id: String): PlayCreditOffer? = (PLAY_CREDIT_OFFERS + LEGACY_PLAY_CREDIT_OFFERS).firstOrNull { it.id == id }

@Serializable
data class PlayCreditExchangeRequest(val offerId: String, val requestId: String)

@Serializable
data class GiftCodeRedeemRequest(val code: String)

@Serializable
data class GiftCodeReward(val gold: Int = 0, val xp: Int = 0, val gems: Int = 0, val plays: Int = 0)

@Serializable
data class GiftCodeRedeemResult(val reward: GiftCodeReward)
