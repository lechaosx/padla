# Padla.

An Android app that keeps a work SIM quiet outside working hours. Calls to the
work SIM are rejected without ringing or a missed-call notification, and stay in
the call history as blocked calls.

Padla rejects calls to the work SIM outside the weekly working hours set in the
app. With one SIM, that SIM is the work SIM; with two, the user picks it.
Working hours are sets of days that share time intervals, so a day can have
several intervals with pauses between them. Contacts, unknown numbers, and
individual numbers can instead follow their own hours, always ring, or always be
rejected. The main screen, a status notification, and a Quick Settings tile show
the current state (Work, Break, Clocked out, or Overtime; in Czech Práce,
Pauzička, Padla, or Přesčas) and can stop or allow work calls until the working
hours next change. The tile is lit while work calls are rejected. The main
screen also shows today's working time, and the working hours and the own hours
of rules are edited on a screen that shows the resulting week. Tapping the tile
while Padla is off switches it on, and a long press opens the app. When work
calls ring again, a notification lists the calls rejected since the last one.
Padla lists each screened call with the reason for its outcome, and tapping a
call shows how Padla identified the SIM. The app is in English and Czech and
follows the phone's regional preferences, such as the first day of the week.

## Install

Download the APK from the latest tagged GitHub release and open it on the phone
to install or update Padla. In Padla:

1. Allow call screening, the requested permissions, and notifications.
2. On a dual-SIM phone, pick the work SIM. Set the working hours and turn on
   **Padla.**

## Start here

On `x86_64-linux`, the Nix shell provides JDK 21, Gradle, the Android SDK, and
`adb`:

```sh
nix develop
gradle assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Project guide

| Read | For |
| --- | --- |
| [Product decisions](PRODUCT.md) | Intended behavior, future scope, and open product questions |
| [Architecture decisions](ARCHITECTURE.md) | Platform constraints, technical choices, and open technical questions |
| [Maintainer guide](MAINTAINERS.md) | Checks, releases, and source navigation |
| [Engineering guidelines](AGENTS.md) | Change, documentation, and testing policy |
