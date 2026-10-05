# Padla.

An Android app that keeps a work SIM quiet outside working hours. Calls to the
work SIM are rejected and removed from the call history, so nothing from work
shows up on the phone after hours.

Right now one switch rejects every call to the chosen work SIM. Padla lists each
screened call along with how it identified the SIM. Working hours and per-number
rules are [future scope](PRODUCT.md).

## Install

Download the APK from the latest GitHub release and open it on the phone. CI
runs also publish a `padla-debug` APK. In Padla:

1. Allow call screening and the requested permissions.
2. Pick the work SIM and turn on **Reject work calls**.

## Start here

On `x86_64-linux`, the Nix shell provides JDK 21, the Android SDK, and `adb`:

```sh
nix develop
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Project guide

| Read | For |
| --- | --- |
| [Product decisions](PRODUCT.md) | Intended behavior, future scope, and open product questions |
| [Architecture decisions](ARCHITECTURE.md) | Platform constraints, technical choices, and open technical questions |
| [Maintainer guide](MAINTAINERS.md) | Checks, releases, and source navigation |
| [Engineering guidelines](AGENTS.md) | Change, documentation, and testing policy |
