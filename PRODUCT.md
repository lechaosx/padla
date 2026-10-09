# Product decisions

These choices constrain the intended behavior, including future scope. See
[README.md](README.md) for what works now and [ARCHITECTURE.md](ARCHITECTURE.md)
for technical contracts.

**[Explicit]** means requested or clearly endorsed by the user.
**[Implicit]** means selected by an agent; passive acceptance does not change it.

## Experience

- **[Explicit]** When Padla is unsure, the call rings: wrongly rejecting a call
  is a deal breaker, while wrongly letting one ring is only annoying.
- **[Explicit]** Outside working hours, a work call neither rings nor shows a
  missed-call notification.
- **[Explicit]** Rejected calls stay in the call history as blocked calls.
- **[Explicit]** Each SIM card has a role: Personal, Work, or Mixed. Padla
  leaves calls on a Personal SIM alone.
- **[Explicit]** One list of working hours and one global state apply to work
  calls on all Work and Mixed SIMs.
- **[Explicit]** Padla remembers the role of each SIM card, so the role applies
  whenever that card is in the phone, whichever slot it is in.
- **[Explicit]** Calls on a SIM card without a role are not screened. Padla asks
  for its role on the main screen and with a notification, also when it is the
  only SIM in the phone.
- **[Implicit]** A SIM card without a role keeps showing in the notification
  that needs attention until it has one. Personal is the role that leaves a
  card's calls alone, so no role is never a finished setup.
- **[Explicit]** A SIM card out of the phone keeps its role. The screen of SIM
  cards lists the remembered cards that are out of the phone below those in it,
  and the user can forget them.
- **[Explicit]** SIM roles stay with the phone. Restored from a backup or moved
  to another phone, Padla has no Work SIM, so it rejects no call and asks for
  the roles again.
- **[Explicit]** SIM roles are chosen on a screen of SIM cards of their own,
  which the main screen previews. Each card opens its own screen.
- **[Explicit]** The SIM cards preview shows one line per SIM card in the phone,
  as the callers preview does per kind: its mark, its slot and carrier, its
  number while it fits, and at the end its role, or that it has no role yet,
  lined up with the other cards' roles.
- **[Explicit]** The hero's button for SIM roles and the notification that
  needs attention, while new SIM cards are its only cause, open the SIM card in
  question, or the screen of SIM cards when several apply.
- **[Explicit]** While Padla is Inactive, the hero's button is the main
  screen's only prompt to choose SIM roles.
- **[Explicit]** The SIM cards section stays the general way to choose SIM
  roles.
- **[Implicit]** The hero's button for SIM roles opens the SIM cards without a
  role first, and otherwise the Personal ones.
- **[Explicit]** A SIM card is identified everywhere by its slot and carrier,
  such as SIM 1 · Vodafone CZ, with its number when there is room.
- **[Explicit]** When Android knows no number for a SIM card, the user can
  enter it once on the card's screen. Padla remembers it with the card.
- **[Implicit]** The user can enter a SIM card's number also before choosing its
  role.
- **[Explicit]** Padla asks for access to phone numbers together with the phone
  and contacts, without a separate control for it.
- **[Implicit]** A SIM card's role shows as a SIM card that is empty for
  Personal, full for Work, and half full for Mixed.
- **[Explicit]** Padla can be switched on and off at any time. It screens calls
  while it is on, its setup is complete, and a SIM card in the phone is Work or
  Mixed.
- **[Explicit]** Work calls outside working hours are rejected.
- **[Explicit]** Calls from contacts are screened like any other call.
- **[Explicit]** Contacts in a work profile are contacts.
- **[Explicit]** The user sets when they are available. Caller rules override
  that.
- **[Explicit]** Working hours are flexible: a day can have several time
  intervals with pauses between them, one set of intervals can apply to several
  days, and any combination is easy to reach.
- **[Explicit]** Editing the working hours never stacks one dialog on another.
- **[Explicit]** Every group of days with hours keeps at least one interval.
  Days leave it by deselecting them, and working days leave the working hours
  by deleting them.
- **[Explicit]** A section that opens an editor looks the same on every screen:
  its heading and a preview, and the whole section opens it.
- **[Explicit]** Rows and sections that open another screen show no chevron.
- **[Explicit]** Rows share one alignment on every screen: a leading mark or
  control, the text, and a trailing mark or control are centered on one line
  through the middle of the row.
- **[Implicit]** The numbered rows of the list of rules align their number,
  mark, name, and handle on the first line instead, where the line through the
  numbers runs, as warnings make some rows tall.
- **[Implicit]** A caller's own hours are a setting of the rule's dialog: they
  change as they are edited, on a screen that shows the resulting week.
- **[Explicit]** A rule is created and edited in a full-screen dialog with a
  close button, a title, and Save, or Add for a new rule. Nothing is stored
  until the user confirms.
- **[Explicit]** Closing the editor of a caller rule or an hour rule, also
  with the back gesture, asks whether to discard what it would lose. It always
  asks for a new rule, also untouched, as the user already chose what it starts
  from. It asks for an existing rule once the rule differs from the stored one,
  and otherwise closes at once.
- **[Explicit]** The question names a new rule, such as Discard new exception?,
  and otherwise reads Discard changes?
- **[Explicit]** Choosing a contact, a number, or a label opens a new rule in
  its dialog. The rule exists only once added.
- **[Explicit]** A rule's own hours are part of the rule: their editor changes
  the rule in its dialog, and they are stored with it.
- **[Explicit]** Screens other than a rule's dialog go back with a back arrow.
- **[Explicit]** Week charts of hours show the same hour axis everywhere: on
  the main screen, on a rule, and in the editor.
- **[Implicit]** Working hours are in local wall-clock time.
- **[Implicit]** An interval that ends before its start continues into the next
  day.
