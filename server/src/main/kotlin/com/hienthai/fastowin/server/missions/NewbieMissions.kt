package com.hienthai.fastowin.server.missions

import com.hienthai.fastowin.protocol.*
import com.hienthai.fastowin.server.achievementProgress
import com.hienthai.fastowin.server.admin.*
import com.hienthai.fastowin.server.completedAchievementCodes
import com.hienthai.fastowin.server.grantNewAchievements
import java.sql.Timestamp
import java.util.UUID

/**
 * "Tân thủ" one-time missions (#195). Completion is read from data the game already keeps
 * (profile, friendships, referrals, matches, wheel spins, clan donations) and pinned in
 * newbie_mission_progress the first time it is seen, so nothing needs a hook in those features.
 */
/** Each check counts progress for one player (every `?` is that player's id); [target] completes it. */
private data class NewbieCheck(val sql:String,val target:Int=1)
private val newbieChecks:Map<String,NewbieCheck> = mapOf(
    // A preset other than the gender default, or any uploaded photo.
    NewbieMissionCodes.AVATAR to NewbieCheck("""SELECT count(*) FROM profiles WHERE user_id=? AND (avatar_revision>0 OR (avatar_url IS NOT NULL AND avatar_url NOT IN ('$DEFAULT_MALE_AVATAR_ID','$DEFAULT_FEMALE_AVATAR_ID','$DEFAULT_MASCOT_AVATAR_ID')))"""),
    // "Gửi hoặc chấp nhận 1 lời mời kết bạn".
    NewbieMissionCodes.FRIEND to NewbieCheck("SELECT count(*) FROM (SELECT 1 FROM friendships WHERE requester_id=? OR (addressee_id=? AND status='ACCEPTED') LIMIT 1) x"),
    // A new player entered this player's invite code.
    NewbieMissionCodes.INVITE to NewbieCheck("SELECT count(*) FROM (SELECT 1 FROM player_referrals WHERE inviter_id=? LIMIT 1) x"),
    // A finished online match against an accepted friend (bot matches are never stored).
    NewbieMissionCodes.CHALLENGE to NewbieCheck("""SELECT count(*) FROM (SELECT 1 FROM match_players me JOIN match_players other ON other.match_id=me.match_id AND other.user_id<>me.user_id
        JOIN friendships f ON f.status='ACCEPTED' AND LEAST(f.requester_id,f.addressee_id)=LEAST(me.user_id,other.user_id) AND GREATEST(f.requester_id,f.addressee_id)=GREATEST(me.user_id,other.user_id)
        WHERE me.user_id=? LIMIT 1) x"""),
    NewbieMissionCodes.RANKED to NewbieCheck("SELECT count(*) FROM (SELECT 1 FROM match_players mp JOIN matches m ON m.id=mp.match_id WHERE mp.user_id=? AND m.match_type='RANKED' LIMIT 1) x"),
    NewbieMissionCodes.CLAN to NewbieCheck("SELECT count(*) FROM clan_members WHERE user_id=?"),
    NewbieMissionCodes.WHEEL to NewbieCheck("SELECT count(*) FROM (SELECT 1 FROM lucky_wheel_spins WHERE user_id=? LIMIT 1) x"),
    NewbieMissionCodes.WHEEL_50 to NewbieCheck("SELECT count(*) FROM (SELECT 1 FROM lucky_wheel_spins WHERE user_id=? LIMIT 50) x",NEWBIE_WHEEL_SPIN_TARGET),
    NewbieMissionCodes.DONATE to NewbieCheck("SELECT count(*) FROM (SELECT 1 FROM clan_donations WHERE user_id=? LIMIT 1) x"),
    // A verified, not refunded Google Play / App Store purchase.
    NewbieMissionCodes.PURCHASE to NewbieCheck("SELECT count(*) FROM (SELECT 1 FROM store_purchases WHERE user_id=? AND refunded_at IS NULL LIMIT 1) x")
)

private fun uuid(value:String):UUID=try { UUID.fromString(value) } catch(_:IllegalArgumentException) { invalid() }

internal fun JdbcMissionStore.newbieRewards():List<NewbieRewardAdminView> = rows("""SELECT r.code,r.reward_gold,r.reward_gems,r.reward_xp,r.version,
    (SELECT count(*) FROM newbie_mission_progress p WHERE p.code=r.code AND p.claimed_at IS NOT NULL) AS claimed
    FROM newbie_mission_rewards r ORDER BY r.sort_order""") {
    NewbieRewardAdminView(it.getString(1),MissionReward(xp=it.getInt(4),gold=it.getInt(2),gems=it.getInt(3)),it.getLong(5),it.getLong(6))
}.filter { it.code in NewbieMissionCodes.all }

private fun JdbcMissionStore.newbieRewardMap():Map<String,MissionReward> = rows("SELECT code,reward_gold,reward_gems,reward_xp FROM newbie_mission_rewards ORDER BY sort_order") {
    it.getString(1) to MissionReward(xp=it.getInt(4),gold=it.getInt(2),gems=it.getInt(3))
}.filter { it.first in NewbieMissionCodes.all }.toMap(LinkedHashMap())

