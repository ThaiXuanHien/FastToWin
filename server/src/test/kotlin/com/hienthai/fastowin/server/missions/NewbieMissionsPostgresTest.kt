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

/** #195: one-time "Tân thủ" missions read completion from existing data and grant each reward once. */
class NewbieMissionsPostgresTest {
    @Test fun `completion is pinned from existing data and each reward is granted once`() = runTest {
        database { source ->
            val ids=PostgresGuestIdentityRepository(source)
            val player=ids.resolveGuest("Tân thủ",null,1000).playerId
            val friend=ids.resolveGuest("Bạn thân",null,1000).playerId
            val now=Instant.parse("2026-12-05T06:00:00Z").toEpochMilli()
            val service=MissionService(PostgresMissionRepository(source),null,{now})

            val fresh=service.newbie(player).items
            assertEquals(NewbieMissionCodes.all.toSet(),fresh.map { it.code }.toSet())
            assertTrue(fresh.all { it.state==MissionClaimState.IN_PROGRESS })
            assertFailsWith<AdminException> { service.claimNewbie(player,NewbieMissionCodes.AVATAR,MissionClaimRequest("early")) }
                .also { assertEquals("MISSION_NOT_COMPLETED",it.code) }

            // The gender default does not count; any other preset does.
            execute(source,"UPDATE profiles SET avatar_url='$DEFAULT_MALE_AVATAR_ID' WHERE user_id='$player'")
            assertEquals(MissionClaimState.IN_PROGRESS,state(service,player,NewbieMissionCodes.AVATAR))
            execute(source,"UPDATE profiles SET avatar_url='cat' WHERE user_id='$player'")
            val listed=service.newbie(player).items
            assertEquals(NewbieMissionCodes.AVATAR,listed.first().code,"claimable missions sort first")
            assertEquals(MissionClaimState.CLAIMABLE,listed.first().state)

            val before=balances(source,player)
            val claim=service.claimNewbie(player,NewbieMissionCodes.AVATAR,MissionClaimRequest("avatar"))
            assertEquals(MissionReward(xp=20,gold=100),claim.reward)
            assertEquals(listOf(before[0]+100,before[1],before[2]+20),balances(source,player))
            assertEquals(MissionClaimState.CLAIMED,service.claimNewbie(player,NewbieMissionCodes.AVATAR,MissionClaimRequest("again")).state)
            assertEquals(listOf(before[0]+100,before[1],before[2]+20),balances(source,player),"a repeated claim grants nothing")
            assertEquals(1,number(source,"SELECT count(*) FROM wallet_transactions WHERE user_id='$player' AND source_type='MISSION' AND source_id='newbie:NEWBIE_AVATAR'"))
            assertEquals(100,number(source,"SELECT lifetime_earned_gold FROM player_stats WHERE user_id='$player'"),"counts as earned income")

            // Resetting the avatar later never takes the claim back.
            execute(source,"UPDATE profiles SET avatar_url=NULL WHERE user_id='$player'")
            assertEquals(MissionClaimState.CLAIMED,state(service,player,NewbieMissionCodes.AVATAR))
            assertEquals(MissionClaimState.CLAIMED,service.newbie(player).items.last().state,"claimed missions sort last")

            // A pending request the player sent counts as "Kết bạn"; a match with an accepted friend counts as a challenge.
            execute(source,"INSERT INTO friendships(id,requester_id,addressee_id,status,created_at,updated_at) VALUES ('${UUID.randomUUID()}','$player','$friend','PENDING',now(),now())")
            assertEquals(MissionClaimState.CLAIMABLE,state(service,player,NewbieMissionCodes.FRIEND))
            assertEquals(MissionClaimState.IN_PROGRESS,state(service,friend,NewbieMissionCodes.FRIEND),"receiving a request is not enough")
            val match=UUID.randomUUID()
            execute(source,"INSERT INTO matches(id,room_name,game_mode,started_at,ended_at,winner_user_id,match_type) VALUES ('$match','Phòng','ORDER',now(),now(),'$player','RANKED')")
            execute(source,"INSERT INTO match_players(match_id,user_id,display_name,score,outcome) VALUES ('$match','$player','A',10,'WIN'),('$match','$friend','B',5,'LOSS')")
            assertEquals(MissionClaimState.CLAIMABLE,state(service,player,NewbieMissionCodes.RANKED))
            assertEquals(MissionClaimState.IN_PROGRESS,state(service,player,NewbieMissionCodes.CHALLENGE),"the opponent is not a friend yet")
            execute(source,"UPDATE friendships SET status='ACCEPTED'")
            assertEquals(MissionClaimState.CLAIMABLE,state(service,player,NewbieMissionCodes.CHALLENGE))
            assertEquals(MissionClaimState.CLAIMABLE,state(service,friend,NewbieMissionCodes.FRIEND))

            // Clan, purchase and the 50-spin goal (progress reported as x/50).
            assertEquals(MissionClaimState.IN_PROGRESS,state(service,player,NewbieMissionCodes.CLAN))
            execute(source,"INSERT INTO lucky_wheel_configs(version,definition,effective_from,published_by,reason) VALUES (1,'{}',now(),'test','fixture')")
            fun spins(count:Int,offset:Int) = execute(source,"INSERT INTO lucky_wheel_spins(id,user_id,request_id,spin_day,source,config_version,slot_index,reward,created_at) SELECT gen_random_uuid(),'$player','spin-'||g,CURRENT_DATE-g,'FREE',1,0,'{}',now() FROM generate_series(${offset+1},${offset+count}) g")
            spins(49,0)
            val wheel=service.newbie(player).items.single { it.code==NewbieMissionCodes.WHEEL_50 }
            assertEquals(listOf(49,50),listOf(wheel.progress,wheel.target))
            assertEquals(MissionClaimState.IN_PROGRESS,wheel.state)
            assertEquals(MissionClaimState.CLAIMABLE,state(service,player,NewbieMissionCodes.WHEEL))
            spins(1,49)
            assertEquals(MissionClaimState.CLAIMABLE,state(service,player,NewbieMissionCodes.WHEEL_50))
            execute(source,"INSERT INTO store_purchases(id,user_id,store,product_id,transaction_id,gems_granted,refunded_at) VALUES (gen_random_uuid(),'$player','GOOGLE_PLAY','gems_1','refunded',10,now())")
            assertEquals(MissionClaimState.IN_PROGRESS,state(service,player,NewbieMissionCodes.PURCHASE),"a refunded purchase does not count")
            execute(source,"INSERT INTO store_purchases(id,user_id,store,product_id,transaction_id,gems_granted) VALUES (gen_random_uuid(),'$player','GOOGLE_PLAY','gems_1','paid',10)")
            assertEquals(MissionClaimState.CLAIMABLE,state(service,player,NewbieMissionCodes.PURCHASE))
            assertFailsWith<AdminException> { service.claimNewbie(player,"NEWBIE_UNKNOWN",MissionClaimRequest("unknown")) }.also { assertEquals(404,it.status) }
        }
    }

