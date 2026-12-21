package com.studioeaglestone.freelift.i18n

import com.studioeaglestone.freelift.core.BUILT_IN_TEMPLATE_IDS
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class LanguagePackRemoteTest {

    private class FakeTransport : HttpTransport {
        data class Call(val url: String, val headers: Map<String, String>, val maxBytes: Int)

        val calls = mutableListOf<Call>()
        private val responses = mutableListOf<() -> HttpTransportResponse>()

        fun enqueue(response: () -> HttpTransportResponse) {
            responses += response
        }

        override fun get(url: String, headers: Map<String, String>, maxBytes: Int): HttpTransportResponse {
            calls += Call(url, headers, maxBytes)
            val next = responses.removeFirstOrNull() ?: error("No queued response")
            return next()
        }
    }

    private val rawBase = GitHubLanguagePackRemote.GITHUB_RAW_BASE_URL

    private fun remote(
        transport: FakeTransport,
        listingUrl: String = GitHubLanguagePackRemote.GITHUB_TREE_URL,
        rawBaseUrl: String = rawBase,
    ) = GitHubLanguagePackRemote(
        transport = transport,
        userAgent = "FreeLift/test",
        now = { NOW },
        listingUrl = listingUrl,
        rawBaseUrl = rawBaseUrl,
    )

    private fun ok(body: String = listingJson()) = {
        HttpTransportResponse(200, emptyMap(), body.toByteArray(Charsets.UTF_8))
    }

    private fun response(
        status: Int,
        headers: Map<String, String> = emptyMap(),
        body: ByteArray = ByteArray(0),
    ) = {
        HttpTransportResponse(status, headers, body)
    }

    private fun blob(path: String, sha: String, size: Long): JSONObject = JSONObject()
        .put("path", path)
        .put("type", "blob")
        .put("sha", sha)
        .put("size", size)

    private fun listingJson(locale: String = "es"): String {
        val tree = JSONArray()
            .put(blob("language-pack/$locale/$locale.json", "a".repeat(40), 123))
        BUILT_IN_TEMPLATE_IDS.forEach { id ->
            tree.put(blob("language-pack/$locale/workout-template/$id.txt", "b".repeat(40), 45))
        }
        return JSONObject().put("truncated", false).put("tree", tree).toString()
    }

    private val templateEntries: List<RemoteTemplateEntry> =
        BUILT_IN_TEMPLATE_IDS.sorted().map { id ->
            RemoteTemplateEntry(id, "$id.txt", "b".repeat(40), 45)
        }

    private fun entry(
        locale: String = "es",
        fileName: String = "$locale.json",
        templates: List<RemoteTemplateEntry> = templateEntries,
    ) = RemotePackEntry(locale, fileName, "a".repeat(40), 123, templates)

    @Test
    fun `catalogue uses the fixed git tree api and parses entries`() {
        val transport = FakeTransport().apply { enqueue(ok(listingJson())) }
        val result = remote(transport).fetchCatalogue()
        assertTrue(result is RemoteResult.Success)
        val entries = (result as RemoteResult.Success).value
        assertEquals(listOf("es"), entries.map { it.locale })
        assertEquals(BUILT_IN_TEMPLATE_IDS.size, entries.single().templates.size)
        assertEquals(1, transport.calls.size)
        val call = transport.calls.single()
        assertEquals(GitHubLanguagePackRemote.GITHUB_TREE_URL, call.url)
        assertEquals("application/vnd.github+json", call.headers["Accept"])
        assertEquals("FreeLift/test", call.headers["User-Agent"])
        assertEquals("2022-11-28", call.headers["X-GitHub-Api-Version"])
        assertEquals(MAX_CATALOGUE_RESPONSE_BYTES, call.maxBytes)
    }

    @Test
    fun `download uses fixed raw urls for the pack and every template`() {
        val packBytes = """{"locale":"es"}""".toByteArray(Charsets.UTF_8)
        val templateBytes = BUILT_IN_TEMPLATE_IDS.associateWith { id -> "template $id".toByteArray(Charsets.UTF_8) }
        val transport = FakeTransport().apply {
            enqueue(response(200, body = packBytes))
            BUILT_IN_TEMPLATE_IDS.sorted().forEach { id ->
                enqueue(response(200, body = templateBytes.getValue(id)))
            }
        }
        val result = remote(transport).downloadPack(entry())
        assertTrue(result is RemoteResult.Success)
        val files = (result as RemoteResult.Success).value
        assertArrayEquals(packBytes, files.packBytes)
        assertEquals(BUILT_IN_TEMPLATE_IDS, files.templates.keys)
        BUILT_IN_TEMPLATE_IDS.forEach { id ->
            assertArrayEquals(templateBytes.getValue(id), files.templates.getValue(id))
        }

        assertEquals(1 + BUILT_IN_TEMPLATE_IDS.size, transport.calls.size)
        val packCall = transport.calls[0]
        assertEquals(rawBase + "es/es.json", packCall.url)
        assertEquals("application/json", packCall.headers["Accept"])
        assertEquals("FreeLift/test", packCall.headers["User-Agent"])
        assertEquals(MAX_REMOTE_PACK_BYTES, packCall.maxBytes)
        BUILT_IN_TEMPLATE_IDS.sorted().forEachIndexed { index, id ->
            val call = transport.calls[index + 1]
            assertEquals(rawBase + "es/workout-template/$id.txt", call.url)
            assertEquals("text/plain", call.headers["Accept"])
            assertEquals("FreeLift/test", call.headers["User-Agent"])
            assertEquals(MAX_REMOTE_TEMPLATE_BYTES, call.maxBytes)
        }
    }

    @Test
    fun `download rejects invalid entries before any network call`() {
        val transport = FakeTransport()
        val github = remote(transport)
        assertTrue(github.downloadPack(entry("es", "other.json")) is RemoteResult.InvalidResponse)
        assertTrue(github.downloadPack(entry("../es", "../es.json")) is RemoteResult.InvalidResponse)
        assertTrue(github.downloadPack(entry("KO", "KO.json")) is RemoteResult.InvalidResponse)
        assertTrue(
            github.downloadPack(entry(templates = templateEntries.drop(1))) is RemoteResult.InvalidResponse,
        )
        assertTrue(
            github.downloadPack(
                entry(templates = templateEntries + templateEntries.first()),
            ) is RemoteResult.InvalidResponse,
        )
        assertTrue(
            github.downloadPack(
                entry(
                    templates = templateEntries.mapIndexed { index, template ->
                        if (index == 0) template.copy(fileName = "other.txt") else template
                    },
                ),
            ) is RemoteResult.InvalidResponse,
        )
        assertTrue(transport.calls.isEmpty())
    }

    @Test
    fun `disallowed listing and raw base urls never touch the transport`() {
        val badListingUrls = listOf(
            "http://api.github.com/repos/studio-eaglestone/free-lift/git/trees/main?recursive=1",
            "https://evil.example/repos/studio-eaglestone/free-lift/git/trees/main?recursive=1",
            "https://api.github.com.evil.example/git/trees/main?recursive=1",
            "https://api.github.com:444/git/trees/main?recursive=1",
            "https://user@api.github.com/git/trees/main?recursive=1",
        )
        for (url in badListingUrls) {
            val transport = FakeTransport()
            assertEquals(RemoteResult.NetworkError, remote(transport, listingUrl = url).fetchCatalogue())
            assertTrue(transport.calls.isEmpty())
        }
        val badRawBases = listOf(
            "http://raw.githubusercontent.com/studio-eaglestone/free-lift/main/language-pack/",
            "https://evil.example/studio-eaglestone/free-lift/main/language-pack/",
            "https://raw.githubusercontent.com:444/studio-eaglestone/free-lift/main/language-pack/",
            "https://raw.githubusercontent.com@evil.example/language-pack/",
        )
        for (base in badRawBases) {
            val transport = FakeTransport()
            val result = remote(transport, rawBaseUrl = base).downloadPack(entry())
            assertTrue(result is RemoteResult.InvalidResponse)
            assertTrue(transport.calls.isEmpty())
        }
    }

    @Test
    fun `allowed https redirects are followed on github hosts`() {
        val nextUrl = "https://api.github.com/repos/studio-eaglestone/free-lift/git/trees/main?recursive=1&page=2"
        val transport = FakeTransport().apply {
            enqueue(response(302, mapOf("Location" to nextUrl)))
            enqueue(ok(listingJson()))
        }
        val result = remote(transport).fetchCatalogue()
        assertTrue(result is RemoteResult.Success)
        assertEquals(2, transport.calls.size)
        assertEquals(GitHubLanguagePackRemote.GITHUB_TREE_URL, transport.calls[0].url)
        assertEquals(nextUrl, transport.calls[1].url)
    }

    @Test
    fun `relative redirects resolve and stay on the allowlisted host`() {
        val transport = FakeTransport().apply {
            enqueue(
                response(
                    301,
                    mapOf("location" to "/repos/studio-eaglestone/free-lift/git/trees/main?recursive=1"),
                ),
            )
            enqueue(ok(listingJson()))
        }
        val result = remote(transport).fetchCatalogue()
        assertTrue(result is RemoteResult.Success)
        assertEquals(
            "https://api.github.com/repos/studio-eaglestone/free-lift/git/trees/main?recursive=1",
            transport.calls[1].url,
        )
    }

    @Test
    fun `redirects to disallowed hosts or cleartext are not followed`() {
        val badLocations = listOf(
            "https://evil.example/language-pack.json",
            "http://api.github.com/language-pack.json",
            "https://api.github.com:444/language-pack.json",
            "https://raw.githubusercontent.com.evil.example/language-pack.json",
            "//evil.example/language-pack.json",
        )
        for (location in badLocations) {
            val transport = FakeTransport().apply {
                enqueue(response(302, mapOf("Location" to location)))
                enqueue(ok(listingJson()))
            }
            assertEquals(RemoteResult.NetworkError, remote(transport).fetchCatalogue())
            assertEquals(1, transport.calls.size)
        }
    }

    @Test
    fun `redirect without location fails and redirect limit is enforced`() {
        val missing = FakeTransport().apply { enqueue(response(302)) }
        assertTrue(remote(missing).fetchCatalogue() is RemoteResult.InvalidResponse)
        assertEquals(1, missing.calls.size)

        val loop = FakeTransport().apply {
            repeat(4) {
                enqueue(response(302, mapOf("location" to GitHubLanguagePackRemote.GITHUB_TREE_URL)))
            }
        }
        val result = remote(loop).fetchCatalogue()
        assertEquals(RemoteResult.InvalidResponse("too many redirects"), result)
        assertEquals(4, loop.calls.size)
    }

    @Test
    fun `download follows an allowed raw redirect`() {
        val packBytes = """{"locale":"es"}""".toByteArray(Charsets.UTF_8)
        val transport = FakeTransport().apply {
            enqueue(
                response(
                    307,
                    mapOf("location" to "https://github.com/studio-eaglestone/free-lift/raw/refs/heads/main/language-pack/es/es.json"),
                ),
            )
            enqueue(response(200, body = packBytes))
            BUILT_IN_TEMPLATE_IDS.sorted().forEach { id ->
                enqueue(response(200, body = "template $id".toByteArray(Charsets.UTF_8)))
            }
        }
        val result = remote(transport).downloadPack(entry())
        assertTrue(result is RemoteResult.Success)
        assertArrayEquals(packBytes, (result as RemoteResult.Success).value.packBytes)
        assertEquals(2 + BUILT_IN_TEMPLATE_IDS.size, transport.calls.size)
        assertEquals(
            "https://github.com/studio-eaglestone/free-lift/raw/refs/heads/main/language-pack/es/es.json",
            transport.calls[1].url,
        )
    }

    @Test
    fun `403 is rate limited only when rate limit headers are present`() {
        val limited = FakeTransport().apply {
            enqueue(
                response(
                    403,
                    mapOf("x-ratelimit-remaining" to "0", "x-ratelimit-reset" to "1234"),
                ),
            )
        }
        assertEquals(RemoteResult.RateLimited(1_234_000L), remote(limited).fetchCatalogue())

        val secondary = FakeTransport().apply {
            enqueue(response(403, mapOf("retry-after" to "5")))
        }
        assertEquals(RemoteResult.RateLimited(NOW + 5_000L), remote(secondary).fetchCatalogue())

        val forbidden = FakeTransport().apply {
            enqueue(response(403, mapOf("x-ratelimit-reset" to "1234", "x-ratelimit-remaining" to "55")))
        }
        assertEquals(RemoteResult.NetworkError, remote(forbidden).fetchCatalogue())

        val plain = FakeTransport().apply { enqueue(response(403)) }
        assertEquals(RemoteResult.NetworkError, remote(plain).fetchCatalogue())
    }

    @Test
    fun `429 and rate limit headers map to retry times`() {
        val resetWins = FakeTransport().apply {
            enqueue(
                response(
                    429,
                    mapOf("x-ratelimit-reset" to "2000", "retry-after" to "5"),
                ),
            )
        }
        assertEquals(RemoteResult.RateLimited(2_000_000L), remote(resetWins).downloadPack(entry()))

        val retryAfter = FakeTransport().apply {
            enqueue(response(429, mapOf("retry-after" to "7")))
        }
        assertEquals(RemoteResult.RateLimited(NOW + 7_000L), remote(retryAfter).downloadPack(entry()))

        val noTime = FakeTransport().apply { enqueue(response(429)) }
        assertEquals(RemoteResult.RateLimited(null), remote(noTime).downloadPack(entry()))

        val serverError = FakeTransport().apply { enqueue(response(500)) }
        assertEquals(RemoteResult.NetworkError, remote(serverError).downloadPack(entry()))
        val notFound = FakeTransport().apply { enqueue(response(404)) }
        assertEquals(RemoteResult.NetworkError, remote(notFound).downloadPack(entry()))
    }

    @Test
    fun `oversized responses and transport failures map to errors`() {
        val tooLargeCatalogue = FakeTransport().apply {
            enqueue { throw ResponseTooLargeException() }
        }
        assertEquals(
            RemoteResult.InvalidResponse("catalogue response is too large"),
            remote(tooLargeCatalogue).fetchCatalogue(),
        )
        val tooLargePack = FakeTransport().apply {
            enqueue { throw ResponseTooLargeException() }
        }
        assertEquals(
            RemoteResult.InvalidResponse("pack is too large"),
            remote(tooLargePack).downloadPack(entry()),
        )

        val ioFailure = FakeTransport().apply { enqueue { throw IOException("offline") } }
        assertEquals(RemoteResult.NetworkError, remote(ioFailure).fetchCatalogue())
        val runtimeFailure = FakeTransport().apply { enqueue { throw IllegalStateException("bad") } }
        assertEquals(RemoteResult.NetworkError, remote(runtimeFailure).downloadPack(entry()))
    }

    @Test
    fun `template download failure or oversize fails the whole pack`() {
        val sortedIds = BUILT_IN_TEMPLATE_IDS.sorted()
        val network = FakeTransport().apply {
            enqueue(response(200, body = """{"locale":"es"}""".toByteArray(Charsets.UTF_8)))
            sortedIds.forEachIndexed { index, _ ->
                enqueue {
                    if (index == 2) throw IOException("offline")
                    HttpTransportResponse(200, emptyMap(), "template".toByteArray(Charsets.UTF_8))
                }
            }
        }
        assertEquals(RemoteResult.NetworkError, remote(network).downloadPack(entry()))
        assertEquals(4, network.calls.size)

        val oversized = FakeTransport().apply {
            enqueue(response(200, body = """{"locale":"es"}""".toByteArray(Charsets.UTF_8)))
            sortedIds.forEachIndexed { index, _ ->
                enqueue {
                    if (index == 1) throw ResponseTooLargeException()
                    HttpTransportResponse(200, emptyMap(), "template".toByteArray(Charsets.UTF_8))
                }
            }
        }
        assertEquals(
            RemoteResult.InvalidResponse("template is too large"),
            remote(oversized).downloadPack(entry()),
        )
        assertEquals(3, oversized.calls.size)
    }

    private companion object {
        const val NOW = 1_000_000L
    }
}
