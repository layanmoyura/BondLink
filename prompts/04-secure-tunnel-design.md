# Antigravity prompt 04 — secure tunnel design review

Do not write production packet-forwarding code yet.

Research the existing project dependencies and propose a reviewed secure tunnel design for Android client and Linux Rust gateway. Compare using WireGuard directly versus a custom multipath UDP data plane with a reviewed AEAD library. Address:
- peer authentication and provisioning;
- key rotation and revocation;
- nonce uniqueness and replay protection;
- path IDs and session IDs;
- packet ordering and bounded reassembly;
- MTU and fragmentation;
- congestion control, pacing and loss;
- DNS, IPv4 and IPv6 routing;
- Android JNI/NDK integration and licensing.
Do not invent APIs or claim unverified library support. Cite official project documentation in the design notes. Recommend the lowest-risk architecture for a personal prototype.
