# Architecture decisions

These choices constrain implementation. [PRODUCT.md](PRODUCT.md) owns intended
behavior and future scope. Use [source navigation](MAINTAINERS.md#source-navigation)
to find implementation and verification details.

**[Explicit]** means requested or clearly endorsed by the user.
**[Implicit]** means selected by an agent; passive acceptance does not change it.

## Stack

- **[Explicit]** Kotlin with Jetpack Compose and Material 3.
- **[Explicit]** Padla has its own light and dark color schemes, so each state
  keeps its signature color.
- **[Implicit]** Navigation 3 holds the screens as a back stack of keys, which
  gives system and predictive back.
- **[Implicit]** A notification that opens a screen names it in its intent's
  extras. Padla opens it from the intent that starts the activity and from one
  that reaches an open Padla, which closes the screens started above it, such
  as the contact picker, and goes back to the screen if it is already on the
  back stack. While the editor of a rule lies above that screen, the back stack
  stays, as only closing the editor, which asks first, may discard its draft. A
  recreated activity restores its back stack and does not apply its launching
  intent again.
- **[Explicit]** One Gradle module using the Kotlin DSL and a version catalog,
  wired by hand without a DI framework.
- **[Explicit]** DataStore with kotlinx.serialization stores the configuration
  and the journal of rejected calls.
- **[Explicit]** Before 1.0.0, Padla has no data migrations: it does not
  convert stored data from an older format.
- **[Implicit]** Stored data that fails to read resets to its defaults through
  the corruption handlers, and unknown fields are ignored. A field whose absence
  would change a meaning, such as a rule's kind, has no default, so data without
  it resets instead of reading as something else.
- **[Explicit]** minSdk 34; target and compile SDK 37.
- **[Explicit]** The development shell of a Nix flake provides the whole
  toolchain: the JDK, Gradle itself, and the Android SDK.
- **[Explicit]** GitHub Actions checks every push and pull request. A `v*` tag
  builds a signed APK and attaches it to a GitHub release.
- **[Implicit]** CI runs Gradle in the flake's development shell, so it builds
  with the same toolchain as a developer.
- **[Explicit]** The release keystore file is the only signing secret, stored as
  a GitHub repository secret. Its password and key alias are public and fixed in
  the build: the signing tooling requires a password, and the secret store
  protects the keystore.
- **[Implicit]** The release `versionName` is the tag without its `v`, and
  `versionCode` is `major × 1 000 000 + minor × 1 000 + patch`. The build
  rejects any other version format and a minor or patch of 1000 or more.

## Call screening

- **[Explicit]** Padla holds the call-screening role and rejects calls from a
  `CallScreeningService`.
- **[Implicit]** Screening needs the call-screening role, `READ_PHONE_STATE`,
  which lists the SIM cards in the phone and tells the one a call rings on, and
  `READ_CONTACTS`.
- **[Implicit]** Padla holds `READ_CONTACTS` so that Telecom also passes calls
  from contacts to the screening service.
- **[Explicit]** Anything that fails while the screening service decides a
  call, from reading the configuration and the SIM cards to the contacts, allows
  the call, so Telecom always gets a response.
- **[Implicit]** A contacts query that returns no cursor fails the lookup, so
  the screening service allows the call rather than take a contact it could not
  read for a caller without one.
- **[Implicit]** The screening service checks the same readiness as the main
  screen, from the SIM cards it reads for the call, and allows every call while
  Padla cannot screen calls.
- **[Implicit]** Padla holds `READ_PHONE_NUMBERS` only to show the SIM cards'
  numbers. It screens calls without it. On a Poco X7 Pro with HyperOS 3
  (Android 16), Android knows the numbers of both SIM cards.
- **[Implicit]** Padla requests `READ_PHONE_NUMBERS` in one request with
  `READ_PHONE_STATE` and `READ_CONTACTS`. It shares the Phone permission group
  with `READ_PHONE_STATE`, so it adds no dialog of its own.
- **[Implicit]** Padla tells that Android no longer asks from each request: the
  rationale flag before and after it, and an answer quicker than a person
  gives. What the pending request needs survives a recreated activity, as its
  result does.
- **[Implicit]** If Telecom provides the call's phone account, that identifies
  the SIM. Otherwise the SIM is the only one whose telephony stack reports
  ringing, because AOSP withholds the account from screening apps. A call whose
  SIM cannot be identified is allowed. On a Poco X7 Pro with HyperOS 3
  (Android 16), the SIM a call arrives on already reports ringing during
  screening.
- **[Explicit]** The ringing state identifies the SIM only while every other SIM
  is idle. Beside a call on another SIM, the call's SIM is unidentified.
- **[Implicit]** A rejected call asks Telecom to skip only its notification.
  Telecom logs every call that a screening app rejects as a blocked call that
  records Padla's screening service, even when asked to skip the entry.

## Screening policy

- **[Implicit]** The hour rules, the global state, and the screening decision
  are pure Kotlin without Android types, so JVM unit tests cover them. Callers pass
  in the current time, whether the caller is a contact, which contact rules'
  contacts have the caller's number, the caller's contact labels, and the number
  matcher.
- **[Implicit]** The global state and when it next changes are one computation
  from the configuration and the current time. Every surface that shows the
  state reads it and re-reads it at that change.
- **[Implicit]** Until when work calls keep ringing or being rejected follows
  the global state through its changes until one flips that, so it needs no
  stored data. The tile computes it when it updates, beside the state the last
  refresh stored.
- **[Implicit]** Times are local wall-clock values, including the ends of
  exceptions and of caller rules' spans, so they follow the phone's time zone and
  daylight saving time.
- **[Implicit]** Caller rules and hour rules have a stored id, given when they
  are stored from a counter in the configuration that never gives one twice.
  Every edit, deletion, move, and undo finds them by it, as the refresh removes
  ended ones meanwhile, and stored data without ids resets.
- **[Implicit]** The hour rules are stored as one ordered list, the top one
  first, working days and exceptions alike. Only an exception stores whether
  the user is available. The row for any other time is not stored.
  The global state at a moment needs only the hour rules and the moment.
- **[Implicit]** The state changes only at the ends of intervals and of
  exceptions. After the last exception ends the rules repeat every week, so the next
  change is within a week of that or never.
- **[Implicit]** An hour rule being edited is a draft beside the back stack, as
  a caller rule's is. An edited rule's place is the ids of the rules above it,
  so that saving keeps it below them after ended ones are removed, and below the
  exceptions a tap added at the top meanwhile. A new rule's place is where it
  takes effect when it is saved.
- **[Implicit]** Stored times of exceptions and spans fall on whole minutes, as
  the app shows them.
- **[Explicit]** SIM roles are stored by subscription ID. Telephony keeps one
  subscription record per ICCID, for a physical card and an eSIM profile alike,
  and reuses its ID when the card returns. The ID thus identifies a card on this
  phone until the telephony database is reset, such as by a factory reset.
- **[Implicit]** Which SIM cards are in the phone is read from Android each time
  it matters, never stored. Each stored role keeps the number, carrier, and slot
  last seen, to name the card while it is out of the phone.
- **[Implicit]** A number the user enters for a SIM card is stored as the
  card's number, and a number Android reports later replaces it. A stored card
  without a role holds a number entered before the role is chosen.
- **[Implicit]** A rule being edited is a draft that the rule's dialog and its
  own-hours editor share. It lives beside the back stack, survives in the
  activity's saved state, and reaches the stored configuration only when saved.
- **[Implicit]** A number rule stores only its number. The contact with that
  number, and the number's type, are looked up when the rule is shown. The
  contact counts only if its number matches as in finding rules that never
  decide, as the Contacts provider's own lookup matches more loosely.
- **[Implicit]** The caller rules are stored as one ordered list. The row for
  everyone else is not stored; the SIM's role stands in for it.
- **[Implicit]** Numbers match with `PhoneNumberUtils.areSamePhoneNumber`, using
  the country of the SIM the call arrives on and falling back to the network's
  country.
- **[Implicit]** Rules store numbers as entered or as the Contacts provider has
  them, and screening compares them in the country of the call's SIM. A country
  fixed when a rule is saved could come from another SIM than the one the call
  arrives on.
- **[Implicit]** A contact rule stores the contact's lookup key, and its name
  for when the contact cannot be read. The Contacts provider resolves the key to
  the contact as it is now, also after the contact is joined with another or
  split, when its ID and its own lookup key change.
- **[Explicit]** A contact rule also stores its contact's numbers as last known.
  A call from one of them while the contact is gone matches the rule only where
  the rule lets it ring.
- **[Implicit]** The last known numbers are noted when the rule is saved and at
  the end of each refresh, after the alarm is set. Numbers that cannot be read
  leave the last known ones.
- **[Implicit]** During screening, a contacts lookup of the caller's number
  finds every contact with it: whether the caller is a contact, the name for the
  journal, and which contact rules match. A rule matches a contact with its
  stored lookup key, and the provider resolves only the keys that none of these
  contacts has, as after a join or split. The labels of those contacts are
  looked up only while a label rule exists.
- **[Explicit]** The lookup of the caller's number includes the contacts of a
  work profile, so a colleague saved only there is a contact.
- **[Implicit]** Finding rules that never decide uses the rule matching of
  screening. It looks up each number rule's contacts and labels as a call from
  that number would, and checks a contact rule as calls from each of the
  contact's current numbers. Without a call there is no SIM, so it compares
  numbers in the network's country, where screening uses the country of the SIM
  the call arrives on.
- **[Implicit]** Without access to contacts, the rules screen marks no rule as
  never deciding and no label or contact as missing, as it cannot tell.
- **[Implicit]** Finding rules that never decide runs off the main thread, as
  it queries contacts, and runs again when the rules change or the app returns
  to the foreground, as contacts may have changed.

## State surfaces

- **[Implicit]** One refresh updates the status notification, the notification
  that needs attention, and the Quick Settings tile, posts a due summary, removes the exceptions and caller rules
  whose span ended, clears the starts of caller rules that passed, notes the
  numbers of contact rules' contacts, and schedules
  the next refresh for when the global state changes or a span starts or ends,
  or for midnight before that while the status names a time on another day.
- **[Implicit]** The refresh runs after every configuration write and every
  screened call, when the app returns to the foreground or sees the SIM cards
  change, and after boot, an app update, a SIM card change, and changes of
  time, time zone, or locale. A screened call thus re-arms an alarm that was
  lost.
- **[Implicit]** The refresh removes ended exceptions only after it records the
  periods of rejected calls, as the changes of state it missed follow them.
- **[Explicit]** After a suspicious jump of the clock, a refresh removes nothing
  for the time: no ended exception or span, no start that passed, and no
  journal entry or period for its time. What is removed is lost for good, while
  decisions use the current time and are right again with the clock.
- **[Implicit]** The clock counts as jumped when the time was set, or when the
  wall clock and the time since boot moved apart by more than a couple of
  minutes since the last refresh. Refreshes remove nothing until the clock has
  kept pace for a day since its last jump, as a clock set wrong is noticed and
  corrected within that time.
- **[Implicit]** The first refresh after a boot cannot compare the clocks, so it
  removes nothing, but it starts no day of distrust, so that a phone restarted
  daily still removes what ended. A jump distrusted before the boot stays
  distrusted for the rest of its day, counting only the time the phone ran. A
  change of time zone moves no instant, so it is no jump.
- **[Implicit]** A clock that is already wrong when the phone boots goes
  unnoticed, as only a network time reference could tell.
- **[Implicit]** A rule whose start passed keeps no start, so finding rules that
  never decide treats a started rule without an end as one that always
  applies, without reading the clock.
- **[Implicit]** The alarm for a local time in the hour that repeats when
  daylight saving time ends keeps the current offset, so it never falls before
  now and refreshes again at once.
- **[Implicit]** SIM card changes reach Padla as `CARRIER_CONFIG_CHANGED`.
  Android delivers it to manifest receivers despite the limits on implicit
  broadcasts, and telephony sends it whenever a SIM loads or is removed,
  including a SIM that loads late after boot. The phone process sends it, so its
  receiver is exported and checks the protected action.
- **[Implicit]** First setup ends when a refresh first sees that Padla can
  screen calls, which Padla stores with what the refresh observed. A duty the
  refresh saw does not end it, as a switched-on Padla has one also before.
- **[Implicit]** Padla stores that it asked to notify with what the refresh
  observed, so the quiet line that offers notifications survives a restart.
- **[Implicit]** What the refresh observed stays out of backups and device
  transfers, as it describes this phone.
- **[Explicit]** A restored backup or device transfer drops the SIM roles, as
  they are stored by the subscription IDs of the phone that made it, which may
  name other cards here.
- **[Implicit]** A backup agent drops them once a restore finishes, also onto
  the same phone. It keeps Auto Backup, which stores the configuration as a
  file.
- **[Implicit]** Each refresh creates the notification channels and deletes any
  other, so a channel Padla no longer uses leaves the system settings without a
  migration.
- **[Implicit]** The notification that needs attention has one id. Each refresh
  posts it again or removes it, so it returns after a dismissal while a cause
  remains. An update in place does not alert again, and one posted again after
  a dismissal does.
- **[Implicit]** Padla notes the times of the calls that rang because it could
  not screen them with what the refresh observed. The journal keeps only
  rejected calls, and these calls need only a count.
- **[Implicit]** A summary counts the noted calls after the time up to which
  calls are summarized, as it lists rejected calls, and removes them. The
  refresh does this within its write of what it observed, as the screening
  service notes calls without the refresh lock.
- **[Implicit]** For a call on an unidentified SIM, the screening service
  decides again as on the strictest SIM card in the phone, Work before Mixed,
  and notes the call if that rejects it. When screening fails before a
  decision, it notes the call if Padla could screen calls and the stored
  configuration rejected work calls at its time.
- **[Implicit]** A refresh that trusts the clock drops the noted calls older
  than the journal keeps rejected calls.
- **[Implicit]** A call that Telecom stopped waiting for, as it unbound the
  screening service, rang whatever Padla decided. The journal does not record
  it as rejected, and if Padla would have rejected it, Padla notes it as one it
  could not screen.
- **[Implicit]** A contact rule's contact counts as gone when its lookup key
  resolves to no contact. Without access to the contacts, or when they cannot be
  read, no contact or label counts as gone.
- **[Implicit]** The next refresh is an exact alarm allowed while idle, so the
  surfaces change on time in Doze. Padla holds `USE_EXACT_ALARM`, which Android
  grants without asking.
- **[Implicit]** The status notification is an ordinary ongoing notification at
  low importance, which keeps its status-bar icon. Nothing runs between
  refreshes, so Padla needs no foreground service.
- **[Implicit]** The tile is an active tile: it updates when a refresh requests
  it, so it is current before the shade opens.
- **[Implicit]** The tile shows the state the last refresh stored, and a tap
  toggles that state. A tap on a stale tile then changes nothing, and its
  refresh corrects the tile.
- **[Implicit]** A tile that a tap cannot change is unavailable, so SystemUI
  ignores taps on it.
- **[Implicit]** Padla's activity handles the tile-preferences action, so a long
  press on the tile opens it.
- **[Implicit]** The refresh records each period of rejected calls in the
  journal as it sees the global state change, and a call belongs to the period
  it arrived in by time. Recorded periods keep calls where they were when the
  working hours are edited later.
- **[Implicit]** A change of state that the previous refresh scheduled but no
  refresh saw, as after a lost alarm, starts its period when the configuration
  says, as every configuration change refreshes. A change the user makes starts
  its period when its refresh sees it. If an alarm is lost and the configuration
  then changes before a refresh, the missed changes follow the new
  configuration.
- **[Implicit]** The refresh removes calls older than the retention, and the
  periods that ended before it.
- **[Implicit]** Periods that start after the current time were recorded under
  a clock set ahead, so a refresh that trusts the clock drops them, and removes
  nothing for its age while it finds them. Entries removed for their age while
  the clock was ahead stay removed.
- **[Implicit]** A summary is due when the refresh sees work calls ring, or
  Padla switched off, after it last saw them rejected. Padla stores that last
  duty and the time up to which calls are already summarized.

## Open questions

- Does HyperOS show its own notice for a call Padla rejects, such as a
  blocked-call notification?
- Until the first unlock after a reboot, Telecom cannot bind the screening
  service: it is not direct-boot aware and the configuration lives in
  credential-protected storage. Work calls ring until the phone is unlocked.
  Should Padla screen calls before the first unlock?
- Does HyperOS Autostart, which is off by default for sideloaded apps, keep
  `BOOT_COMPLETED`, `CARRIER_CONFIG_CHANGED`, or the refresh alarm from reaching
  Padla?
- Does HyperOS show a status-bar icon for Padla's low-importance status
  notification, or does its own status-bar icon setting hide it?
- Does a long press on the tile in HyperOS's control center open Padla?
