package pt.ipt.aperturequiz.ui.ecras

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.flow.StateFlow
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.jogo.FaseDaRonda
import pt.ipt.aperturequiz.jogo.RondaEmCurso
import pt.ipt.aperturequiz.jogo.circuito.Dica
import pt.ipt.aperturequiz.jogo.circuito.Esfera
import pt.ipt.aperturequiz.jogo.circuito.Percurso
import pt.ipt.aperturequiz.jogo.circuito.QuadroDoCircuito
import pt.ipt.aperturequiz.jogo.circuito.Rumo
import pt.ipt.aperturequiz.jogo.circuito.alvoAtual
import pt.ipt.aperturequiz.jogo.circuito.dicas
import pt.ipt.aperturequiz.jogo.circuito.fracaoDePermanencia
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import pt.ipt.aperturequiz.modelo.comoPontos
import pt.ipt.aperturequiz.ui.componentes.LocalAnimacoesReduzidas
import pt.ipt.aperturequiz.ui.componentes.PecasDoCircuito
import pt.ipt.aperturequiz.ui.tema.LocalCoresDeDecoracao
import pt.ipt.aperturequiz.ui.tema.comAlgarismosLegiveis

/** Raio com que a esfera é desenhada, em fração do lado da arena. Para as regras só conta o centro dela. */
private const val RAIO_DA_ESFERA = 0.028f

/**
 * O disco da cor do fundo por trás da esfera, em relação ao raio dela. Sem ele, a esfera quase
 * desaparecia em cima de um nó acabado de ativar (que é um disco cheio).
 */
private const val HALO_DA_ESFERA = 1.25f

/** A arena nunca ocupa mais do que esta parte da altura do ecrã, para o texto por baixo caber sem deslizar. */
private const val PARTE_DA_ALTURA = 0.55f

/**
 * A ronda de Circuito de Energia: a arena e, por baixo, o que o jogador tem de fazer a seguir.
 * Não há botões nem zonas de toque para mover a esfera: só a inclinação do telemóvel.
 *
 * `pecas` são as imagens da arena, que a aplicação abre ao arrancar; vale `null` enquanto não chegam.
 */
