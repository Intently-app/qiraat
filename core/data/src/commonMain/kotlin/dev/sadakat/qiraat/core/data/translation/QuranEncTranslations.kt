package dev.sadakat.qiraat.core.data.translation

import dev.sadakat.qiraat.core.data.logInfo
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.TranslatedAyah
import dev.sadakat.qiraat.core.domain.model.TranslationPack
import dev.sadakat.qiraat.core.domain.model.TranslationPacks
import dev.sadakat.qiraat.core.domain.model.TranslationSource
import dev.sadakat.qiraat.core.domain.repository.PackState
import dev.sadakat.qiraat.core.domain.repository.Translations
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.IOException
import okio.Path

/**
 * The translations of QuranEnc.com, fetched surah by surah from its public API and kept as it sent them, so
 * the text stays exactly the publisher's.
 *
 * On disk: `<directory>/<key>/<version>/<surah>.json`, and `<key>/version` naming the version that is whole.
 * A download writes its surahs beside the version in use and names it last, so one that stops half way
 * neither replaces what is readable nor starts over.
 */
class QuranEncTranslations(
    private val http: HttpText,
    private val files: FileSystem,
    private val directory: Path,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
) : Translations {

    private val _states = MutableStateFlow(
        TranslationPacks.all.mapNotNull { pack ->
            versionHere(pack.key)?.let { pack.key to PackState.Downloaded(it) }
        }.toMap<String, PackState>(),
    )
    override val states: StateFlow<Map<String, PackState>> = _states.asStateFlow()

    /** Used on the main thread only, as [download] and [remove] are. */
    private val jobs = HashMap<String, Job>()

    override fun download(pack: TranslationPack) {
        if (jobs[pack.key]?.isActive == true) return
        set(pack.key, PackState.Downloading(0, QuranMeta.SURAH_COUNT))
        jobs[pack.key] = scope.launch {
            val state = try {
                PackState.Downloaded(withContext(io) { fetch(pack) })
            } catch (e: IOException) {
                logInfo(TAG, "Could not download ${pack.key}", e)
                failed(pack.key)
            } catch (e: IllegalArgumentException) {
                logInfo(TAG, "Unexpected answer for ${pack.key}", e)
                failed(pack.key)
            }
            set(pack.key, state)
        }
    }

    /** What was here before a failed update is still here. */
    private fun failed(key: String): PackState =
        versionHere(key)?.let { PackState.Downloaded(it, hasUpdate = true) } ?: PackState.Failed

    /** Brings the current version of [pack] and returns it. */
    private suspend fun fetch(pack: TranslationPack): String {
        val key = pack.key
        val version = retrying { QuranEncParser.versions(http.get(LIST_URL)) }[key]
            ?: throw IOException("$key is no longer published")
        val folder = directory / key / version
        files.createDirectories(folder)
        val turns = Semaphore(AT_ONCE)
        val done = MutableStateFlow(0)
        coroutineScope {
            (1..QuranMeta.SURAH_COUNT).map { surah ->
                async {
                    turns.withPermit {
                        if (!files.exists(
                                folder / fileName(surah),
                            )
                        ) {
                            fetchSurah(TranslationSource(pack, version), surah, folder)
                        }
                    }
                    done.update { it + 1 }
                    set(key, PackState.Downloading(done.value, QuranMeta.SURAH_COUNT))
                }
            }.awaitAll()
        }
        replace(directory / key / VERSION_FILE, version)
        // The older versions, now that this one is whole.
        files.list(directory / key).filter { it.name != version && it.name != VERSION_FILE }
            .forEach { files.deleteRecursively(it) }
        return version
    }

    private suspend fun fetchSurah(source: TranslationSource, surah: Int, folder: Path) = retrying {
        val answer = http.get("$SURAH_URL/${source.pack.key}/$surah")
        // Read once here, so that nothing but a whole surah is ever kept.
        QuranEncParser.ayahs(answer, surah, source)
        replace(folder / fileName(surah), answer)
    }

    /** Whole or not at all, also when the app is killed while writing. */
    private fun replace(path: Path, text: String) {
        val part = path.parent!! / "${path.name}.part"
        files.write(part) { writeUtf8(text) }
        files.atomicMove(part, path)
    }

    /** The service now and then turns a request away; a moment later it answers. */
    private suspend fun <T> retrying(ask: suspend () -> T): T {
        repeat(RETRIES) { attempt ->
            try {
                return ask()
            } catch (_: IOException) {
                delay(RETRY_AFTER_MS * (attempt + 1))
            }
        }
        return ask()
    }

    override suspend fun remove(pack: TranslationPack) {
        jobs.remove(pack.key)?.cancelAndJoin()
        withContext(io) { files.deleteRecursively(directory / pack.key) }
        _states.update { it - pack.key }
    }

    override suspend fun checkForUpdates() {
        if (states.value.values.none { it is PackState.Downloaded }) return
        val current = try {
            withContext(io) { QuranEncParser.versions(http.get(LIST_URL)) }
        } catch (e: IOException) {
            logInfo(TAG, "Could not check for updates", e)
            return
        } catch (e: IllegalArgumentException) {
            logInfo(TAG, "Unexpected list of translations", e)
            return
        }
        _states.update { states ->
            states.mapValues { (key, state) ->
                val newest = current[key]
                if (state is PackState.Downloaded && newest != null) {
                    state.copy(hasUpdate = newest != state.version)
                } else {
                    state
                }
            }
        }
    }

    override suspend fun ayahs(key: String, surah: Int): List<TranslatedAyah>? = withContext(io) {
        val pack = TranslationPacks.of(key) ?: return@withContext null
        val version = versionHere(key) ?: return@withContext null
        try {
            val file = files.read(directory / key / version / fileName(surah)) { readUtf8() }
            QuranEncParser.ayahs(file, surah, TranslationSource(pack, version))
        } catch (e: IOException) {
            logInfo(TAG, "Could not read $key, surah $surah", e)
            null
        } catch (e: IllegalArgumentException) {
            logInfo(TAG, "Damaged file of $key, surah $surah", e)
            null
        }
    }

    private fun versionHere(key: String): String? = try {
        files.read(directory / key / VERSION_FILE) { readUtf8() }.takeIf { it.isNotBlank() }
    } catch (_: IOException) {
        null
    }

    private fun set(key: String, state: PackState) = _states.update { it + (key to state) }

    private fun fileName(surah: Int) = "$surah.json"

    private companion object {
        const val TAG = "Translations"
        const val LIST_URL = "https://quranenc.com/api/v1/translations/list"
        const val SURAH_URL = "https://quranenc.com/api/v1/translation/sura"
        const val VERSION_FILE = "version"

        /** Requests at a time: quick, and gentle on a free service. */
        const val AT_ONCE = 4
        const val RETRIES = 2
        const val RETRY_AFTER_MS = 1_500L
    }
}
