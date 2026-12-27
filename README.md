# BondLink — Antigravity-first Android development

BondLink is a personal Android connectivity-resilience app inspired by Speedify. It aims to support Wi-Fi + cellular path selection, automatic failover, and experimental multipath bonding through a self-hosted Linux gateway.

**Development environment:** Google Antigravity as the coding environment. Android Studio is not required. Android command-line tools, Gradle, JDK, and ADB are still required to build, install, and debug Android apps.

## Important status
This repository is a development specification and agent instruction pack. The initial app scaffold is not a completed VPN or Speedify clone. Do not claim Internet traffic is protected or bonded until a complete encrypted bidirectional tunnel, gateway TUN forwarding, NAT, DNS/IPv6 handling, and leak tests are implemented.

## Start here
1. Read `AGENTS.md`.
2. Read `docs/requirements.md`.
3. Follow `docs/antigravity-workflow.md`.
4. Give Antigravity one task at a time using `prompts/`.
5. Run the CLI checks in `docs/build-without-android-studio.md`.
6. Keep `docs/implementation-plan.md` updated as features are actually completed.

## Technology
- Android client: Kotlin + Jetpack Compose + Android `VpnService`
- Network selection: Android `ConnectivityManager` and `Network`
- Tunnel engine: Rust (later phase; JNI integration)
- Gateway: Rust + Linux TUN + routing/NAT
- Build: Gradle command line + Android SDK command-line tools
- IDE/agent: Google Antigravity

## Non-goals
- No root requirement on Android.
- No promise that two links always add their advertised speeds.
- No commercial accounts or subscription system for the personal MVP.
- No home-grown cryptography.
