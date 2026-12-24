// Generated from design/tokens.json by scripts/build_tokens.py. Don't edit: change the tokens and run it.

package dev.sadakat.qiraat.shared.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.sadakat.qiraat.shared.designsystem.arches.ArchesColors

/** The colour sets: Night and Dawn. */
object CelestialPalette {

    val night = CelestialColors(
        isNight = true,
        sky = SkyColors(
            top = Color(0xFF0A1036),
            bottom = Color(0xFF07251F),
            nebula = Color(0x405B6BE0),
            glow = Color(0x33E8B860),
            star = Color(0xFFFFF4DC),
            additive = true,
        ),
        arches = ArchesColors(
            line = Color(0xFFF2D08A),
            ripple = Color(0xFFB98E4A),
            core = Color(0xFFFFF8E7),
            glow = Color(0xFFF0B85A),
            spark = Color(0xFFFFE2A8),
            additive = true,
        ),
        ink = Color(0xFFF4ECDD),
        inkMuted = Color(0xFFC9C2B4),
        inkFaint = Color(0xFFA59F90),
        accent = Color(0xFFE3BC6A),
        accentBright = Color(0xFFF2D08A),
        accentSoft = Color(0x33E3BC6A),
        wordMeaning = Color(0xFFF2D08A),
        onAccent = Color(0xFF1A1405),
        glass = Color(0x14FFFFFF),
        glassStrong = Color(0x29FFFFFF),
        glassEdge = Color(0x24FFFFFF),
        glassHighlight = Color(0x4DF2D08A),
        chrome = Color(0xF0121A33),
        scrim = Color(0xB3050816),
        arabic = Color(0xFFF7EEDB),
        arabicUpcoming = Color(0x6BF7EEDB),
        track = Color(0x4D8A8577),
        mark = Color(0x80A59F90),
        starOutline = Color(0x99A59F90),
        cardShadow = Color(0x00000000),
        focus = Color(0x33E3BC6A),
        tajweed = TajweedColors(
            silent = Color(0xFFC7D0E4),
            madd2 = Color(0xFFFFC581),
            madd246 = Color(0xFFFFC2AE),
            madd45 = Color(0xFFFFBFCC),
            madd6 = Color(0xFFFFBBEE),
            ghunnah = Color(0xFF86E2A0),
            idgham = Color(0xFF87DEDE),
            ikhfa = Color(0xFFACD4FF),
            iqlab = Color(0xFFD9C7FF),
            qalqalah = Color(0xFFD9E36B),
        ),
        fadedAlpha = 0.36f,
    )

    val dawn = CelestialColors(
        isNight = false,
        sky = SkyColors(
            top = Color(0xFFEADCC2),
            bottom = Color(0xFFF1E8D8),
            nebula = Color(0x33C9A46E),
            glow = Color(0x40E6B867),
            star = Color(0x80A8762A),
            additive = false,
        ),
        arches = ArchesColors(
            line = Color(0xFFA87422),
            ripple = Color(0xFFCFAE78),
            core = Color(0xFFFFD27A),
            glow = Color(0xFFF2B65C),
            spark = Color(0xFFD08A22),
            additive = false,
        ),
        ink = Color(0xFF1D1A16),
        inkMuted = Color(0xFF4A4236),
        inkFaint = Color(0xFF655C4D),
        accent = Color(0xFF7A500C),
        accentBright = Color(0xFF98671B),
        accentSoft = Color(0x297A500C),
        wordMeaning = Color(0xFF6B4509),
        onAccent = Color(0xFFFFF8EC),
        glass = Color(0xFFFFFBF3),
        glassStrong = Color(0xFFFFFBF3),
        glassEdge = Color(0xFFD9C49C),
        glassHighlight = Color(0xFFFFFFFF),
        chrome = Color(0xFAFFFBF3),
        scrim = Color(0x80F1E8D8),
        arabic = Color(0xFF1B1712),
        arabicUpcoming = Color(0x991B1712),
        track = Color(0xFFD8CBB2),
        mark = Color(0x80655C4D),
        starOutline = Color(0x99655C4D),
        cardShadow = Color(0x33704A10),
        focus = Color(0xCCFFFBF3),
        tajweed = TajweedColors(
            silent = Color(0xFF515A73),
            madd2 = Color(0xFF864D00),
            madd246 = Color(0xFF9F3A00),
            madd45 = Color(0xFFAF1F39),
            madd6 = Color(0xFF94177A),
            ghunnah = Color(0xFF1B6833),
            idgham = Color(0xFF0A6266),
            ikhfa = Color(0xFF1B55AC),
            iqlab = Color(0xFF6637B0),
            qalqalah = Color(0xFF585F00),
        ),
        fadedAlpha = 0.55f,
    )
}

/** The steps of [CelestialSpacing]. */
internal object SpacingValues {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val gutter = 20.dp
}

/** The corners and shared sizes of [CelestialShapes]. */
internal object ShapeValues {
    val card = 28.dp
    val tile = 22.dp
    val control = 16.dp
    val barHeight = 64.dp
    val touchTarget = 48.dp
    val hairline = 1.dp
}

/** The styles of [CelestialType]. */
internal object LatinValues {
    val display = LatinValue(
        serif = true,
        weight = 500,
        size = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.01).em,
    )
    val headline = LatinValue(
        serif = true,
        weight = 500,
        size = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.01).em,
    )
    val title = LatinValue(
        serif = false,
        weight = 600,
        size = 17.sp,
        lineHeight = 22.sp,
    )
    val body = LatinValue(
        serif = false,
        weight = 400,
        size = 15.sp,
        lineHeight = 22.sp,
    )
    val label = LatinValue(
        serif = false,
        weight = 600,
        size = 13.sp,
        lineHeight = 16.sp,
    )
    val eyebrow = LatinValue(
        serif = false,
        weight = 700,
        size = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.14.em,
    )
    val caption = LatinValue(
        serif = false,
        weight = 400,
        size = 13.sp,
        lineHeight = 18.sp,
    )
}

/** The styles of [QuranType]. */
internal object QuranValues {
    val display = QuranValue(
        size = 34.sp,
        lineHeight = 64.sp,
    )
    val body = QuranValue(
        size = 26.sp,
        lineHeight = 50.sp,
    )
    val title = QuranValue(
        size = 24.sp,
        lineHeight = 44.sp,
    )
    val label = QuranValue(
        size = 18.sp,
        lineHeight = 32.sp,
    )
}
