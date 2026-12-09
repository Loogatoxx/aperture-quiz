package pt.ipt.aperturequiz.jogo.circuito

import pt.ipt.aperturequiz.modelo.Alvo
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import kotlin.math.hypot

/*
 * As regras do circuito: os nós ativam-se pela ordem em que o servidor os enviou, cada um ao fim de
 * um tempo seguido lá dentro, e no fim a meta exige o mesmo. Contas sem efeitos, como o movimento.
 */

/** Onde o jogador vai no circuito. */
data class Percurso(
    /** Os `id` dos nós já ativados, pela ordem em que o foram (é a lista `active` do `progress`). */
    val ativos: List<String> = emptyList(),
    /** Há quantos milissegundos seguidos a esfera está dentro do alvo atual. */
    val permanenciaMs: Double = 0.0,
    /** A esfera cumpriu a permanência na meta, com todos os nós ativos. */
    val concluido: Boolean = false,
)

/** O alvo em que a esfera tem de ficar agora: o próximo nó por ativar ou, ativados todos, a meta. */
fun DesafioCircuito.alvoAtual(percurso: Percurso): Alvo? = when {
    percurso.concluido -> null
    else -> nos.getOrNull(percurso.ativos.size) ?: meta
}

/** A esfera está dentro de um alvo quando o centro dela está dentro do círculo. */
fun Alvo.contem(esfera: Esfera): Boolean = hypot(esfera.x - x, esfera.y - y) <= raio

/** Quanto da permanência no alvo atual já está cumprido, de 0 a 1 (para desenhar o progresso). */
fun DesafioCircuito.fracaoDePermanencia(percurso: Percurso): Float {
    val alvo = alvoAtual(percurso) ?: return 1f
    return (percurso.permanenciaMs / alvo.permanenciaMs.coerceAtLeast(1)).coerceIn(0.0, 1.0).toFloat()
}

/**
 * O percurso depois de passarem `dtMs` milissegundos com a esfera onde está.
 *
 * A permanência é contínua: enquanto a esfera está dentro do alvo atual o tempo soma; mal sai,
 * volta a zero. Cumprido o tempo, um nó passa a ativo (e o alvo seguinte começa do zero); a meta
 * conclui o circuito. Só conta o alvo atual: passar por cima de um nó fora de ordem não faz nada.
 */
fun Percurso.avancar(desafio: DesafioCircuito, esfera: Esfera, dtMs: Double): Percurso {
    val alvo = desafio.alvoAtual(this) ?: return this
    if (!alvo.contem(esfera)) return if (permanenciaMs == 0.0) this else copy(permanenciaMs = 0.0)
    // Tempo negativo ou que não é um número não conta (nem desconta).
    val permanencia = permanenciaMs + if (dtMs > 0.0 && dtMs.isFinite()) dtMs else 0.0
    val naMeta = ativos.size >= desafio.nos.size
    return when {
        permanencia < alvo.permanenciaMs -> copy(permanenciaMs = permanencia)
        naMeta -> copy(permanenciaMs = alvo.permanenciaMs.toDouble(), concluido = true)
        else -> Percurso(ativos = ativos + alvo.id)
    }
}