- **[Implicit]** An interval that ends at its start lasts 24 hours.
- **[Explicit]** A caller's own hours are groups of weekdays, each with its
  intervals, and are edited with the same control of days and intervals as a
  rule of working days, as they are the same thing.
- **[Explicit]** One ordered list of caller rules applies on all Work and Mixed
  SIMs. Rules never apply on a Personal SIM and are never kept per SIM.
- **[Explicit]** A rule applies to a contact, to a number the user types, to
  everyone with a contact label, to all contacts, or to unknown numbers.
  Withheld numbers count as unknown.
- **[Explicit]** A contact's rule applies to every number of the contact,
  including numbers added later, and shows the contact's current name.
- **[Explicit]** Contact labels are the labels the user keeps in their Contacts
  app. Padla never changes them or who has them. A rule gives everyone with a
  label one kind of caller.
- **[Explicit]** A label is always a label of the Contacts app. Padla never
  calls its kinds of callers, such as Work or Personal, labels.
- **[Explicit]** A rule for a contact label is added like one for a contact or
  a number, from a chooser that lists the Contacts app's labels and says that
  they are kept there.
- **[Implicit]** The label chooser shows the first rule of each label that has
  one, and choosing such a label opens that rule.
- **[Explicit]** Each kind of callers a rule applies to has its own glyph: a
  person for a contact, a number sign for a number, a tag for a label, an
  address book for all contacts, and a person with a question mark for unknown
  numbers. The glyph marks it in the actions that add a rule, in the list of
  rules, and in a rule's dialog.
- **[Explicit]** A contact can have a rule for each of its numbers, such as a
  personal and a work number, and this is easy to set up.
- **[Implicit]** A rule for a contact with several numbers chooses whether it
  applies to all of them, also numbers added later, or to one of them, named
  with its type from the Contacts app. A rule for one number is a number rule.
- **[Implicit]** A number rule shows the name of the contact with that number
  above the number.
- **[Implicit]** Changing what an existing rule applies to keeps its place in
  the list, and the usual warning shows if earlier rules then keep it from
  deciding.
- **[Explicit]** A rule can have a span from one moment until another, either
  end optional. Without a span it always applies. Outside its span a call
  passes the rule as if it were not there and goes on to the next rule.
- **[Explicit]** The list of rules dims a rule that waits for the start of its
  span and says when it starts. A rule within its span says until when.
- **[Explicit]** A rule with a span never keeps a later rule from deciding, as
  calls outside its span go on.
- **[Explicit]** A rule says who its callers are. Work callers follow the
  working hours and a break or overtime. Work callers with own hours ring only
  during their own hours, whatever the state. Personal callers always ring.
- **[Explicit]** A blocked caller is a work caller the user does not want to
  talk to, so their calls are always rejected. Padla is about work
  availability, not a general call blocker.
- **[Explicit]** Padla checks the rules from the top, and the first rule that
  matches the caller decides.
- **[Explicit]** The list ends with a fixed row for everyone else, whom the
  SIM's role decides: they are work callers on a Work SIM and personal callers
  on a Mixed SIM.
- **[Explicit]** The order of the list makes each outcome clear by itself. Padla
  has no tool that checks a caller.
- **[Implicit]** The rows are numbered and show a mark for the kind of caller
  and a one-line effect. The row for everyone else closes the list as a wider
  block where the line through the numbers ends.
- **[Explicit]** The user reorders the rules by dragging, and can also move a
  rule up or down with TalkBack or a keyboard.
- **[Implicit]** A rule's drag handle opens a menu that moves it up or down.
  Dragging near the edge of the screen scrolls the list.
- **[Explicit]** A rule is deleted by swiping its row sideways, or with the
  Delete action of its dialog or of TalkBack. A snackbar then offers to undo
  it, instead of asking first.
- **[Implicit]** A swipe either way deletes a rule, so that it suits either
  hand. The drag handle moves a rule only up and down, so a sideways swipe that
  starts on it deletes too.
- **[Explicit]** A swiped rule slides away beside its number. The number and
  the line through the numbers stay in place, and the Delete slot fills the
  space the rule uncovers.
- **[Implicit]** Undo puts a rule back before the rule that followed it, or
  else after the rule before it.
- **[Implicit]** Only the latest deletion can be undone, and only until the
  user leaves the list of rules or changes it otherwise.
- **[Explicit]** A rule's dialog keeps Delete in its overflow menu, apart from
  Save.
- **[Explicit]** Save is a text button, enabled only while the rule differs
  from the stored one. Add, for a new rule, is enabled from the start.
- **[Explicit]** A new number rule goes to the top of the list. A new rule for
  a label, all contacts, or unknown numbers goes just above the row for
  everyone else.
- **[Implicit]** A new contact rule goes just below the number rules at the top
  of the list, as only a number is narrower than a contact.
- **[Implicit]** A new number or contact rule starts as Personal, and any other
  new rule as Work.
- **[Explicit]** A rule that earlier rules keep from ever deciding shows a
  warning that names them.
- **[Explicit]** The row for everyone else never shows that warning: rules
  that leave no one else are a valid setup.
- **[Explicit]** A rule's own screen shows its warning in its status line, and
  no screen shows a rule's position as a count, such as Rule 2 of 5.
- **[Implicit]** Padla warns only where the rules and the current contacts
  decide it: a rule for the same callers as an earlier one, a label, a contact,
  or a contact's number below all contacts, a contact or its number below a
  label the contact has, a number below its contact, a contact below a rule that
  matches every one of its numbers, and a number no contact has below unknown
  numbers. Several earlier rules that together cover a label, a contact, or a
  number, such as two labels, do not count.
