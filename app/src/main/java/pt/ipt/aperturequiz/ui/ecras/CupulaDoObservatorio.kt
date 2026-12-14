package pt.ipt.aperturequiz.ui.ecras

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.ui.componentes.LocalAnimacoesReduzidas
import pt.ipt.aperturequiz.ui.componentes.Moldura
import pt.ipt.aperturequiz.ui.componentes.OrnamentoDaMoldura
import kotlin.math.roundToInt
import kotlin.random.Random

/*
 * Um segredo do ecrã inicial, à maneira das «Opções de programador» do Android: sete toques seguidos
 * no observatório abrem a cúpula, e uma chuva de estrelas cadentes atravessa o ecrã enquanto aparece
 * quem fez a aplicação. Nada disto muda o jogo nem fala com o servidor.
 */

/** Quantos toques seguidos no observatório abrem a cúpula. */
internal const val TOQUES_PARA_ABRIR_A_CUPULA = 7

/** A partir de quantos toques a aplicação começa a contar o que falta, como o Android faz. */
private const val TOQUES_ATE_AVISAR = 3

/** Um toque que chega mais tarde do que isto depois do anterior recomeça a contagem. */
private const val INTERVALO_MAXIMO_ENTRE_TOQUES_MS = 1_200L

/** Quanto tempo dura a chuva de estrelas, com o cartão de quem fez a aplicação. */
private const val DURACAO_DA_CHUVA_MS = 5_200

/** Quanto tempo fica à vista o aviso «faltam N toques» depois do último toque. */
private const val DURACAO_DO_AVISO_MS = 1_500L

/**
 * O estado do segredo: a contagem dos toques, o aviso de quantos faltam e quantas vezes a cúpula
 * já se abriu (cada abertura é uma chuva nova, com outras estrelas). `aberta` diz se a chuva está
 * a decorrer.
 */
@Stable
class CupulaDoObservatorio internal constructor() {
    private var toques = 0
    private var ultimoToqueMs = 0L

    /** Quantos toques faltam, para o aviso; 0 quando não há aviso à vista. */
    var faltam by mutableIntStateOf(0)
        private set

    /** Muda a cada toque com aviso, para o aviso ficar à vista um pouco mais a partir desse toque. */
    var toqueDoAviso by mutableIntStateOf(0)
        private set

    /** Quantas vezes a cúpula se abriu; 0 enquanto o segredo não foi descoberto. */
    var aberturas by mutableIntStateOf(0)
        private set

    /** Verdadeiro durante a chuva de estrelas. */
    var aberta by mutableStateOf(false)
        private set

    /** Um toque no observatório. */
    fun tocar(agoraMs: Long = SystemClock.uptimeMillis()) {
        // Durante a chuva, os toques não contam: a cúpula já está aberta.
        if (aberta) return
        toques = if (agoraMs - ultimoToqueMs <= INTERVALO_MAXIMO_ENTRE_TOQUES_MS) toques + 1 else 1
        ultimoToqueMs = agoraMs
        val restam = TOQUES_PARA_ABRIR_A_CUPULA - toques
        when {
            restam <= 0 -> {
                // O aviso sai no mesmo instante em que a chuva começa.
                faltam = 0
                toques = 0
                aberturas++
                aberta = true
            }
            toques >= TOQUES_ATE_AVISAR -> {
                faltam = restam
                toqueDoAviso++
            }
            // Uma sequência nova (ou ainda curta) não deixa à vista o aviso da anterior.
            else -> faltam = 0
        }
    }

    /** O aviso já esteve à vista o tempo suficiente. */
    internal fun calar() {
        faltam = 0
    }

    /** A chuva acabou: a cúpula fecha-se e o segredo pode repetir-se. */
    fun fechar() {
        aberta = false
    }
}

/**
 * O segredo do observatório. O aviso «faltam N toques» é desenhado pela própria aplicação (ver
 * `ChuvaDeEstrelas`) e não num `Toast` do Android: alguns telemóveis deixam um `Toast` à vista mesmo
 * depois de a aplicação o cancelar, e ele ficava por cima do cartão. Ao sair do ecrã inicial, o
 * aviso vai com ele.
 */
@Composable
fun rememberCupulaDoObservatorio(): CupulaDoObservatorio = remember { CupulaDoObservatorio() }

/**
 * A chuva de estrelas cadentes por cima do ecrã inicial, com o cartão de quem fez a aplicação em
 * baixo. Só desenha: não apanha toques, e o ecrã por baixo continua a funcionar. Com «Remover
 * animações», não há estrelas a cair: aparece só o cartão.
 */
