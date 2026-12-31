package com.chesstrainer.app.engine

import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Abstraction for UCI byte streams so engines can run either as local native executables
 * (`ProcessUciTransport`) or over loopback/network sockets (`TcpUciTransport`, e.g. Termux socat).
 */
interface UciTransport {
    val isConnected: Boolean
    fun connect(): Boolean
    fun readLine(): String?
    fun writeLine(line: String)
    fun close()
}

class ProcessUciTransport(private val executablePath: String) : UciTransport {
    private var process: Process? = null
    private var reader: BufferedReader? = null
    private var writer: BufferedWriter? = null

    override val isConnected: Boolean
        get() = process?.isAlive == true

    override fun connect(): Boolean {
        val bin = File(executablePath)
        if (!bin.exists()) return false
        runCatching { bin.setExecutable(true) }
        val pb = ProcessBuilder(bin.absolutePath)
            .directory(bin.parentFile)
            .redirectErrorStream(true)
        val proc = runCatching { pb.start() }.getOrElse { return false }
        process = proc
        reader = BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8))
        writer = BufferedWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8))
        return true
    }

    override fun readLine(): String? = reader?.readLine()

    override fun writeLine(line: String) {
        val w = writer ?: return
        w.write(line)
        w.newLine()
        w.flush()
    }

    override fun close() {
        val proc = process
        process = null
        runCatching {
            writer?.write("quit\n")
            writer?.flush()
        }
        runCatching { writer?.close() }
        runCatching { reader?.close() }
        writer = null
        reader = null
        runCatching { proc?.destroy() }
        runCatching {
            if (proc != null && !proc.waitFor(150, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                proc.destroyForcibly()
            }
        }
    }
}

class TcpUciTransport(
    private val host: String,
    private val port: Int,
    private val connectTimeoutMs: Int = 3_000,
) : UciTransport {
    private var socket: Socket? = null
    private var reader: BufferedReader? = null
    private var writer: BufferedWriter? = null

    override val isConnected: Boolean
        get() = socket?.let { it.isConnected && !it.isClosed } == true

    override fun connect(): Boolean {
        if (host.isBlank() || port !in 1..65535) return false
        return runCatching {
            val s = Socket()
            s.connect(InetSocketAddress(host.trim(), port), connectTimeoutMs)
            s.tcpNoDelay = true
            socket = s
            reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
            writer = BufferedWriter(OutputStreamWriter(s.getOutputStream(), Charsets.UTF_8))
            true
        }.getOrElse {
            close()
            false
        }
    }

    override fun readLine(): String? = reader?.readLine()

    override fun writeLine(line: String) {
        val w = writer ?: return
        w.write(line)
        w.newLine()
        w.flush()
    }

    override fun close() {
        val s = socket
        socket = null
        runCatching {
            writer?.write("quit\n")
            writer?.flush()
        }
        runCatching { writer?.close() }
        runCatching { reader?.close() }
        runCatching { s?.close() }
        writer = null
        reader = null
    }
}