- **[Implicit]** A caller kind's mark is a rounded square, so that it never
  reads as a round state mark.
- **[Explicit]** The kind marks are one family in Padla's ink and error red.
  Work kinds are outlined in ink; personal callers are filled in ink and blocked
  callers in red, as no hours decide them.
- **[Implicit]** The row for everyone else shows its glyph without a container,
  so that it reads as neither a kind of caller nor a state.
- **[Explicit]** The row for everyone else lists each SIM role, and at the
  row's end the kind of caller it makes everyone else, the name before its
  mark, with the marks lined up at the edge.
- **[Implicit]** A label rule applies to every contact label with its title, in
  any account. The list of rules marks a label rule whose title no contact label
  has.
- **[Implicit]** The list of rules marks a contact rule whose contact is no
  longer in the contacts.
- **[Explicit]** A contact rule whose contact is gone still lets calls from the
  contact's last known numbers ring, but never rejects a call by them, as they
  may belong to someone else by then.
- **[Implicit]** All contacts and unknown numbers have at most one rule without
  a span each, and any number of rules with one. The list offers to add them
  only while they have no rule without a span. A rule whose span started and
  has no end counts as one without a span.
- **[Implicit]** A new rule with a span goes no lower than just above the first
  rule without a span for the same callers, so that it can decide.
- **[Implicit]** Saving a rule whose span ended while its dialog was open adds
  it again, as long as its span has not ended by then.
- **[Explicit]** Padla keeps and shows only rejected calls, including those of
  blocked callers. Their list is named Rejected calls (Odmítnuté hovory).
- **[Explicit]** Rejected calls are kept for 30 days, by time alone and without
  a limit on their number, and older ones are removed automatically.
- **[Explicit]** Rejected calls are grouped by period: a continuous stretch of
  the global state in which work calls keep one fate, rejected or ringing. A
  period in which work calls ring shows only when a rule, such as a blocked
  caller's, rejected a call in it.
- **[Implicit]** A period that runs from one state into another of the same
  fate, such as a break into the time after working hours, is one period named
  after both states.
- **[Implicit]** Switching Padla off ends a period, and switching it on starts
  a new one.
- **[Implicit]** A call stays in the period it arrived in, also after the
  working hours are edited.
- **[Explicit]** The main screen shows at most three rejected calls that belong
  together: those of the current period in which work calls are rejected, or
  during work of the most recent one, topped up from earlier periods only with
  calls from the last 24 hours.
- **[Implicit]** Calls that a rule rejected during the current working hours
  are newer than the most recent period off, so the main screen shows them
  first.
- **[Explicit]** The main screen names the span its rejected calls came from,
  such as "Since 17:00" while work calls are rejected. With no call to show, one
  line says since when nothing was rejected.
- **[Explicit]** The rejected calls section opens the screen of rejected calls
  also while there are none.
- **[Implicit]** Without rejected calls, the screen of rejected calls says that
  there are none and that Padla keeps them for 30 days, which stays true after
  the user deletes them.
- **[Implicit]** With no period in which work calls were rejected, or with no
  rejected calls kept, the main screen says only that there are no rejected
  calls.
- **[Implicit]** The span runs from the start of the earliest period shown to
  the end of the most recent one, or names only its start while that period
  is current.
- **[Explicit]** The screen of rejected calls lists them newest first, under a
  header for each period that stays at the top while its calls scroll and names
  its span, its state, and how many calls it rejected.
- **[Explicit]** A thin line with the date divides the calls of a period that
  crosses midnight by day.
- **[Explicit]** A row of a rejected call shows the caller and the time.
- **[Implicit]** In a period of several days, a row of a call from another day
  than the current one names its weekday, as the period's header covers the
  day's divider while its calls scroll.
- **[Implicit]** A period's header marks its states with a round mark in their
  colors, split between two states.
- **[Explicit]** A time on the current day omits its day, such as "until
  20:00", and a time on another day names its weekday, such as "until Wed
  20:00".
- **[Implicit]** A time names its date instead of its weekday once it is a week
  away, before or after.
- **[Explicit]** Tapping a rejected call shows its details: why it was
  rejected, the caller's number, the SIM card it arrived on, and the rule that
  decided, including the row for everyone else.
- **[Implicit]** The details call the rule of a number or a contact its own
  rule, as the call already names the caller.
- **[Explicit]** A rejected call is deleted by swiping its row either way, or
  with the Delete action of TalkBack, and the overflow menu clears the whole
  list. A snackbar then offers to undo it, as for rules.
- **[Implicit]** Calls are deleted on the screen of rejected calls; the main
  screen only shows them.
- **[Implicit]** Undo puts calls back in their place by time, among any calls
  rejected meanwhile.
- **[Implicit]** Only the latest deletion of calls can be undone, and only until
  the user leaves the screen of rejected calls.
- **[Explicit]** The working hours are one ordered list of hour rules, as the
  caller rules are: the first rule that covers a moment decides whether work
  calls ring then.
- **[Explicit]** The list ends with a fixed row for any other time, when work
  calls are rejected, as the row for everyone else ends the caller rules.
- **[Explicit]** An hour rule is either working days (Pracovní dny) or an
  exception (Výjimka). Hour rules change only when the user can be reached for
  work calls and never apply to one caller. Only work callers without own hours
  follow them.
- **[Explicit]** Working days apply on a set of days during one or more
  intervals, and are always working time: work calls ring then.
- **[Explicit]** A pause has one way to be written: it is the gap between the
  intervals of working days, so a usual week with a lunch pause is one rule.
- **[Explicit]** An exception makes the user available or unavailable from one
  moment until another, which can be whole days.
- **[Explicit]** The plan is every moment that any working days cover: Work
  then, and Clocked out at any other time. The order of working days among
  themselves does not change it.
