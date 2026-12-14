package pt.ipt.aperturequiz.ui.componentes

import android.graphics.Matrix
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.jogo.MAXIMO_DE_RELIGACOES
import pt.ipt.aperturequiz.jogo.Religacao
import pt.ipt.aperturequiz.ui.tema.LocalCoresDeDecoracao

/** Altura mínima de tudo o que se toca: dedos grandes, mãos a tremer, telemóvel inclinado. */
val ALTURA_DE_TOQUE = 56.dp

/**
 * A estrutura comum a todos os ecrãs: uma coluna centrada, com margens, que ocupa o ecrã inteiro.
 *
 * Os ecrãs estão pensados para caber num só ecrã, sem deslocar: o espaço que sobra vai para as
 * peças flexíveis (`IlustracaoFlexivel`, `Modifier.weight`), que encolhem ou desaparecem quando o
 * espaço falta. Só quando nem assim cabe (letra do telemóvel muito grande, teclado aberto, ecrã
 * pequeno) é que a coluna passa a deslocar-se: nada fica cortado nem escondido.
 *
 * Como funciona: dentro de uma coluna que se desloca, a altura disponível é infinita e os pesos
 * (`weight`) não teriam espaço a repartir. Por isso a coluna de dentro tem como altura mínima a do
 * ecrã: os pesos repartem o que sobra até essa altura (é o que o Compose faz quando a altura máxima
 * é infinita), e para lá dela a coluna cresce e desloca-se.
 */
@Composable
fun ColunaDoEcra(
    modifier: Modifier = Modifier,
    centrada: Boolean = false,
    conteudo: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val alturaUtil = (maxHeight - MARGEM_VERTICAL * 2).coerceAtLeast(0.dp)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = MARGEM_VERTICAL),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Num ecrã largo o texto não se estica de ponta a ponta.
            Column(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(min = alturaUtil),
                verticalArrangement = Arrangement.spacedBy(ESPACO_ENTRE_PECAS, if (centrada) Alignment.CenterVertically else Alignment.Top),
                content = conteudo,
            )
        }
    }
}

/** A margem por cima e por baixo de cada ecrã. */
private val MARGEM_VERTICAL = 20.dp

/** O espaço entre duas peças seguidas de um ecrã. */
val ESPACO_ENTRE_PECAS = 16.dp

/** Abaixo desta altura uma ilustração já não se percebe: em vez de a mostrar minúscula, não se mostra. */
internal val ALTURA_MINIMA_DA_ILUSTRACAO = 72.dp

/**
 * Uma ilustração que ocupa o espaço que sobra no ecrã, até `tamanho`: encolhe quando o espaço é
 * pouco e desaparece quando é menos do que o necessário para se perceber. É o que deixa cada ecrã
 * caber sem deslocar: quem cede espaço é a decoração, nunca o conteúdo.
 *
 * Com `ocupaOQueSobra`, a ilustração fica com todo o espaço livre (e o que vem depois dela desce
 * até ao fundo do ecrã); sem ele, fica só com o tamanho dela, e num ecrã centrado o conjunto
 * continua ao centro.
 */
@Composable
fun ColumnScope.IlustracaoFlexivel(
    @DrawableRes imagem: Int,
    tamanho: Dp = 200.dp,
    cor: Color = MaterialTheme.colorScheme.outline,
    alinhamento: Alignment = Alignment.Center,
    ocupaOQueSobra: Boolean = true,
    aoTocar: (() -> Unit)? = null,
) {
    // Um toque na ilustração não é anunciado ao leitor de ecrã (não tem papel de botão): serve só
    // para segredos, como o da cúpula do observatório.
    val toque by rememberUpdatedState(aoTocar)
    BoxWithConstraints(modifier = Modifier.weight(1f, fill = ocupaOQueSobra).fillMaxWidth(), contentAlignment = alinhamento) {
        val lado = minOf(maxHeight, maxWidth, tamanho)
        if (lado >= ALTURA_MINIMA_DA_ILUSTRACAO) {
            Image(
                painter = painterResource(imagem),
                contentDescription = null,
                colorFilter = ColorFilter.tint(cor),
                modifier = Modifier
                    .size(lado)
                    .entrada()
                    .then(if (aoTocar == null) Modifier else Modifier.pointerInput(Unit) { detectTapGestures { toque?.invoke() } }),
            )
        }
    }
}

