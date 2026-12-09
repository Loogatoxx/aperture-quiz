package pt.ipt.aperturequiz.ui.ecras

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.jogo.FaseDaRonda
import pt.ipt.aperturequiz.jogo.RondaEmCurso
import pt.ipt.aperturequiz.jogo.circuito.Esfera
import pt.ipt.aperturequiz.jogo.circuito.Percurso
import pt.ipt.aperturequiz.jogo.circuito.QuadroDoCircuito
import pt.ipt.aperturequiz.jogo.circuito.alvoAtual
import pt.ipt.aperturequiz.jogo.circuito.fracaoDePermanencia
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import pt.ipt.aperturequiz.modelo.comoPontos

/** Raio com que a esfera é desenhada, em fração do lado da arena. Para as regras só conta o centro dela. */
private const val RAIO_DA_ESFERA = 0.028f

/** Margem à volta da arena, em fração do lado do `Canvas`: a esfera e os arcos veem-se inteiros junto às paredes. */
private const val MARGEM_DA_ARENA = 0.05f

/** A arena nunca ocupa mais do que esta parte da altura do ecrã, para o texto por baixo caber sem deslizar. */
private const val PARTE_DA_ALTURA = 0.55f

/**
 * A ronda de Circuito de Energia: a arena e, por baixo, o que o jogador tem de fazer a seguir.
 * Não há botões nem zonas de toque para mover a esfera: só a inclinação do telemóvel.
 */