- **[Explicit]** All the rules together decide what work calls do. Where they
  differ from the plan, the state is Break, unavailable while the plan says
  available, or Overtime, available while the plan says unavailable. Hour rules
  bring no state of their own.
- **[Explicit]** Working days above an exception still decide during it, such
  as a call every Friday from nine to ten even on vacation.
- **[Explicit]** A new rule lands where it takes effect: a new exception at the
  top of the list, and new working days at the top of the others, just below
  the last exception.
- **[Explicit]** The main screen's button, the tile, and the notification stop
  work calls during working hours or allow them outside with one tap, by an
  exception on top of the list from now until the plan next changes. Tapping
  again while it decides ends it.
- **[Implicit]** One tap removes the exception that decides now if it ends by
  the next change of the plan or has no end, and again while work calls keep
  their fate. If they still keep it, it adds an exception from that minute until
  then at the top of the list. Other rules stay.
- **[Implicit]** When the plan never changes, one tap removes only an exception
  without an end. Otherwise it adds one on top, so a planned exception, such as
  a vacation, stays under it and returns when the user switches back. The toggle
  never deletes a planned exception then, as the tile offers no undo.
- **[Implicit]** Where the working hours do not apply, the toggle is named by
  what it does, Allow or Stop work calls, and under an exception without an end
  Switch back (Přepnout zpět), rather than back to the working hours.
- **[Explicit]** Without working days, work calls are always rejected, and the
  main screen says so. The user still controls them by hand with the main
  screen's button, the tile, and the notification.
- **[Explicit]** When the plan never changes, as without working days or with
  working days around the clock, the toggle adds an exception without an end,
  which lasts until the user switches back.
- **[Explicit]** Exceptions without an end come only from that manual switch.
  The editor offers no such end; it shows the end of one as when the user
  switches back, and once the user gives it a real end, it cannot lose it again.
- **[Implicit]** An exception without an end reads as since its start in the
  list, its state says that work calls ring or are rejected until the user
  switches back, and the week charts hatch it to the end of the week they show.
- **[Implicit]** An exception without an end is never removed as past.
- **[Implicit]** An exception without an end is a manual switch rather than a
  plan, so it decides calls but keeps no rule below it from applying or changing
  anything in the warnings.
- **[Explicit]** The Working hours screen keeps the list of hour rules and works
  as the screen of caller rules: rules are added, edited, reordered by dragging
  or with the drag handle's menu, and deleted by a swipe either way with a
  snackbar that offers to undo it.
- **[Explicit]** The Working hours screen opens with the week chart, without a
  heading, then a line on how Padla reads the list, the rules, the row for any
  other time, and Add a rule with Working days (Pracovní dny) and Exception
  (Výjimka).
- **[Explicit]** The screens of lists of rules introduce them with one short
  line: the first rule that covers a moment, or that matches a caller, decides.
  That calls on a Personal SIM always ring is said where SIM roles are chosen.
- **[Explicit]** Add a rule, Working days is the one way to add working days.
  No working days is an ordinary state: an empty chart and the main screen's
  line, with no card or prompt.
- **[Explicit]** The rows of hour rules look like those of caller rules: a
  number on the line through the numbers, a mark, and a line that says when the
  rule applies. Working days show their intervals below it, and an exception
  its effect.
- **[Implicit]** The line of when a rule applies starts with a repeat glyph for
  working days and a calendar glyph for an exception.
- **[Explicit]** An hour rule's mark is the time card: in the slot for
  available and tipped out for unavailable. An exception's mark is filled in the
  color of the state it brings, Overtime's or Break's, as is its hatch in the
  week charts. The mark of working days is the card in the slot, neutral and
  outlined in ink.
- **[Implicit]** Hour rule marks are round, as they say what work calls do, and
  caller kinds are rounded squares.
- **[Implicit]** The row for any other time shows a clock glyph without a
  container, says that work calls are rejected, and ends with the card tipped
  out, neutral and outlined in ink.
- **[Explicit]** A rule that the rules above it leave no moment shows a warning
  that names them, worded like the warning of a caller rule.
- **[Explicit]** An exception that the rules above it leave part of shows only a
  quiet note. Working days show no such note: the week chart's hatch shows where
  exceptions change the week, and the note would grow with each of them.
- **[Implicit]** The quiet note names where the rules above with the other
  effect decide, as one with the same effect changes nothing the user notices. It
  names an exception above by the part of its span that overlaps, and working
  days above by their days and intervals.
- **[Explicit]** A rule that changes nothing, as work calls would ring or be
  rejected then anyway, shows a warning.
- **[Implicit]** Only exceptions above take moments from working days, as the
  order of working days among themselves does not matter. Working days within
  other working days change nothing, whichever comes first.
- **[Implicit]** A rule that decides nothing is dimmed, as a caller rule that
  never decides is.
- **[Implicit]** Warnings count an exception from now until it ends, and working
  days over a week after the last exception ends, as after that the rules
  repeat.
- **[Explicit]** After a new rule is saved, the list scrolls to it and lights it
  up briefly.
- **[Explicit]** The editor of new working days offers presets, never when
  editing them and never on the screen: 10–3, 9–5, and 8–4:30 with lunch, in
  the phone's time format.
- **[Explicit]** A new Padla starts with one rule of working days, Monday to
  Friday from 10:00 to 15:00, a deliberately healthy default that Padla leads
  with.
- **[Explicit]** Every list of presets, of working days, exceptions, and spans
  of caller rules, goes from the shortest to the longest as of when it is
  shown: by their length for spans, and for working days by their working time
  and then their span.
- **[Explicit]** An hour rule is created and edited in a full-screen editor as a
  caller rule is: a close button, a title, Add or Save, Delete in the overflow
  menu, and the warnings of where it would land.
