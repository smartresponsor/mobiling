# Client 0.2.23 Native Access Token Storage

- Purpose: persist Accessing-owned opaque mobile session state securely in the active native clients.
- Android:
  - stores access, refresh, expiry, and pending tokens using AES-GCM with an Android Keystore key;
  - forwards Bearer access tokens and `X-Device-Name`;
  - performs one refresh rotation and retries once after HTTP 401;
  - forwards the stored pending token for verification and second-factor continuations;
  - clears secure state after logout or terminal unauthorized response.
- iOS:
  - stores access, refresh, expiry, and pending tokens in Keychain generic-password items;
  - uses `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`;
  - forwards Bearer access tokens and `X-Device-Name`;
  - performs one refresh rotation and retries once after HTTP 401;
  - forwards the stored pending token for verification and second-factor continuations;
  - clears Keychain state after logout or terminal unauthorized response.
- Accessing remains the sole owner of token issuance, refresh rotation, replay detection, verification, and second-factor validation.
- mobile-edge remains a stateless BFF.
- Android build target: `client/android/.\gradlew.bat :app:assembleDebug --no-daemon --stacktrace`.
- iOS build target: generate with XcodeGen and run the documented `xcodebuild` command on macOS.
