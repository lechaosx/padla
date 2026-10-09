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
- **[Explicit]** One Gradle module using the Kotlin DSL and a version catalog,
  wired by hand without a DI framework.
- **[Explicit]** DataStore with kotlinx.serialization stores the configuration
  and the journal of rejected calls.
- **[Explicit]** Before 1.0.0, Padla has no data migrations: it does not convert
  stored data from an older format.
- **[Implicit]** Stored data that fails to read resets to its defaults, and
  unknown fields are ignored. A field whose absence would change a meaning, such
  as a rule's kind, has no default, so data without it resets instead of reading
  as something else.
- **[Explicit]** A Nix flake's development shell provides the whole toolchain:
  the JDK, Gradle, and the Android SDK.
- **[Explicit]** GitHub Actions checks every push to main and every pull
  request. A `v*` tag builds a signed APK and attaches it to a GitHub release.
- **[Implicit]** CI runs Gradle in the flake's development shell, with the same
  toolchain as a developer.
- **[Explicit]** The release keystore file, stored as a GitHub repository
  secret, is the only signing secret. Its password and key alias are public and
  fixed in the build.

## Navigation

- **[Implicit]** Navigation 3 holds the screens as a back stack of keys, which
  gives system and predictive back.
- **[Implicit]** A rule being edited is a draft beside the back stack, shared by
  its dialog and its own-hours editor. It survives in the activity's saved state
  and reaches the configuration only when saved.
- **[Implicit]** A notification names the screen it opens in its intent.
- **[Implicit]** A notification reaching an open Padla closes screens started
  above, such as the contact picker, and returns to its screen if that is on
  the back stack.
- **[Implicit]** While a rule's editor lies above that screen, the back stack
  stays, as only closing the editor may discard its draft.
- **[Implicit]** A recreated activity keeps its back stack and does not apply
  its launching intent again.

## Call screening

- **[Explicit]** Padla holds the call-screening role and rejects calls from a
  `CallScreeningService`.
- **[Implicit]** Screening needs the role, `READ_PHONE_STATE` to list the SIM
  cards and tell which one rings, and `READ_CONTACTS`.
- **[Implicit]** `READ_PHONE_NUMBERS` only shows the SIM cards' numbers.
  Requested together with `READ_PHONE_STATE`, it shares its permission group and
  adds no dialog.
- **[Implicit]** Android reports no "never ask again" state, so Padla infers it
  from each request: the rationale flag before and after it, and an answer
  quicker than a person gives. A dismissed first dialog keeps asking. The
  pending request and its result survive a recreated activity.
- **[Explicit]** Anything that fails while the screening service decides a call,
  from reading the configuration and the SIM cards to the contacts, allows the
  call, so Telecom always gets a response.
- **[Implicit]** A contacts query that returns no cursor counts as a failure,
  not as a caller without a contact.
- **[Implicit]** The screening service checks the same readiness as the main
  screen, from the SIM cards it reads for the call.
- **[Implicit]** The call's phone account identifies its SIM when Telecom
  provides one. AOSP withholds it from screening apps, so otherwise the SIM is
  the only one whose telephony stack reports ringing; on the target device it
  already does during screening. A call whose SIM cannot be identified is
  allowed.
- **[Explicit]** The ringing state identifies the SIM only while every other SIM
  is idle. Beside a call on another SIM, the call's SIM is unidentified.
- **[Implicit]** A rejected call asks Telecom to skip only its notification.
  Telecom logs every call a screening app rejects as a blocked call, even when
  asked to skip the entry.
- **[Implicit]** A call Telecom stopped waiting for, having unbound the
  screening service, rang whatever Padla decided, so the journal does not record
  it as rejected.

## Policy and storage

- **[Implicit]** The hour rules, global state, and screening decision are pure
  Kotlin without Android types, so JVM unit tests cover them.
- **[Implicit]** The global state and its next change are one computation from
  the configuration and the current time. Every surface reads it and re-reads it
  at that change. Until when work calls keep their fate follows the state
  through its changes, so it needs no stored data.