@Composable
fun Circuito(desafio: DesafioCircuito, ronda: RondaEmCurso, quadros: StateFlow<QuadroDoCircuito?>, temAcelerometro: Boolean) {
    // Textos do servidor: simples.
    Text(desafio.enunciado.ifBlank { stringResource(R.string.ronda_circuito_titulo) }, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    if (desafio.descricao != null) Text(desafio.descricao, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

    if (!temAcelerometro) {
        Text(stringResource(R.string.circuito_sem_acelerometro), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
        return
    }

    val total = desafio.nos.size
    val fase = ronda.fase
    val concluido = fase is FaseDaRonda.CircuitoConcluido
    Arena(desafio, ronda.indice, quadros, descricao = when {
        concluido -> stringResource(R.string.circuito_arena_concluida)
        else -> stringResource(R.string.circuito_arena_descricao, ronda.nosAtivados, total)
    })

    val pontos = ronda.pontosDoCircuito
    val situacao = when {
        fase is FaseDaRonda.CircuitoConcluido && !fase.enviada -> stringResource(R.string.circuito_concluido_sem_ligacao)
        concluido && pontos == 1.0 -> stringResource(R.string.circuito_concluido_com_um_ponto)
        concluido && pontos != null -> stringResource(R.string.circuito_concluido_com_pontos, pontos.comoPontos())
        concluido -> stringResource(R.string.circuito_concluido)
        fase == FaseDaRonda.TempoEsgotado -> stringResource(R.string.ronda_tempo_esgotado)
        ronda.nosAtivados < total -> stringResource(R.string.circuito_proximo_no, ronda.nosAtivados + 1, total)
        total == 0 -> stringResource(R.string.circuito_so_meta)
        else -> stringResource(R.string.circuito_meta)
    }
    Text(situacao, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    if (fase == FaseDaRonda.AJogar) {
        Text(stringResource(R.string.circuito_como_jogar), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * A arena, desenhada num `Canvas`. O servidor envia posições e raios entre 0 e 1, com a origem no
 * canto superior esquerdo; aqui multiplicam-se pelo lado do quadrado, em píxeis. A arena é quadrada
 * para um círculo do servidor ser um círculo no ecrã.
 *
 * A posição da esfera muda 60 vezes por segundo. Para isso não obrigar a refazer o ecrã inteiro, o
 * quadro só é lido dentro do desenho: quando muda, repete-se o desenho e mais nada.
 */
@Composable
private fun Arena(desafio: DesafioCircuito, indiceDaRonda: Int, quadros: StateFlow<QuadroDoCircuito?>, descricao: String) {
    val quadroAtual = quadros.collectAsStateWithLifecycle()
    val cores = MaterialTheme.colorScheme
    val medidor = rememberTextMeasurer()
    val letra = MaterialTheme.typography.labelLarge
    val densidade = LocalDensity.current

    // O lado da arena: a largura toda, mas nunca mais do que uma parte da altura do ecrã.
    val alturaDoEcra = with(densidade) { LocalWindowInfo.current.containerSize.height.toDp() }
    var ladoDoCanvas by remember { mutableIntStateOf(0) }
    val ladoDaArena = ladoDoCanvas * (1 - 2 * MARGEM_DA_ARENA)

    // Os números dos nós medem-se uma vez por tamanho (e não em cada desenho). A letra encolhe com o
    // nó, para o número caber lá dentro mesmo com a letra do telemóvel no máximo.
    val numeros = remember(desafio, ladoDoCanvas, letra, densidade) {
        desafio.nos.mapIndexed { indice, no ->
            val alturaMaxima = with(densidade) { (no.raio * ladoDaArena * 1.1f).toFloat().toSp() }
            val tamanho = if (letra.fontSize.value <= alturaMaxima.value) letra.fontSize else alturaMaxima
            medidor.measure((indice + 1).toString(), letra.copy(fontSize = tamanho))
        }
    }
    val fino = with(densidade) { 1.5.dp.toPx() }
    val grosso = with(densidade) { 4.dp.toPx() }
    val tracoFino = remember(fino) { Stroke(fino) }
    val tracoGrosso = remember(grosso) { Stroke(grosso) }
    val tracoDoArco = remember(grosso) { Stroke(grosso, cap = StrokeCap.Round) }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .widthIn(max = alturaDoEcra * PARTE_DA_ALTURA)
                .fillMaxWidth()
                .aspectRatio(1f)
                .clipToBounds()
                .onSizeChanged { ladoDoCanvas = minOf(it.width, it.height) }
                .semantics { contentDescription = descricao },
        ) {
            // Só serve o quadro desta ronda e deste desafio (o de um circuito anterior fica guardado
            // até este começar). Antes de chegar o primeiro, a esfera aparece no centro.
            val quadro = quadroAtual.value?.takeIf { it.indiceDaRonda == indiceDaRonda && it.desafio == desafio }
            val esfera = quadro?.esfera ?: Esfera()
            val percurso = quadro?.percurso ?: Percurso()

            val lado = size.minDimension * (1 - 2 * MARGEM_DA_ARENA)
            val canto = Offset((size.width - lado) / 2, (size.height - lado) / 2)
            fun ponto(x: Double, y: Double) = Offset(canto.x + (x * lado).toFloat(), canto.y + (y * lado).toFloat())

            drawRect(color = cores.outlineVariant, topLeft = canto, size = Size(lado, lado), style = tracoFino)

            val nos = desafio.nos
            val meta = desafio.meta
            val ativados = percurso.ativos.size
            val centroDaMeta = ponto(meta.x, meta.y)

            // O caminho: uma linha fina de nó em nó, pela ordem, até à meta.
            for (indice in nos.indices) {
                val de = ponto(nos[indice].x, nos[indice].y)
                val para = if (indice + 1 < nos.size) ponto(nos[indice + 1].x, nos[indice + 1].y) else centroDaMeta
                drawLine(color = if (indice < ativados) cores.primary else cores.outlineVariant, start = de, end = para, strokeWidth = fino)
            }

            val alvoAtual = desafio.alvoAtual(percurso)
            val fracao = desafio.fracaoDePermanencia(percurso)

            for (indice in nos.indices) {
                val no = nos[indice]
                val centro = ponto(no.x, no.y)
                val raio = (no.raio * lado).toFloat()
                val ativo = indice < ativados
                val eOAtual = no === alvoAtual
                drawCircle(color = if (ativo) cores.primary else cores.surfaceVariant, radius = raio, center = centro)
                drawCircle(color = if (eOAtual) cores.primary else cores.outline, radius = raio, center = centro, style = if (eOAtual) tracoGrosso else tracoFino)
                // O número de ordem de cada nó.
                numeros.getOrNull(indice)?.let { numero ->
                    drawText(numero, color = if (ativo) cores.onPrimary else cores.onSurfaceVariant, topLeft = centro - Offset(numero.size.width / 2f, numero.size.height / 2f))
                }
                if (eOAtual && fracao > 0f) arcoDePermanencia(centro, raio + grosso * 1.5f, fracao, cores.tertiary, tracoDoArco)
            }

            // A meta: dois anéis. Só passa a ser o alvo depois de todos os nós estarem ativos.
            val raioDaMeta = (meta.raio * lado).toFloat()
            val metaEOAlvo = meta === alvoAtual
            if (percurso.concluido) drawCircle(color = cores.primary, radius = raioDaMeta, center = centroDaMeta)
            drawCircle(color = if (metaEOAlvo) cores.primary else cores.outline, radius = raioDaMeta, center = centroDaMeta, style = if (metaEOAlvo) tracoGrosso else tracoFino)
            drawCircle(color = if (metaEOAlvo) cores.primary else cores.outline, radius = raioDaMeta * 0.6f, center = centroDaMeta, style = tracoFino)
            if (metaEOAlvo && fracao > 0f) arcoDePermanencia(centroDaMeta, raioDaMeta + grosso * 1.5f, fracao, cores.tertiary, tracoDoArco)

            // A esfera, por cima de tudo.
            val raioDaEsfera = lado * RAIO_DA_ESFERA
            val centroDaEsfera = ponto(esfera.x, esfera.y)
            drawCircle(color = cores.onSurface, radius = raioDaEsfera, center = centroDaEsfera)
            drawCircle(color = cores.surface, radius = raioDaEsfera * 0.35f, center = centroDaEsfera - Offset(raioDaEsfera * 0.3f, raioDaEsfera * 0.3f))
        }
    }
}

/** O arco que cresce à volta do alvo enquanto a esfera lá fica: uma volta inteira é a permanência cumprida. */
private fun DrawScope.arcoDePermanencia(centro: Offset, raio: Float, fracao: Float, cor: Color, traco: Stroke) {
    drawArc(
        color = cor,
        startAngle = -90f,
        sweepAngle = 360f * fracao,
        useCenter = false,
        topLeft = centro - Offset(raio, raio),
        size = Size(raio * 2, raio * 2),
        style = traco,
    )
}