- **[Explicit]** The editor's title is Working days or Exception, and New
  working days or New exception for a new rule.
- **[Explicit]** The editor of working days has no effect. It opens with a
  preview of one day from 0:00 to 24:00, as on the main screen, which redraws as
  the rule is edited: a pause shows as a gap, and what a range carries past
  midnight shows lighter at the start.
- **[Explicit]** The editor of working days has a section of days and one of
  hours, with headings as in the editor of an exception and without a card.
- **[Explicit]** The editor of an exception shows its effect first, Available or
  Unavailable as choices with what each does, and when it applies below, as the
  times offered depend on the effect.
- **[Explicit]** When the exception being edited overlaps another, the editor
  notes it, such as that it lies inside a vacation further down the list.
- **[Implicit]** The overlap note names only exceptions below the one being
  edited, as the warnings already cover the rules above, and every exception
  overlaps some working days.
- **[Explicit]** Days are round single-letter toggles from the locale's first
  day of the week, as in the system's Clock app, with what they add up to below,
  such as Mon–Thu, Weekdays, or Every day. TalkBack reads each day's full name
  and whether it is chosen.
- **[Explicit]** Repeating hours, the intervals of working days and of own
  hours, are edited as range rows.
- **[Explicit]** Add hours (Přidat čas) is a full-width row below the range
  rows, as tall as they are, with a plus and its name as an action.
- **[Explicit]** Add hours picks a new interval's start and then its end, as a
  tap on a range row does, and adds the interval once the end is confirmed.
  Cancelling either adds nothing.
- **[Implicit]** The dials of Add hours open at a suggested interval: after the
  last one where the day has room for it, and 9:00 – 17:00 otherwise.
- **[Explicit]** A range row reads start – end as two chips in the body font
  with figures of one width, then its length, muted, and a cross where the
  interval can be removed. In 12-hour locales each chip has its own AM or PM.
- **[Explicit]** An interval past midnight reads by its times alone, such as
  22:00 – 6:00, and its length shows that it runs into the next day.
- **[Explicit]** A chip changes only its own value: a date chip opens the date
  picker, and a time chip the time picker's dial.
- **[Explicit]** A tap elsewhere on a row picks all its values in turn, left to
  right: an interval's start and then its end on the dial, and the date and then
  the time of From or Until.
- **[Explicit]** A row's pickers in turn change it only once the last of them is
  confirmed. Cancelling any of them leaves the row as it was.
- **[Explicit]** Each picker in turn opens at what the one before it gave, so it
  shows what will be stored.
- **[Explicit]** TalkBack reads a range row as one element with the actions
  Edit start, Edit end, and Remove.
- **[Explicit]** A range row that is wrong, such as overlapping hours, is
  tinted in the error color.
- **[Explicit]** A cross removes a row's value, and shows only where the value
  can be removed.
- **[Explicit]** One-off spans, of exceptions and of caller rules, are edited
  as in Google Calendar: a From row and an Until row, each with a date chip and
  a time chip.
- **[Explicit]** A From of now is one Now chip, and a caller rule's Until
  without an end is one No end chip.
- **[Explicit]** A row of one chip picks its date and then its time, from the
  chip as from the rest of the row.
- **[Explicit]** The cross of From makes the start now again.
- **[Explicit]** The cross of a caller rule's Until clears its end to No end.
- **[Explicit]** An exception's Until has no cross, as the exception editor
  offers no way to clear an end.
- **[Explicit]** An exception without an end reads When you switch back (Až
  přepnete zpět) on its one Until chip.
- **[Explicit]** Picking a date keeps that end's time. From Now, the start
  becomes the start of the picked day; from No end, the end becomes the end of
  the picked day.
- **[Explicit]** Moving From moves Until with it, so the span keeps its length.
- **[Implicit]** A From picked at or before now starts now, and Until moves as
  far as the shown From does. So does the cross of From.
- **[Implicit]** When From's date gives a moment that has passed, the time dial
  after it opens at now.
- **[Implicit]** The earliest day Until offers is the start's date, or today.
- **[Explicit]** TalkBack reads each row of a span, and each of its chips with
  the row, such as From, Mon 12. The row says that a tap changes the date and
  time, and each chip whether it changes the date or the time.
- **[Implicit]** TalkBack reads a cross as what it does: Start now (Začít teď)
  on From, and Remove end (Odebrat konec) on Until.
- **[Implicit]** TalkBack reads a row of one chip as one element, as the chip
  and the row do the same.
- **[Explicit]** An Until before its From or before now is tinted in the error
  color.
- **[Explicit]** An end at midnight reads as the end of the day it closes, such
  as Fri 24:00 or 17:00 – 24:00, and as midnight on a 12-hour clock, so Until
  always shows the last day covered. A start at midnight reads 0:00.
- **[Explicit]** The Until dial's 0:00 is the end of the day shown.
- **[Explicit]** The editor of working days says in its status line that at
  least one day must be chosen or that hours overlap, marks the overlapping
  hours, and keeps Save disabled until they are fixed.
- **[Explicit]** Different hours on different days are separate rules of
  working days; a rule has no grid of hours per day.
- **[Explicit]** The presets of an exception and the effect a new one starts
  with suit the chosen effect, and no preset changes nothing.
- **[Explicit]** Presets for unavailable stop work calls from now for half an
  hour, for an hour while that ends before the shift does, for the rest of the
  shift, for the rest of the day, or for the next working day. Presets for
  available outside working hours start now for half an hour, an hour, or two;
  during them, they give an hour or two after the day's work ends.
- **[Implicit]** Presets follow the plan, as the plan says when the shift and
  the day's work end.
- **[Explicit]** A new exception starts as the opposite of what work calls do
  now, with the first preset of that effect. New working days are weekdays ten
  to three.