/** Pins newly completed missions, then returns claimable first, in progress next, claimed last. */
internal fun JdbcMissionStore.newbieMissions(player:String,now:Long):List<NewbieMissionView> {
    val user=uuid(player)
    val known=rows("SELECT code,claimed_at IS NOT NULL FROM newbie_mission_progress WHERE user_id=?",listOf(user)) { it.getString(1) to it.getBoolean(2) }.toMap()
    val progress=newbieChecks.filterKeys { it !in known }.mapValues { (_,check) ->
        rows(check.sql,List(check.sql.count { it=='?' }) { user }) { it.getLong(1) }.single().coerceAtMost(check.target.toLong()).toInt()
    }
    progress.filter { (code,value) -> value>=newbieChecks.getValue(code).target }.keys.forEach { code ->
        update("INSERT INTO newbie_mission_progress(user_id,code,completed_at) VALUES (?,?,?) ON CONFLICT DO NOTHING",user,code,Timestamp(now))
    }
    val rank=mapOf(MissionClaimState.CLAIMABLE to 0,MissionClaimState.IN_PROGRESS to 1,MissionClaimState.CLAIMED to 2)
    return newbieRewardMap().map { (code,reward) ->
        val target=newbieChecks.getValue(code).target
        val value=if(code in known) target else progress.getValue(code)
        val state=when { known[code]==true -> MissionClaimState.CLAIMED; value>=target -> MissionClaimState.CLAIMABLE; else -> MissionClaimState.IN_PROGRESS }
        NewbieMissionView(code,reward,state,value,target)
    }.sortedBy { rank.getValue(it.state) }
}

internal fun JdbcMissionStore.claimNewbie(player:String,code:String,now:Long):NewbieMissionClaimResponse {
    if(code !in NewbieMissionCodes.all) missing()
    activePlayer(player)
    val user=uuid(player)
    newbieMissions(player,now)
    val row=rows("SELECT claimed_at IS NOT NULL FROM newbie_mission_progress WHERE user_id=? AND code=? FOR UPDATE",listOf(user,code)) { it.getBoolean(1) }.singleOrNull()
        ?:throw AdminException(409,"MISSION_NOT_COMPLETED","Mission is not complete.")
    val reward=newbieRewardMap()[code]?:missing()
    if(row) return NewbieMissionClaimResponse(code,MissionClaimState.CLAIMED,reward)
    update("INSERT INTO player_stats(user_id,updated_at) VALUES (?,CURRENT_TIMESTAMP) ON CONFLICT(user_id) DO NOTHING",user)
    val before=rows("SELECT gold,gems,experience_points FROM player_stats WHERE user_id=? FOR UPDATE",listOf(user)) { Triple(it.getInt(1),it.getInt(2),it.getInt(3)) }.single()
    val balances=try { Triple(Math.addExact(before.first,reward.gold),Math.addExact(before.second,reward.gems),Math.addExact(before.third,reward.xp)) }
        catch(_:ArithmeticException) { throw AdminException(409,"BALANCE_OVERFLOW","Reward exceeds wallet capacity.") }
    // MISSION source so the income counts toward the Gold leaderboard and lifetime totals like other missions.
    val grant=if(reward.gold!=0 || reward.gems!=0 || reward.xp!=0) update("INSERT INTO wallet_transactions(id,user_id,source_type,source_id,gold_delta,gems_delta,xp_delta) VALUES (?,?,'MISSION',?,?,?,?) ON CONFLICT(user_id,source_type,source_id) DO NOTHING",
        UUID.randomUUID(),user,"newbie:$code",reward.gold,reward.gems,reward.xp)==1 else false
    if(grant) update("UPDATE player_stats SET gold=?,gems=?,experience_points=?,updated_at=CURRENT_TIMESTAMP WHERE user_id=?",balances.first,balances.second,balances.third,user)
    update("UPDATE newbie_mission_progress SET claimed_at=? WHERE user_id=? AND code=?",Timestamp(now),user,code)
    if(grant) grantNewAchievements(connection,user,completedAchievementCodes(achievementProgress(connection,user),setOf("PLAYER_LEVEL_30")),java.time.Instant.now(),null)
    return NewbieMissionClaimResponse(code,MissionClaimState.CLAIMED,reward)
}

internal fun JdbcMissionStore.updateNewbieReward(code:String,reward:MissionReward,version:Long):NewbieRewardAdminView {
    if(update("UPDATE newbie_mission_rewards SET reward_gold=?,reward_gems=?,reward_xp=?,version=version+1,updated_at=CURRENT_TIMESTAMP WHERE code=? AND version=?",
            reward.gold,reward.gems,reward.xp,code,version)==0) {
        if(newbieRewards().none { it.code==code }) missing()
        throw AdminException(409,"STALE_VERSION","Reward changed; reload before editing.")
    }
    return newbieRewards().single { it.code==code }
}
