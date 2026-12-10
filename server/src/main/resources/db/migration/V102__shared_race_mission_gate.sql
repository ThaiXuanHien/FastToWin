-- ADR 0002: statement triggers on clans / clan_members / users take the race-mission gate in SHARED mode.
-- Exclusive holders (race settlement, membership changes, admin, account deletion) still block every such
-- statement; ordinary player writes (trophies, donations, logo, roles) no longer serialize the whole server.
-- Compatible with older server builds, which take the exclusive gate before these statements.
CREATE OR REPLACE FUNCTION clan_race_gate() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  PERFORM pg_advisory_xact_lock_shared(7421092187355);
  RETURN NULL;
END $$;
