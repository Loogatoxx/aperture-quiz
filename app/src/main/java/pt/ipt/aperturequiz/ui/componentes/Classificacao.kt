package pt.ipt.aperturequiz.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.modelo.Pontuacao
import pt.ipt.aperturequiz.modelo.comoPontos
import pt.ipt.aperturequiz.modelo.inequivoco
import pt.ipt.aperturequiz.modelo.lugares
import pt.ipt.aperturequiz.ui.tema.EstiloDeNumero

/**
 * Uma classificação já ordenada: lugar, nome e pontos. Os pontos são os que o servidor enviou; aqui
 * só se escrevem. A linha do próprio jogador vem destacada, quando se sabe ao certo qual é.
 *
 * Com `comLugares = false` ficam só os nomes e os pontos, pela ordem: é para as listas a que podem
 * faltar jogadores (as que se pedem por HTTP depois de o jogo acabar, onde já não está quem saiu).
 * Aí, dizer «1.º» a quem vem no cimo podia ser dar o primeiro lugar a quem ficou em segundo.
 */
@Composable
fun Classificacao(pontuacoes: List<Pontuacao>, meuNome: String?, modifier: Modifier = Modifier, comLugares: Boolean = true) {
    if (pontuacoes.isEmpty()) {
        Text(stringResource(R.string.classificacao_vazia), style = MaterialTheme.typography.bodyLarge, modifier = modifier)
        return
    }
    val lugares = pontuacoes.lugares()
    // Com dois jogadores com o mesmo nome não se sabe qual é este: não se destaca nenhum.
    val eu = pontuacoes.map { it.nome }.inequivoco(meuNome)
    val cores = MaterialTheme.colorScheme
    // Uma tabela de carta: moldura de filete duplo, uma linha por jogador e um pontilhado entre elas.
    Moldura(margens = PaddingValues(6.dp), espacamento = 0.dp, modifier = modifier.fillMaxWidth()) {
        pontuacoes.forEachIndexed { indice, pontuacao ->
            val sou = pontuacao.nome == eu
            val pontos = pontuacao.pontos.comoPontos()
            // Para o leitor de ecrã: o lugar, o nome (com «tu» na linha do próprio) e os pontos, no singular se for 1.
            val quem = if (sou) stringResource(R.string.lobby_tu, pontuacao.nome) else pontuacao.nome
            val umPonto = pontuacao.pontos == 1.0
            val descricao = if (comLugares) {
                stringResource(if (umPonto) R.string.classificacao_linha_descricao_um else R.string.classificacao_linha_descricao, lugares[indice], quem, pontos)
            } else {
                stringResource(if (umPonto) R.string.classificacao_linha_sem_lugar_descricao_um else R.string.classificacao_linha_sem_lugar_descricao, quem, pontos)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // As linhas chegam uma a uma, de cima para baixo.
                    .entrada(indice)
                    .drawBehind {
                        if (sou) drawRect(cores.secondaryContainer)
                        // O pontilhado separa esta linha da anterior (menos na primeira).
                        if (indice > 0) {
                            drawLine(
                                color = cores.outlineVariant,
                                start = Offset(8.dp.toPx(), 0f),
                                end = Offset(size.width - 8.dp.toPx(), 0f),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx())),
                            )
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 12.dp)
                    // O leitor de ecrã lê a linha de uma vez, como uma frase.
                    .clearAndSetSemantics { contentDescription = descricao },
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val cor = if (sou) cores.onSecondaryContainer else cores.onSurface
                val peso = if (sou) FontWeight.SemiBold else FontWeight.Normal
                if (comLugares) {
                    // Quem vai à frente leva uma estrela; os outros, o espaço dela, para os lugares alinharem.
                    Box(modifier = Modifier.size(14.dp), contentAlignment = Alignment.Center) {
                        if (lugares[indice] == 1) Icone(R.drawable.estrela, cor = if (sou) cor else cores.primary, tamanho = 14.dp)
                    }
                    Text(
                        text = stringResource(R.string.classificacao_lugar, lugares[indice]),
                        style = EstiloDeNumero.copy(fontSize = 17.sp, lineHeight = 24.sp),
                        color = cor,
                        modifier = Modifier.widthIn(min = 34.dp),
                    )
                }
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
                Text(text = pontos, style = EstiloDeNumero.copy(fontSize = 20.sp, lineHeight = 26.sp), color = cor, maxLines = 1, softWrap = false)
            }
        }
    }
}
