package dev.sadakat.qiraat

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import dev.sadakat.qiraat.core.data.link.HifzSync
import dev.sadakat.qiraat.watch.BanglaVoiceSync
import dev.sadakat.qiraat.watch.KhatmSync
import dev.sadakat.qiraat.watch.ListeningSync
import dev.sadakat.qiraat.widget.WidgetUpdater
import javax.inject.Inject

@HiltAndroidApp
class QiraatApplication : Application() {

    @Inject
    lateinit var listeningSync: ListeningSync

    @Inject
    lateinit var banglaVoiceSync: BanglaVoiceSync

    @Inject
    lateinit var widgetUpdater: WidgetUpdater

    @Inject
    lateinit var khatmSync: KhatmSync

    @Inject
    lateinit var hifzSync: HifzSync

    override fun onCreate() {
        super.onCreate()
        listeningSync.start()
        banglaVoiceSync.start()
        widgetUpdater.start()
        khatmSync.start()
        hifzSync.start()
    }
}
