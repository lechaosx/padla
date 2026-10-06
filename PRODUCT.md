# Product decisions

These choices constrain the intended behavior, including future scope. See
[README.md](README.md) for what works now and [ARCHITECTURE.md](ARCHITECTURE.md)
for technical contracts.

**[Explicit]** means requested or clearly endorsed by the user.
**[Implicit]** means selected by an agent; passive acceptance does not change it.

## Experience

- **[Explicit]** Outside working hours, a call to the work SIM neither rings
  nor shows a missed-call notification.
- **[Explicit]** Rejected calls stay in the call history as blocked calls.
- **[Explicit]** Padla screens one work SIM with one working-hours schedule.
- **[Explicit]** With exactly one SIM, that SIM is the work SIM, whichever SIM
  it is, and Padla never asks about or shows the SIM.
- **[Explicit]** With two or more SIMs, the user chooses the work SIM, and is
  asked again when the chosen SIM is not among them.
- **[Implicit]** Without a SIM, Padla has no work SIM and cannot be switched on.
- **[Explicit]** Calls to the work SIM outside working hours are rejected.
- **[Explicit]** Calls from contacts are screened like any other call.
- **[Explicit]** The user sets when they are available. Exceptions and schedules
  for individual numbers override that.
- **[Explicit]** Working hours are flexible: a day can have several time
  intervals with pauses between them, one set of intervals can apply to several
  days, and any combination is easy to reach.
- **[Explicit]** Editing the working hours never stacks one dialog on another.
- **[Explicit]** Every block of working hours keeps at least one interval. Days
  leave the schedule by deselecting them or deleting their block.
- **[Explicit]** A section that opens an editor looks the same on every screen:
  its heading and a preview with a chevron, and the whole section opens it.
- **[Implicit]** Working hours and rules are edited in place, without a save
  step, on screens that show the resulting week.
- **[Implicit]** Working hours are a weekly schedule in local wall-clock time.
- **[Implicit]** Working hours are blocks that each apply a list of time
  intervals to a set of weekdays. Working time is every moment that an interval
  of any block covers.
- **[Implicit]** An interval that ends before its start continues into the next
  day.
- **[Implicit]** An interval that ends at its start lasts 24 hours.
- **[Implicit]** The own hours of groups and numbers are schedules of the same
  form as the working hours.
- **[Explicit]** Contacts and unknown numbers can each follow the working hours,
  always be allowed, always be rejected, or have their own hours. Withheld
  numbers count as unknown.
- **[Explicit]** A number can follow the working hours, always be allowed,
  always be rejected, or have its own hours.
- **[Explicit]** A rule for the caller's number takes precedence over the rule
  for its group, and a group's rule over the working hours.
- **[Explicit]** The user can stop work calls during working hours or allow them
  outside, until the working hours next start or end. Group and number rules
  still take precedence.
- **[Implicit]** Switching Padla off or on cancels such an override.
- **[Implicit]** Editing the working hours keeps an override and its end time.
- **[Explicit]** The current state is always visible.
- **[Explicit]** The current state shows as a status-bar icon and in a Quick
  Settings tile.
- **[Implicit]** Each state has its own color, warm while work calls ring and
  cool while they are rejected.
- **[Explicit]** The main screen has one on/off control, the switch at its top.
  While Padla is off, the switch calls for attention.
- **[Explicit]** Padla's mark is a desk-phone handset resting on its rest: the
  work phone at rest.
- **[Explicit]** In the status-bar and tile icons, the handset rests while work
  calls are rejected and is lifted and shaking while they ring.
- **[Explicit]** Padla's mark is not a letter sign, which reads like a parking
  sign.
- **[Explicit]** Padla's mark does not suggest a time of day, because working
  hours can be at any time.
- **[Explicit]** The Quick Settings tile is lit while the user cannot be
  reached: while work calls are rejected. It is unlit while they ring and while
  Padla is off.
- **[Explicit]** Tapping the Quick Settings tile toggles the state and never
  opens the app.
- **[Implicit]** Tapping the tile while Padla is off switches Padla on.
- **[Explicit]** Tapping the tile while Padla is on stops or allows work calls
  as the app does.
- **[Implicit]** When the working hours never change, the tile shows the state
  but cannot be tapped, because work calls cannot be stopped or allowed until a
  change.
- **[Explicit]** The tile follows the working hours by itself.
- **[Implicit]** A long press on the tile opens Padla.
- **[Implicit]** The status notification is silent and says what happens to
  work calls and until when.
- **[Implicit]** Dismissing the status notification hides the status-bar icon
  only until Padla next refreshes it: when the state changes, a call is
  screened, or Padla is opened.
- **[Implicit]** On a locked phone, changing the state from the tile or the
  notification requires unlocking first.
- **[Implicit]** While setup is incomplete, including while there is no work
  SIM, the tile and the status notification say so.
- **[Implicit]** While setup is incomplete, the tile cannot be tapped.
- **[Implicit]** Tapping the status notification opens Padla.
- **[Implicit]** Switching Padla on requires a work SIM.
- **[Explicit]** The current state is one of Work (working hours), Break
  (working hours with work calls stopped), Clocked out (outside working hours),
  or Overtime (outside working hours with work calls allowed).
- **[Implicit]** A master switch turns Padla off, and then no call is rejected.
- **[Implicit]** Padla can be switched on without permission to notify; it then
  rejects calls without showing the status or summaries.
- **[Implicit]** When work calls start ringing again after being rejected, a
  notification lists the calls rejected since the last summary: when working
  hours start, a break ends, or overtime starts, also if Padla was switched off
  and on in between.
- **[Implicit]** Each rejected call is in one summary, and there is none if no
  call was rejected.

## Scope and distribution

- **[Explicit]** Padla screens calls without becoming the default phone app.
- **[Explicit]** SMS handling is out of scope for now.
- **[Explicit]** The app is in English and Czech.
- **[Explicit]** The states are named Work, Break, Clocked out, and Overtime in
  English, and Práce, Pauzička, Padla, and Přesčas in Czech.
- **[Explicit]** The language, the first day of the week, day names, and date
  and time formats follow the system locale, including its regional
  preferences.
- **[Explicit]** The target device is a Poco X7 on HyperOS 3.
- **[Explicit]** Padla is sideloaded, not published on Google Play.
- **[Explicit]** A release is a commit tagged `v<semver>`.

## Open questions

- Should Padla hide notifications for SMS that reach the work SIM outside
  working hours?
