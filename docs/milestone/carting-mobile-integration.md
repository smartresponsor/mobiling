# Carting mobile integration milestone

## Objective

Deliver complete Carting business coverage in Mobiling for Android and iOS through the existing mobile-edge boundary, without moving pricing, inventory, payment, committed order, tax, promotion, or shipping ownership into Mobiling.

Carting remains the owner of mutable cart state, cart lines, lifecycle, checkout readiness, and checkout handoff. Mobiling owns native presentation, client-side orchestration, navigation, local interaction state, request transport, and platform diagnostics.

## Current factual state

### Carting package

The current Carting component provides:

- mutable anonymous and owner-associated carts;
- add, quantity mutation, and removal operations;
- item snapshot invariants;
- guest-to-owner merge behavior;
- checkout readiness inspection;
- checkout handoff generation;
- optimistic locking metadata;
- one-handoff-per-cart uniqueness metadata;
- Cart-owned business HTTP routes;
- green package PHPUnit and PHPStan gates.

### Mobile edge

Existing mobile routes:

- `GET /cart/current`;
- `POST /cart/item`;
- `POST /cart/checkout-handoff`.

Resolved upstream Carting routes:

- `GET /cart`;
- `POST /cart/items`;
- `PATCH /cart/items/{itemId}`;
- `DELETE /cart/items/{itemId}`;
- `POST /cart/checkout`.

The mobile-edge adapter unwraps `CartSurfaceContract.summary` and `CartMutationResultValue.summary`, maps `handoffReference`, forwards `X-Cart-Token`, and exposes stable POST-only mobile transport routes for quantity and line omission. Guest-to-owner merge, durable token persistence, readiness detail, and live host validation remain open.

### Android

Present:

- cart contracts;
- `CartReader`, `CartWriter`, and `CartCheckoutGateway`;
- `CartHttpGateway`;
- load, add, and checkout-handoff use cases;
- `CartFeatureBridge`;
- `CartMobileScreen`;
- app-shell wiring;
- route declarations.

Actual business coverage is partial. The screen only loads, lists, totals, and refreshes the cart. Existing add and checkout-handoff bridge methods are not exposed in the screen. Quantity update, removal, empty-cart action, add-from-catalog, checkout navigation, result handling, and resilient token/session behavior are absent.

### iOS

Present:

- `MobileRoute.cart`;
- `MobileRoute.cartCheckout`;
- `MobileRoute.cartCheckoutResult`;
- route parsing.

Absent:

- Cart contracts;
- data gateway;
- use cases;
- feature bridge;
- native cart screen;
- app-shell dependency wiring;
- dashboard rendering;
- checkout and result views;
- cart route inclusion in `isCurrentlyRenderable()`;
- tests.

Therefore iOS Carting integration is currently route-only and not business-capable.

## Coverage target

Both platforms must support:

1. Load the current cart.
2. Persist and resend the cart token where required.
3. Render empty, loading, loaded, stale, unavailable, and converted states.
4. Add an offer from a catalog/product surface.
5. Change line quantity using server-authoritative results.
6. Remove a line.
7. Refresh totals after every mutation.
8. Display availability/readiness failures without inventing local business rules.
9. Prepare checkout handoff exactly once.
10. Open or route to the returned checkout target.
11. Render checkout result/deep-link state.
12. Recover safely from 409, 422, 503, timeout, and malformed payload responses.

## Executable implementation plan

### M0 — Contract reconciliation

**Step 1. Reconcile Carting and mobile-edge routes.**

- Confirm the host adapter that maps mobile-edge upstream calls to the current Carting business controller.
- Select one canonical upstream API shape.
- Remove obsolete route aliases only after Android and iOS callers are migrated.
- Document status-code semantics for current, mutation, and checkout handoff.

**Step 2. Expand the mobile-edge Cart contract.**

Add routes and schemas for:

- quantity update;
- line removal;
- checkout readiness detail when returned by Carting;
- stable error payloads;
- cart token forwarding;
- optional owner merge trigger only if the host authentication lifecycle requires an explicit mobile call.

Expected mobile routes:

- `GET /cart/current`;
- `POST /cart/item`;
- `PATCH /cart/item/{itemId}`;
- `DELETE /cart/item/{itemId}`;
- `POST /cart/checkout-handoff`.

**Step 3. Add mobile-edge contract and normalization tests.**

- success fixtures for every route;
- 409 readiness fixture;
- 422 mutation fixture;
- 503 upstream-unavailable fixture;
- malformed upstream payload test;
- cart-token and authorization forwarding tests.

### M1 — Android completion

**Step 4. Complete Android contracts and gateways.**

- add update-quantity and remove-line request contracts;
- extend `CartWriter`;
- extend `CartHttpGateway`;
- preserve cart token and auth/session headers through the shared runtime mechanism;
- parse stable error codes instead of emitting HTTP-number-only errors.

**Step 5. Complete Android use cases and feature bridge.**

- update quantity;
- remove line;
- prepare checkout handoff;
- optional retry current cart;
- map transport errors into presentation-safe result states.

**Step 6. Replace the Android read-only screen with a full cart state model.**

Required states:

- loading;
- empty;
- loaded;
- mutating;
- checkout preparing;
- validation failure;
- unavailable;
- converted.

Required controls:

- increment/decrement quantity;
- explicit quantity entry where appropriate;
- remove line;
- retry;
- checkout;
- disabled controls during mutation.

**Step 7. Integrate Android Catalog-to-Cart.**

- expose `Add to cart` only where an offer reference exists;
- pass only offer reference and requested quantity as authoritative inputs;
- do not trust local title or price as business truth;
- refresh mini-cart/cart state after success;
- surface provider validation failures inline.

