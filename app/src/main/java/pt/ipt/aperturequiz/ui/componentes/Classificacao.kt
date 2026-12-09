package pt.ipt.aperturequiz.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.modelo.Pontuacao
import pt.ipt.aperturequiz.modelo.comoPontos
import pt.ipt.aperturequiz.modelo.lugares

/**
 * Uma classificação já ordenada: lugar, nome e pontos. Os pontos são os que o servidor enviou; aqui
 * só se escrevem. A linha do próprio jogador vem destacada.
 */
@Composable
fun Classificacao(pontuacoes: List<Pontuacao>, meuNome: String?, modifier: Modifier = Modifier) {
    if (pontuacoes.isEmpty()) {
        Text(stringResource(R.string.classificacao_vazia), style = MaterialTheme.typography.bodyLarge, modifier = modifier)
        return
    }
    val lugares = pontuacoes.lugares()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        pontuacoes.forEachIndexed { indice, pontuacao ->
            val sou = pontuacao.nome == meuNome
            val pontos = pontuacao.pontos.comoPontos()
            // Para o leitor de ecrã: o lugar, o nome (com «tu» na linha do próprio) e os pontos, no singular se for 1.
            val quem = if (sou) stringResource(R.string.lobby_tu, pontuacao.nome) else pontuacao.nome
            val descricao = stringResource(
                if (pontuacao.pontos == 1.0) R.string.classificacao_linha_descricao_um else R.string.classificacao_linha_descricao,
                lugares[indice],
                quem,
                pontos,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(if (sou) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    // O leitor de ecrã lê a linha de uma vez, como uma frase.
                    .clearAndSetSemantics { contentDescription = descricao },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val cor = if (sou) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
                val peso = if (sou) FontWeight.Bold else FontWeight.Normal
                Text(
                    text = stringResource(R.string.classificacao_lugar, lugares[indice]),
                    style = MaterialTheme.typography.titleMedium,
                    color = cor,
                    modifier = Modifier.widthIn(min = 40.dp),
                )
                // O nome vem do servidor: é mostrado como texto simples. Pode ocupar duas linhas (com a
                // letra do telemóvel grande, numa só mal cabia); os pontos ficam sempre numa.
                Text(
                    text = pontuacao.nome,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = peso,
                    color = cor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(text = pontos, style = MaterialTheme.typography.titleMedium, fontWeight = peso, color = cor, maxLines = 1, softWrap = false)
            }
        }
    }
}
