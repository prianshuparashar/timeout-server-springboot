package com.example.timeoutserver.controller

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.*
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.*

@RestController
@RequestMapping("/api")
class TimeoutController {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS")

    private fun log(message: String) {
        println("[SERVER] ${dateFormat.format(Date())} - $message")
    }

    /**
     * Download - Slow Server
     * Sends chunks of 1KB each with configurable delays between chunks
     * Used by Android client to test CLIENT READ TIMEOUT scenarios
     */
    @GetMapping("/download/slow-server", produces = [MediaType.APPLICATION_OCTET_STREAM_VALUE])
    fun downloadSlowServer(
        @RequestParam(defaultValue = "6000") delayBetweenChunks: Long
    ): StreamingResponseBody {
        log("Download Slow Server started - delayBetweenChunks: ${delayBetweenChunks}ms")

        return StreamingResponseBody { outputStream: OutputStream ->
            try {
                val chunkSize = 1024 // 1KB
                val totalChunks = 10
                val chunk = ByteArray(chunkSize) { 'A'.code.toByte() }

                for (i in 1..totalChunks) {
                    log("Sending chunk $i/$totalChunks (${chunkSize} bytes)")
                    outputStream.write(chunk)
                    outputStream.flush()

                    if (i < totalChunks) {
                        log("Delaying for ${delayBetweenChunks}ms before next chunk")
                        Thread.sleep(delayBetweenChunks)
                    }
                }

                log("Download Slow Server completed - Total: ${totalChunks * chunkSize} bytes")
            } catch (e: Exception) {
                log("Download Slow Server error: ${e.message}")
                throw e
            }
        }
    }

    /**
     * Upload - Slow Server Read
     * Reads request body in 1KB chunks with configurable delays between reads
     * Used by Android client to test CLIENT WRITE TIMEOUT scenarios
     */
    @PostMapping("/upload/slow-server")
    fun uploadSlowServer(
        @RequestParam(defaultValue = "6000") delayBetweenReads: Long,
        request: HttpServletRequest
    ): Map<String, Any> {
        log("Upload Slow Server started - delayBetweenReads: ${delayBetweenReads}ms")

        try {
            val inputStream = request.inputStream
            val buffer = ByteArray(1024) // 1KB buffer to force multiple reads
            var totalBytesRead = 0L
            var chunkCount = 0

            while (true) {
                // Delay before reading (except first read)
                if (chunkCount > 0 && delayBetweenReads > 0) {
                    log("Delaying for ${delayBetweenReads}ms before reading chunk ${chunkCount + 1}")
                    Thread.sleep(delayBetweenReads)
                }

                val bytesRead = inputStream.read(buffer)
                if (bytesRead == -1) break

                chunkCount++
                totalBytesRead += bytesRead
                log("Read chunk $chunkCount (${bytesRead} bytes) - Total: $totalBytesRead bytes")
            }

            log("Upload Slow Server completed - Total bytes: $totalBytesRead, Chunks: $chunkCount")

            return mapOf(
                "status" to "success",
                "bytesReceived" to totalBytesRead,
                "chunkCount" to chunkCount,
                "delayBetweenReads" to delayBetweenReads
            )
        } catch (e: Exception) {
            log("Upload Slow Server error: ${e.message}")
            throw e
        }
    }

    /**
     * Ping - Connectivity Test
     * Simple endpoint to verify server is reachable
     */
    @GetMapping("/ping")
    fun ping(): Map<String, String> {
        log("Ping received")
        return mapOf("response" to "pong")
    }
}

