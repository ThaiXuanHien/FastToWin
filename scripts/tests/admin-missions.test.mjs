import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
const source = await readFile(new URL('../../server/src/main/resources/admin/admin-missions.js', import.meta.url), 'utf8').catch(() => '');
const { validateMission, createMissionSubmission, missionSummary } = await import('data:text/javascript;base64,' + Buffer.from(source).toString('base64'));
const draft = { code:'TEST_PLAY', scope:'PERSONAL', action:'PLAY', period:'DAILY', difficulty:'NORMAL', target:3, reward:{xp:20,gold:100,gems:0,contributionPoints:0} };
test('validation preserves exact protocol and rejects unsupported params and economy', () => {
  assert.deepEqual(validateMission(draft), {});
  assert.ok(validateMission({...draft,target:-1}).target);
  assert.ok(validateMission({...draft,action:'ACCURACY'}).accuracyPercent);
  assert.ok(validateMission({...draft,accuracyPercent:80}).accuracyPercent);
  assert.ok(validateMission({...draft,startsOn:'2026-10-26',endsOn:'2026-10-25'}).endsOn);
  assert.ok(validateMission({...draft,scope:'CLAN',action:'DONATE_GOLD'}).gold);
  assert.ok(validateMission({...draft,action:'DONATE_GOLD',target:3}).gold);
  assert.ok(validateMission({...draft,scope:'CLAN',action:'WIN_STREAK'}).streakThreshold);
  assert.match(missionSummary({...draft,scope:'CLAN',action:'WIN_STREAK',target:5,streakThreshold:3}), /5 thành viên.*3/);
});
test('unknown result retains body and id; changed payload gets fresh id; stale requires reload', async () => {
  const calls=[]; let n=0;
  const submit=createMissionSubmission({role:()=> 'OWNER', current:()=>true, uuid:()=>`request-${++n}`, send:async b=>{calls.push(b); if(calls.length===1) throw new Error('lost'); return b;}});
  const payload={expectedVersion:1,reason:'Create',draft};
  await assert.rejects(submit.submit(payload)); await submit.submit(payload); await submit.submit({...payload,reason:'Changed'});
  assert.deepEqual(calls[0],calls[1]); assert.notEqual(calls[1].requestId,calls[2].requestId);
  const stale=createMissionSubmission({role:()=> 'OWNER',current:()=>true,send:async()=>{throw Object.assign(new Error('stale'),{status:409});}});
  await assert.rejects(stale.submit(payload)); await assert.rejects(stale.submit(payload),/Tải lại/);
});
test('current role, view fence and double submit guard every mutation', async () => {
  let role='OWNER',current=true,resolve;const calls=[];
  const submit=createMissionSubmission({role:()=>role,current:()=>current,ownerOnly:true,send:b=>{calls.push(b);return new Promise(r=>resolve=r);}});
  const pending=submit.submit({reason:'Publish',expectedVersion:1});
  await assert.rejects(submit.submit({reason:'Publish',expectedVersion:1}),/xử lý/); resolve({}); await pending;
  role='OPERATOR'; await assert.rejects(submit.submit({}),/quyền/); role='OWNER';current=false; await assert.rejects(submit.submit({}),/hết hiệu lực/); assert.equal(calls.length,1);
});

test('mode-qualified streaks are rejected but supported mode-qualified actions remain valid',()=>{
  for(const scope of ['PERSONAL','CLAN']) for(const matchType of ['CASUAL','RANKED']) {
    const streak={...draft,scope,action:'WIN_STREAK',matchType,...(scope==='CLAN'?{streakThreshold:3}:{})};
    assert.ok(validateMission(streak).matchType);assert.deepEqual(validateMission({...streak,matchType:null}),{});
    for(const action of ['PLAY','WIN','CORRECT','ACCURACY','PERFECT_WIN'])assert.deepEqual(validateMission({...draft,scope,action,matchType,...(action==='ACCURACY'?{accuracyPercent:90}:{})}),{});
  }
});