@Composable
fun ChuvaDeEstrelas(cupula: CupulaDoObservatorio, modifier: Modifier = Modifier) {
    AvisoDosToques(cupula, modifier)
    if (!cupula.aberta) return
    val reduzidas = LocalAnimacoesReduzidas.current
    val vez = cupula.aberturas
    val aoAcabar by rememberUpdatedState(cupula::fechar)
    val semMovimento by rememberUpdatedState(reduzidas)
    // A chuva conta-se pelo relógio monotónico e não por uma animação: dura sempre o mesmo, seja
    // qual for a velocidade das animações escolhida no Android, e se «Remover animações» mudar a meio
    // as estrelas continuam do ponto certo.
    var tempo by remember(vez) { mutableFloatStateOf(0f) }
    LaunchedEffect(vez) {
        val inicio = SystemClock.uptimeMillis()
        while (true) {
            val fracao = (SystemClock.uptimeMillis() - inicio).toFloat() / DURACAO_DA_CHUVA_MS
            tempo = fracao.coerceAtMost(1f)
            if (fracao >= 1f) break
            // Sem movimento não há nada a redesenhar: basta ir vendo se o tempo acabou.
            if (semMovimento) delay(100) else withFrameMillis { }
        }
        aoAcabar()
    }
    val estrelas = remember(vez) { estrelasCadentes(Random(vez * 7919L + 13)) }
    val cadente = ImageBitmap.imageResource(R.drawable.estrela_cadente)
    val tinta = MaterialTheme.colorScheme.primary
    val filtro = remember(tinta) { ColorFilter.tint(tinta) }

    Box(modifier = modifier.fillMaxSize()) {
        if (!reduzidas) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val t = tempo * DURACAO_DA_CHUVA_MS
                for (estrela in estrelas) {
                    val p = ((t - estrela.inicioMs) / estrela.duracaoMs).coerceIn(0f, 1f)
                    if (p <= 0f || p >= 1f) continue
                    val lado = estrela.tamanho * size.width
                    val altura = lado * cadente.height / cadente.width
                    // Cai na diagonal, da direita para a esquerda e de cima para baixo, na direção da
                    // cauda da imagem; acende-se depressa e apaga-se devagar.
                    val percurso = 0.55f * size.width
                    val x = estrela.x * size.width - percurso * p
                    val y = estrela.y * size.height + percurso * p
                    val alfa = minOf(1f, p * 6f) * (1f - p)
                    drawImage(
                        image = cadente,
                        dstOffset = IntOffset(x.roundToInt(), (y - altura).roundToInt()),
                        dstSize = IntSize(lado.roundToInt(), altura.roundToInt()),
                        alpha = alfa,
                        colorFilter = filtro,
                    )
                }
            }
        }
        // O cartão aparece e desaparece com a chuva (sem animação, fica parado o tempo todo).
        val opacidade = if (reduzidas) 1f else null
        Moldura(
            ornamento = OrnamentoDaMoldura.ESTRELAS,
            alinhamento = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(24.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val t = tempo
                    alpha = opacidade ?: (minOf(1f, t * 5f) * minOf(1f, (1f - t) * 5f))
                    translationY = if (opacidade != null) 0f else (1f - minOf(1f, t * 5f)) * 24.dp.toPx()
                }
                // Quem usa leitor de ecrã também ouve o cartão.
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(stringResource(R.string.cupula_titulo), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.cupula_autores), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** O aviso «faltam N toques», em baixo, como o do Android, mas com o aspeto da aplicação. */
@Composable
private fun AvisoDosToques(cupula: CupulaDoObservatorio, modifier: Modifier = Modifier) {
    val faltam = cupula.faltam
    // O prazo respeita o tempo de leitura escolhido nas definições de acessibilidade do Android.
    val acessibilidade = LocalAccessibilityManager.current
    LaunchedEffect(cupula.toqueDoAviso) {
        delay(acessibilidade?.calculateRecommendedTimeoutMillis(DURACAO_DO_AVISO_MS, containsText = true) ?: DURACAO_DO_AVISO_MS)
        cupula.calar()
    }
    if (faltam <= 0) return
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Moldura(
            margens = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier = Modifier.padding(bottom = 32.dp).semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(
                if (faltam == 1) stringResource(R.string.cupula_faltam_toques_um) else stringResource(R.string.cupula_faltam_toques, faltam),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** Uma estrela cadente: onde começa (em fração do ecrã), quando, quanto tempo cai e o tamanho. */
private class EstrelaCadente(val x: Float, val y: Float, val inicioMs: Float, val duracaoMs: Float, val tamanho: Float)

/** Dezoito estrelas, espalhadas no tempo e pela metade de cima do ecrã. */
private fun estrelasCadentes(sorte: Random): List<EstrelaCadente> = List(18) { indice ->
    EstrelaCadente(
        x = 0.35f + sorte.nextFloat() * 0.75f,
        y = -0.05f + sorte.nextFloat() * 0.45f,
        inicioMs = indice * 210f + sorte.nextFloat() * 180f,
        duracaoMs = 800f + sorte.nextFloat() * 500f,
        tamanho = 0.34f + sorte.nextFloat() * 0.22f,
    )
}
