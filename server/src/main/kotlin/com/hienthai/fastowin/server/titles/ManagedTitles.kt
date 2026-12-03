package com.hienthai.fastowin.server.titles

import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.LocalizationService
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.protocol.TITLE_CATALOG
import com.hienthai.fastowin.protocol.TitleDefinition
import kotlinx.serialization.Serializable
import java.sql.Connection
import java.sql.Timestamp
import java.util.UUID

/** Read side of admin-managed titles, used by the public catalog route. */
interface TitleSource {
    suspend fun managedTitleDefinitions(): List<StoredTitle>
}

data class StoredTitle(val id: String, val nameVi: String, val nameEn: String, val version: Int) {
    fun definition(builtIn: Boolean = false) = TitleDefinition(id, nameVi, nameEn, builtIn)
}

/** Admin view of one title. Built-in titles are listed but stay read-only (their names ship with the app). */
@Serializable
data class ManagedTitle(val definition: TitleDefinition, val builtIn: Boolean, val version: Int)

@Serializable
data class SaveTitleRequest(
    val nameVi: String,
    val nameEn: String,
    val version: Int?,
    val reason: String
)

private val vietnamese = LocalizationService(AppLanguage.VIETNAMESE)
private val english = LocalizationService(AppLanguage.ENGLISH)

private fun builtInTitle(id: String, name: TextKey) = StoredTitle(id, vietnamese.text(name), english.text(name), 0)

/** The four legacy titles and the progression catalog, in the order the app shows them. */
internal val builtInTitles: Map<String, StoredTitle> = (listOf(
    builtInTitle("title_rookie", TextKey.Rookie),
    builtInTitle("title_champion", TextKey.Champion),
    builtInTitle("title_speed", TextKey.AchievementSpeedTitle),
    builtInTitle("title_diligent", TextKey.DiligentTitle)
) + TITLE_CATALOG.map { builtInTitle(it.id, TextKey.valueOf(it.nameKey)) }).associateBy(StoredTitle::id)

/** Built-in titles first, then admin titles by id. Stored rows never replace a built-in title. */
internal fun managedTitles(stored: List<StoredTitle>): List<ManagedTitle> =
    builtInTitles.values.map { ManagedTitle(it.definition(builtIn = true), true, it.version) } +
        stored.filter { it.id !in builtInTitles }.sortedBy(StoredTitle::id)
            .map { ManagedTitle(it.definition(), false, it.version) }

private val managedTitleIdPattern = Regex("title_[a-z0-9]+(?:_[a-z0-9]+)*")

internal const val MAX_TITLE_NAME_LENGTH = 24

internal fun isValidManagedTitleId(id: String) =
    id.length <= 32 && managedTitleIdPattern.matches(id) && id !in builtInTitles

internal fun Connection.loadManagedTitles(): List<StoredTitle> = createStatement().use { statement ->
    statement.executeQuery("SELECT id, name_vi, name_en, version FROM managed_titles ORDER BY id").use { rows ->
        buildList {
            while (rows.next()) add(StoredTitle(rows.getString(1), rows.getString(2), rows.getString(3), rows.getInt(4)))
        }
    }
}

internal fun Connection.saveManagedTitle(title: StoredTitle) {
    prepareStatement("""
        INSERT INTO managed_titles(id, name_vi, name_en, version) VALUES (?, ?, ?, ?)
        ON CONFLICT (id) DO UPDATE SET name_vi = EXCLUDED.name_vi, name_en = EXCLUDED.name_en,
            version = EXCLUDED.version, updated_at = NOW()
    """.trimIndent()).use { statement ->
        statement.setString(1, title.id)
        statement.setString(2, title.nameVi)
        statement.setString(3, title.nameEn)
        statement.setInt(4, title.version)
        statement.executeUpdate()
    }
}

/**
 * Gives [titleId] to the player inside the caller's open transaction (for example a card-event
 * milestone claim). Accepts an admin-managed title or a progression catalog title.
 *
 * Returns true when the title was newly granted and false when the player already owned it, so a
 * retried claim never grants twice. Throws [IllegalArgumentException] for an unknown title id, which
 * should roll the caller's transaction back.
 */
fun Connection.grantTitle(userId: UUID, titleId: String, acquiredAtMillis: Long = System.currentTimeMillis()): Boolean {
    val known = TITLE_CATALOG.any { it.id == titleId } ||
        prepareStatement("SELECT 1 FROM managed_titles WHERE id = ? FOR SHARE").use { statement ->
            statement.setString(1, titleId)
            statement.executeQuery().use { it.next() }
        }
    require(known) { "Unknown title." }
    return prepareStatement("""
        INSERT INTO player_cosmetics(user_id, cosmetic_id, cosmetic_type, acquired_at)
        VALUES (?, ?, 'TITLE', ?) ON CONFLICT (user_id, cosmetic_id) DO NOTHING
    """.trimIndent()).use { statement ->
        statement.setObject(1, userId)
        statement.setString(2, titleId)
        statement.setTimestamp(3, Timestamp(acquiredAtMillis))
        statement.executeUpdate() == 1
    }
}
