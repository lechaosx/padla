# Product decisions

These choices constrain the intended behavior, including future scope. See
[README.md](README.md) for what works now and [ARCHITECTURE.md](ARCHITECTURE.md)
for technical contracts.

**[Explicit]** means requested or clearly endorsed by the user.
**[Implicit]** means selected by an agent; passive acceptance does not change it.

## Screening

- **[Explicit]** When Padla is unsure, the call rings: wrongly rejecting a call
  is a deal breaker, while wrongly letting one ring is only annoying.
- **[Explicit]** Work calls outside working hours are rejected: they neither
  ring nor show a missed-call notification.
- **[Explicit]** Rejected calls stay in the call history as blocked calls.
- **[Explicit]** Calls from contacts are screened like any other call.
- **[Explicit]** Contacts in a work profile are contacts, so a colleague saved
  only there is one.
- **[Explicit]** The user sets when they are available; caller rules override
  it.
- **[Explicit]** Padla can be switched on and off at any time.
- **[Explicit]** Padla screens calls while it is on, setup is complete, and a
  SIM card in the phone is Work or Mixed.
- **[Implicit]** Without permission to notify, Padla still rejects calls.

## SIM cards

- **[Explicit]** Each SIM card is Personal, Work, or Mixed, and Padla leaves
  calls on a Personal SIM alone.
- **[Explicit]** One list of working hours and one global state apply to all
  Work and Mixed SIMs.
- **[Explicit]** Padla remembers each card's role in any slot and while the card
  is out of the phone, until the user forgets the card.
- **[Explicit]** Calls on a card without a role are not screened.
- **[Explicit]** Padla asks for the role of a card without one, also when it is
  the only SIM.
- **[Implicit]** A card without a role needs attention until it has one, since
  Personal is the role that leaves its calls alone.
- **[Explicit]** SIM roles stay with the phone. After a restore or a move to
  another phone, Padla rejects no call until the roles are chosen again.
- **[Explicit]** Roles are chosen on the SIM cards screen, where each card opens
  its own screen.
- **[Explicit]** While Padla is Inactive, the hero's button is the main screen's
  only prompt for SIM roles; the SIM cards section stays the general way.
- **[Explicit]** The hero's button and the attention notification open the card
  in question, or the SIM cards screen when several apply.
- **[Explicit]** A card is named by its slot and carrier, with its number when
  there is room.
- **[Explicit]** When Android knows no number for a card, the user can enter it.
- **[Explicit]** Access to phone numbers is asked together with the phone and
  contacts, never on its own.

## Working hours

- **[Explicit]** The working hours are one ordered list of hour rules: the first
  rule that covers a moment decides whether work calls ring, and at any other
  time they are rejected.
- **[Explicit]** An hour rule is working days or an exception. Hour rules only
  change when the user can be reached, never apply to one caller, and govern
  only work callers without own hours.
- **[Explicit]** Working days cover a set of days during one or more intervals,
  and a pause is the gap between intervals.
- **[Explicit]** Different hours on different days are separate rules, not a
  grid of hours per day.
- **[Implicit]** An interval ending before its start runs into the next day; one
  ending at its start lasts 24 hours.
- **[Explicit]** An exception makes the user available or unavailable from one
  moment until another.
- **[Explicit]** The plan is what working days cover, whatever their order: Work
  then, Clocked out otherwise.
- **[Explicit]** Where all the rules differ from the plan, the state is Break or
  Overtime; hour rules bring no state of their own.
- **[Explicit]** Working days above an exception still decide during it, such as
  a call every Friday from nine to ten even on vacation.
- **[Explicit]** A new rule lands where it takes effect: an exception at the
  top, working days below the last exception.
- **[Explicit]** New working days, and those of a new Padla, are weekdays from
  10:00 to 15:00, a deliberately healthy default.
- **[Explicit]** A new exception starts as the opposite of what work calls do
  now.
- **[Explicit]** Without working days, work calls are always rejected. That is
  an ordinary state, with no prompt to add any.
- **[Explicit]** Exceptions and caller rules whose span ended are removed
  automatically.

### Toggle

- **[Explicit]** The main screen, the tile, and the status notification stop or
  allow work calls with one tap: an exception on top until the plan next
  changes. Tapping again while it decides ends it.