- **[Implicit]** The state changes only at the ends of intervals and exceptions.
  After the last exception ends the rules repeat weekly, so the next change, and
  every warning, needs to look at most a week past it.
- **[Implicit]** Times are local wall-clock values, including the ends of spans,
  so they follow the phone's time zone and daylight saving time. Stored times
  fall on whole minutes, as the app shows them.
- **[Implicit]** Rules have ids from a counter in the configuration that never
  repeats one. Edits, deletions, moves, and undo find rules by id, as a refresh
  may remove ended ones meanwhile.
- **[Implicit]** Each rule list is stored in order; the fixed last rows are not
  stored, as the SIM's role or rejection stands in for them.
- **[Implicit]** An edited rule's place is the ids of the rules above it, so
  saving keeps it below them after ended ones are removed or exceptions are
  added on top meanwhile. A new rule's place is where it takes effect when
  saved.
- **[Implicit]** A rule whose start has passed keeps no start, so finding rules
  that never decide treats it without reading the clock.

### SIM cards

- **[Explicit]** SIM roles are stored by subscription ID. Telephony keeps one
  subscription record per ICCID, for a physical card and an eSIM profile alike,
  and reuses its ID when the card returns, so the ID identifies a card on this
  phone until the telephony database is reset, such as by a factory reset.
- **[Implicit]** Which cards are in the phone is read from Android each time,
  never stored. Each stored role keeps the number, carrier, and slot last seen,
  to name the card while it is out.
- **[Implicit]** A number the user enters is stored as the card's number, and
  one Android reports later replaces it. A stored card without a role holds a
  number entered before its role.

### Numbers and contacts

- **[Implicit]** Numbers match with `PhoneNumberUtils.areSamePhoneNumber` in the
  country of the call's SIM, falling back to the network's. Rules store numbers
  as entered or as the Contacts provider has them, since a country fixed at save
  could come from another SIM than the call's.
- **[Implicit]** A number rule stores only its number; its contact and number
  type are looked up for display. That contact counts only if it matches as
  screening would, as the provider's own lookup is looser.
- **[Implicit]** A contact rule stores the contact's lookup key, which the
  Contacts provider resolves across joins and splits, and its name for when the
  contact cannot be read.
