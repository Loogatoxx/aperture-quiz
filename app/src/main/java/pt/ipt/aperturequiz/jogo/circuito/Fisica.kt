package pt.ipt.aperturequiz.jogo.circuito

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign

/*
 * O movimento da esfera do Circuito de Energia. São contas sem efeitos (dados de entrada, dados de
 * saída), por isso testam-se sem telemóvel.
 *
 * A arena é um quadrado de lado 1: a posição vai de 0.0 a 1.0 nos dois eixos, com a origem no canto
 * superior esquerdo, tal como o servidor a descreve. A velocidade mede-se em lados por segundo.
 */

/** A esfera: onde está e a que velocidade vai. Começa parada no centro, onde o servidor a põe. */
data class Esfera(
    val x: Double = 0.5,
    val y: Double = 0.5,
    val vx: Double = 0.0,
    val vy: Double = 0.0,
)

/** Os números que definem como a esfera se sente na mão. Afinados com o telemóvel. */
object Movimento {
    /**
     * Quanto acelera a esfera (em lados por segundo ao quadrado) por cada m/s² de inclinação.
     * Com 0.5, inclinar o telemóvel uns 20 graus leva a esfera a atravessar a arena em dois segundos.
     */
    const val SENSIBILIDADE: Double = 0.5

    /** Atrito: a fração da velocidade que se perde por segundo (a velocidade cai com exp(-ATRITO × t)). */
    const val ATRITO: Double = 3.5

    /** Inclinação abaixo da qual o telemóvel conta como direito (m/s²): cerca de 1,5 graus de tremor da mão. */
    const val ZONA_MORTA: Double = 0.25

    /** Inclinação a partir da qual já não se acelera mais (m/s²): cerca de 40 graus. */
    const val INCLINACAO_MAXIMA: Double = 6.3

    /** O maior intervalo que se simula de uma vez (segundos). Depois de uma pausa, a esfera não salta. */
    const val PASSO_MAXIMO_S: Double = 0.05
}

/**
 * Tira a zona morta a uma inclinação: o que estiver abaixo dela passa a zero, e o resto conta a
 * partir daí (sem degrau: logo acima da zona morta, a aceleração é quase nula).
 */
fun comZonaMorta(inclinacao: Double): Double {
    if (!inclinacao.isFinite()) return 0.0 // uma leitura estragada conta como telemóvel direito
    val modulo = abs(inclinacao)
    if (modulo <= Movimento.ZONA_MORTA) return 0.0
    return sign(inclinacao) * (modulo.coerceAtMost(Movimento.INCLINACAO_MAXIMA) - Movimento.ZONA_MORTA)
}

/**
 * A esfera um instante depois.
 *
 * @param inclinacaoX inclinação para a direita do ecrã, em m/s² (positiva faz a esfera andar para a direita).
 * @param inclinacaoY inclinação para o fundo do ecrã, em m/s² (positiva faz a esfera descer).
 * @param dtS tempo que passou, em segundos. As contas dependem dele, e não do número de leituras do
 * sensor, para a esfera andar à mesma velocidade num telemóvel rápido e num lento.
 */
fun Esfera.avancar(inclinacaoX: Double, inclinacaoY: Double, dtS: Double): Esfera {
    // Tempo nulo, negativo ou que não é um número: nada muda.
    if (!(dtS > 0.0)) return this
    val dt = dtS.coerceAtMost(Movimento.PASSO_MAXIMO_S)
    val (novoX, novoVx) = eixo(x, vx, comZonaMorta(inclinacaoX) * Movimento.SENSIBILIDADE, dt)
    val (novoY, novoVy) = eixo(y, vy, comZonaMorta(inclinacaoY) * Movimento.SENSIBILIDADE, dt)
    return Esfera(novoX, novoY, novoVx, novoVy)
}

/**
 * Um eixo do movimento: posição e velocidade depois de `dt` segundos com aceleração constante e
 * atrito proporcional à velocidade. É a solução exata dessa equação (e não uma soma de pequenos
 * passos), por isso o resultado é o mesmo quer o tempo chegue aos bocadinhos quer de uma vez.
 */
private fun eixo(posicao: Double, velocidade: Double, aceleracao: Double, dt: Double): Pair<Double, Double> {
    val limite = aceleracao / Movimento.ATRITO // a velocidade para que a esfera tende com esta inclinação
    val resto = exp(-Movimento.ATRITO * dt) // a parte da diferença para o limite que ainda sobra
    val novaVelocidade = limite + (velocidade - limite) * resto
    val novaPosicao = posicao + limite * dt + (velocidade - limite) * (1 - resto) / Movimento.ATRITO
    // As paredes da arena: a esfera encosta e para (sem ressalto, que só atrapalhava).
    return if (novaPosicao <= 0.0 || novaPosicao >= 1.0) novaPosicao.coerceIn(0.0, 1.0) to 0.0 else novaPosicao to novaVelocidade
}
