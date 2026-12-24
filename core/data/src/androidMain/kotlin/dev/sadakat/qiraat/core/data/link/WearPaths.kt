package dev.sadakat.qiraat.core.data.link

object WearPaths {
    /** Phone → watch message: download a surah on the watch. Payload: QuranDownloadMessage JSON. */
    const val QURAN_DOWNLOAD = "/quran/download"

    /**
     * Watch → phone data item: what the watch heard ([ListeningSnapshotMessage] JSON in the
     * [LISTENING_ASSET] asset). One item per watch, kept up to date; the phone adds it to its own.
     */
    const val LISTENING = "/quran/listening"

    /** Phone → watch data item: the listening history was reset ([ListeningResetMessage] JSON in [LISTENING_ASSET]). */
    const val LISTENING_RESET = "/quran/listening/reset"

    /**
     * Phone → watch data item: the voices to recite with, the Bangla one (its code in [BANGLA_VOICE_KEY])
     * and the Arabic reciter ([ARABIC_RECITER_KEY], which older watches ignore and older phones leave out).
     * A data item, not a message, so a watch that was away gets the voice when it reconnects.
     */
    const val BANGLA_VOICE = "/quran/bangla-voice"

    /**
     * Phone → watch data item: the Khatm plan's portions ([KhatmMessage] JSON in the [KHATM_ASSET] asset).
     * A data item, so the watch's tile can read it whenever it is drawn, also away from the phone.
     */
    const val KHATM = "/quran/khatm"

    /** The asset key holding the Khatm item's payload. */
    const val KHATM_ASSET = "payload"

    /**
     * Phone → watch data item: the memorising plan with every ayah's record ([HifzMessage] JSON in the
     * [HIFZ_ASSET] asset), and watch → phone the same with what was revised on the watch, one item per watch.
     */
    const val HIFZ = "/quran/hifz"
    const val HIFZ_WATCH = "/quran/hifz/watch"

    /** The asset key holding the memorising items' payload. */
    const val HIFZ_ASSET = "payload"

    /** The asset key holding a listening item's payload (assets have no size limit, unlike data maps). */
    const val LISTENING_ASSET = "payload"

    /** The data map key holding the Bangla voice item's payload (a voice code is tiny, unlike a snapshot). */
    const val BANGLA_VOICE_KEY = "voice"
    const val ARABIC_RECITER_KEY = "reciter"

    // Capability names (declared in each app's res/values/wear.xml). They keep the app's former
    // name: a phone and a watch on different versions must still find each other.
    const val CAPABILITY_PHONE_APP = "qandeel_phone_app"
    const val CAPABILITY_WATCH_APP = "qandeel_watch_app"
}
