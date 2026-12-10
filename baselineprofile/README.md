# Baseline Profile (#215 B)

`app/src/main/generated/baselineProfiles/` holds the generated profile. It is bundled into every release
(`dev` and `prod`), so Android compiles the cold-start path (splash → login → Home) ahead of time: the first
launches after an install or update skip most JIT and class-verification work. `profileinstaller` installs it on
devices where Play does not.

The generator runs **only the dev flavor** (`com.hienthai.fastowin.dev`) against a **local** dev server. It never
talks to production, and a store build on the same phone is untouched.

## Regenerate (after big changes on the start → Home path)

1. Local Postgres (for example the `ftw-test-pg` container) with an empty database, then seed the dev account and
   start the server built by `:server:installDist`:
   ```powershell
   $env:FASTTOWIN_ENV = 'dev'; $env:DATABASE_URL = 'jdbc:postgresql://127.0.0.1:15432/baseline_dev'
   $env:DATABASE_USER = 'fasttowin'; $env:DATABASE_PASSWORD = 'fasttowin'
   .\gradlew :server:seedDevFullAccount :server:installDist --no-configuration-cache
   $env:SERVER_HOST = '127.0.0.1'; $env:PORT = '8080'; .\server\build\install\server\bin\server.bat
   ```
   On this Windows machine Java also needs `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=<short path>`.
2. Connect an Android 13+ phone (screen unlocked) or an emulator: `adb reverse tcp:8080 tcp:8080`.
3. Generate (about 5–8 minutes; the app opens, signs in to the dev seed account and dismisses its prompts):
   ```powershell
   .\gradlew :app:generateBaselineProfile --no-configuration-cache
   ```
   Another account: `-Pandroid.testInstrumentationRunnerArguments.email=…` and `.password=…`.
4. Check that the profile reaches Home (`grep -c HomeScreenKt app/src/main/generated/baselineProfiles/baseline-prof.txt`
   should be well above zero), review the diff and commit it.

## Measure

Install `app-dev-benchmarkRelease.apk`, sign in once, then compare cold starts (10 each) with
`adb shell cmd package compile -m speed-profile -f com.hienthai.fastowin.dev` (with the profile) against an APK
built without `generated/baselineProfiles` (library profiles only, like the store build before #215). Read
`TotalTime` from `adb shell am start -W …` and the `Fully drawn` line from logcat (MainActivity reports fully drawn
when the startup splash goes away).

Result on 10/12/2026 (Samsung A36, Android 17, median of 10 cold starts):

| Build | First frame | Splash gone (Home usable) |
| --- | ---: | ---: |
| No profile (`compile -m verify`) | 432 ms | 1,018 ms |
| Library profiles only (store build before #215) | 441 ms | 919 ms |
| **With this Baseline Profile** | **401 ms** | **817 ms** |
