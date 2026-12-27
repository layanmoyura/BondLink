# BondLink Gateway Deployment Checklist (Cloud VPS)

> **Current scope:** `bondlink-gateway` is a **Stage 4a UDP echo/health probe responder ONLY**. It measures RTT, packet loss, and path failover with zero third-party Rust dependencies. It does **NOT** create a TUN device, encrypt payloads, or forward/NAT Internet traffic.

## Prerequisites
- A Linux VPS (e.g., Ubuntu 22.04/24.04/26.04 LTS) with a public IP or DNS name.
- Rust stable toolchain (or build on GitHub Actions / another Linux x86_64 host with `cc` linker).

## 1. Build & Test
```bash
cd gateway
cargo test
cargo build --release
```

## 2. Install Binary & Config
```bash
sudo install -m 0755 target/release/bondlink-gateway /usr/local/bin/bondlink-gateway
sudo mkdir -p /etc/bondlink
sudo cp deploy/gateway.env.example /etc/bondlink/gateway.env
sudo chmod 0640 /etc/bondlink/gateway.env
```

## 3. Install Hardened `systemd` Service
```bash
sudo cp deploy/bondlink-gateway.service /etc/systemd/system/bondlink-gateway.service
sudo systemctl daemon-reload
sudo systemctl enable --now bondlink-gateway
sudo systemctl status bondlink-gateway
```

## 4. Open Scoped Firewall Rule
Follow [firewall-rules.md](firewall-rules.md) to allow **UDP `51880`** only (no NAT/forwarding yet).

## 5. Configure BondLink Android App
1. Open **BondLink → Cloud**.
2. Enter your VPS hostname or IP and UDP port (`51880`).
3. Toggle **Enable Echo Probing** ON.
4. Go to **Paths** to inspect live RTT, loss, and failover state.

## 6. Rollback / Remove
```bash
sudo systemctl disable --now bondlink-gateway
sudo rm -f /etc/systemd/system/bondlink-gateway.service /usr/local/bin/bondlink-gateway
sudo systemctl daemon-reload
```
Then remove the firewall rule per [firewall-rules.md](firewall-rules.md).

## Before Enabling Full VPN Forwarding (Stage 3b Gate)
Do **not** install default routes (`0.0.0.0/0` / `::/0`) or NAT until:
- [ ] Stage 3a cryptographic protocol design ([secure-tunnel-design.md](../../docs/secure-tunnel-design.md)) is implemented with reviewed Noise/AEAD or WireGuard.
- [ ] Out-of-band peer key provisioning & revocation are working.
- [ ] Replay protection, MTU (`1280`–`1400`), and bidirectional TUN forwarding are tested.
- [ ] DNS, IPv4, and IPv6 leak tests pass on a physical Android phone.
