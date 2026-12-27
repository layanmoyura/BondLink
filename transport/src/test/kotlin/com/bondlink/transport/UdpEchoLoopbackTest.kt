package com.bondlink.transport

import com.bondlink.core.EchoDecodeResult
import com.bondlink.core.EchoPacket
import com.bondlink.core.EchoPacketCodec
import com.bondlink.core.EchoPacketType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.concurrent.thread

class UdpEchoLoopbackTest {

    @Test
    fun loopbackEchoRoundTripMeasuresRttAndValidatesPong() {
        val loopback = InetAddress.getLoopbackAddress()
        val server = DatagramSocket(0, loopback)
        val serverThread = thread(start = true) {
            try {
                val buf = ByteArray(EchoPacketCodec.MAX_PACKET_SIZE + 1)
                val req = DatagramPacket(buf, buf.size)
                server.receive(req)
                val decoded = EchoPacketCodec.decode(req.data, req.length) as EchoDecodeResult.Ok
                val pong = EchoPacket(
                    type = EchoPacketType.PONG,
                    probeId = decoded.packet.probeId,
                    sentMonotonicNanos = decoded.packet.sentMonotonicNanos,
                )
                val bytes = EchoPacketCodec.encode(pong)
                server.send(DatagramPacket(bytes, bytes.size, req.address, req.port))
            } finally {
                server.close()
            }
        }

        DatagramSocket(0, loopback).use { client ->
            val result = UdpEchoExchange.sendAndAwaitPong(
                socket = client,
                destination = loopback,
                port = server.localPort,
                probeId = 77L,
                timeoutMs = 1_500,
            )
            assertTrue(result is EchoProbeResult.Success)
            val ok = result as EchoProbeResult.Success
            assertEquals(EchoPacketCodec.HEADER_SIZE, ok.bytesSent)
            assertEquals(EchoPacketCodec.HEADER_SIZE, ok.bytesReceived)
            assertTrue(ok.rttMs >= 0.0)
        }
        serverThread.join(2_000)
    }

    @Test
    fun timeoutReturnsFailureWithoutThrowing() {
        val loopback = InetAddress.getLoopbackAddress()
        DatagramSocket(0, loopback).use { silentServer ->
            DatagramSocket(0, loopback).use { client ->
                val result = UdpEchoExchange.sendAndAwaitPong(
                    socket = client,
                    destination = loopback,
                    port = silentServer.localPort,
                    probeId = 99L,
                    timeoutMs = 150,
                )
                assertTrue(result is EchoProbeResult.Failure)
                assertTrue((result as EchoProbeResult.Failure).reason.contains("Timed out"))
            }
        }
    }
}
