package com.modonmc.app.data

import android.net.Uri
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

/** Why a link download did not produce a pack. Each one has its own message. */
enum class DownloadError {
    /** The text is not an http/https link at all. */
    NOT_A_LINK,

    /** The link answered with a web page instead of a pack file. */
    HTML_PAGE,

    /** The file is bigger than the cap. */
    TOO_LARGE,

    /** Network failure, server error, or too many redirects. */
    FAILED,

    /** The user tapped cancel. */
    CANCELLED
}

/**
 * Downloads a pack from a direct link into app storage.
 *
 * Everything here is deliberately small and dependency free: one
 * [HttpURLConnection], redirects followed by hand so every hop can be checked,
 * and a byte counter that enforces the size cap while the body streams in.
 *
 * The rules:
 *  - http and https only. A redirect to anything else is refused, not followed.
 *  - the real filename comes from `Content-Disposition` on any hop, then from
 *    the URL path, in that order, because share links hide the name behind a
 *    redirect while the final response usually states it.
 *  - only `.mcaddon`, `.mcpack` and `.mcworld` are accepted.
 *  - an HTML page is reported as a page, never saved as a pack. Most hosting
 *    sites answer a paste with their download page, and saving that would give
 *    the user a file that Minecraft refuses.
 *  - the file is written inside the app's own packs directory, so the existing
 *    FileProvider handoff keeps working.
 */
object LinkDownloader {

    /** Cap on a downloaded pack. Add-ons are a few MB; worlds are the big ones. */
    const val MAX_BYTES = 200L * 1024L * 1024L

