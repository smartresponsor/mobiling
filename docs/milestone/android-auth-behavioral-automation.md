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
3. `:app:connectedDebugAndroidTest`.
4. Lint.
5. Debug assembly.
6. APK installation and cold launch.
7. App-PID-filtered runtime fatal scan.

Instrumentation evidence is copied into each one-shot directory:

- `androidTest-results/`
- `androidTest-report/`
- `behavior-test.log`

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
