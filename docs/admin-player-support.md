# Admin player support and verified commerce

The Players dashboard shows three commerce facts for seven Bangkok calendar days,
including the current partial day. Its response carries inclusive `from`, exclusive
`until`, source coverage and the latest retained record time. IAP purchases and
distinct buyers come from `store_purchases.verified_at`; rewarded ad counts come
from `rewarded_ad_grants.verified_at`. These are retained verified receipts and
reward grants, not revenue, client impressions or a claim of provider completeness.
Unavailable storage displays unknown values. The former daily/weekly connection,
average Elo and guest count cards are removed. The existing daily activity chart
retains its own source coverage and freshness.

Only Owner can create a registered player using `POST /admin/api/users`. The form
collects email, display name, an initial password of 12–128 characters with upper
and lower case letters, a digit and a symbol, and a support reason. It uses the
existing Origin, session, CSRF, native dialog and request fences. Pending requests
block dismissal; identical uncertain retries retain their request ID. Abandoned
passwords are cleared when the dialog closes.

V79 adds an explicit per-account `support_email_verification_exempt` flag. Support
creation keeps `email_verified_at` null. Authentication responses and stored client
sessions carry the exemption; the app and WebSocket gate allow gameplay when the
flag is true. Password reset and actual email verification still require their
existing proofs. Refresh reads the current account verification metadata rather
than assuming that a newly issued token proves email ownership.

Account/profile creation, the registration analytics fact, deduplication receipt and
`PLAYER_SUPPORT_CREATE` audit entry commit in one transaction. A collision with an
existing non-deleted email is rejected. Deduplication stores a non-secret payload
fingerprint and player ID; password replay is checked against the account's slow
password hash. Audit summaries record only account and verification flags. The
in-memory admin repository reports provisioning unavailable because it has no
shared authentication database.

Browser coverage is in `e2e/tests/admin-player-metrics.spec.mjs`: data/unknown states,
Owner-only creation, retry IDs, focus restoration, abandoned secrets and pending
guards. Phone and desktop captures are under
`.artifacts/admin-player-metrics-20261015/`. PostgreSQL tests cover creation,
authorization, email collisions, password rules, rollback on audit failure, login
and refresh metadata, and commerce interval boundaries. The shared controller test
covers restored unverified support accounts entering the Playing stage.

## Internal test accounts

An Owner can mark one production account as an internal test account (V90,
`users.is_test_account`, default `false`) so the owner can test freely without
distorting real numbers. The flag lives on the account; nothing is decided by email
or name.

### Turning it on

1. Create or find the account (Players → search → *Xem người chơi*). A support-created
   account from *Tạo tài khoản* works; the owner sets its password in the app.
2. In the profile's *Tài khoản test nội bộ* panel choose *Bật tài khoản test* and give
   a reason. This calls `POST /admin/api/users/{id}/test-account` with
   `{ "enabled": true, "reason", "requestId" }`.
3. Optionally choose *Cấp gói full* (`POST /admin/api/users/{id}/test-pack`,
   `{ "reason", "requestId" }`). It only works while the flag is on.

Both endpoints are Owner-only and use the same Origin, session, CSRF and request-ID
fences as `POST /admin/api/users`. Operator and Support see the state but no buttons.
Changing the flag writes `PLAYER_TEST_ACCOUNT` to `admin_audit` with
`testAccount=old/new`, only when the value actually changes, and sends an admin
alert. The pack writes `PLAYER_TEST_PACK` with the applied deltas.

### The full pack

`TestAccountPack` raises, never lowers: Gold to 1,000,000, Gems to 100,000 and XP to
level 30 (above every mode unlock). It adds every frame and title (catalog plus the
progress-earned bronze/silver/gold/perfect/persistent frames and champion/speed/
diligent titles) as `player_cosmetics` receipts. The balance change is one
`ADMIN_TEST_PACK` wallet entry keyed by the request ID, so a retry applies once; a
later request tops the account up again. It never writes matches, stats,
achievements, check-ins, missions or season data. Seasonal reward frames are not
included because they only exist as season receipts.

### What excludes a test account

| Area | Rule |
| --- | --- |
| Player overview | Totals, registered/guest/playable counts, recorded results, Elo and clan members skip flagged profiles. *Trận đấu hôm nay* skips any match with a flagged participant. |
| Commerce overview | IAP purchases/buyers and rewarded-ad grants by flagged accounts are skipped. |
| Analytics (`analytics_*`) | Registrations, item spend/purchases/buyers/top items and store revenue facts are filtered at read time through `analytics_subject_links`. |
| Activity chart (`activity_*`) | Connected-account observations of flagged accounts are not counted. |
| Leaderboards | Global Elo, current season, gold and gem boards skip flagged accounts (they also see no own rank). The season archive is written without them and is filtered on read. |
| Friend leaderboard | Flagged accounts are hidden from other players' friend boards; a flagged viewer still sees their own row. |
| Clans | Clans made only of flagged accounts are left out of the level/gold/gem clan boards, the clan list and clan search. In a mixed clan, flagged members are not counted in the board's member count or member Elo. The flagged owner can still open their own clan. |
| Clan race | Donations and mission claims by flagged accounts add no race score. |
| Matchmaking | The quick-match queue pairs a test account only with another test account or a bot. Private rooms, invitations and tournaments are unchanged. |
| Daily play quota | Flagged accounts are never charged and always show the full daily allowance; in a mixed private room only the real players are charged. |

Exclusion is applied when data is read, so turning the flag off makes that account's
history count again from then on. Turn it off only for an account that was flagged by
mistake. Facts already removed from identity (deleted accounts) cannot be filtered.

Known limits: a mixed clan's level and donation totals still include what a flagged
member contributed, and public rooms/tournaments are joinable like any other. Keep the
test account out of real clans and use password rooms when testing with real players.

Coverage: `PostgresTestAccountTest` (Owner/CSRF/audit, pack, overview/commerce,
leaderboards and season archive, clan boards/list and friend board, quota), `PostgresAnalyticsRepositoryTest`,
`ClanRaceScoringPostgresTest`, `MatchmakingQueueTest` and
`e2e/tests/admin-test-account.spec.mjs` (360 px and 1440 px, role visibility).
