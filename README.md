# Padla.

An Android app that keeps work calls quiet outside working hours. Work calls are
rejected without ringing or a missed-call notification, and stay in the call
history as blocked calls.

Each SIM card is Personal, Work, or Mixed. Padla leaves a Personal SIM alone,
treats every call on a Work SIM as a work call, and on a Mixed SIM treats only
callers that a rule names as work callers. Padla remembers the role of each
card, also while it is out of the phone, and asks for the role of a new card on
the main screen and with a notification. It shows each card's number when
Android knows it, or its slot and carrier, and the user can name a card.

Padla rejects work calls outside the weekly working hours set in the app.
Working hours are sets of days that share time intervals, so a day can have
several intervals with pauses between them. One list of rules for numbers,
contact labels, all contacts, and unknown numbers lets callers follow the
working hours or their own hours, always ring, or always be rejected.

The main screen, a status notification, and a Quick Settings tile show the
current state (Work, Break, Clocked out, or Overtime; in Czech Práce, Pauzička,
Padla, or Přesčas) and can stop or allow work calls until the working hours next
change. The tile is lit while work calls are rejected. The main screen also
shows today's working time, and the working hours and the own hours of rules are
edited on a screen that shows the resulting week. Tapping the tile while Padla
is off switches it on, and a long press opens the app. When work calls ring
again, a notification lists the calls rejected since the last one. Padla lists
each screened call with its SIM and the reason for its outcome, and tapping a
call shows how Padla identified the SIM. The app is in English and Czech and
follows the phone's regional preferences, such as the first day of the week.

## Install

Download the APK from the latest tagged GitHub release and open it on the phone
to install or update Padla. In Padla:

1. Allow call screening, the requested permissions, and notifications.
2. Choose the role of each SIM card. Set the working hours and turn on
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