- **[Explicit]** A contact rule also stores its contact's numbers as last known,
  for the gone-contact behavior in [PRODUCT.md](PRODUCT.md#callers).
- **[Implicit]** Last known numbers are noted when the rule is saved and at the
  end of each refresh, after the alarm is set. Numbers that cannot be read leave
  the last known ones.
- **[Implicit]** A contact rule's contact is gone when its lookup key resolves
  to no contact. Without contacts access, or when they cannot be read, no
  contact or label counts as gone.
- **[Implicit]** Screening makes one contacts lookup of the caller's number,
  including the work profile, which answers whether the caller is a contact,
  the journal's name, and which contact rules match by stored lookup key.
- **[Implicit]** The Contacts provider resolves only the lookup keys that none
  of the caller's contacts has, as after a join or split.
- **[Implicit]** Labels are looked up only while a label rule exists.
- **[Implicit]** Finding rules that never decide uses screening's matching: a
  number rule as a call from that number, a contact rule as calls from each of
  its current numbers. With no SIM, numbers compare in the network's country.
  Without contacts access it marks nothing. It reruns when the rules change or
  the app returns to the foreground, as contacts may have changed.

## Refresh

- **[Implicit]** Every configuration write, screened call, return to the
  foreground, boot, app update, SIM card change, and change of time, time zone,
  or locale refreshes. A screened call thus re-arms a lost alarm.
- **[Implicit]** The next refresh is an exact alarm allowed while idle, so the
  surfaces change on time in Doze. `USE_EXACT_ALARM` needs no user grant.
- **[Implicit]** An alarm in the hour repeated when daylight saving time ends
  keeps the current offset, so it never falls before now.
- **[Implicit]** SIM card changes arrive as `CARRIER_CONFIG_CHANGED`: Android
  delivers it to manifest receivers despite the limits on implicit broadcasts,
  and telephony sends it whenever a SIM loads, also late after boot, or is
  removed. The phone process sends it, so the receiver is exported and checks
  the protected action.
- **[Implicit]** What refreshes observe, such as the end of first setup, that
  Padla asked to notify, the last duty, and calls Padla could not screen, is
  stored apart from the configuration and kept out of backups and device
  transfers, as it describes this phone.

### Clock jumps

- **[Explicit]** After a suspicious jump of the clock, a refresh removes nothing
  for the time: no ended exception or span, no passed start, and no journal
  entry or period. What is removed is lost for good, while decisions use the
  current time and are right again with the clock.
- **[Implicit]** The clock has jumped when the time was set, or when wall-clock
  and elapsed time drift apart by more than a couple of minutes between
  refreshes. Nothing is removed until the clock has kept pace for a day, within
  which a wrong clock is usually noticed and corrected.
- **[Implicit]** The first refresh after boot cannot compare the clocks, so it
  removes nothing but starts no day of distrust, so a phone restarted daily
  still removes what ended. Distrust from before a boot lasts the rest of its
  day of running time. A time zone change moves no instant and is no jump.
- **[Implicit]** A clock already wrong at boot goes unnoticed, as only a network
  time reference could tell.
- **[Implicit]** Periods that start in the future were recorded under a clock
  set ahead, so a trusting refresh drops them and removes nothing for age while
  it finds them. Entries removed for age meanwhile stay removed.

### Journal and summaries

- **[Implicit]** The refresh records each period as it sees the global state
  change, and a call belongs to the period it arrived in by time, so recorded
  periods keep their calls when the working hours are edited later.
- **[Implicit]** The refresh removes ended exceptions only after recording
  periods, as the state changes it missed follow them.
- **[Implicit]** A state change that a scheduled refresh missed, as after a lost
  alarm, starts its period when the configuration says; one the user makes
  starts when its refresh sees it. Missed changes follow the configuration as it
  is at the next refresh.
- **[Implicit]** A trusting refresh removes calls, periods, and noted calls
  older than the retention.
- **[Implicit]** A summary is due when a refresh sees work calls ring, or Padla
  switched off, after it last saw them rejected. Padla stores that last duty and
  the time up to which calls are summarized.
- **[Implicit]** Calls Padla could not screen are only counted, so their times
  are noted with what refreshes observe instead of in the journal. A summary
  counts and removes them within the refresh's write, as the screening service
  notes them without the refresh lock.

## State surfaces

- **[Implicit]** The status notification is an ordinary ongoing notification at
  low importance, which keeps its status-bar icon. Nothing runs between
  refreshes, so Padla needs no foreground service.
- **[Implicit]** The attention notification has one id, posted again or removed
  at each refresh. An update in place does not alert again; a repost after a
  dismissal does.
- **[Implicit]** The tile is an active tile, updated when a refresh requests it,
  so it is current before the shade opens.
- **[Implicit]** The tile shows the state the last refresh stored, and a tap
  toggles that state, so a tap on a stale tile changes nothing and its refresh
  corrects the tile. A tile a tap cannot change is unavailable, so SystemUI
  ignores taps.
- **[Implicit]** Padla's activity handles the tile-preferences action, so a long
  press on the tile opens it.

## Backup

- **[Explicit]** A restored backup or device transfer drops the SIM roles, as
  they are stored by the subscription IDs of the phone that made it, which may
  name other cards here.
- **[Implicit]** A backup agent drops them once a restore finishes, also onto
  the same phone, and keeps Auto Backup, which stores the configuration as a
  file.

## Open questions

- Does HyperOS show its own notice for a call Padla rejects?
- Telecom cannot bind the screening service before the first unlock after a
  reboot, as it is not direct-boot aware and the configuration lives in
  credential-protected storage, so work calls ring until then. Should Padla
  screen calls before the first unlock?
- Does HyperOS Autostart, off by default for sideloaded apps, keep
  `BOOT_COMPLETED`, `CARRIER_CONFIG_CHANGED`, or the refresh alarm from Padla?
- Does HyperOS show a status-bar icon for a low-importance notification, or does
  its own status-bar setting hide it?
- Does a long press on the tile in HyperOS's control center open Padla?
