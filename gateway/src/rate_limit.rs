//! Bounded per-IP fixed-window rate limiter to prevent echo amplification and memory exhaustion.

use std::collections::HashMap;
use std::net::IpAddr;
use std::time::{Duration, Instant};

pub struct RateLimiter {
    max_per_window: u32,
    window: Duration,
    max_tracked_ips: usize,
    buckets: HashMap<IpAddr, (Instant, u32)>,
}

impl RateLimiter {
    pub fn new(max_per_second: u32, max_tracked_ips: usize) -> Self {
        Self {
            max_per_window: max_per_second.max(1),
            window: Duration::from_secs(1),
            max_tracked_ips: max_tracked_ips.max(1),
            buckets: HashMap::new(),
        }
    }

    pub fn allow(&mut self, ip: IpAddr, now: Instant) -> bool {
        if self.buckets.len() >= self.max_tracked_ips && !self.buckets.contains_key(&ip) {
            // Evict expired entries first; if still full, fail closed (drop).
            let window = self.window;
            self.buckets
                .retain(|_, (started, _)| now.saturating_duration_since(*started) < window);
            if self.buckets.len() >= self.max_tracked_ips {
                return false;
            }
        }

        let entry = self.buckets.entry(ip).or_insert((now, 0));
        if now.saturating_duration_since(entry.0) >= self.window {
            *entry = (now, 1);
            return true;
        }
        if entry.1 >= self.max_per_window {
            return false;
        }
        entry.1 += 1;
        true
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::net::Ipv4Addr;

    #[test]
    fn enforces_rate_and_resets_after_window() {
        let mut limiter = RateLimiter::new(2, 16);
        let ip = IpAddr::V4(Ipv4Addr::new(192, 0, 2, 1));
        let t0 = Instant::now();

        assert!(limiter.allow(ip, t0));
        assert!(limiter.allow(ip, t0));
        assert!(!limiter.allow(ip, t0));

        let t1 = t0 + Duration::from_secs(2);
        assert!(limiter.allow(ip, t1));
    }

    #[test]
    fn bounds_tracked_ip_table_and_fails_closed() {
        let mut limiter = RateLimiter::new(5, 2);
        let t0 = Instant::now();
        assert!(limiter.allow(IpAddr::V4(Ipv4Addr::new(192, 0, 2, 1)), t0));
        assert!(limiter.allow(IpAddr::V4(Ipv4Addr::new(192, 0, 2, 2)), t0));
        assert!(!limiter.allow(IpAddr::V4(Ipv4Addr::new(192, 0, 2, 3)), t0));
    }
}