- **[Explicit]** When the plan never changes, the toggle adds an exception
  without an end, lasting until the user switches back.
- **[Explicit]** Once an exception has a real end, it cannot lose it.
- **[Implicit]** The toggle never deletes a planned exception, such as a
  vacation, as the tile offers no undo; it adds one on top instead.
- **[Implicit]** An exception without an end decides calls but takes part in no
  warning about the rules below it.

## Callers

- **[Explicit]** One ordered list of caller rules applies on all Work and Mixed
  SIMs, never per SIM.
- **[Explicit]** The first rule that matches the caller decides.
- **[Explicit]** Everyone else is a work caller on a Work SIM and a personal
  caller on a Mixed SIM.
- **[Explicit]** The order of the list makes each outcome clear by itself; there
  is no tool that checks a caller.
- **[Explicit]** Work callers follow the working hours, or their own hours
  whatever the state. Personal callers always ring.
- **[Explicit]** A blocked caller is a work caller who is always rejected. Padla
  is about work availability, not a general call blocker.
- **[Explicit]** Own hours are part of their rule and are edited with the same
  control as working days.
- **[Explicit]** A rule applies to a contact, a typed number, a contact label,
  all contacts, or unknown numbers, which include withheld ones.
- **[Explicit]** A contact rule covers all the contact's numbers, including
  later ones.
- **[Explicit]** A contact can easily have a rule for each of its numbers.
- **[Explicit]** Labels are the Contacts app's labels, and Padla never changes
  them.
- **[Explicit]** Padla never calls its own kinds of callers labels.
- **[Implicit]** A label rule matches every label with its title, in any
  account.
- **[Explicit]** A contact rule whose contact is gone still lets calls from the
  contact's last known numbers ring, but never rejects by them, as they may
  belong to someone else by then.
- **[Explicit]** A rule can apply only within a span; outside it, calls go on to
  the next rule, so a spanned rule never keeps a later one from deciding.
- **[Implicit]** All contacts and unknown numbers each have at most one rule
  without a span.
- **[Explicit]** A new number rule goes to the top; a new label, all-contacts,
  or unknown-numbers rule goes just above everyone else.
- **[Implicit]** A new contact rule goes below the number rules.
- **[Implicit]** A new number or contact rule starts as Personal, any other as
  Work.

## Rule lists

- **[Explicit]** In both rule lists, rules are reordered by dragging, by
  TalkBack, or by keyboard.
- **[Explicit]** A rule is deleted by a swipe either way or a Delete action,
  with undo instead of confirmation.
- **[Explicit]** Adding a rule is the only way to add working days.
- **[Explicit]** After a new rule is saved, the list scrolls to it and
  highlights it.
- **[Explicit]** The list dims a rule whose span has not started and says when
  it starts.
- **[Implicit]** The list marks a rule whose label or contact is gone.

### Warnings

- **[Explicit]** A rule that earlier rules keep from ever deciding is warned
  about, naming those rules.
- **[Explicit]** The row for everyone else is never warned about, as leaving no
  one else is valid.
- **[Explicit]** An hour rule that changes nothing is warned about.
- **[Explicit]** An exception that rules above override in part gets only a
  quiet note. Working days get none, as the week chart already shows the
  exceptions.
- **[Explicit]** No screen shows a rule's position as a count.
- **[Implicit]** Caller warnings come from one earlier rule and the current
  contacts; rules that only together cover a caller do not count.

## Editors

- **[Explicit]** A rule is edited in a full-screen dialog, and nothing is stored
  until the user adds or saves it.
- **[Explicit]** Save is enabled only while the rule differs from the stored
  one.
- **[Explicit]** Closing an editor asks before discarding: always for a new
  rule, and for an existing one once it differs.
- **[Explicit]** An editor's status line shows the warnings of where the rule
  would land.
- **[Explicit]** Editing the working hours never stacks one dialog on another.
- **[Explicit]** Every group of days keeps at least one interval.
- **[Explicit]** The working days editor previews its day as it is edited.
- **[Explicit]** Only new working days offer presets: 10–3, 9–5, and 8–4:30 with
  lunch.
- **[Explicit]** The exception editor asks for the effect first, then when it
  applies.
