package com.barname.prism.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.barname.prism.R
import com.barname.prism.model.*

object PrismColors {
    /** Night-sky base of the play surface. */
    val Ink = Color(0xFF0B0C18)
    val InkDeep = Color(0xFF070812)
    /** Raised glass: panels, pills. */
    val Dusk = Color(0xFF191B30)
    val Haze = Color(0xFF292941)
    /** Secondary text. */
    val Mist = Color(0xFFB8BCD8)
    /** Primary text. */
    val Paper = Color(0xFFFAF9FF)

    /** One octave of the pitch spectrum, C to B, for hairlines and accents. */
    val spectrum: List<Color> = List(13) { PitchColors.glow(it.toFloat()) }

    fun spectrumBrush(): Brush = Brush.horizontalGradient(spectrum)

    /** Fill for glass controls: lit from above, settling into the night. */
    val glassFill: Brush = Brush.verticalGradient(
        listOf(Color(0xFF282A41).copy(alpha = 0.82f), Dusk.copy(alpha = 0.74f), InkDeep.copy(alpha = 0.7f)),
    )

    /** Rim of glass controls: a bright top edge fading round the sides. */
    val glassRim: Brush = Brush.verticalGradient(
        listOf(Paper.copy(alpha = 0.26f), Paper.copy(alpha = 0.06f), Paper.copy(alpha = 0.10f)),
    )
}

object PrismType {
    private val vazir = FontFamily(
        Font(R.font.vazir_medium, FontWeight.Medium),
        Font(R.font.vazir_bold, FontWeight.Bold),
    )
    val Display = if (persian) vazir else FontFamily(
        Font(R.font.unbounded_medium, FontWeight.Medium),
        Font(R.font.unbounded_bold, FontWeight.Bold),
    )
    val Body = if (persian) vazir else FontFamily(
        Font(R.font.barlow_regular, FontWeight.Normal),
        Font(R.font.barlow_medium, FontWeight.Medium),
        Font(R.font.barlow_semibold, FontWeight.SemiBold),
    )

    val wordmark = TextStyle(
        fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 19.sp,
        letterSpacing = 0.em,
    )
    val presetName = TextStyle(
        fontFamily = Display, fontWeight = FontWeight.Medium, fontSize = 14.sp,
        letterSpacing = 0.em,
    )
    val groupTitle = TextStyle(
        fontFamily = Display, fontWeight = FontWeight.Medium, fontSize = 12.sp,
    )
    val noteBloom = TextStyle(
        fontFamily = Display, fontWeight = FontWeight.Medium, fontSize = 24.sp,
        color = PrismColors.Paper,
    )
    val chordBloom = TextStyle(
        fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 26.sp,
        letterSpacing = 0.em, color = PrismColors.Paper,
    )
    val bubble = TextStyle(
        fontFamily = Display, fontWeight = FontWeight.Medium, fontSize = 15.sp,
        color = PrismColors.Paper,
    )
    val control = TextStyle(
        fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 15.sp,
        letterSpacing = 0.em,
    )
    val label = TextStyle(
        fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 13.sp,
        letterSpacing = 0.em, color = PrismColors.Mist,
    )
    val caption = TextStyle(
        fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 12.sp,
        letterSpacing = 0.em, color = PrismColors.Mist,
    )
    val value = TextStyle(
        fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
    )
    val laneLabel = TextStyle(
        fontFamily = Display, fontWeight = FontWeight.Medium, fontSize = 13.sp,
        color = PrismColors.Mist,
    )
    val hint = TextStyle(
        fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 17.sp,
        letterSpacing = 0.em, color = PrismColors.Mist,
    )
}
