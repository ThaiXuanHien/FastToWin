package com.hienthai.fastowin.server

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.sql.DataSource

/**
 * Answers whether an account is an internal test account (`users.is_test_account`).
 * Matchmaking pairs test accounts only with each other; private rooms and invitations are unaffected.
 */
fun interface TestAccountDirectory {
    suspend fun isTestAccount(userId: String): Boolean

    companion object {
        /** Memory/dev storage has no flag: nobody is a test account. */
        val NONE = TestAccountDirectory { false }
    }
}

class PostgresTestAccountDirectory(private val dataSource: DataSource) : TestAccountDirectory {
    override suspend fun isTestAccount(userId: String): Boolean {
        val id = runCatching { UUID.fromString(userId) }.getOrNull() ?: return false
        return withContext(Dispatchers.IO) {
            dataSource.connection.use { connection ->
                connection.prepareStatement("SELECT is_test_account FROM users WHERE id = ?").use { statement ->
                    statement.setObject(1, id)
                    statement.executeQuery().use { it.next() && it.getBoolean(1) }
                }
            }
        }
    }
}
