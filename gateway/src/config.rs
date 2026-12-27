//! Environment/CLI configuration with safe defaults and zero hardcoded VPS IPs or secrets.

use std::env;
use std::net::SocketAddr;

pub struct Config {
    pub bind_addr: SocketAddr,
    pub max_pps_per_ip: u32,
    pub max_tracked_ips: usize,
}

impl Config {
    pub fn from_env() -> Result<Self, String> {
        let bind_str =
            env::var("BONDLINK_BIND").unwrap_or_else(|_| "0.0.0.0:51880".to_string());
        let bind_addr: SocketAddr = bind_str
            .parse()
            .map_err(|_| format!("Invalid BONDLINK_BIND socket address: {bind_str}"))?;

        let max_pps_per_ip = parse_env_u32("BONDLINK_MAX_PPS_PER_IP", 10)?;
        let max_tracked_ips = parse_env_u32("BONDLINK_MAX_TRACKED_IPS", 4096)? as usize;

        Ok(Self {
            bind_addr,
            max_pps_per_ip,
            max_tracked_ips,
        })
    }
}

fn parse_env_u32(key: &str, default: u32) -> Result<u32, String> {
    match env::var(key) {
        Ok(val) => val
            .parse::<u32>()
            .ok()
            .filter(|&v| v > 0)
            .ok_or_else(|| format!("{key} must be a positive integer, got '{val}'")),
        Err(_) => Ok(default),
    }
}
