package com.studioeaglestone.freelift.i18n

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.studioeaglestone.freelift.core.BUILT_IN_TEMPLATE_IDS
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.Locale

data class NetworkStatus(
    val validated: Boolean,
    val metered: Boolean,
)

interface NetworkMonitor {
    fun status(): NetworkStatus
}

class AndroidNetworkMonitor(context: Context) : NetworkMonitor {
    private val connectivityManager =
        context.applicationContext.getSystemService(ConnectivityManager::class.java)

    override fun status(): NetworkStatus {
        val network = connectivityManager?.activeNetwork
            ?: return NetworkStatus(validated = false, metered = true)
        val capabilities = connectivityManager.getNetworkCapabilities(network)
            ?: return NetworkStatus(validated = false, metered = true)
        val validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val metered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        return NetworkStatus(validated = validated, metered = metered)
    }
}

sealed class RemoteResult<out T> {
    data class Success<T>(val value: T) : RemoteResult<T>()
    data class RateLimited(val retryAtMillis: Long?) : RemoteResult<Nothing>()
    data object NetworkError : RemoteResult<Nothing>()
    data class InvalidResponse(val reason: String) : RemoteResult<Nothing>()
}

data class HttpTransportResponse(
    val statusCode: Int,
    val headers: Map<String, String>,
    val body: ByteArray,
)

class ResponseTooLargeException : IOException("Response is too large")

interface HttpTransport {
    fun get(url: String, headers: Map<String, String>, maxBytes: Int): HttpTransportResponse
}

