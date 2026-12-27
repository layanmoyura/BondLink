# Antigravity prompt 03 — path sockets and failover

Implement a separate UDP socket per selected Android Network. Bind each socket using Network.bindSocket before sending. Implement path health state, timeouts, reachability, RTT measurement against a controlled BondLink echo endpoint, and a failover policy.

Constraints:
- Cellular use is opt-in.
- Never assume a socket uses the intended path without verification.
- Do not use a generic public DNS server as a UDP echo endpoint.
- Handle Network loss and callback races.
- Close sockets when a path is removed.
- Add tests for path selection and failover state transitions.
This is path management, not full VPN forwarding or bandwidth bonding. Build and report exact results.
