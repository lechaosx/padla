# Product decisions

These choices constrain the intended behavior, including future scope. See
[README.md](README.md) for what works now and [ARCHITECTURE.md](ARCHITECTURE.md)
for technical contracts.

**[Explicit]** means requested or clearly endorsed by the user.
**[Implicit]** means selected by an agent; passive acceptance does not change it.

## Experience

- **[Explicit]** Outside working hours, a work call neither rings nor shows a
  missed-call notification.
- **[Explicit]** Rejected calls stay in the call history as blocked calls.
- **[Explicit]** Each SIM card has a role. Padla leaves calls on a Personal SIM
  alone. Every call on a Work SIM is a work call. On a Mixed SIM, only calls
  from work callers are.
- **[Explicit]** One working-hours schedule and one global state apply to work
  calls on all Work and Mixed SIMs.
- **[Explicit]** Padla remembers the role of each SIM card, so the role applies
  whenever that card is in the phone, whichever slot it is in.
- **[Explicit]** Calls on a SIM card without a role are not screened. Padla asks
  for its role on the main screen and with a notification, once per card, also
  when it is the only SIM in the phone.
- **[Implicit]** Padla counts a new SIM card as asked about only once the
  notification is posted, so it asks with a notification once notifications
  are allowed.
- **[Explicit]** A SIM card out of the phone keeps its role. Padla lists the
  remembered cards that are out of the phone, and the user can forget them.
- **[Explicit]** Padla shows each SIM card's phone number when Android knows
  it, and otherwise its slot and carrier name.
- **[Implicit]** Padla asks for access to phone numbers with its other
  permissions, and offers it next to the SIM cards while it is missing. Padla
  screens calls without it.
- **[Implicit]** The user can name a SIM card. The name replaces its number.
- **[Implicit]** A SIM card's role shows as a SIM card that is empty for
  Personal, full for Work, and half full for Mixed.
- **[Explicit]** Padla can be switched on while a SIM card in the phone is Work
  or Mixed and its setup is complete.
- **[Explicit]** Work calls outside working hours are rejected.
- **[Explicit]** Calls from contacts are screened like any other call.
- **[Explicit]** The user sets when they are available. Caller rules override
  that.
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
- **[Implicit]** The own hours of a rule are a schedule of the same form as the
  working hours.
- **[Explicit]** One list of caller rules applies on all Work and Mixed SIMs.
  Rules never apply on a Personal SIM.
- **[Explicit]** A rule applies to a number, to the contacts with a contact
  label, to all contacts, or to unknown numbers. Withheld numbers count as
  unknown.
- **[Explicit]** A rule makes its callers follow the working hours, always
  ring, always be rejected, or ring only during their own hours.
- **[Explicit]** A rule for the caller's number takes precedence over a label's
  rule, a label's rule over the rule for all contacts or for unknown numbers,
  and any rule over the SIM's role.
- **[Explicit]** Callers that no rule matches follow the working hours on a Work
  SIM and always ring on a Mixed SIM.
- **[Implicit]** When rules for several labels of a caller apply, the strongest
  mode decides: always rejected, then always ring, then own hours, which ring if
  the own hours of any of those labels cover the moment, then the working hours.
  The journal names the label that decided.
- **[Implicit]** A label rule applies to every contact label with its title, in
  any account. The list of rules marks a label rule whose title no contact label
  has.
- **[Implicit]** All contacts and unknown numbers have no rule until the user
  picks a mode for them. Picking "No rule" removes the rule.
- **[Explicit]** The user can stop work calls during working hours or allow them
  outside, until the working hours next start or end. Caller rules still take
  precedence.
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
  calls are rejected and is lifted, with ring marks beside the phone, while
  they ring.
- **[Implicit]** While Padla screens no calls, because it is off or cannot
  screen them, the status-bar and tile icons show the resting handset struck
  through.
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
  screened, a SIM card is added or removed, or Padla is opened.
- **[Implicit]** On a locked phone, changing the state from the tile or the
  notification requires unlocking first.
- **[Explicit]** While Padla cannot screen calls, because setup is incomplete
  or no SIM card in the phone is Work or Mixed, the main screen, the tile, and
  the status notification show no state. They say that calls are not rejected
  and what to do.
- **[Implicit]** While Padla is on but cannot screen calls, the main screen
  names that state Not screening (Mimo provoz).
- **[Implicit]** While Padla cannot screen calls, the tile cannot be tapped.
- **[Implicit]** Tapping the status notification opens Padla.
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

- Should Padla hide notifications for SMS that reach a Work SIM outside working
  hours?
