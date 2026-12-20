package com.moddy.moddylauncher.data.download

import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.domain.repository.DownloadRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

class DownloadRepositoryImpl(
    private val client: HttpClient,
) : DownloadRepository {

    override suspend fun downloadFile(
        url: String,
        destination: File,
        output: (String) -> Unit,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ) {
        destination.parentFile?.mkdirs()

        if (destination.exists() && destination.length() > 0L) {
            val size = destination.length()
            onProgress(size, size)
            return
        }

        val tempFile = File(destination.parentFile, "${destination.name}.part")

        output("[DOWNLOAD] ${destination.name} (0%)")
        onProgress(0L, -1L)

        try {
            client.prepareGet(url).execute { response ->
                if (!response.status.isSuccess()) {
                    error("Error descargando ${destination.name} (${response.status})")
                }

                val totalBytes = response.contentLength() ?: -1L
                var downloadedBytes = 0L
                var lastReportedPercent = 0
                var lastCallbackPercent = -1

                tempFile.outputStream().buffered().use { fileOutput ->
                    val channel = response.bodyAsChannel()
                    val buffer = ByteArray(16 * 1024)

                    while (!channel.isClosedForRead) {
                        val read = channel.readAvailable(buffer)
                        if (read == -1) break

                        fileOutput.write(buffer, 0, read)
                        downloadedBytes += read

                        if (totalBytes > 0) {
                            val percent = ((downloadedBytes * 100) / totalBytes).toInt()
                            if (percent > lastCallbackPercent) {
                                lastCallbackPercent = percent
                                onProgress(downloadedBytes, totalBytes)
                            }
                            if (percent >= lastReportedPercent + 25 && percent < 100) {
                                lastReportedPercent = percent
                                output(
                                    "[DOWNLOAD] ${destination.name} ($percent% - ${ByteFormatter.format(downloadedBytes)} / ${ByteFormatter.format(totalBytes)})"
                                )
                            }
                        } else {
                            onProgress(downloadedBytes, -1L)
                        }
                    }
                }
            }

            if (destination.exists()) {
                destination.delete()
            }

            if (!tempFile.renameTo(destination)) {
                error("No se pudo mover ${tempFile.absolutePath} a ${destination.absolutePath}")
            }

            val finalSize = destination.length()
            onProgress(finalSize, finalSize)
            output("[DOWNLOAD] ${destination.name} (100% - ${ByteFormatter.format(finalSize)})")
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            throw e
        }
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

        val semaphore = Semaphore(maxParallelDownloads)

        pending.map { (url, destination) ->
            async {
                semaphore.withPermit {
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
}
