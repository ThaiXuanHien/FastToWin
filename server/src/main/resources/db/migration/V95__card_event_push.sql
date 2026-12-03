-- Card event pushes (#173): an opt-out category like the others (V84); existing players start opted in.
ALTER TABLE users
    ADD COLUMN push_card_events_enabled BOOLEAN NOT NULL DEFAULT TRUE;
