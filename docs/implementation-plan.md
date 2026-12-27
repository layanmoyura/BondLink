# Implementation plan

## Stage 0 — project and CLI environment
- [x] Set up Antigravity workspace and read `AGENTS.md`.
- [x] Install JDK 17 (Temurin 17.0.21.1), Android command-line SDK tools (`platform-tools`, `platforms;android-35`, `build-tools;35.0.0`, plus AGP 8.7.2's default `build-tools;34.0.0`), and Gradle 8.9 wrapper in user-space.
- [x] Build a blank Compose app (`com.bondlink`, `minSdk = 26`, `compileSdk = targetSdk = 35`) and run unit smoke test from command line.
- [ ] Install and launch on a real Android phone with ADB (pending connected device).

**Done when:** clean CLI build and install are repeatable. *(CLI build and unit test verified; physical-device install still pending.)*

## Stage 1 — connectivity dashboard
- [x] Implement network callback registration/unregistration (`:connectivity` `ConnectivityMonitor`, passive callbacks, safe unregister on `onStop`).
- [x] Display Wi-Fi/cellular availability, internet capability, validation, metered flag, and policy-selected path preview (`:core` + `:app` Compose dashboard).
- [x] Add user preference to permit cellular use, persisted in `SharedPreferences` and defaulting to **OFF**.
- [x] Add unit tests for path classification, policy selection, and callback state transitions (`:core`: 13 tests passing).
- [ ] Add safe reachability probes to a controlled test endpoint (deferred until Stage 4 / controlled BondLink echo endpoint exists).
- [ ] Verify Wi-Fi/mobile data toggles on a physical Android device.

**Done when:** changes to Wi-Fi/mobile data are reflected correctly on device. *(CLI build and unit tests verified; physical-device test and controlled echo probe pending.)*

## Stage 2 — VPN lifecycle
- Implement VPN permission request.
- Implement foreground service and persistent notification.
- Establish a TUN with no default route initially.
- Implement reliable stop/revoke/restart lifecycle.

**Done when:** repeated connect/disconnect works without leaked service or loss of normal connectivity.

## Stage 3 — single-path tunnel
- Choose reviewed secure transport.
- Implement session authentication and key lifecycle.
- Implement TUN packet pump.
- Implement gateway TUN and scoped forwarding/NAT.
- Add DNS and IPv6 policy.
- Add reconnect and MTU handling.

**Done when:** full bidirectional Internet traffic passes through one gateway and leak tests pass.

## Stage 4 — smart failover
- Create a separate network-bound socket per path.
- Track RTT, loss, reachability and path state.
- Implement safe path migration and reconnect.
- Add cellular opt-in and data-use display.

**Done when:** a controlled Wi-Fi outage moves the session to cellular without manual restart, where the device/carrier permits.

## Stage 5 — multipath bonding
- Implement packet sequence numbers and authenticated path IDs.
- Implement bounded reorder buffer at both ends.
- Add ACK/loss signals, pacing and congestion-aware scheduling.
- Add downlink aggregation.
- Add per-path byte counters and diagnostics.

**Done when:** two independent uplinks carry traffic concurrently and measured throughput/reliability is compared with single-path baselines.

## Stage 6 — hardening
- Fuzz protocol parsers.
- Test replay, malformed packets, reconnect storms and server overload.
- Verify DNS/IPv4/IPv6 leak behavior.
- Test battery, thermal load, background execution and device vendors.
- Firewall, quotas, service sandboxing, monitoring and key rotation.
