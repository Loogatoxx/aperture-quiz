package pt.ipt.aperturequiz.ui.tema

import androidx.compose.material3.Typography
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import pt.ipt.aperturequiz.R

/*
 * Três letras, cada uma com o seu papel. Vão dentro da aplicação (`res/font`), para o aspeto ser o
 * mesmo em todos os telemóveis, e têm todas licença livre (SIL Open Font License; os textos estão
 * em `docs/licencas/`).
 *
 *  - Cinzel: versaletes clássicas, como as legendas de uma carta celeste. Títulos, botões e
 *    rótulos. Só tem maiúsculas e versaletes, por isso nunca leva texto comprido; e nunca leva
 *    algarismos, porque nela o 1 é igual à letra I e o 0 quase igual à letra O (ver
 *    [comAlgarismosLegiveis]).
 *  - Spectral: serifada desenhada para ecrã. Todo o texto que se lê: perguntas, opções, explicações.
 *  - JetBrains Mono: largura fixa, com o zero cortado. Só o código da sala, que tem de se ditar sem
 *    confundir o zero com a letra O.
 */

/**
 * A Cinzel é uma letra «variável»: um só ficheiro com todos os pesos, do normal ao muito carregado.
 * Cada peso pede-se pelo número (500 é médio, 700 é negro). (O Compose ainda marca como
 * experimental a maneira de pedir um peso a uma letra variável; funciona desde o Android 8.)
 */
@OptIn(ExperimentalTextApi::class)
private fun cinzel(peso: FontWeight) = Font(R.font.cinzel, weight = peso, variationSettings = FontVariation.Settings(FontVariation.weight(peso.weight)))

/** Títulos, botões e rótulos. */
val Versaletes = FontFamily(cinzel(FontWeight.Medium), cinzel(FontWeight.SemiBold), cinzel(FontWeight.Bold))

/** Todo o texto que se lê. */
val LetraDeTexto = FontFamily(
    Font(R.font.spectral_regular, FontWeight.Normal),
    Font(R.font.spectral_medium, FontWeight.Medium),
    Font(R.font.spectral_semibold, FontWeight.SemiBold),
)

/**
 * O código da sala: cada carácter com a mesma largura. Por omissão o zero desta letra leva um ponto
 * ao centro; com [ZERO_CORTADO] leva o traço diagonal, que se distingue ainda melhor da letra O.
 */
val LetraDeCodigo = FontFamily(Font(R.font.jetbrains_mono_bold, FontWeight.Bold))

/**
 * As maiúsculas da Cinzel têm variantes com floreado (`ss01`: a perna comprida do A, a cauda do Q).
 * Usam-se num sítio só, o nome da aplicação no ecrã inicial.
 */
private const val MAIUSCULAS_FLOREADAS = "ss01"

private fun versaletes(tamanho: Int, linha: Int, espaco: Double, peso: FontWeight = FontWeight.SemiBold) =
    TextStyle(fontFamily = Versaletes, fontWeight = peso, fontSize = tamanho.sp, lineHeight = linha.sp, letterSpacing = espaco.sp)

private fun texto(tamanho: Int, linha: Int, peso: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = LetraDeTexto, fontWeight = peso, fontSize = tamanho.sp, lineHeight = linha.sp, letterSpacing = 0.sp)

/**
 * A tipografia da aplicação. Os nomes são os do Material 3; o que cada um veste:
 *
 *  - `display` e `headlineMedium`: títulos de ecrã, em versaletes; `headlineLarge`: o nome da
 *    aplicação, com as maiúsculas floreadas;
 *  - `headlineSmall`: o texto da pergunta e os títulos compridos, na letra de texto (carregada);
 *  - `titleLarge`: títulos mais pequenos (diálogos, o circuito); `titleSmall`: cabeçalhos de secção;
 *  - `titleMedium`: texto com peso (opções de resposta, resposta certa);
 *  - `body`: texto corrido; `labelLarge`: botões e rótulos, em versaletes.
 *
 * A letra de texto é um ponto maior do que o costume do Material: as serifadas leem-se mais pequenas.
 */
val Tipografia: Typography = Typography(
    displayLarge = versaletes(48, 56, 1.0),
    displayMedium = versaletes(40, 48, 1.0),
    displaySmall = versaletes(34, 42, 2.0),
    headlineLarge = versaletes(30, 38, 1.5).copy(fontFeatureSettings = MAIUSCULAS_FLOREADAS),
    headlineMedium = versaletes(25, 33, 1.0),
    headlineSmall = texto(24, 32, FontWeight.SemiBold),
    titleLarge = versaletes(22, 28, 1.0),
    titleMedium = texto(18, 26, FontWeight.SemiBold),
    titleSmall = versaletes(15, 22, 1.2),
    bodyLarge = texto(17, 25),
    bodyMedium = texto(15, 22),
    bodySmall = texto(13, 19),
    labelLarge = versaletes(15, 20, 1.0),
    labelMedium = texto(13, 18, FontWeight.Medium),
    labelSmall = texto(12, 16, FontWeight.Medium),
)

/** Números que se leem sozinhos (o tempo que falta, os pontos, os lugares): na letra de texto, carregada. */
val EstiloDeNumero: TextStyle = texto(22, 28, FontWeight.SemiBold)

/**
 * Num texto em versaletes, os algarismos passam para a letra de texto. Na Cinzel, «10» lê-se «IO»:
 * o 1 é um traço igual à letra I e o 0 um círculo igual à letra O, em qualquer das variantes que a
 * letra traz. As palavras ficam em versaletes; só os algarismos mudam de letra.
 */
fun String.comAlgarismosLegiveis(): AnnotatedString = buildAnnotatedString {
    append(this@comAlgarismosLegiveis)
    for (algarismos in SEGUIDAS_DE_ALGARISMOS.findAll(this@comAlgarismosLegiveis)) {
        addStyle(SpanStyle(fontFamily = LetraDeTexto, fontWeight = FontWeight.SemiBold), algarismos.range.first, algarismos.range.last + 1)
    }
}

private val SEGUIDAS_DE_ALGARISMOS = Regex("[0-9]+")

/** A característica da JetBrains Mono que troca o zero com ponto pelo zero cortado por um traço. */
const val ZERO_CORTADO = "zero"
