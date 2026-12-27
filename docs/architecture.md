# BondLink architecture

## System diagram

```text
Android (Kotlin / Compose)
  ├─ Dashboard and user policy
  ├─ ConnectivityManager / NetworkCallback
  ├─ VPN consent + foreground VpnService
  ├─ Android TUN interface
  ├─ One network-bound UDP socket per path
  └─ Rust tunnel engine (JNI, later phase)
             │ Wi-Fi path ──────────────┐
             │ Cellular path ───────────┤
                                        ▼
Linux VPS gateway
  ├─ Authenticated session manager
  ├─ Encrypted multipath UDP transport
  ├─ Sequence/reorder and congestion control
  ├─ Server TUN device
  └─ Scoped forwarding and NAT
                                        ▼
                                     Internet
```

## Key design facts
Android does not provide a general-purpose API that automatically merges Wi-Fi and cellular into one faster connection. The app can discover networks and bind individual sockets to them. The remote gateway must coordinate the paths and reconstruct packet order.

## Android modules
- `app`: Compose UI, settings and navigation.
- `connectivity`: network discovery, path callbacks, probes and policy.
- `vpn`: VPN consent, service lifecycle, TUN creation and packet pump.
- `transport`: framing, session protocol and per-path sockets.
- `core`: shared models, state machine, metrics.
- `native`: Rust engine via JNI only when justified.

## Gateway modules
- `listener`: UDP endpoint and session admission.
- `crypto`: reviewed AEAD and key/session lifecycle.
- `scheduler`: path selection and congestion signals.
- `reorder`: bounded sequence/reassembly buffers.
- `tun`: server TUN read/write.
- `forwarding`: Linux routing/NAT configuration.
- `observability`: metrics without logging payloads or secrets.

## Data path
1. Android VPN TUN emits an IP packet.
2. Client tunnel engine wraps it in an authenticated encrypted envelope.
3. Scheduler chooses a healthy path; hybrid mode may distribute packets across paths.
4. Each socket is bound to its corresponding Android `Network`.
5. Gateway authenticates, decrypts, replay-checks, and reorders.
6. Gateway writes the original IP packet into server TUN.
7. Linux routes/NATs it to the Internet.
8. Return packets are read from server TUN, encrypted, scheduled over paths, reassembled on Android, and written to client TUN.

## Bonding algorithm evolution
- Prototype: weighted round-robin only for controlled tests.
- Next: RTT/loss-aware weighted scheduler with bounded reorder window.
- Production: congestion control, per-flow ordering strategy, path capacity estimation, retransmission/repair policy, pacing, and fairness.
- Latency-sensitive traffic should favor low RTT; bulk traffic can use multiple paths.

## Critical constraints
- Do not add default IPv4/IPv6 routes until bidirectional forwarding and DNS are correct.
- Set and test MTU; account for tunnel overhead and fragmentation.
- Network changes invalidate or degrade paths; reconnect and migrate sessions safely.
- Captive portals, carrier NAT, UDP restrictions, battery optimizations, and vendor Android changes can affect operation.
