# Meteorite Landings — production-readiness report

Date: 2026-12-20 · App version evaluated: 2.0.1 (19) → 2.1.0 (20) · Nothing is committed; all
changes are in the working tree.

## Verdict

| Store | Verdict | Why |
|---|---|---|
| Google Play | **Go, once the store-side items in "Pending" are done** | No critical or high-severity code issue remains; every criterion scores 4. |
| Apple App Store | **No-go** | There is no iOS app. This repository is a single Android module; nothing here can be submitted to Apple. |

## Scope: what exists and what does not

The request asked for sign-up/login, onboarding, a 14-day free trial, subscription/payment,
navigation and settings to be walked through. Verified by reading every source file and running
the app:

| Flow | Exists? | Notes |
|---|---|---|
| Sign-up / login | No | No accounts, no auth code, no backend. |
| Onboarding | No | The app opens straight on the list. |
| 14-day free trial | No | No billing library, no entitlement logic. |
| Subscription / payment | No | Play Billing is not a dependency. |
| Navigation | Yes | List → detail (two panes on wide windows), new About & privacy screen. |
| Settings | Partly | A light/dark toggle; no settings screen. |
| iOS app | No | Android only. |

I did not invent these features: a trial and subscription need product decisions (price, what is
paid), Play Console products and legal terms that code alone cannot supply. They are listed under
"Pending" as decisions, not as defects.

## Scores

1 = broken, 5 = excellent. Scores cover the Android app only.

| Criterion | Before | After | Basis |
|---|---|---|---|
| Functionality | 3 | 4 | Ran every screen on an API 37 emulator, release build; 56 unit + 5 instrumented tests. |
| UX/UI | 3 | 4 | Screens compared before/after in light, dark, 2× font, landscape. |
| Performance | 4 | 4 | Cold start ~120–230 ms on the emulator; the per-launch geocoding waste is gone. Not benchmarked on a physical device; no baseline profile. |
| Accessibility | 3 | 4 | Semantics tree inspected; 2× font checked. **TalkBack was not run by hand.** |
| Security | 4 | 4 | Manifest, network config, logging and signing read; debug-key fallback removed. |
| Data privacy | 2 | 4 | Permission reduced to approximate; in-app disclosure; policy rewritten (draft, needs hosting and legal review). |
| Stability | 4 | 4 | No crash in any walkthrough; failure paths covered by tests. No field data. |
| Production readiness | 2 | 4 | Signed AAB builds with R8; CI builds the release variant; all dependencies current; lint reports 0 issues. Store-side work is pending. |

## Issues found and what was done

Severity: C = critical, H = high, M = medium, L = low.

