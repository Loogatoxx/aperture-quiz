package pt.ipt.aperturequiz.ui.componentes

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.roundToInt
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.ui.tema.comAlgarismosLegiveis

/*
 * As molduras e os ornamentos da aplicação: tudo o que rodeia o conteúdo com o ar de uma carta
 * celeste impressa (filete duplo, estrelas nos cantos, quadrantes de astrolábio, filete com rosa
 * dos ventos por baixo dos títulos).
 *
 * Os ornamentos são imagens geradas, a uma só cor, que a aplicação pinta com a cor do tema. O que
 * é traçado aqui são só as linhas retas das molduras.
 */

/** A forma das placas: retângulo com os cantos cortados, como uma chapa gravada. */
val FormaDePlaca = CutCornerShape(7.dp)

/** Com que cores se veste uma moldura. */
enum class TomDaMoldura {
    /** Papel e tinta: o caso geral. */
    NEUTRO,

    /** Vermelho-tijolo: algo correu mal e o jogador tem de saber. */
    AVISO,
}

/** O que enfeita os cantos de uma moldura. */
enum class OrnamentoDaMoldura {
    NENHUM,

    /** Uma pequena estrela em cima de cada canto, a interromper o filete. */
    ESTRELAS,

    /** Um quadrante de astrolábio dentro de cada canto. Pede margens largas (ver [Moldura]). */
    QUADRANTES,
}

private val FOLGA_DO_FILETE = 4.dp
private val LADO_DA_ESTRELA = 14.dp
private val LADO_DO_QUADRANTE = 36.dp

/**
 * Uma moldura de carta à volta de um conteúdo: fundo, filete duplo e, se pedido, ornamentos nos
 * cantos. É só decoração: não muda o que o leitor de ecrã lê.
 *
 * Com quadrantes nos cantos, as margens têm de ter pelo menos 24 dp: é dentro delas que os
 * quadrantes cabem, sem passarem por trás do texto.
 */
@Composable
fun Moldura(
    modifier: Modifier = Modifier,
    tom: TomDaMoldura = TomDaMoldura.NEUTRO,
    ornamento: OrnamentoDaMoldura = OrnamentoDaMoldura.NENHUM,
    margens: PaddingValues = PaddingValues(16.dp),
    espacamento: Dp = 12.dp,
    alinhamento: Alignment.Horizontal = Alignment.Start,
    conteudo: @Composable ColumnScope.() -> Unit,
) {
    val cores = MaterialTheme.colorScheme
    val fundo = if (tom == TomDaMoldura.AVISO) cores.errorContainer else cores.surfaceContainerLow
    val filete = if (tom == TomDaMoldura.AVISO) cores.error else cores.outline
    val fileteInterior = if (tom == TomDaMoldura.AVISO) cores.error.copy(alpha = 0.45f) else cores.outlineVariant
    // Cada moldura só abre a imagem do ornamento que usa.
    val estrela = if (ornamento == OrnamentoDaMoldura.ESTRELAS) ImageBitmap.imageResource(R.drawable.estrela) else null
    val quadrante = if (ornamento == OrnamentoDaMoldura.QUADRANTES) ImageBitmap.imageResource(R.drawable.ornato_canto) else null
    val tinta = remember(filete) { ColorFilter.tint(filete) }
    Column(
        modifier = modifier
            .drawBehind {
                val folga = FOLGA_DO_FILETE.toPx()
                val traco = 1.dp.toPx()
                drawRect(fundo)
                drawRect(filete, topLeft = Offset(traco / 2, traco / 2), size = Size(size.width - traco, size.height - traco), style = Stroke(traco))
                drawRect(fileteInterior, topLeft = Offset(folga, folga), size = Size(size.width - 2 * folga, size.height - 2 * folga), style = Stroke(traco))
                when (ornamento) {
                    OrnamentoDaMoldura.NENHUM -> Unit
                    OrnamentoDaMoldura.ESTRELAS -> {
                        // Cada estrela fica centrada entre os dois filetes, meio para fora da moldura. Por
                        // baixo dela, a parte do canto que fica dentro da moldura volta à cor do fundo,
                        // para os filetes pararem antes da estrela em vez de a atravessarem.
                        val lado = LADO_DA_ESTRELA.toPx()
                        val fora = lado / 2 - folga / 2
                        cantos(size, lado, paraFora = fora) { canto ->
                            drawRect(fundo, topLeft = Offset.Zero, size = Size(lado - fora, lado - fora))
                            if (estrela != null) imagem(estrela, canto, lado, tinta)
                        }
                    }
                    OrnamentoDaMoldura.QUADRANTES -> {
                        val lado = LADO_DO_QUADRANTE.toPx()
                        cantos(size, lado, paraFora = -(folga + traco)) { canto -> if (quadrante != null) imagem(quadrante, canto, lado, tinta) }
                    }
                }
            }
            .padding(margens),
        verticalArrangement = Arrangement.spacedBy(espacamento),
        horizontalAlignment = alinhamento,
    ) {
        // O que se escreve dentro da moldura usa a cor de texto que condiz com o fundo dela.
        CompositionLocalProvider(LocalContentColor provides if (tom == TomDaMoldura.AVISO) cores.onErrorContainer else cores.onSurface) { conteudo() }
    }
}

