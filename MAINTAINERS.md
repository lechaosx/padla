# Maintainer guide

Use the [root setup](README.md#start-here) before running checks.

## Verification

| Surface | Command |
| --- | --- |
| Android lint (warnings are errors) | `gradle lint` |
| Unit tests | `gradle testDebugUnitTest` |
| Debug APK | `gradle assembleDebug` |
| Screen renders | `gradle testDebugUnitTest -Prender --rerun` |

Screen renders are images to inspect after a UI change, not assertions. They
land in `app/build/outputs/roborazzi/`.

The `padla-debug` APK that CI uploads is signed with a fresh debug key, so it
cannot update an installed Padla.

## Phone checks

Screening, notifications, the tile, the refresh alarm, and the system permission
dialogs need a real phone with the call-screening role, and a second phone to
place calls from. A call missing from the rejected calls rang; a rejected call
shows why and on which SIM.

On HyperOS, allow Autostart for Padla in its app settings. To see when the next
refresh is due:

```sh
adb shell dumpsys alarm | grep -A3 io.github.lechaosx.padla
```

## Releases

Push a `v<semver>` tag, such as `v1.2.0` or `v1.3.0-rc.1`; a suffix after `-`
makes a GitHub pre-release. Minor and patch must stay below 1000.

The release workflow signs the APK with the keystore in the repository secret
`PADLA_KEYSTORE_BASE64` (`base64 -w0 padla.jks`).

Keep a private backup of the keystore: Android installs an update only if it is
signed with the same key. To create one:

```sh
keytool -genkeypair -keystore padla.jks -storetype PKCS12 -alias padla -keyalg RSA -keysize 4096 -validity 36500 -storepass android -keypass android -dname CN=Padla
```

## Source navigation

Tests live in [app/src/test](app/src/test/kotlin/io/github/lechaosx/padla), named
after the source file or behavior they cover.

| Find | Start at |
| --- | --- |
| Screening a call and identifying its SIM | [ScreeningService](app/src/main/kotlin/io/github/lechaosx/padla/ScreeningService.kt), [RingingSim](app/src/main/kotlin/io/github/lechaosx/padla/RingingSim.kt) |
| Hour rules, global state, and the screening decision | [Hours](app/src/main/kotlin/io/github/lechaosx/padla/Hours.kt), [Policy](app/src/main/kotlin/io/github/lechaosx/padla/Policy.kt) |
| Caller rules, matching, and contact lookups | [CallerRules](app/src/main/kotlin/io/github/lechaosx/padla/CallerRules.kt), [Contacts](app/src/main/kotlin/io/github/lechaosx/padla/Contacts.kt) |
| SIM roles and restored backups | [Sims](app/src/main/kotlin/io/github/lechaosx/padla/Sims.kt) |
| Readiness and setup | [Setup](app/src/main/kotlin/io/github/lechaosx/padla/Setup.kt) |
| Refresh, its triggers, and clock jumps | [Refresh](app/src/main/kotlin/io/github/lechaosx/padla/Refresh.kt) |
| Notifications, summaries, attention, and the tile | [Notifications](app/src/main/kotlin/io/github/lechaosx/padla/Notifications.kt), [Summary](app/src/main/kotlin/io/github/lechaosx/padla/Summary.kt), [Attention](app/src/main/kotlin/io/github/lechaosx/padla/Attention.kt), [StateTile](app/src/main/kotlin/io/github/lechaosx/padla/StateTile.kt) |
| Configuration and the journal of rejected calls | [Storage](app/src/main/kotlin/io/github/lechaosx/padla/Storage.kt), [Journal](app/src/main/kotlin/io/github/lechaosx/padla/Journal.kt) |
| Screens, navigation, and permission requests | [App](app/src/main/kotlin/io/github/lechaosx/padla/ui/App.kt), [renders](app/src/test/kotlin/io/github/lechaosx/padla/ui/ScreenRenders.kt) |
| Main screen | [HomeScreen](app/src/main/kotlin/io/github/lechaosx/padla/ui/HomeScreen.kt) |
| Rule lists and editors | [Rules](app/src/main/kotlin/io/github/lechaosx/padla/ui/Rules.kt), [HourRules](app/src/main/kotlin/io/github/lechaosx/padla/ui/HourRules.kt), [Outcomes](app/src/main/kotlin/io/github/lechaosx/padla/ui/Outcomes.kt), [SwipeToDelete](app/src/main/kotlin/io/github/lechaosx/padla/ui/SwipeToDelete.kt) |
| Rejected calls screen | [Calls](app/src/main/kotlin/io/github/lechaosx/padla/ui/Calls.kt) |
| Time controls and week charts | [Spans](app/src/main/kotlin/io/github/lechaosx/padla/ui/Spans.kt), [Ranges](app/src/main/kotlin/io/github/lechaosx/padla/ui/Ranges.kt), [Week](app/src/main/kotlin/io/github/lechaosx/padla/ui/Week.kt) |
| Colors and type | [Theme](app/src/main/kotlin/io/github/lechaosx/padla/ui/Theme.kt) |
| Strings and translations | [English](app/src/main/res/values/strings.xml), [Czech](app/src/main/res/values-cs/strings.xml) |
| Build, signing, and versioning | [app/build.gradle.kts](app/build.gradle.kts), [release workflow](.github/workflows/release.yml) |
