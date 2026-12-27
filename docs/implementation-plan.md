# Implementation plan

## Stage 0 — project and CLI environment
- Set up Antigravity workspace and read `AGENTS.md`.
- Install JDK, Android command-line SDK tools, Gradle, platform-tools.
- Build a blank Compose app from command line.
- Install to a real Android phone with ADB.

**Done when:** clean CLI build and install are repeatable.

## Stage 1 — connectivity dashboard
- Implement network callback registration/unregistration.
- Display Wi-Fi/cellular availability, internet capability and validation.
- Add user preference to permit cellular use.
- Add safe reachability probes to a controlled test endpoint.

**Done when:** changes to Wi-Fi/mobile data are reflected correctly.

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
