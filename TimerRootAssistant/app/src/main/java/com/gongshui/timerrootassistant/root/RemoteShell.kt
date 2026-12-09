package com.gongshui.timerrootassistant.root

import com.gongshui.timerrootassistant.adb.AdbShellSession
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/**
 * A command helper on top of a live ADB `shell:` stream.
 *
 * The device side of the stream is a pty, so the remote shell echoes every
 * line that is typed into it and prints a prompt between commands.  Both would
 * corrupt the output of a command, so every command is wrapped in a capture
 * and terminated with a unique marker:
 *
 *     __GS_OUT=$( { <command> ; } 2>&1 ); __GS_RC=$?;
 *     printf '__GS_BEGIN_<id>\n%s\n__GS_END_<id>:%s\n' "$__GS_OUT" "$__GS_RC"
 *
 * The helper then returns exactly what the command printed plus its exit
 * code, without the pty echo and without the prompt.
 */
class RemoteShell(private val session: AdbShellSession) {

    class Result(val exitCode: Int, val output: String)

    private val lock = Any()
    private val buffer = StringBuilder()
    private val decoder = Utf8StreamDecoder()
    private var counter = 0

    /** Called for every chunk of text the remote side produced. */
    var onText: ((String) -> Unit)? = null

    /** Feeds raw stream bytes into the decoder and the marker buffer. */
    fun onOutput(data: ByteArray) {
        val text = decoder.decode(data)
        if (text.isEmpty()) return
        synchronized(lock) {
            buffer.append(text)
            if (buffer.length > MAX_BUFFER) {
                buffer.delete(0, buffer.length - MAX_BUFFER)
            }
        }
        onText?.invoke(text)
    }

    /** Runs [command] and returns its output and exit code. */
    fun run(command: String, timeoutMs: Long = DEFAULT_TIMEOUT_MS): Result {
        val id = synchronized(lock) { ++counter }
        val begin = "__GS_BEGIN_${id}__"
        val end = "__GS_END_${id}__:"
        val block = "__GS_OUT=\$( { " + command + " ; } 2>&1 ); " +
            "__GS_RC=\$?; " +
            "printf '" + begin + "\\n%s\\n" + end + "%s\\n' \"\$__GS_OUT\" \"\$__GS_RC\"\n"
        return await(id, begin, end, block, timeoutMs)
    }

    /**
     * Sends a multi line [block] verbatim and waits for its completion marker.
     * The returned output still contains the pty echo of the block, because a
     * heredoc cannot be captured the way a single command can.
     */
    fun runBlock(block: String, timeoutMs: Long = DEFAULT_TIMEOUT_MS): Result {
        val id = synchronized(lock) { ++counter }
        val begin = "__GS_BEGIN_${id}__"
        val end = "__GS_END_${id}__:"
        val payload = block +
            "__GS_RC=\\$?; printf '" + begin + "\\n%s\\n" + end + "%s\\n' '' \"\\$__GS_RC\"\n"
        return await(id, begin, end, payload, timeoutMs)
    }

    /** Sends raw text to the remote side without waiting for a marker. */
    fun send(text: String) {
        session.write(text.toByteArray(Charsets.UTF_8))
    }

    /** Quotes [value] so it survives a round trip through the remote shell. */
    fun quote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    private class Match(val body: String, val code: Int)

    private fun await(
        id: Int,
        begin: String,
        end: String,
        payload: String,
        timeoutMs: Long,
    ): Result {
        session.write(payload.toByteArray(Charsets.UTF_8))

        val endPattern = Regex(Regex.escape(end) + "(-?\\d+)")
        val beginPattern = Regex(Regex.escape(begin) + "\r?\n")
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val found: Match? = synchronized(lock) {
                val endMatch = endPattern.find(buffer)
                if (endMatch == null) {
                    null
                } else {
                    val head = buffer.substring(0, endMatch.range.first)
                    val beginMatch = beginPattern.find(head)
                    if (beginMatch == null) {
                        null
                    } else {
                        val body = head.substring(beginMatch.range.last + 1)
                        buffer.delete(0, endMatch.range.last + 1)
                        Match(body, endMatch.groupValues[1].toIntOrNull() ?: -1)
                    }
                }
            }
            if (found != null) {
                return Result(found.code, found.body)
            }
            Thread.sleep(POLL_INTERVAL_MS)
        }
        val pending = synchronized(lock) { buffer.toString() }
        return Result(-1, pending)
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 60_000L
        const val POLL_INTERVAL_MS = 25L
        const val MAX_BUFFER = 256 * 1024
    }
}

/**
 * Decodes a byte stream into text without breaking multi byte characters that
 * are split across two reads.
 */
class Utf8StreamDecoder {

    private val decoder = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPLACE)
        .onUnmappableCharacter(CodingErrorAction.REPLACE)
    private var pending = ByteArray(0)

    fun decode(chunk: ByteArray): String {
        val input = if (pending.isEmpty()) chunk else pending + chunk
        val bytes = ByteBuffer.wrap(input)
        val chars = CharBuffer.allocate(input.size + 8)
        decoder.reset()
        try {
            decoder.decode(bytes, chars, false)
        } catch (_: CharacterCodingException) {
            return String(input, Charsets.UTF_8)
        }
        val consumed = bytes.position()
        pending = if (consumed < input.size) input.copyOfRange(consumed, input.size) else ByteArray(0)
        chars.flip()
        return chars.toString()
    }
}