@Composable
fun Circuito(desafio: DesafioCircuito, ronda: RondaEmCurso, quadros: StateFlow<QuadroDoCircuito?>, temAcelerometro: Boolean, pecas: PecasDoCircuito?) {
    // Textos do servidor: simples.
    Text(desafio.enunciado.ifBlank { stringResource(R.string.ronda_circuito_titulo) }.comAlgarismosLegiveis(), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    if (desafio.descricao != null) Text(desafio.descricao, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

    if (!temAcelerometro) {
        Text(stringResource(R.string.circuito_sem_acelerometro), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
        return
    }

    val total = desafio.nos.size
    val fase = ronda.fase
    // Chegar à meta só conta como concluir se o servidor não recusou o resultado (ronda já fechada).
    val recusado = fase is FaseDaRonda.CircuitoConcluido && fase.recusada
    val concluido = fase is FaseDaRonda.CircuitoConcluido && !recusado
    // A arena é um desenho: quem usa leitor de ecrã ouve, em vez dela, para que lado inclinar o
    // telemóvel. Só enquanto se joga.
    val dica = if (fase == FaseDaRonda.AJogar) dicaDoCircuito(desafio, ronda.indice, quadros) else null
    Arena(desafio, ronda.indice, quadros, pecas, recusado = recusado, descricao = when {
        concluido -> stringResource(R.string.circuito_arena_concluida)
        dica != null -> textoDaDica(dica)
        else -> stringResource(R.string.circuito_arena_descricao, ronda.nosAtivados, total)
    })

    val pontos = ronda.pontosDoCircuito
    val situacao = when {
        recusado -> stringResource(R.string.circuito_recusado)
        fase is FaseDaRonda.CircuitoConcluido && !fase.enviada -> stringResource(R.string.circuito_concluido_sem_ligacao)
        concluido && pontos == 1.0 -> stringResource(R.string.circuito_concluido_com_um_ponto)
        concluido && pontos != null -> stringResource(R.string.circuito_concluido_com_pontos, pontos.comoPontos())
        concluido -> stringResource(R.string.circuito_concluido)
        fase == FaseDaRonda.TempoEsgotado -> stringResource(R.string.ronda_tempo_esgotado)
        ronda.nosAtivados < total -> stringResource(R.string.circuito_proximo_no, ronda.nosAtivados + 1, total)
        total == 0 -> stringResource(R.string.circuito_so_meta)
        else -> stringResource(R.string.circuito_meta)
    }
    // Enquanto há dica, é ela que o leitor de ecrã vai dizendo (já traz o número do nó): duas frases a
    // anunciarem-se ao mesmo tempo atropelavam-se. Sem dica, anuncia-se a situação.
    Text(situacao, style = MaterialTheme.typography.titleMedium, modifier = if (dica == null) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier)
    if (fase == FaseDaRonda.AJogar) {
        // Para quem ouve em vez de ver, a explicação diz também o que é «a frente» nas dicas.
        val comoJogarParaOuvir = stringResource(R.string.circuito_como_jogar_para_ouvir)
        Text(
            text = stringResource(R.string.circuito_como_jogar),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { contentDescription = comoJogarParaOuvir },
        )
    }
}

/**
 * A dica a dar agora a quem joga sem ver a arena, ou `null` se não há nada a dizer. Segue a esfera,
 * mas muda poucas vezes: o ritmo é o de `dicas`, em `jogo/circuito/Dica.kt`. Com a aplicação fora
 * de vista não se calcula nada.
 */
@Composable
private fun dicaDoCircuito(desafio: DesafioCircuito, indiceDaRonda: Int, quadros: StateFlow<QuadroDoCircuito?>): Dica? {
    val dicas = remember(desafio, indiceDaRonda, quadros) { quadros.dicas(desafio, indiceDaRonda) }
    return dicas.collectAsStateWithLifecycle(initialValue = null).value
}

/** A dica por palavras: «Nó 2: inclina para a frente e para a direita.» */
@Composable
private fun textoDaDica(dica: Dica): String = when (dica) {
    is Dica.Ficar -> dica.no?.let { stringResource(R.string.circuito_dica_ficar_no, it) } ?: stringResource(R.string.circuito_dica_ficar_meta)
    is Dica.Inclinar -> {
        val rumo = stringResource(
            when (dica.rumo) {
                Rumo.DIREITA -> R.string.rumo_direita
                Rumo.FRENTE_DIREITA -> R.string.rumo_frente_direita
                Rumo.FRENTE -> R.string.rumo_frente
                Rumo.FRENTE_ESQUERDA -> R.string.rumo_frente_esquerda
                Rumo.ESQUERDA -> R.string.rumo_esquerda
                Rumo.TRAS_ESQUERDA -> R.string.rumo_tras_esquerda
                Rumo.TRAS -> R.string.rumo_tras
                Rumo.TRAS_DIREITA -> R.string.rumo_tras_direita
            },
        )
        dica.no?.let { stringResource(R.string.circuito_dica_no, it, rumo) } ?: stringResource(R.string.circuito_dica_meta, rumo)
    }
}

/*
 * Medidas das imagens das peças (em fração de metade do lado da imagem), tiradas dos próprios
 * ficheiros. Servem para as desenhar à escala.
 *
 * Os nós são sóis (o disco ocupa 0,45 e as pontas dos raios chegam a 0,98). O círculo que conta
 * para o jogo passa a meio dos raios, a 0,716: o sol tem assim o tamanho que tinha a imagem antiga
 * do nó, e quem leva a esfera «para dentro do sol» está dentro do círculo. No alvo atual, o anel
 * graduado marca o círculo exato.
 */
private const val CIRCULO_DO_NO = 0.716f

/** Segurança: o relógio do acender da meta nunca corre mais do que isto. */
private const val LIMITE_DO_RELOGIO_DO_ACENDER_MS = 3_000L

/** Quanto dura o acender de um nó (o sol cresce, roda um oitavo de volta e solta um anel). */
private const val DURACAO_DO_ACENDER_MS = 650L
/**
 * O círculo da meta em fração de metade do lado da imagem: o anel de latão vai até à borda da
 * imagem, e o círculo que conta para o jogo é a borda de fora do anel (como na meta antiga, a traço).
 */
private const val ANEL_DA_META = 0.99f
private const val DISCO_DA_ESFERA = 0.57f
private const val CIRCULO_DO_ANEL = 0.60f
private const val CANTOS_DO_VISOR = 0.824f

/**
 * A arena, desenhada num `Canvas`. O servidor envia posições e raios entre 0 e 1, com a origem no
 * canto superior esquerdo; aqui multiplicam-se pelo lado do quadrado, em píxeis. A arena é quadrada
 * para um círculo do servidor ser um círculo no ecrã.
 *
 * As peças (carta do chão, nós, visor, anel de permanência, meta, esfera) são imagens geradas, a uma
 * só cor e com fundo transparente; o código coloca-as nas posições do servidor, dá-lhes o tamanho
 * certo e pinta-as com a cor do tema. O visor fecha-se sobre o alvo e o anel vai-se revelando
 * enquanto a esfera lá fica.
 *
 * A posição da esfera muda 60 vezes por segundo. Para isso não obrigar a refazer o ecrã inteiro, o
 * quadro só é lido dentro do desenho: quando muda, repete-se o desenho e mais nada.
 */
@Composable
private fun Arena(desafio: DesafioCircuito, indiceDaRonda: Int, quadros: StateFlow<QuadroDoCircuito?>, pecas: PecasDoCircuito?, recusado: Boolean, descricao: String) {
    val quadroAtual = quadros.collectAsStateWithLifecycle()
    val cores = MaterialTheme.colorScheme
    val decoracao = LocalCoresDeDecoracao.current
    val medidor = rememberTextMeasurer()
    val letra = MaterialTheme.typography.labelMedium
    val densidade = LocalDensity.current

    // As tintas: criadas uma vez por tema, e não em cada desenho.
    val tintaDoAlvo = remember(cores) { ColorFilter.tint(cores.primary) }
    val tintaAtiva = remember(cores) { ColorFilter.tint(cores.secondary) }
    val tintaDaEsfera = remember(cores) { ColorFilter.tint(cores.onSurface) }
    val tintaDaCarta = remember(decoracao) { ColorFilter.tint(decoracao.tracoDaArena) }
    val recorte = remember { Path() }
    // Quando se acendeu cada nó, para a animação do acender. Um circuito novo começa do zero.
    val reduzidas = LocalAnimacoesReduzidas.current
    // Um lugar por nó e mais um, o último, para a meta.
    val acendimentos = remember(desafio, indiceDaRonda, reduzidas) { Acendimentos(desafio.nos.size + 1, semAnimacao = reduzidas) }
    // Ao concluir o circuito, a simulação para e deixam de chegar quadros: sem mais nada, a arena não
    // se voltava a desenhar e a meta ficava parada no primeiro instante do acender. Durante o acender
    // da meta, este relógio pede um desenho novo a cada imagem do ecrã, até o desenho dizer que a
    // animação acabou. Uma conclusão que o servidor recusou não acende a meta.
    val concluido by remember(quadros, desafio, indiceDaRonda, recusado) {
        derivedStateOf { !recusado && quadroAtual.value?.takeIf { it.indiceDaRonda == indiceDaRonda && it.desafio == desafio }?.percurso?.concluido == true }
    }
    var relogioDoAcender by remember { mutableLongStateOf(0L) }
    // Sem imagens (desenho provisório) ou sem animações não há acender para acompanhar.
    LaunchedEffect(concluido, acendimentos, pecas != null, reduzidas) {
        if (!concluido || pecas == null || reduzidas) return@LaunchedEffect
        val limite = SystemClock.uptimeMillis() + LIMITE_DO_RELOGIO_DO_ACENDER_MS
        do {
            withFrameMillis { relogioDoAcender = it }
        } while (acendimentos.aAcender(desafio.nos.size, SystemClock.uptimeMillis(), ACENDER_DA_META.duracaoMs) && SystemClock.uptimeMillis() < limite)
        // Se o limite chegou primeiro, a meta passa a acesa de vez e desenha-se uma última vez.
        if (acendimentos.aAcender(desafio.nos.size, SystemClock.uptimeMillis(), ACENDER_DA_META.duracaoMs)) {
            acendimentos.acabar(desafio.nos.size)
            withFrameMillis { relogioDoAcender = it }
        }
    }

    // O lado da arena: a largura toda, mas nunca mais do que uma parte da altura do ecrã.
    val alturaDoEcra = with(densidade) { LocalWindowInfo.current.containerSize.height.toDp() }
    val fino = with(densidade) { 1.5.dp.toPx() }
    val tracoFino = remember(fino) { Stroke(fino) }
    val pontilhado = remember(fino) { PathEffect.dashPathEffect(floatArrayOf(fino * 2, fino * 4)) }

    // Os números de ordem dos nós, medidos uma vez; cada um assenta num disco com esta folga à volta.
    val numeros = remember(desafio, letra, medidor) { desafio.nos.indices.map { medidor.measure((it + 1).toString(), letra) } }
    val folgaDaEtiqueta = with(densidade) { 3.dp.toPx() }
    val maiorBase = remember(numeros, folgaDaEtiqueta) { numeros.maxOfOrNull { max(it.size.width, it.size.height) / 2f + folgaDaEtiqueta } ?: 0f }
    val cantos = remember(desafio, maiorBase) { CantosDasEtiquetas(desafio, maiorBase) }
    val margem = remember(desafio) { margemDaArena(desafio).toFloat() }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .widthIn(max = alturaDoEcra * PARTE_DA_ALTURA)
                .fillMaxWidth()
                .aspectRatio(1f)
                .clipToBounds()
                // Pede-se ao leitor de ecrã que diga a descrição quando ela muda, sem ser preciso tocar
                // na arena. (Ele pode saltar anúncios muito seguidos: por isso as dicas são espaçadas.)
                .semantics {
                    contentDescription = descricao
                    liveRegion = LiveRegionMode.Polite
                },
        ) {
            // Lido aqui só para o desenho se repetir enquanto a meta se acende (ver `relogioDoAcender`).
            relogioDoAcender
            // Só serve o quadro desta ronda e deste desafio (o de um circuito anterior fica guardado
            // até este começar). Antes de chegar o primeiro, a esfera aparece no centro; e uma posição
            // que não seja um número nunca chega ao desenho.
            val quadro = quadroAtual.value?.takeIf { it.indiceDaRonda == indiceDaRonda && it.desafio == desafio }
            val esfera = quadro?.esfera?.takeIf { it.x.isFinite() && it.y.isFinite() } ?: Esfera()
            val percurso = quadro?.percurso ?: Percurso()

            // A arena ocupa o desenho todo menos a margem de que este circuito precisa a toda a volta.
            val lado = size.minDimension / (1 + 2 * margem)
            val canto = Offset((size.width - lado) / 2, (size.height - lado) / 2)
            fun ponto(x: Double, y: Double) = Offset(canto.x + (x * lado).toFloat(), canto.y + (y * lado).toFloat())

            // O chão da arena: uma carta celeste (círculos, raios e escala na margem), em traço ténue,
            // dentro das quatro paredes.
            drawRect(color = cores.surface, topLeft = canto, size = Size(lado, lado))
            if (pecas != null) {
                drawImage(
                    image = pecas.carta,
                    dstOffset = IntOffset(canto.x.roundToInt(), canto.y.roundToInt()),
                    dstSize = IntSize(lado.roundToInt(), lado.roundToInt()),
                    colorFilter = tintaDaCarta,
                )
            }
            drawRect(color = cores.outline, topLeft = canto, size = Size(lado, lado), style = tracoFino)

            val nos = desafio.nos
            val meta = desafio.meta
            val ativados = percurso.ativos.size
            val centroDaMeta = ponto(meta.x, meta.y)
            val raioDaMeta = (meta.raio * lado).toFloat()
            val centroDaEsfera = ponto(esfera.x, esfera.y)
            val raioDaEsfera = lado * RAIO_DA_ESFERA

            // O caminho: uma linha pontilhada de nó em nó, pela ordem, até à meta (cheia no que já foi
            // feito). Cada troço vai da borda de um círculo à borda do seguinte, sem os atravessar.
            for (indice in nos.indices) {
                val de = ponto(nos[indice].x, nos[indice].y)
                val seguinte = nos.getOrNull(indice + 1)
                val para = if (seguinte != null) ponto(seguinte.x, seguinte.y) else centroDaMeta
                val comprimento = (para - de).getDistance()
                val folgaDe = (nos[indice].raio * lado).toFloat()
                val folgaPara = ((seguinte?.raio ?: meta.raio) * lado).toFloat()
                if (comprimento > folgaDe + folgaPara) {
                    val direcao = (para - de) / comprimento
                    val feito = indice < ativados
                    drawLine(
                        color = if (feito) cores.secondary else cores.outline,
                        start = de + direcao * folgaDe,
                        end = para - direcao * folgaPara,
                        strokeWidth = fino,
                        pathEffect = if (feito) null else pontilhado,
                    )
                }
            }

            val alvoAtual = desafio.alvoAtual(percurso)
            val fracao = desafio.fracaoDePermanencia(percurso)
            val metaEOAlvo = meta === alvoAtual

            if (pecas == null) {
                // As imagens ainda não chegaram (só pode acontecer nos primeiros instantes da
                // aplicação): círculos simples nos mesmos sítios, para o jogo nunca ficar às escuras.
                for (indice in nos.indices) {
                    val no = nos[indice]
                    val ativo = indice < ativados
                    drawCircle(
                        color = if (ativo) cores.secondary else if (no === alvoAtual) cores.primary else cores.outline,
                        radius = (no.raio * lado).toFloat(),
                        center = ponto(no.x, no.y),
                        style = if (ativo) Fill else tracoFino,
                    )
                }
                drawCircle(color = if (percurso.concluido && !recusado) cores.secondary else if (metaEOAlvo) cores.primary else cores.outline, radius = raioDaMeta, center = centroDaMeta, style = tracoFino)
                drawCircle(color = cores.surface, radius = raioDaEsfera * HALO_DA_ESFERA, center = centroDaEsfera)
                drawCircle(color = cores.onSurface, radius = raioDaEsfera, center = centroDaEsfera)
                return@Canvas
            }

            val cantosDasEtiquetas = cantos.para(lado)
            val agora = SystemClock.uptimeMillis()
            for (indice in nos.indices) {
                val no = nos[indice]
                val centro = ponto(no.x, no.y)
                val raio = (no.raio * lado).toFloat()
                val ativo = indice < ativados
                val eOAtual = no === alvoAtual
                // O sol é esticado até o círculo dele ter o raio que o servidor deu ao nó. Apagado
                // enquanto falta; ao ser ativado, acende-se diante do jogador (ver `acender`).
                val acesoHa = if (ativo) acendimentos.desde(indice, agora) else null
                acender(pecas.solApagado, pecas.solAceso, centro, raio / CIRCULO_DO_NO, raio, acesoHa, ACENDER_DO_SOL, pecas.anel, tintaDoAlvo)
                // A etiqueta com o número de ordem encosta-se ao círculo do nó, na diagonal; no alvo
                // atual passa para fora do canto do visor e acompanha-o enquanto ele fecha.
                val encosto = if (eOAtual) alvo(centro, no.raio, lado, fracao, pecas, tintaDoAlvo, tintaAtiva, recorte) else raio * DIAGONAL.toFloat()
                val numero = numeros.getOrNull(indice)
                val cantoDaEtiqueta = cantosDasEtiquetas.getOrNull(indice)
                if (numero != null && cantoDaEtiqueta != null) {
                    // O número assenta num pequeno disco da cor do fundo: lê-se sempre com o contraste
                    // da paleta, sem as linhas da carta por trás.
                    val raioDaBase = max(numero.size.width, numero.size.height) / 2f + folgaDaEtiqueta
                    val afastamento = encosto + raioDaBase
                    val centroDaEtiqueta = centro + Offset(cantoDaEtiqueta.dx * afastamento, cantoDaEtiqueta.dy * afastamento)
                    drawCircle(color = cores.surface, radius = raioDaBase, center = centroDaEtiqueta)
                    drawText(
                        textLayoutResult = numero,
                        color = if (ativo) cores.secondary else if (eOAtual) cores.primary else cores.onSurfaceVariant,
                        topLeft = centroDaEtiqueta - Offset(numero.size.width / 2f, numero.size.height / 2f),
                    )
                }
            }

            // A meta: o diafragma de uma objetiva, a cores como os sóis dos nós. Fica fechado, em
            // estanho, até o circuito estar concluído (mesmo quando já é o alvo: o visor e o anel
            // graduado mostram-no); só então se abre, em ouro, com a mesma festa dos sóis, um pouco
            // maior (decisão n.º 63). As cores já vêm na imagem: não leva tinta.
            val metaAcesaHa = if (percurso.concluido && !recusado) acendimentos.desde(nos.size, agora) else null
            acender(pecas.metaFechada, pecas.metaAberta, centroDaMeta, raioDaMeta / ANEL_DA_META, raioDaMeta, metaAcesaHa, ACENDER_DA_META, pecas.anel, tintaDoAlvo)
            if (metaEOAlvo) alvo(centroDaMeta, meta.raio, lado, fracao, pecas, tintaDoAlvo, tintaAtiva, recorte)

            // A esfera, por cima de tudo: um pequeno planeta, sobre um disco da cor do fundo que o
            // separa do que estiver por baixo. Para as regras só conta o centro dele.
            drawCircle(color = cores.surface, radius = raioDaEsfera * HALO_DA_ESFERA, center = centroDaEsfera)
            peca(pecas.esfera, centroDaEsfera, raioDaEsfera / DISCO_DA_ESFERA, tintaDaEsfera)
            // Só um quadro verdadeiro conta como «primeiro desenho»: antes dele o percurso está vazio,
            // e os nós que o primeiro quadro já traga acesos não são animados.
            if (quadro != null) acendimentos.desenhou()
        }
    }
}

/**
 * Os cantos das etiquetas de um circuito para o tamanho a que a arena está a ser desenhada. A
 * escolha depende do tamanho da etiqueta em relação à arena, que só se conhece no desenho; fica
 * guardada enquanto o lado não mudar, para não se repetir 60 vezes por segundo.
 */
private class CantosDasEtiquetas(private val desafio: DesafioCircuito, private val maiorBase: Float) {
    private var lado = Float.NaN
    private var cantos = emptyList<Canto>()

    fun para(lado: Float): List<Canto> {
        if (lado != this.lado) {
            cantos = cantosDasEtiquetas(desafio, meiaEtiqueta = if (lado > 0f) (maiorBase / lado).toDouble() else MEIA_ETIQUETA)
            this.lado = lado
        }
        return cantos
    }
}

/**
 * Desenha uma imagem quadrada centrada num ponto, com `meioLado` de metade do lado, pintada com uma
 * cor (ou com as cores dela, sem `tinta`).
 */
private fun DrawScope.peca(imagem: ImageBitmap, centro: Offset, meioLado: Float, tinta: ColorFilter?, alfa: Float = 1f) {
    val lado = (meioLado * 2).roundToInt().coerceAtLeast(1)
    drawImage(
        image = imagem,
        dstOffset = IntOffset((centro.x - meioLado).roundToInt(), (centro.y - meioLado).roundToInt()),
        dstSize = IntSize(lado, lado),
        alpha = alfa,
        colorFilter = tinta,
    )
}

/**
 * O momento em que cada nó de um circuito se acendeu, para animar o acender. É só memória do
 * desenho: não é estado do jogo nem obriga a redesenhar (a arena já se redesenha a cada quadro).
 */
private class Acendimentos(quantos: Int, private val semAnimacao: Boolean) {
    private val desde = LongArray(quantos) { -1L }
    private var primeiroDesenho = true

    /**
     * Há quanto tempo o nó `indice` está aceso, em milissegundos. Um nó que já estava aceso no
     * primeiro desenho (quem entra a meio de um circuito) não é animado, e sem animações no Android
     * nenhum é.
     */
    fun desde(indice: Int, agora: Long): Long {
        if (indice !in desde.indices) return Long.MAX_VALUE
        if (desde[indice] < 0) desde[indice] = if (primeiroDesenho || semAnimacao) 0L else agora
        return if (desde[indice] == 0L) Long.MAX_VALUE else agora - desde[indice]
    }

    /**
     * Se a peça `indice` ainda está a meio do acender (ou concluída mas ainda por desenhar): serve
     * para manter a arena a redesenhar-se quando já não chegam quadros. Falso para uma peça que
     * apareceu já acesa ou sem animações.
     */
    fun aAcender(indice: Int, agora: Long, duracaoMs: Long): Boolean {
        if (indice !in desde.indices) return false
        val inicio = desde[indice]
        return inicio < 0 || (inicio > 0 && agora - inicio < duracaoMs)
    }

    /** Dá o acender da peça `indice` por terminado: daqui em diante desenha-se acesa, sem animação. */
    fun acabar(indice: Int) {
        if (indice in desde.indices) desde[indice] = 0L
    }

    /** Chama-se no fim de cada desenho. */
    fun desenhou() {
        primeiroDesenho = false
    }
}

/** Como se acende uma peça: quanto dura, quanto roda (uma simetria da imagem, para acabar igual) e quanto incha. */
private class ComoAcende(val duracaoMs: Long, val volta: Float, val inchaco: Float, val aneis: Int)

/** Os sóis têm raios que se repetem de oito em oito: um oitavo de volta. */
private val ACENDER_DO_SOL = ComoAcende(duracaoMs = DURACAO_DO_ACENDER_MS, volta = 45f, inchaco = 0.3f, aneis = 1)

/** O diafragma tem seis lâminas: um sexto de volta, mais devagar e com dois anéis, porque é o fim do circuito. */
private val ACENDER_DA_META = ComoAcende(duracaoMs = 950L, volta = 60f, inchaco = 0.35f, aneis = 2)

/**
 * Uma peça que se acende (um nó ou a meta): `apagada` ou `acesa`, centrada em `centro`, com
 * `meioLado` de metade do lado. `acesaHa` é há quanto tempo se acendeu (`null` enquanto está
 * apagada). Nos primeiros instantes, a imagem acesa aparece por cima da apagada, cresce e volta ao
 * tamanho, roda uma simetria da imagem (acaba igual) e solta o anel graduado do alvo, na cor do
 * destaque, que se alarga e desaparece; a meta solta dois, um atrás do outro.
 */
private fun DrawScope.acender(
    apagada: ImageBitmap,
    acesa: ImageBitmap,
    centro: Offset,
    meioLado: Float,
    raio: Float,
    acesaHa: Long?,
    como: ComoAcende,
    anel: ImageBitmap,
    tintaDoAnel: ColorFilter,
) {
    if (acesaHa == null) {
        peca(apagada, centro, meioLado, tinta = null)
        return
    }
    val p = (acesaHa.toFloat() / como.duracaoMs).coerceIn(0f, 1f)
    if (p >= 1f) {
        peca(acesa, centro, meioLado, tinta = null)
        return
    }
    val suave = 1f - (1f - p) * (1f - p)
    peca(apagada, centro, meioLado, tinta = null, alfa = 1f - suave)
    rotate(degrees = como.volta * suave, pivot = centro) {
        scale(scale = 1f + como.inchaco * sin(p * PI.toFloat()), pivot = centro) {
            peca(acesa, centro, meioLado, tinta = null, alfa = suave)
        }
    }
    // Os anéis soltos: a mesma imagem do anel graduado que marca o alvo. O segundo parte a meio.
    for (n in 0 until como.aneis) {
        val q = ((p - n * 0.3f) / (1f - n * 0.3f)).coerceIn(0f, 1f)
        if (q <= 0f || q >= 1f) continue
        val solto = 1f - (1f - q) * (1f - q)
        peca(anel, centro, raio * (1f + 1.4f * solto) / CIRCULO_DO_ANEL, tintaDoAnel, alfa = 0.7f * (1f - q))
    }
}

/**
 * O que marca o alvo atual: os cantos de visor, que se fecham sobre ele à medida que a esfera lá
 * fica, e o anel graduado, que se vai revelando como um ponteiro a dar a volta. Uma volta inteira é
 * a permanência cumprida.
 *
 * `raio` é o do alvo, em fração do lado da arena (as medidas do visor e do anel estão em
 * `GeometriaDoCircuito`, e a margem da arena é calculada para caberem). Devolve metade do lado do
 * visor neste momento, em píxeis.
 */
private fun DrawScope.alvo(centro: Offset, raio: Double, lado: Float, fracao: Float, pecas: PecasDoCircuito, tintaDoVisor: ColorFilter, tintaDoAnel: ColorFilter, recorte: Path): Float {
    // O visor começa aberto e «foca»: fecha-se até ficar justo ao anel. Junto a uma parede abre só
    // até onde cabe no desenho, para não ficar cortado.
    val focado = (visorFocado(raio) * lado).toFloat()
    val espaco = minOf(centro.x, centro.y, size.width - centro.x, size.height - centro.y)
    val aberto = (visorAberto(raio) * lado).toFloat().coerceAtMost(max(focado, espaco))
    val meioVisor = aberto + (focado - aberto) * fracao
    peca(pecas.visor, centro, meioVisor / CANTOS_DO_VISOR, tintaDoVisor)

    if (fracao > 0f) {
        val meioAnel = (raioDoAnel(raio) * lado).toFloat() / CIRCULO_DO_ANEL
        if (fracao >= 1f) {
            // Permanência cumprida: o anel inteiro, sem recorte.
            peca(pecas.anel, centro, meioAnel, tintaDoAnel)
        } else {
            recorte.rewind()
            recorte.moveTo(centro.x, centro.y)
            recorte.arcTo(Rect(centro.x - meioAnel, centro.y - meioAnel, centro.x + meioAnel, centro.y + meioAnel), -90f, 360f * fracao, false)
            recorte.close()
            clipPath(recorte) { peca(pecas.anel, centro, meioAnel, tintaDoAnel) }
        }
    }
    return meioVisor
}
