# Padla.

An Android app that keeps work calls quiet outside working hours. Work calls are
rejected without ringing or a missed-call notification, and stay in the call
history as blocked calls. The app is in English and Czech.

## How it works

**SIM cards.** Each SIM card is Personal, Work, or Mixed. Padla leaves a
Personal SIM alone and screens calls on Work and Mixed SIMs. It remembers each
card's role, also while the card is out, and asks for the role of a new card.
After a restore from backup, it asks again.

**Working hours.** One ordered list of rules says when work calls ring; the
first rule that covers a moment decides, and at any other time they are
rejected. Working days cover a set of days during one or more intervals, so a
week with a lunch pause is one rule. An exception makes you available or
unavailable for a while, from half an hour to a vacation.

**Callers.** A second ordered list says who a caller is: a work caller who
follows the working hours or their own hours, a personal caller who always
rings, or a blocked work caller who is never let through. A rule applies to a
contact, a number, a label from the Contacts app, all contacts, or unknown
numbers, and can be limited to a span of time. Everyone else is a work caller
on a Work SIM and a personal caller on a Mixed SIM.

**State.** The main screen, a status notification, and a Quick Settings tile
show the current state: Work, Break, Clocked out, or Overtime. One tap stops or
allows work calls until the plan next changes. The tile is lit while work calls
are rejected.

**Rejected calls.** When work calls ring again, a notification lists the calls
rejected meanwhile. Padla keeps rejected calls for 30 days and shows why each
was rejected. If something outside Padla breaks its setup, such as a deleted
contact that a rule lets ring, a quiet notification says so and opens the fix.

## Install

Download the APK from the latest tagged GitHub release and open it on the phone
to install or update Padla. Then follow the main screen: it asks for call
screening, the phone and contacts, and a Work or Mixed SIM card, one at a time.
Set the working hours and turn on **Padla.**

## Start here

On `x86_64-linux`, the Nix shell provides the JDK, Gradle, the Android SDK, and
`adb`:

```sh
nix develop
gradle assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Project guide

| Read | For |
| --- | --- |
| [Product decisions](PRODUCT.md) | Anyone deciding product behavior: intended behavior, future scope, and open product questions |
| [Architecture decisions](ARCHITECTURE.md) | Developers changing code: platform constraints, mechanisms and their rationale, and open technical questions |
| [Maintainer guide](MAINTAINERS.md) | Anyone building or releasing: checks, phone checks, releases, and source navigation |
| [Engineering guidelines](AGENTS.md) | Coding agents: change, documentation, and testing policy |

Implementation details live beside the relevant code; accepted behavior lives
in tests. Use the maintainer guide to find those sources.
