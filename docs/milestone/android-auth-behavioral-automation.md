# Android Auth Behavioral Automation Milestone

## Scope

This milestone establishes deterministic Android behavioral coverage for access entry without production credentials or live backend dependencies.

## Covered scenarios

- New-user registration routes to verification.
- Existing-user sign-in routes to dashboard.
- Invalid credentials render a visible safe status.
- Verification confirmation routes to dashboard.
- Restored authenticated session opens dashboard.
- Logout clears the session and returns to access welcome through a deterministic JVM coordinator test.

## Test architecture

- `AccessAuthActions` is the narrow app-level auth behavior seam.
- `AccessAuthFeatureBridge` remains the production implementation.
- `AccessBehaviorTest` injects a deterministic in-memory fake.
- Tests use stable Compose semantics tags rather than visible text selectors.
- Fake payloads contain no production tokens, accounts, or secrets.

## Observability

Registration, sign-in, and verification surfaces render bounded exception messages through `safeAccessMessage`.
Messages are limited to one line and 240 characters. Passwords and tokens are never added to logs or test evidence.

## Automation

`tool/Invoke-MobilingDiagnostic.ps1` now runs:

1. Kotlin compilation.
2. Unit tests.
3. App and instrumentation APK assembly.
4. SHA-256-aware device installation only when either APK changes.
5. Direct `adb shell am instrument` execution without UTP reinstall/uninstall.
6. Lint.
7. Debug assembly and cold launch.
8. App-PID-filtered runtime fatal scan.

Instrumentation evidence is written into each one-shot directory:

- `behavior-build.log`
- `behavior-install.log` when APK hashes change
- `behavior-test.log`

Installed APK hashes are cached per device under `watchdog/runtime/device-cache/`. This avoids the MIUI package-installer and Play Protect race that can remove the application after UTP has already started instrumentation.

## Command

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass `
  -File D:\PhpstormProjects\www\Mobiling\tool\Invoke-MobilingDiagnostic.ps1 `
  -Serial 14a7d7fc
```

## Green criteria

The milestone is GREEN only when compilation, unit tests, behavioral instrumentation, lint, assembly, install, launch, process verification, and app-PID fatal scan all pass.

## Limitations

Passkey system UI and email delivery are outside deterministic instrumentation scope. Their application routing and error surfaces remain covered through the auth action seam.
