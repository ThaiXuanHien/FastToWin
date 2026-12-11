package com.hienthai.fastowin.server.missions

import com.hienthai.fastowin.protocol.*
import com.hienthai.fastowin.server.*
import com.hienthai.fastowin.server.admin.*
import com.hienthai.fastowin.server.luckywheel.JdbcLuckyWheelStore
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.test.runTest
import org.flywaydb.core.Flyway
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.sql.DataSource
import kotlin.test.*

/** ADR 0006: daily play-time missions (10 / 30 / 60 minutes) and the lucky-wheel bonus spin of the last mark. */
class PlayTimeMissionPostgresTest {
    private val features=setOf(MissionAction.WATCH_AD,MissionAction.PLAY_TIME)

    @Test fun `a match adds its own length capped at five minutes, only with ten correct picks and no intentional leave`() {
        assertEquals(90,matchPlayTimeSeconds(0,90_999,10,false))
        assertEquals(300,matchPlayTimeSeconds(0,20*60_000,25,false))
        assertEquals(0,matchPlayTimeSeconds(0,90_000,9,false))
        assertEquals(0,matchPlayTimeSeconds(0,90_000,30,true))
        assertEquals(0,matchPlayTimeSeconds(5_000,5_000,30,false))
    }

    @Test fun `migration publishes three pinned missions that only new clients see, counting seconds once per source`() = runTest {
        database { source ->
            val player=PostgresGuestIdentityRepository(source).resolveGuest("Play time",null,1000).playerId
            var now=Instant.parse("2026-12-20T05:00:00Z").toEpochMilli()
            val repository=PostgresMissionRepository(source)
            val service=MissionService(repository,nowMillis={now})
            assertTrue(service.personal(player,setOf(MissionAction.WATCH_AD)).items.none { it.action==MissionAction.PLAY_TIME }, "old clients never get PLAY_TIME")
            val offered=service.personal(player,features).items.filter { it.action==MissionAction.PLAY_TIME }
            assertEquals(listOf("DAILY_PLAY_TIME_10","DAILY_PLAY_TIME_30","DAILY_PLAY_TIME_60"),offered.map { it.code })
            assertEquals(listOf(600,1800,3600),offered.map { it.target })
            assertEquals(listOf("10","30","60"),offered.map { it.titleArguments["target"] })
            assertEquals(listOf(0,0,1),offered.map { it.reward.wheelSpins })
            assertEquals(listOf(100,200,300),offered.map { it.reward.gold })
            // The rotating daily missions are still offered next to the pinned ones.
            assertTrue(service.personal(player,features).items.count { it.period==MissionCadence.DAILY && it.action!=MissionAction.PLAY_TIME }>=1)

            repository.transaction { record(MissionProgressEvent("match:a",player,now,matchType=MatchType.CASUAL,played=true,playedSeconds=400)) }
            repository.transaction { record(MissionProgressEvent("match:a",player,now,matchType=MatchType.CASUAL,played=true,playedSeconds=400)) }
            repository.transaction { record(MissionProgressEvent("ad:x",player,now,adWatched=true)) }
            repository.transaction { record(MissionProgressEvent("match:b",player,now,matchType=MatchType.RANKED,played=true,playedSeconds=300)) }
            suspend fun progress()=service.personal(player,features).items.filter { it.action==MissionAction.PLAY_TIME }.associate { it.code to (it.progress to it.state) }
            assertEquals(mapOf("DAILY_PLAY_TIME_10" to (600 to MissionClaimState.CLAIMABLE),"DAILY_PLAY_TIME_30" to (700 to MissionClaimState.IN_PROGRESS),
                "DAILY_PLAY_TIME_60" to (700 to MissionClaimState.IN_PROGRESS)),progress())

            // The next day starts again from zero.
            now=Instant.parse("2026-12-21T05:00:00Z").toEpochMilli()
            assertTrue(service.personal(player,features).items.filter { it.action==MissionAction.PLAY_TIME && it.periodStart=="2026-12-21" }.all { it.progress==0 })
        }
    }

    @Test fun `claiming the sixty minute mark gives one bonus spin exactly once`() = runTest {
        database { source ->
            val player=PostgresGuestIdentityRepository(source).resolveGuest("Spinner",null,1000).playerId
            val now=Instant.parse("2026-12-20T05:00:00Z").toEpochMilli()
            val repository=PostgresMissionRepository(source)
            val service=MissionService(repository,nowMillis={now})
            suspend fun sixty()=service.personal(player,features).items.single { it.code=="DAILY_PLAY_TIME_60" }
            repository.transaction { record(MissionProgressEvent("match:1",player,now,played=true,playedSeconds=1800)) }
            assertEquals("MISSION_NOT_COMPLETED",assertFailsWith<AdminException> { service.claim(player,sixty().instanceId,MissionClaimRequest("early")) }.code)
            repeat(12) { index -> repository.transaction { record(MissionProgressEvent("match:more-$index",player,now,played=true,playedSeconds=300)) } }
            assertEquals(3600,sixty().progress)
            val claim=service.claim(player,sixty().instanceId,MissionClaimRequest("sixty"))
            assertEquals(1,claim.reward.wheelSpins)
            service.claim(player,sixty().instanceId,MissionClaimRequest("sixty"))
            service.claim(player,sixty().instanceId,MissionClaimRequest("sixty-again"))
            assertEquals(1,number(source,"SELECT bonus_spins FROM lucky_wheel_spin_balances WHERE user_id='$player'"))
            assertEquals(listOf(300,0,60),number3(source,"SELECT gold,gems,experience_points FROM player_stats WHERE user_id='$player'"))
            // The ten-minute mark gives no spin.
            service.claim(player,service.personal(player,features).items.single { it.code=="DAILY_PLAY_TIME_10" }.instanceId,MissionClaimRequest("ten"))
            assertEquals(1,number(source,"SELECT bonus_spins FROM lucky_wheel_spin_balances WHERE user_id='$player'"))
        }
    }

