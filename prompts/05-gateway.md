# Antigravity prompt 05 — Linux gateway

Implement the gateway only after the secure protocol design has been reviewed.

Requirements:
- Rust async UDP listener.
- Authenticated sessions and encrypted payloads using the approved protocol.
- Strict packet length validation, replay protection, bounded queues and rate limits.
- Server TUN interface integration.
- Scoped IPv4/IPv6 forwarding and NAT rules documented separately from application code.
- systemd service with least privilege and hardened settings.
- Never log packet payloads, keys, tokens or user traffic.
- Add parser tests and fuzzing targets.
- Provide a safe local test harness before public VPS deployment.
Do not create broad firewall/NAT rules. Document rollback and firewall commands.
