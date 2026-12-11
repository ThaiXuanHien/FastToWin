package com.hienthai.fastowin.data.preferences

import kotlinx.serialization.Serializable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = AppThemeModeSerializer::class)
enum class AppThemeMode {
    DARK
}

// Decode legacy LIGHT/SYSTEM values without discarding the other preferences.
object AppThemeModeSerializer : KSerializer<AppThemeMode> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("AppThemeMode", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): AppThemeMode {
        decoder.decodeString()
        return AppThemeMode.DARK
    }

    override fun serialize(encoder: Encoder, value: AppThemeMode) {
        encoder.encodeString(value.name)
    }
}

@Serializable
enum class BoardStyle {
    CLASSIC,
    OCEAN,
    HIGH_CONTRAST
}

@Serializable
enum class AppFontScale(val multiplier: Float) {
    COMPACT(0.9f),
    STANDARD(1f),
    LARGE(1.15f)
}

@Serializable
data class AppPreferences(
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val visualEffectsEnabled: Boolean = true,
    // The game always uses the navy theme, including legacy saved preferences.
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val boardStyle: BoardStyle = BoardStyle.CLASSIC,
    val fontScale: AppFontScale = AppFontScale.STANDARD,
    val hasCompletedTutorial: Boolean = false,
    // Keep unknown codes readable when returning from a newer app version.
    val languageCode: String = "system",
    // In-app explanation before the system notification prompt (see PushOptInPolicy).
    val pushOptInPromptCount: Int = 0,
    val pushOptInLastPromptMillis: Long = 0L,
    /** Card event grants whose flip animation was already shown (see CardEventController). */
    val seenCardGrants: List<String> = emptyList(),
    /** Invite code from a link or the install referrer, kept until the server took or refused it (#187). */
    val pendingReferralCode: String? = null,
    /** Accounts that opened Friends while their invite-code window was open: no more red dot. */
    val referralPromptSeenUsers: List<String> = emptyList(),
    /** Accounts that already saw the "Thần Tài" unlock dialog (#193). */
    val godOfWealthCelebratedUsers: List<String> = emptyList(),
    /** ADR 0005: the player tapped CHƠI NGAY once, so the app opens on the guest lobby instead of the welcome screen. */
    val playFirstStarted: Boolean = false,
    /** ADR 0005: best finished practice time per mode (GameMode name → millis), kept on the device only. */
    val practiceBestMillis: Map<String, Long> = emptyMap(),
    /** ADR 0005: finished practice games while signed out; the sign-up invite shows after the 1st and the 3rd. */
    val guestPracticeGames: Int = 0,
    /** ADR 0005: Vietnam day (yyyy-MM-dd) and count of sign-up invites shown that day (at most 2). */
    val signupInviteDay: String = "",
    val signupInvitesToday: Int = 0
)

interface AppPreferencesStore {
    fun load(): AppPreferences
    fun save(preferences: AppPreferences)
}

class InMemoryAppPreferencesStore(
    initial: AppPreferences = AppPreferences()
) : AppPreferencesStore {
    private var preferences = initial

    override fun load(): AppPreferences = preferences

    override fun save(preferences: AppPreferences) {
        this.preferences = preferences
    }
}