    @Test fun `a saved match counts the time of players with ten correct picks only`() = runTest {
        database { source ->
            val ids=PostgresGuestIdentityRepository(source)
            val player=ids.resolveGuest("Fast",null,1000).playerId;val opponent=ids.resolveGuest("Slow",null,1001).playerId
            val ended=Instant.parse("2026-12-20T05:00:00Z").toEpochMilli();val started=ended-95_000
            val events=(1..12).map { MatchSelectionEvent(player,"p$it",it,it,SelectionResult.ACCEPTED,started+it*1000L,it) }+
                (1..3).map { MatchSelectionEvent(opponent,"o$it",it,it,SelectionResult.ACCEPTED,started+it*1500L,12+it) }
            PostgresMatchResultRepository(source).save(CompletedMatch(UUID.randomUUID().toString(),"Play time",ProtocolGameMode.ORDER,started,ended,player,
                listOf(CompletedMatchPlayer(player,"Fast",12,MatchOutcome.WIN),CompletedMatchPlayer(opponent,"Slow",3,MatchOutcome.LOSS)),events,MatchType.CASUAL))
            val service=MissionService(PostgresMissionRepository(source),nowMillis={ended})
            assertEquals(95,service.personal(player,features).items.single { it.code=="DAILY_PLAY_TIME_10" }.progress)
            assertEquals(0,service.personal(opponent,features).items.single { it.code=="DAILY_PLAY_TIME_10" }.progress)
            // Old profile clients never list play-time missions (their target is in seconds).
            val legacy=PostgresMissionRepository(source).transaction { legacyDefinitions(player,LocalDate.parse("2026-12-20")) }
            assertTrue(legacy.none { it.code.startsWith("DAILY_PLAY_TIME") })
        }
    }

    @Test fun `admins can only make pinned personal play time missions in whole minutes with at most three spins`() = runTest {
        database { source ->
            val now=Instant.parse("2026-12-20T05:00:00Z").toEpochMilli()
            val admins=AdminService(PostgresAdminRepository(source),AdminConfiguration("https://admin.example",false),PasswordHasher(iterations=1000),{now})
            admins.bootstrapOwner("owner@example.com","GoodPassword123!")
            val login=admins.login("owner@example.com","GoodPassword123!","https://admin.example","127.0.0.1")
            val context=MissionAdminContext(login.token,login.response.csrfToken,"https://admin.example")
            val service=MissionService(PostgresMissionRepository(source),admins,{now})
            fun config(code:String,scope:MissionScope=MissionScope.PERSONAL,target:Int=1200,pinned:Boolean=true,spins:Int=0,matchType:MatchType?=null)=
                MissionConfig(code,scope,MissionAction.PLAY_TIME,MissionCadence.DAILY,MissionDifficulty.EASY,target,MissionReward(10,50,wheelSpins=spins),matchType=matchType,pinned=pinned && scope==MissionScope.PERSONAL)
            suspend fun create(value:MissionConfig)=service.create(context,MissionDraftRequest(value,reason="Fixture",requestId=value.code.lowercase()))
            listOf(config("BAD_CLAN",MissionScope.CLAN),config("BAD_UNPINNED",pinned=false),config("BAD_SECONDS",target=1230),
                config("BAD_SPINS",spins=4),config("BAD_RANKED",matchType=MatchType.RANKED)).forEach { assertEquals(400,assertFailsWith<AdminException> { create(it) }.status,it.code) }
            assertEquals(400,assertFailsWith<AdminException> { create(MissionConfig("BAD_CLAN_SPIN",MissionScope.CLAN,MissionAction.WIN,MissionCadence.WEEKLY,MissionDifficulty.EASY,5,MissionReward(10,50,wheelSpins=1))) }.status)
            assertEquals(3,create(config("DAILY_PLAY_TIME_20",spins=3)).draft.reward.wheelSpins)
        }
    }

    private fun number(source:DataSource,sql:String):Int=source.connection.use { c -> c.createStatement().use { s -> s.executeQuery(sql).use { it.next();it.getInt(1) } } }
    private fun number3(source:DataSource,sql:String):List<Int> =source.connection.use { c -> c.createStatement().use { s -> s.executeQuery(sql).use { it.next();listOf(it.getInt(1),it.getInt(2),it.getInt(3)) } } }

    private suspend fun database(block:suspend (HikariDataSource)->Unit) {
        val url=System.getenv("TEST_DATABASE_URL") ?: return
        val schema="play_time_fixture_"+UUID.randomUUID().toString().replace("-","")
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
