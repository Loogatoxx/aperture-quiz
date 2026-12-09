package pt.ipt.aperturequiz.ui.ecras

import pt.ipt.aperturequiz.modelo.Alvo
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/*
 * A geometria do que a arena desenha à volta dos nós: o anel de permanência, o visor do alvo atual e
 * a etiqueta com o número de ordem. Tudo em frações do lado da arena, como as medidas que o servidor
 * envia, e sem depender do ecrã: assim confere-se com testes.
 *
 * Nada disto mexe nas regras: o círculo que conta para o jogo é o do servidor, desenhado à escala.
 */

/** Distância entre o círculo do alvo e o círculo principal do anel de permanência. */
internal const val FOLGA_DO_ANEL = 0.018

/** Até onde chegam as marcas compridas do anel, em relação ao círculo principal dele (medido na imagem). */
internal const val MARCAS_DO_ANEL = 1.32

/** Quanto o visor abre a mais antes de «focar» o alvo. */
internal const val ABERTURA_DO_VISOR = 0.035

/** Metade do lado da etiqueta com o número quando não se sabe o tamanho dela no ecrã (letra normal, arena de um telemóvel). */
internal const val MEIA_ETIQUETA = 0.04

/** A margem que a arena deixa sempre à sua volta, em fração do lado dela: a esfera e os adornos dos alvos saem um pouco das paredes. */
internal const val MARGEM_MINIMA = 0.07

/** Mais do que isto a arena não encolhe, por estranho que seja o circuito. */
internal const val MARGEM_MAXIMA = 0.25

/** A menos desta distância de outra peça, uma etiqueta já parece ser dela. */
private const val VIZINHANCA_DA_ETIQUETA = 0.08

/** De um círculo para o quadrado inscrito nele: a etiqueta encosta-se ao nó na diagonal. */
internal val DIAGONAL = sqrt(0.5)

/** O raio do círculo principal do anel de permanência de um alvo com este raio. */
internal fun raioDoAnel(raio: Double): Double = raio + FOLGA_DO_ANEL

/** Metade do lado do visor quando está «focado»: por fora do anel, com as marcas compridas a passar entre os cantos. */
internal fun visorFocado(raio: Double): Double = raioDoAnel(raio) * 1.12

/** Metade do lado do visor enquanto a esfera ainda não está no alvo. */
internal fun visorAberto(raio: Double): Double = visorFocado(raio) + ABERTURA_DO_VISOR

/** Até onde chegam os adornos fixos de um alvo: as marcas compridas do anel (o visor focado fica aquém). */
internal fun alcanceDoAlvo(raio: Double): Double = raioDoAnel(raio) * MARCAS_DO_ANEL

/**
 * A margem de que este circuito precisa à volta da arena, em fração do lado dela, para o anel e o
 * visor de nenhum alvo ficarem cortados. Com alvos pequenos ou longe das paredes é a mínima; um
 * alvo grande encostado a uma parede faz a arena encolher um pouco, em vez de o cortar.
 */
internal fun margemDaArena(desafio: DesafioCircuito): Double =
    (desafio.nos + desafio.meta)
        .maxOf { alcanceDoAlvo(it.raio) - minOf(it.x, 1 - it.x, it.y, 1 - it.y) }
        .let { if (it.isFinite()) it.coerceIn(MARGEM_MINIMA, MARGEM_MAXIMA) else MARGEM_MAXIMA }

/** Um dos quatro cantos à volta de um nó: é para lá que vai a etiqueta com o número. */
internal data class Canto(val dx: Int, val dy: Int)

private val CANTOS = listOf(Canto(1, 1), Canto(1, -1), Canto(-1, 1), Canto(-1, -1))

/**
 * O canto de cada nó onde a etiqueta com o número de ordem incomoda menos: dentro da arena, sem
 * tapar outro nó, a meta ou outra etiqueta, longe das outras peças (para se perceber de quem é o
 * número) e, se der, fora do caminho pontilhado. Em caso de empate ganha o canto virado para o
 * centro da arena.
 *
 * A etiqueta fica encostada ao círculo do nó; quando o nó é o alvo atual, passa para o lado de fora
 * do canto do visor. O canto escolhido tem de servir nas duas posições. `meiaEtiqueta` é metade do
 * lado da etiqueta, em fração do lado da arena.
 */
