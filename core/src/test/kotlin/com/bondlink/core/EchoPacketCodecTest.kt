package com.bondlink.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EchoPacketCodecTest {

    @Test
    fun roundTripPingAndPong() {
        val ping = EchoPacket(EchoPacketType.PING, probeId = 42L, sentMonotonicNanos = 123456789L, payloadLength = 16)
        val encoded = EchoPacketCodec.encode(ping)
        assertEquals(EchoPacketCodec.HEADER_SIZE + 16, encoded.size)

        val decoded = EchoPacketCodec.decode(encoded)
        assertTrue(decoded is EchoDecodeResult.Ok)
        assertEquals(ping, (decoded as EchoDecodeResult.Ok).packet)

        val pong = ping.copy(type = EchoPacketType.PONG, payloadLength = 0)
        val pongDecoded = EchoPacketCodec.decode(EchoPacketCodec.encode(pong))
        assertEquals(EchoDecodeResult.Ok(pong), pongDecoded)
    }

    @Test
    fun rejectsMalformedTruncatedOversizedAndBadVersionPackets() {
        val valid = EchoPacketCodec.encode(EchoPacket(EchoPacketType.PING, 1L, 2L))

        assertTrue(EchoPacketCodec.decode(ByteArray(4)) is EchoDecodeResult.Invalid)
        assertTrue(EchoPacketCodec.decode(ByteArray(EchoPacketCodec.MAX_PACKET_SIZE + 1)) is EchoDecodeResult.Invalid)
        assertTrue(EchoPacketCodec.decode(valid, length = -1) is EchoDecodeResult.Invalid)

        val badMagic = valid.copyOf().also { it[0] = 'X'.code.toByte() }
        assertTrue(EchoPacketCodec.decode(badMagic) is EchoDecodeResult.Invalid)

        val badVersion = valid.copyOf().also { it[4] = 99 }
        assertTrue(EchoPacketCodec.decode(badVersion) is EchoDecodeResult.Invalid)

        val badType = valid.copyOf().also { it[5] = 7 }
        assertTrue(EchoPacketCodec.decode(badType) is EchoDecodeResult.Invalid)

        val badReserved = valid.copyOf().also { it[6] = 1 }
        assertTrue(EchoPacketCodec.decode(badReserved) is EchoDecodeResult.Invalid)
    }
}
