# Antigravity prompt 02 — VPN lifecycle

Implement only the Android VpnService lifecycle:
- VPN consent via VpnService.prepare().
- Foreground service and persistent notification.
- Start, stop, revoke, and process-restart behavior.
- Establish a test TUN interface without a default route.
- No traffic should be claimed as tunnelled.
- Avoid blackholing normal device connectivity.
- Handle Android foreground-service requirements for the selected target SDK.
Add lifecycle tests where practical, build with Gradle CLI, and document manual device tests.