    private const val CONNECT_TIMEOUT_MS = 20_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val MAX_REDIRECTS = 5
    private const val SNIFF_BYTES = 1024
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android) ModonMC/1.0.3 (+https://github.com/waaedahmed-maker/Modon-MC)"

    data class DownloadProgress(
        val percent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val bytesPerSecond: Long
    )

    sealed class Result {
        /** [file] is the downloaded temp file; the caller moves it into the library. */
        data class Success(val file: File, val fileName: String) : Result()

        data class Failure(val error: DownloadError) : Result()

        object Cancelled : Result()
    }

    /** One hop of the redirect chain, kept so names can be read from all of them. */
    private data class Hop(val url: String, val fileName: String?)

    /**
     * Runs on a background thread. [onProgress] gets a progress snapshot at
     * most every 100 ms, or once at completion. Unknown sizes use -1 for the
     * percentage and total byte count. [cancelled] is polled between chunks.
     */
    fun download(
        rawUrl: String,
        tempDir: File,
        onProgress: (DownloadProgress) -> Unit,
        cancelled: AtomicBoolean
    ): Result {
        val start = normalizeUrl(rawUrl) ?: return Result.Failure(DownloadError.NOT_A_LINK)
        if (!tempDir.exists()) tempDir.mkdirs()

        val hops = mutableListOf<Hop>()
        var current = start
        var connection: HttpURLConnection? = null

        try {
            var redirects = 0
            while (true) {
                if (cancelled.get()) return Result.Cancelled

                val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "*/*")
                }
                connection = conn
                conn.connect()

                val code = conn.responseCode
                val location = conn.getHeaderField("Location")

                if (code in 300..399 && !location.isNullOrBlank()) {
                    // Read the name before disconnecting: the headers go with
                    // the connection.
                    val hopName = contentDispositionName(conn)
                    conn.disconnect()
                    connection = null
                    redirects += 1
                    if (redirects > MAX_REDIRECTS) return Result.Failure(DownloadError.FAILED)
                    val next = resolveRedirect(current, location)
                        ?: return Result.Failure(DownloadError.FAILED)
                    hops += Hop(current, hopName)
                    current = next
                    continue
                }

                if (code !in 200..299) {
                    conn.disconnect()
                    connection = null
                    return Result.Failure(DownloadError.FAILED)
                }

                hops += Hop(current, contentDispositionName(conn))
                return readBody(conn, hops, tempDir, onProgress, cancelled)
            }
        } catch (e: Exception) {
            return Result.Failure(DownloadError.FAILED)
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

    private fun readBody(
        conn: HttpURLConnection,
        hops: List<Hop>,
        tempDir: File,
        onProgress: (DownloadProgress) -> Unit,
        cancelled: AtomicBoolean
    ): Result {
        val declaredType = conn.contentType.orEmpty().lowercase()
        if (declaredType.contains("text/html") || declaredType.contains("application/xhtml")) {
            return Result.Failure(DownloadError.HTML_PAGE)
        }

        val declaredLength = conn.contentLengthLong
        if (declaredLength > MAX_BYTES) return Result.Failure(DownloadError.TOO_LARGE)

        val name = pickFileName(hops)

        val temp = File.createTempFile("download-", ".part", tempDir)
        var total = 0L
        var lastProgressAt = System.nanoTime()
        var lastProgressBytes = 0L
        try {
            val input: InputStream = conn.inputStream
            input.use { source ->
                BufferedOutputStream(FileOutputStream(temp), 64 * 1024).use { sink ->
                    val buffer = ByteArray(64 * 1024)
                    var first = true
                    while (true) {
                        if (cancelled.get()) return Result.Cancelled
                        val read = source.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_BYTES) {
                            runCatching { temp.delete() }
                            return Result.Failure(DownloadError.TOO_LARGE)
                        }
                        // The server can call an error page application/octet-stream,
                        // so the first bytes are sniffed too.
                        if (first) {
                            first = false
                            if (looksLikeHtml(buffer, read)) {
                                runCatching { temp.delete() }
                                return Result.Failure(DownloadError.HTML_PAGE)
                            }
                        }
                        sink.write(buffer, 0, read)
                        val now = System.nanoTime()
                        val elapsedNanos = now - lastProgressAt
                        val percent = if (declaredLength > 0L) {
                            ((total * 100L) / declaredLength).toInt().coerceIn(0, 100)
                        } else {
                            -1
                        }
                        if (percent < 100 && elapsedNanos >= 100_000_000L) {
                            val speed = ((total - lastProgressBytes) * 1_000_000_000L / elapsedNanos)
                                .coerceAtLeast(0L)
                            onProgress(
                                DownloadProgress(
                                    percent = percent,
                                    downloadedBytes = total,
                                    totalBytes = declaredLength.takeIf { it > 0L } ?: -1L,
                                    bytesPerSecond = speed
                                )
                            )
                            lastProgressAt = now
                            lastProgressBytes = total
                        }
                    }
                }
            }
        } catch (e: Exception) {
            runCatching { temp.delete() }
            return Result.Failure(DownloadError.FAILED)
        }

        if (total <= 0L) {
            runCatching { temp.delete() }
            return Result.Failure(DownloadError.FAILED)
        }

        // A name without a supported extension is refused even when the bytes
        // arrived, because Minecraft matches on the extension in the URI path.
        val fileName = name ?: run {
            runCatching { temp.delete() }
            return Result.Failure(DownloadError.FAILED)
        }
        if (PackKind.fromFileName(fileName) == null) {
            runCatching { temp.delete() }
            return Result.Failure(DownloadError.FAILED)
        }

        val elapsedNanos = (System.nanoTime() - lastProgressAt).coerceAtLeast(1L)
        val speed = ((total - lastProgressBytes) * 1_000_000_000L / elapsedNanos).coerceAtLeast(0L)
        onProgress(
            DownloadProgress(
                percent = 100,
                downloadedBytes = total,
                totalBytes = declaredLength.takeIf { it > 0L } ?: -1L,
                bytesPerSecond = speed
            )
        )
        return Result.Success(temp, fileName)
    }

    /**
     * The first name with a supported extension, looked up in this order:
     * the final response's `Content-Disposition`, then the same header on each
     * redirect hop, then the path of the final URL, then the earlier paths.
     */
    private fun pickFileName(hops: List<Hop>): String? {
        val ordered = buildList {
            hops.lastOrNull()?.fileName?.let { add(it) }
            hops.reversed().drop(1).forEach { hop -> hop.fileName?.let { add(it) } }
            hops.lastOrNull()?.url?.let { add(pathName(it)) }
            hops.reversed().drop(1).forEach { hop -> add(pathName(hop.url)) }
        }
        return ordered.firstOrNull { PackKind.fromFileName(it) != null }
            ?: ordered.firstOrNull { it.isNotBlank() }
    }

    private fun pathName(url: String): String =
        runCatching { Uri.parse(url).lastPathSegment.orEmpty() }.getOrDefault("")

    /** Parses `filename` and RFC 5987 `filename*` out of a Content-Disposition header. */
    private fun contentDispositionName(conn: HttpURLConnection): String? {
        val header = conn.getHeaderField("Content-Disposition") ?: return null
        val star = Regex("""filename\*\s*=\s*([^;]+)""", RegexOption.IGNORE_CASE)
            .find(header)?.groupValues?.get(1)?.trim()?.trim('"')
        if (!star.isNullOrBlank()) {
            val value = star.substringAfter("''", star)
            val decoded = runCatching { Uri.decode(value) }.getOrDefault(value)
            if (decoded.isNotBlank()) return decoded
        }
        val plain = Regex("""filename\s*=\s*("[^"]*"|[^;]+)""", RegexOption.IGNORE_CASE)
            .find(header)?.groupValues?.get(1)?.trim()?.trim('"')
        return plain?.takeIf { it.isNotBlank() }
    }

    /** Relative Location headers are resolved against the hop that sent them. */
    private fun resolveRedirect(base: String, location: String): String? = try {
        val resolved = URL(URL(base), location).toString()
        val scheme = Uri.parse(resolved).scheme?.lowercase()
        if (scheme == "http" || scheme == "https") resolved else null
    } catch (e: Exception) {
        null
    }

    /**
     * Finds a link in whatever was shared or pasted. A browser's share text is
     * usually "Page title https://..." rather than a bare URL.
     */
    fun extractLink(text: String): String? {
        normalizeUrl(text)?.let { return it }
        val match = Regex("""https?://\S+""", RegexOption.IGNORE_CASE).find(text) ?: return null
        return normalizeUrl(match.value.trimEnd('.', ',', ')', ']', '"', '\''))
    }

    /** Accepts http and https only, and only with a host. */
    fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val parsed = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null
        if (parsed.host.isNullOrBlank()) return null
        return parsed.toString()
    }

    /** True when the first bytes of a body are an HTML document, not a zip. */
    private fun looksLikeHtml(buffer: ByteArray, length: Int): Boolean {
        val head = String(buffer, 0, minOf(length, SNIFF_BYTES), Charsets.UTF_8)
            .trimStart('\uFEFF', ' ', '\t', '\r', '\n')
            .lowercase()
        return head.startsWith("<!doctype html") ||
            head.startsWith("<html") ||
            head.startsWith("<?xml") && head.contains("<html")
    }
}

/** Maps a download failure onto the import screen's error type. */
fun DownloadError.toImportError(): ImportError = when (this) {
    DownloadError.NOT_A_LINK -> ImportError.NOT_A_LINK
    DownloadError.HTML_PAGE -> ImportError.HTML_PAGE
    DownloadError.TOO_LARGE -> ImportError.TOO_LARGE
    DownloadError.FAILED -> ImportError.DOWNLOAD_FAILED
    DownloadError.CANCELLED -> ImportError.CANCELLED
}