/** Faixa que avisa que a ligação caiu e o que a aplicação está a fazer quanto a isso. */
@Composable
fun FaixaDeLigacao(religacao: Religacao?, modifier: Modifier = Modifier) {
    if (religacao == null) return
    Moldura(
        tom = TomDaMoldura.AVISO,
        margens = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        // Quem usa leitor de ecrã ouve o aviso sem ter de o procurar.
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            // O anel a rodar diz que a aplicação está a tratar do assunto.
            RodaDeEspera(tamanho = 24.dp, cor = MaterialTheme.colorScheme.onErrorContainer)
            Text(
                text = if (religacao.aRecuperarClassificacao) {
                    stringResource(R.string.ligacao_a_recuperar)
                } else {
                    stringResource(R.string.ligacao_a_religar, religacao.tentativa, MAXIMO_DE_RELIGACOES)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * Um ícone da aplicação. Os ícones são imagens geradas, a uma só cor e com fundo transparente; aqui
 * são pintados com a cor do texto à volta (ou com a que for pedida). São sempre acompanhados de
 * texto, por isso o leitor de ecrã passa-lhes ao lado.
 */
@Composable
fun Icone(@DrawableRes imagem: Int, modifier: Modifier = Modifier, cor: Color = LocalContentColor.current, tamanho: Dp = 24.dp) {
    Icon(painter = painterResource(imagem), contentDescription = null, tint = cor, modifier = modifier.size(tamanho))
}

/** Botão discreto para sair da sala ou do jogo, com o ícone da porta. */
@Composable
fun BotaoDeSair(texto: String, aoSair: () -> Unit) {
    TextButton(onClick = aoSair, modifier = Modifier.heightIn(min = ALTURA_DE_TOQUE)) {
        Icone(R.drawable.icone_sair)
        Spacer(Modifier.width(8.dp))
        Text(texto)
    }
}

/**
 * Uma ilustração: uma gravura gerada, a uma só cor, pintada com um tom discreto do tema. É só
 * decoração (o leitor de ecrã passa-lhe ao lado) e nunca empurra para fora do ecrã o que interessa.
 */
@Composable
fun Ilustracao(@DrawableRes imagem: Int, modifier: Modifier = Modifier, tamanho: Dp = 168.dp, cor: Color = MaterialTheme.colorScheme.outline) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(imagem),
            contentDescription = null,
            colorFilter = ColorFilter.tint(cor),
            modifier = Modifier.size(tamanho),
        )
    }
}

/** O lado de cada mosaico do padrão do fundo: o padrão tem o mesmo tamanho em todos os telemóveis. */
private val LADO_DO_MOSAICO = 384.dp

/** Quanto o padrão do fundo desliza (para o lado e para baixo) de um ecrã para o seguinte. */
private val PASSO_DO_PADRAO_X = 56.dp
private val PASSO_DO_PADRAO_Y = 32.dp

/** Quanto a rosa dos ventos do fundo roda de um ecrã para o seguinte, em graus. */
private const val PASSO_DA_ROSA = 22.5f

/**
 * O fundo de todos os ecrãs, em camadas, por baixo da interface:
 *
 * 1. a cor de base do tema (papel ou céu);
 * 2. um padrão muito discreto de órbitas e estrelas, repetido em mosaico;
 * 3. uma grande rosa dos ventos, meio fora do ecrã, no canto de cima.
 *
 * As duas imagens são geradas, só com o traço, e pintadas com a cor de traço do tema. Essa cor é
 * ténue de propósito: há texto por cima delas, e o contraste tem de chegar mesmo em cima de uma linha
 * (ver `CoresDeDecoracao`). Como as duas usam a mesma cor opaca, onde se cruzam não ficam mais
 * escuras: o contraste medido continua a valer.
 *
 * O fundo não muda com o ecrã: os ecrãs trocam por cima dele, e ele só se mexe um pouco a cada mudança
 * (`cena` conta as mudanças): o padrão desliza e a rosa roda, devagar, como um plano mais distante.
 * É o efeito de profundidade (paralaxe) que separa a interface do fundo. Sem animações no Android,
 * o fundo salta logo para a posição nova.
 */
@Composable
fun FundoDaAplicacao(cena: Int, modifier: Modifier = Modifier, conteudo: @Composable () -> Unit) {
    val padrao = ImageBitmap.imageResource(R.drawable.fundo_orbitas)
    val rosa = ImageBitmap.imageResource(R.drawable.rosa_dos_ventos)
    val densidade = LocalDensity.current
    val ladoDoMosaico = with(densidade) { LADO_DO_MOSAICO.toPx() }
    val mosaico = remember(padrao, ladoDoMosaico) { Mosaico(padrao, ladoDoMosaico / padrao.width) }
    val cores = MaterialTheme.colorScheme
    val traco = LocalCoresDeDecoracao.current.tracoDoFundo
    val tinta = remember(traco) { ColorFilter.tint(traco) }
    val reduzidas = LocalAnimacoesReduzidas.current
    val posicao by animateFloatAsState(
        targetValue = cena.toFloat(),
        animationSpec = if (reduzidas) snap() else tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "paralaxe",
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color = cores.surface)
                // O padrão: desliza um passo por cada ecrã novo (sem sair do primeiro mosaico, para
                // as contas nunca crescerem).
                val dx = (posicao * PASSO_DO_PADRAO_X.toPx()) % ladoDoMosaico
                val dy = (posicao * PASSO_DO_PADRAO_Y.toPx()) % ladoDoMosaico
                translate(left = dx, top = dy) {
                    drawRect(brush = mosaico, topLeft = Offset(-dx, -dy), size = size, colorFilter = tinta)
                }
                // A rosa dos ventos: maior do que a largura do ecrã, com o centro perto do canto de cima.
                val ladoDaRosa = size.width * 1.3f
                val centro = Offset(size.width * 0.9f, size.height * 0.08f)
                rotate(degrees = posicao * PASSO_DA_ROSA, pivot = centro) {
                    drawImage(
                        image = rosa,
                        dstOffset = IntOffset((centro.x - ladoDaRosa / 2).roundToInt(), (centro.y - ladoDaRosa / 2).roundToInt()),
                        dstSize = IntSize(ladoDaRosa.roundToInt(), ladoDaRosa.roundToInt()),
                        colorFilter = tinta,
                    )
                }
            },
    ) {
        // Quem desenha por cima deste fundo escreve com a cor de texto do tema. (Sem isto, um
        // contentor transparente deixava o texto a preto, ilegível no tema escuro.)
        CompositionLocalProvider(LocalContentColor provides cores.onSurface, content = conteudo)
    }
}

/** Uma imagem repetida em mosaico nos dois sentidos, com cada mosaico esticado por `escala`. */
private class Mosaico(private val imagem: ImageBitmap, private val escala: Float) : ShaderBrush() {
    override fun createShader(size: Size): Shader =
        ImageShader(imagem, TileMode.Repeated, TileMode.Repeated).apply { setLocalMatrix(Matrix().apply { setScale(escala, escala) }) }
}