| # | Sev | Criterion | Issue and how to reproduce (v2.0.1) | Fix and why it is the right one |
|---|---|---|---|---|
| 1 | H | Data privacy | `privacy-policy.html` described an ad-supported app that collects a Bluetooth address, and did not mention location, Google Maps or geocoding. Open the file. | Rewritten to match what the code does. A wrong policy is a Play policy violation by itself for an app that requests location. Marked as a draft for the publisher to review and host. |
| 2 | H | Data privacy / Play policy | No way to reach privacy information inside the app. Look for any link or screen: none. | New "About and privacy" screen (info button on the list), with the data practices in plain language and a button to the app's system settings. Play requires in-app access for apps using location. |
| 3 | H | Functionality / Performance | The address pass never finished. Launch the app: "Loading addresses: 84%" appears on every launch. It re-fetched the same first 30 rows, which cannot be resolved (mid-ocean, Antarctica), three times per attempt, three attempts per launch — about 270 geocoder calls per launch, forever, and no row behind them was ever reached. | The pass now walks the table with a cursor, distinguishes "no place name here" from "lookup failed", and records completion so it is not scheduled again. Verified on device: one 13-second pass resolved 11 more addresses; the next launch started no work. |
| 4 | M | Functionality | 6,214 meteorites recorded at 0°, 0° (NASA's placeholder for "unknown") showed a map pin in the Gulf of Guinea and a distance from the user. Open any of them, e.g. search "Yamato". | They now have no location: no distance, sorted last when ordering by distance, and the detail shows "location not recorded" instead of a map. Also covers Meridiani Planum, a meteorite found on Mars (longitude 354°), which made the geocoder throw. |
| 5 | M | Functionality | Only 5,000 of 38,401 meteorites could be browsed. Scroll the list: it ends around the letter D. | Removed the `LIMIT 5000`; the list is paged, so a cap served no purpose. |
| 6 | M | Functionality | Theme toggle wrong on a dark-system phone: fresh install, system dark, tap the toggle — nothing changes and the icon shows the wrong state. | The toggle now uses the theme actually rendered rather than the stored preference. |
| 7 | M | UX | System back with search open left the app. Open search, press back twice. | Back closes search first. Covered by an instrumented test. |
| 8 | M | UX | Status-bar icons invisible when the in-app theme differs from the system theme (dark icons on a dark bar). | System bar style follows the app's theme. |
| 9 | M | Data privacy | Precise location was requested to sort a worldwide list by distance. | Only `ACCESS_COARSE_LOCATION` is requested. Distances are shown in whole kilometres, never metres. |
| 10 | M | UX | The location banner could not be declined and returned on every launch. | "Not now" button, remembered. Location can still be enabled from About → system settings. |
| 11 | M | Security | With no signing file, the release build was signed with the debug key, whose keystore and password are public in this repository. | No fallback: the release variant builds unsigned instead, so it cannot be installed or uploaded by mistake. |
| 12 | M | Production readiness | CI never built the release variant, so a missing R8 keep rule would only show up in a shipped build. | CI now runs `assembleRelease` and `bundleRelease`. **Not yet run on GitHub** — I reproduced it locally on a clean copy instead (see Verification). |
| 13 | L | UX | Location banner icon rendered as a solid square. | Drawn untinted. |
| 14 | L | UX / Accessibility | Detail rows showed bare values ("720") with no label or unit, and TalkBack read each row twice. | Visible labels, "720 g", one merged node per row, blank rows hidden. |
| 15 | L | UX | Detail screen did not scroll; the map collapsed in landscape and at large font sizes. | Scrollable, map has a minimum height. |
| 16 | L | UX | A list load error offered no retry; an empty search showed under the heading "Oops…". | Retry button; separate empty state. |
| 17 | L | Accessibility | Blank year read as "Aachen, , Germany"; progress announced twice; offline banner not announced; search field unnamed once text was typed. | Each fixed in the component's semantics. |
| 18 | L | Functionality | Typing `[`, `*` or `?` in search returned nothing or everything; a trailing space from the keyboard returned nothing. | Wildcards are escaped and the query is trimmed. |
| 19 | L | UX | Window background was dark under a light system theme before the first frame. | Light value for the light configuration. |
| 20 | L | Stability | A cancelled geocoding call was swallowed as an ordinary failure; a serializer companion was private (Kotlin 2.5 warning). | Cancellation is rethrown; constants moved out of the companion. |

No critical issue was found.

## Dependencies

Updated in five batches, each followed by debug build, release build (R8), unit tests and lint.
Changelogs were read for every non-patch jump.

| Batch | Change | Result |
|---|---|---|
| 1 | Gradle 9.7.0 → 9.9.4 (checksum verified against gradle.org), AGP 9.3.1 → 9.5.3 | Clean. Added `org.gradle.tooling.parallel=true` (Gradle 9.8+ warning). |
| 2 | Kotlin 2.4.10 → 2.5.0, KSP 2.3.11 → 2.3.16, Hilt 2.60.1 → 2.61, kotlinx-serialization 1.11.0 → 1.13.0 | **Broke**: Hilt 2.61 cannot read Kotlin 2.5 metadata. Resolved by aligning `kotlin-metadata-jvm` with the compiler (the fix its error message asks for). Three new compiler warnings fixed. |
| 3 | activity 1.13.1, lifecycle 2.11.1, paging 3.5.3, room 2.8.5, work 2.12.0, datastore 1.3.0, navigation3 1.2.2, core 1.20.0, okhttp 5.5.1, mockk 1.14.13, robolectric 4.18.1 | Clean. |
| 4 | Compose BOM 2026.08.00 → 2026.12.00 (Compose 1.13.1, Material 3 1.5.0) | Requires compileSdk 37.1; set. targetSdk stays 37. |
| 5 | maps-compose 8.4.0 → 10.0.0 | Its default map colour scheme now follows the system, which would mismatch the in-app theme; the scheme is set explicitly and the hand-written dark JSON style removed. |

Already at latest stable: androidx.hilt 1.4.0, splashscreen 1.2.0, coroutines 1.11.0, material3
adaptive 1.3.0, play-services-location 21.4.0, profileinstaller 1.4.1, retrofit 3.0.0, androidx.test
runner 1.7.0 / ext-junit 1.3.0, junit 4.13.2, turbine 1.2.1, foojay 1.0.0. Nothing had to be pinned.

One workaround to revisit: the `kotlin-metadata-jvm` alignment in `app/build.gradle.kts` can be
deleted when Dagger ships Kotlin 2.5 support.

## Verification

| Check | Result |
|---|---|
| Unit tests | 56 pass (38 before; 18 added for the fixes above). |
| Instrumented tests, API 37 emulator | 5 pass (3 before): navigation, search, back-closes-search, About, Room migration. |
| Lint | 0 errors, 0 warnings (31 warnings before, all outdated-dependency notices). |
| Release build | R8-minified APK 6.7 MB and AAB 8.1 MB, signed with the release key. |
| Release build on emulator | Upgrade install over 2.0.1 and fresh install: list, search, detail, map (light/dark), theme toggle, About, permission grant and "Not now", rotation, activity recreation, offline banner, 2× font. No crash. |
| 16 KB page size | The emulator image is a 16 KB-page image and the app ran on it. |
| Clean copy without signing file or Maps key (what CI sees) | Passed locally: `assembleDebug testDebugUnitTest lintDebug assembleRelease bundleRelease` built in 43 s, 56 tests with 0 failures, 0 lint issues, no Gradle deprecation warnings with `--warning-mode all`. It produced `app-release-unsigned.apk` (6.7 MB) and `app-release.aab` (8.1 MB). The only warning is a harmless manifest-merger note in the unit-test manifest (the WorkManager initializer removal has nothing to remove there). Not run on GitHub itself. |

## Go / no-go checklist — Google Play

Done in code:

- [x] No critical or high-severity defect open
- [x] targetSdk 37; release AAB builds with R8 and resource shrinking
- [x] Version bumped to 2.1.0 (20)
- [x] Only the permissions the app needs; no precise or background location
- [x] Privacy information reachable in-app
- [x] Debug logging stripped from release; no cleartext traffic; one exported activity (launcher)
- [x] All dependencies at latest stable; lint clean
- [x] Tests green

Still needed before release (see Pending):

- [ ] Host the privacy policy and enter its URL in the Play Console
- [ ] Update the Data safety form
- [ ] Confirm the Maps API key is restricted
- [ ] Test the signed AAB on a physical device through an internal testing track
- [ ] Push and confirm CI is green

## Pending — cannot be done from this repository

**Store and account setup**

1. **Privacy policy hosting.** `privacy-policy.html` is a draft. It is not served at
   `samirma.github.io/MeteoriteLandings/privacy-policy.html` (404). Review it, host it, put the
   URL in the Play Console. It is not legal advice.
2. **Data safety form.** Should now declare: approximate location, processed on device only, not
   collected or shared, optional. Remove any declaration of precise location or advertising.
3. **Store listing.** Screenshots (the UI changed), release notes, content rating — not checked.
4. **Play upload key.** The release was signed with the key in `app/production.properties`. I did
   not open that file and cannot confirm it is the key Play expects.

**Third-party credentials**

5. **Maps API key.** Must be restricted to this package and signing certificate in Google Cloud.
   Not verifiable from here.
6. **Crash reporting.** None is integrated. Play Console's Android vitals gives crash and ANR data
   with no SDK and no extra data collection, and the AAB carries the R8 mapping. Adding
   Crashlytics needs a Firebase project and a change to the privacy policy and Data safety form —
   your decision.

**Product decisions**

7. **iOS app.** Does not exist. It is a new project (Swift, or a Kotlin Multiplatform port of the
   data layer), not a fix.
8. **Accounts, onboarding, trial, subscription.** Not present. If wanted, they need a pricing
   decision, Play Billing (and StoreKit on iOS), server-side receipt validation for anything that
   must not be bypassed, terms of service and a refund policy.

**Not verified**

9. Physical-device behaviour: real GPS, OEM skins, devices without Google Play services.
10. TalkBack by hand. The semantics were inspected, not listened to. Two points to check: the
    offline banner announcement and the reading order of the search field.
11. Upgrade from the build currently on Play. I tested upgrading from this repository's 2.0.1;
    I do not know what is live.
12. The live NASA feed refresh. It is reachable only from the debug screen and was not exercised.
13. CI on GitHub. The workflow change has not run there.

**Known limitations left as they are (low)**

- Search does not fold accents ("juarez" does not find "Juárez").
- 7,315 meteorites with no coordinates at all are still not listed, as before.
- The map's own accessibility label is the SDK's "Google Map"; the meteorite is named by the
  screen title and the Location row.
- No baseline profile; English only.
