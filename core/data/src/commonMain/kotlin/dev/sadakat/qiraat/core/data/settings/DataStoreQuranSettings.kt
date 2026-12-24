package dev.sadakat.qiraat.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.sadakat.qiraat.core.domain.hifz.HifzPlan
import dev.sadakat.qiraat.core.domain.khatm.KhatmPlan
import dev.sadakat.qiraat.core.domain.model.ArabicReciter
import dev.sadakat.qiraat.core.domain.model.ArabicTextSize
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.BanglaVoice
import dev.sadakat.qiraat.core.domain.model.ReadingPrefs
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.ThemeMode
import dev.sadakat.qiraat.core.domain.model.UiStyle
import dev.sadakat.qiraat.core.domain.model.WordByWord
import dev.sadakat.qiraat.core.domain.player.PlaybackSpeed
import dev.sadakat.qiraat.core.domain.rating.RatingMemory
import dev.sadakat.qiraat.core.domain.reels.ReelQueue
import dev.sadakat.qiraat.core.domain.reels.ReelsPrefs
import dev.sadakat.qiraat.core.domain.repository.LastPosition
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * [QuranSettings] in a Preferences DataStore named "quran_settings". Each platform hands in the
 * store for that file (Android: the Context delegate; iOS: a store under Application Support), so
 * the stored keys and the file name are the same everywhere.
 */
@Suppress("TooManyFunctions") // One setter per setting.
class DataStoreQuranSettings(store: DataStore<Preferences>) : QuranSettings {

    private val dataStore = BackgroundDataStore(store)

    override val mode: Flow<RecitationMode> =
        dataStore.data.map { preferences ->
            preferences[MODE]?.toMode() ?: DEFAULT_MODE
        }

    override suspend fun setMode(mode: RecitationMode) {
        dataStore.edit { it[MODE] = mode.name }
    }

    override val banglaVoice: Flow<BanglaVoice> =
        dataStore.data.map { preferences ->
            preferences[BANGLA_VOICE]?.let { BanglaVoice.fromCode(it) } ?: BanglaVoice.DEFAULT
        }

    override suspend fun setBanglaVoice(voice: BanglaVoice) {
        dataStore.edit { it[BANGLA_VOICE] = voice.code }
    }

    override val arabicReciter: Flow<ArabicReciter> =
        dataStore.data.map { preferences ->
            preferences[ARABIC_RECITER]?.let { ArabicReciter.fromCode(it) } ?: ArabicReciter.DEFAULT
        }

    override suspend fun setArabicReciter(reciter: ArabicReciter) {
        dataStore.edit { it[ARABIC_RECITER] = reciter.code }
    }

    override val lastPosition: Flow<LastPosition?> =
        dataStore.data.map { preferences ->
            val surah = preferences[LAST_SURAH] ?: return@map null
            val ayah = preferences[LAST_AYAH] ?: return@map null
            LastPosition(AyahRef(surah, ayah), preferences[LAST_MODE]?.toMode() ?: DEFAULT_MODE)
        }

    override suspend fun saveLastPosition(position: LastPosition) {
        dataStore.edit {
            it[LAST_SURAH] = position.ref.surah
            it[LAST_AYAH] = position.ref.ayah
            it[LAST_MODE] = position.mode.name
        }
    }

    override val readingPrefs: Flow<ReadingPrefs> =
        dataStore.data.map { it.readingPrefs() }

    override suspend fun updateReadingPrefs(transform: (ReadingPrefs) -> ReadingPrefs) {
        dataStore.edit { preferences ->
            val prefs = transform(preferences.readingPrefs())
            preferences[ARABIC_TEXT_SIZE] = prefs.arabicTextSize.name
            preferences[SHOW_TRANSLATION] = prefs.showTranslation
            preferences[FOLLOW_ALONG] = prefs.followAlong
            preferences[WORD_BY_WORD] = prefs.wordByWord.name
            preferences[TAJWEED] = prefs.tajweed
            preferences[THEME_MODE] = prefs.themeMode.name
            preferences[DYNAMIC_COLOR] = prefs.dynamicColor
            preferences[UI_STYLE] = prefs.uiStyle.name
            preferences[REDUCE_MOTION] = prefs.reduceMotion
        }
    }