test('player description is generated from action, match type and clan rules unless overridden (#196)', async () => {
  const { autoDescription, playerDescription, validateMission } = await import('../../server/src/main/resources/admin/admin-missions.js');
  assert.equal(autoDescription({ scope: 'PERSONAL', action: 'PERFECT_WIN', target: 1 }), 'Thắng trận online mà không chọn sai số nào.');
  assert.equal(autoDescription({ scope: 'PERSONAL', action: 'WIN', target: 3, matchType: 'RANKED' }), 'Thắng trận online. Không tính trận với máy. Chỉ tính trận Đấu hạng.');
  assert.equal(autoDescription({ scope: 'PERSONAL', action: 'ACCURACY', target: 1, accuracyPercent: 80 }), 'Một trận được tính khi tỉ lệ chọn đúng của bạn từ 80% trở lên.');
  assert.match(autoDescription({ scope: 'CLAN', action: 'WIN', target: 50 }), /mỗi thành viên tự nhận thưởng 1 lần/);
  assert.equal(autoDescription({ scope: 'CLAN', action: 'WIN_STREAK', target: 5, streakThreshold: 3 }), 'Mỗi người tự thắng liên tiếp 3 trận (Đấu thường + Đấu hạng). Không cộng chuỗi của nhiều người.');
  assert.equal(playerDescription({ scope: 'PERSONAL', action: 'WIN', target: 1, descriptionVi: 'Câu riêng' }), 'Câu riêng');
  const base = { code: 'DESC', scope: 'PERSONAL', action: 'PLAY', period: 'DAILY', difficulty: 'EASY', target: 1, reward: {} };
  assert.deepEqual(validateMission({ ...base, descriptionVi: 'Hợp lệ' }), {});
  assert.ok(validateMission({ ...base, descriptionEn: 'x'.repeat(161) }).descriptionEn);
});

test('starter rewards are bounded integers with a reason, and every server code has a label (#195 #198)', async () => {
  const { validateNewbieReward, newbieTexts } = await import('data:text/javascript;base64,' + Buffer.from(source).toString('base64'));
  assert.deepEqual(validateNewbieReward({ gold: 100, gems: 0, xp: 20 }, 'Tăng thưởng'), {});
  const errors = validateNewbieReward({ gold: -1, gems: 1.5, xp: 1_000_001 }, ' ');
  assert.deepEqual(Object.keys(errors).sort(), ['gems', 'gold', 'reason', 'xp']);
  assert.ok(validateNewbieReward({ gold: 1, gems: 0, xp: 0 }, 'a\u0001b').reason);
  const protocol = await readFile(new URL('../../protocol/src/commonMain/kotlin/com/hienthai/fastowin/protocol/MissionProtocol.kt', import.meta.url), 'utf8');
  const codes = [...protocol.matchAll(/const val \w+ = "(NEWBIE_\w+)"/g)].map(match => match[1]);
  assert.equal(codes.length, 10);
  assert.deepEqual(Object.keys(newbieTexts).sort(), codes.sort());
});
test('play time missions (ADR 0006): pinned personal, whole minutes, shown in minutes, at most three spins', async () => {
  const { shownTarget, autoDescription } = await import('data:text/javascript;base64,' + Buffer.from(source).toString('base64'));
  const time = { ...draft, code:'DAILY_PLAY_TIME_60', action:'PLAY_TIME', target:3600, pinned:true, reward:{xp:60,gold:300,gems:0,contributionPoints:0,wheelSpins:1} };
  assert.deepEqual(validateMission(time), {});
  assert.equal(shownTarget(time), 60);
  assert.match(missionSummary(time), /Thời gian chơi \(phút\): 60 phút · Luôn hiện/);
  assert.match(autoDescription(time), /tối đa 5 phút mỗi trận/);
  assert.ok(validateMission({ ...time, pinned:false }).pinned);
  assert.ok(validateMission({ ...time, scope:'CLAN', pinned:false }).action);
  assert.ok(validateMission({ ...time, target:3630 }).target);
  assert.ok(validateMission({ ...time, matchType:'RANKED' }).matchType);
  assert.ok(validateMission({ ...time, reward:{ ...time.reward, wheelSpins:4 } }).wheelSpins);
  assert.ok(validateMission({ ...draft, scope:'CLAN', reward:{ ...draft.reward, wheelSpins:1 } }).wheelSpins);
});
