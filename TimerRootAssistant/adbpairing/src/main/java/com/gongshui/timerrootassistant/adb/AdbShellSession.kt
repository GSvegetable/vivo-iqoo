package com.gongshui.timerrootassistant.adb

import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLSocket

/**
 * A live ADB `shell:` stream over the paired local wireless-debugging endpoint.
 *
 * The stream deliberately uses the `shell:` service and not `shell,v2,raw:`.
 * The device side allocates a pty for `shell:`, so the remote program sees a
 * real terminal on both ends.  That is a hard requirement for the root
 * exploit: its child only keeps an interactive shell when stdin and stdout
 * are a tty, and it refuses to run the endgame otherwise.
 *
 * The class is intentionally independent from [AdbClient]: that one is a
 * fixed-purpose, request/response helper generated from the pinned upstream
 * sources at build time, while this class needs a long lived bidirectional
 * stream with its own reader thread.
 */
class AdbShellSession(
    private val host: String,
    private val port: Int,
    private val key: AdbKey,
    private val command: String,
) : Closeable {

    interface Listener {
        /** The stream is open and the remote command is running. */
        fun onOpened() {}

        /** Bytes produced by the remote command. */
        fun onOutput(data: ByteArray) {}

        /** The stream ended. [reason] is a short human readable explanation. */
        fun onClosed(reason: String) {}
    }

    private val lock = Any()
    private var socket: Socket? = null
    private var tlsSocket: SSLSocket? = null
    private var input: DataInputStream? = null
    private var output: DataOutputStream? = null
    private var remoteId = -1
    private var closed = false
    private var readerThread: Thread? = null

    /**
     * Connects, authenticates and opens the stream.  Must not be called on the
     * main thread: the handshake performs blocking network reads.
     */
    fun start(listener: Listener) {
        require(port in 1..65535) { "ADB port is out of range" }

        val plain = Socket()
        plain.tcpNoDelay = true
        plain.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
        plain.soTimeout = HANDSHAKE_TIMEOUT_MS
        socket = plain

        var inStream = DataInputStream(plain.getInputStream())
        var outStream = DataOutputStream(plain.getOutputStream())
        // readMessage/writeMessage use the shared stream fields. Install the
        // plaintext streams before the first ADB handshake packet.
        input = inStream
        output = outStream

        writeMessage(AdbProtocol.A_CNXN, AdbProtocol.A_VERSION, AdbProtocol.A_MAXDATA, "host::")
        var message = readMessage()
        if (message.command == AdbProtocol.A_STLS) {
            writeMessage(AdbProtocol.A_STLS, AdbProtocol.A_STLS_VERSION, 0)
            val ssl = key.sslContext.socketFactory.createSocket(plain, host, port, true) as SSLSocket
            ssl.soTimeout = HANDSHAKE_TIMEOUT_MS
            ssl.startHandshake()
            tlsSocket = ssl
            inStream = DataInputStream(ssl.inputStream)
            outStream = DataOutputStream(ssl.outputStream)
            // Switch the shared streams to TLS before reading the encrypted CNXN.
            input = inStream
            output = outStream
            message = readMessage()
        } else if (message.command == AdbProtocol.A_AUTH &&
            message.arg0 == AdbProtocol.ADB_AUTH_TOKEN
        ) {
            writeMessage(
                AdbProtocol.A_AUTH,
                AdbProtocol.ADB_AUTH_SIGNATURE,
                0,
                key.sign(message.data),
            )
            message = readMessage()
            if (message.command != AdbProtocol.A_CNXN) {
                writeMessage(
                    AdbProtocol.A_AUTH,
                    AdbProtocol.ADB_AUTH_RSAPUBLICKEY,
                    0,
                    key.adbPublicKey,
                )
                message = readMessage()
            }
        }
        if (message.command != AdbProtocol.A_CNXN) {
            close()
            throw IOException("ADB handshake failed (message ${message.command})")
        }

        // The stream has to survive minutes of inactivity, so the read
        // timeout is removed once the handshake is done.
        plain.soTimeout = 0
        tlsSocket?.soTimeout = 0
        input = inStream
        output = outStream

        writeMessage(AdbProtocol.A_OPEN, LOCAL_ID, 0, "shell:$command")
        val openReply = readMessage()
        if (openReply.command != AdbProtocol.A_OKAY) {
            close()
            throw IOException("ADB refused to open the shell stream")
        }
        remoteId = openReply.arg0

        listener.onOpened()
        readerThread = Thread({ readLoop(listener) }, "gsroot-adb-stream").apply {
            isDaemon = true
            start()
        }
    }

    /**
     * Writes [data] to the remote command standard input.
     */
    fun write(data: ByteArray) {
        if (data.isEmpty()) return
        synchronized(lock) {
            val out = output ?: throw IOException("ADB stream is closed")
            var offset = 0
            while (offset < data.size) {
                val end = minOf(data.size, offset + AdbProtocol.A_MAXDATA)
                val chunk = data.copyOfRange(offset, end)
                writeMessageLocked(AdbProtocol.A_WRTE, LOCAL_ID, remoteId, chunk)
                offset = end
            }
        }
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            if (remoteId >= 0) {
                try {
                    writeMessageLocked(AdbProtocol.A_CLSE, LOCAL_ID, remoteId, null)
                } catch (_: Throwable) {
                    // The peer may already be gone; closing the socket is enough.
                }
            }
            runCatching { input?.close() }
            runCatching { output?.close() }
            runCatching { tlsSocket?.close() }
            runCatching { socket?.close() }
        }
    }

    private fun readLoop(listener: Listener) {
        var reason = "the remote shell closed the stream"
        try {
            while (true) {
                val message = readMessage()
                when (message.command) {
                    AdbProtocol.A_WRTE -> {
                        val data = message.data
                        if (data != null && data.isNotEmpty()) listener.onOutput(data)
                        synchronized(lock) {
                            writeMessageLocked(AdbProtocol.A_OKAY, LOCAL_ID, remoteId, null)
                        }
                    }

                    AdbProtocol.A_OKAY -> Unit

                    AdbProtocol.A_CLSE -> {
                        synchronized(lock) {
                            try {
                                writeMessageLocked(AdbProtocol.A_CLSE, LOCAL_ID, message.arg0, null)
                            } catch (_: Throwable) {
                                // Nothing to do: the stream is already gone.
                            }
                        }
                        break
                    }

                    else -> {
                        reason = "unexpected ADB message ${message.command}"
                        break
                    }
                }
            }
        } catch (e: Throwable) {
            reason = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
        }
        listener.onClosed(reason)
    }

    private fun writeMessage(command: Int, arg0: Int, arg1: Int) {
        synchronized(lock) {
            writeMessageLocked(command, arg0, arg1, null)
        }
    }

    private fun writeMessage(command: Int, arg0: Int, arg1: Int, data: String) {
        synchronized(lock) {
            writeMessageLocked(command, arg0, arg1, AdbMessage(command, arg0, arg1, data).data)
        }
    }

    private fun writeMessage(command: Int, arg0: Int, arg1: Int, data: ByteArray?) {
        synchronized(lock) {
            writeMessageLocked(command, arg0, arg1, data)
        }
    }

    private fun writeMessageLocked(command: Int, arg0: Int, arg1: Int, data: ByteArray?) {
        val out = output ?: throw IOException("ADB stream is closed")
        val message = AdbMessage(command, arg0, arg1, data)
        out.write(message.toByteArray())
        out.flush()
    }

    private fun readMessage(): AdbMessage {
        val inStream = input ?: throw IOException("ADB stream is closed")
        val header = ByteArray(AdbMessage.HEADER_LENGTH)
        inStream.readFully(header, 0, header.size)
        val buffer = java.nio.ByteBuffer.wrap(header).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        val command = buffer.int
        val arg0 = buffer.int
        val arg1 = buffer.int
        val dataLength = buffer.int
        val checksum = buffer.int
        val magic = buffer.int
        if (dataLength < 0 || dataLength > AdbProtocol.A_MAXDATA) {
            throw IOException("ADB packet length is outside the protocol limit ($dataLength)")
        }
        val data = if (dataLength > 0) {
            ByteArray(dataLength).also { inStream.readFully(it, 0, dataLength) }
        } else {
            null
        }
        val message = AdbMessage(command, arg0, arg1, dataLength, checksum, magic, data)
        message.validateOrThrow()
        return message
    }

    private companion object {
        const val LOCAL_ID = 1
        const val CONNECT_TIMEOUT_MS = 10_000
        const val HANDSHAKE_TIMEOUT_MS = 15_000
    }
}
