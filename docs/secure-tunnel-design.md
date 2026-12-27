# BondLink Secure Tunnel Design Review (Stage 3a)

> **Status:** Design review only — no production encrypted packet forwarding or default VPN routing is enabled yet. Addresses [prompts/04-secure-tunnel-design.md](file:///home/layanm/Documents/BondLink/prompts/04-secure-tunnel-design.md) and `AGENTS.md` Rule 5 (no custom cryptography).

## 1. Architecture Comparison

| Criterion | Option A: WireGuard (single-path, standard) | Option B: Custom Multipath UDP + Reviewed AEAD/Noise |
|---|---|---|
| **Protocol maturity** | Audited, formally analyzed (`Noise_IKpsk2_25519_ChaChaPoly_BLAKE2s`), Linux kernel native | Custom wire framing & multipath state machine; only cryptographic primitives are reviewed |
| **Failover / roaming** | Built-in cryptographic roaming (latest authenticated endpoint wins) | Full control over active/standby probing, hysteresis, and graceful migration |
| **True concurrent bonding** | **No** (single active endpoint per peer; cannot stripe one peer's flow over Wi-Fi + cellular simultaneously) | **Yes** (session ID + authenticated path ID + sequence/reorder buffer in both directions) |
| **Engineering & security risk** | Lowest for personal prototype | Medium–High (reorder DoS, nonce collision across paths, congestion collapse, amplification) |
| **Android integration** | `wireguard-android` / BoringTun or kernel/userspace backend | Rust crate via JNI/NDK (`uniffi` or direct C-ABI JNI) |
| **Licensing** | WireGuard spec is public; `wireguard-android` is Apache-2.0; BoringTun is BSD-3-Clause | `snow` (Apache-2.0/MIT), `chacha20poly1305` (Apache-2.0/MIT), `tokio` (MIT) |

### Recommendation for Personal Prototype
1. **Single-path VPN milestone (Stage 3b):** Prefer **WireGuard** first (or reuse WireGuard's exact `Noise_IKpsk2` design via a vetted library — never home-grown handshakes) to validate Android TUN capture, gateway NAT/forwarding, DNS, IPv6, and leak testing with minimal risk.
2. **Multipath bonding milestone (Stage 5):** Build the multipath outer transport **on top of reviewed `Noise` (`snow`) + `ChaCha20-Poly1305` (`chacha20poly1305`)** with strict nonces keyed by `(session_direction, path_id, packet_counter)` — or evaluate **IETF Multipath QUIC** as an alternative once Android/Rust ecosystem maturity is confirmed.
3. **Current build (Stage 4a):** Ships only an **unencrypted, bounded control-plane echo probe** (`BondLinkEchoPacket`) for RTT/loss measurement and failover state testing against a self-hosted BondLink endpoint. **User IP payloads are never sent over it.**

---

## 2. Security & Protocol Requirements

### Peer Authentication & Provisioning
- Static Curve25519 keypair per device and per gateway, provisioned **out-of-band** (QR code / config file import — never hardcoded or committed to Git).
- Mutual authentication via `Noise_IKpsk2` (initiator and responder both know each other's static public keys beforehand; optional 256-bit pre-shared key adds post-quantum resistance against "harvest now, decrypt later").
- Gateway drops unauthenticated packets **silently** (no error responses, preventing amplification and scanner enumeration).

### Key Rotation & Revocation
- Ephemeral session rekeying every **120 seconds** or **2^60 messages** (whichever comes first; aligned with WireGuard's operational safety bounds).
- Static peer revocation on the gateway by removing the peer's public key from the allowlist and terminating its active session state immediately.
- On Android, static private keys must be stored encrypted with **Android Keystore** (`EncryptedSharedPreferences` / Keystore-wrapped AEAD key) and excluded from cloud backups (`android:allowBackup="false"`, already set in `AndroidManifest.xml`).

### Nonce Uniqueness & Replay Protection
- **Critical multipath rule:** Never reuse a 96-bit ChaCha20-Poly1305 nonce under the same session key across two paths.
  - Partition the 96-bit nonce cleanly: `32-bit path_id` (authenticated per path direction) or `direction bit` + `64-bit strictly monotonic counter` per `(key, path_id)` — or derive **distinct subkeys per `(session, direction, path_id)`** via HKDF so each path owns an independent monotonic counter starting at 0.
  - Reject packets if a counter would wrap (force rekey well before `2^64`).
- **Sliding-window replay filter:** Maintain a bounded bitmap window (e.g., RFC 6479-style 2048-packet window) **per `(session, path_id)`** on the receiver. Reject duplicates and packets older than `highest_seen - window_size`.

### Path IDs & Session IDs
- `session_id` (64-bit random opaque identifier generated during authenticated handshake) binds Wi-Fi and cellular sockets to the same logical peer session on the gateway.
- `path_id` (8-bit or 16-bit integer assigned by client inside the authenticated envelope) identifies the sending uplink; gateway validates `path_id` membership under the authenticated session and only migrates the return address for that `path_id` after AEAD verification passes.

### Packet Ordering & Bounded Reassembly
- Inner tunnel sequence number (`seq: u64`, monotonic per session) supports packet reordering across paths with different RTTs.
- **Bounded reorder buffer** (fixed max slot count, e.g., 256 packets, and max hold timeout, e.g., 150 ms — never unbounded!). If a gap exceeds max window or hold timeout, release in-order packets up to the next available packet and let inner TCP/QUIC recover loss instead of inducing head-of-line bufferbloat.
- Latency-sensitive flows (DNS, small ACKs, interactive UDP) should prefer the lowest-RTT healthy path; bulk flows can distribute across healthy paths.

### MTU & Fragmentation
- Account for outer headers before configuring Android `VpnService.Builder.setMtu(...)`:
  - IPv4 outer header: 20 B (IPv6: 40 B)
  - UDP header: 8 B
  - BondLink encrypted multipath header + AEAD tag: ~36–48 B
  - Worst-case overhead over IPv6: `40 + 8 + 48 = 96 B` → **Recommended safe tunnel MTU: `1280` bytes** (IPv6 minimum link MTU, avoids outer IP fragmentation on carrier networks) or `1360`–`1400` after Path MTU probing.
- Current Stage 2 **test TUN** (no default route) uses `1400` bytes solely for lifecycle verification.

### Congestion Control, Pacing & Loss
- Never blindly stripe 50/50 across Wi-Fi and cellular; a slower/lossier path stalls the reorder buffer and wastes metered cellular quota.
- Start with RTT/loss-aware weighted scheduling (only after Stage 3b passes), backed by:
  - Per-path EWMA RTT, jitter, and loss rate (already modeled in `:core` `PathHealthTracker`).
  - Per-path ACK/loss feedback and bounded send queues (backpressure to TUN read loop).
  - Explicit cellular quota/weight cap respecting user policy.
- Distinguish clearly in UI between **failover** (1 active path), **duplication** (redundancy, higher data use), and **bonding** (concurrent distinct packets across ≥2 paths).

### DNS, IPv4 & IPv6 Routing (Before Enabling Default Route)
- **Strict gate (`AGENTS.md` Rule 4):** Never install `0.0.0.0/0` or `::/0` until:
  1. Gateway NAT/forwarding works bidirectionally for both IPv4 and IPv6 (or IPv6 is explicitly blocked/blackholed inside the tunnel to prevent silent bypass leaks).
  2. `VpnService.Builder.addDnsServer(...)` points to a resolver reachable *through* the tunnel (no fallback to ISP DNS).
  3. All VPN transport sockets call `VpnService.protect(socket)` AND `network.bindSocket(socket)` so tunnel traffic never loops back into the TUN interface.
  4. Automated leak tests verify zero DNS, IPv4, or IPv6 leaks on a physical device.

### Android JNI / NDK Integration & Licensing
- Target ABIs for Rust Android builds: `arm64-v8a` (`aarch64-linux-android`), `armeabi-v7a` (`armv7-linux-androideabi`), and `x86_64` (`x86_64-linux-android` for emulator).
- Prefer permissive licenses compatible with personal or open-source distribution (MIT / Apache-2.0 / BSD-3-Clause).
- Keep the JNI surface minimal (pass byte arrays / direct `ByteBuffer` / file descriptor integers; zero crypto logic in Kotlin).

---

## 3. Official References
- WireGuard Protocol & Technical Whitepaper (*WireGuard: Next Generation Kernel Network Tunnel*, NDSS 2017): https://www.wireguard.com/protocol/
- Noise Protocol Framework Specification: https://noiseprotocol.org/noise.html
- Rust `snow` crate (Noise implementation): https://docs.rs/snow
- Rust `chacha20poly1305` crate (RustCrypto AEAD): https://docs.rs/chacha20poly1305
- Android `VpnService` developer guide: https://developer.android.com/develop/connectivity/vpn
- Android `ConnectivityManager` / `Network.bindSocket`: https://developer.android.com/reference/android/net/Network#bindSocket(java.net.DatagramSocket)
