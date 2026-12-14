package pt.ipt.aperturequiz.ui.componentes

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay

/**
 * `true` quando o jogador pediu ao Android para tirar as animações (Definições › Acessibilidade ›
 * «Remover animações», que põe a escala das animações a zero). Nesse caso a aplicação mostra tudo
 * logo no sítio final: as animações são enfeite e nunca são a única maneira de perceber o que mudou.
 */
val LocalAnimacoesReduzidas = compositionLocalOf { false }

/**
 * Lê a escolha do Android (ver `AppJogo`). Volta a lê-la sempre que a aplicação regressa ao primeiro
 * plano: o jogador pode ter ido às Definições mudá-la a meio.
 */
@Composable
fun animacoesReduzidasNoSistema(): Boolean {
    val contexto = LocalContext.current
    fun ler() = Settings.Global.getFloat(contexto.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    var reduzidas by remember(contexto) { mutableStateOf(ler()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { reduzidas = ler() }
    return reduzidas
}

/** Quanto tempo separa a entrada de duas linhas seguidas de uma lista (ver `entrada`). */
private const val INTERVALO_ENTRE_LINHAS_MS = 55L

/** Duração da entrada de uma peça: curta, para nunca atrasar quem tem o tempo contado. */
private const val DURACAO_DA_ENTRADA_MS = 260

/**
 * A peça entra no ecrã a subir um pouco e a aparecer, `ordem` vezes um pequeno intervalo depois da
 * primeira: numa lista, as linhas chegam uma a uma, de cima para baixo.
 *
 * Só mexe no desenho (`graphicsLayer`), nunca no lugar que a peça ocupa: o resto do ecrã não salta,
 * e a peça pode ser tocada desde o primeiro instante (um toque rápido numa opção conta logo).
 */
@Composable
fun Modifier.entrada(ordem: Int = 0): Modifier {
    if (LocalAnimacoesReduzidas.current) return this
    val progresso = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(ordem * INTERVALO_ENTRE_LINHAS_MS)
        progresso.animateTo(1f, tween(DURACAO_DA_ENTRADA_MS, easing = FastOutSlowInEasing))
    }
    return graphicsLayer {
        val p = progresso.value
        alpha = p
        translationY = (1f - p) * 14.dp.toPx()
    }
}

/**
 * A peça aparece a crescer, com um pequeno ressalto no fim: para o que acaba de acontecer (o sinal
 * de certo ou errado, o lugar no pódio). Também só mexe no desenho, nunca no lugar ocupado.
 */
@Composable
fun Modifier.aparecerACrescer(): Modifier {
    if (LocalAnimacoesReduzidas.current) return this
    val escala = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) {
        escala.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
    }
    return graphicsLayer {
        val e = escala.value
        scaleX = e
        scaleY = e
        alpha = ((e - 0.4f) / 0.6f).coerceIn(0f, 1f)
    }
}