**Step 8. Implement Android checkout navigation and result handling.**

- invoke checkout handoff once;
- handle returned URL or route contract;
- support `cart/checkout/result/{checkoutId}`;
- prevent repeated taps and duplicate handoff attempts;
- reload cart after result or cancellation.

### M2 — iOS parity

**Step 9. Create the complete iOS Cart slice.**

Add mirrored files under:

- `client/ios/Contract/Cart/`;
- `client/ios/Data/Cart/`;
- `client/ios/UseCase/Cart/`;
- `client/ios/App/Cart/`.

Required types:

- cart payload;
- cart item payload;
- add-item request;
- quantity-update request;
- checkout-handoff payload;
- reader/writer/checkout gateway protocols;
- HTTP gateway;
- load/add/update/remove/checkout use cases;
- `CartFeatureBridge`.

**Step 10. Implement the native SwiftUI cart screen.**

- mirror Android functional states and controls;
- use server-authoritative totals;
- format currency through platform APIs;
- provide VoiceOver labels and Dynamic Type-safe layout;
- prevent concurrent mutation taps;
- display stable error messages from error codes.

**Step 11. Wire iOS shell, navigation, catalog, and checkout.**

- add `cartFeatureBridge` to `MobilingAppShell`;
- add it to `MobileDashboardShellView`;
- mark cart routes renderable;
- render cart from Navigating publication;
- connect Catalog `Add to cart`;
- implement checkout and checkout-result route handling;
- add `App/Cart` to `Package.swift` sources.

### M3 — Cross-platform release gates

**Step 12. Add parity, build, and live integration gates.**

- mobile-edge typecheck/build/contract tests;
- Android unit tests for gateway, bridge, reducer/state model, and navigation;
- Android debug APK build;
- iOS Swift package build/tests;
- iOS simulator build when Xcode runtime is available;
- contract parity guard comparing Android, iOS, OpenAPI, and fixtures;
- live smoke against a host with Carting enabled;
- concurrent checkout smoke verifying one handoff per cart;
- offline/retry and process-recreation smoke for cart-token persistence.

## Step count and delivery estimate

The complete integration requires **12 major implementation steps**.

Practical iteration estimate:

- M0 contract reconciliation: 2–3 iterations;
- Android completion: 4–6 iterations;
- iOS parity: 5–7 iterations;
- cross-platform gates and live validation: 3–5 iterations.

Expected total: **14–21 focused development iterations** for production-grade Android and iOS parity.

A minimal demonstrable release can be reached in approximately **8–10 iterations** by completing mobile-edge reconciliation, Android full cart actions, and the first functional iOS cart screen. That reduced target must not be labeled complete until checkout result handling, token persistence, platform tests, and live host validation are green.

## Implementation status after the first direct integration pass

Completed:

- Carting upstream routes reconciled to the current component controller.
- `CartSurfaceContract.summary`, `CartMutationResultValue.summary`, and checkout `handoffReference` are normalized by mobile-edge.
- `X-Cart-Token` is forwarded by mobile-edge and persisted across process restart through Android DataStore and an iOS async UserDefaults-backed token store.
- Mobile quantity and line-omission routes use POST-only business route grammar.
- OpenAPI and machine-readable route/upstream contracts are synchronized.
- Android contracts, gateway, use cases, bridge, quantity controls, line removal, empty/error/busy states, and checkout preparation are implemented.
- iOS contracts, actor gateway, use cases, bridge, SwiftUI cart screen, shell wiring, route rendering, and Package.swift inclusion are implemented.
- Fallback Catalog and Cart entries remain disabled until Navigating publishes them as enabled.
- Repository validation, mobile-edge quality gate, and Android debug assemble are green.

Open:

- Catalog-to-Cart actions on Android and iOS.
- Guest-to-owner merge is blocked on an explicit host contract: after Accessing authenticates, Carting must accept the guest `X-Cart-Token` plus authenticated owner context through a host-owned merge endpoint or automatic session hook; current mobile auth bridges expose no post-auth merge callback and Carting exposes no merge route.
- External checkout URL/deep-link navigation remains blocked because current Carting returns only `handoffReference`; native Android/iOS handoff-result routes and result screens are implemented.
- Extended structured error UX remains open, but Android/iOS gateways now preserve stable error code, HTTP status, message, and field errors.
- Extended runtime fixtures/tests for error normalization and malformed payload handling; surface, mutation, handoff, and fallback normalization are now release-gated.
- Host Carting bundle, routes, services, controller, Doctrine mapping, and PostgreSQL connection are now verified through a real `/cart` request. The remaining live-smoke blocker is only the unapplied host migration `DoctrineMigrations\\Version20260712012000`; the active console policy exposes no migration-write gate, so `cart_*` tables are not yet materialized and mobile-edge correctly continues to return stable `503 carting_api_unavailable`.
- Android Carting unit-test sources now cover bridge delegation and structured error classification, but `testDebugUnitTest` is not exposed by the current console-mcp allowlisted gate policy; production `assembleDebug` remains green.
- iOS Swift package/Xcode build and simulator validation on macOS.

## Exit criteria

- Android and iOS expose the same Carting business capabilities.
- No platform calculates price, tax, promotion, availability, or checkout readiness locally.
- Cart token and authenticated session behavior survive application restart.
- Add, update, remove, refresh, and checkout handoff work against mobile-edge.
- Checkout handoff is not duplicated by repeated taps or concurrent calls.
- Cart routes are published by Navigating and rendered only when enabled.
- Mobile-edge contracts match the host Carting API.
- Android, iOS, and mobile-edge gates are green.
- Live smoke confirms a real offer can move from Catalog to Cart and into checkout handoff.