- **[Implicit]** What work calls do now counts all the rules, whether or not
  Padla is on.
- **[Explicit]** The editor of an exception and the dialog of a caller rule
  share one control for when they apply: presets that suit each, and From and
  Until. A caller rule can also apply always or have no end.
- **[Implicit]** The presets of a caller rule run from now for a while or the
  rest of the day, or cover tomorrow, as a caller rule does not follow the
  working hours.
- **[Explicit]** A span has a start and an optional end, each a date and a
  time. Whole days are a span from midnight to midnight.
- **[Implicit]** A preset fixes its times when it is chosen, so what the control
  shows is what is stored.
- **[Implicit]** A span must end after it starts and after now; until it does,
  Add and Save stay disabled and the status line says why.
- **[Implicit]** Working days need days, and hours that do not overlap, to be
  added or saved. Their last row of hours cannot be removed.
- **[Explicit]** A span is written by its dates and times everywhere, also one
  of whole days, with an end at midnight as the end of the day it closes.
- **[Implicit]** A span within one day names its day once, and one in force
  says until when.
- **[Implicit]** Undo puts an hour rule back in its place in the list.
- **[Explicit]** Exceptions and caller rules whose span has ended are removed
  automatically.
- **[Implicit]** Switching Padla off or on keeps the hour rules.
- **[Explicit]** In a week chart, a hatch in the color of Break or Overtime
  marks a stretch that an exception decides against the plan. Work by the plan
  is solid, and a gap between intervals is a pause.
- **[Explicit]** The week chart of the working hours shows the coming seven
  days: each moment of a weekday's row is that weekday and time's next
  occurrence, so today's row before now shows the same weekday next week. It
  shows the exceptions that change those moments and redraws at once while the
  rules are edited or dragged. Exceptions further out show only in the list.
- **[Explicit]** Every week chart is purely the plan with the exceptions
  hatched in: none marks now or sets today apart.
- **[Explicit]** Now shows only in the main screen's state, on today's timeline
  with today's exceptions hatched in.
- **[Explicit]** The main screen's sections are previews: nothing inside them
  is tapped on its own, the whole section opens its screen, also while it has
  nothing to show, and changes happen there. Its sections hold no settings.
- **[Implicit]** The main screen's sections are separated by even spacing
  without dividers, as their display-font headings carry the structure.
- **[Explicit]** The working hours preview is one line on the exceptions and
  the week chart.
- **[Explicit]** The line is always there and one line high: it names the
  exception running now and until when, or since when for one without an end;
  otherwise the next exception; without working days, that work calls are
  rejected; and otherwise that no exceptions are planned.
- **[Implicit]** The line names a running exception also where working days
  above it decide, as the exception still runs.
- **[Implicit]** Without working days, the line says so before naming any
  exception.
- **[Explicit]** The callers preview shows who rings and who doesn't, per kind
  of caller, rather than the list: one line per kind with rules, with its mark,
  what those callers get, and their names.
- **[Implicit]** The kinds read Always ring, Working hours, Own hours, and Never
  ring (Zvoní vždy, Pracovní doba, Vlastní doba, Nezvoní nikdy), in that order.
  Their callers are named in list order as the list of rules names them, a rule
  with a span with its end, and as many as fit one line, then how many more.
- **[Implicit]** The callers preview leaves out rules that never decide and
  rules whose span has not started, as neither decides now.
- **[Implicit]** The callers preview's first line counts the rules. While
  callers are lost from the contacts as a problem, a warning takes its place
  that names the one caller or counts them, so the preview keeps its height.
- **[Implicit]** A SIM card without a role that is a problem shows its role in
  the warning style, with ⚠, in the SIM cards preview and on the screen of SIM
  cards.
- **[Explicit]** The current state is always visible.
- **[Explicit]** The current state shows as a status-bar icon and in a Quick
  Settings tile.
- **[Implicit]** Each state has its own color, warm while work calls ring and
  cool while they are rejected.
- **[Explicit]** The main screen has one on/off control, the switch beside the
  state's name. While Padla is off, the switch calls for attention.
- **[Implicit]** The state's name heads the main screen, without the app's name
  above it. A long name shrinks to fit one line beside the switch, down to a
  limit, and only then wraps between words into the same box.
- **[Explicit]** Padla's mark is a time card and the slot of a time clock
  (píchačky): a card with a clock dial and a stamped line.
- **[Explicit]** While work calls ring, the status-bar and tile icons show the
  card pushed into the slot so that only a square of card around its dial
  shows, with even margins: clocked in.
- **[Explicit]** While work calls are rejected, the status-bar and tile icons
  show the card pulled out and tipped over above the slot: clocked out.
- **[Explicit]** The slot never moves, and the card is the same card in every
  state.
- **[Explicit]** The tile shows the card alone, struck through, while Padla
  screens no calls, because it is off or cannot screen them. The status bar
  shows it while Padla is switched on but cannot screen calls.
- **[Explicit]** The launcher icon shows the card pulled out over the slot, an
  amber card and a cream slot on navy. Its themed version has the same shape.
- **[Explicit]** The launcher icon stays the same in every state.
- **[Explicit]** Padla's mark is not a letter sign, which reads like a parking
  sign.
- **[Explicit]** Padla's mark uses no day or night imagery, such as a sun or a
  moon, because working hours can be at any time.
- **[Explicit]** The Quick Settings tile is lit while the user cannot be
  reached: while work calls are rejected. It is unlit while they ring and while
  Padla is off.
- **[Explicit]** Tapping the Quick Settings tile toggles the state and never
  opens the app.
- **[Implicit]** Tapping the tile while Padla is off switches Padla on.
- **[Explicit]** Tapping the tile while Padla is on stops or allows work calls
  as the app does.