internal fun cantosDasEtiquetas(desafio: DesafioCircuito, meiaEtiqueta: Double = MEIA_ETIQUETA): List<Canto> {
    // Pela ordem do percurso: cada peça liga-se à seguinte pelo caminho pontilhado.
    val pecas = desafio.nos + desafio.meta
    val escolhidos = ArrayList<Canto>(desafio.nos.size)
    // Um nó de cada vez, pela ordem: cada etiqueta conta com as que já têm lugar.
    for (indice in desafio.nos.indices) escolhidos += CANTOS.minBy { custoDaEtiqueta(indice, it, pecas, escolhidos, meiaEtiqueta) }
    return escolhidos
}

/**
 * As duas distâncias (em cada eixo) a que a etiqueta de um nó pode ficar do centro dele: encostada
 * ao círculo e, quando o nó é o alvo atual, encostada ao visor aberto.
 */
internal fun afastamentosDaEtiqueta(raio: Double, meiaEtiqueta: Double = MEIA_ETIQUETA): DoubleArray =
    doubleArrayOf(raio * DIAGONAL + meiaEtiqueta, visorAberto(raio) + meiaEtiqueta)

private fun custoDaEtiqueta(indice: Int, canto: Canto, pecas: List<Alvo>, jaEscolhidos: List<Canto>, meiaEtiqueta: Double): Double {
    val no = pecas[indice]
    var custo = 0.0
    for ((posicao, afastamento) in afastamentosDaEtiqueta(no.raio, meiaEtiqueta).withIndex()) {
        val x = no.x + canto.dx * afastamento
        val y = no.y + canto.dy * afastamento
        // Fora da arena é o pior: a etiqueta podia ficar cortada.
        custo += 1_000 * (foraDaArena(x, meiaEtiqueta) + foraDaArena(y, meiaEtiqueta))
        for ((outro, peca) in pecas.withIndex()) {
            if (outro == indice) continue
            // Em cima de outra peça.
            val sobreposicao = peca.raio + meiaEtiqueta - hypot(x - peca.x, y - peca.y)
            if (sobreposicao > 0) custo += 100 + 1_000 * sobreposicao
            // Ou tão perto dela que deixava de se perceber a qual das duas pertence o número.
            if (sobreposicao > -VIZINHANCA_DA_ETIQUETA) custo += 20 * (sobreposicao + VIZINHANCA_DA_ETIQUETA)
        }
        // Em cima de uma etiqueta que já tem lugar. Só um nó de cada vez é o alvo atual: duas
        // etiquetas nunca estão as duas ao mesmo tempo na posição do visor.
        for ((outro, cantoDoOutro) in jaEscolhidos.withIndex()) {
            for ((posicaoDoOutro, afastamentoDoOutro) in afastamentosDaEtiqueta(pecas[outro].raio, meiaEtiqueta).withIndex()) {
                if (posicao == 1 && posicaoDoOutro == 1) continue
                val distancia = hypot(x - (pecas[outro].x + cantoDoOutro.dx * afastamentoDoOutro), y - (pecas[outro].y + cantoDoOutro.dy * afastamentoDoOutro))
                if (distancia < 2 * meiaEtiqueta) custo += 100 + 1_000 * (2 * meiaEtiqueta - distancia)
            }
        }
        // Em cima do caminho pontilhado.
        for (troco in 0 until pecas.lastIndex) {
            val distancia = distanciaAoTroco(x, y, pecas[troco], pecas[troco + 1])
            if (distancia < meiaEtiqueta) custo += 10 * (1 - distancia / meiaEtiqueta)
        }
    }
    // Desempate: de preferência para o lado do centro da arena, onde costuma haver mais espaço.
    return custo - 0.1 * (canto.dx * (0.5 - no.x) + canto.dy * (0.5 - no.y))
}

/** Quanto um ponto da etiqueta sai da arena neste eixo (zero se cabe inteira). */
private fun foraDaArena(v: Double, meiaEtiqueta: Double): Double = max(0.0, meiaEtiqueta - v) + max(0.0, v - (1 - meiaEtiqueta))

/** A distância de um ponto ao troço que liga os centros de duas peças. */
private fun distanciaAoTroco(x: Double, y: Double, de: Alvo, para: Alvo): Double {
    val dx = para.x - de.x
    val dy = para.y - de.y
    val comprimento2 = dx * dx + dy * dy
    val t = if (comprimento2 == 0.0) 0.0 else (((x - de.x) * dx + (y - de.y) * dy) / comprimento2).coerceIn(0.0, 1.0)
    return hypot(x - (de.x + t * dx), y - (de.y + t * dy))
}
