# Antigravity prompt 01 — connectivity dashboard

Implement the BondLink Android connectivity dashboard.

Requirements:
- Kotlin + Jetpack Compose.
- Use ConnectivityManager and registerDefaultNetworkCallback / registerNetworkCallback appropriately.
- Show all relevant Wi-Fi and cellular Network objects, internet capability, validated capability, and current selection.
- Handle callback lifecycle and unregister safely.
- Add explicit user preference for allowing cellular data; default OFF.
- Do not use location or phone-state permissions unless you justify a specific API requirement.
- Add unit tests for path classification and policy selection.
- Do not claim that Android combines bandwidth.
Run the command-line Gradle build and report changed files and test output.