- **[Implicit]** The tile can always be tapped while Padla can screen calls.
  Under an exception without an end, it says until the user switches back.
- **[Explicit]** The tile follows the working hours by itself.
- **[Implicit]** A long press on the tile opens Padla.
- **[Implicit]** The status notification is silent and says what happens to
  work calls and until when.
- **[Explicit]** "Until when" is the next moment work calls switch between
  ringing and being rejected, across changes of state and exceptions: overtime
  runs on into the working hours after it, and a break into the time outside
  them. The main screen, the notification, and the tile say the same.
- **[Explicit]** Below that, the main screen only says where the plan is:
  in working hours during Work and Break, and outside them during Clocked out
  and Overtime.
- **[Explicit]** The main screen keeps its layout in every state: the state's
  name has a box of one line at its largest size, so the controls below never
  move when the state changes.
- **[Explicit]** The main screen keeps its layout when the toggle is used or the
  state changes by itself: nothing between the state and the rejected calls
  appears, disappears, or changes its height.
- **[Implicit]** Dismissing the status notification hides the status-bar icon
  only until Padla next refreshes it: when the state changes, a call is
  screened, a SIM card is added or removed, Padla is opened, or midnight
  passes while it names a time on another day.
- **[Implicit]** On a locked phone, changing the state from the tile or the
  notification requires unlocking first.
- **[Explicit]** Padla shows Inactive (Neaktivní) whenever it cannot screen
  calls, on the main screen and the tile whether it is switched on or off, and
  in the status notification while it is switched on: while setup is
  incomplete, without a SIM card, or while no SIM card in the phone is Work or
  Mixed.
- **[Explicit]** Inactive says three things, each once: the first line what
  happens to work calls, the second line why, and the button the fix. The
  action is never repeated in the text.
- **[Explicit]** Each of the hero's two lines fits one line at the default font
  size on a typical phone, in English and Czech.
- **[Explicit]** While Padla is switched off, it posts nothing new: no status
  notification and no notification that needs attention. A summary already
  posted stays until the user dismisses it.
- **[Explicit]** The switch keeps working while Padla is Inactive, and the
  first line says whether screening will start by itself: switched on, work
  calls are not rejected yet; switched off, they are not rejected. So the user
  decides, also after a SIM card swap, whether screening resumes by itself.
- **[Implicit]** The reason names the first thing Padla lacks: call screening,
  the phone and contacts, a SIM card, or a Work or Mixed SIM card, saying whether one has
  no role yet or every one is Personal. While Padla could screen calls but is
  switched off, the reason is that.
- **[Implicit]** The tile says Inactive and what happens to work calls. The
  status notification adds the reason below.
- **[Explicit]** Setup lives in the hero: while Padla is Inactive, the hero
  shows the first thing missing, one line of why, and a single button that
  fixes exactly that.
- **[Explicit]** First setup and anything that breaks later, such as a revoked
  permission or a new SIM card, use the same mechanism.
- **[Explicit]** Setup asks only for what screening needs, in this order: call
  screening, access to the phone and contacts, and a Work or Mixed SIM card.
- **[Explicit]** Access to the contacts is required, as Android passes no call
  from a contact to a screening app without it, so every saved colleague would
  ring.
- **[Explicit]** Notifications are optional and asked for in context.
- **[Explicit]** While first setup is incomplete, the reason ends with a quiet
  progress, such as 1 of 3.
- **[Implicit]** First setup ends the first time Padla can screen calls, so
  what breaks later shows no progress.
- **[Explicit]** A permission or role that Android no longer asks for opens
  its settings, and the button says so.
- **[Implicit]** Android counts as no longer asking once it denies again after
  a rationale or answers without a dialog. A first dialog that is dismissed
  leaves the button asking.
- **[Explicit]** The hero never jumps in place. While Padla screens calls, it
  keeps one height, so nothing below moves when the toggle is used or the state
  changes by itself.
- **[Explicit]** While Padla is Inactive, also during setup, the hero has its
  natural height. Between Inactive and screening, and between the steps of
  setup, it changes its height with a brief animation.
- **[Implicit]** Padla asks to notify when it starts screening while the user
  watches, so the status icon can appear.
- **[Implicit]** Once Padla has asked to notify and notifications are off, the
  main screen ends with a quiet line that opens the notification settings, and
  nothing else asks.
- **[Implicit]** While Padla cannot screen calls, the tile cannot be tapped.
- **[Implicit]** Tapping the status notification opens Padla.
- **[Explicit]** The current state is one of Work (working hours), Break
  (working hours with work calls stopped), Clocked out (outside working hours),
  or Overtime (outside working hours with work calls allowed).
- **[Implicit]** A master switch turns Padla off, and then no call is rejected.
- **[Implicit]** Padla can be switched on without permission to notify; it then
  rejects calls without showing the status or summaries.
- **[Explicit]** The summary of rejected calls includes blocked callers, as
  they are work callers.
- **[Implicit]** When work calls start ringing again after being rejected, a
  notification lists the calls rejected since the last summary: when working
  hours start, a break ends, or overtime starts, also by an exception.
- **[Implicit]** The summary also says how many calls rang because Padla could
  not screen them, and it is posted also when only such calls came. They need
  no fix, so they are no problem that needs attention.
- **[Implicit]** A call counts as one Padla could not screen only when it rang
  where Padla would have rejected it: on an unidentified SIM card from a caller
  it would reject on the strictest SIM card in the phone, Work before Mixed;
  when Telecom stopped waiting for a rejection; or when screening failed while
  Padla could screen calls and work calls were being rejected.
- **[Implicit]** A call Padla could not screen while work calls ring, such as a
  blocked caller's on an unidentified SIM card, is reported only in the summary
  of the next stretch of rejected calls, which can be much later.
