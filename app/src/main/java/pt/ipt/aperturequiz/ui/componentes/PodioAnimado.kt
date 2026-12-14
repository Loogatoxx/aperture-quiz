package pt.ipt.aperturequiz.ui.componentes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pt.ipt.aperturequiz.R
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** A altura do desenho do pódio em proporção da largura. */
private const val PROPORCAO_DO_PODIO = 0.8f

/**
 * O pódio do fim do jogo, montado com cinco imagens geradas em separado (os três pedestais, o disco
 * e os raios do sol, uma lua e um planeta com anel) e as estrelas do resto da aplicação.
 *
 * Ao chegar, os pedestais sobem do chão e os astros aparecem por cima, um de cada vez. Depois o
 * desenho fica vivo: os raios do sol rodam devagar, a lua e o planeta flutuam sobre os pedestais
 * dos lados e as estrelas cintilam. Com «Remover animações» ligado no Android, fica tudo parado e
 * inteiro desde o primeiro instante.
 *
 * Tal como as outras ilustrações, ocupa só o espaço que sobra no ecrã: encolhe com muitos
 * jogadores na lista e desaparece se não couber com um tamanho legível.
 */
@Composable
fun ColumnScope.PodioAnimado(tamanho: Dp = 220.dp) {
    BoxWithConstraints(modifier = Modifier.weight(1f, fill = false).fillMaxWidth(), contentAlignment = Alignment.Center) {
        val largura = minOf(maxWidth, tamanho, maxHeight / PROPORCAO_DO_PODIO)
        if (largura * PROPORCAO_DO_PODIO >= ALTURA_MINIMA_DA_ILUSTRACAO) DesenhoDoPodio(largura)
    }
}

