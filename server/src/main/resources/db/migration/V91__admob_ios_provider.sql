-- Rewarded sessions remember which store app (and SSV provider) they belong to.
ALTER TABLE admob_rewarded_sessions
    ADD COLUMN provider VARCHAR(32) NOT NULL DEFAULT 'ADMOB_ANDROID';
ALTER TABLE admob_rewarded_sessions
    ADD CONSTRAINT admob_rewarded_sessions_provider_check CHECK (provider IN ('ADMOB_ANDROID', 'ADMOB_IOS'));
