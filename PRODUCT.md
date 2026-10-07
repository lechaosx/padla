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
- **[Explicit]** Each SIM card has a role: Personal, Work, or Mixed. Padla
  leaves calls on a Personal SIM alone.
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
- **[Explicit]** Padla shows a SIM card's phone number wherever it names the
  card. A card without a known number shows its slot and carrier name.
- **[Explicit]** When Android knows no number for a SIM card, the user can
  enter it once on the card's screen. Padla remembers it with the card, like
  its name.
- **[Implicit]** The user can enter a SIM card's number also before choosing its
  role.
- **[Explicit]** Padla asks for access to phone numbers in the same setup step
  as contacts and phone, without a separate control for it.
- **[Implicit]** The setup step for permissions stays open until access to
  phone numbers is granted, and offers the app settings once Android stops
  asking.
- **[Implicit]** The user can name a SIM card. Padla then shows the name first
  and the number after it.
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
  its heading and a preview, and the whole section opens it.
- **[Explicit]** Rows and sections that open another screen show no chevron.
- **[Explicit]** Rows share one alignment on every screen: a leading mark or
  control, the text, and a trailing mark or control are centered on one line
  through the middle of the row.
- **[Implicit]** The numbered rows of the list of rules align their number,
  mark, name, and handle on the first line instead, where the line through the
  numbers runs, as warnings make some rows tall.
- **[Implicit]** The working hours are a setting: they change as they are
  edited, on a screen that shows the resulting week.
- **[Explicit]** A rule is created and edited in a full-screen dialog with a
  close button, a title, and Save, or Add for a new rule. Nothing is stored
  until the user confirms.
- **[Explicit]** Closing a rule's dialog, also with the back gesture, asks
  whether to discard changes only when it would lose edited own hours or an
  edited span. Any other unsaved change is discarded at once.
- **[Explicit]** Choosing a contact, a number, or a label opens a new rule in
  its dialog. The rule exists only once added.
- **[Explicit]** A rule's own hours are part of the rule: their editor changes
  the rule in its dialog, and they are stored with it.
- **[Explicit]** Screens other than a rule's dialog go back with a back arrow.
- **[Explicit]** Week charts of hours show the same hour axis everywhere: on
  the main screen, on a rule, and in the editor.
- **[Implicit]** Working hours are a weekly schedule in local wall-clock time.
- **[Implicit]** Working hours are blocks that each apply a list of time
  intervals to a set of weekdays. Working time is every moment that an interval
  of any block covers.
- **[Implicit]** An interval that ends before its start continues into the next
  day.
- **[Implicit]** An interval that ends at its start lasts 24 hours.
- **[Implicit]** The own hours of a rule are a schedule of the same form as the
  working hours.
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
- **[Implicit]** A rule's own screen shows its position and its warning.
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
  such as "Since 17:00" while work calls are rejected, and offers all rejected
  calls on their own screen. With no call to show, one line says since when
  nothing was rejected.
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
- **[Explicit]** An override makes the user available or unavailable for work
  calls from one moment until another. It changes only when the user can be
  reached for work calls and never applies to one caller. Only work callers
  without own hours follow it.
- **[Explicit]** An override brings no state of its own: unavailable during
  working hours is Break, and available outside them is Overtime.
- **[Explicit]** Overrides may overlap. The shortest override covering a moment
  decides, and of equally long ones the newer. An override inside a longer one
  thus decides for its span, and the longer one goes on after it.
- **[Explicit]** The main screen's button, the tile, and the notification stop
  work calls during working hours or allow them outside with one tap, by an
  override from now until the working hours next start or end. Tapping again
  while it is in force ends it.
- **[Implicit]** One tap removes the override that decides now if it ends by the
  next start or end of the working hours, and again while work calls keep their
  fate. If they still keep it, it adds an override from that minute until then,
  which is shorter than the one deciding and so decides. Other overrides stay.
- **[Explicit]** Plan… beside the main screen's button opens an editor for a
  new override: available or unavailable, and when, by a preset or a custom
  range of dates and times.
- **[Implicit]** A new override starts as the opposite of what work calls do
  now, for 30 minutes.
- **[Implicit]** An override is added but not edited; a different one replaces
  it after deleting it.
