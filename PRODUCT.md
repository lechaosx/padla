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
- **[Implicit]** When working hours start, a summary lists the calls rejected
  while they were off.

## Scope and distribution

- **[Explicit]** Padla screens calls without becoming the default phone app.
- **[Explicit]** SMS handling is out of scope for now.
- **[Explicit]** The target device is a Poco X7 on HyperOS 3.
- **[Explicit]** Padla is sideloaded, not published on Google Play.
- **[Explicit]** A release is a commit tagged `v<semver>`.

## Open questions

- Should Padla hide notifications for SMS that reach the work SIM outside
  working hours?