/**
 * Uma pergunta ao jogador, por cima do ecrã, com duas respostas: desistir (a que não estraga nada,
 * que também vale se tocar fora ou carregar em voltar, e que vem em destaque) e confirmar. É uma moldura de carta com
 * quadrantes nos cantos.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DialogoDeConfirmacao(titulo: String, texto: String, confirmar: String, desistir: String, aoConfirmar: () -> Unit, aoDesistir: () -> Unit) {
    BasicAlertDialog(onDismissRequest = aoDesistir) {
        Moldura(
            ornamento = OrnamentoDaMoldura.QUADRANTES,
            margens = PaddingValues(start = 24.dp, top = 26.dp, end = 24.dp, bottom = 10.dp),
            espacamento = 14.dp,
        ) {
            Titulo(titulo, estilo = MaterialTheme.typography.titleLarge)
            // Se o texto não couber (letra muito grande num ecrã pequeno), é ele que se desloca: o
            // título e os botões ficam sempre à vista.
            Text(texto, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()))
            // Lado a lado se couberem; com a letra do telemóvel grande, um por baixo do outro.
            // A resposta que não estraga nada tem contorno; a outra é só texto. Assim não se confundem
            // quando se decide depressa.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BotaoSecundario(desistir, aoDesistir)
                TextButton(onClick = aoConfirmar, modifier = Modifier.heightIn(min = ALTURA_DE_TOQUE)) { Text(confirmar) }
            }
        }
    }
}

/**
 * Chama `desenhar` para cada um dos quatro cantos de um retângulo, já com o espelhamento certo: o
 * que for desenhado como canto superior esquerdo aparece virado para cada um dos outros três.
 * `paraFora` puxa os cantos para fora do retângulo (ou para dentro, se for negativo).
 */
internal inline fun DrawScope.cantos(tamanho: Size, lado: Float, paraFora: Float = 0f, desenhar: DrawScope.(cantoSuperiorEsquerdo: Offset) -> Unit) {
    val origem = Offset(-paraFora, -paraFora)
    for (naDireita in listOf(false, true)) {
        for (emBaixo in listOf(false, true)) {
            // Espelha em relação ao centro do retângulo: o canto superior esquerdo vai parar aos outros.
            scale(scaleX = if (naDireita) -1f else 1f, scaleY = if (emBaixo) -1f else 1f, pivot = Offset(tamanho.width / 2, tamanho.height / 2)) {
                desenhar(origem)
            }
        }
    }
}

/** Desenha uma imagem quadrada, pintada, com `lado` de lado e o canto superior esquerdo em `canto`. */
internal fun DrawScope.imagem(imagem: ImageBitmap, canto: Offset, lado: Float, tinta: ColorFilter, alfa: Float = 1f) {
    drawImage(
        image = imagem,
        dstOffset = IntOffset(canto.x.roundToInt(), canto.y.roundToInt()),
        dstSize = IntSize(lado.roundToInt(), lado.roundToInt()),
        alpha = alfa,
        colorFilter = tinta,
    )
}

/**
 * O planeta (a imagem da esfera) a rolar: desenhado com `lado` de lado, centrado em `centro`, rodado
 * `graus` sobre si próprio. Quem o move calcula a rotação a partir do caminho que ele já fez, como
 * uma roda: avançar um raio é rodar um radiano.
 *
 * Não leva nenhum disco por baixo: as linhas que passariam por ele são cortadas à volta dele (ver
 * `foraDoPlaneta`), e vê-se o fundo verdadeiro (papel, padrão, rosa dos ventos) entre o planeta e o anel.
 */
