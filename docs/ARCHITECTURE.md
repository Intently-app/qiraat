# Architecture

Qira'at is a Quran player for phone and Wear OS, built as clean architecture with ports and adapters.
The domain is a pure Kotlin island; everything platform (ExoPlayer, DataStore, assets, the Wearable
data layer; AVPlayer, URLSession and the iOS paths on the other side) lives in adapters behind
interfaces. The phone's UI is written once, for Android and iOS, in `:shared` (Compose
Multiplatform); `:app` is the Android shell that hosts it, and `iosApp/` is the iOS shell — a small
Xcode project whose run-script phase links the `Shared` framework and copies the same `quran/`
assets into the bundle. The watch
(`:wear`) has its own UI. Both sit on the same core.

## Modules

```mermaid
flowchart TD
    app[":app — Android shell: MainActivity, playback service, Hilt graph, watch link"]
    shared[":shared — the phone UI: Celestial design system, screens, ViewModels (Compose Multiplatform: Android, iOS, JVM for tests)"]
    wear[":wear — watch UI + tile (Compose for Wear OS, Material 3)"]
    ds[":core:designsystem — the watch's design tokens (Compose UI only)"]
    data[":core:data — adapters (Kotlin Multiplatform: common, Android, iOS)"]
    domain[":core:domain — models, pure logic, ports (Kotlin Multiplatform: JVM, iOS)"]
    testing[":core:testing — fakes + sample data (test only)"]
    arch[":architecture-test — Konsist rules (test only)"]

    app --> shared
    app --> data
    app --> domain
    shared --> domain
    wear --> data
    wear --> domain
    wear --> ds
    data --> domain
    testing --> domain
    arch -.->|scans sources of| app
    arch -.->|scans sources of| shared
    arch -.->|scans sources of| wear
    arch -.->|scans sources of| data
    arch -.->|scans sources of| domain
```

