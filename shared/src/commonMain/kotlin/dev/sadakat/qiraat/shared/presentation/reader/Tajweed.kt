package dev.sadakat.qiraat.shared.presentation.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import dev.sadakat.qiraat.core.domain.model.TajweedMark
import dev.sadakat.qiraat.core.domain.model.TajweedRule
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.shared.designsystem.Celestial
import dev.sadakat.qiraat.shared.designsystem.kit.CelestialSheet
import dev.sadakat.qiraat.shared.designsystem.kit.QuietButton
import dev.sadakat.qiraat.shared.designsystem.kit.ToggleRow
import dev.sadakat.qiraat.shared.presentation.components.RecitedArabicText
import dev.sadakat.qiraat.shared.resources.Res
import dev.sadakat.qiraat.shared.resources.tajweed_detail
import dev.sadakat.qiraat.shared.resources.tajweed_ghunnah
import dev.sadakat.qiraat.shared.resources.tajweed_ghunnah_detail
import dev.sadakat.qiraat.shared.resources.tajweed_idgham
import dev.sadakat.qiraat.shared.resources.tajweed_idgham_detail
import dev.sadakat.qiraat.shared.resources.tajweed_ikhfa
import dev.sadakat.qiraat.shared.resources.tajweed_ikhfa_detail
import dev.sadakat.qiraat.shared.resources.tajweed_iqlab
import dev.sadakat.qiraat.shared.resources.tajweed_iqlab_detail
import dev.sadakat.qiraat.shared.resources.tajweed_legend
import dev.sadakat.qiraat.shared.resources.tajweed_madd_2
import dev.sadakat.qiraat.shared.resources.tajweed_madd_246
import dev.sadakat.qiraat.shared.resources.tajweed_madd_246_detail
import dev.sadakat.qiraat.shared.resources.tajweed_madd_2_detail
import dev.sadakat.qiraat.shared.resources.tajweed_madd_45
import dev.sadakat.qiraat.shared.resources.tajweed_madd_45_detail
import dev.sadakat.qiraat.shared.resources.tajweed_madd_6
import dev.sadakat.qiraat.shared.resources.tajweed_madd_6_detail
import dev.sadakat.qiraat.shared.resources.tajweed_note
import dev.sadakat.qiraat.shared.resources.tajweed_qalqalah
import dev.sadakat.qiraat.shared.resources.tajweed_qalqalah_detail
import dev.sadakat.qiraat.shared.resources.tajweed_silent
import dev.sadakat.qiraat.shared.resources.tajweed_silent_detail
import dev.sadakat.qiraat.shared.resources.tajweed_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The switch for tajweed colours and, while they are on, the way to what each one means. */
@Composable
fun TajweedSetting(on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    var legend by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        ToggleRow(
            title = stringResource(Res.string.tajweed_title),
            detail = stringResource(Res.string.tajweed_detail),
            checked = on,
            onCheckedChange = onChange,
            modifier = Modifier.testTag("tajweed_toggle"),
        )
        if (on) {
            QuietButton(
                stringResource(Res.string.tajweed_legend),
                onClick = { legend = true },
                modifier = Modifier.testTag("tajweed_legend_open"),
            )
        }
        if (legend) {
            CelestialSheet(onDismiss = { legend = false }, modifier = Modifier.testTag("tajweed_legend")) {
                TajweedLegend()
            }
        }
    }
}

/** Every colour on an example from the Quran, with its rule's name and what the reader does there. */
@Composable
internal fun TajweedLegend(modifier: Modifier = Modifier) {
    val colors = Celestial.colors
    Column(modifier.fillMaxWidth()) {
        BasicText(
            stringResource(Res.string.tajweed_legend),
            style = Celestial.type.headline.copy(color = colors.ink),
        )
        Spacer(Modifier.height(Celestial.spacing.sm))
        for (row in LEGEND) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = Celestial.spacing.xs).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    BasicText(
                        stringResource(row.name),
                        style = Celestial.type.title.copy(color = colors.tajweed.of(row.mark.rule)),
                    )
                    BasicText(
                        stringResource(row.detail),
                        style = Celestial.type.caption.copy(color = colors.inkMuted),
                    )
                }
                Spacer(Modifier.width(Celestial.spacing.md))
                RecitedArabicText(
                    row.example,
                    WordPointer.Off,
                    Celestial.quran.title,
                    textAlign = TextAlign.Right,
                    tajweed = listOf(row.mark),
                )
            }
        }
        Spacer(Modifier.height(Celestial.spacing.sm))
        BasicText(
            stringResource(Res.string.tajweed_note),
            style = Celestial.type.caption.copy(color = colors.inkMuted),
        )
    }
}

private class LegendRow(
    val mark: TajweedMark,
    val example: String,
    val name: StringResource,
    val detail: StringResource,
)

/** Words of the app's own text (Al-Fatiha and the last surahs, where they have the rule). */
private val LEGEND = listOf(
    LegendRow(
        TajweedMark(0, 1, TajweedRule.SILENT),
        "ٱللَّهِ",
        Res.string.tajweed_silent,
        Res.string.tajweed_silent_detail,
    ),
    LegendRow(
        TajweedMark(9, 10, TajweedRule.MADD_2),
        "ٱلرَّحْمَٰنِ",
        Res.string.tajweed_madd_2,
        Res.string.tajweed_madd_2_detail,
    ),
    LegendRow(
        TajweedMark(7, 8, TajweedRule.MADD_2_4_6),
        "ٱلرَّحِيمِ",
        Res.string.tajweed_madd_246,
        Res.string.tajweed_madd_246_detail,
    ),
    LegendRow(
        TajweedMark(4, 6, TajweedRule.MADD_4_5),
        "يَدَآ أَبِى",
        Res.string.tajweed_madd_45,
        Res.string.tajweed_madd_45_detail,
    ),
    LegendRow(
        TajweedMark(5, 7, TajweedRule.MADD_6),
        "ٱلضَّآلِّينَ",
        Res.string.tajweed_madd_6,
        Res.string.tajweed_madd_6_detail,
    ),
    LegendRow(
        TajweedMark(2, 5, TajweedRule.GHUNNAH),
        "ٱلنَّاسِ",
        Res.string.tajweed_ghunnah,
        Res.string.tajweed_ghunnah_detail,
    ),
    LegendRow(
        TajweedMark(4, 9, TajweedRule.IDGHAM),
        "يَكُن لَّهُۥ",
        Res.string.tajweed_idgham,
        Res.string.tajweed_idgham_detail,
    ),
    LegendRow(
        TajweedMark(2, 6, TajweedRule.IKHFA),
        "مِن شَرِّ",
        Res.string.tajweed_ikhfa,
        Res.string.tajweed_ikhfa_detail,
    ),
    LegendRow(
        TajweedMark(5, 7, TajweedRule.IQLAB),
        "لَيُنۢبَذَنَّ",
        Res.string.tajweed_iqlab,
        Res.string.tajweed_iqlab_detail,
    ),
    LegendRow(
        TajweedMark(7, 8, TajweedRule.QALQALAH),
        "ٱلْفَلَقِ",
        Res.string.tajweed_qalqalah,
        Res.string.tajweed_qalqalah_detail,
    ),
)
