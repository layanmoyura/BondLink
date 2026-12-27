package com.bondlink.core

import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class EchoPacketType(val wireValue: Byte) {
    PING(1),
    PONG(2),
    ;

    companion object {
        fun fromWire(value: Byte): EchoPacketType? = entries.firstOrNull { it.wireValue == value }
    }
}

/**
 * Control-plane echo probe packet used ONLY for RTT/loss measurement against
 * a controlled BondLink gateway endpoint. Never carries user IP payloads.
 *
 * Wire format (big-endian, fixed 24-byte header + 0..64-byte optional padding):
 * - bytes 0..3 : ASCII magic "BNDL" (0x42, 0x4E, 0x44, 0x4C)
 * - byte  4    : version (1)
 * - byte  5    : type (1 = PING, 2 = PONG)
 * - bytes 6..7 : reserved (0x00, 0x00)
 * - bytes 8..15: probeId (uint64/int64)
 * - bytes 16..23: sentMonotonicNanos (int64)
 */
data class EchoPacket(
    val type: EchoPacketType,
    val probeId: Long,
    val sentMonotonicNanos: Long,
    val payloadLength: Int = 0,
)

sealed interface EchoDecodeResult {
    data class Ok(val packet: EchoPacket) : EchoDecodeResult
    data class Invalid(val reason: String) : EchoDecodeResult
}

object EchoPacketCodec {
    const val HEADER_SIZE = 24
    const val MAX_PAYLOAD_SIZE = 64
    const val MAX_PACKET_SIZE = HEADER_SIZE + MAX_PAYLOAD_SIZE
    const val PROTOCOL_VERSION: Byte = 1

    private val MAGIC = byteArrayOf(0x42, 0x4E, 0x44, 0x4C) // "BNDL"

    fun encode(packet: EchoPacket): ByteArray {
        require(packet.payloadLength in 0..MAX_PAYLOAD_SIZE) {
            "payloadLength must be in 0..$MAX_PAYLOAD_SIZE"
        }
        val buffer = ByteBuffer.allocate(HEADER_SIZE + packet.payloadLength)
            .order(ByteOrder.BIG_ENDIAN)
        buffer.put(MAGIC)
        buffer.put(PROTOCOL_VERSION)
        buffer.put(packet.type.wireValue)
        buffer.putShort(0)
        buffer.putLong(packet.probeId)
        buffer.putLong(packet.sentMonotonicNanos)
        // Optional zero padding stays deterministic and leaks zero memory.
        return buffer.array()
    }

    fun decode(bytes: ByteArray, length: Int = bytes.size): EchoDecodeResult {
        if (length < 0 || length > bytes.size) {
            return EchoDecodeResult.Invalid("Invalid length argument: $length")
        }
        if (length < HEADER_SIZE) {
            return EchoDecodeResult.Invalid("Packet too short: $length < $HEADER_SIZE")
        }
        if (length > MAX_PACKET_SIZE) {
            return EchoDecodeResult.Invalid("Packet too large: $length > $MAX_PACKET_SIZE")
        }
        for (i in MAGIC.indices) {
            if (bytes[i] != MAGIC[i]) {
                return EchoDecodeResult.Invalid("Invalid magic bytes")
            }
        }
        val version = bytes[4]
        if (version != PROTOCOL_VERSION) {
            return EchoDecodeResult.Invalid("Unsupported protocol version: $version")
        }
        val type = EchoPacketType.fromWire(bytes[5])
            ?: return EchoDecodeResult.Invalid("Unknown packet type: ${bytes[5]}")
        if (bytes[6] != 0.toByte() || bytes[7] != 0.toByte()) {
            return EchoDecodeResult.Invalid("Non-zero reserved bytes")
        }

        val buffer = ByteBuffer.wrap(bytes, 8, 16).order(ByteOrder.BIG_ENDIAN)
        val probeId = buffer.long
        val sentNanos = buffer.long
        return EchoDecodeResult.Ok(
            EchoPacket(
                type = type,
                probeId = probeId,
                sentMonotonicNanos = sentNanos,
                payloadLength = length - HEADER_SIZE,
            ),
        )
    }
}
