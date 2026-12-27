package com.bondlink.transport

import android.net.Network
import com.bondlink.core.EchoDecodeResult
import com.bondlink.core.EchoPacket
import com.bondlink.core.EchoPacketCodec
import com.bondlink.core.EchoPacketType
import java.io.Closeable
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

sealed interface EchoProbeResult {
    data class Success(val rttMs: Double, val bytesSent: Int, val bytesReceived: Int) : EchoProbeResult
    data class Failure(val reason: String, val bytesSent: Int) : EchoProbeResult
}

/**
 * Pure socket echo helper (JVM-testable with any DatagramSocket, e.g., localhost loopback).
 */
internal object UdpEchoExchange {
    fun sendAndAwaitPong(
        socket: DatagramSocket,
        destination: InetAddress,
        port: Int,
        probeId: Long,
        timeoutMs: Int,
    ): EchoProbeResult {
        val startNanos = System.nanoTime()
        val ping = EchoPacket(
            type = EchoPacketType.PING,
            probeId = probeId,
            sentMonotonicNanos = startNanos,
        )
        val payload = EchoPacketCodec.encode(ping)

        return try {
            socket.soTimeout = timeoutMs
            val outPacket = DatagramPacket(payload, payload.size, destination, port)
            socket.send(outPacket)

            val recvBuf = ByteArray(EchoPacketCodec.MAX_PACKET_SIZE + 1)
            val inPacket = DatagramPacket(recvBuf, recvBuf.size)
            socket.receive(inPacket)

            when (val decoded = EchoPacketCodec.decode(inPacket.data, inPacket.length)) {
                is EchoDecodeResult.Invalid ->
                    EchoProbeResult.Failure("Invalid echo reply: ${decoded.reason}", payload.size)
                is EchoDecodeResult.Ok -> {
                    val reply = decoded.packet
                    if (reply.type != EchoPacketType.PONG || reply.probeId != probeId) {
                        EchoProbeResult.Failure("Unexpected echo reply type or probeId", payload.size)
                    } else {
                        val rttMs = ((System.nanoTime() - startNanos).coerceAtLeast(0L)) / 1_000_000.0
                        EchoProbeResult.Success(
                            rttMs = rttMs,
                            bytesSent = payload.size,
                            bytesReceived = inPacket.length,
                        )
                    }
                }
            }
        } catch (_: SocketTimeoutException) {
            EchoProbeResult.Failure("Timed out after ${timeoutMs}ms", payload.size)
        } catch (e: IOException) {
            EchoProbeResult.Failure("Socket I/O error: ${e.javaClass.simpleName}", payload.size)
        } catch (e: SecurityException) {
            EchoProbeResult.Failure("Socket security error: ${e.javaClass.simpleName}", payload.size)
        }
    }
}

/**
 * Owns a single DatagramSocket explicitly bound to one Android Network via
 * Network.bindSocket() before any send or connect occurs.
 */
class NetworkBoundUdpSocket(
    private val network: Network,
) : Closeable {
    private var socket: DatagramSocket? = null
    private var closed = false

    @Synchronized
    fun bindAndProbe(
        host: String,
        port: Int,
        probeId: Long,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS,
    ): EchoProbeResult {
        if (closed) {
            return EchoProbeResult.Failure("Socket closed", 0)
        }
        val boundSocket = try {
            ensureBoundSocket()
        } catch (e: IOException) {
            return EchoProbeResult.Failure("Network.bindSocket failed: ${e.javaClass.simpleName}", 0)
        } catch (e: SecurityException) {
            return EchoProbeResult.Failure("bindSocket permission error: ${e.javaClass.simpleName}", 0)
        }

        val address = try {
            network.getByName(host)
        } catch (e: IOException) {
            return EchoProbeResult.Failure("DNS resolution failed on bound path: ${e.javaClass.simpleName}", 0)
        }

        return UdpEchoExchange.sendAndAwaitPong(
            socket = boundSocket,
            destination = address,
            port = port,
            probeId = probeId,
            timeoutMs = timeoutMs,
        )
    }

    @Synchronized
    private fun ensureBoundSocket(): DatagramSocket {
        socket?.let { if (!it.isClosed) return it }
        val newSocket = DatagramSocket()
        try {
            // Must bind to the target Android Network BEFORE any packet is sent.
            network.bindSocket(newSocket)
            socket = newSocket
            return newSocket
        } catch (e: Throwable) {
            newSocket.close()
            throw e
        }
    }

    @Synchronized
    override fun close() {
        closed = true
        socket?.close()
        socket = null
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 1_500
    }
}
