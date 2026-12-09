package pt.ipt.aperturequiz.ui.tema

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * Duas letras, cada uma com o seu papel: uma serifada, com o ar das legendas de uma carta celeste,
 * para títulos, códigos e números grandes; e a letra sem serifa do telemóvel, muito legível, para o
 * resto. São as letras do próprio Android (não é preciso incluir nenhum ficheiro na aplicação).
 */

private val Serifada = FontFamily.Serif

private val base = Typography()

/** A tipografia da aplicação: os tamanhos do Material 3, com os títulos em letra serifada. */
val Tipografia: Typography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = Serifada),
    displayMedium = base.displayMedium.copy(fontFamily = Serifada),
    displaySmall = base.displaySmall.copy(fontFamily = Serifada, letterSpacing = 1.sp),
    headlineLarge = base.headlineLarge.copy(fontFamily = Serifada),
    headlineMedium = base.headlineMedium.copy(fontFamily = Serifada),
    headlineSmall = base.headlineSmall.copy(fontFamily = Serifada),
    titleLarge = base.titleLarge.copy(fontFamily = Serifada),
    titleMedium = base.titleMedium.copy(fontFamily = Serifada, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 26.sp),
)
