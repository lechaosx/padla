# Padla.

An Android app that keeps work calls quiet outside working hours. Work calls are
rejected without ringing or a missed-call notification, and stay in the call
history as blocked calls.

Each SIM card is Personal, Work, or Mixed. Padla leaves a Personal SIM alone
and screens calls on Work and Mixed SIMs. Roles are chosen on the SIM cards
screen. Padla remembers the role of each card, also while it is out of the
phone, and asks for the role of a new card on the main screen and with a
notification that opens it. The roles stay with the phone: restored from a
backup, Padla asks for them again. A card shows as its slot and carrier, with
its number, which the user can enter when Android does not know it.

Padla rejects work calls outside the working hours set in the app. Working
hours are one ordered list of hour rules, like the caller rules: the first rule
that covers a moment says whether work calls ring then, and at any other time
they are rejected. Working days apply on a set of days during one or more
intervals, when work calls ring, so a week with a lunch pause is one rule. An
exception makes the user available or unavailable from one moment until another,
such as for half an hour or a vacation; a new one goes to the top of the list.
The working days make the plan, Work or Clocked out, and where exceptions differ
from it the state is Break or Overtime.

One ordered list of rules says who a caller is: a work caller who follows the
working hours or their own hours, a personal caller who always rings, or a
blocked work caller who is always rejected. A rule applies to a contact with all
of its numbers, to a typed number, to a label from the Contacts app, to all
contacts, or to unknown numbers. A rule for a contact with several numbers can
apply to all of them or to one, such as its work number. The first rule that
matches decides; everyone else is a work caller on a Work SIM and a personal
caller on a Mixed SIM. A rule can apply only from one moment until another,
and calls outside that span go on to the next rule. A rule is added and edited
in a dialog that stores it only on Save, the rules are reordered by dragging,
and a swipe deletes a rule with a chance to undo. A rule that earlier rules
keep from ever deciding is marked.

The main screen, a status notification, and a Quick Settings tile show the
current state (Work, Break, Clocked out, or Overtime; in Czech Práce, Pauzička,
Padla, or Přesčas) and can stop or allow work calls until the plan next
changes, with an exception on top. The main screen shows today's timeline under
the state. On the Working hours screen, a week chart of the coming days with the
exceptions hatched in heads the list, where rules are added and edited in an
editor, reordered by dragging, and deleted by a swipe with a chance to undo. An
exception's presets suit its effect, and a warning marks a rule that never
applies or changes nothing. The main screen previews the working hours with the
same week chart and a line on the exceptions, the callers by what they get:
who always rings, who follows the working hours or their own, and who never
rings, and each SIM card's role. Each section opens its screen. Ended
exceptions and caller rules disappear by themselves. The switch beside the
state on the main screen turns Padla on and off. While Padla cannot screen
calls, the main screen says what happens to work calls, the first thing Padla
lacks, and offers the one fix for it. The tile is lit while work calls are rejected. The own hours of caller
rules are edited on a screen that shows the resulting week. Tapping the tile while Padla
is off switches it on, and a long press opens the app. When work calls ring
again, or Padla is switched off, a notification lists the calls rejected since
the last one and counts those that rang because Padla could not screen them.
When something outside Padla breaks its setup, such as a contact a rule lets
ring being deleted or a SIM card without a role, one quiet notification says so
and opens the fix, and the main screen marks it with ⚠. Padla keeps
the rejected calls of the last 30 days, grouped by the stretches of work, break,
or time off they arrived in. The main screen shows the latest few, and on
the screen of rejected calls a swipe deletes a call with a chance to undo.
Tapping a call shows why it was rejected, its number, its SIM, and the rule. The app
is in English and Czech and follows the phone's regional preferences, such as
the first day of the week.

## Install

Download the APK from the latest tagged GitHub release and open it on the phone
to install or update Padla. In Padla:

1. Follow the main screen: it asks for call screening, the phone and contacts,
   and a Work or Mixed SIM card, one at a time.
2. Set the working hours and turn on **Padla.** It asks to notify once it
   starts.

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
