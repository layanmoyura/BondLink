# Implementation plan

## Stage 0 — project and CLI environment
- [x] Set up Antigravity workspace and read `AGENTS.md`.
- [x] Install JDK 17 (Temurin 17.0.21.1), Android command-line SDK tools (`platform-tools`, `platforms;android-35`, `build-tools;35.0.0`, plus AGP 8.7.2's default `build-tools;34.0.0`), and Gradle 8.9 wrapper in user-space.
- [x] Build a blank Compose app (`com.bondlink`, `minSdk = 26`, `compileSdk = targetSdk = 35`) and run unit smoke test from command line.
- [x] GitHub Actions CI/CD building and uploading downloadable debug APK artifact (`bondlink-debug-apk`).
- [ ] Install and launch on a real Android phone with ADB (pending connected device).

**Done when:** clean CLI build and install are repeatable. *(CLI & CI verified; physical-device install pending.)*

## Stage 1 — connectivity dashboard
- [x] Implement network callback registration/unregistration (`:connectivity` `ConnectivityMonitor`, passive callbacks, safe unregister on `onStop`).
- [x] Display Wi-Fi/cellular availability, internet capability, validation, metered flag, and policy-selected path preview (`:core` + `:app` Compose 4-tab UI).
- [x] Add user preference to permit cellular use, persisted in `SharedPreferences` and defaulting to **OFF**.
- [x] Add unit tests for path classification, policy selection, and callback state transitions (`:core`: 13 tests passing).
- [ ] Verify Wi-Fi/mobile data toggles on a physical Android device.

**Done when:** changes to Wi-Fi/mobile data are reflected correctly on device. *(CLI verified; physical-device test pending.)*

## Stage 2 — VPN lifecycle
- [x] Implement VPN permission request (`VpnService.prepare()` + `ActivityResultContracts`).
- [x] Implement foreground service (`specialUse` + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`), persistent notification with Stop action, and `POST_NOTIFICATIONS` runtime handling on Android 13+.
- [x] Establish an isolated test TUN (`10.255.255.1/32`, MTU `1400`) with **no default route** and **no DNS override**.
- [x] Implement reliable start/stop/revoke/`START_NOT_STICKY` lifecycle state machine (`:core` `VpnLifecycleReducer` + 3 unit tests).
- [ ] Verify repeated connect/disconnect and revoke on a physical Android phone.

**Done when:** repeated connect/disconnect works without leaked service or loss of normal connectivity. *(Code & unit tests verified; physical-device test pending.)*

## Stage 3a — secure tunnel design review
- [x] Compare WireGuard vs. custom multipath UDP + reviewed Noise/AEAD (`docs/secure-tunnel-design.md`).
- [x] Document key lifecycle, nonce uniqueness across paths, replay protection, session/path IDs, bounded reorder, MTU, CC/pacing, DNS/IPv4/IPv6 leak gates, JNI/NDK, and licensing.

## Stage 3b — single-path encrypted tunnel *(pending cloud VPS & crypto sign-off)*
- [ ] Implement approved reviewed secure transport (WireGuard or Noise/AEAD).
- [ ] Implement session authentication, provisioning, and key rotation.
- [ ] Implement Android TUN packet pump with `VpnService.protect()`.
- [ ] Implement gateway TUN and scoped forwarding/NAT.
- [ ] Add DNS and IPv6 policy.
- [ ] Pass DNS, IPv4, and IPv6 leak tests **before** installing default routes.

**Done when:** full bidirectional Internet traffic passes through one gateway and leak tests pass.

## Stage 4 — per-network sockets & smart failover
- [x] Create `NetworkBoundUdpSocket` calling `Network.bindSocket()` before sending (`:transport`).
- [x] Implement strict bounded echo probe codec (`BNDL` v1 `PING`/`PONG`), `PathHealthTracker` (EWMA RTT, loss, hysteresis), and `FailoverController` (cooldown + immediate failed-path switch) with unit tests.
- [x] Add Cloud Config UI rejecting blank hosts and public DNS servers; persists unconfigured by default.
- [x] Implement Stage 4a Rust echo/health probe gateway (`gateway/`) + hardened `systemd` unit + scoped firewall/rollback docs.
- [x] Add loopback UDP round-trip & timeout integration tests (`:transport`: 2 tests passing).
- [ ] Deploy echo gateway to a real Linux VPS and verify controlled Wi-Fi outage failover on a physical Android phone.

**Done when:** a controlled Wi-Fi outage moves the session to cellular without manual restart, where the device/carrier permits.

## Stage 5 — multipath bonding *(foundation unit-tested only)*
- [x] Unit-tested bounded sequence/reorder buffer building block (`:core` `BoundedReorderBuffer`).
- [ ] Implement authenticated path IDs and encrypted multipath framing.
- [ ] Implement bidirectional reorder buffer in live tunnel engine.
- [ ] Add ACK/loss signals, pacing and congestion-aware scheduling.
- [ ] Add downlink aggregation.
- [ ] Publish single-path vs. failover vs. hybrid baseline comparisons.

**Done when:** two independent uplinks carry traffic concurrently and measured throughput/reliability is compared with single-path baselines.

## Stage 6 — hardening
- [ ] Fuzz protocol parsers.
- [ ] Test replay, malformed packets, reconnect storms and server overload.
- [ ] Verify DNS/IPv4/IPv6 leak behavior.
- [ ] Test battery, thermal load, background execution and device vendors.
- [ ] Firewall, quotas, service sandboxing, monitoring and key rotation.
