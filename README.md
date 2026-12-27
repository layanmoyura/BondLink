<div align="center">

# BondLink

**Personal Android connectivity-resilience app for Wi-Fi + cellular failover and experimental multipath bonding via a self-hosted Linux Rust gateway.**

[![Android CI & APK](https://github.com/layanmoyura/BondLink/actions/workflows/android-ci.yml/badge.svg)](https://github.com/layanmoyura/BondLink/actions/workflows/android-ci.yml)
![Status](https://img.shields.io/badge/status-Stage%201%20Monitor%20Only-0F4C5C?style=flat-square)
![Android](https://img.shields.io/badge/Android-API%2026%E2%80%9335-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202024.10.01-4285F4?style=flat-square)
![Gradle](https://img.shields.io/badge/Gradle-8.9-02303A?style=flat-square&logo=gradle&logoColor=white)
![Gateway](https://img.shields.io/badge/Gateway-Rust%20(Planned)-DEA584?style=flat-square&logo=rust&logoColor=black)

</div>

> **Honest Status Notice — Not a Working VPN Yet**
>
> BondLink is currently at **Stage 1 (Connectivity Monitor Only)**. The Android Compose app builds from the command line, passes unit tests, and monitors Wi-Fi/cellular networks passively with cellular opt-in defaulting to **OFF** — **but no VPN service, packet encryption, traffic forwarding, failover sockets, or multipath bonding are implemented yet.**
>
> Do not expect Internet traffic protection or bandwidth aggregation until the encrypted bidirectional tunnel, gateway TUN forwarding/NAT, and DNS/IPv4/IPv6 leak tests are implemented and verified.

---

## Why BondLink?

Android does not provide a built-in API that merges Wi-Fi and cellular into a single faster pipe. To achieve resilience (and later true packet-level bonding), an app must bind **separate sockets to separate Android `Network` objects** and coordinate them with a **remote gateway** that authenticates, decrypts, reorders, and forwards traffic.

BondLink builds this step-by-step with strict engineering gates:

1. **Visibility first** — discover Wi-Fi and cellular paths accurately (`ConnectivityManager`), with cellular use **OFF by default**.
2. **Safe VPN lifecycle** — `VpnService.prepare()` consent and foreground service lifecycle with **no default route** until forwarding is complete.
3. **Reviewed security before forwarding** — no custom cryptography; design review precedes gateway and tunnel implementation.
4. **Smart failover before bonding** — move sessions cleanly during outages before attempting concurrent multipath scheduling.

---

## Target Architecture

```mermaid
flowchart TB
    subgraph Android["Android Client (Kotlin / Jetpack Compose / API 26–35)"]
        UI["Dashboard & User Policy\n(:app)"]
        CONN["ConnectivityManager & NetworkCallback\n(:connectivity)"]
        VPN["VpnService & TUN Interface\n(:vpn)"]
        TRANS["Per-Network UDP Sockets & Scheduler\n(:transport)"]
        CORE["Shared Models, Policy & State Machine\n(:core)"]
        NATIVE["Rust Tunnel Engine via JNI\n(:native — planned)"]
        UI --> CORE
        CONN --> CORE
        VPN --> TRANS
        TRANS --> NATIVE
    end

    WIFI["Wi-Fi Path\n(bound UDP socket)"]
    CELL["Cellular Path\n(opt-in, bound UDP socket)"]

    subgraph Gateway["Self-Hosted Linux Gateway (Rust — planned)"]
        LIST["UDP Listener & Session Manager"]
        CRYP["Reviewed AEAD & Key Lifecycle"]
        REORD["Sequence / Reorder & Congestion Control"]
        GTUN["Server TUN Device"]
        NAT["Scoped Forwarding & NAT"]
        LIST --> CRYP --> REORD --> GTUN --> NAT
    end

    INET(("Internet"))

    TRANS --> WIFI --> LIST
    TRANS --> CELL --> LIST
    NAT --> INET
```

---

## Roadmap & Current Status

Tracked in detail in [docs/implementation-plan.md](docs/implementation-plan.md) and gated by [docs/definition-of-done.md](docs/definition-of-done.md).

| Stage | Milestone | Status |
| :--- | :--- | :--- |
| **0** | **Project & CLI environment** — JDK 17, Android SDK 35, Gradle 8.9 wrapper, Compose scaffold, smoke test | **CLI verified** *(physical device install pending)* |
| **1** | **Connectivity dashboard** — `:core` & `:connectivity`, `NetworkCallback`, cellular opt-in (default OFF) | **CLI verified** *(physical device test & probe pending)* |
| **2** | **VPN lifecycle** — `VpnService.prepare()`, foreground service, test TUN (**no default route**) | Planned |
| **3a** | **Secure tunnel design review** — WireGuard vs. custom multipath UDP + reviewed AEAD | Planned |
| **3b** | **Single-path encrypted tunnel & Rust gateway** — TUN pump, NAT, DNS/IPv6 leak tests | Planned |
| **4** | **Smart failover** — per-`Network` sockets, echo probe, RTT/loss tracking, migration | Planned |
| **5** | **Multipath bonding** — seq/reorder buffers, congestion control, downlink aggregation, baselines | Planned |
| **6** | **Hardening** — parser fuzzing, replay/overload tests, leak tests, battery & OEM validation | Planned |

---

## Verified Tech Stack (Stage 0)

| Component | Version / Detail |
| :--- | :--- |
| Application ID | `com.bondlink` |
| Android SDK | `minSdk = 26` (Android 8.0), `compileSdk = 35`, `targetSdk = 35` |
| Build Toolchain | JDK `17` (Temurin), Gradle `8.9` wrapper, AGP `8.7.2` |
| Language & UI | Kotlin `2.0.21`, Jetpack Compose BOM `2024.10.01`, Material 3 |
| Testing | JUnit `4.13.2` (`:app:testDebugUnitTest`) |
| Tunnel / Gateway (planned) | Rust + Linux TUN + scoped routing/NAT (via JNI on Android) |

No Android Studio is required — everything builds, tests, and installs from the command line.

---

## Download APK from GitHub Actions (No Local Build)

Every push to `main`, pull request, and manual run via **Actions → Android CI & APK → Run workflow** builds and uploads a downloadable debug APK:

1. Open [Actions → Android CI & APK](https://github.com/layanmoyura/BondLink/actions/workflows/android-ci.yml).
2. Click the latest green run.
3. Under **Artifacts**, download **`bondlink-debug-apk`** and unzip `app-debug.apk`.
4. Verify the SHA-256 checksum shown in the run's Job Summary (optional) and install via ADB or directly on your phone.

Pushing a version tag (e.g., `git tag v0.1.0-alpha && git push origin v0.1.0-alpha`) automatically attaches the debug APK and its `.sha256` file to a GitHub Pre-release.

## Quick Start (Command Line)

Full Linux (Ubuntu) and Windows PowerShell setup guides are in [docs/build-without-android-studio.md](docs/build-without-android-studio.md).

### Prerequisites
- JDK 17 (`JAVA_HOME`)
- Android SDK Command-line Tools (`ANDROID_HOME` / `ANDROID_SDK_ROOT`)
- SDK packages: `platform-tools`, `platforms;android-35`, `build-tools;35.0.0`

### Build & Test (Linux / macOS)

```bash
export JAVA_HOME="$HOME/.local/jdks/jdk-17"
export ANDROID_HOME="$HOME/Android/Sdk"
export ANDROID_SDK_ROOT="$HOME/Android/Sdk"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

./gradlew :core:test :connectivity:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug
```

### Install on a Physical Device

```bash
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell monkey -p com.bondlink 1
```

> **Tip:** A physical Android phone with both Wi-Fi and mobile data is required to validate real cellular coexistence, carrier NAT behavior, and vendor power-management restrictions. Emulators cannot prove real multipath bonding.

---

## Repository Structure

```text
BondLink/
├── app/                     # Jetpack Compose Android app (Stage 1 dashboard)
├── core/                    # Pure Kotlin models, policy engine, state reducer & unit tests
├── connectivity/            # ConnectivityManager callbacks & UserPolicyStore
├── gradle/                  # Version catalog (libs.versions.toml) & Gradle wrapper
├── docs/
│   ├── requirements.md      # Functional, non-functional & security requirements
│   ├── architecture.md      # System design, module boundaries & data path
│   ├── implementation-plan.md # Staged milestones & completion status
│   ├── definition-of-done.md # VPN & bonding release gates
│   ├── build-without-android-studio.md # Linux & Windows CLI setup
│   └── antigravity-workflow.md # Agent-assisted workflow & checkpoints
├── prompts/                 # Focused per-stage task specifications (00–06)
├── AGENTS.md                # Engineering & safety guardrails
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

---

## Security Principles & Non-Goals

**Principles**
- Fail closed; authenticate peers and encrypt all user payloads using reviewed cryptography/protocols.
- Cellular data usage is explicit, visible, and **disabled by default**.
- No default VPN route (`0.0.0.0/0` / `::/0`) before bidirectional forwarding and DNS/IPv6 leak tests pass.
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
- [docs/architecture.md](docs/architecture.md) — module boundaries and multipath data path
- [docs/implementation-plan.md](docs/implementation-plan.md) — staged roadmap
- [docs/definition-of-done.md](docs/definition-of-done.md) — strict release gates for VPN and bonding
- [docs/build-without-android-studio.md](docs/build-without-android-studio.md) — CLI toolchain setup (Linux & Windows)
- [docs/antigravity-workflow.md](docs/antigravity-workflow.md) — incremental development workflow