Dependency rule: **inward only**. `:core:domain` imports nothing from Android or the outer layers
(enforced by `DomainIsolationTest`); presentation code (`..presentation..`, in `:shared` and
`:wear`) imports domain ports only, never `dev.sadakat.qiraat.core.data` or Media3 (enforced by
`PresentationIsolationTest`). Both tests are Konsist rules in `:architecture-test`. `:shared`
depends on `:core:domain` alone, so it compiles for iOS; `:app` hands it the Android adapters
through `QiraatGraph` (see [The phone UI](#the-phone-ui-shared)). `:core:designsystem` depends on
nothing of ours and on no Material library (`DesignSystemArchitectureTest`).

## The domain (`:core:domain`)

**Fixed structure of the Quran** — `model/QuranMeta.kt` knows the 114 surah lengths and converts
between per-surah ayah numbers and the global ayah numbering (1..6236) every audio source uses. It
also answers `hasBasmalaPrefix` (true for every surah except Al-Fatiha and At-Tawbah) and knows
where each of the 30 juz starts (`juzStart`, `juzOf`).

**Models** (`model/`):

- `Surah` — number, Arabic/transliterated/English names, ayah count, `Revelation` (Meccan/Medinan).
- `Ayah` — one verse with Arabic (Uthmani), English (Saheeh International) and Bangla (Muhiuddin
  Khan) text; `translation(track)` picks the translation of a track.
- `AyahRef` — a position (`surah`, `ayah`); ayah 0 is the basmala before verse 1.
- `Track` — one recording: `ARABIC`/`ENGLISH`/`BANGLA` with stable codes `ar`/`en`/`bn` used in
  media ids, download ids and messages.
- `RecitationMode` — what plays for each ayah, in order: `ARABIC_ONLY`, `ARABIC_ENGLISH` or
  `ARABIC_BANGLA`.
- `ReadingPrefs` — the reading settings: `ArabicTextSize` (a scale factor), show translation,
  follow along, `WordByWord` (the language of each word's meaning, or off), `ThemeMode` and reduce
  motion. The old style (`UiStyle`) and wallpaper-color (`dynamicColor`) fields are still stored,
  but no UI reads them.
- `AyahRefParser` — reads a typed reference ("2:255", "2.255", "২:২৫৫", "٢:٢٥٥") into an `AyahRef`
  when that ayah exists; search uses it to jump.
- `ArabicWords` — an ayah's words as the word pointer moves over them: whitespace tokens, where a
  standalone pause mark (ۖ ۗ ۚ …, ۞, ۩) belongs to its neighbouring word. The bundled word timings
  count words the same way.
- `ListeningProgress` — from the heard counts: per surah (`SurahListening`) its full **rounds**
  (every ayah heard that many times), how far the next round has come, listens and time; for the
  Quran (`QuranListening`) the ayahs heard, rounds and time; and the Progress screen's orders.

**Pure logic** (`audio/`):

- `QuranAudioUrls` — where each verse file lives (see [Audio sources](#audio-and-downloads)) and
  the download id of each file (`"ar/255"`, `"bn/intro/2"`, …).
- `QueuePlan` — builds a surah's play queue and computes next/previous by ayah (see
  [The queue model](#the-queue-model)).
- `DownloadAggregation` — derives per-surah download state from per-file state (see
  [Downloads](#audio-and-downloads)), and a running batch's whole progress (`batchProgress`).
- `WordTimings` — when each word of an ayah is recited in its file; `wordAt(positionMs)`.
- `SurahTimeline` — a queue laid end to end from its files' lengths: an item position is a surah
  position (`positionOf`) and back (`locate`).

**Playback options** (`player/`): `PlaybackSpeed` (0.75×–1.5×), `RepeatSetting` (`Off`, `Ayah(times)`
— every ayah N times, or the current one forever — and `Range(from, to, times)`), `SleepOption`
(minutes or end of surah) and `SleepTimerStatus`. Their rules are pure:

- `RepeatPolicy` — what happens when an ayah ends (`Advance`, `JumpTo(ayah)`, `Finish` after a
  counted range's last round), how a manual move affects a repeat (an ayah repeat restarts its
  count; a range survives moves inside it and is dropped once playback leaves it), and where
  playback jumps when a range is chosen elsewhere. The basmala never repeats.
- `SleepTimer` — status, fade volume and "is due" from explicit timestamps: the last 20 s fade out
  on an equal-power curve, and the end-of-surah stop fades over the last seconds of recitation in
  wall time (media time divided by the speed).
- `PlayOn` — which surah follows when one has been recited to its end: the next one, unless the listener
  turned that off, a repeat or a passage was playing, the sleep timer stops there, or it was An-Nas.
- `khatm/` — a plan to hear the Quran, some juz or some surahs in so many days. `KhatmPlan` holds the goal,
  the days, how often each ayah had been heard when it began (an ayah counts once it is heard more often)
  and today's share. `KhatmPlanner` splits by listening time: a day's share is what is still unheard
  divided by the days left, so a missed day spreads over the others; it is fixed when the day begins.
  `KhatmTracker` follows the plan against the listening counts, the chosen recitation and the day.
  `KhatmListening` plays a share surah by surah, because the player's queue is one surah.
- `translation/` — `TranslatedQuranText` wraps `QuranText`: each `Ayah` also carries the chosen translation
  (`Ayah.chosen`), and `Ayah.translation`/`meaning` prefer it. So the reader, player, Reels, the share card,
  memorising and the widgets show it without knowing of it; whoever keeps ayahs loads them again when
  `QuranSettings.translation` changes. `TranslationPacks` lists what is offered.
- `hifz/` — memorising with a plan. `HifzPlan` holds the goal (a `KhatmGoal`), its size a day and a
  `HifzRecord` for every ayah begun. `HifzSchedule` is the pure rule: what a day asks for, and when a marked
  ayah comes back (1, 3, 7, 14, 30, 60, 120 days while it is solid; tomorrow, and two breaks shorter, after a
  slip; a day asks for at most twice the plan's ordinary revision, and nothing new while behind, so a plan
  ends when its sheet says). `HifzTracker` follows it through the days.
- `reels/AyahOfTheDay` — the widget's ayah for a day, from a list chosen by hand (each one read by itself,
  and short enough to be shown whole; `:app`'s `ArabicPictureTest` holds the list to that).
- `ListenTracker` — which ayahs count as heard: an ayah counts once its **Arabic** item plays to its
  end; skipping it, starting it in the middle or jumping forward inside it doesn't count; each
  play-through counts (so each memorizing repeat does). The basmala never counts.
- `WordPointer` — where the pointer is: `Reciting(word)` while the Arabic plays, `Translating` while
  the translation does, `Off` otherwise; `WordPointer.of(nowPlaying, progress, timings)`.
- `PlaybackProgress` — the position in the current item and in the whole surah, and its length.

**Ports** — interfaces the adapters implement:

| Port | Package | What it gives |
| --- | --- | --- |
| `QuranText` | `repository/` | All surahs and every surah's ayahs (offline, from assets) |
| `QuranSettings` | `repository/` | `Flow<RecitationMode>`, `Flow<BanglaVoice>`, `Flow<ArabicReciter>`, `Flow<LastPosition?>`, `Flow<ReadingPrefs>`, `Flow<PlaybackSpeed>`, `Flow<Boolean>` play on to the next surah (on by default) and `Flow<Boolean>` onboarding done (an update from a version without onboarding counts as done), persisted; Reels' `ReelQueue` (the shuffled round and position) and `ReelsPrefs` (loop, the swipe hint) |
| `SurahDownloads` | `repository/` | `StateFlow<Map<Int, Map<Track, SurahDownloadState>>>` (surah number → track → state), `download(surah, tracks)`, `remove(surah, tracks)` |
| `QuranPlayer` | `player/` | `StateFlow<NowPlaying?>` (with speed and repeat), `StateFlow<String?>` error, `StateFlow<SleepTimerStatus>`, `Flow<PlaybackProgress>` (ticks while playing) and `Flow<WordPointer>` (once per word); `play`, `togglePlayPause`, `nextAyah`, `previousAyah`, `seekTo(surahPositionMs)`, `stop`, `restoreLast`, `setRepeat`, `setSpeed`, `setSleepTimer`; `playPassage(surah, from, to, mode, remember, loop)` plays a passage alone, once (then `NowPlaying.ended`), without moving the saved position unless asked |
| `AudioTimings` | `repository/` | Each surah's `WordTimings` by ayah (ayah 0 = the basmala, recited from 1:1's file) and every audio file's length |
| `WordMeanings` | `repository/` | Each surah's word meanings by ayah in English or Bangla, one per `ArabicWords` word (ayah 0 = the basmala, 1:1's) |
| `ListeningHistory` | `repository/` | `Flow<ListeningCounts>` (heard counts per ayah, last heard and time per surah, over all devices), `recordHeard`, `addListeningTime`, `localSnapshot`/`importSnapshot` (device sync) and `reset` |
| `HadithLibrary` | `repository/` | `topics`, `titles` of a topic and one `hadith`, by `HadithLanguage`; each null when neither kept nor to be had |
| `SavedPassages` | `repository/` | `Flow<List<SavedPassage>>` (the passages saved from Reels, newest first), `save(passage, atMs)`, `remove(passage)` |
| `WatchConnection` | `repository/` | `isWatchReachable`, `sendDownload(surah, tracks)` to every reachable watch (an iPhone has none) |

## The adapters (`:core:data`)

The parsers, the Quran text/timings/meanings readers, the Room history and the DataStore settings
are commonMain, over the [QuranAssets] abstraction; the Android players and the watch link live in
androidMain, and the iOS adapters (AVPlayer, URLSession, the iOS paths) in iosMain. The table
below names the Android adapter of each port; on iOS: `IosQuranAssets` (the same `quran/…` folder
the Xcode build copies into the bundle), `settings/IosSettings` and `listening/IosListening`
(the same `quran_settings` DataStore file and `quran.db`, under Application Support, with the
bundled SQLite driver), `audio/UrlSessionSurahDownloads` (a background `NSURLSession`, one task
per verse file under Application Support, excluded from backup) and `player/AvQuranPlayer`
(one `AVPlayer` walking the same `QueuePlan`, with `MPRemoteCommandCenter`/Now Playing over it).
An iPhone has no watch, so `IosQiraatGraph` wires a `WatchConnection` that is never reachable.

| Port | Adapter | How |
| --- | --- | --- |
| `QuranText` | `text/AssetQuranText` | Reads `assets/quran/surahs.json` and `assets/quran/text/001..114.json` (generated by `scripts/build_quran_text.py`), parsed by `QuranTextParser`; keeps the 6 most recently used surahs in memory |
| `QuranSettings` | `settings/DataStoreQuranSettings` | Preferences DataStore `quran_settings` |
| `SurahDownloads` | `audio/MediaSurahDownloads` | Media3 `DownloadManager` from `QuranCache`, one download per verse file |
| `QuranPlayer` | `player/ExoQuranPlayer` | The app-wide `ExoPlayer` |
| `AudioTimings` | `audio/AssetAudioTimings` | Reads `assets/quran/timing/<reciter>/001..114.json` and `assets/quran/audio/durations.json` (generated by `scripts/build_audio_timing.py`), parsed by `AudioTimingParser`; keeps a few surahs' timings in memory |
| `TajweedMarks` | `text/AssetTajweedMarks` | Reads `assets/quran/tajweed/001..114.json` (generated by `scripts/build_tajweed.py`): which letters of an ayah are read by which rule. The watch APK leaves these assets out |
| `WordRoots` | `text/AssetWordRoots` | Reads `assets/quran/roots/001..114.json` (each word's kind, form, root, basic form and pattern) and `index.json` (where each root occurs, kept once read), generated by `scripts/build_word_roots.py`. The watch APK leaves these assets out |
| `Tafsir` | `text/AssetTafsir` | Reads `assets/quran/tafsir/{en,bn}/001..114.json` (generated by `scripts/build_tafsir.py`): a concise explanation per ayah, or per few explained together. The watch APK leaves these assets out |
| `Translations` | `translation/QuranEncTranslations` | The translations to read, fetched surah by surah from QuranEnc.com and kept as sent, under `translations/<key>/<version>/`; the `version` file, written last, names the one that is whole, so a stopped download goes on where it was and an update replaces nothing until it is complete |
| `WordMeanings` | `text/AssetWordMeanings` | Reads `assets/quran/words/{en,bn}/001..114.json` (generated by `scripts/build_word_meanings.py` from Quran.com), parsed by `WordMeaningsParser`; keeps a few surahs' meanings in memory. The watch APK leaves these assets out |
| `ListeningHistory` | `listening/RoomListeningHistory` | Room `QuranDatabase` (`quran.db`, version 2, schemas exported to `core/data/schemas/`): `ayah_listens` and `surah_listening` rows per **source** (`local`, or `watch:<node>` for what a watch sent), summed for the counts; a reset clears every source and remembers when, so a snapshot counted before it is ignored |
| `SavedPassages` | `listening/RoomSavedPassages` | The same `quran.db` (one instance per process, shared with the history): `saved_passages` rows (surah, first and last ayah, when), added in version 2 by Room's `AutoMigration` from 1 |

Supporting pieces: `audio/QuranCache` (the shared cache + download manager), `audio/QuranDownloadService`
(foreground service for downloads, with `DownloadNotifications` and `SurahFinishes`),
`audio/QuranMediaItems` (queue → media items), `player/ListeningRecorder` (writes what is heard),
`link/QuranDownloadMessage`, `link/ListeningMessages` + `link/WearPaths` (phone ↔ watch).

## The queue model

`QueuePlan.plan(surah, mode)` builds the queue as a flat list of `QueueEntry`s:

1. **Basmala prefix** (ayah 0), only for surahs with one (`QuranMeta.hasBasmalaPrefix`):
   - Arabic only → the Arabic basmala,
   - Arabic + English → Arabic basmala, then the English one,
   - Arabic + Bangla → only the Bangla intro (`bn/intro/{surah}`) — it already contains the Arabic
     basmala followed by its translation, so no separate Arabic prefix.
2. **Verses** — for each ayah 1..ayahCount, one entry per track of the mode, in the mode's order.

Each entry's identity is a `QueueItemId` (`surah`, `ayah`, `track`); its media id is
`"{surah}:{ayah}:{trackCode}"`, e.g. `2:255:ar`. `QueueItemId.parse` is the inverse, returning null
for anything that is not a Quran queue item.

Navigation is **by ayah, not by item**: because ayah numbers grow monotonically along the queue,
`nextAyahIndex` finds the first item beyond the current ayah's, and `previousAyahIndex` restarts the
current ayah when the player is past its first item or more than 3 s into it, else jumps to the
previous ayah's first item. The same rules apply to the media notification's next/previous buttons
(see below).

## Audio and downloads

Three verse-by-verse recordings, addressed by global ayah number (`QuranAudioUrls`):

| Track | Source |
| --- | --- |
| Arabic (Alafasy, 128k) | `https://cdn.islamic.network/quran/audio/128/ar.alafasy/{global}.mp3` |
| Arabic (Al-Husary, his teaching recitation, Al-Minshawi, 128k) | `https://everyayah.com/data/{folder}/{surah}{ayah}.mp3` |
| English (Walk, 192k) | `https://cdn.islamic.network/quran/audio/192/en.walk/{global}.mp3` |
| Bangla | `https://huggingface.co/datasets/faddy001/quran_audio/resolve/main/bangla/bangla-translation-verses/{NNNNN}.mp3` |

Arabic and English reuse verse 1 of the Quran (which *is* the basmala) as their basmala; Bangla uses
a per-surah intro file. `QuranAudioUrls.surahFiles(surah, track)` lists every file a surah/track
pair needs — basmala (if any) plus all verses.

**One Media3 download per verse file.** `MediaSurahDownloads.download(surah, tracks)` enqueues a
`DownloadRequest` per file into `QuranCache`'s `DownloadManager` (max 4 parallel downloads, requires
a network), skipping files already completed, and starts `QuranDownloadService` so downloads survive
the app going away. Downloaded files land in `QuranCache`'s `SimpleCache`
(`<filesDir>/quran_audio`, never evicted — files leave only through `remove`).

**Aggregation** (`DownloadAggregation`): the state of a surah/track pair is derived from the states
of its files, keyed by download id. Download ids are globally unique per verse file — except the
shared basmala `"ar/1"`/`"en/1"`, which every surah's file list contains (and which doubles as
Al-Fatiha's first verse). The aggregator therefore only counts *own* files — ids that belong to this
pair alone — when deciding whether a pair is tracked at all, so downloading Al-Baqarah never makes
Al-Fatiha look half-downloaded. A pair is `Downloaded` when all files are completed, `Downloading`
while any file is active, `Failed` when some failed for good (downloading again retries).
`remove` deletes a pair's files, but keeps a shared basmala alive while any other tracked pair still
needs it. The combined `stateOf(surah, tracks)` helpers roll several tracks (e.g. a mode's) into
one state for the UI.

**The notification.** Media3's own progress notification averages only the few files in flight, so
with one download per ayah its bar kept filling and restarting. `QuranDownloadService` builds its
own (`DownloadNotifications`) from `DownloadAggregation.batchProgress` over the queued and running
files: every surah/track pair with an own file in flight counts with all its files, so the bar is
the whole batch's ("Downloading Al-Kahf · 64%", "Downloading 3 surahs") and only ever rises. It says
when it waits for a network, and `SurahFinishes` posts one notification per surah that finishes —
ready offline, or some files failed — but not for a surah whose download was cancelled.

## Playback wiring

Both apps use **one app-wide `ExoPlayer`** (provided by each app's `di/MediaModule.kt`), with a
`CacheDataSource` from `QuranCache`: downloaded files are read from the cache (works offline), and
anything else streams over the network — the data source is **read-only for streaming**
(`setCacheWriteDataSinkFactory(null)`), so streaming never masquerades as a download.

`ExoQuranPlayer` implements `QuranPlayer` on that player:

- `play(surah, fromAyah, mode)` builds the media items (`QuranMediaItems`: uri = the file's URL,
  which is also the cache key; media id = the queue item id; metadata for the notification, e.g.
  title "Al-Baqara 2:255"), seeks to the first item of `fromAyah`, prepares, plays, and starts the
  app's `MediaSessionService` (resolved through its `androidx.media3.session.MediaSessionService`
  intent filter) so playback survives the background.
- Player listener events are folded into `nowPlaying: StateFlow<NowPlaying?>` (surah, ayah, track,
  mode, isPlaying, isBuffering) and `error: StateFlow<String?>` (network failures get a
  "check your connection or download this surah" message; the error clears when playback resumes).
- The position is persisted via `QuranSettings.saveLastPosition` whenever the **ayah** changes
  (moving between tracks of the same ayah does not rewrite it).
- `restoreLast` re-queues the saved position, paused, so the player bar reappears after an app
  restart.

**Repeat, speed and the sleep timer.** A repeat acts at ayah boundaries: when the current item is
the last item of an ayah where `RepeatPolicy` intervenes, the player sets
`pauseAtEndOfMediaItems`, so ExoPlayer pauses exactly at the item's end; the listener then applies
the policy's step (jump back and play, carry on, or stop) — the next ayah never blips in, and with
a translation the repeat waits for it. `NowPlaying.isPlaying` stays true across that hop. Speed is
`setPlaybackSpeed` (pitch kept), persisted, and re-applied on `play`/`restoreLast`. The sleep timer
ticks `SleepTimer` on a monotonic clock (every second, ten times a second while fading), sets the
player's volume, pauses when due and restores the volume; the end-of-surah stop wins over a range
that loops the last ayah.

**On to the next surah.** At a surah's end both players ask `PlayOn`. On Android the next surah's queue is
made while the last ayah plays and replaces the old one inside the player's own "ended" callback, so
`playWhenReady` never drops and the session service stays in the foreground (Android wouldn't let it come
back there from the background). `NowPlaying.playedOn` marks a surah that began this way: the rating prompt
then waits for the listener's next pause. Khatm, Reels and onboarding's sample are passages, so they stop.

**The surah as one timeline.** Each ayah (and its translation) is a file of its own, but the
bundled file lengths (`AudioTimings.durationMs`) lay the queue end to end (`SurahTimeline`, built
with the queue): `progress` reports the position in the item (for the word pointer) and in the
surah (for the time bars), and `seekTo(surahPositionMs)` locates the item and moves there with the
same repeat bookkeeping as a manual move. `pointer` combines `nowPlaying`, `progress` and the
surah's word timings into `WordPointer`, distinct per word. Without the lengths (never, with the
bundled table) everything falls back to the current file.

**What is heard.** `ListeningRecorder` is a listener of its own on the player, so it sees events in
the order they happened (when a repeat jumps back at an ayah's end, the end is reported first). It
feeds `ListenTracker` from position discontinuities (an auto transition finishes the old item;
seeks within an item skip or re-arm it), the boundary pause and `STATE_ENDED`, and writes each
counted ayah to `ListeningHistory` with the wall-clock time; the time spent playing is added per
surah on every pause and item change.

**MediaSession.** The session wraps not the raw player but `ExoQuranPlayer.sessionPlayer` — an
ayah-aware `ForwardingPlayer` whose `seekToNext`/`seekToPrevious` (and their media-item variants)
delegate to `nextAyah()`/`previousAyah()`. So the notification's skip buttons move by ayah, not by
track. Its duration, positions and `seekTo(positionMs)` are the whole surah's (Media3's platform
session reads them through `PlayerWrapper`), so the system seek bar runs through the surah
instead of restarting with every file, and dragging it moves across ayahs. It also hides Media3's repeat and shuffle from system controls: Media3's repeat would loop a
single track (only the Arabic, or only the translation), and shuffle means nothing for a surah. The phone's `service/QuranPlaybackService` (`MediaLibraryService`) injects the singleton
`MediaSession` built in `di/MediaModule.kt`; the watch's `service/QuranPlaybackService` builds the
same kind of session over its own player instance.

## The phone UI (`:shared`)

`:shared` is Kotlin Multiplatform with Compose Multiplatform, package `dev.sadakat.qiraat.shared`.
Its targets are `android`, `jvm` (tests only) and `iosArm64`/`iosSimulatorArm64` (the framework
`Shared`). It uses Compose foundation and no Material library: every control comes from the
Celestial kit (below). Code that talks to Skia directly lives once in `skikoMain` (iOS and the JVM).

**Wiring** (`app/`):

- `QiraatGraph` — the domain ports the ViewModels are built from (`QuranText`, `QuranSettings`,
  `SurahDownloads`, `QuranPlayer`, `ListeningHistory`, `AudioTimings`, `WordMeanings`,
  `WatchConnection`) and the clock. On Android a Hilt `@Singleton` implements it
  (`AndroidQiraatGraph` in `:app`); on iOS `IosQiraatGraph` does, a plain Kotlin object in
  `:shared`'s iosMain. No DI library crosses platforms.
- `QiraatPlatform` — what only the platform can do: the version name, the share sheet, asking to
  show notifications. `MainActivity` implements it.
- `ViewModels.kt` — each ViewModel built from the graph with a `viewModel { }` factory, scoped to
  the destination that asks for it. The ViewModels are plain classes that take ports.
- `QiraatApp` — the root. Until the settings are read nothing is drawn, so the first frame has
  the right sky. A new install gets onboarding (`QuranSettings.onboardingDone`); after it, the
  `CelestialTheme` the settings choose (night or dawn, reduce motion, the Arabic size) around a
  `NavHost` (navigation-compose for Compose Multiplatform). Routes are `@Serializable`
  (`Routes.kt`: `TabsRoute`, `ReaderRoute(surah, ayah)`, `PlayerRoute`, `ProgressRoute`,
  `AboutRoute`), and `Navigation.kt` binds each to its ViewModels and actions. One
  `PlayerViewModel` serves the mini player, the full player and the playback-error toast;
  `MiniPlayerMapping` turns its state into the mini player, or nothing when nothing is queued.

**Screens** (`presentation/`). Each is a stateless composable over its `UiState` and an actions
class (`HomeTabActions`, `ReaderActions`, `PlayerActions`, …):

- `onboarding/` — five pages over the live sky: welcome, listening (mode and Bangla voice, with a
  sample), reading, look and motion, offline and watch. Finishing saves every choice and starts the
  starter downloads; skip keeps the defaults. Updates from a version without onboarding skip it.
- `main/MainTabs` — the frame: the selected tab (Home, Quran, Reels, You), and floating over it the mini
  player (`MiniPlayerBar`, while something is queued; not over Reels, which is its own player) and the tab bar. Each tab draws its own sky
  and gets the floating chrome's height as content padding.
- `home/` — `HomeTab`: the voice arches over the wordmark, the continue card, today's share of a Khatm plan
  (or, at the end, the offer to make one), the surahs heard lately and a
  glance at the whole Quran's progress. `QuranTab`: one search for names, numbers and verse
  references (`SurahSearch`; "2:255" offers to go straight there), then every surah, the 30 juz, or
  the surahs on the phone. Both read `HomeViewModel`.
- `khatm/` — `KhatmCard` (today's share, its play button and the states around it) and `KhatmPlanSheet`
  (what to hear, in how many days, what that asks of a day; ending the plan). `KhatmViewModel` keeps the
  plan's share for the day in the settings and plays it through `KhatmListening`.
- `translation/` — `TranslationSheet` (You → Translation) and `ReadingIn`, which hands the chosen language down
  so that `TextStyle.forTranslation()` sets its direction, letters and line height.
- `hifz/` — `HifzCard` on Home, `HifzPlanSheet`, and `HifzSessionScreen` (its own route): listen, recite with
  the words hidden, check and mark. `HifzSessionViewModel` plays each ayah on the side
  (`playPassage(times = …)`, not remembered) and gives the player back as Reels does.
- `you/` — `YouTab`: a progress card, then the settings grouped as listening (mode, reciter, Bangla voice),
  reading (size, translation, follow along, word by word) and appearance (Theme: Auto, Light or
  Dark; Reduce motion), then About. `SettingsViewModel` applies each change at once; a change to
  what plays re-queues the recitation at the same ayah.
- `reels/` — `ReelsScreen` and `ReelsViewModel`: a `VerticalPager` of short, complete passages
  (`ReelPassages`, generated by `scripts/build_reel_passages.py`) in a shuffled round without
  repeats (`ReelShuffle`, stored as a `ReelQueue` in the settings), a pause page every ten. A
  passage plays only once its page has settled, through `QuranPlayer.playPassage` without being
  remembered, so the user's place stays theirs; leaving Reels (another tab or screen, or the app in
  the background) stops it and restores that place. When a passage ends (`NowPlaying.ended`) the
  feed moves on after a short rest unless Loop (`ReelsPrefs`) is on. Lyrics-style text with the
  word pointer on the reciting ayah, and an action column: save (`SavedPassages`), read in context,
  share as a picture (`ShareCard`, drawn off screen into a 1080 × 1920 PNG and handed to
  `QiraatPlatform.shareImage`), and listen to the whole surah. `SavedScreen` lists what was saved.
- `stories/` — a prophet's story, over the tabs, opened from a card on Home. `Story` (`:core:domain`) lists its
  scenes: a passage and a `ScenePicture`. `StoryViewModel` plays them on the side, as Reels does. The next scene
  comes a moment after the recitation ends, but not before a picture's touches are done (`waitsForTouch`). The
  pictures are drawn in code (`ScenePictures`, `SceneViews`, `SceneParts`) on a 390 × 440 sheet and move with the
  sky's clock. The screen is night in both themes (`NightTheme`, `QiraatPlatform.keepBarsForNight`). Offered only
  where `QiraatGraph.offersStories` says so: debug builds, until the ayahs and pictures are approved (#195).
- `hadith/` — the hadith of HadeethEnc.com: the front page (today's, topics, search), a topic and one hadith, each
  with its ViewModel over `HadithLibrary`. `HadeethEncLibrary` (`:core:data`) asks the public API for one screen at a
  time, keeps each answer as it was sent, and asks again after two weeks; without a network the kept one serves.
  Search needs every title once (seven answers) and then runs on the phone (`HadithSearch`), so no search words
  leave it. `SahihHadith` keeps the lists to what the source grades sahih, and `HadithNumbers` says where each is
  found (`hadithReferenceText`); both read a table made by `scripts/build_hadith_numbers.py`, so neither asks the
  network. Offered only where `QiraatGraph.hadith` isn't null: debug builds (#198).
- `progress/` (`ProgressScreen`, `ProgressViewModel`), `reels/SavedScreen` and `about/` open over the tabs.
- `reader/` — `ReaderScreen` and `SurahReaderViewModel`. Reading, it is a column of ayahs on the
  sky, each with its meaning; tap one to play from it, long-press for `AyahActionsSheet` (play from
  it, repeat it, copy or share it with `AyahShareText`, and its words with their meanings). While
  its surah plays the reader turns to **lyrics mode**: the reciting ayah glides onto a line in the
  upper third, lit, with the gold word pointer, and the others fade back (`FollowAlong`: a drag
  pauses following, a chip jumps back). When the recitation plays on to the next surah
  (`SurahReaderUiState.recitingOn`) a reader that follows is replaced by that surah's; one scrolled
  away offers it on the chip. The header's offline button downloads, retries or removes
  the surah (removing asks first); the "Aa" sheet sets size, translation and word by word; the
  overflow sends the surah to the watch. A tap on an Arabic word says that word alone
  (`WordTaps`, `SurahReaderViewModel.sayWord`), where the mode's reciter has word timings: `WordAudio` is a
  second small player (`ExoWordAudio`, `AvWordAudio`), so the surah's place and the listen counts don't
  move, and a playing recitation pauses for it.
- `player/` — `PlayerScreen`, full-screen and centred on the ayah: the Arabic large with the word
  pointer, the meaning of the word being recited, and the translation; behind them the voice arches
  as a soft glow that ripples with each recited word. Below: `TimeBar` (the whole surah; drag or tap to
  move, and it names the ayah under the thumb), the transport, and pills for the recitation,
  repeat, speed and sleep that open their sheets (`PlayerSheets`). `PlayerViewModel` restores the
  last position, paused, so the mini player is back after a restart.
- `components/` — `RecitedArabicText` draws the word pointer (the recited word on a pill drawn
  behind the text, other words by colour, so the text never reflows) and keeps the recited line in
  view in long ayahs; `WordByWordText` lays an ayah out word by word, each word over its meaning,
  right to left. Also `SurahRow`, `ScreenHeader` and `CenteredMessage`.

**Resources.** Strings live in `composeResources/values/strings*.xml` and are read as `Res.string`
(package `dev.sadakat.qiraat.shared.resources`); the fonts (Amiri Quran, Fraunces, Manrope) in
`composeResources/font/`.

`:app` is the shell around it: `MainActivity` hosts `QiraatApp` and paints the window with the
sky's top colour before the first frame; the playback service, the Hilt graph and the watch link
stay Android code.

**Cars and assistants** (`:app`, `car/`). The playback service is a `MediaLibraryService`: `ListeningLibrary`
makes its lists (Recent, Surahs, Downloaded) and finds the surah spoken words name; `LibraryCallback` answers
the session. A chosen item becomes the player's own queue (`ExoQuranPlayer.queueFor`), so a car plays what the
app would, ayah by ayah. What was heard or downloaded is given only to the car, the system and this app.
Android Auto shows the app only if the manifest declares it, for now in the debug build alone (#37).

### Speakers and TVs (Google Cast)

`HandoverQuranPlayer` is the app's `QuranPlayer` where there is casting: the phone's own player until one of the
`Speakers` is ready, then `SpeakerQuranPlayer`, which goes on where the phone was. Leaving the speaker brings the
place back to the phone, paused. A passage (Reels, memorising) isn't carried over.

A speaker accepts only a small message, and nothing on the phone can step in at the end of an ayah there. So
`SpeakerQueue` works out what follows ahead of time (a repeated ayah stands in the queue as often as it is heard,
the next surah follows the last ayah) and the speaker gets twenty files at a time, topped up as it plays. There is
no word pointer: what is heard in the room lags by more than a word. Listening counts as it does on the phone.

`SpeakerQuranPlayer` drives any Media3 `Player`, so its tests use a real local one. The Cast library and what finds
the speakers (`castingOf`) are in `:app`'s debug source set alone until they were tried on a real speaker; the
release's `castingOf` says there is none.

**Widgets** (`:app`, `widget/`, Glance): continue listening, the ayah of the day and the Quran heard.
`WidgetStates` makes what they show from the domain's ports; `WidgetUpdater` redraws them while the app runs,
and Android asks for the ayah once an hour otherwise. They wear the Celestial palettes in the app's theme.
A home screen draws text in fonts of its own, so `ArabicPicture` draws the ayah in the Quran font for it.
Play/pause connects to the playback service first (`ControllerServiceHold`): with the app closed, Android
refuses a plain start of the service. A tap elsewhere opens the app at an `AppOpening`.

## The Celestial design system (`:shared`, `designsystem/`)

One look, no styles to choose: a night sky (indigo to deep green, lit by mushaf gold) or the same
sky at dawn (pale gold over warm paper).

- **Tokens.** `CelestialColors` (`CelestialPalette.night` and `.dawn`: the sky's `SkyColors`, glass
  and its edge, ink, the gold accent), `CelestialType` (Fraunces for names and titles, Manrope for
  UI), `QuranType` (Amiri Quran with tall lines for the stacked marks; RTL text direction, so
  align Arabic right or centre, not "end"), and `CelestialSpacing` and `CelestialShapes`
  (`CelestialScale.kt`). `CelestialTheme(night, reduceMotion, arabicScale)` provides them, read as
  `Celestial.colors`, `.type`, `.quran`, `.spacing`, `.shapes` and `.reduceMotion`.
  Their values are generated: `design/tokens.json` is the one source, and `scripts/build_tokens.py`
  writes `CelestialTokenValues.kt` from it ([design/README.md](../design/README.md) has the steps).
- **Motion.** `Celestial.clock` (`CelestialClock`) gives the seconds since the sky started. It is
  read only while drawing, so motion redraws without recomposing. Reduce motion stops it; tests set
  it to draw any moment.
- **The sky** (`effects/`). `CelestialSky` is one fragment shader (`SkyShader`): a gradient, a slow
  nebula, the arches' glow and three planes of star dust that move apart as the page scrolls.
  The nebula thins out where the glow falls, so text stays readable there (`CelestialContrastTest`).
  `RuntimeShader` is expect/actual: AGSL on Android 13+, SkSL through Skia on iOS and desktop.
  Below Android 13 `drawSkyFallback` draws the gradient, glow and stars without the nebula.
- **The voice arches** (`arches/`). `VoiceArches` draws the logo in light on a Canvas every frame
  from `ArchesMotion(time, energy, tilt)`: a voice glowing at the foot of three pointed arches
  (`ArchGeometry`, the same proportions as `scripts/build_logo.py`), arches rippling out from it and
  motes climbing them. Energy rises with each recited word and brightens the ripples.
- **The kit** (`kit/`). `GlassSurface`; `OctagramBadge` (a surah's number in the rub el hizb, its
  outline traced as progress); `Controls` (`Glyph`, `GlyphButton`, `PlayButton`, `Eyebrow`,
  `ProgressLine`); `FloatingBars` (`FloatingTabBar`, `FloatingPlayerBar`); `Inputs` (`SearchField`,
  `PillTabs`); `Choices` (`PrimaryButton`, `QuietButton`, `ChoiceCard`, `ToggleRow`, `SizeSteps`,
  `PageDots`); `CelestialIcons` (Qira'at's own line icons); `Sheet` (`CelestialSheet`, a modal glass
  sheet built on a dialog so it behaves the same on every platform, and its `SheetAction` rows);
  and `Toast`.

## The watch's design tokens (`:core:designsystem`)

An Android library (Compose UI only) that the watch uses. Design tokens in three layers:

1. **Reference tokens** — `ref/QiraatPalettes`: six tonal palettes generated in the HCT color space
   from the "mushaf" seeds (deep green, sage, illumination gold, warm paper/ink neutrals, error).
   A tone means the same perceived lightness in every palette. Only theme code reads them
   (`DesignSystemArchitectureTest`), and it's the only file allowed color literals.
2. **Semantic tokens** — `color/QiraatColors` (Material's roles plus `arabicText`, `translationText`,
   `playingAyahHighlight`, the word pointer's `currentWordHighlight` pill and its ink, `ornament`,
   `progressTrack`, `divider`), including the watch's OLED-black set (`watchQiraatColors`); the
   scales `QiraatSpacing`, `QiraatRadius`, `QiraatElevation`, `QiraatSizes`, `QiraatMotion`;
   `QiraatUiType` (serif headings) and `QiraatArabicType` (Amiri Quran, scaled by the text-size
   setting; RTL text direction, so align Arabic right, not "end").
3. **Component tokens** — `component/WearTokens` (and the older `PlayerTokens`, `ReaderTokens`,
   `KitTokens`) for sizes that aren't steps of a scale.

`QiraatTheme` exposes them (`QiraatTheme.colors`, `.spacing`, `.type`, `.arabic`, …) from static
composition locals that `ProvideQiraatTokens` sets. The watch's `presentation/theme/QiraatWearTheme`
maps them onto Wear Material 3, and the tile mirrors that scheme in ARGB. The module still holds the
phone's former looks (`skin/`: `QiraatSkin`, `QiraatStyle`), which only its own specimen and
contrast tests use now. `ContrastTest` checks every drawn-on pair against WCAG (text 4.5:1, the
Quran's Arabic 7:1, UI 3:1), and `DesignTokenUsageTest` forbids color and dp/sp literals in `:app`
and `:wear` code outside their theme packages.

## The watch UI and tile

Wear Material 3 throughout (`MaterialLibraryTest` keeps the legacy library out): `AppScaffold` +
`ScreenScaffold` + `TransformingLazyColumn` (rotary scrolling built in) with edge buttons for each
screen's main action. A small hub (surahs, juz, downloaded, recitation), the surah screen, Now
playing as a pager (controls with an ayah-progress ring and crown volume through `StreamVolume`,
then the whole ayah text) and an options screen (speed, repeat, sleep, the next surah).

The tile (`tile/QuranTileService`, a `QiraatTileService`) renders `tileStateOf(nowPlaying,
lastPosition)`: continue, or what's queued with pause/resume. Pause is handled in place (a load
action); continue and resume launch `MainActivity` with `WearIntents` extras, because the activity
is in the foreground and may start the playback service. `TileRefresher` requests a redraw
(debounced) when the surah, ayah or play state changes.

A second tile (`tile/KhatmTileService`) shows today's portion of the phone's Khatm plan
(`khatmTileStateOf(message, today)`). It reads the phone's data item each time it is drawn, is redrawn
when that changes and at midnight, and its Play launches `MainActivity`, which plays the portion through
the same `KhatmListening` as the phone.

## Phone ↔ watch

The reader's "send to watch" action (and onboarding's offline step) calls `WatchConnection`, a
domain port, so the shared ViewModels stay testable and iOS can say no watch is reachable. The
phone's `watch/WatchLink` implements it over the Wearable Data Layer: it looks up reachable
nodes by the `qandeel_watch_app` capability (declared in each app's `res/values/wear.xml`) and sends a
`QuranDownloadMessage` (`{surah, trackCodes}`, kotlinx.serialization JSON) on the
`/quran/download` path.

On the watch, `service/QuranMessageService` (a `WearableListenerService`) receives it; payload
handling lives in the top-level `handleQuranMessage` function (unit-tested): bad payloads or invalid
surahs/tracks are logged and dropped, anything valid goes to `SurahDownloads.download`.

**Khatm plan, phone → watch.** `watch/KhatmSync` puts the plan's portions for today and the six days
after (each as it is if nothing more is heard) as one data item at `/quran/khatm` (`KhatmMessage`, JSON in
an asset) when the plan, the day or what has been heard changes. So a new day is right on the watch
without the phone's app being opened. The watch only shows it; what it hears goes back as listening.

**Memorising plan, phone ↔ watch.** `HifzSync` (`:core:data`, one instance on each side) sends the device's
own copy of the plan as one data item on every change: the phone's at `/quran/hifz`, each watch's at
`/quran/hifz/watch` (`HifzMessage`, JSON in an asset). A device marks its own copy, also away from the other,
and merges what comes (`HifzPlan.mergedWith`): for each ayah the later recitation counts, and on one day the
mark that brings it back sooner, so the order of arrival doesn't matter. Only the phone makes, changes or ends
a plan; `startedAt` keeps marks of an ended plan out of the next. The watch revises (`presentation/revision`);
new ayahs are learnt on the phone.

**Listening, watch → phone.** Each device records what it hears into its own `ListeningHistory`
(the player records wherever it plays). The watch's `sync/ListeningPublisher` keeps one Wearable
**data item** at `/quran/listening` up to date with its own snapshot (`ListeningSnapshotMessage`
JSON as an asset, so there's no size limit), right away and then debounced as the counts change;
data items sync by themselves whenever the devices reconnect. The phone's
`watch/ListeningSyncService` imports each change as the source `watch:<node>`, and
`watch/ListeningSync` catches up on every watch's item at app start. A reset on the phone is
published as `/quran/listening/reset`; the watch (`QuranMessageService.onDataChanged` →
`handleListeningReset`) clears its own counts, and the phone ignores any snapshot counted before the
reset, so forgotten listening never comes back.

Because a watch on Bluetooth would crawl through the phone's proxy network, the watch's
`network/WifiForDownloads` watches the download states and, while any surah is downloading, requests
a Wi-Fi network and binds the process to it (`WifiRequestStateMachine` turns download activity into
rising/falling edges so the request isn't churned); it releases the network when downloads finish.

## Testing strategy

- **Fakes, not mocks** — `:core:testing` ships `FakeQuranText`, `FakeSurahDownloads`,
  `FakeQuranSettings`, `FakeQuranPlayer`, `FakeAudioTimings`, `FakeWordMeanings`, `FakeListeningHistory`, sample data
  (`TestQuran`: real surah structure, placeholder text) and `MainDispatcherRule`. Tests use these;
  no new fakes of the ports.
- **Pure logic on the JVM** — `QueuePlan`, `DownloadAggregation`, `QuranAudioUrls`, `RepeatPolicy`,
  `SleepTimer`, `ListenTracker`, `ListeningProgress`, `WordTimings`, `SurahTimeline`,
  `ArabicWords`, `WordPointer`, `AyahRefParser`, `SurahSearch`, `tileStateOf`, `QuranTextParser`
  `AudioTimingParser` and `WordMeaningsParser` are plain functions/objects tested without Android.
  Robolectric tests check every ayah's bundled word timings and word meanings against its text, and
  every queued file's length.
- **Shared UI on the JVM** — `:shared`'s tests (`src/jvmTest`) run without Android: its
  ViewModels against the fakes, and its screens as Roborazzi screenshots on Compose Desktop, which
  draws through Skia as iOS does (`phoneSnapshot`: a phone-sized window with the sky's clock held
  still). Goldens live in `shared/src/jvmTest/screenshots/` (night and dawn, the reader reading and
  in lyrics mode, the player); record them with `./gradlew :shared:recordRoborazziJvm` and verify
  with `:shared:verifyRoborazziJvm`. `ArchesFramesRecorderTest` writes the sky and arches' frames for
  reviewing the motion as a video (only with `ARCHES_FRAMES` set).
- **Robolectric** for everything touching Android (sdk 36, pinned per module in
  `src/test/resources/robolectric.properties`; its Android runtime is a Gradle dependency, so the tests
  need no network): `:app`'s activity, services and watch sync, the
  adapters, and the watch's screens (Compose UI tests).
- **Android screenshot tests** — Roborazzi on Robolectric for the watch (every screen at both round
  sizes) and `:core:designsystem`'s specimens. Goldens live in `<module>/src/test/screenshots/` and
  are verified on every test run; the watch's helper (`dev.sadakat.qiraat.wear.testing.wearSnapshot`)
  also runs the accessibility checks (touch targets, contrast, labels).
- **Media3 test utils** (`media3-test-utils-robolectric`: `TestExoPlayerBuilder`,
  `TestPlayerRunHelper`) drive `ExoQuranPlayer` against a real, clock-controlled player in
  `:core:data`'s tests.
- **Coroutines** — `kotlinx-coroutines-test` (`runTest`) and Turbine (`flow.test { }`).
- **Architecture tests** — `:architecture-test` holds the Konsist rules: domain purity
  (`DomainIsolationTest`), presentation isolation (`PresentationIsolationTest`), ViewModel shape
  (in a presentation package, `@HiltViewModel` in the Android apps, one immutable
  `StateFlow<UiState>`, no `Context`, no public `MutableStateFlow` — `ViewModelArchitectureTest`,
  `UiStateArchitectureTest`), `*Test` naming (`TestNamingArchitectureTest`), design-token use in
  `:app` and `:wear` (`DesignTokenUsageTest`), the design system's purity and single font source
  (`DesignSystemArchitectureTest`), and Wear Material 3 only on the watch, no Wear libraries on the
  phone (`MaterialLibraryTest`). They read all modules' sources, so after changing another
  module's sources force a re-run: `./gradlew :architecture-test:test --rerun-tasks`.
- **Coverage** — Kover: every module has line and branch floors (`coverageFloors` in the root
  build) plus an aggregate floor; see [QUALITY.md](QUALITY.md).

`./gradlew qualityGate` runs all of this plus spotless, detekt and lint — see [QUALITY.md](QUALITY.md).
