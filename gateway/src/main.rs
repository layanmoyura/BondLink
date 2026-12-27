mod config;
mod framing;
mod rate_limit;

use std::net::UdpSocket;
use std::time::{Duration, Instant};

use config::Config;
use framing::{decode, encode_pong, PacketType, MAX_PACKET_SIZE};
use rate_limit::RateLimiter;

fn main() {
    let cfg = match Config::from_env() {
        Ok(c) => c,
        Err(err) => {
            eprintln!("bondlink-gateway config error: {err}");
            std::process::exit(2);
        }
    };

    let socket = match UdpSocket::bind(cfg.bind_addr) {
        Ok(s) => s,
        Err(err) => {
            eprintln!("bondlink-gateway bind failed on {}: {err}", cfg.bind_addr);
            std::process::exit(1);
        }
    };
    let _ = socket.set_read_timeout(Some(Duration::from_secs(1)));

    println!("bondlink-gateway listening on {} (UDP)", cfg.bind_addr);
    println!("mode: Stage 4a echo/health probe responder ONLY (no TUN forwarding, no encryption)");
    println!(
        "limits: {} pkt/s per IP, max {} tracked IPs",
        cfg.max_pps_per_ip, cfg.max_tracked_ips
    );

    let mut limiter = RateLimiter::new(cfg.max_pps_per_ip, cfg.max_tracked_ips);
    let mut recv_buf = [0u8; MAX_PACKET_SIZE + 1];
    let mut send_buf = [0u8; MAX_PACKET_SIZE];

    // Intentionally never logs client IPs, packet payloads, or traffic contents.
    loop {
        let (n, src) = match socket.recv_from(&mut recv_buf) {
            Ok(pair) => pair,
            Err(err)
                if err.kind() == std::io::ErrorKind::WouldBlock
                    || err.kind() == std::io::ErrorKind::TimedOut =>
            {
                continue;
            }
            Err(_) => continue,
        };

        if !limiter.allow(src.ip(), Instant::now()) {
            continue;
        }

        let packet = match decode(&recv_buf[..n]) {
            Ok(p) => p,
            Err(_) => continue, // Fail closed silently on malformed packets.
        };

        if packet.packet_type != PacketType::Ping {
            continue; // Never echo PONGs (prevents reflection loops).
        }

        let out_len = encode_pong(&packet, &mut send_buf);
        let _ = socket.send_to(&send_buf[..out_len], src);
    }
}
