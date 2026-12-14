package pt.ipt.aperturequiz.ui.componentes

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.ui.tema.EstiloDeNumero

/**
 * Quanto falta para o fim da ronda: os segundos, em algarismos grandes, e uma escala graduada que o planeta
 * do jogo percorre da direita para a esquerda, deixando para trás o tempo que já passou.
 *
 * O servidor só diz quanto dura a ronda; a contagem é feita no telemóvel a partir do instante em que
 * `round_start` chegou, com o relógio monotónico (o mesmo que o motor do jogo usa).
 */
@Composable
fun Temporizador(inicioMs: Long, prazoMs: Long, modifier: Modifier = Modifier) {
    // O relógio só anda com a aplicação à vista: em segundo plano não há nada para mostrar. Ao voltar,
    // lê-se outra vez a hora (o relógio monotónico não para) e a contagem continua certa.
    val ciclo = LocalLifecycleOwner.current.lifecycle
    // Com «Remover animações», o planeta não roda e a régua avança só dez vezes por segundo, como antes.
    val reduzidas = LocalAnimacoesReduzidas.current
    val agora = produceState(initialValue = SystemClock.elapsedRealtime(), inicioMs, prazoMs, ciclo, reduzidas) {
        ciclo.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Atualiza trinta vezes por segundo (o planeta rola sem saltos) e para quando o tempo
            // acaba: a partir daí já não há nada a mudar.
            do {
                value = SystemClock.elapsedRealtime()
                delay(if (reduzidas) 100 else 33)
            } while (value < prazoMs)
            value = SystemClock.elapsedRealtime()
        }
    }
    val duracaoMs = (prazoMs - inicioMs).coerceAtLeast(1)
    // Os segundos só mudam uma vez por segundo: é só então que o texto se refaz. A escala lê a hora
    // quando é desenhada, dez vezes por segundo, sem refazer mais nada.
    val segundos by remember(prazoMs, duracaoMs) { derivedStateOf { (((prazoMs - agora.value).coerceIn(0, duracaoMs) + 999) / 1000).toInt() } }
    val descricao = if (segundos == 1) stringResource(R.string.ronda_tempo_descricao_um) else stringResource(R.string.ronda_tempo_descricao, segundos)
    Column(
        // Lido como uma frase só quando o jogador lá chega; não interrompe a leitura da pergunta a cada segundo.
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = descricao },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(stringResource(R.string.ronda_segundos, segundos), style = EstiloDeNumero)
        EscalaDoTempo(rola = !reduzidas, fracao = { ((prazoMs - agora.value).coerceIn(0, duracaoMs).toFloat() / duracaoMs).coerceIn(0f, 1f) })
    }
}

private const val DIVISOES_DA_ESCALA = 20
private val LADO_DO_PLANETA_DA_ESCALA = 20.dp

/**
 * A escala do tempo: uma régua com vinte divisões. A parte que falta fica com o destaque do tema; a
 * que já passou, num tom neutro. O planeta (a mesma imagem da esfera do circuito) marca o instante
 * atual. `fracao` dá a parte do tempo que ainda falta, de 1 (tudo) a 0 (nada); é lida no momento
 * de desenhar, para o resto do ecrã não ter de se refazer a cada passo do planeta. Com `rola`, o
 * planeta roda sobre si próprio à medida que avança.
 */
@Composable
private fun EscalaDoTempo(rola: Boolean, fracao: () -> Float, modifier: Modifier = Modifier) {
    val cores = MaterialTheme.colorScheme
    val planeta = ImageBitmap.imageResource(R.drawable.esfera)
    val buraco = remember { Path() }
    val tinta = remember(cores.primary) { ColorFilter.tint(cores.primary) }
    Box(
        modifier = modifier.fillMaxWidth().height(24.dp).drawBehind {
            val lado = LADO_DO_PLANETA_DA_ESCALA.toPx()
            val base = size.height - lado / 2
            // A escala começa e acaba a meio planeta das pontas, para ele nunca sair do desenho.
            val inicio = lado / 2
            val comprimento = size.width - lado
            val fracaoAgora = fracao()
            val agora = inicio + comprimento * fracaoAgora
            val centro = Offset(agora, base)
            // A régua para antes de tocar no planeta: entre os dois vê-se o fundo verdadeiro.
            foraDoPlaneta(buraco, centro, lado / 2 + 1.dp.toPx()) {
                for (divisao in 0..DIVISOES_DA_ESCALA) {
                    val x = inicio + comprimento * divisao / DIVISOES_DA_ESCALA
                    val altura = (if (divisao % 5 == 0) 9.dp else 5.dp).toPx()
                    drawLine(if (x <= agora) cores.primary else cores.outlineVariant, Offset(x, base - altura), Offset(x, base), strokeWidth = 1.dp.toPx())
                }
                // O tempo que já passou: traço fino e neutro. O que falta: traço grosso, com o destaque.
                drawLine(cores.outlineVariant, Offset(agora, base), Offset(inicio + comprimento, base), strokeWidth = 1.dp.toPx())
                drawLine(cores.primary, Offset(inicio, base), Offset(agora, base), strokeWidth = 3.dp.toPx())
            }
            // O planeta rola para a esquerda à medida que o tempo passa (roda ao contrário dos ponteiros).
            planetaARolar(planeta, centro, lado, if (rola) -grausARolar(1f - fracaoAgora, comprimento, lado) else 0f, tinta)
        },
    )
}
