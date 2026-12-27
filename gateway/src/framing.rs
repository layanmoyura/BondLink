//! Wire-compatible parser/encoder for BondLinkEchoPacket (Kotlin :core EchoPacketCodec).
//!
//! Format (big-endian, fixed 24-byte header + 0..=64-byte optional zero padding):
//! - bytes 0..4  : ASCII magic "BNDL"
//! - byte  4     : version (1)
//! - byte  5     : type (1 = PING, 2 = PONG)
//! - bytes 6..8  : reserved (0x00, 0x00)
//! - bytes 8..16 : probe_id (u64)
//! - bytes 16..24: sent_monotonic_nanos (u64)

pub const HEADER_SIZE: usize = 24;
pub const MAX_PAYLOAD_SIZE: usize = 64;
pub const MAX_PACKET_SIZE: usize = HEADER_SIZE + MAX_PAYLOAD_SIZE;
pub const PROTOCOL_VERSION: u8 = 1;
pub const MAGIC: [u8; 4] = *b"BNDL";

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[repr(u8)]
pub enum PacketType {
    Ping = 1,
    Pong = 2,
}

impl PacketType {
    pub fn from_wire(value: u8) -> Option<Self> {
        match value {
            1 => Some(Self::Ping),
            2 => Some(Self::Pong),
            _ => None,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct EchoPacket {
    pub packet_type: PacketType,
    pub probe_id: u64,
    pub sent_monotonic_nanos: u64,
    pub payload_len: usize,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum DecodeError {
    TooShort,
    TooLarge,
    BadMagic,
    UnsupportedVersion,
    UnknownType,
    NonZeroReserved,
}

pub fn decode(buf: &[u8]) -> Result<EchoPacket, DecodeError> {
    if buf.len() < HEADER_SIZE {
        return Err(DecodeError::TooShort);
    }
    if buf.len() > MAX_PACKET_SIZE {
        return Err(DecodeError::TooLarge);
    }
    if buf[0..4] != MAGIC {
        return Err(DecodeError::BadMagic);
    }
    if buf[4] != PROTOCOL_VERSION {
        return Err(DecodeError::UnsupportedVersion);
    }
    let packet_type = PacketType::from_wire(buf[5]).ok_or(DecodeError::UnknownType)?;
    if buf[6] != 0 || buf[7] != 0 {
        return Err(DecodeError::NonZeroReserved);
    }
    let probe_id = u64::from_be_bytes([
        buf[8], buf[9], buf[10], buf[11], buf[12], buf[13], buf[14], buf[15],
    ]);
    let sent_monotonic_nanos = u64::from_be_bytes([
        buf[16], buf[17], buf[18], buf[19], buf[20], buf[21], buf[22], buf[23],
    ]);

    Ok(EchoPacket {
        packet_type,
        probe_id,
        sent_monotonic_nanos,
        payload_len: buf.len() - HEADER_SIZE,
    })
}

/// Encodes a PONG reply mirroring the header and payload length (zero-filled).
/// Always writes strictly bounded bytes into `out` and returns the written length.
pub fn encode_pong(ping: &EchoPacket, out: &mut [u8; MAX_PACKET_SIZE]) -> usize {
    let total = HEADER_SIZE + ping.payload_len.min(MAX_PAYLOAD_SIZE);
    out[0..4].copy_from_slice(&MAGIC);
    out[4] = PROTOCOL_VERSION;
    out[5] = PacketType::Pong as u8;
    out[6] = 0;
    out[7] = 0;
    out[8..16].copy_from_slice(&ping.probe_id.to_be_bytes());
    out[16..24].copy_from_slice(&ping.sent_monotonic_nanos.to_be_bytes());
    for byte in &mut out[HEADER_SIZE..total] {
        *byte = 0;
    }
    total
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn round_trip_ping_to_pong() {
        let mut raw = [0u8; HEADER_SIZE + 12];
        raw[0..4].copy_from_slice(b"BNDL");
        raw[4] = 1;
        raw[5] = 1;
        raw[8..16].copy_from_slice(&42u64.to_be_bytes());
        raw[16..24].copy_from_slice(&987654321u64.to_be_bytes());

        let ping = decode(&raw).expect("valid ping");
        assert_eq!(ping.packet_type, PacketType::Ping);
        assert_eq!(ping.probe_id, 42);
        assert_eq!(ping.sent_monotonic_nanos, 987654321);
        assert_eq!(ping.payload_len, 12);

        let mut out = [0u8; MAX_PACKET_SIZE];
        let len = encode_pong(&ping, &mut out);
        assert_eq!(len, HEADER_SIZE + 12);

        let pong = decode(&out[..len]).expect("valid pong");
        assert_eq!(pong.packet_type, PacketType::Pong);
        assert_eq!(pong.probe_id, 42);
        assert_eq!(pong.sent_monotonic_nanos, 987654321);
        assert_eq!(pong.payload_len, 12);
    }

    #[test]
    fn rejects_invalid_packets() {
        assert_eq!(decode(&[0u8; 4]), Err(DecodeError::TooShort));
        assert_eq!(decode(&[0u8; MAX_PACKET_SIZE + 1]), Err(DecodeError::TooLarge));

        let mut base = [0u8; HEADER_SIZE];
        base[0..4].copy_from_slice(b"BNDL");
        base[4] = 1;
        base[5] = 1;

        let mut bad_magic = base;
        bad_magic[0] = b'X';
        assert_eq!(decode(&bad_magic), Err(DecodeError::BadMagic));

        let mut bad_ver = base;
        bad_ver[4] = 2;
        assert_eq!(decode(&bad_ver), Err(DecodeError::UnsupportedVersion));

        let mut bad_type = base;
        bad_type[5] = 9;
        assert_eq!(decode(&bad_type), Err(DecodeError::UnknownType));

        let mut bad_reserved = base;
        bad_reserved[7] = 1;
        assert_eq!(decode(&bad_reserved), Err(DecodeError::NonZeroReserved));
    }
}