    override val playbackSpeed: Flow<PlaybackSpeed> =
        dataStore.data.map { preferences ->
            preferences[PLAYBACK_SPEED]?.let { enumOrNull<PlaybackSpeed>(it) } ?: PlaybackSpeed.X1
        }

    override suspend fun setPlaybackSpeed(speed: PlaybackSpeed) {
        dataStore.edit { it[PLAYBACK_SPEED] = speed.name }
    }

    override val playOn: Flow<Boolean> = dataStore.data.map { it[PLAY_ON] ?: true }

    override suspend fun setPlayOn(on: Boolean) {
        dataStore.edit { it[PLAY_ON] = on }
    }

    // Never set: a new install has no settings at all, while someone updating from a version
    // without onboarding has some, and keeps the app as they had it.
    override val onboardingDone: Flow<Boolean> =
        dataStore.data.map { preferences ->
            preferences[ONBOARDING_DONE] ?: preferences.asMap().isNotEmpty()
        }

    override suspend fun setOnboardingDone(done: Boolean) {
        dataStore.edit { it[ONBOARDING_DONE] = done }
    }

    override val reelQueue: Flow<ReelQueue?> =
        dataStore.data.map { preferences -> preferences[REEL_QUEUE]?.let(ReelQueue::decode) }

    override suspend fun saveReelQueue(queue: ReelQueue) {
        dataStore.edit { it[REEL_QUEUE] = queue.encode() }
    }

    override val reelsPrefs: Flow<ReelsPrefs> =
        dataStore.data.map { it.reelsPrefs() }

    override suspend fun updateReelsPrefs(transform: (ReelsPrefs) -> ReelsPrefs) {
        dataStore.edit { preferences ->
            val prefs = transform(preferences.reelsPrefs())
            preferences[REELS_LOOP] = prefs.loop
            preferences[REELS_HINT_SEEN] = prefs.hintSeen
        }
    }

    override val khatmPlan: Flow<KhatmPlan?> =
        dataStore.data.map { it[KHATM_PLAN] }.distinctUntilChanged().map { plan -> plan?.let(KhatmPlan::decode) }

    override suspend fun setKhatmPlan(plan: KhatmPlan?) {
        dataStore.edit { if (plan == null) it.remove(KHATM_PLAN) else it[KHATM_PLAN] = plan.encode() }
    }

    override val hifzPlan: Flow<HifzPlan?> =
        dataStore.data.map { it[HIFZ_PLAN] }.distinctUntilChanged().map { plan -> plan?.let(HifzPlan::decode) }

    override suspend fun updateHifzPlan(transform: (HifzPlan?) -> HifzPlan?) {
        dataStore.edit { preferences ->
            val plan = transform(preferences[HIFZ_PLAN]?.let(HifzPlan::decode))
            if (plan == null) preferences.remove(HIFZ_PLAN) else preferences[HIFZ_PLAN] = plan.encode()
        }
    }

    override val translation: Flow<String?> = dataStore.data.map { it[TRANSLATION] }.distinctUntilChanged()

    override suspend fun setTranslation(key: String?) {
        dataStore.edit { if (key == null) it.remove(TRANSLATION) else it[TRANSLATION] = key }
    }

    override val ratingMemory: Flow<RatingMemory> =
        dataStore.data.map { it.ratingMemory() }

    override suspend fun updateRatingMemory(transform: (RatingMemory) -> RatingMemory) {
        dataStore.edit { preferences ->
            val memory = transform(preferences.ratingMemory())
            preferences[RATING_DAYS_USED] = memory.daysUsed
            memory.lastDayAtMs?.let { preferences[RATING_LAST_DAY] = it }
            memory.lastAskedAtMs?.let { preferences[RATING_LAST_ASKED] = it }
        }
    }

