package dev.sadakat.qiraat.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.sadakat.qiraat.core.data.hadith.androidHadithLibrary
import dev.sadakat.qiraat.core.data.quranAssets
import dev.sadakat.qiraat.core.data.text.AssetQuranText
import dev.sadakat.qiraat.core.data.text.AssetTafsir
import dev.sadakat.qiraat.core.data.text.AssetTajweedMarks
import dev.sadakat.qiraat.core.data.text.AssetWordRoots
import dev.sadakat.qiraat.core.data.translation.androidTranslations
import dev.sadakat.qiraat.core.domain.repository.HadithLibrary
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import dev.sadakat.qiraat.core.domain.repository.Tafsir
import dev.sadakat.qiraat.core.domain.repository.TajweedMarks
import dev.sadakat.qiraat.core.domain.repository.Translations
import dev.sadakat.qiraat.core.domain.repository.WordRoots
import dev.sadakat.qiraat.core.domain.translation.TranslatedQuranText
import javax.inject.Singleton

/** The Quran's text, the translations to read it in, and the hadith. */
@Module
@InstallIn(SingletonComponent::class)
object TextModule {

    @Provides
    @Singleton
    fun provideTranslations(@ApplicationContext context: Context): Translations = androidTranslations(context)

    @Provides
    @Singleton
    fun provideHadith(@ApplicationContext context: Context): HadithLibrary = androidHadithLibrary(context)

    @Provides
    @Singleton
    fun provideQuranText(
        @ApplicationContext context: Context,
        translations: Translations,
        settings: QuranSettings,
    ): QuranText = TranslatedQuranText(AssetQuranText(context.quranAssets()), translations, settings)

    @Provides
    @Singleton
    fun provideTajweedMarks(@ApplicationContext context: Context): TajweedMarks =
        AssetTajweedMarks(context.quranAssets())

    @Provides
    @Singleton
    fun provideWordRoots(@ApplicationContext context: Context): WordRoots = AssetWordRoots(context.quranAssets())

    @Provides
    @Singleton
    fun provideTafsir(@ApplicationContext context: Context): Tafsir = AssetTafsir(context.quranAssets())
}
