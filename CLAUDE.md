# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Single-module Android app (`:app`, package `com.antonio.samir.meteoritelandingsspots`) listing NASA's
meteorite landings: searchable, sortable by distance from the user, shown on a map. Kotlin, 100%
Compose, Hilt, Room, Paging 3, WorkManager, Navigation 3. Android only — there is no iOS project.

## Setup

JDK 21. Two untracked files:

- `app/src/main/res/values/secret.xml` — `<string name="key_map">` with a Google Maps key. Required
  for resource merging; any placeholder string works (CI writes `CI_PLACEHOLDER_KEY`).
- `app/production.properties` — release signing (`keyStore`, `keyAlias`, `keyStorePassword`).
  Without it the release variant builds **unsigned**. There is deliberately no fallback to the debug
  key (its keystore `app/dev_key.jks` and password are public in the repo). Do not read or print
  this file or `secret.xml`.

## Commands

```bash
./gradlew :app:assembleDebug                 # debug build, installs as ...meteoritelandingsspots.dev
./gradlew :app:testDebugUnitTest             # JVM unit tests (JUnit4, MockK, Turbine, Robolectric)
./gradlew :app:lintDebug                     # lint; errors fail the build, no baseline
./gradlew :app:assembleRelease :app:bundleRelease   # R8 + resource shrinking; what CI also builds
./gradlew :app:connectedDebugAndroidTest     # instrumented tests (needs a device/emulator)

# single test class / method
./gradlew :app:testDebugUnitTest --tests "*.AddressServiceImplTest"
./gradlew :app:testDebugUnitTest --tests "*.MeteoriteListViewModelTest.someTestName"
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.antonio.samir.meteoritelandingsspots.features.NavigationTest
```

CI (`.github/workflows/ci.yml`) stubs `secret.xml`, then runs assembleDebug, unit tests, lint and
the unsigned release build. Run the release build after changing anything reflective
(serialization, Hilt, Room) — only it exercises R8.

## Architecture

Layers follow Google's recommended architecture; nothing above `data/` touches platform APIs
(location, geocoder, connectivity) directly — each sits behind a repository bound in `di/`.

- **UI** (`features/`, `designsystem/`): one `ViewModel` per screen exposing a single
  `uiState: StateFlow`, collected with `collectAsStateWithLifecycle`. Navigation 3: the back stack
  is a list of `NavigationKey` entries (`MeteoriteNavigation.kt`), ViewModels are scoped per entry,
  and `ListDetailSceneStrategy` shows list and detail side by side on wide windows. A Debug screen
  is reachable only in debug builds (`BuildConfig.DEBUG` in `MainActivity`).
- **Data**: Room is the source of truth and the app is offline-first. The database is created from
  the bundled asset `app/src/main/assets/meteorites_v2.db` (~45,700 rows, schema **v1**) and
  migrated to v2 on first open by `MIGRATION_1_2`. Exported schemas live in `app/schemas/`. Don't
  open the asset DB with a writing sqlite client — it creates `-shm`/`-wal` files next to it; use
  `sqlite3 "file:...meteorites_v2.db?immutable=1"`.
- **Remote feed**: `FetchMeteoriteList` downloads NASA's dataset by CKAN resource UUID (see README
  for why the old Socrata API and the "Meteorite Landings API" catalog entry must not be used).
  Only the Debug screen calls it; normal use relies on the bundled database.
- **Address recovery**: `StartAddressRecover` enqueues `AddressRecoverWorker` (HiltWorker; the
  manifest removes WorkManager's default initializer so `HiltWorkerFactory` is used), which runs
  `AddressServiceImpl`: walks rows lacking an address with an id cursor, reverse-geocodes them via
  `GeocoderDataSource` (`Found` / `NotFound` / `Failed`), and records completion in
  `AddressRecoveryStore` (a DataStore in `noBackupFilesDir`) so the pass runs once. A whole batch
  of `Failed` aborts the pass as transient.
- **Unknown locations**: NASA uses `0,0` for "unknown", and some rows are out of range (one is on
  Mars). `MeteoriteEntity.toDomain()` maps those to null lat/lng; the DAO's distance ordering sorts
  them last and the geocoding queue skips them. Keep these three places consistent.
- **Search**: `MeteoriteLocalRepositoryImpl.prepareFilter` lowercases, trims and escapes GLOB
  wildcards before the DAO query.
- **Preferences**: DataStore for theme and the dismissed location prompt (`UIModule`).
- **Location**: approximate only (`ACCESS_COARSE_LOCATION`); don't add fine or background location
  — the privacy policy and Play Data safety form depend on it.

Unit-test fakes for repositories and stores are in `app/src/test/.../testing/Fakes.kt`;
`MeteoriteLocalRepositoryImplTest` runs real Room queries in memory under Robolectric.

## Build configuration notes

- Versions are in `gradle/libs.versions.toml`. `compileSdk` is 37.1 (a minor API level) because
  Compose BOM 2026.12 requires it; `targetSdk` is 37, `minSdk` 30.
- `app/build.gradle.kts` forces `kotlin-metadata-jvm` to the Kotlin version so Hilt can read
  Kotlin 2.5 metadata; remove that block once Dagger supports Kotlin 2.5.
- `privacy-policy.html` must stay in step with what the app collects.
