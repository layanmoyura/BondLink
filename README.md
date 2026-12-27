<div align="center">

# BondLink

**Personal Android connectivity-resilience app for Wi-Fi + cellular failover and experimental multipath bonding via a self-hosted Linux Rust gateway.**

[![Android CI & APK](https://github.com/layanmoyura/BondLink/actions/workflows/android-ci.yml/badge.svg)](https://github.com/layanmoyura/BondLink/actions/workflows/android-ci.yml)
![Status](https://img.shields.io/badge/status-Pre--Cloud%20Ready-0F4C5C?style=flat-square)
![Android](https://img.shields.io/badge/Android-API%2026%E2%80%9335-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202024.10.01-4285F4?style=flat-square)
![Gradle](https://img.shields.io/badge/Gradle-8.9-02303A?style=flat-square&logo=gradle&logoColor=white)
![Gateway](https://img.shields.io/badge/Gateway-Rust%20Echo%20Ready-DEA584?style=flat-square&logo=rust&logoColor=black)

</div>

> **Honest Status Notice — Pre-Cloud Build (Not a Working VPN Yet)**
>
> All client-side modules, the 4-tab Jetpack Compose UI (**Status**, **Paths**, **Policy**, **Cloud**), the isolated `VpnService` lifecycle test TUN (**no default route**), per-`Network` UDP echo probes, the Stage 3a security design review, and the zero-dependency Rust UDP echo gateway + hardened `systemd` deployment templates are built and CI-tested.
>
> **Internet traffic is NOT encrypted, tunneled, or bonded yet.** Do not expect VPN protection or bandwidth aggregation until a cloud VPS is deployed, Stage 3b encrypted TUN forwarding/NAT is implemented, and DNS/IPv4/IPv6 leak tests pass on a physical device.

---

## App Screens (4-Tab Material 3 UI)

| Tab | What It Does |
| :--- | :--- |
| **Status** | Hero VPN lifecycle card (Start/Stop isolated test TUN with `NO DEFAULT ROUTE` badge), Android 13+ notification permission prompt, active path/policy/gateway summary, and Cloud Config shortcut. |
| **Paths** | Live Android `Network` objects with `DEFAULT` / `INTERNET` / `VALIDATED` / `METERED` chips, OS link estimates, per-path RTT (EWMA) / loss / echo byte counters, failover controller state, and Android 8–15 passive cellular note. |
| **Policy** | FR-01 data-use disclosure, explicit **Allow cellular data** toggle (**OFF by default**), mode selector (`Wi-Fi only`, `Smart failover`, `Cellular only`, locked `Hybrid bonding` roadmap card), battery-aware echo probe interval (`15s` / `5s` / `2s`), and bounded non-PII diagnostic event log. |
| **Cloud** | Self-hosted gateway config form (validates hostname/IPv4/IPv6 & port, rejects generic public DNS like `1.1.1.1`/`8.8.8.8`), enable/pause echo probing, VPS setup checklist, and honest release readiness gates. |

---

## Target Architecture

```mermaid
flowchart TB
    subgraph Android["Android Client (Kotlin / Jetpack Compose / API 26–35)"]
        UI["4-Tab UI: Status / Paths / Policy / Cloud\n(:app)"]
        CONN["ConnectivityManager & NetworkCallback\n(:connectivity)"]
        VPN["VpnService Test TUN (NO default route)\n(:vpn)"]
        TRANS["Per-Network UDP Echo Sockets & Probe Loop\n(:transport)"]
        CORE["Models, Policy, Failover, Codec, State Machines\n(:core)"]
        UI --> CONN
        UI --> VPN
        UI --> TRANS
        CONN --> CORE
        VPN --> CORE
        TRANS --> CORE
    end

    WIFI["Wi-Fi Path\n(bound UDP socket)"]
    CELL["Cellular Path\n(opt-in, bound UDP socket)"]

    subgraph Gateway["Self-Hosted Linux Gateway (Rust — gateway/)"]
        ECHO["Stage 4a: BNDL UDP Echo Responder\n(rate-limited, zero deps, hardened systemd)"]
        FUTURE["Stage 3b/5 (Planned): Noise/AEAD + TUN + NAT\n(see docs/secure-tunnel-design.md)"]
    end

    TRANS --> WIFI --> ECHO
    TRANS --> CELL --> ECHO
```

---

## Roadmap & Current Status

Tracked in [docs/implementation-plan.md](docs/implementation-plan.md) and gated by [docs/definition-of-done.md](docs/definition-of-done.md).

| Stage | Milestone | Status |
| :--- | :--- | :--- |
| **0** | **Project & CLI environment** — JDK 17, Android SDK 35, Gradle 8.9 wrapper, CI/CD APK | **CLI & CI verified** *(device install pending)* |
| **1** | **Connectivity dashboard** — `:core` & `:connectivity`, `NetworkCallback`, cellular opt-in (default OFF) | **CLI & CI verified** *(device test pending)* |
| **2** | **VPN lifecycle** — `:vpn`, `VpnService.prepare()`, `specialUse` FGS, isolated test TUN (**no default route**) | **CLI & CI verified** *(device test pending)* |
| **3a** | **Secure tunnel design review** — WireGuard vs. Noise/AEAD multipath ([docs/secure-tunnel-design.md](docs/secure-tunnel-design.md)) | **Doc complete** |
| **3b** | **Single-path encrypted tunnel & NAT** — crypto, TUN pump, DNS/IPv6 leak tests | **Pending VPS & sign-off** |
| **4** | **Per-network sockets & smart failover** — `:transport`, `BNDL` echo codec, `FailoverController`, Rust echo gateway | **CLI & CI verified** *(VPS deploy pending)* |
| **5** | **Multipath bonding** — live reorder/CC/downlink aggregation *(buffer foundation unit-tested in `:core`)* | Planned |
| **6** | **Hardening** — parser fuzzing, replay/overload tests, leak tests, battery & OEM validation | Planned |

---

## Verified Tech Stack

| Component | Version / Detail |
| :--- | :--- |
| Application ID | `com.bondlink` |
| Android SDK | `minSdk = 26` (Android 8.0), `compileSdk = 35`, `targetSdk = 35` |
| Build Toolchain | JDK `17` (Temurin), Gradle `8.9` wrapper, AGP `8.7.2` |
| Language & UI | Kotlin `2.0.21`, Jetpack Compose BOM `2024.10.01`, Material 3 |
| Echo Gateway | Rust (std-only, zero third-party deps, hardened `systemd` unit) |
| Testing | 26 Android/JVM unit tests + Rust unit tests (`cargo test` in CI) |

---

## Download Artifacts from GitHub Actions (No Local Build)

Every push to `main`, pull request, and manual run via **Actions → Android CI & APK → Run workflow** produces:
- **`bondlink-debug-apk`** — downloadable `app-debug.apk` (with SHA-256 in the run summary)
- **`bondlink-gateway-linux-x86_64`** — compiled Linux echo gateway binary for your VPS
- **`test-reports`** — Gradle HTML unit test reports

Pushing a version tag (e.g. `git tag v0.2.0-precloud && git push origin v0.2.0-precloud`) publishes both binaries and `.sha256` checksums as a GitHub Pre-release.

---

## Quick Start (Command Line)

Full Linux (Ubuntu) and Windows PowerShell setup guides are in [docs/build-without-android-studio.md](docs/build-without-android-studio.md).

```bash
export JAVA_HOME="$HOME/.local/jdks/jdk-17"
export ANDROID_HOME="$HOME/Android/Sdk"
export ANDROID_SDK_ROOT="$HOME/Android/Sdk"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

./gradlew :core:test :connectivity:testDebugUnitTest :vpn:testDebugUnitTest :transport:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug
```

Install on a connected physical Android phone:
```bash
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell monkey -p com.bondlink 1
```

Cloud VPS echo gateway deployment guide: [gateway/deploy/README.md](gateway/deploy/README.md).

---

## Repository Structure

```text
BondLink/
├── app/                     # 4-tab Jetpack Compose Android UI (Status/Paths/Policy/Cloud)
├── core/                    # Pure Kotlin models, policy, failover, codec, VPN FSM & reorder buffer
├── connectivity/            # Passive ConnectivityManager callbacks & UserPolicyStore
├── vpn/                     # VpnService lifecycle (isolated test TUN, NO default route)
├── transport/               # Per-Network UDP echo sockets, GatewayConfigStore & PathProbeManager
├── gateway/                 # Rust Stage 4a echo probe server + hardened systemd & firewall docs
├── .github/workflows/       # GitHub Actions CI/CD (APK + Linux gateway binary + tests)
├── gradle/                  # Version catalog (libs.versions.toml) & Gradle 8.9 wrapper
├── docs/                    # Requirements, architecture, Stage 3a security design, DoD, plan
├── prompts/                 # Focused per-stage task specifications (00–06)
└── AGENTS.md                # Non-negotiable engineering & safety guardrails
```

---

## Security Principles & Non-Goals

**Principles**
- Fail closed; authenticate peers and encrypt all user payloads using reviewed protocols before forwarding traffic.
- Cellular data usage is explicit, visible, and **OFF by default**.
- No default VPN route (`0.0.0.0/0` / `::/0`) before bidirectional forwarding and DNS/IPv6 leak tests pass.
- No generic public DNS servers allowed as UDP echo endpoints.
- No secrets, private keys, VPS IPs, tokens, or personal data in source control or logs.

**Non-Goals**
- No root requirement on Android.
- No claim that two links always add their advertised speeds.
- No commercial accounts or subscription system for the personal MVP.
- No home-grown cryptography.

---

## Documentation Index

- [AGENTS.md](AGENTS.md) — non-negotiable engineering and safety rules
- [docs/requirements.md](docs/requirements.md) — functional, non-functional, security requirements & acceptance criteria
- [docs/architecture.md](docs/architecture.md) — module boundaries and data path
- [docs/secure-tunnel-design.md](docs/secure-tunnel-design.md) — Stage 3a security review (WireGuard vs. Noise/AEAD multipath)
- [docs/implementation-plan.md](docs/implementation-plan.md) — staged roadmap & verified status
- [docs/definition-of-done.md](docs/definition-of-done.md) — strict release gates for VPN and bonding
- [gateway/deploy/README.md](gateway/deploy/README.md) — Linux VPS echo gateway deployment checklist
- [docs/build-without-android-studio.md](docs/build-without-android-studio.md) — CLI toolchain setup (Linux & Windows)