- **[Explicit]** The exception editor notes when the exception overlaps another.
- **[Explicit]** Invalid input is shown in the error color, explained in the
  status line, and keeps Save disabled.

### Rows

- **[Explicit]** Days are single-letter toggles starting on the locale's first
  day of the week, as in the system's Clock app.
- **[Explicit]** An interval is a row of start and end chips with its length.
- **[Explicit]** An interval past midnight reads by its times, with its length
  showing that it runs into the next day.
- **[Explicit]** A chip changes only its own value.
- **[Explicit]** The rest of a row picks all its values in turn, and cancelling
  at any step changes nothing.
- **[Explicit]** Each picker in turn opens at what the one before gave.
- **[Explicit]** A cross removes the row's value and appears only where the
  value can be removed.
- **[Explicit]** Add hours picks a start and then an end; cancelling adds
  nothing.
- **[Explicit]** TalkBack reads a range row as one element with actions to edit
  its start and end and to remove it.

### Spans

- **[Explicit]** There is one kind of span, a start and an end each with a date
  and a time, written by its dates and times everywhere. Whole days are a span
  from midnight to midnight, with no mode of their own.
- **[Explicit]** Either end of a span is optional. A caller rule can apply
  always or have no end; an exception needs an end unless the toggle made it.
- **[Explicit]** Spans are edited as in Google Calendar: a From row and an Until
  row, each with a date and a time.
- **[Explicit]** Exceptions and caller rules share one span control, each with
  presets that suit it.
- **[Explicit]** Picking a date keeps that end's time. From Now, the start
  becomes the start of the picked day; from No end, the end becomes the end of
  the picked day.
- **[Explicit]** Moving the start moves the end with it.
- **[Explicit]** A start at midnight reads 0:00, and an end at midnight reads
  24:00 of the day it closes, or midnight on a 12-hour clock.
- **[Explicit]** The Until dial's 0:00 is the end of the day shown.
- **[Explicit]** TalkBack reads a span row and each of its chips as elements of
  their own, each saying whether a tap changes the date, the time, or both.
- **[Implicit]** TalkBack reads a row of one chip as one element, and a cross as
  what it does.

### Presets

- **[Explicit]** Presets go from shortest to longest.
- **[Explicit]** No preset changes nothing.
- **[Explicit]** Unavailable presets run from now for half an hour, for an hour
  while that ends before the shift does, to the end of the shift or the day, or
  over the next working day.
- **[Explicit]** Available presets give half an hour to two hours from now
  outside working hours, and an hour or two after the day's work during them.
- **[Implicit]** Caller rule presets run from now or cover tomorrow, as caller
  rules ignore the working hours.
- **[Implicit]** A preset fixes its times when chosen, so what is shown is what
  is stored.

## Main screen

- **[Explicit]** The current state is always visible, also as a status-bar icon
  and a Quick Settings tile.
- **[Implicit]** Each state has its own color, warm while work calls ring and
  cool while they are rejected.
- **[Explicit]** The only on/off control is the switch beside the state, which
  calls for attention while Padla is off.
- **[Explicit]** "Until when" is the next moment work calls switch between
  ringing and being rejected, across state changes, and every surface agrees on
  it.
- **[Explicit]** The hero never jumps: while Padla screens calls, it keeps one
  height, so nothing below it moves when the state changes.
- **[Explicit]** While Padla is Inactive, the hero takes its natural height, and
  it animates briefly between Inactive and screening and between setup steps.
- **[Explicit]** Below the state, the main screen says only whether the plan is
  in working hours.
- **[Explicit]** Each of the hero's lines fits one line at the default font size
  on a typical phone, in English and Czech.
- **[Explicit]** The main screen's sections are previews that open their screen
  as a whole, also while empty.
- **[Explicit]** The main screen's sections hold no settings.
- **[Explicit]** The working hours preview is the week chart and a line about
  the current or next exception.
- **[Explicit]** The callers preview shows who rings and who doesn't, per kind
  of caller, rather than the list.
- **[Implicit]** The callers preview leaves out rules that do not decide now.
- **[Explicit]** The main screen shows at most three rejected calls, from the
  current or latest period of rejected work calls, topped up only from the last
  24 hours, and says since when.

### Week charts

- **[Explicit]** Week charts share one hour axis and show the plan, with
  exceptions hatched in the color of Break or Overtime.
