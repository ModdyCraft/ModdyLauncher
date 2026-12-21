package com.moddy.moddylauncher.data.download

import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.domain.repository.DownloadRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

class DownloadRepositoryImpl(
    private val client: HttpClient,
) : DownloadRepository {

    override suspend fun downloadFile(
        url: String,
        destination: File,
        output: (String) -> Unit,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        forceRedownload: Boolean,
    ) {
        destination.parentFile?.mkdirs()

        if (!forceRedownload && destination.exists() && destination.length() > 0L) {
            val size = destination.length()
            onProgress(size, size)
            return
        }

        val tempFile = File(destination.parentFile, "${destination.name}.part")
        var attempt = 0
        var lastError: Throwable? = null

        while (attempt < MAX_RETRIES) {
            coroutineContext.ensureActive()
            attempt++

            if (attempt == 1) {
                output("[DOWNLOAD] ${destination.name} (0%)")
                onProgress(0L, -1L)
            } else {
                output("[DOWNLOAD] Retrying ${destination.name} (attempt $attempt/$MAX_RETRIES)...")
            }

            try {
                client.prepareGet(url).execute { response ->
                    val status = response.status
                    if (status == HttpStatusCode.TooManyRequests) {
                        val headerSec = response.headers[HttpHeaders.RetryAfter]?.trim()?.toLongOrNull()
                        val waitMs = ((headerSec ?: (attempt * 2L)).coerceIn(1L, 12L)) * 1000L
                        throw RateLimitException(
                            "Rate limited (HTTP 429) while downloading ${destination.name}.",
                            waitMs,
                        )
                    }
                    if (!status.isSuccess()) {
                        val retryable = status.value >= 500 || status.value == 408
                        val msg = "HTTP ${status.value} ${status.description} while downloading ${destination.name}"
                        if (retryable) throw IOException(msg) else throw NonRetryableDownloadException(msg)
                    }

                    val totalBytes = response.contentLength() ?: -1L
                    verifyDiskSpace(destination.parentFile, totalBytes)

                    var downloadedBytes = 0L
                    var lastReportedPercent = 0
                    var lastCallbackTime = 0L
                    var lastCallbackPercent = -1

                    tempFile.outputStream().buffered().use { fileOutput ->
                        val channel = response.bodyAsChannel()
                        val buffer = ByteArray(16 * 1024)

                        while (!channel.isClosedForRead) {
                            coroutineContext.ensureActive()
                            val read = channel.readAvailable(buffer)
                            if (read == -1) break

                            fileOutput.write(buffer, 0, read)
                            downloadedBytes += read

                            val now = System.currentTimeMillis()
                            if (totalBytes > 0) {
                                val percent = ((downloadedBytes * 100) / totalBytes).toInt()
                                if (percent > lastCallbackPercent || now - lastCallbackTime >= 200L) {
                                    lastCallbackPercent = percent
                                    lastCallbackTime = now
                                    onProgress(downloadedBytes, totalBytes)
                                }
                                if (percent >= lastReportedPercent + 25 && percent < 100) {
                                    lastReportedPercent = percent
                                    output(
                                        "[DOWNLOAD] ${destination.name} ($percent% - ${ByteFormatter.format(downloadedBytes)} / ${ByteFormatter.format(totalBytes)})",
                                    )
                                }
                            } else if (now - lastCallbackTime >= 200L) {
                                lastCallbackTime = now
                                onProgress(downloadedBytes, -1L)
                            }
                        }
                    }

                    // Integrity guard: reject truncated/corrupted partial streams
                    if (totalBytes > 0L && downloadedBytes != totalBytes) {
                        throw IOException(
                            "Incomplete download for ${destination.name}: received ${ByteFormatter.format(downloadedBytes)} of ${ByteFormatter.format(totalBytes)}",
                        )
                    }
                    if (downloadedBytes == 0L) {
                        throw IOException("Empty response body while downloading ${destination.name}")
                    }
                }

                moveAtomically(tempFile, destination)

                val finalSize = destination.length()
                onProgress(finalSize, finalSize)
                output("[DOWNLOAD] ${destination.name} (100% - ${ByteFormatter.format(finalSize)})")
                return
            } catch (ce: CancellationException) {
                if (tempFile.exists()) tempFile.delete()
                throw ce
            } catch (e: NonRetryableDownloadException) {
                if (tempFile.exists()) tempFile.delete()
                throw IOException(e.message, e)
            } catch (e: InsufficientDiskSpaceException) {
                if (tempFile.exists()) tempFile.delete()
                throw e
            } catch (e: RateLimitException) {
                if (tempFile.exists()) tempFile.delete()
                lastError = e
                if (attempt < MAX_RETRIES) {
                    output("[DOWNLOAD] Rate limited on ${destination.name}; waiting ${e.waitMillis / 1000}s...")
                    delay(e.waitMillis)
                }
            } catch (e: Exception) {
                if (tempFile.exists()) tempFile.delete()
                lastError = e
                if (attempt < MAX_RETRIES) {
                    val backoffMs = (1000L * attempt).coerceAtMost(4000L)
                    delay(backoffMs)
                }
            }
        }

        val reason = lastError?.message ?: "Unknown network error"
        throw IOException("Failed to download ${destination.name} after $MAX_RETRIES attempts: $reason", lastError)
    }

    override suspend fun downloadFilesInParallel(
        files: List<Pair<String, File>>,
        maxParallelDownloads: Int,
        output: (String) -> Unit,
        onBatchProgress: (completedFiles: Int, totalFiles: Int) -> Unit,
    ) = coroutineScope {
        val uniqueFiles = files.distinctBy { it.second }
        val total = uniqueFiles.size
        val pending = uniqueFiles.filter { !it.second.exists() || it.second.length() == 0L }
        val alreadyDone = total - pending.size

        if (pending.isEmpty()) {
            onBatchProgress(total, total)
            output("[DOWNLOAD] All $total files already cached.")
            return@coroutineScope
        }

        val completedCounter = AtomicInteger(alreadyDone)
        onBatchProgress(alreadyDone, total)
        output("[DOWNLOAD] Downloading ${pending.size} of $total files...")

        val semaphore = Semaphore(maxParallelDownloads.coerceIn(1, 8))

        pending.map { (url, destination) ->
            async {
                semaphore.withPermit {
                    coroutineContext.ensureActive()
                    downloadFile(
                        url = url,
                        destination = destination,
                        output = output,
                    )
                    val done = completedCounter.incrementAndGet()
                    onBatchProgress(done, total)
                }
            }
        }.awaitAll()

        output("[DOWNLOAD] Completed ${pending.size} downloads.")
    }

    class InsufficientDiskSpaceException(message: String) : IOException(message)
    private class NonRetryableDownloadException(message: String) : Exception(message)
    private class RateLimitException(message: String, val waitMillis: Long) : IOException(message)

    companion object {
        private const val MAX_RETRIES = 3
        private const val MIN_FREE_BUFFER_BYTES = 16L * 1024L * 1024L

        fun verifyDiskSpace(targetDir: File?, requiredBytes: Long) {
            val dir = targetDir ?: return
            val existingAnchor = generateSequence(dir) { it.parentFile }.firstOrNull { it.exists() } ?: return
            val usable = existingAnchor.usableSpace
            if (usable <= 0L) return
            val needed = if (requiredBytes > 0L) requiredBytes + MIN_FREE_BUFFER_BYTES else MIN_FREE_BUFFER_BYTES
            if (usable < needed) {
                throw InsufficientDiskSpaceException(
                    "Insufficient disk space: ${ByteFormatter.format(usable)} available, need at least ${ByteFormatter.format(needed)}.",
                )
            }
        }

        private fun moveAtomically(source: File, destination: File) {
            try {
                Files.move(
                    source.toPath(),
                    destination.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: Exception) {
                try {
                    Files.move(
                        source.toPath(),
                        destination.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                } catch (_: Exception) {
                    source.copyTo(destination, overwrite = true)
                    source.delete()
                }
            }
        }
    }
}
