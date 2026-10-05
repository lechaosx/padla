# Product decisions

These choices constrain the intended behavior, including future scope. See
[README.md](README.md) for what works now and [ARCHITECTURE.md](ARCHITECTURE.md)
for technical contracts.

**[Explicit]** means requested or clearly endorsed by the user.
**[Implicit]** means selected by an agent; passive acceptance does not change it.

## Experience

- **[Explicit]** Outside working hours, nothing from the work SIM reaches the
  user: the phone does not ring, shows no missed-call notification, and keeps no
  call-history entry.
- **[Explicit]** On a dual-SIM phone, the user chooses which SIM is the work SIM.
- **[Explicit]** Calls to the work SIM outside working hours are rejected.
- **[Explicit]** Calls from contacts are screened like any other call.
- **[Explicit]** The user sets when they are available. Exceptions and schedules
  for individual numbers override that.
- **[Implicit]** Working hours are a weekly schedule in local wall-clock time,
  with at most one shift per day. A shift that ends at or before its start
  continues into the next day.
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
- **[Explicit]** Tapping the Quick Settings tile changes the state as the app
  does, and the tile follows the working hours by itself.
- **[Implicit]** The status notification is silent and says what happens to
  work calls and until when.
- **[Implicit]** Dismissing the status notification hides the status-bar icon
  only until Padla next refreshes it: when the state changes, a call is
  screened, or Padla is opened.
- **[Implicit]** On a locked phone, changing the state from the tile or the
  notification requires unlocking first.
- **[Implicit]** While setup is incomplete, the tile and the status notification
  say so and open Padla.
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
