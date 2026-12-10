-- ADR 0003: casual matches against the server bot are settled (half reward, missions, event cards) but kept out of
-- match history, win stats, Elo, clans and referrals. The flag lets reports tell them apart.
ALTER TABLE matches ADD COLUMN bot_match BOOLEAN NOT NULL DEFAULT FALSE;
