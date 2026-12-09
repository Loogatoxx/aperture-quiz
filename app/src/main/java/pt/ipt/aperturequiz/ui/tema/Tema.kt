package pt.ipt.aperturequiz.ui.tema

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/**
 * Tema da aplicação. Segue o modo claro ou escuro do telemóvel.
 *
 * Nesta etapa usa as cores de base do Material 3. As duas paletas finais («carta celeste» e «céu
 * noturno») entram na etapa de direção artística, sem mexer nos ecrãs: basta trocar os esquemas.
 */
@Composable
fun TemaApertureQuiz(
    escuro: Boolean = isSystemInDarkTheme(),
    conteudo: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (escuro) darkColorScheme() else lightColorScheme(),
        content = conteudo,
    )
}
