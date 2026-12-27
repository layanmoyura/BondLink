# BondLink requirements

## Product goal
A personal Android app that improves connection reliability by managing Wi-Fi and cellular paths. It offers smart failover first and experimental true bonding after a compatible gateway is implemented.

## Modes
- **Wi-Fi only:** tunnel traffic over Wi-Fi.
- **Cellular only:** tunnel traffic over mobile data, only after explicit user selection.
- **Smart failover:** use a preferred path and switch when unhealthy.
- **Hybrid bonding:** distribute sequenced encrypted tunnel packets over multiple independent paths to one gateway.

## Functional requirements
| ID | Requirement | Priority |
|---|---|---|
| FR-01 | Explain purpose, data use, and limitations before first connection | Must |
| FR-02 | Obtain VPN consent through `VpnService.prepare()` | Must |
| FR-03 | Run ongoing VPN work in a foreground service with notification | Must |
| FR-04 | Discover Wi-Fi and cellular `Network` objects | Must |
| FR-05 | Display validated internet capability and path health | Must |
| FR-06 | Let user disable cellular use | Must |
| FR-07 | Bind one UDP socket to each selected Android `Network` | Must |
| FR-08 | Implement failover between healthy paths | Must |
| FR-09 | Show connection mode, path status, RTT, loss, and data use | Should |
| FR-10 | Read IP packets from Android TUN and encapsulate them | Must for VPN |
| FR-11 | Authenticate and encrypt tunnel packets | Must for real traffic |
| FR-12 | Reorder and forward packets through gateway TUN | Must for bonding |
| FR-13 | Support reverse traffic through multipath scheduler | Must for bonding |
| FR-14 | Prevent DNS, IPv4, and IPv6 leaks | Must before default route |
| FR-15 | Recover safely from network changes and process death | Must |

## Non-functional requirements
- Android 8.0+ baseline; confirm exact supported versions during implementation.
- No root required.
- No Android Studio dependency.
- Build and install using command-line Android SDK, Gradle, and ADB.
- Battery-aware probing with adaptive intervals.
- Bounded queues and memory use.
- Clear indication when only failover (not aggregation) is active.
- Never claim speed multiplication without controlled measurements.

## Security requirements
- Reviewed tunnel protocol or established secure transport.
- Authenticated session establishment.
- Key provisioning and rotation.
- Unique AEAD nonces and replay protection.
- Server firewall, rate limiting, abuse controls, and least privilege.
- No secrets in source control or logs.
- Leak testing before installing default routes.

## Acceptance criteria
1. Android app builds from command line.
2. VPN permission can be granted and revoked safely.
3. Network monitor identifies available Wi-Fi/cellular paths.
4. User can explicitly allow or disallow cellular usage.
5. Failover is demonstrated with a controlled network outage.
6. True bonding is only marked active when at least two paths are carrying traffic through the same session.
7. Internet traffic works in both directions through gateway.
8. DNS and IPv6 leak tests pass before full-device routing is enabled.
