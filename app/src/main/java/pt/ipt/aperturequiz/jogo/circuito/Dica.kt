package pt.ipt.aperturequiz.jogo.circuito

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.runningFold
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.time.TimeSource

/*
 * A dica do circuito: o que dizer a quem joga sem ver a arena, com um leitor de ecrã. A arena é um
 * desenho, e um desenho não se ouve; a dica diz por palavras para que lado está o alvo. Não mexe na
 * esfera: o único comando continua a ser a inclinação do telemóvel. Contas sem efeitos, como o resto
 * deste pacote.
 */

/**
 * Para que lado inclinar o telemóvel, visto por quem o segura deitado como um tabuleiro: «frente» é
 * a borda de cima do ecrã (a mais afastada do jogador) e «trás» a de baixo. Estão de 45 em 45 graus,
 * no sentido contrário ao dos ponteiros do relógio, a começar na direita: a ordem conta.
 */
enum class Rumo { DIREITA, FRENTE_DIREITA, FRENTE, FRENTE_ESQUERDA, ESQUERDA, TRAS_ESQUERDA, TRAS, TRAS_DIREITA }

/** O que há a dizer sobre o alvo atual. */
sealed interface Dica {
    /** O número de ordem do nó a que a dica se refere (a contar de 1), ou `null` se o alvo for a meta. */
    val no: Int?

    /** A esfera está fora do alvo: é preciso inclinar o telemóvel para este lado. */
    data class Inclinar(override val no: Int?, val rumo: Rumo) : Dica

    /** A esfera está dentro do alvo: é mantê-la lá até a permanência se cumprir. */
    data class Ficar(override val no: Int?) : Dica
}

private const val GRAUS_POR_RUMO = 45.0

/**
 * Quanto a direção do alvo tem de passar da fronteira entre dois rumos para a dica mudar. Sem esta
 * folga, uma esfera a oscilar mesmo em cima da fronteira fazia o leitor de ecrã repetir-se sem parar.
 */
const val FOLGA_DO_RUMO_GRAUS = 10.0

/**
 * A dica para a esfera onde está, ou `null` quando não há nada a dizer (circuito concluído, ou uma
 * posição que não é um número). `anterior` é a dica dada antes: enquanto continuar a servir (o mesmo
 * alvo, e a direção ainda perto do rumo que foi dito), devolve-se essa mesma.
 */
fun DesafioCircuito.dica(esfera: Esfera, percurso: Percurso, anterior: Dica? = null): Dica? {
    if (!esfera.x.isFinite() || !esfera.y.isFinite()) return null
    val alvo = alvoAtual(percurso) ?: return null
    val no = if (percurso.ativos.size < nos.size) percurso.ativos.size + 1 else null
    if (alvo.contem(esfera)) return if (anterior is Dica.Ficar && anterior.no == no) anterior else Dica.Ficar(no)

    // No ecrã o y cresce para baixo e «frente» é para cima: daí a diferença em y estar ao contrário.
    val graus = Math.toDegrees(atan2(esfera.y - alvo.y, alvo.x - esfera.x))
    if (anterior is Dica.Inclinar && anterior.no == no) {
        // A diferença entre a direção de agora e o rumo dito antes, entre 0 e 180 graus.
        val desvio = abs((graus - anterior.rumo.ordinal * GRAUS_POR_RUMO + 540.0) % 360.0 - 180.0)
        if (desvio <= GRAUS_POR_RUMO / 2 + FOLGA_DO_RUMO_GRAUS) return anterior
    }
    val rumo = Rumo.entries[Math.floorMod((graus / GRAUS_POR_RUMO).roundToInt(), Rumo.entries.size)]
    return Dica.Inclinar(no, rumo)
}

/**
 * Quanto tempo uma dica tem de se manter para ser dita. Uma esfera a tremer mesmo na borda do alvo,
 * ou a passar de raspão por ele, não põe o leitor de ecrã a alternar entre duas frases.
 */
const val ESTABILIDADE_DA_DICA_MS = 300L

/**
 * Tempo mínimo entre duas dicas que só mudam de rumo. O leitor de ecrã demora a dizer cada uma:
 * mais depressa do que isto, as dicas atropelavam-se.
 */
const val INTERVALO_ENTRE_RUMOS_MS = 1_500L

/**
 * As dicas de um circuito, a partir dos quadros da simulação e ao ritmo a que um leitor de ecrã as
 * consegue dizer. Só contam os quadros desta ronda e deste desafio.
 *
 * Cada dica emitida é para ser dita. Uma dica nova só é dita depois de se manter algum tempo e, se
 * só mudar o rumo, depois de passar o intervalo desde a última que foi dita. Se entretanto chegar
 * outra, é essa que fica à espera; se a esfera voltar ao que já foi dito, não se repete nada. O
 * intervalo conta-se sempre a partir da última dica dita, e não da última que chegou: assim, uma
 * dica não fica à espera de vez para sempre.
 */
fun Flow<QuadroDoCircuito?>.dicas(desafio: DesafioCircuito, indiceDaRonda: Int, relogio: TimeSource = TimeSource.Monotonic): Flow<Dica?> {
    val calculadas = runningFold(null as Dica?) { anterior, quadro ->
        quadro?.takeIf { it.indiceDaRonda == indiceDaRonda && it.desafio == desafio }?.let { desafio.dica(it.esfera, it.percurso, anterior) }
    }.distinctUntilChanged()
    return channelFlow {
        var dita: Dica? = null
        var ditaEm = relogio.markNow()
        // `collectLatest`: quando chega uma dica nova, a que estava à espera é abandonada.
        calculadas.collectLatest { nova ->
            val anterior = dita
            if (nova == anterior) return@collectLatest
            val soMudouORumo = nova is Dica.Inclinar && anterior is Dica.Inclinar && nova.no == anterior.no
            val faltaParaAVez = if (soMudouORumo) INTERVALO_ENTRE_RUMOS_MS - ditaEm.elapsedNow().inWholeMilliseconds else 0L
            delay(maxOf(ESTABILIDADE_DA_DICA_MS, faltaParaAVez))
            dita = nova
            ditaEm = relogio.markNow()
            send(nova)
        }
    }
}
