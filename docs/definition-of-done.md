# Definition of Done

A feature is complete only when:
- [ ] Requirements and acceptance criteria are explicit.
- [ ] Implementation is present in the repository.
- [ ] Code builds with the documented command-line toolchain.
- [ ] Relevant automated tests pass.
- [ ] Manual Android device test is documented where required.
- [ ] Failure and reconnect behavior is handled.
- [ ] Security and privacy implications are reviewed.
- [ ] Documentation reflects actual behavior.
- [ ] No unsupported claims appear in README or UI.
- [ ] Git diff contains only intended changes.

## VPN release gate
Do not label a build as a working VPN until:
- [ ] Bidirectional packet forwarding works.
- [ ] Peer authentication and encryption are active.
- [ ] Replay protection is tested.
- [ ] DNS behavior is verified.
- [ ] IPv4 and IPv6 leak tests pass.
- [ ] MTU and fragmentation tests pass.
- [ ] Wi-Fi/cellular path changes recover safely.
- [ ] Server firewall and abuse controls are enabled.

## Bonding release gate
Do not label a build as channel bonding until:
- [ ] Two distinct paths carry data concurrently.
- [ ] Gateway reorders and forwards packets correctly.
- [ ] Downlink also supports multipath.
- [ ] Congestion and packet loss are handled.
- [ ] Tests use independent uplinks and publish baseline comparisons.