/** Performs one HTTP GET without following redirects; redirects are checked by the caller. */
class HttpURLConnectionTransport : HttpTransport {
    override fun get(url: String, headers: Map<String, String>, maxBytes: Int): HttpTransportResponse {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = TIMEOUT_MILLIS
        connection.readTimeout = TIMEOUT_MILLIS
        connection.instanceFollowRedirects = false
        connection.useCaches = false
        for ((name, value) in headers) {
            connection.setRequestProperty(name, value)
        }
        try {
            val statusCode = connection.responseCode
            val responseHeaders = connection.headerFields.entries
                .filter { it.key != null }
                .associate { entry ->
                    entry.key.lowercase(Locale.ROOT) to entry.value.firstOrNull().orEmpty()
                }
            val body = if (statusCode in 200..299) {
                if (connection.contentLengthLong > maxBytes) throw ResponseTooLargeException()
                connection.inputStream.use { readLimited(it, maxBytes) }
            } else {
                ByteArray(0)
            }
            return HttpTransportResponse(
                statusCode = statusCode,
                headers = responseHeaders,
                body = body,
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun readLimited(input: InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) throw ResponseTooLargeException()
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 15_000
    }
}

interface LanguagePackRemote {
    fun fetchCatalogue(): RemoteResult<List<RemotePackEntry>>
    fun downloadPack(entry: RemotePackEntry): RemoteResult<RemotePackFiles>
}

class GitHubLanguagePackRemote(
    private val transport: HttpTransport,
    private val userAgent: String,
    private val now: () -> Long = System::currentTimeMillis,
    private val listingUrl: String = GITHUB_TREE_URL,
    private val rawBaseUrl: String = GITHUB_RAW_BASE_URL,
) : LanguagePackRemote {

    override fun fetchCatalogue(): RemoteResult<List<RemotePackEntry>> {
        val response = when (
            val result = fetch(
                url = listingUrl,
                headers = mapOf(
                    "Accept" to "application/vnd.github+json",
                    "User-Agent" to userAgent,
                    "X-GitHub-Api-Version" to "2022-11-28",
                ),
                maxBytes = MAX_CATALOGUE_RESPONSE_BYTES,
                tooLargeMessage = "catalogue response is too large",
            )
        ) {
            is RemoteResult.Success -> result.value
            is RemoteResult.RateLimited -> return RemoteResult.RateLimited(result.retryAtMillis)
            is RemoteResult.InvalidResponse -> return result
            RemoteResult.NetworkError -> return RemoteResult.NetworkError
        }
        if (response.statusCode != 200) return errorResponse(response)
        return try {
            RemoteResult.Success(parseRemoteCatalogue(String(response.body, Charsets.UTF_8)))
        } catch (error: Exception) {
            RemoteResult.InvalidResponse(error.message ?: "invalid catalogue response")
        }
    }

    override fun downloadPack(entry: RemotePackEntry): RemoteResult<RemotePackFiles> {
        if (entry.fileName != remoteFileNameFor(entry.locale) || !isValidRemoteLocaleTag(entry.locale)) {
            return RemoteResult.InvalidResponse("invalid pack file name")
        }
        val templates = entry.templates.associateBy { it.templateId }
        if (templates.size != entry.templates.size || templates.keys != BUILT_IN_TEMPLATE_IDS) {
            return RemoteResult.InvalidResponse("invalid template list")
        }
        if (entry.templates.any { it.fileName != remoteTemplateFileNameFor(it.templateId) }) {
            return RemoteResult.InvalidResponse("invalid template file name")
        }
        val localeBase = rawBaseUrl + entry.locale + "/"
        val packBytes = when (
            val result = downloadFile(
                url = localeBase + entry.fileName,
                accept = "application/json",
                maxBytes = MAX_REMOTE_PACK_BYTES,
                tooLargeMessage = "pack is too large",
            )
        ) {
            is RemoteResult.Success -> result.value
            is RemoteResult.RateLimited -> return RemoteResult.RateLimited(result.retryAtMillis)
            is RemoteResult.InvalidResponse -> return result
            RemoteResult.NetworkError -> return RemoteResult.NetworkError
        }
        val templateBytes = linkedMapOf<String, ByteArray>()
        for (template in entry.templates.sortedBy { it.templateId }) {
            val bytes = when (
                val result = downloadFile(
                    url = localeBase + "workout-template/" + template.fileName,
                    accept = "text/plain",
                    maxBytes = MAX_REMOTE_TEMPLATE_BYTES,
                    tooLargeMessage = "template is too large",
                )
            ) {
                is RemoteResult.Success -> result.value
                is RemoteResult.RateLimited -> return RemoteResult.RateLimited(result.retryAtMillis)
                is RemoteResult.InvalidResponse -> return result
                RemoteResult.NetworkError -> return RemoteResult.NetworkError
            }
            templateBytes[template.templateId] = bytes
        }
        return RemoteResult.Success(RemotePackFiles(packBytes = packBytes, templates = templateBytes))
    }

    private fun downloadFile(
        url: String,
        accept: String,
        maxBytes: Int,
        tooLargeMessage: String,
    ): RemoteResult<ByteArray> {
        if (!isAllowedUrl(url)) return RemoteResult.InvalidResponse("host is not allowed")
        val response = when (
            val result = fetch(
                url = url,
                headers = mapOf(
                    "Accept" to accept,
                    "User-Agent" to userAgent,
                ),
                maxBytes = maxBytes,
                tooLargeMessage = tooLargeMessage,
            )
        ) {
            is RemoteResult.Success -> result.value
            is RemoteResult.RateLimited -> return RemoteResult.RateLimited(result.retryAtMillis)
            is RemoteResult.InvalidResponse -> return result
            RemoteResult.NetworkError -> return RemoteResult.NetworkError
        }
        if (response.statusCode != 200) return errorResponse(response)
        return RemoteResult.Success(response.body)
    }

    /** Follows only HTTPS redirects whose host stays on the GitHub allowlist. */
    private fun fetch(
        url: String,
        headers: Map<String, String>,
        maxBytes: Int,
        tooLargeMessage: String,
    ): RemoteResult<HttpTransportResponse> {
        var currentUrl = url
        var redirects = 0
        while (true) {
            if (!isAllowedUrl(currentUrl)) return RemoteResult.NetworkError
            val response = try {
                transport.get(url = currentUrl, headers = headers, maxBytes = maxBytes)
            } catch (_: ResponseTooLargeException) {
                return RemoteResult.InvalidResponse(tooLargeMessage)
            } catch (_: IOException) {
                return RemoteResult.NetworkError
            } catch (_: RuntimeException) {
                return RemoteResult.NetworkError
            }
            if (response.statusCode !in REDIRECT_STATUS_CODES) return RemoteResult.Success(response)
            if (redirects >= MAX_REDIRECTS) {
                return RemoteResult.InvalidResponse("too many redirects")
            }
            val location = response.headers.headerValue("location")?.trim().orEmpty()
            if (location.isEmpty()) return RemoteResult.InvalidResponse("redirect without location")
            val nextUrl = resolveUrl(currentUrl, location) ?: return RemoteResult.NetworkError
            if (!isAllowedUrl(nextUrl)) return RemoteResult.NetworkError
            currentUrl = nextUrl
            redirects += 1
        }
    }

    private fun errorResponse(response: HttpTransportResponse): RemoteResult<Nothing> {
        val rateLimited = response.statusCode == 429 ||
            (response.statusCode == 403 && isRateLimited(response.headers))
        if (rateLimited) return RemoteResult.RateLimited(parseRetryAt(response.headers))
        return RemoteResult.NetworkError
    }

    private fun isRateLimited(headers: Map<String, String>): Boolean {
        if (headers.headerValue("x-ratelimit-remaining")?.trim() == "0") return true
        return headers.headerValue("retry-after")?.trim()?.isNotEmpty() == true
    }

    private fun parseRetryAt(headers: Map<String, String>): Long? {
        val reset = headers.headerValue("x-ratelimit-reset")?.trim()?.toLongOrNull()
            ?.takeIf { it > 0L }
            ?.let { it * 1000L }
        if (reset != null) return reset
        val retryAfter = headers.headerValue("retry-after")?.trim()?.toLongOrNull()
            ?.takeIf { it >= 0L }
        return retryAfter?.let { now() + it * 1000L }
    }

    private fun resolveUrl(baseUrl: String, location: String): String? {
        return try {
            URI(baseUrl).resolve(location).toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun isAllowedUrl(raw: String): Boolean {
        return try {
            val url = URL(raw)
            url.protocol == "https" &&
                url.userInfo == null &&
                url.host.lowercase(Locale.ROOT) in ALLOWED_HOSTS &&
                (url.port == -1 || url.port == 443)
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        const val REPO_OWNER = "studio-eaglestone"
        const val REPO_NAME = "free-lift"
        const val PACK_BRANCH = "main"
        const val PACK_FOLDER = "language-pack"
        const val GITHUB_TREE_URL =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/git/trees/$PACK_BRANCH?recursive=1"
        const val GITHUB_RAW_BASE_URL =
            "https://raw.githubusercontent.com/$REPO_OWNER/$REPO_NAME/$PACK_BRANCH/$PACK_FOLDER/"
        private const val MAX_REDIRECTS = 3
        private val REDIRECT_STATUS_CODES = setOf(301, 302, 303, 307, 308)
        private val ALLOWED_HOSTS = setOf("api.github.com", "raw.githubusercontent.com", "github.com")
    }
}

private fun Map<String, String>.headerValue(name: String): String? =
    entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
