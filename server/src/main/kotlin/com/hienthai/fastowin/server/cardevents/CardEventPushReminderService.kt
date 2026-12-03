package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.LocalizationService
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.protocol.CardEventDefinition
import com.hienthai.fastowin.server.LocalizedPushContent
import com.hienthai.fastowin.server.MAX_PUSH_BATCH
import com.hienthai.fastowin.server.PlayerProfileRepository
import com.hienthai.fastowin.server.PushDeliveryStatus
import com.hienthai.fastowin.server.PushNotificationService
import com.hienthai.fastowin.server.PushReminderService
import com.hienthai.fastowin.server.PushRequest
import com.hienthai.fastowin.server.resolveNotificationLanguage
import kotlinx.coroutines.delay
import java.time.Clock
import java.time.ZoneId

/** The three card event pushes (#173), each sent at most once per player and event. */
enum class CardEventPushKind(val keySuffix: String) {
    /** The event has started: every opted-in registered player. */
    STARTED("started"),
    /** Under 24 hours of drops left: players who hold some but not all cards. */
    ENDING("ending"),
    /** Under 24 hours to claim, after drops ended: players with a reached milestone unclaimed. */
    CLAIM_ENDING("claim-ending")
}

internal data class CardEventPushTarget(val playerId: String, val fcmToken: String, val languageTag: String?, val owned: Int)

internal const val CARD_EVENT_PUSH_WINDOW_MILLIS = 24L * 60 * 60 * 1000

/**
 * Which pushes are due at [now]. Each window lasts up to 24 hours so a push that falls in the
 * night (every Noel boundary is at midnight) still goes out once the quiet hours end.
 */
internal fun dueCardEventPushes(definition: CardEventDefinition, now: Long): List<CardEventPushKind> = buildList {
    if (!definition.pushEnabled) return@buildList
    val start = definition.startsAtEpochMillis
    val end = definition.endsAtEpochMillis
    val claimEnd = definition.claimEndsAtEpochMillis
    if (now >= start && now < minOf(end, start + CARD_EVENT_PUSH_WINDOW_MILLIS)) add(CardEventPushKind.STARTED)
    if (now >= maxOf(start, end - CARD_EVENT_PUSH_WINDOW_MILLIS) && now < end) add(CardEventPushKind.ENDING)
    if (claimEnd > end && now >= maxOf(end, claimEnd - CARD_EVENT_PUSH_WINDOW_MILLIS) && now < claimEnd) add(CardEventPushKind.CLAIM_ENDING)
}

internal fun cardEventPushKey(eventId: String, kind: CardEventPushKind) = "card-event:$eventId:${kind.keySuffix}"

/** Localised copy; the event name and theme come from the admin definition in the player's language. */
internal fun cardEventPushContent(
    definition: CardEventDefinition, kind: CardEventPushKind, language: AppLanguage, owned: Int
): LocalizedPushContent {
    val vietnamese = language == AppLanguage.VIETNAMESE
    val name = if (vietnamese) definition.nameVi else definition.nameEn
    val theme = (if (vietnamese) definition.themeVi else definition.themeEn).trim()
    val localization = LocalizationService(language)
    val cards = if (theme.isNotEmpty()) localization.text(TextKey.PushCardEventThemedCards, mapOf("theme" to theme))
    else localization.text(TextKey.PushCardEventGenericCards)
    val title = mapOf("event" to name)
    return when (kind) {
        CardEventPushKind.STARTED -> LocalizedPushContent(
            TextKey.PushCardEventStartedTitle, TextKey.PushCardEventStartedMessage, title, mapOf("cards" to cards))
        CardEventPushKind.ENDING -> LocalizedPushContent(
            TextKey.PushCardEventEndingTitle, TextKey.PushCardEventEndingMessage, title,
            mapOf("cards" to cards, "owned" to owned.toString(), "total" to definition.cards.size.toString()))
        CardEventPushKind.CLAIM_ENDING -> LocalizedPushContent(
            TextKey.PushCardEventClaimEndingTitle, TextKey.PushCardEventClaimEndingMessage, title)
    }
}

const val CARD_EVENT_PUSH_DESTINATION = "/card-event"

/**
 * Card event pushes on the shared 15-minute reminder tick: start, drops ending and claims ending.
 * Delivery keys in push_reminder_deliveries make each push once-only across restarts; nothing is
 * sent between [quietStartHour] and [quietEndHour] Vietnam time.
 */
class CardEventPushReminderService(
    private val repository: PostgresCardEventRepository,
    private val playerProfileRepository: PlayerProfileRepository,
    private val pushNotificationService: PushNotificationService,
    private val zoneId: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh"),
    private val clock: Clock = Clock.systemUTC(),
    private val quietStartHour: Int = 22,
    private val quietEndHour: Int = 8,
    private val pagePauseMillis: Long = 200
) : PushReminderService {

    override suspend fun sendDueReminders(): Int {
        val now = clock.millis()
        if (clock.instant().atZone(zoneId).hour.let { it >= quietStartHour || it < quietEndHour }) return 0
        val event = repository.transaction { startedAt(now) } ?: return 0
        return dueCardEventPushes(event.definition, now).sumOf { send(event, it) }
    }

    private suspend fun send(event: StoredCardEvent, kind: CardEventPushKind): Int {
        val key = cardEventPushKey(event.id, kind)
        var delivered = 0
        repeat(MAX_PAGES) {
            val page = repository.transaction { pushTargets(event, kind, key, MAX_PUSH_BATCH) }
            if (page.isEmpty()) return delivered
            var progressed = 0
            val statuses = pushNotificationService.sendNotifications(page.map { target ->
                val language = resolveNotificationLanguage(target.languageTag)
                PushRequest(target.fcmToken, language, cardEventPushContent(event.definition, kind, language, target.owned), CARD_EVENT_PUSH_DESTINATION)
            })
            page.zip(statuses).forEach { (target, status) ->
                when (status) {
                    PushDeliveryStatus.SENT -> if (playerProfileRepository.markPushReminderDelivered(target.playerId, key)) {
                        delivered++
                        progressed++
                    }
                    PushDeliveryStatus.INVALID_TOKEN -> if (playerProfileRepository.clearFcmToken(target.playerId, target.fcmToken)) progressed++
                    PushDeliveryStatus.FAILED -> Unit
                }
            }
            // A page where only sends failed would come back unchanged: retry on the next tick.
            if (page.size < MAX_PUSH_BATCH || progressed == 0) return delivered
            delay(pagePauseMillis)
        }
        return delivered
    }

    private companion object {
        const val MAX_PAGES = 40
    }
}
