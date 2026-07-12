# Client 0.2.24 Native Access Continuation UI

- Purpose: replace passive verification and second-factor states with interactive native forms.
- Android:
  - verification screen accepts a code, confirms it through Accessing, and supports resend;
  - second-factor screen accepts authenticator or recovery codes and supports challenge refresh;
  - successful responses reuse `AccessAuthSessionPayload.toAccessScreen()` and route to Dashboard when authenticated.
- iOS:
  - verification view accepts a code, confirms it through Accessing, and supports resend;
  - second-factor view accepts authenticator or recovery codes and supports challenge refresh;
  - successful responses reuse `AuthSessionPayload.toAccessScreen()` and route to Dashboard when authenticated.
- Pending tokens are never entered by the user and remain in Android Keystore-backed or iOS Keychain-backed storage.
- Native clients do not validate verification or second-factor codes locally.
- Accessing remains the owner of verification, challenge state, authentication, token issuance, and replay protection.
- Android build gate: `client/android/.\gradlew.bat :app:assembleDebug --no-daemon --stacktrace`.
- iOS build gate: generate the Xcode project and run the documented simulator `xcodebuild` command on macOS.
