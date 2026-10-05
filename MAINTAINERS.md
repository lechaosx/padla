# Maintainer guide

Use the [root setup](README.md#start-here) before running checks.

## Verification

| Surface | Command |
| --- | --- |
| Android lint (warnings are errors) | `./gradlew lint` |
| Unit tests | `./gradlew testDebugUnitTest` |
| Debug APK | `./gradlew assembleDebug` |

Screening and call-log behavior need a real phone with the call-screening role
and a second phone to place calls from. The journal on Padla's main screen
records each screened call and how its SIM was identified.

## Releases

Push a `v<semver>` tag, such as `v1.2.0` or `v1.3.0-rc.1`. A suffix after `-`
makes a GitHub pre-release.

The release workflow signs the APK with these repository secrets:

| Secret | Value |
| --- | --- |
| `PADLA_KEYSTORE_BASE64` | `base64 -w0 padla.jks` |
| `PADLA_KEYSTORE_PASSWORD` | Keystore password |
| `PADLA_KEY_ALIAS` | Key alias |
| `PADLA_KEY_PASSWORD` | Key password |

Create the keystore once and keep a backup. Android installs an update only if
it is signed with the same key:

```sh
keytool -genkeypair -keystore padla.jks -alias padla -keyalg RSA -keysize 4096 -validity 36500
```

## Source navigation

| Find | Start at |
| --- | --- |
| Screening decision | [ScreeningService](app/src/main/kotlin/io/github/lechaosx/padla/ScreeningService.kt) |
| Identifying the SIM | [RingingSim](app/src/main/kotlin/io/github/lechaosx/padla/RingingSim.kt), [tests](app/src/test/kotlin/io/github/lechaosx/padla/RingingSimTest.kt) |
| Call-history cleanup | [CallLogCleanupJob](app/src/main/kotlin/io/github/lechaosx/padla/CallLogCleanupJob.kt) |
| Configuration and journal | [Storage](app/src/main/kotlin/io/github/lechaosx/padla/Storage.kt) |
| UI | [HomeScreen](app/src/main/kotlin/io/github/lechaosx/padla/ui/HomeScreen.kt) |
| Build, signing, and versioning | [app/build.gradle.kts](app/build.gradle.kts), [release workflow](.github/workflows/release.yml) |
