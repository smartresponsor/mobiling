# Client 0.2.25 Native Access Session Restoration

- Purpose: restore Accessing-owned mobile auth state after process restart without requiring another sign-in.
- Android and iOS now persist the Accessing session status together with access, refresh, expiry, and pending tokens.
- Cold start behavior:
  - valid `verification_pending` state restores the verification screen locally;
  - valid `second_factor_pending` state restores the second-factor screen locally;
  - expired pending transactions are not restored;
  - access tokens expiring within 60 seconds are proactively rotated before `/access/session`;
  - valid bearer sessions route directly to Dashboard;
  - terminal unauthorized responses clear secure state.
- Pending restoration does not trigger an email resend or create a new challenge.
- Android uses Android Keystore-backed encrypted storage.
- iOS uses device-only Keychain storage.
- Native continuation UI build gates were confirmed green before this milestone.
- This restoration slice requires the same Android and iOS native build gates after integration.
