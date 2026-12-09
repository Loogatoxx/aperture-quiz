package pt.ipt.aperturequiz.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.jogo.MAXIMO_DE_RELIGACOES
import pt.ipt.aperturequiz.jogo.Religacao

/** Altura mínima de tudo o que se toca: dedos grandes, mãos a tremer, telemóvel inclinado. */
val ALTURA_DE_TOQUE = 56.dp

/**
 * A estrutura comum a todos os ecrãs: uma coluna centrada, com margens, que se pode deslocar quando
 * o conteúdo não cabe (letra grande, teclado aberto, telemóvel pequeno).
 */
@Composable
fun ColunaDoEcra(
    modifier: Modifier = Modifier,
    centrada: Boolean = false,
    conteudo: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, if (centrada) Alignment.CenterVertically else Alignment.Top),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Num ecrã largo o texto não se estica de ponta a ponta.
        Column(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = conteudo,
        )
    }
}

/** Faixa que avisa que a ligação caiu e o que a aplicação está a fazer quanto a isso. */
@Composable
fun FaixaDeLigacao(religacao: Religacao?, modifier: Modifier = Modifier) {
    if (religacao == null) return
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        // Quem usa leitor de ecrã ouve o aviso sem ter de o procurar.
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(
            text = if (religacao.aRecuperarClassificacao) {
                stringResource(R.string.ligacao_a_recuperar)
            } else {
                stringResource(R.string.ligacao_a_religar, religacao.tentativa, MAXIMO_DE_RELIGACOES)
            },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}
