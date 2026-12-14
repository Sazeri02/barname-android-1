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
import com.barname.prism.model.PitchColors

object PrismColors {
    /** Night-sky base of the play surface. */
    val Ink = Color(0xFF0E1030)
    val InkDeep = Color(0xFF080A20)
    /** Raised glass: panels, pills. */
    val Dusk = Color(0xFF1C1F4A)
    val Haze = Color(0xFF2C3068)
    /** Secondary text. */
    val Mist = Color(0xFFA9B0E0)
    /** Primary text. */
    val Paper = Color(0xFFF2F0FF)

    /** One octave of the pitch spectrum, C to B, for hairlines and accents. */
    val spectrum: List<Color> = List(13) { PitchColors.glow(it.toFloat()) }

    fun spectrumBrush(): Brush = Brush.horizontalGradient(spectrum)
}

object PrismType {
    val Display = FontFamily(
        Font(R.font.unbounded_medium, FontWeight.Medium),
        Font(R.font.unbounded_bold, FontWeight.Bold),
    )
    val Body = FontFamily(
        Font(R.font.barlow_regular, FontWeight.Normal),
        Font(R.font.barlow_medium, FontWeight.Medium),
        Font(R.font.barlow_semibold, FontWeight.SemiBold),
    )

    val wordmark = TextStyle(
        fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 19.sp,
        letterSpacing = (-0.01).em,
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
    val control = TextStyle(
        fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 15.sp,
        letterSpacing = 0.01.em,
    )
    val label = TextStyle(
        fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 13.sp,
        letterSpacing = 0.02.em, color = PrismColors.Mist,
    )
    val value = TextStyle(
        fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
    )
    val laneLabel = TextStyle(
        fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 14.sp,
        color = PrismColors.Mist,
    )
    val hint = TextStyle(
        fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 17.sp,
        letterSpacing = 0.01.em, color = PrismColors.Mist,
    )
}
