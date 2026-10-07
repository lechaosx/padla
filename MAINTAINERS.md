# Maintainer guide

Use the [root setup](README.md#start-here) before running checks.

## Verification

| Surface | Command |
| --- | --- |
| Android lint (warnings are errors) | `gradle lint` |
| Unit tests | `gradle testDebugUnitTest` |
| Debug APK | `gradle assembleDebug` |
| Screen renders | `gradle testDebugUnitTest -Prender --rerun` |

The screen renders are images for inspection, not assertions: Robolectric draws
each screen in English and Czech, light and dark, and at a larger font scale
into `app/build/outputs/roborazzi/`. Look at them after a UI change.

Each CI run uploads a `padla-debug` APK signed with a fresh debug key. It cannot
update an installed Padla, so use it only for quick checks.

Screening behavior needs a real phone with the call-screening role
and a second phone to place calls from. Padla's rejected calls show why each
was rejected and the SIM it arrived on; a call missing from them rang.

The notifications, the tile, and the refresh alarm also need a real phone. On
HyperOS, check that Autostart is allowed for Padla in its app settings.
`adb shell dumpsys alarm | grep -A3 io.github.lechaosx.padla` shows when the
next refresh is due.

## Releases

Push a `v<semver>` tag, such as `v1.2.0` or `v1.3.0-rc.1`. A suffix after `-`
makes a GitHub pre-release.

The release workflow signs the APK with the keystore in the repository secret
`PADLA_KEYSTORE_BASE64` (`base64 -w0 padla.jks`). The keystore file is the only
secret: its password and key alias are fixed in
[app/build.gradle.kts](app/build.gradle.kts).

Keep a private backup of the keystore. Android installs an update only if it is
signed with the same key. To create a keystore:

```sh
keytool -genkeypair -keystore padla.jks -storetype PKCS12 -alias padla -keyalg RSA -keysize 4096 -validity 36500 -storepass android -keypass android -dname CN=Padla
```

## Source navigation

| Find | Start at |
| --- | --- |
| Screening a call | [ScreeningService](app/src/main/kotlin/io/github/lechaosx/padla/ScreeningService.kt) |
| Screening decision, global state, and overrides | [Policy](app/src/main/kotlin/io/github/lechaosx/padla/Policy.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/PolicyTest.kt) |
| Caller rules, matching, their order, and rules that never decide | [CallerRules](app/src/main/kotlin/io/github/lechaosx/padla/CallerRules.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/CallerRulesTest.kt) |
| Editing a rule as a draft, and undoing a deletion | [Rules](app/src/main/kotlin/io/github/lechaosx/padla/ui/Rules.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/RuleDraftTest.kt) |
| Looking up a caller's contacts and labels, and a contact rule's contact | [Contacts](app/src/main/kotlin/io/github/lechaosx/padla/Contacts.kt) |
| Working hours | [Schedule](app/src/main/kotlin/io/github/lechaosx/padla/Schedule.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/ScheduleTest.kt) |
| Identifying the SIM | [RingingSim](app/src/main/kotlin/io/github/lechaosx/padla/RingingSim.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/RingingSimTest.kt) |
| SIM roles, remembered SIM cards, and asking about new ones | [Sims](app/src/main/kotlin/io/github/lechaosx/padla/Sims.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/SimsTest.kt) |
| Refreshing the state surfaces and its triggers, including SIM card changes | [Refresh](app/src/main/kotlin/io/github/lechaosx/padla/Refresh.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/RefreshTest.kt) |
| When a summary is due and what it lists | [Summary](app/src/main/kotlin/io/github/lechaosx/padla/Summary.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/SummaryTest.kt) |
| Status, summary, and new-SIM notifications | [Notifications](app/src/main/kotlin/io/github/lechaosx/padla/Notifications.kt) |
| Quick Settings tile | [StateTile](app/src/main/kotlin/io/github/lechaosx/padla/StateTile.kt) |
| Setup steps and whether Padla can screen calls | [Setup](app/src/main/kotlin/io/github/lechaosx/padla/Setup.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/SetupTest.kt) |
| Configuration and journal | [Storage](app/src/main/kotlin/io/github/lechaosx/padla/Storage.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/StorageTest.kt) |
| Periods of rejected calls, retention, what the main screen shows of them, and undoing their deletion | [Journal](app/src/main/kotlin/io/github/lechaosx/padla/Journal.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/JournalTest.kt) |
| Overrides on the main screen, their editor, the shared control of when something applies, and undoing an override's deletion | [Overrides](app/src/main/kotlin/io/github/lechaosx/padla/ui/Overrides.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/OverrideUndoTest.kt) |
| Swiping a rule, an override, or a call away | [SwipeToDelete](app/src/main/kotlin/io/github/lechaosx/padla/ui/SwipeToDelete.kt), [rule tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/RulesScreenTest.kt), [call tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/CallsScreenTest.kt) |
| Screens and navigation | [App](app/src/main/kotlin/io/github/lechaosx/padla/ui/App.kt), [renders](app/src/test/kotlin/io/github/lechaosx/padla/ui/ScreenRenders.kt) |
| UI | [HomeScreen](app/src/main/kotlin/io/github/lechaosx/padla/ui/HomeScreen.kt), [ScheduleEditor](app/src/main/kotlin/io/github/lechaosx/padla/ui/ScheduleEditor.kt), [Rules](app/src/main/kotlin/io/github/lechaosx/padla/ui/Rules.kt), [Overrides](app/src/main/kotlin/io/github/lechaosx/padla/ui/Overrides.kt), [Sims](app/src/main/kotlin/io/github/lechaosx/padla/ui/Sims.kt), [Calls](app/src/main/kotlin/io/github/lechaosx/padla/ui/Calls.kt) |
| Colors, type, and the state colors | [Theme](app/src/main/kotlin/io/github/lechaosx/padla/ui/Theme.kt) |
| Strings and translations | [English](app/src/main/res/values/strings.xml), [Czech](app/src/main/res/values-cs/strings.xml) |
| Build, signing, and versioning | [app/build.gradle.kts](app/build.gradle.kts), [release workflow](.github/workflows/release.yml) |
