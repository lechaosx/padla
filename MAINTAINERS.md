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

The notifications, the tile, the refresh alarm, and the system permission
dialogs also need a real phone. On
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
| Screening a call, allowing it when anything fails, and noting the calls Padla could not screen | [ScreeningService](app/src/main/kotlin/io/github/lechaosx/padla/ScreeningService.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/ScreeningServiceTest.kt) |
| Screening decision, global state from the plan and all hour rules, toggling, where a new hour rule goes, warnings and overlaps, and a day's plan | [Policy](app/src/main/kotlin/io/github/lechaosx/padla/Policy.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/PolicyTest.kt) |
| Caller rules, matching, their order, rules that never decide, and what they add up to per kind | [CallerRules](app/src/main/kotlin/io/github/lechaosx/padla/CallerRules.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/CallerRulesTest.kt) |
| Editing a rule as a draft, and undoing a deletion | [Rules](app/src/main/kotlin/io/github/lechaosx/padla/ui/Rules.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/RuleDraftTest.kt) |
| Looking up a caller's contacts and labels, a contact rule's contact, and what a rule stores of its callers | [Contacts](app/src/main/kotlin/io/github/lechaosx/padla/Contacts.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/ContactsTest.kt) |
| Hour rules, working days and exceptions, the first that covers a moment, and when that changes | [Hours](app/src/main/kotlin/io/github/lechaosx/padla/Hours.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/HoursTest.kt) |
| Identifying the SIM | [RingingSim](app/src/main/kotlin/io/github/lechaosx/padla/RingingSim.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/RingingSimTest.kt) |
| SIM roles, remembered SIM cards, and dropping the roles of a restored backup | [Sims](app/src/main/kotlin/io/github/lechaosx/padla/Sims.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/SimsTest.kt), [restore tests](app/src/test/kotlin/io/github/lechaosx/padla/RestoreAgentTest.kt) |
| Refreshing the state surfaces and its triggers, including SIM card changes, and what it skips after a clock jump | [Refresh](app/src/main/kotlin/io/github/lechaosx/padla/Refresh.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/RefreshTest.kt) |
| When a summary is due, what it lists, and the calls Padla could not screen | [Summary](app/src/main/kotlin/io/github/lechaosx/padla/Summary.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/SummaryTest.kt) |
| Status, summary, and attention notifications, their channels, where tapping one leads, and what the toggle is called | [Notifications](app/src/main/kotlin/io/github/lechaosx/padla/Notifications.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/NotificationsTest.kt), [posting tests](app/src/test/kotlin/io/github/lechaosx/padla/PostedNotificationsTest.kt) |
| What needs attention | [Attention](app/src/main/kotlin/io/github/lechaosx/padla/Attention.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/AttentionTest.kt) |
| Quick Settings tile | [StateTile](app/src/main/kotlin/io/github/lechaosx/padla/StateTile.kt) |
| Whether Padla can screen calls, what it lacks first, the step of first setup, and why it is inactive | [Setup](app/src/main/kotlin/io/github/lechaosx/padla/Setup.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/SetupTest.kt) |
| The hero: the state, its lines, the switch, and the button that toggles or fixes what Padla lacks | [HomeScreen](app/src/main/kotlin/io/github/lechaosx/padla/ui/HomeScreen.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/HomeScreenTest.kt), [line tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/HeroTextTest.kt) |
| Configuration and journal | [Storage](app/src/main/kotlin/io/github/lechaosx/padla/Storage.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/StorageTest.kt) |
| Periods of rejected calls, retention, what the main screen shows of them, and undoing their deletion | [Journal](app/src/main/kotlin/io/github/lechaosx/padla/Journal.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/JournalTest.kt) |
| The Working hours screen, the line on exceptions in the main screen's preview, the hour rule editor and its presets, and undoing a rule's deletion | [HourRules](app/src/main/kotlin/io/github/lechaosx/padla/ui/HourRules.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/HourDraftTest.kt), [list tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/WorkingHoursScreenTest.kt) |
| The control of when an exception or a caller rule applies: its presets, its From and Until chips, and their pickers | [Spans](app/src/main/kotlin/io/github/lechaosx/padla/ui/Spans.kt), [flow tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/RangeFlowTest.kt) |
| What an edited rule will do or what is wrong with it, and the status line that says it | [Outcomes](app/src/main/kotlin/io/github/lechaosx/padla/ui/Outcomes.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/OutcomeTest.kt), [layout tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/LayoutTest.kt) |
| The range row of an interval: its chips and length, and what its taps and TalkBack actions pick; how long a span lasts | [Ranges](app/src/main/kotlin/io/github/lechaosx/padla/ui/Ranges.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/RangeTest.kt), [flow tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/RangeFlowTest.kt) |
| Week charts, the day bar, the control of days and intervals, and own hours | [Week](app/src/main/kotlin/io/github/lechaosx/padla/ui/Week.kt) |
| The screen of SIM cards and the main screen's preview of them | [Sims](app/src/main/kotlin/io/github/lechaosx/padla/ui/Sims.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/SimsScreenTest.kt) |
| Swiping a rule or a call away | [SwipeToDelete](app/src/main/kotlin/io/github/lechaosx/padla/ui/SwipeToDelete.kt), [rule tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/RulesScreenTest.kt), [call tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/CallsScreenTest.kt) |
| Screens and navigation, where choosing SIM roles and a notification open, opening Padla from one, and asking for permissions | [App](app/src/main/kotlin/io/github/lechaosx/padla/ui/App.kt), [back stack tests](app/src/test/kotlin/io/github/lechaosx/padla/ui/BackStackTest.kt), [activity tests](app/src/test/kotlin/io/github/lechaosx/padla/MainActivityTest.kt), [renders](app/src/test/kotlin/io/github/lechaosx/padla/ui/ScreenRenders.kt) |
| UI | [HomeScreen](app/src/main/kotlin/io/github/lechaosx/padla/ui/HomeScreen.kt), [Week](app/src/main/kotlin/io/github/lechaosx/padla/ui/Week.kt), [Rules](app/src/main/kotlin/io/github/lechaosx/padla/ui/Rules.kt), [HourRules](app/src/main/kotlin/io/github/lechaosx/padla/ui/HourRules.kt), [Sims](app/src/main/kotlin/io/github/lechaosx/padla/ui/Sims.kt), [Calls](app/src/main/kotlin/io/github/lechaosx/padla/ui/Calls.kt) |
| Colors, type, and the state colors | [Theme](app/src/main/kotlin/io/github/lechaosx/padla/ui/Theme.kt) |
| Strings and translations | [English](app/src/main/res/values/strings.xml), [Czech](app/src/main/res/values-cs/strings.xml) |
| Build, signing, and versioning | [app/build.gradle.kts](app/build.gradle.kts), [release workflow](.github/workflows/release.yml) |
