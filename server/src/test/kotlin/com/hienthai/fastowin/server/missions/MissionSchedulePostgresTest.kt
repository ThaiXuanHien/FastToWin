package com.hienthai.fastowin.server.missions

import com.hienthai.fastowin.protocol.*
import com.hienthai.fastowin.server.*
import com.hienthai.fastowin.server.admin.*
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.test.runTest
import org.flywaydb.core.Flyway
import java.time.Instant
import java.util.UUID
import kotlin.test.*

/** #198: the admin sees what players see now, what the next period will show, and per-mission totals. */
class MissionSchedulePostgresTest {
    @Test fun `schedule forecasts without freezing and matches what players receive`() = runTest {
        database { source ->
            val player=PostgresGuestIdentityRepository(source).resolveGuest("Người chơi",null,1000).playerId
            val now=Instant.parse("2026-12-05T06:00:00Z").toEpochMilli()
            val admins=AdminService(PostgresAdminRepository(source),AdminConfiguration("https://admin.example",false),nowMillis={now})
            admins.bootstrapOwner("owner@example.com","GoodPassword123!")
            val login=admins.login("owner@example.com","GoodPassword123!","https://admin.example","127.0.0.1")
            val context=MissionAdminContext(login.token,login.response.csrfToken,"https://admin.example")
            val repository=PostgresMissionRepository(source)
            val service=MissionService(repository,admins,{now})

            val before=service.schedule(context,MissionScope.PERSONAL)
            assertEquals(listOf(MissionCadence.DAILY,MissionCadence.WEEKLY),before.cadences.map { it.period })
            assertEquals(NewbieMissionCodes.all.size,before.newbieCount)
            val daily=before.cadences.first()
            assertEquals(listOf("2026-12-05","2026-12-06"),listOf(daily.current.start,daily.current.endExclusive))
            assertEquals("2026-12-06",daily.next.start)
            assertFalse(daily.current.frozen,"viewing the schedule never fixes a period")
            assertEquals(0,number(source,"SELECT count(*) FROM mission_periods"))
            assertTrue(daily.current.items.isNotEmpty())
            assertEquals(daily.catalogCount,service.list(context,PageRequest(0,100),scope=MissionScope.PERSONAL,period=MissionCadence.DAILY).total.toInt())

            // The player's list is exactly the forecast, and the period is now frozen.
            val mine=service.personal(player,setOf(MissionAction.WATCH_AD,MissionAction.PLAY_TIME)).items.filter { it.period==MissionCadence.DAILY }
            val frozen=service.schedule(context,MissionScope.PERSONAL).cadences.first().current
            assertTrue(frozen.frozen)
            assertEquals(daily.current.items.map { it.code },frozen.items.map { it.code })
            assertEquals(frozen.items.map { it.code }.toSet(),mine.map { it.code }.toSet())

            // Completing and claiming one mission shows up in the totals.
            val target=mine.first()
            execute(source,"UPDATE mission_instances SET progress=${target.target} WHERE id='${target.instanceId}'")
            val counted=service.schedule(context,MissionScope.PERSONAL).cadences.first().current.items.single { it.code==target.code }
            assertEquals(1L to 0L,counted.completed to counted.claimed)
            service.claim(player,target.instanceId,MissionClaimRequest("claim-one"))
            val claimed=service.schedule(context,MissionScope.PERSONAL).cadences.first().current.items.single { it.code==target.code }
            assertEquals(1L to 1L,claimed.completed to claimed.claimed)
            assertEquals(0,service.schedule(context,MissionScope.CLAN).newbieCount)
        }
    }

    private fun execute(source:HikariDataSource,sql:String) { source.connection.use { it.createStatement().use { s -> s.execute(sql) } } }
    private fun number(source:HikariDataSource,sql:String):Int=source.connection.use { it.createStatement().use { s -> s.executeQuery(sql).use { r -> r.next();r.getInt(1) } } }
    private suspend fun database(block:suspend (HikariDataSource)->Unit) {
        val url=System.getenv("TEST_DATABASE_URL") ?: return
        val schema="schedule_fixture_"+UUID.randomUUID().toString().replace("-","")
        fun source(url:String)=HikariDataSource(HikariConfig().apply { jdbcUrl=url;username=System.getenv("TEST_DATABASE_USER")?:"fasttowin";password=System.getenv("TEST_DATABASE_PASSWORD")?:"fasttowin";maximumPoolSize=4 })
        source(url).use { owner ->
            owner.connection.use { it.createStatement().use { s -> s.execute("CREATE SCHEMA $schema") } }
            try {
                source(url.substringBefore('?')+"?currentSchema=$schema").use { source ->
                    Flyway.configure().dataSource(source).locations("classpath:db/migration").load().migrate();block(source)
                }
            } finally { owner.connection.use { it.createStatement().use { s -> s.execute("DROP SCHEMA $schema CASCADE") } } }
        }
    }
}