- **[Implicit]** Closing the editor of an override discards it without asking.
- **[Explicit]** The editor of an override and the dialog of a rule share one
  control for when they apply, with the same presets and a custom range. A rule
  can also apply always or have no end.
- **[Implicit]** The preset until the end of the shift shows only during working
  hours.
- **[Implicit]** A preset fixes its times when it is chosen, so what the control
  shows is what is stored.
- **[Implicit]** A span must end after it starts and after now; until it does,
  Add and Save stay disabled and the control says why.
- **[Explicit]** Below the state, the main screen lists the overrides that have
  not ended, while there are any, on a timeline of the next two weeks that shows
  how they nest. Each row says its span and its effect.
- **[Implicit]** An override's mark is round in the colors of the state it
  brings: Overtime's for available and Break's for unavailable.
- **[Explicit]** An override is deleted by swiping its row either way, or with
  the Delete action of TalkBack, and a snackbar offers to undo it.
- **[Implicit]** Undo puts an override back with its age, so that it wins and
  loses the same ties as before.
- **[Explicit]** An override that other overrides leave no moment shows a
  warning that names them. One they leave part of shows only a quiet note.
- **[Implicit]** The quiet note names only the overrides with the other effect,
  as one with the same effect changes nothing the user notices.
- **[Implicit]** The timeline fades an override that never applies.
- **[Explicit]** Overrides and rules whose span has ended are removed
  automatically.
- **[Implicit]** Switching Padla off or on keeps the overrides.
- **[Implicit]** Editing the working hours keeps the overrides and their times.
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
- **[Explicit]** While Padla screens no calls, because it is off or cannot
  screen them, the status-bar and tile icons show the card alone, struck
  through.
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
- **[Implicit]** When the working hours never change, the tile shows the state
  but cannot be tapped, because work calls cannot be stopped or allowed until a
  change. An override in force can still be ended with a tap.
- **[Explicit]** The tile follows the working hours by itself.
- **[Implicit]** A long press on the tile opens Padla.
- **[Implicit]** The status notification is silent and says what happens to
  work calls and until when.
- **[Explicit]** "Until when" is the next moment work calls switch between
  ringing and being rejected, across changes of state and overrides: overtime
  runs on into the working hours after it, and a break into the time outside
  them. The main screen, the notification, and the tile say the same.
- **[Explicit]** Below that, the main screen only says where the schedule is:
  in working hours during Work and Break, and outside them during Clocked out
  and Overtime.
- **[Explicit]** The main screen keeps its layout in every state: the state's
  name has a box of one line at its largest size, so the controls below never
  move when the state changes.
- **[Implicit]** Dismissing the status notification hides the status-bar icon
  only until Padla next refreshes it: when the state changes, a call is
  screened, a SIM card is added or removed, Padla is opened, or midnight
  passes while it names a time on another day.
- **[Implicit]** On a locked phone, changing the state from the tile or the
  notification requires unlocking first.
- **[Explicit]** While Padla cannot screen calls, because setup is incomplete
  or no SIM card in the phone is Work or Mixed, the main screen, the tile, and
  the status notification show no state.
- **[Explicit]** While setup is incomplete, or while Padla is off and no SIM
  card in the phone is Work or Mixed, they say that calls are not rejected and
  what to do.
- **[Implicit]** While Padla is on but setup is incomplete, the main screen
  names that state Not screening (Mimo provoz).
- **[Explicit]** While Padla is on and no SIM card in the phone is Work or
  Mixed, the main screen, the tile, and the status notification name that
  situation No work SIM (Bez pracovní SIM). The main screen and the
  notification say why in one line: every SIM card is Personal, a SIM card has
  no role yet, or there is no SIM card.
- **[Implicit]** While every SIM card in the phone is Personal, the main
  screen's button for SIM roles opens the SIM card if there is one. Otherwise
  it scrolls until the SIM cards are in view, lights them up briefly, and moves
  focus to their heading.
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
  hours start, a break ends, or overtime starts, also by an override and also if
  Padla was switched off and on in between.
- **[Implicit]** Each rejected call is in one summary, and there is none if no
  call was rejected.
- **[Implicit]** A summary shows when it was posted, which dates its calls'
  times that name no day.
- **[Implicit]** A call deleted from the rejected calls, also by clearing them,
  is in no summary after its deletion.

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
