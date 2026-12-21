package com.studioeaglestone.freelift.i18n

import com.studioeaglestone.freelift.core.BUILT_IN_TEMPLATE_IDS
import com.studioeaglestone.freelift.core.TestLanguagePacks
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguagePackManagerTest {

    private class FakeStore : LanguagePackStore {
        var storedCatalogue: StoredCatalogue = StoredCatalogue(emptyList(), null)
        val downloads = linkedMapOf<String, StoredDownload>()
        var failReplace = false
        var failSave = false
        var failDelete = false
        var failClear = false
        var replaceCalls = 0
        var clearCalls = 0

        override fun loadCatalogue(): StoredCatalogue = storedCatalogue

        override fun replaceCatalogue(entries: List<RemotePackEntry>, checkedAt: Long) {
            if (failReplace) throw IllegalStateException("replace failed")
            replaceCalls += 1
            storedCatalogue = StoredCatalogue(entries, checkedAt)
        }

        override fun loadDownloads(): List<StoredDownload> = downloads.values.toList()

        override fun saveDownload(download: StoredDownload) {
            if (failSave) throw IllegalStateException("save failed")
            downloads[download.locale] = download
        }

        override fun deleteDownload(locale: String) {
            if (failDelete) throw IllegalStateException("delete failed")
            downloads.remove(locale)
        }

        override fun clear() {
            if (failClear) throw IllegalStateException("clear failed")
            clearCalls += 1
            downloads.clear()
            storedCatalogue = StoredCatalogue(emptyList(), null)
        }
    }

    private class FakeRemote : LanguagePackRemote {
        var catalogueResult: RemoteResult<List<RemotePackEntry>> = RemoteResult.Success(emptyList())
        var downloadResult: RemoteResult<RemotePackFiles> = RemoteResult.NetworkError
        var fetchCalls = 0
        var downloadCalls = 0

        override fun fetchCatalogue(): RemoteResult<List<RemotePackEntry>> {
            fetchCalls += 1
            return catalogueResult
        }

        override fun downloadPack(entry: RemotePackEntry): RemoteResult<RemotePackFiles> {
            downloadCalls += 1
            return downloadResult
        }
    }

    private val bundled: Map<String, LanguagePack> = TestLanguagePacks.bundledPacks
    private val bundledTemplates: Map<String, Map<String, String>> = TestLanguagePacks.bundledTemplates
    private val englishTemplates: Map<String, String> = TestLanguagePacks.templates.getValue("en")

    private fun manager(
        store: LanguagePackStore,
        remote: LanguagePackRemote,
        clock: () -> Long = { 1000L },
    ): LanguagePackManager = LanguagePackManager(
        bundledPacks = bundled,
        store = store,
        remote = remote,
        clock = clock,
        bundledTemplates = bundledTemplates,
    )

    private fun packJson(
        locale: String = "es",
        name: String = "Español",
        squat: String = "Sentadilla",
    ): String =
        """{"locale":"$locale","name":"$name","strings":{"exercise.squat":"$squat"}}"""

    private fun templateFiles(
        overrides: Map<String, String> = emptyMap(),
    ): Map<String, ByteArray> =
        BUILT_IN_TEMPLATE_IDS.associateWith { id ->
            (overrides[id] ?: englishTemplates.getValue(id)).toByteArray(Charsets.UTF_8)
        }

    private fun templateListingsFor(files: Map<String, ByteArray>): List<RemoteTemplateEntry> =
        files.map { (id, bytes) ->
            RemoteTemplateEntry(id, "$id.txt", gitBlobSha1(bytes), bytes.size.toLong())
        }.sortedBy { it.templateId }

    private fun entry(
        locale: String = "es",
        json: String = packJson(locale),
        bytes: ByteArray = json.toByteArray(Charsets.UTF_8),
        templates: Map<String, ByteArray> = templateFiles(),
        sha: String = gitBlobSha1(bytes),
        size: Long = bytes.size.toLong(),
    ): RemotePackEntry = RemotePackEntry(
        locale = locale,
        fileName = "$locale.json",
        sha = sha,
        sizeBytes = size,
        templates = templateListingsFor(templates),
    )

    private fun files(
        json: String = packJson(),
        templates: Map<String, ByteArray> = templateFiles(),
        packBytes: ByteArray = json.toByteArray(Charsets.UTF_8),
    ): RemotePackFiles = RemotePackFiles(packBytes = packBytes, templates = templates)

    private fun storedFrom(
        locale: String,
        json: String,
        templates: Map<String, ByteArray> = templateFiles(),
        sha: String? = null,
        downloadedAt: Long = 100L,
    ): StoredDownload {
        val bytes = json.toByteArray(Charsets.UTF_8)
        return StoredDownload(
            locale = locale,
            fileName = "$locale.json",
            sha = sha ?: gitBlobSha1(bytes),
            sizeBytes = bytes.size.toLong(),
            json = json,
            downloadedAt = downloadedAt,
            templates = templates.mapValues { (id, templateBytes) ->
                StoredTemplate(
                    templateId = id,
                    fileName = "$id.txt",
                    sha = gitBlobSha1(templateBytes),
                    sizeBytes = templateBytes.size.toLong(),
                    text = String(templateBytes, Charsets.UTF_8),
                )
            },
        )
    }

    private fun stored(
        locale: String = "es",
        name: String = "Español",
        squat: String = "Sentadilla",
        sha: String? = null,
        downloadedAt: Long = 100L,
    ): StoredDownload = storedFrom(
        locale = locale,
        json = packJson(locale, name, squat),
        sha = sha,
        downloadedAt = downloadedAt,
    )

    @Test
    fun `init merges bundled and valid downloads and drops invalid rows`() {
        val broken = "{broken"
        val store = FakeStore().apply {
            downloads["es"] = stored()
            downloads["ko"] = stored(locale = "ko", name = "한국어", squat = "스쿼트")
            downloads["fr"] = storedFrom("fr", packJson(locale = "fr", name = "Français", squat = "Squat"))
                .copy(
                    json = broken,
                    sizeBytes = 7,
                    sha = gitBlobSha1(broken.toByteArray()),
                )
        }
        val manager = manager(store, FakeRemote(), clock = { 1000L })
        val state = manager.state.value
        assertTrue(state.packs.containsKey("es"))
        assertFalse(state.packs.containsKey("fr"))
        assertEquals(bundled.getValue("ko").name, state.packs.getValue("ko").name)
        assertEquals("squat", state.exerciseCatalog.find("Sentadilla")?.id)
        assertEquals(setOf("es"), store.downloads.keys)
        assertEquals(setOf("es"), state.downloads.keys)
        assertEquals(BUILT_IN_TEMPLATE_IDS.size, state.downloads.getValue("es").templates.size)
        assertEquals(setOf("en", "ko", "es"), state.templates.keys)
        assertEquals(englishTemplates.getValue("base-5x5"), state.templates.getValue("es").getValue("base-5x5"))
        assertTrue(state.templates.containsKey("ko"))
    }

    @Test
    fun `init drops stored rows with mismatched locale or conflicting names`() {
        val mismatch = stored(locale = "es").copy(locale = "fr")
        val mismatchStore = FakeStore().apply { downloads["fr"] = mismatch }
        val mismatchManager = manager(mismatchStore, FakeRemote())
        assertTrue(mismatchStore.downloads.isEmpty())
        assertFalse(mismatchManager.state.value.packs.containsKey("fr"))

        val conflictJson = packJson(locale = "fr", name = "Français", squat = "Sentadilla")
            .replace("exercise.squat", "exercise.bench")
        val conflictStore = FakeStore().apply {
            downloads["es"] = stored()
            downloads["fr"] = storedFrom("fr", conflictJson)
        }
        val conflictManager = manager(conflictStore, FakeRemote())
        assertEquals(setOf("es"), conflictStore.downloads.keys)
        assertTrue(conflictManager.state.value.packs.containsKey("es"))
        assertFalse(conflictManager.state.value.packs.containsKey("fr"))
    }

    @Test
    fun `init drops stored downloads with invalid templates`() {
        val missingTemplateStore = FakeStore().apply {
            downloads["es"] = storedFrom("es", packJson(), templates = templateFiles() - "base-5x5")
        }
        val missingManager = manager(missingTemplateStore, FakeRemote())
        assertTrue(missingTemplateStore.downloads.isEmpty())
        assertTrue(missingManager.state.value.packs.keys.none { it == "es" })
        assertFalse(missingManager.state.value.templates.containsKey("es"))

        val koreanTemplate = templateFiles(
            mapOf(
                "base-5x5" to englishTemplates.getValue("base-5x5")
                    .replace("name: Base 5×5", "name: 기본 5×5"),
            ),
        )
        val koreanStore = FakeStore().apply {
            downloads["es"] = storedFrom("es", packJson(), templates = koreanTemplate)
        }
        manager(koreanStore, FakeRemote())
        assertTrue(koreanStore.downloads.isEmpty())
    }

    @Test
    fun `download rejects names that conflict with another downloaded pack`() = runBlocking {
        val store = FakeStore()
        val remote = FakeRemote()
        val esEntry = entry("es")
        val frJson = """{"locale":"fr","name":"Français","strings":{"exercise.bench":"Sentadilla"}}"""
        val frEntry = entry("fr", json = frJson)
        remote.catalogueResult = RemoteResult.Success(listOf(esEntry, frEntry))
        val manager = manager(store, remote, clock = { 7000L })
        manager.refreshCatalogue()

        remote.downloadResult = RemoteResult.Success(files(packJson()))
        assertEquals(DownloadOutcome.Success, manager.downloadPack("es"))
        remote.downloadResult = RemoteResult.Success(files(frJson))
        assertEquals(DownloadOutcome.Failed(PackOperationError.INVALID_PACK), manager.downloadPack("fr"))
        assertEquals(setOf("es"), store.downloads.keys)
        assertFalse(manager.state.value.packs.containsKey("fr"))
        assertEquals("squat", manager.state.value.exerciseCatalog.find("Sentadilla")?.id)
    }

    @Test
    fun `refresh catalogue updates cache and counts new remote locales`() = runBlocking {
        val store = FakeStore()
        val remote = FakeRemote()
        val esEntry = entry("es")
        val koEntry = RemotePackEntry("ko", "ko.json", "a".repeat(40), 10)
        remote.catalogueResult = RemoteResult.Success(listOf(esEntry, koEntry))
        val manager = manager(store, remote, clock = { 5000L })

        val first = manager.refreshCatalogue()
        assertEquals(CatalogueOutcome.Updated(1), first)
        assertEquals(1, remote.fetchCalls)
        assertEquals(1, store.replaceCalls)
        assertEquals(5000L, manager.state.value.lastCheckedAt)
        assertEquals(listOf(esEntry, koEntry), manager.state.value.catalogue)
        assertEquals(5000L, store.storedCatalogue.lastCheckedAt)
        assertEquals(listOf(esEntry, koEntry), store.storedCatalogue.entries)

        val second = manager.refreshCatalogue()
        assertEquals(CatalogueOutcome.Updated(0), second)
        assertEquals(2, store.replaceCalls)
    }

    @Test
    fun `refresh failures keep previous catalogue and timestamp`() = runBlocking {
        val esEntry = entry("es")
        val store = FakeStore().apply {
            storedCatalogue = StoredCatalogue(listOf(esEntry), 111L)
        }
        val remote = FakeRemote()
        val manager = manager(store, remote, clock = { 5000L })

        remote.catalogueResult = RemoteResult.RateLimited(9000L)
        assertEquals(CatalogueOutcome.Failed(PackOperationError.RATE_LIMITED, 9000L), manager.refreshCatalogue())
        assertEquals(111L, manager.state.value.lastCheckedAt)
        assertEquals(listOf(esEntry), manager.state.value.catalogue)

        remote.catalogueResult = RemoteResult.NetworkError
        assertEquals(CatalogueOutcome.Failed(PackOperationError.NETWORK), manager.refreshCatalogue())
        remote.catalogueResult = RemoteResult.InvalidResponse("bad")
        assertEquals(CatalogueOutcome.Failed(PackOperationError.NETWORK), manager.refreshCatalogue())

        store.failReplace = true
        remote.catalogueResult = RemoteResult.Success(emptyList())
        assertEquals(CatalogueOutcome.Failed(PackOperationError.STORAGE), manager.refreshCatalogue())
        assertEquals(111L, manager.state.value.lastCheckedAt)
        assertEquals(listOf(esEntry), manager.state.value.catalogue)
        assertEquals(0, store.replaceCalls)
    }

    @Test
    fun `download validates saves and activates a remote pack with templates`() = runBlocking {
        val store = FakeStore()
        val remote = FakeRemote()
        val esEntry = entry("es")
        remote.catalogueResult = RemoteResult.Success(listOf(esEntry))
        remote.downloadResult = RemoteResult.Success(files(packJson()))
        val manager = manager(store, remote, clock = { 7000L })
        manager.refreshCatalogue()

        val outcome = manager.downloadPack("es")
        assertEquals(DownloadOutcome.Success, outcome)
        assertEquals(1, remote.downloadCalls)
        val saved = store.downloads.getValue("es")
        assertEquals(esEntry.sha, saved.sha)
        assertEquals(packJson().toByteArray().size.toLong(), saved.sizeBytes)
        assertEquals(7000L, saved.downloadedAt)
        assertEquals(packJson(), saved.json)
        assertEquals(BUILT_IN_TEMPLATE_IDS, saved.templates.keys)
        assertEquals(
            englishTemplates.getValue("base-5x5"),
            saved.templates.getValue("base-5x5").text,
        )
        val state = manager.state.value
        assertEquals("Español", state.packs.getValue("es").name)
        assertEquals("squat", state.exerciseCatalog.find("Sentadilla")?.id)
        assertEquals(LanguageOptionStatus.DOWNLOADED, buildLanguageOptions(state).first { it.locale == "es" }.status)
        assertEquals(BUILT_IN_TEMPLATE_IDS.size, state.templates.getValue("es").size)
        val strings = AppStrings(state.packs, state.packs.getValue("es"))
        assertEquals("FreeLift", strings["app_name"])
        assertEquals("Sentadilla", strings["exercise.squat"])
    }

    @Test
    fun `download rejects bundled unlisted and mismatched packs without saving`() = runBlocking {
        val store = FakeStore()
        val remote = FakeRemote()
        val listing = entry("es").copy(sha = "0".repeat(40))
        remote.catalogueResult = RemoteResult.Success(listOf(listing))
        remote.downloadResult = RemoteResult.Success(files(packJson()))
        val manager = manager(store, remote, clock = { 7000L })
        manager.refreshCatalogue()

        assertEquals(DownloadOutcome.Failed(PackOperationError.INVALID_PACK), manager.downloadPack("es"))
        assertEquals(1, remote.downloadCalls)
        assertEquals(0, store.downloads.size)
        assertFalse(manager.state.value.packs.containsKey("es"))
        assertFalse(manager.state.value.templates.containsKey("es"))

        assertEquals(DownloadOutcome.Failed(PackOperationError.INVALID_PACK), manager.downloadPack("ko"))
        assertEquals(DownloadOutcome.Failed(PackOperationError.INVALID_PACK), manager.downloadPack("fr"))
        assertEquals(1, remote.downloadCalls)
    }

    @Test
    fun `download errors from remote and storage keep old state`() = runBlocking {
        val store = FakeStore()
        val remote = FakeRemote()
        val esEntry = entry("es")
        remote.catalogueResult = RemoteResult.Success(listOf(esEntry))
        val manager = manager(store, remote, clock = { 7000L })
        manager.refreshCatalogue()

        remote.downloadResult = RemoteResult.RateLimited(8800L)
        assertEquals(
            DownloadOutcome.Failed(PackOperationError.RATE_LIMITED, 8800L),
            manager.downloadPack("es"),
        )
        remote.downloadResult = RemoteResult.NetworkError
        assertEquals(DownloadOutcome.Failed(PackOperationError.NETWORK), manager.downloadPack("es"))
        remote.downloadResult = RemoteResult.InvalidResponse("bad")
        assertEquals(DownloadOutcome.Failed(PackOperationError.INVALID_PACK), manager.downloadPack("es"))

        store.failSave = true
        remote.downloadResult = RemoteResult.Success(files(packJson()))
        assertEquals(DownloadOutcome.Failed(PackOperationError.STORAGE), manager.downloadPack("es"))
        assertFalse(manager.state.value.packs.containsKey("es"))
        assertTrue(store.downloads.isEmpty())
    }

    @Test
    fun `update replaces pack and templates only after validation succeeds`() = runBlocking {
        val oldStored = stored(name = "Español", squat = "Sentadilla", downloadedAt = 100L)
        val store = FakeStore().apply { downloads["es"] = oldStored }
        val remote = FakeRemote()
        val newJson = packJson(name = "Español nuevo", squat = "Sentadilla nueva")
        val newBytes = newJson.toByteArray(Charsets.UTF_8)
        val newEntry = entry("es", json = newJson, bytes = newBytes)
        remote.catalogueResult = RemoteResult.Success(listOf(newEntry))
        val manager = manager(store, remote, clock = { 8000L })
        manager.refreshCatalogue()

        var option = buildLanguageOptions(manager.state.value).first { it.locale == "es" }
        assertEquals(LanguageOptionStatus.UPDATE_AVAILABLE, option.status)

        val tampered = newBytes.copyOf().also { it[it.lastIndex] = ' '.code.toByte() }
        remote.downloadResult = RemoteResult.Success(files(packBytes = tampered))
        assertEquals(DownloadOutcome.Failed(PackOperationError.INVALID_PACK), manager.downloadPack("es"))
        assertEquals("squat", manager.state.value.exerciseCatalog.find("Sentadilla")?.id)
        assertNull(manager.state.value.exerciseCatalog.find("Sentadilla nueva"))
        assertEquals("Español", manager.state.value.packs.getValue("es").name)
        assertEquals(oldStored, store.downloads.getValue("es"))

        remote.downloadResult = RemoteResult.Success(files(newJson))
        assertEquals(DownloadOutcome.Success, manager.downloadPack("es"))
        assertEquals("Español nuevo", manager.state.value.packs.getValue("es").name)
        assertEquals("squat", manager.state.value.exerciseCatalog.find("Sentadilla nueva")?.id)
        assertEquals(newEntry.sha, store.downloads.getValue("es").sha)
        assertEquals(8000L, store.downloads.getValue("es").downloadedAt)
        option = buildLanguageOptions(manager.state.value).first { it.locale == "es" }
        assertEquals(LanguageOptionStatus.DOWNLOADED, option.status)

        val updatedTemplates = templateFiles(
            mapOf(
                "base-5x5" to englishTemplates.getValue("base-5x5")
                    .replace("name: Base 5×5", "name: Base 5×5 Nuevo"),
            ),
        )
        val templateEntry = entry("es", json = newJson, templates = updatedTemplates)
        remote.catalogueResult = RemoteResult.Success(listOf(templateEntry))
        manager.refreshCatalogue()
        option = buildLanguageOptions(manager.state.value).first { it.locale == "es" }
        assertEquals(LanguageOptionStatus.UPDATE_AVAILABLE, option.status)

        remote.downloadResult = RemoteResult.Success(files(newJson, updatedTemplates))
        assertEquals(DownloadOutcome.Success, manager.downloadPack("es"))
        assertTrue(
            manager.state.value.templates.getValue("es").getValue("base-5x5").contains("Base 5×5 Nuevo"),
        )
        assertEquals(
            templateEntry.templates.first { it.templateId == "base-5x5" }.sha,
            store.downloads.getValue("es").templates.getValue("base-5x5").sha,
        )
        option = buildLanguageOptions(manager.state.value).first { it.locale == "es" }
        assertEquals(LanguageOptionStatus.DOWNLOADED, option.status)
    }

    @Test
    fun `template update with structure drift is rejected and keeps old state`() = runBlocking {
        val oldStored = stored(name = "Español", squat = "Sentadilla", downloadedAt = 100L)
        val store = FakeStore().apply { downloads["es"] = oldStored }
        val remote = FakeRemote()
        val newJson = packJson(name = "Español nuevo", squat = "Sentadilla nueva")
        val badTemplates = templateFiles(
            mapOf(
                "base-5x5" to englishTemplates.getValue("base-5x5")
                    .replaceFirst("squat / 5x5 / 20kg", "squat / 5x5 / 25kg"),
            ),
        )
        val badEntry = entry("es", json = newJson, templates = badTemplates)
        remote.catalogueResult = RemoteResult.Success(listOf(badEntry))
        val manager = manager(store, remote, clock = { 8000L })
        manager.refreshCatalogue()
        assertEquals(
            LanguageOptionStatus.UPDATE_AVAILABLE,
            buildLanguageOptions(manager.state.value).first { it.locale == "es" }.status,
        )

        remote.downloadResult = RemoteResult.Success(files(newJson, badTemplates))
        assertEquals(DownloadOutcome.Failed(PackOperationError.INVALID_PACK), manager.downloadPack("es"))
        assertEquals("Español", manager.state.value.packs.getValue("es").name)
        assertNull(manager.state.value.exerciseCatalog.find("Sentadilla nueva"))
        assertEquals(englishTemplates.getValue("base-5x5"), manager.state.value.templates.getValue("es").getValue("base-5x5"))
        assertEquals(oldStored, store.downloads.getValue("es"))
    }

    @Test
    fun `removing a downloaded pack restores catalogue status and drops templates`() = runBlocking {
        val esEntry = entry("es")
        val store = FakeStore().apply { downloads["es"] = stored() }
        val remote = FakeRemote().apply {
            catalogueResult = RemoteResult.Success(listOf(esEntry))
            downloadResult = RemoteResult.Success(files(packJson()))
        }
        val manager = manager(store, remote, clock = { 7000L })
        manager.refreshCatalogue()

        assertFalse(manager.removeDownloaded("ko"))
        assertFalse(manager.removeDownloaded("fr"))
        assertTrue(manager.removeDownloaded("es"))
        assertTrue(store.downloads.isEmpty())
        assertFalse(manager.state.value.packs.containsKey("es"))
        assertFalse(manager.state.value.templates.containsKey("es"))
        assertNull(manager.state.value.exerciseCatalog.find("Sentadilla"))
        assertEquals(
            LanguageOptionStatus.NOT_DOWNLOADED,
            buildLanguageOptions(manager.state.value).first { it.locale == "es" }.status,
        )

        store.failDelete = true
        assertEquals(DownloadOutcome.Success, manager.downloadPack("es"))
        assertFalse(manager.removeDownloaded("es"))
        assertTrue(manager.state.value.packs.containsKey("es"))
        assertNotNull(manager.state.value.templates["es"])
    }

    @Test
    fun `clearAll removes downloads catalogue metadata and restores bundled state`() = runBlocking {
        val esEntry = entry("es")
        val store = FakeStore().apply { downloads["es"] = stored() }
        val remote = FakeRemote().apply {
            catalogueResult = RemoteResult.Success(listOf(esEntry))
            downloadResult = RemoteResult.Success(files(packJson()))
        }
        val manager = manager(store, remote, clock = { 7000L })
        manager.refreshCatalogue()
        assertEquals(DownloadOutcome.Success, manager.downloadPack("es"))
        assertTrue(manager.state.value.packs.containsKey("es"))
        assertTrue(manager.state.value.catalogue.isNotEmpty())
        assertNotNull(manager.state.value.lastCheckedAt)

        assertTrue(manager.clearAll())
        assertEquals(1, store.clearCalls)
        assertTrue(store.downloads.isEmpty())
        assertTrue(store.storedCatalogue.entries.isEmpty())
        assertNull(store.storedCatalogue.lastCheckedAt)
        assertEquals(bundled.keys, manager.state.value.packs.keys)
        assertEquals(bundledTemplates.keys, manager.state.value.templates.keys)
        assertTrue(manager.state.value.catalogue.isEmpty())
        assertTrue(manager.state.value.downloads.isEmpty())
        assertNull(manager.state.value.lastCheckedAt)
        assertNull(manager.state.value.exerciseCatalog.find("Sentadilla"))

        store.failClear = true
        assertFalse(manager.clearAll())
    }
}
