# Padla.

An Android app that keeps a work SIM quiet outside working hours. Calls to the
work SIM are rejected and removed from the call history, so nothing from work
shows up on the phone after hours.

Padla rejects calls to the chosen work SIM outside the weekly working hours set
in the app. Contacts, unknown numbers, and individual numbers can instead follow
their own hours or always ring. The main screen, a status notification, and a
Quick Settings tile show the current state (Práce, Pauzička, Padla, or Přesčas)
and can stop or allow work calls until the working hours next change. When work
calls ring again, a notification lists the calls rejected since the last one.
The main screen also lists each screened call with the reason for its outcome
and how Padla identified the SIM. The app is in English and Czech.

## Install

Download the APK from the latest tagged GitHub release. Install it the first
time with `adb install`, over a cable or wireless debugging, so that Android can
grant call-history access. Later releases can be opened on the phone to update
it. In Padla:

1. Allow call screening, the requested permissions, running in the
   background, and notifications.
2. Pick the work SIM, set the working hours, and turn on **Padla.**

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
