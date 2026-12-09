package pt.ipt.aperturequiz.ui.tema

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

/**
 * Cantos pouco arredondados: molduras de carta e de visor, não bolhas. Vale para os dois temas.
 */
private val Formas = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

/**
 * Tema da aplicação. Segue o modo claro ou escuro do telemóvel: «carta celeste» de dia, «céu
 * noturno» de noite. É um só sistema (formas, espaçamentos, letra) com duas paletas; cada paleta
 * traz também as cores do traço decorativo dos fundos (`LocalCoresDeDecoracao`).
 */
@Composable
fun TemaApertureQuiz(
    escuro: Boolean = isSystemInDarkTheme(),
    conteudo: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalCoresDeDecoracao provides if (escuro) DecoracaoDoCeuNoturno else DecoracaoDaCartaCeleste) {
        MaterialTheme(
            colorScheme = if (escuro) CeuNoturno else CartaCeleste,
            typography = Tipografia,
            shapes = Formas,
            content = conteudo,
        )
    }
}
