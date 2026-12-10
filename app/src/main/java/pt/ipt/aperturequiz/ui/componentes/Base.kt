package pt.ipt.aperturequiz.ui.componentes

import android.graphics.Matrix
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.jogo.MAXIMO_DE_RELIGACOES
import pt.ipt.aperturequiz.jogo.Religacao
import pt.ipt.aperturequiz.ui.tema.LocalCoresDeDecoracao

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

/**
 * O fundo de todos os ecrãs: a cor de base do tema (papel ou céu) com um padrão muito discreto de
 * órbitas e estrelas por cima. O padrão é uma imagem gerada, só com o traço, repetida em mosaico e
 * pintada com a cor de traço do tema. Essa cor é ténue de propósito: há texto por cima do padrão, e
 * o contraste tem de chegar mesmo em cima de uma linha (ver `CoresDeDecoracao`).
 */
@Composable
fun FundoDaAplicacao(modifier: Modifier = Modifier, conteudo: @Composable () -> Unit) {
    val padrao = ImageBitmap.imageResource(R.drawable.fundo_orbitas)
    val ladoDoMosaico = with(LocalDensity.current) { LADO_DO_MOSAICO.toPx() }
    val mosaico = remember(padrao, ladoDoMosaico) { Mosaico(padrao, ladoDoMosaico / padrao.width) }
    val cores = MaterialTheme.colorScheme
    val traco = LocalCoresDeDecoracao.current.tracoDoFundo
    val tinta = remember(traco) { ColorFilter.tint(traco) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color = cores.surface)
                drawRect(brush = mosaico, colorFilter = tinta)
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
