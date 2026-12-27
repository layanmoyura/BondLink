# Antigravity prompt 06 — multipath bonding

Implement multipath only after a single-path encrypted tunnel passes end-to-end and leak tests.

Requirements:
- Independent sockets bound to independent Android Network objects.
- Authenticated path identifiers.
- Packet sequence numbers and bounded reorder buffers in both directions.
- ACK/loss reporting, pacing, congestion control and path health.
- Adaptive scheduling using measured RTT, loss and capacity.
- Graceful path add/remove and session migration.
- No unbounded buffering or unbounded retransmissions.
- Test with two independent uplinks; compare single-path, failover and hybrid results.
- Clearly distinguish traffic duplication, failover, load balancing and true bonding.
Do not report throughput gains unless measured and reproducible.