- **[Explicit]** The working hours chart shows the coming seven days and updates
  live while rules are edited.
- **[Explicit]** No week chart marks now; now shows only on the main screen's
  timeline of today.

### Inactive and setup

- **[Explicit]** Padla is Inactive whenever it cannot screen calls: while setup
  is incomplete, without a SIM card, or while no card in the phone is Work or
  Mixed.
- **[Explicit]** The main screen and the tile show Inactive whether Padla is on
  or off, and the status notification shows it while Padla is on.
- **[Explicit]** Inactive says what happens to work calls, why, and the one fix,
  each once.
- **[Explicit]** The switch works while Inactive, so the user decides whether
  screening resumes by itself, also after a SIM card swap.
- **[Explicit]** Setup lives in the hero, one missing thing at a time.
- **[Explicit]** Setup asks only for what screening needs, in order: call
  screening, the phone and contacts, and a Work or Mixed SIM.
- **[Explicit]** Anything that breaks later, such as a revoked permission, is
  fixed the same way as first setup.
- **[Explicit]** Contacts access is required: without it, Android passes no call
  from a contact to a screening app, so every saved colleague would ring.
- **[Explicit]** First setup shows its progress.
- **[Explicit]** A permission or role that Android no longer asks for opens its
  settings.
- **[Explicit]** Notifications are optional and asked for in context.
- **[Implicit]** Padla asks to notify when it starts screening; afterwards, only
  a quiet line offers the settings.

## Status and tile

- **[Implicit]** The status notification is silent and says what happens to
  work calls and until when.
- **[Explicit]** While switched off, Padla posts no status or attention
  notification; a posted summary stays.
- **[Implicit]** On a locked phone, changing the state requires unlocking.
- **[Explicit]** The tile is lit while work calls are rejected, and unlit while
  they ring or Padla is off.
- **[Explicit]** Tapping the tile toggles the state and never opens the app.
- **[Explicit]** The tile follows the working hours by itself.
- **[Implicit]** Tapping the tile while Padla is off switches it on.
- **[Implicit]** A long press on the tile opens Padla.

### Mark and icons

- **[Explicit]** Padla's mark is a time card and the slot of a time clock
  (píchačky). The slot never moves, and the card is the same in every state.
- **[Explicit]** While work calls ring, the card is pushed into the slot; while
  they are rejected, it is pulled out and tipped over.
- **[Explicit]** While Padla screens no calls, the tile shows the card struck
  through.
- **[Explicit]** While Padla is on but cannot screen calls, the status bar shows
  the card struck through.
- **[Explicit]** The launcher icon shows the card pulled out and never changes.
- **[Explicit]** The mark is no letter sign, which reads like a parking sign.
- **[Explicit]** The mark has no day or night imagery, as working hours can be
  at any time.
- **[Explicit]** An hour rule's mark is the card in or out of the slot; an
  exception's is filled in the color of the state it brings.
- **[Explicit]** Caller kinds share one family of marks: work kinds outlined,
  personal callers filled, blocked callers red.
- **[Implicit]** State marks are round and caller kind marks rounded squares.

## Rejected calls

- **[Explicit]** Padla keeps only rejected calls, blocked callers' included.
- **[Explicit]** Rejected calls are kept for 30 days, with no limit on their
  number.
- **[Explicit]** Rejected calls are grouped by period, a stretch in which work
  calls keep one fate. A period in which work calls ring shows only if it
  rejected a call.
- **[Implicit]** A call stays in its period after the working hours are edited.
- **[Explicit]** The screen lists calls newest first, by period.
- **[Explicit]** Tapping a call shows why it was rejected, the number, the SIM
  card, and the deciding rule.
- **[Explicit]** A call is deleted by a swipe either way or a Delete action, and
  the list can be cleared, with undo.

### Summaries

- **[Implicit]** When work calls ring again, a notification lists the calls
  rejected since the last summary.
- **[Explicit]** Switching Padla off while work calls are rejected counts as
  them ringing again.
- **[Explicit]** Summaries include blocked callers, as they are work callers.
- **[Implicit]** A summary also counts calls that rang where Padla would have
  rejected them but could not screen them, such as on an unidentified SIM. They
  need no fix, so they are not an attention problem.
