package com.hienthai.fastowin.server.luckywheel

import com.hienthai.fastowin.protocol.LuckyWheelDefinition
import com.hienthai.fastowin.protocol.LuckyWheelRewardKind
import com.hienthai.fastowin.protocol.LuckyWheelSlot
import java.util.Random
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The wheel the owner approved in #189 (weights in basis points). */
internal fun approvedWheel(adSpinsPerDay: Int = 3, frameId: String = "frame_lightning", titleId: String = "title_first_battle") = LuckyWheelDefinition(
    slots = listOf(
        LuckyWheelSlot(LuckyWheelRewardKind.GOLD, 3600, amount = 100),
        LuckyWheelSlot(LuckyWheelRewardKind.XP, 2000, amount = 25),
        LuckyWheelSlot(LuckyWheelRewardKind.GEMS, 500, amount = 1),
        LuckyWheelSlot(LuckyWheelRewardKind.PLAYS, 1500, amount = 2),
        LuckyWheelSlot(LuckyWheelRewardKind.XP, 1200, amount = 50),
        LuckyWheelSlot(LuckyWheelRewardKind.GOLD, 900, amount = 500),
        LuckyWheelSlot(LuckyWheelRewardKind.GEMS, 150, amount = 5),
        LuckyWheelSlot(LuckyWheelRewardKind.COSMETIC, 150, frameId = frameId, titleId = titleId, duplicateGems = 10)
    ),
    adSpinsPerDay = adSpinsPerDay
)

class LuckyWheelRulesTest {
    @Test fun `approved wheel is valid`() {
        assertEquals(emptyList(), LuckyWheelRules.validate(approvedWheel()))
    }

    @Test fun `validation reports slot count, total, amounts and unknown cosmetics`() {
        val wheel = approvedWheel()
        assertTrue(LuckyWheelRules.validate(wheel.copy(slots = wheel.slots.drop(1))).any { "8 ô" in it })
        val badTotal = wheel.copy(slots = wheel.slots.mapIndexed { i, s -> if (i == 0) s.copy(weight = 3500) else s })
        assertTrue(LuckyWheelRules.validate(badTotal).any { "99%" in it }, LuckyWheelRules.validate(badTotal).toString())
        val zeroGold = wheel.copy(slots = wheel.slots.mapIndexed { i, s -> if (i == 0) s.copy(amount = 0) else s })
        assertTrue(LuckyWheelRules.validate(zeroGold).any { it.startsWith("Ô 1") })
        val emptyCosmetic = wheel.copy(slots = wheel.slots.mapIndexed { i, s -> if (i == 7) s.copy(frameId = null, titleId = null) else s })
        assertTrue(LuckyWheelRules.validate(emptyCosmetic).any { it.startsWith("Ô 8") })
        val goldWithFrame = wheel.copy(slots = wheel.slots.mapIndexed { i, s -> if (i == 0) s.copy(frameId = "frame_lightning") else s })
        assertTrue(LuckyWheelRules.validate(goldWithFrame).any { it.startsWith("Ô 1") })
        assertTrue(LuckyWheelRules.validate(wheel, frameExists = { false }).any { "frame_lightning" in it })
        assertTrue(LuckyWheelRules.validate(wheel, titleExists = { false }).any { "title_first_battle" in it })
        assertTrue(LuckyWheelRules.validate(wheel.copy(adSpinsPerDay = 11)).isNotEmpty())
    }

    @Test fun `percent formats basis points the Vietnamese way`() {
        assertEquals("36%", LuckyWheelRules.percent(3600))
        assertEquals("1,5%", LuckyWheelRules.percent(150))
        assertEquals("0,05%", LuckyWheelRules.percent(5))
    }

    @Test fun `pick maps the roll onto cumulative weights`() {
        val slots = approvedWheel().slots
        fun roll(value: Int) = LuckyWheelRules.pick(slots, object : Random() { override fun nextInt(bound: Int) = value })
        assertEquals(0, roll(0)); assertEquals(0, roll(3599)); assertEquals(1, roll(3600))
        assertEquals(6, roll(9700)); assertEquals(7, roll(9850)); assertEquals(7, roll(9999))
    }

    @Test fun `draws follow the published rates`() {
        val slots = approvedWheel().slots
        val random = Random(189)
        val draws = 400_000
        val counts = IntArray(slots.size)
        repeat(draws) { counts[LuckyWheelRules.pick(slots, random)]++ }
        slots.forEachIndexed { i, slot ->
            val expected = slot.weight / 10_000.0
            val actual = counts[i].toDouble() / draws
            // 5 standard deviations of a binomial share: fails only on a real bias.
            val tolerance = 5 * Math.sqrt(expected * (1 - expected) / draws)
            assertTrue(abs(actual - expected) < tolerance, "slot $i: expected $expected, got $actual")
        }
    }
}
