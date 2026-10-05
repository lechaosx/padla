# Architecture decisions

These choices constrain implementation. [PRODUCT.md](PRODUCT.md) owns intended
behavior and future scope. Use [source navigation](MAINTAINERS.md#source-navigation)
to find implementation and verification details.

**[Explicit]** means requested or clearly endorsed by the user.
**[Implicit]** means selected by an agent; passive acceptance does not change it.

## Stack

- **[Explicit]** Kotlin with Jetpack Compose and Material 3 dynamic color.
- **[Explicit]** One Gradle module using the Kotlin DSL and a version catalog,
  wired by hand without a DI framework.
- **[Explicit]** DataStore with kotlinx.serialization stores the configuration
  and the journal of screened calls.
- **[Explicit]** minSdk 34; target and compile SDK 37.
- **[Explicit]** A Nix flake provides the development shell.
- **[Explicit]** GitHub Actions checks every push and pull request. A `v*` tag
  builds a signed APK and attaches it to a GitHub release.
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
- **[Implicit]** Padla holds `READ_CONTACTS` so that Telecom also passes calls
  from contacts to the screening service.
- **[Implicit]** If Telecom provides the call's phone account, that identifies
  the SIM. Otherwise the SIM is the only one whose telephony stack reports
  ringing, because AOSP withholds the account from screening apps. A call whose
  SIM cannot be identified is allowed.
- **[Implicit]** Telecom still writes call-history entries for calls that a
  screening app rejects. A job triggered by the next changes to the call log
  deletes every blocked-call entry that records Padla's screening service. The
  call type matters because Telecom also records Padla on calls it allowed.
- **[Implicit]** Deleting the entries needs only `WRITE_CALL_LOG`. It is
  hard-restricted, so Android grants it only if the installer exempts it.
  `adb install` exempts hard-restricted permissions and AOSP's package installer
  does not, so Padla is first installed with `adb`.
- **[Implicit]** Setup asks for Padla to be exempt from battery optimisation.
  Doze otherwise holds back the cleanup job while the phone is idle, leaving
  rejected calls in the call history.

## Availability policy

- **[Implicit]** The schedule, the global state, and the screening decision are
  pure Kotlin without Android types, so JVM unit tests cover them. Callers pass
  in the current time, whether the caller is a contact, and the number matcher.
- **[Implicit]** The global state and when it next changes are one computation
  from the configuration and the current time. Every surface that shows the
  state reads it and re-reads it at that change.
- **[Implicit]** Times are local wall-clock values, including an override's end,
  so the schedule follows the phone's time zone and daylight saving time.
- **[Implicit]** Numbers match with `PhoneNumberUtils.areSamePhoneNumber`, using
  the work SIM's country and falling back to the network's country.
- **[Implicit]** During screening, a contacts lookup of the caller's number
  decides whether the caller is a contact and supplies the name for the journal.

## State surfaces

- **[Implicit]** One refresh updates the status notification and the Quick
  Settings tile, posts a due summary, and schedules the next refresh for when
  the global state changes. It runs after every configuration write and every
  screened call, when the app returns to the foreground, and after boot, an app
  update, and changes of time, time zone, or locale. A screened call thus
  re-arms an alarm that was lost.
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
- **[Implicit]** A summary is due when the refresh sees work calls ring after
  it last saw them rejected, ignoring the time Padla was off. Padla stores that
  last duty and the time up to which rejected calls of the journal are already
  summarized.

## Open questions

- During screening on HyperOS 3, does the work SIM already report that it is
  ringing?
- After Padla deletes a rejected call's history entry, does HyperOS still show
  any trace of the call, such as its own blocked-call notice?
- Until the first unlock after a reboot, Telecom cannot bind the screening
  service: it is not direct-boot aware and the configuration lives in
  credential-protected storage. Work calls ring until the phone is unlocked.
  Should Padla screen calls before the first unlock?
- Does HyperOS Autostart, which is off by default for sideloaded apps, keep
  `BOOT_COMPLETED` or the refresh alarm from reaching Padla?
- Does HyperOS show a status-bar icon for Padla's low-importance status
  notification, or does its own status-bar icon setting hide it?
- Does the HyperOS package installer exempt `WRITE_CALL_LOG`, and does an update
  through it keep the exemption from `adb install`? `adb shell dumpsys package
  io.github.lechaosx.padla` shows `RESTRICTION_INSTALLER_EXEMPT` on the
  permission when it is exempt.