internal fun DrawScope.planetaARolar(imagem: ImageBitmap, centro: Offset, lado: Float, graus: Float, tinta: ColorFilter) {
    rotate(degrees = graus, pivot = centro) { imagem(imagem, Offset(centro.x - lado / 2, centro.y - lado / 2), lado, tinta) }
}

/**
 * Quantos graus roda um planeta com `lado` de lado ao fazer a fração `feito` (de 0 a 1) de um
 * percurso de `comprimento`. Rola quase sem escorregar, mas o percurso inteiro dá sempre um número
 * inteiro de voltas (pelo menos uma): o planeta para direito nas duas pontas, com o anel na posição
 * da imagem.
 */
internal fun grausARolar(feito: Float, comprimento: Float, lado: Float): Float {
    if (lado <= 0f || comprimento <= 0f) return 0f
    val voltas = (comprimento / (PI.toFloat() * lado)).roundToInt().coerceAtLeast(1)
    return feito * voltas * 360f
}

/**
 * Desenha `desenho` com um buraco redondo em volta do planeta: as linhas param antes de lhe tocar.
 * `buraco` é um `Path` guardado por quem desenha (`remember { Path() }`), refeito aqui a cada quadro
 * em vez de se criar um novo trinta vezes por segundo.
 */
internal fun DrawScope.foraDoPlaneta(buraco: Path, centro: Offset, raio: Float, desenho: DrawScope.() -> Unit) {
    buraco.reset()
    buraco.addOval(Rect(centro, raio))
    clipPath(buraco, clipOp = ClipOp.Difference) { desenho() }
}

/**
 * Desenha só o quadrante superior esquerdo de uma imagem quadrada (o canto de um visor, por
 * exemplo), com `lado` de lado e o canto superior esquerdo em `canto`.
 */
internal fun DrawScope.quadrante(imagem: ImageBitmap, canto: Offset, lado: Float, tinta: ColorFilter, alfa: Float = 1f) {
    drawImage(
        image = imagem,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(imagem.width / 2, imagem.height / 2),
        dstOffset = IntOffset(canto.x.roundToInt(), canto.y.roundToInt()),
        dstSize = IntSize(lado.roundToInt(), lado.roundToInt()),
        alpha = alfa,
        colorFilter = tinta,
    )
}

/**
 * O título de um ecrã ou de uma secção, em versaletes. O leitor de ecrã anuncia-o como título.
 * (Tinha um filete ornamental por baixo, que a equipa tirou: desalinhado com o texto e a mais.)
 */
@Composable
fun Titulo(
    texto: String,
    modifier: Modifier = Modifier,
    estilo: TextStyle = MaterialTheme.typography.headlineMedium,
    cor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Text(texto.comAlgarismosLegiveis(), style = estilo, color = cor, modifier = modifier.semantics { heading() })
}

/**
 * Sinal de que algo está a decorrer: o anel graduado do circuito a rodar devagar à volta de uma
 * rosa dos ventos parada, como o limbo de um instrumento a ser acertado. Em tamanho pequeno fica só
 * o anel (a rosa não se percebia). É só decoração: quem o usa põe ao lado o texto que diz o que se
 * espera.
 */
@Composable
fun RodaDeEspera(modifier: Modifier = Modifier, tamanho: Dp = 56.dp, cor: Color = MaterialTheme.colorScheme.primary) {
    val volta by rememberInfiniteTransition(label = "espera").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 2_800, easing = LinearEasing), RepeatMode.Restart),
        label = "volta",
    )
    Box(modifier = modifier.size(tamanho), contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(R.drawable.anel),
            contentDescription = null,
            colorFilter = ColorFilter.tint(cor),
            modifier = Modifier.size(tamanho).graphicsLayer { rotationZ = volta },
        )
        if (tamanho >= 40.dp) {
            Image(
                painter = painterResource(R.drawable.rosa_dos_ventos),
                contentDescription = null,
                colorFilter = ColorFilter.tint(cor),
                modifier = Modifier.size(tamanho * 0.5f),
            )
        }
    }
}

/** Um cabeçalho de secção, em versaletes pequenas. O leitor de ecrã anuncia-o como título. */
@Composable
fun Cabecalho(texto: String, modifier: Modifier = Modifier, cor: Color = MaterialTheme.colorScheme.onSurface) {
    Text(texto.comAlgarismosLegiveis(), style = MaterialTheme.typography.titleSmall, color = cor, modifier = modifier.fillMaxWidth().semantics { heading() })
}
