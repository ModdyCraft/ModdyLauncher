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

class DownloadRepositoryImpl(
    private val client: HttpClient,
) : DownloadRepository {

    override suspend fun downloadFile(
        url: String,
        destination: File,
        output: (String) -> Unit,
    ) {
        destination.parentFile?.mkdirs()

        if (destination.exists() && destination.length() > 0L) {
            return
        }

        val tempFile = File(destination.parentFile, "${destination.name}.part")

        output("[DOWNLOAD] ${destination.name} (0%)")

        try {
            client.prepareGet(url).execute { response ->
                if (!response.status.isSuccess()) {
                    error("Error descargando ${destination.name} (${response.status})")
                }

                val totalBytes = response.contentLength() ?: -1L
                var downloadedBytes = 0L
                var lastReportedPercent = 0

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
                            if (percent >= lastReportedPercent + 25 && percent < 100) {
                                lastReportedPercent = percent
                                output(
                                    "[DOWNLOAD] ${destination.name} ($percent% - ${ByteFormatter.format(downloadedBytes)} / ${ByteFormatter.format(totalBytes)})"
                                )
                            }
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

            output("[DOWNLOAD] ${destination.name} (100% - ${ByteFormatter.format(destination.length())})")
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            throw e
        }
    }

    override suspend fun downloadFilesInParallel(
        files: List<Pair<String, File>>,
        maxParallelDownloads: Int,
        output: (String) -> Unit,
    ) = coroutineScope {
        val uniqueFiles = files.distinctBy { it.second }
        val pending = uniqueFiles.filter { !it.second.exists() || it.second.length() == 0L }

        if (pending.isEmpty()) {
            output("[DOWNLOAD] All ${uniqueFiles.size} files already cached.")
            return@coroutineScope
        }

        output("[DOWNLOAD] Downloading ${pending.size} of ${uniqueFiles.size} files...")
        val semaphore = Semaphore(maxParallelDownloads)

        pending.map { (url, destination) ->
            async {
                semaphore.withPermit {
                    downloadFile(
                        url = url,
                        destination = destination,
                        output = output,
                    )
                }
            }
        }.awaitAll()

        output("[DOWNLOAD] Completed ${pending.size} downloads.")
    }
}