@Composable
private fun DesenhoDoPodio(largura: Dp) {
    val reduzidas = LocalAnimacoesReduzidas.current
    val cores = MaterialTheme.colorScheme
    val base = ImageBitmap.imageResource(R.drawable.podio_base)
    val raios = ImageBitmap.imageResource(R.drawable.podio_sol_raios)
    val disco = ImageBitmap.imageResource(R.drawable.podio_sol_disco)
    val lua = ImageBitmap.imageResource(R.drawable.podio_lua)
    val planeta = ImageBitmap.imageResource(R.drawable.podio_planeta)
    val estrela = ImageBitmap.imageResource(R.drawable.estrela)
    val tintaDoTraco = remember(cores.onSurfaceVariant) { ColorFilter.tint(cores.onSurfaceVariant) }
    val tintaDoSol = remember(cores.primary) { ColorFilter.tint(cores.primary) }

    // A chegada: os pedestais sobem, depois cada astro aparece a crescer, um de cada vez.
    val subida = remember { Animatable(if (reduzidas) 1f else 0f) }
    val sol = remember { Animatable(if (reduzidas) 1f else 0f) }
    val luaAparece = remember { Animatable(if (reduzidas) 1f else 0f) }
    val planetaAparece = remember { Animatable(if (reduzidas) 1f else 0f) }
    LaunchedEffect(reduzidas) {
        if (reduzidas) {
            listOf(subida, sol, luaAparece, planetaAparece).forEach { it.snapTo(1f) }
            return@LaunchedEffect
        }
        subida.animateTo(1f, tween(durationMillis = 520, easing = FastOutSlowInEasing))
        val ressalto = spring<Float>(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)
        launch { sol.animateTo(1f, ressalto) }
        launch { kotlinx.coroutines.delay(140); luaAparece.animateTo(1f, ressalto) }
        launch { kotlinx.coroutines.delay(260); planetaAparece.animateTo(1f, ressalto) }
    }

    // O movimento contínuo: um ângulo que dá uma volta inteira a cada ciclo (as ondulações usam
    // múltiplos inteiros dele, para o fim do ciclo emendar com o início sem salto) e a rotação
    // lenta dos raios do sol.
    // Sem movimento, nem sequer se criam as animações infinitas: o desenho fica na pose de partida.
    val fase: State<Float>
    val voltaDosRaios: State<Float>
    if (reduzidas) {
        fase = remember { mutableFloatStateOf(0f) }
        voltaDosRaios = remember { mutableFloatStateOf(0f) }
    } else {
        val continuo = rememberInfiniteTransition(label = "podio")
        fase = continuo.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(durationMillis = 6000, easing = LinearEasing), RepeatMode.Restart),
            label = "fase",
        )
        voltaDosRaios = continuo.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 48_000, easing = LinearEasing), RepeatMode.Restart),
            label = "raios",
        )
    }

    // Os valores animados só são lidos dentro do desenho: a cada passo só se redesenha, sem refazer o ecrã.
    // O recorte faz os pedestais nascerem do limite de baixo, sem invadir o título por baixo.
    Canvas(modifier = Modifier.size(largura, largura * PROPORCAO_DO_PODIO).clipToBounds()) {
        val l = size.width
        val f = fase.value
        val oscilacao = 0.022f * l

        // As estrelas, a cintilar cada uma ao seu ritmo.
        for ((indice, e) in ESTRELAS_DO_PODIO.withIndex()) {
            val brilho = if (reduzidas) 0.7f else 0.35f + 0.65f * (0.5f + 0.5f * sin(f * e.ritmo + indice * 1.7f))
            val lado = e.lado * l * (0.85f + 0.15f * brilho)
            pecaCentrada(estrela, Offset(e.x * l, e.y * l), lado, lado, tintaDoSol, alfa = brilho * sol.value.coerceIn(0f, 1f))
        }

        // Os pedestais sobem do chão.
        val alturaDaBase = l * base.height / base.width
        val descida = (1f - subida.value) * alturaDaBase * 0.6f
        pecaCentrada(base, Offset(l / 2, size.height - alturaDaBase / 2 + descida), l, alturaDaBase, tintaDoTraco, alfa = subida.value.coerceIn(0f, 1f))

        // O sol por cima do pedestal do meio: raios a rodar devagar e o disco a respirar.
        val centroDoSol = Offset(l / 2, 0.32f * l + sin(f) * oscilacao * 0.4f)
        val ladoDosRaios = 0.40f * l
        scale(sol.value, pivot = centroDoSol) {
            rotate(voltaDosRaios.value, pivot = centroDoSol) {
                pecaCentrada(raios, centroDoSol, ladoDosRaios, ladoDosRaios, tintaDoSol, alfa = sol.value.coerceIn(0f, 1f))
            }
            val respirar = 1f + 0.035f * sin(f * 2)
            val ladoDoDisco = ladoDosRaios * 0.5f * respirar
            pecaCentrada(disco, centroDoSol, ladoDoDisco, ladoDoDisco, tintaDoSol, alfa = sol.value.coerceIn(0f, 1f))
        }

        // A lua, sobre o pedestal da esquerda, a flutuar e a rodar um pouco sobre si própria.
        val centroDaLua = Offset(0.17f * l, 0.495f * l + sin(f + 1.1f) * oscilacao)
        scale(luaAparece.value, pivot = centroDaLua) {
            rotate(sin(f) * 8f, pivot = centroDaLua) {
                pecaCentrada(lua, centroDaLua, 0.17f * l, 0.17f * l, tintaDoTraco, alfa = luaAparece.value.coerceIn(0f, 1f))
            }
        }

        // O planeta, sobre o pedestal da direita, a flutuar desencontrado da lua e a balançar o anel.
        val larguraDoPlaneta = 0.24f * l
        val alturaDoPlaneta = larguraDoPlaneta * planeta.height / planeta.width
        val centroDoPlaneta = Offset(0.83f * l, 0.55f * l + sin(f + 3.3f) * oscilacao)
        scale(planetaAparece.value, pivot = centroDoPlaneta) {
            rotate(sin(f * 2 + 0.6f) * 5f, pivot = centroDoPlaneta) {
                pecaCentrada(planeta, centroDoPlaneta, larguraDoPlaneta, alturaDoPlaneta, tintaDoTraco, alfa = planetaAparece.value.coerceIn(0f, 1f))
            }
        }
    }
}

/** Uma estrela do pódio: posição e lado em fração da largura, e quantas vezes cintila por ciclo. */
private class EstrelaDoPodio(val x: Float, val y: Float, val lado: Float, val ritmo: Int)

private val ESTRELAS_DO_PODIO = listOf(
    EstrelaDoPodio(0.07f, 0.14f, 0.05f, 2),
    EstrelaDoPodio(0.24f, 0.05f, 0.035f, 3),
    EstrelaDoPodio(0.12f, 0.33f, 0.03f, 1),
    EstrelaDoPodio(0.77f, 0.07f, 0.045f, 2),
    EstrelaDoPodio(0.93f, 0.22f, 0.035f, 3),
    EstrelaDoPodio(0.86f, 0.38f, 0.028f, 1),
)

/** Desenha `imagem` com `largura` × `altura`, centrada em `centro`. */
private fun DrawScope.pecaCentrada(imagem: ImageBitmap, centro: Offset, largura: Float, altura: Float, tinta: ColorFilter, alfa: Float = 1f) {
    drawImage(
        image = imagem,
        dstOffset = IntOffset((centro.x - largura / 2).roundToInt(), (centro.y - altura / 2).roundToInt()),
        dstSize = IntSize(largura.roundToInt(), altura.roundToInt()),
        alpha = alfa,
        colorFilter = tinta,
    )
}