    private fun Preferences.ratingMemory() = RatingMemory(
        daysUsed = this[RATING_DAYS_USED] ?: 0,
        lastDayAtMs = this[RATING_LAST_DAY],
        lastAskedAtMs = this[RATING_LAST_ASKED],
    )

    private fun Preferences.reelsPrefs(): ReelsPrefs {
        val defaults = ReelsPrefs()
        return ReelsPrefs(
            loop = this[REELS_LOOP] ?: defaults.loop,
            hintSeen = this[REELS_HINT_SEEN] ?: defaults.hintSeen,
        )
    }

    private fun Preferences.readingPrefs(): ReadingPrefs {
        val defaults = ReadingPrefs()
        return ReadingPrefs(
            arabicTextSize = this[ARABIC_TEXT_SIZE]?.let { enumOrNull<ArabicTextSize>(it) } ?: defaults.arabicTextSize,
            showTranslation = this[SHOW_TRANSLATION] ?: defaults.showTranslation,
            followAlong = this[FOLLOW_ALONG] ?: defaults.followAlong,
            wordByWord = this[WORD_BY_WORD]?.let { enumOrNull<WordByWord>(it) } ?: defaults.wordByWord,
            tajweed = this[TAJWEED] ?: defaults.tajweed,
            themeMode = this[THEME_MODE]?.let(::themeMode) ?: defaults.themeMode,
            dynamicColor = this[DYNAMIC_COLOR] ?: defaults.dynamicColor,
            uiStyle = this[UI_STYLE]?.let { enumOrNull<UiStyle>(it) } ?: defaults.uiStyle,
            reduceMotion = this[REDUCE_MOTION] ?: defaults.reduceMotion,
        )
    }

    private companion object {
        val MODE = stringPreferencesKey("mode")
        val LAST_SURAH = intPreferencesKey("last_surah")
        val LAST_AYAH = intPreferencesKey("last_ayah")
        val LAST_MODE = stringPreferencesKey("last_mode")
        val ARABIC_TEXT_SIZE = stringPreferencesKey("arabic_text_size")
        val SHOW_TRANSLATION = booleanPreferencesKey("show_translation")
        val FOLLOW_ALONG = booleanPreferencesKey("follow_along")
        val WORD_BY_WORD = stringPreferencesKey("word_by_word")
        val TAJWEED = booleanPreferencesKey("tajweed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val UI_STYLE = stringPreferencesKey("ui_style")
        val PLAYBACK_SPEED = stringPreferencesKey("playback_speed")
        val PLAY_ON = booleanPreferencesKey("play_on")
        val BANGLA_VOICE = stringPreferencesKey("bangla_voice")
        val ARABIC_RECITER = stringPreferencesKey("arabic_reciter")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val REEL_QUEUE = stringPreferencesKey("reel_queue")
        val REELS_LOOP = booleanPreferencesKey("reels_loop")
        val REELS_HINT_SEEN = booleanPreferencesKey("reels_hint_seen")
        val KHATM_PLAN = stringPreferencesKey("khatm_plan")
        val HIFZ_PLAN = stringPreferencesKey("hifz_plan")
        val TRANSLATION = stringPreferencesKey("translation")
        val RATING_DAYS_USED = intPreferencesKey("rating_days_used")
        val RATING_LAST_DAY = longPreferencesKey("rating_last_day")
        val RATING_LAST_ASKED = longPreferencesKey("rating_last_asked")
        val DEFAULT_MODE = RecitationMode.ARABIC_BANGLA
    }
}

/** The stored enum name, or null when no [RecitationMode] has that name (an older app wrote it). */
private fun String.toMode(): RecitationMode? = enumOrNull<RecitationMode>(this)

/** The [ThemeMode] saved as [name]. Until 1.1 there was a SEPIA too, never offered, that looked as LIGHT does. */
internal fun themeMode(name: String): ThemeMode? = if (name == "SEPIA") ThemeMode.LIGHT else enumOrNull<ThemeMode>(name)

/** The [E] named [name], or null for a name this version doesn't know. */
private inline fun <reified E : Enum<E>> enumOrNull(name: String): E? = enumValues<E>().firstOrNull { it.name == name }