    @Test fun `only the owner edits rewards and later claims use the new reward`() = runTest {
        database { source ->
            val player=PostgresGuestIdentityRepository(source).resolveGuest("Tân thủ",null,1000).playerId
            val now=Instant.parse("2026-12-05T06:00:00Z").toEpochMilli()
            val admins=AdminService(PostgresAdminRepository(source),AdminConfiguration("https://admin.example",false),nowMillis={now})
            admins.bootstrapOwner("owner@example.com","GoodPassword123!")
            val login=admins.login("owner@example.com","GoodPassword123!","https://admin.example","127.0.0.1")
            val context=MissionAdminContext(login.token,login.response.csrfToken,"https://admin.example")
            val service=MissionService(PostgresMissionRepository(source),admins,{now})

            val rewards=service.newbieRewards(context)
            assertEquals(NewbieMissionCodes.all,rewards.map { it.code })
            assertEquals(MissionReward(gold=100,gems=2),rewards.single { it.code==NewbieMissionCodes.INVITE }.reward)
            val avatar=rewards.single { it.code==NewbieMissionCodes.AVATAR }
            val request=NewbieRewardUpdateRequest(MissionReward(xp=5,gold=250,gems=1),avatar.version,"Tăng thưởng","newbie-edit")
            val updated=service.updateNewbieReward(context,NewbieMissionCodes.AVATAR,request)
            assertEquals(avatar.version+1,updated.version)
            assertEquals(updated,service.updateNewbieReward(context,NewbieMissionCodes.AVATAR,request),"a retried request is a no-op")
            assertFailsWith<AdminException> { service.updateNewbieReward(context,NewbieMissionCodes.AVATAR,request.copy(reward=MissionReward(gold=1),requestId="stale")) }
                .also { assertEquals("STALE_VERSION",it.code) }
            assertFailsWith<AdminException> { service.updateNewbieReward(context,NewbieMissionCodes.AVATAR,request.copy(expectedVersion=updated.version,reward=MissionReward(gold=-1),requestId="neg")) }
            assertFailsWith<AdminException> { service.updateNewbieReward(context,NewbieMissionCodes.AVATAR,request.copy(expectedVersion=updated.version,reason=" ",requestId="blank")) }
            assertEquals(1,number(source,"SELECT count(*) FROM admin_audit WHERE action='NEWBIE_REWARD_UPDATE'"))

            execute(source,"UPDATE profiles SET avatar_revision=1 WHERE user_id='$player'")
            assertEquals(MissionReward(xp=5,gold=250,gems=1),service.claimNewbie(player,NewbieMissionCodes.AVATAR,MissionClaimRequest("claim")).reward)
            assertEquals(1L,service.newbieRewards(context).single { it.code==NewbieMissionCodes.AVATAR }.claimedCount)
        }
    }

    private suspend fun state(service:MissionService,player:String,code:String)=service.newbie(player).items.single { it.code==code }.state
    private fun execute(source:HikariDataSource,sql:String) { source.connection.use { it.createStatement().use { s -> s.execute(sql) } } }
    private fun number(source:HikariDataSource,sql:String):Int=source.connection.use { it.createStatement().use { s -> s.executeQuery(sql).use { r -> r.next();r.getInt(1) } } }
    private fun balances(source:HikariDataSource,user:String):List<Int> = source.connection.use { it.createStatement().use { s ->
        s.executeQuery("SELECT coalesce(max(gold),0),coalesce(max(gems),0),coalesce(max(experience_points),0) FROM player_stats WHERE user_id='$user'").use { r -> r.next();listOf(r.getInt(1),r.getInt(2),r.getInt(3)) } } }
    private suspend fun database(block:suspend (HikariDataSource)->Unit) {
        val url=System.getenv("TEST_DATABASE_URL") ?: return
        val schema="newbie_fixture_"+UUID.randomUUID().toString().replace("-","")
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
