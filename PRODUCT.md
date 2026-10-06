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
- **[Explicit]** On a dual-SIM phone, the user chooses which SIM is the work SIM.
- **[Explicit]** Calls to the work SIM outside working hours are rejected.
- **[Explicit]** Calls from contacts are screened like any other call.
- **[Explicit]** The user sets when they are available. Exceptions and schedules
  for individual numbers override that.
- **[Explicit]** Working hours are flexible: a day can have several time
  intervals with pauses between them, one set of intervals can apply to several
  days, and any combination is easy to reach.
- **[Explicit]** Editing the working hours never stacks one dialog on another.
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
  always be allowed, or have their own hours. Withheld numbers count as unknown.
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
- **[Implicit]** Padla's mark is "P.": the full stop ends the working day. In
  the status-bar and tile icons, the full stop rings while work calls ring.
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
- **[Implicit]** While setup is incomplete, the tile and the status notification
  say so.
- **[Implicit]** While setup is incomplete, the tile cannot be tapped.
- **[Implicit]** Tapping the status notification opens Padla.
- **[Implicit]** Switching Padla on requires a work SIM.
- **[Explicit]** The current state is one of Práce (working hours), Pauzička
  (working hours with work calls stopped), Padla (outside working hours), or
  Přesčas (outside working hours with work calls allowed).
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
- **[Explicit]** The state names Práce, Pauzička, Padla, and Přesčas are Czech in
  every language.
- **[Explicit]** The target device is a Poco X7 on HyperOS 3.
- **[Explicit]** Padla is sideloaded, not published on Google Play.
- **[Explicit]** A release is a commit tagged `v<semver>`.

## Open questions

- Should Padla hide notifications for SMS that reach the work SIM outside
  working hours?
