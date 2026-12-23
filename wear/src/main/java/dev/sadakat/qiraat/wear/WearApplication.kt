package dev.sadakat.qiraat.wear

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import dev.sadakat.qiraat.core.data.link.HifzSync
import dev.sadakat.qiraat.wear.network.WifiForDownloads
import dev.sadakat.qiraat.wear.sync.BanglaVoiceSync
import dev.sadakat.qiraat.wear.sync.ListeningPublisher
import dev.sadakat.qiraat.wear.tile.TileRefresher
import javax.inject.Inject

@HiltAndroidApp
class WearApplication : Application() {

    @Inject
    lateinit var wifiForDownloads: WifiForDownloads

    @Inject
    lateinit var tileRefresher: TileRefresher

    @Inject
    lateinit var listeningPublisher: ListeningPublisher

    @Inject
    lateinit var banglaVoiceSync: BanglaVoiceSync

    @Inject
    lateinit var hifzSync: HifzSync

    override fun onCreate() {
        super.onCreate()
        wifiForDownloads.start()
        tileRefresher.start()
        listeningPublisher.start()
        banglaVoiceSync.start()
        hifzSync.start()
    }
}
