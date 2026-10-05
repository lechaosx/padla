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
- **[Implicit]** The release `versionName` is the tag without its `v`, and
  `versionCode` is `major × 1 000 000 + minor × 1 000 + patch`.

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
  screening app rejects. A job triggered by the next change to the call log
  deletes every entry that records Padla's screening service as the blocker.

## Open questions

- During screening on HyperOS 3, does the work SIM already report that it is
  ringing?
- After Padla deletes a rejected call's history entry, does HyperOS still show
  any trace of the call, such as its own blocked-call notice?