- **[Implicit]** Each call is in one summary, and a deleted call is in none.
- **[Implicit]** A call Padla could not screen while work calls ring is reported
  only in the next summary of rejected calls.

## Needs attention

- **[Explicit]** One notification reports what something outside Padla breaks
  so that Padla could decide wrongly.
- **[Explicit]** The notification names each root cause once, never per rule or
  per call.
- **[Explicit]** Rules that never decide are the user's own setup and are left
  to the editors' warnings.
- **[Explicit]** What Inactive says is left to the hero and the status
  notification.
- **[Explicit]** A rule that lets calls ring and whose contact or label is gone
  is a cause, as it no longer protects those callers.
- **[Implicit]** A gone contact is a cause only while its rule knows none of the
  contact's numbers.
- **[Explicit]** While no card in the phone is Work or Mixed, a card without a
  role is no cause, as the hero already asks for it.
- **[Implicit]** Nothing is a cause while Padla cannot screen calls.
- **[Explicit]** While a cause remains, the notification returns after being
  dismissed.
- **[Explicit]** Switching Padla off removes the notification, and switching it
  on shows it again while a cause remains.
- **[Explicit]** Tapping it opens the fix, or the main screen when there are
  several causes.
- **[Explicit]** It names the problem and its consequence or fix.

### Channels

- **[Explicit]** Each notification channel has one meaning: the status,
  summaries, or what needs attention.
- **[Explicit]** Only the attention channel sits among alerting notifications,
  without sound or vibration.
- **[Explicit]** No channel bypasses Do Not Disturb or silent mode.
- **[Explicit]** Channels Padla no longer uses are deleted from the phone.

## Layout and copy

- **[Explicit]** A section that opens an editor looks the same on every screen:
  its heading and a preview, and the whole section opens it.
- **[Explicit]** A message never moves the controls in use or a dialog's fields
  and buttons.
- **[Explicit]** Every editor has a status line under its title that says in one
  plain sentence what the rule will do, with real times and callers, or what is
  wrong.
- **[Explicit]** The status line takes at least two lines, so nothing below it
  moves when its text changes.
- **[Implicit]** The status line never cuts its text off.
- **[Explicit]** Nothing in an editor is pinned to the bottom of the screen.
- **[Explicit]** Row warnings update only after a drag ends, so no row changes
  height under the finger.
- **[Explicit]** Rows share one centered alignment.
- **[Explicit]** Rows and sections that open another screen show no chevron.
- **[Explicit]** Scrolling follows Material 3: a large title collapses only
  while the content can scroll.
- **[Explicit]** Text fields always show a line of help, which an error
  replaces.
- **[Explicit]** A time on the current day omits its day; a time on another day
  names its weekday.
- **[Explicit]** Texts are warm and conversational.
- **[Explicit]** No text runs past about two short sentences or wraps past about
  two lines at the default font size.

## Scope and distribution

- **[Explicit]** Padla screens calls without becoming the default phone app.
- **[Explicit]** SMS handling is out of scope for now.
- **[Explicit]** The app is in English and Czech.
- **[Explicit]** Language and formats follow the system locale and its regional
  preferences, such as the first day of the week.
- **[Explicit]** The states are named Work, Break, Clocked out, and Overtime, in
  Czech Práce, Pauzička, Padla, and Přesčas.
- **[Explicit]** The target device is a Poco X7 Pro on HyperOS 3.
- **[Explicit]** Padla is sideloaded, not published on Google Play.

## Future scope

- **[Explicit]** The user may choose what happens to a call Padla stops:
  rejected (voicemail or busy, depending on the carrier), blocked quietly, or
  ringing silently. Android cannot hide a ringing call entirely.
- **[Explicit]** Padla may hold notifications from chosen work apps outside
  working hours, if it offers more than Focus mode and work-profile pause.
- **[Explicit]** Padla may hold or forward work SMS outside working hours.
- **[Explicit]** The user can fine-tune when a work call gets through anyway,
  such as when the same caller tries again soon, so that urgent calls still
  reach them.
- **[Explicit]** Padla handles a work profile deliberately, so that people whose
  phone their company manages get the screening they expect.

## Open questions

- Should Padla hide notifications for SMS that reach a Work SIM outside working
  hours?
