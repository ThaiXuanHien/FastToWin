-- ADR 0006: daily play-time missions (10 / 30 / 60 minutes) and lucky-wheel bonus spins from missions.
-- Bonus spins never expire; they are used after the free and ad spins of the day, before bought spins.
ALTER TABLE lucky_wheel_spin_balances ADD COLUMN bonus_spins INTEGER NOT NULL DEFAULT 0 CHECK (bonus_spins >= 0);
ALTER TABLE lucky_wheel_spins DROP CONSTRAINT IF EXISTS lucky_wheel_spins_source_check;
ALTER TABLE lucky_wheel_spins ADD CONSTRAINT lucky_wheel_spins_source_check CHECK (source IN ('FREE', 'AD', 'BOUGHT', 'MISSION'));

-- Three pinned personal missions, published from today (owner decision 2026-12-11). Targets are seconds.
INSERT INTO mission_definitions(id,code,version,state,draft,published_revision,effective_from) VALUES ('6a1d0b54-3f3e-4c51-9d1a-0c6e0f7a1010','DAILY_PLAY_TIME_10',1,'PUBLISHED','{"code":"DAILY_PLAY_TIME_10","scope":"PERSONAL","action":"PLAY_TIME","period":"DAILY","difficulty":"EASY","target":600,"reward":{"xp":20,"gold":100,"gems":0,"contributionPoints":0,"wheelSpins":0},"pinned":true}',1,'2026-12-01');
INSERT INTO mission_revisions(definition_id,revision,config,effective_from,target,reward_xp,reward_gold,reward_gems) VALUES ('6a1d0b54-3f3e-4c51-9d1a-0c6e0f7a1010',1,'{"code":"DAILY_PLAY_TIME_10","scope":"PERSONAL","action":"PLAY_TIME","period":"DAILY","difficulty":"EASY","target":600,"reward":{"xp":20,"gold":100,"gems":0,"contributionPoints":0,"wheelSpins":0},"pinned":true}','2026-12-01',600,20,100,0);
INSERT INTO mission_definitions(id,code,version,state,draft,published_revision,effective_from) VALUES ('6a1d0b54-3f3e-4c51-9d1a-0c6e0f7a1030','DAILY_PLAY_TIME_30',1,'PUBLISHED','{"code":"DAILY_PLAY_TIME_30","scope":"PERSONAL","action":"PLAY_TIME","period":"DAILY","difficulty":"NORMAL","target":1800,"reward":{"xp":40,"gold":200,"gems":0,"contributionPoints":0,"wheelSpins":0},"pinned":true}',1,'2026-12-01');
INSERT INTO mission_revisions(definition_id,revision,config,effective_from,target,reward_xp,reward_gold,reward_gems) VALUES ('6a1d0b54-3f3e-4c51-9d1a-0c6e0f7a1030',1,'{"code":"DAILY_PLAY_TIME_30","scope":"PERSONAL","action":"PLAY_TIME","period":"DAILY","difficulty":"NORMAL","target":1800,"reward":{"xp":40,"gold":200,"gems":0,"contributionPoints":0,"wheelSpins":0},"pinned":true}','2026-12-01',1800,40,200,0);
INSERT INTO mission_definitions(id,code,version,state,draft,published_revision,effective_from) VALUES ('6a1d0b54-3f3e-4c51-9d1a-0c6e0f7a1060','DAILY_PLAY_TIME_60',1,'PUBLISHED','{"code":"DAILY_PLAY_TIME_60","scope":"PERSONAL","action":"PLAY_TIME","period":"DAILY","difficulty":"HARD","target":3600,"reward":{"xp":60,"gold":300,"gems":0,"contributionPoints":0,"wheelSpins":1},"pinned":true}',1,'2026-12-01');
INSERT INTO mission_revisions(definition_id,revision,config,effective_from,target,reward_xp,reward_gold,reward_gems) VALUES ('6a1d0b54-3f3e-4c51-9d1a-0c6e0f7a1060',1,'{"code":"DAILY_PLAY_TIME_60","scope":"PERSONAL","action":"PLAY_TIME","period":"DAILY","difficulty":"HARD","target":3600,"reward":{"xp":60,"gold":300,"gems":0,"contributionPoints":0,"wheelSpins":1},"pinned":true}','2026-12-01',3600,60,300,0);

-- Today's personal daily list was fixed before these missions existed; drop it so the next request plans it again.
-- Planning is deterministic: the rotating missions stay the same and the pinned ones are added. Instances already
-- created keep their ids (same owner, definition and day), so progress and claims are kept.
DELETE FROM mission_periods WHERE scope='PERSONAL' AND cadence='DAILY' AND period_start=(CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Bangkok')::date;
