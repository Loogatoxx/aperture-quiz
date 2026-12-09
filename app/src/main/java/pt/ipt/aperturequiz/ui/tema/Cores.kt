package pt.ipt.aperturequiz.ui.tema

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * As duas paletas da aplicação. São poucas cores, cada uma com uma função fixa, iguais nos dois
 * temas na função e diferentes só no valor:
 *
 *  - fundo e texto: papel e tinta (claro), céu e luz suave (escuro);
 *  - um único destaque, âmbar: a ação principal de cada ecrã e o alvo atual do circuito;
 *  - verde-água: o que já está ativado ou certo;
 *  - vermelho-tijolo: erros.
 *
 * Os valores foram escolhidos com o contraste medido (ui/tema/CoresTest): texto normal com pelo
 * menos 4,5 para 1 sobre o fundo em que aparece, nos dois temas.
 */

/** Tema claro, «carta celeste»: papel quente, traço a tinta. */
val CartaCeleste: ColorScheme = lightColorScheme(
    primary = Color(0xFF8C5A00),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF2DCAE),
    onPrimaryContainer = Color(0xFF2C1C00),
    inversePrimary = Color(0xFFF2B84B),
    secondary = Color(0xFF1F6B63),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDE5DE),
    onSecondaryContainer = Color(0xFF06302B),
    tertiary = Color(0xFF1F6B63),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCDE5DE),
    onTertiaryContainer = Color(0xFF06302B),
    background = Color(0xFFF4EEDF),
    onBackground = Color(0xFF1C2633),
    surface = Color(0xFFF4EEDF),
    onSurface = Color(0xFF1C2633),
    surfaceVariant = Color(0xFFE7DEC8),
    onSurfaceVariant = Color(0xFF4E5563),
    surfaceTint = Color(0xFF8C5A00),
    inverseSurface = Color(0xFF2A3340),
    inverseOnSurface = Color(0xFFF4EEDF),
    error = Color(0xFFA23B2A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF5D9D0),
    onErrorContainer = Color(0xFF4A1208),
    outline = Color(0xFF7D7358),
    outlineVariant = Color(0xFFCFC3A6),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFBF7EC),
    surfaceDim = Color(0xFFE0D7C2),
    surfaceContainerLowest = Color(0xFFFBF7EC),
    surfaceContainerLow = Color(0xFFF7F2E5),
    surfaceContainer = Color(0xFFF0E9D8),
    surfaceContainerHigh = Color(0xFFEAE2CF),
    surfaceContainerHighest = Color(0xFFE4DBC6),
)

/** Tema escuro, «céu noturno»: azul muito escuro (não roxo), linhas claras, âmbar com luz própria. */
val CeuNoturno: ColorScheme = darkColorScheme(
    primary = Color(0xFFF2B84B),
    onPrimary = Color(0xFF2B1B00),
    primaryContainer = Color(0xFF5C3D00),
    onPrimaryContainer = Color(0xFFFFDFA3),
    inversePrimary = Color(0xFF8C5A00),
    secondary = Color(0xFF7FD1C3),
    onSecondary = Color(0xFF00382F),
    secondaryContainer = Color(0xFF0F4F47),
    onSecondaryContainer = Color(0xFFA9EDE0),
    tertiary = Color(0xFF7FD1C3),
    onTertiary = Color(0xFF00382F),
    tertiaryContainer = Color(0xFF0F4F47),
    onTertiaryContainer = Color(0xFFA9EDE0),
    background = Color(0xFF0E1726),
    onBackground = Color(0xFFECE7DA),
    surface = Color(0xFF0E1726),
    onSurface = Color(0xFFECE7DA),
    surfaceVariant = Color(0xFF1E2A40),
    onSurfaceVariant = Color(0xFFB8C0CF),
    surfaceTint = Color(0xFFF2B84B),
    inverseSurface = Color(0xFFECE7DA),
    inverseOnSurface = Color(0xFF1C2633),
    error = Color(0xFFF0907E),
    onError = Color(0xFF4A1208),
    errorContainer = Color(0xFF6E2315),
    onErrorContainer = Color(0xFFFFDAD2),
    outline = Color(0xFF7C89A0),
    outlineVariant = Color(0xFF33405A),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF2A364D),
    surfaceDim = Color(0xFF0E1726),
    surfaceContainerLowest = Color(0xFF0A111D),
    surfaceContainerLow = Color(0xFF121C2D),
    surfaceContainer = Color(0xFF162134),
    surfaceContainerHigh = Color(0xFF1C283D),
    surfaceContainerHighest = Color(0xFF232F46),
)

/**
 * As cores que não têm lugar nas paletas do Material 3: o traço decorativo dos fundos. São cores
 * opacas, já no tom exato com que o traço aparece no ecrã.
 *
 *  - `tracoDoFundo`: o padrão de órbitas por trás de todos os ecrãs. Há texto por cima dele, por
 *    isso é ténue ao ponto de qualquer cor de texto do tema manter 4,5 para 1 mesmo em cima de uma
 *    linha do padrão.
 *  - `tracoDaArena`: a carta celeste no chão da arena do circuito. Aí não há texto (os números dos
 *    nós têm uma base própria): o limite é as peças continuarem a distinguir-se dela, com 3 para 1.
 *
 * Os dois limites são medidos em ui/tema/CoresTest.
 */
@Immutable
data class CoresDeDecoracao(val tracoDoFundo: Color, val tracoDaArena: Color)

/** No papel, o padrão é um dourado pálido (tinta de ouro) e a carta da arena um sépia claro. */
val DecoracaoDaCartaCeleste = CoresDeDecoracao(tracoDoFundo = Color(0xFFFCE0A8), tracoDaArena = Color(0xFFDAD3C1))

/** No céu noturno, os dois são um azul-acinzentado um pouco mais claro do que o fundo. */
val DecoracaoDoCeuNoturno = CoresDeDecoracao(tracoDoFundo = Color(0xFF2F3B54), tracoDaArena = Color(0xFF323D50))

/** As cores de decoração do tema em vigor. Quem as fornece é `TemaApertureQuiz`. */
val LocalCoresDeDecoracao = staticCompositionLocalOf { DecoracaoDaCartaCeleste }
