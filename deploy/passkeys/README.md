# Native Passkey Domain Association

Use one stable HTTPS relying-party domain for Accessing, Android, iOS, and browser WebAuthn.

## Accessing

Set both values to the public relying-party domain and origin:

```text
ACCESSING_PASSKEY_RP_ID=auth.example.com
ACCESSING_PASSKEY_ORIGIN=https://auth.example.com
```

Do not use the internal mobile-edge or container hostname.

## Android

1. Replace the certificate placeholder in `assetlinks.json.template` with every accepted release signing certificate SHA-256 fingerprint.
2. Publish the result without redirects or authentication at `https://<RP_ID>/.well-known/assetlinks.json`.
3. Keep `package_name` synchronized with the Android `applicationId`.

## iOS

1. Replace the Apple team placeholder in `apple-app-site-association.template`.
2. Publish the result without a file extension, redirects, or authentication at either supported path:

```text
https://<RP_ID>/.well-known/apple-app-site-association
https://<RP_ID>/apple-app-site-association
```

3. Set the Xcode build setting `PASSKEY_RP_ID` to the same RP ID. `Mobiling.entitlements` expands it as `webcredentials:$(PASSKEY_RP_ID)`.
4. Ensure the App ID has Associated Domains capability enabled in the Apple Developer portal.

Validate both files over HTTPS before device testing. The RP ID, published association files, signed application identifiers, and Accessing origin must agree exactly.
