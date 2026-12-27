# Antigravity prompt 00 — bootstrap

Act as the lead Android/Kotlin/Rust network engineer for BondLink. Read `AGENTS.md`, `README.md`, and all docs under `docs/`.

Inspect the existing repository. Do not overwrite working code. Report:
1. Current project structure and build status.
2. Missing files or configuration for a reproducible command-line Android build.
3. Compatibility issues between Android Gradle Plugin, Gradle, Kotlin, JDK and SDK.
4. A small ordered plan to make the project build with command-line tools and install using ADB.

Do not implement the VPN tunnel or add default routes in this task. Make only necessary build-system changes, then run the CLI build and report exact results.