- **[Explicit]** Switching Padla off while work calls are rejected counts as
  work calls ringing again, from the app as from the tile, so it posts the
  summary of the calls rejected since the last one.
- **[Implicit]** Each rejected call and each call Padla could not screen is in
  one summary, and there is none if neither came.
- **[Implicit]** A summary shows when it was posted, which dates its calls'
  times that name no day.
- **[Implicit]** A call deleted from the rejected calls, also by clearing them,
  is in no summary after its deletion.

## Notifications

- **[Explicit]** Each notification channel has one meaning: State for the
  status notification, Summary for the summaries of rejected calls, and Needs
  attention for what something outside Padla breaks.
- **[Explicit]** State and Summary are of low importance.
- **[Explicit]** Needs attention is of default importance with its sound and
  vibration off, so it sits among alerting notifications without making noise.
- **[Explicit]** No channel bypasses Do Not Disturb or silent mode.
- **[Explicit]** A channel Padla no longer uses is deleted from the phone, so
  the system's list of Padla's channels stays clean.
- **[Explicit]** One notification says what needs attention. It is updated in
  place and says what is wrong once per root cause, never once per rule or per
  call.
- **[Explicit]** While a cause remains, the notification returns when Padla
  refreshes, also after the user dismissed it. It disappears once no cause
  remains.
- **[Implicit]** Dismissing the notification starts no refresh, so it returns
  at the next refresh Padla makes anyway.
- **[Explicit]** Tapping the notification opens the fix: the screen that fixes
  its one cause, or the main screen when there are several.
- **[Explicit]** The notification reports only what something outside Padla
  breaks in the setup so that Padla could decide wrongly. Rules that never
  decide are the user's own setup, which the editors already warn about.
- **[Explicit]** What Inactive says, such as incomplete setup, missing
  permissions, or no Work SIM, is left to the hero and the status
  notification.
- **[Explicit]** A rule that lets calls ring and whose contact or label is gone
  from the contacts is a cause, as it no longer protects those callers.
- **[Implicit]** Every rule but a blocked caller's can let calls ring, as each
  can let a call ring that a lower rule would reject.
- **[Implicit]** A contact rule whose contact is gone is a cause only while it
  knows none of the contact's numbers, as the last known numbers keep letting
  the contact's calls ring.
- **[Explicit]** Switching Padla off removes the notification that needs
  attention, and switching it on shows it again while a cause remains.
- **[Explicit]** While Padla is switched on but no SIM card in the phone is Work
  or Mixed, a SIM card without a role is no cause, as the hero and the status
  notification already ask for its role.
- **[Implicit]** Nothing is a cause while Padla cannot screen calls, as
  Inactive then says what it lacks first.
- **[Implicit]** Gone callers are one cause, which names them and opens the
  caller rules.
- **[Implicit]** Causes on different screens open the main screen, where each
  section that shows one marks it with ⚠.
- **[Implicit]** Tapping the notification while a rule's editor is open keeps
  the editor and its changes; closing it asks before discarding them.
- **[Explicit]** The notification's title names the problem and its text the
  consequence or the fix.
- **[Implicit]** With several causes, the title says that Padla needs attention
  and the text names each cause.
- **[Explicit]** The notification follows the permission to notify: without
  it, nothing shows, and the main screen's quiet line offers it.

## Layout and copy

- **[Explicit]** A message never moves the controls being used: warnings,
  validation, and notes appear where they take no space from them.
- **[Explicit]** Every editor of a rule, also of a caller's own hours, has a
  status line directly under its title, in the words of the main screen's
  previews. It always says in one plain sentence what the rule will do, with
  real times and callers.
- **[Explicit]** When something is wrong with the rule, the status line turns to
  the warning color with an icon and says what, naming the time where it
  matters. Validation uses the same line.
- **[Explicit]** The status line always takes at least two lines, so nothing
  below it moves when its text changes.
- **[Implicit]** The status line never cuts its text off.
- **[Explicit]** Nothing in an editor is pinned to the bottom of the screen.
- **[Implicit]** An editor's quiet notes, such as an exception overlapping
  another, come last in it, where they push no control.
- **[Explicit]** Ranges are written with an en dash, such as 9:00 – 17:00.
- **[Explicit]** Text fields always show a line of help below them, and an error
  takes its place.
- **[Explicit]** The warnings of rows in the lists of rules stay as they are
  while a row is dragged or the list is touched, and update once it is let go,
  so no row changes its height under the finger.
- **[Explicit]** No message pushes a dialog's fields or buttons.
- **[Explicit]** Scrolling follows Material 3: a large title collapses only while
  the content can scroll, and short content only stretches when dragged.
- **[Implicit]** A collapsed large title always expands again when the content
  is dragged back, also when the content fits only below the collapsed title.
- **[Explicit]** Texts are warm and conversational, and none runs longer than
  about two short sentences or wraps past about two lines at the default font
  size.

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

## Future scope

- **[Explicit]** The user may choose what happens to a call Padla stops:
  rejected (voicemail or busy, depending on the carrier), blocked quietly, or
  ringing silently. Android cannot hide a ringing call entirely.
- **[Explicit]** Padla may hold notifications from chosen work apps outside
  working hours, if it offers more than Android's Focus mode and work-profile
  pause.
- **[Explicit]** Padla may hold or forward work SMS outside working hours.
- **[Explicit]** The user can fine-tune when a work call gets through anyway,
  for example when the same caller tries again soon, so that urgent calls still
  reach them.
- **[Explicit]** Padla handles a work profile deliberately, so that people whose
  phone their company manages get the screening they expect.

## Open questions

- Should Padla hide notifications for SMS that reach a Work SIM outside working
  hours?
