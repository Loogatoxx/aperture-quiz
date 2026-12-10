package pt.ipt.aperturequiz.modelo

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/**
 * Os dados do jogo tal como a aplicação os usa, já sem as particularidades do JSON do servidor.
 * A conversão a partir das mensagens reais está no pacote `rede`.
 */

/** Um nível publicado, para a lista do ecrã inicial. */
data class Nivel(
    val id: String,
    val nome: String,
    val descricao: String?,
    val rondas: Int?,
)

/** Fase de uma sala, segundo o servidor (`lobby`, `active`, `finished`). */
enum class FaseSala { LOBBY, A_JOGAR, TERMINADA, DESCONHECIDA }

/** Um jogador e os pontos que o servidor lhe atribui. A aplicação nunca calcula pontos. */
data class Pontuacao(
    val nome: String,
    val pontos: Double,
)

/** Fotografia de uma sala (mensagem `state` e `GET /api/sessions/{code}`). */
data class InfoSala(
    val codigo: String?,
    val fase: FaseSala,
    val jogadores: List<Pontuacao>,
    /** Índice da ronda em curso (base 0); igual ao número de rondas quando o jogo terminou. */
    val rondaAtual: Int?,
    val lotacao: Int?,
)

/** Uma opção de resposta. O `id` é o que se envia ao servidor; o texto é só para mostrar. */
data class Opcao(
    val id: String,
    val texto: String,
)

/** Um nó de energia ou a meta do circuito. Coordenadas e raio normalizados entre 0 e 1. */
data class Alvo(
    val id: String,
    val x: Double,
    val y: Double,
    val raio: Double,
    /** Tempo que a esfera tem de ficar dentro do alvo, sem interrupções, para ele contar. */
    val permanenciaMs: Long,
)

/** O desafio de uma ronda. */
sealed interface Desafio {
    val id: String?

    /** Texto principal (campo `prompt`). Mostra-se sempre como texto simples. */
    val enunciado: String

    /** Texto complementar (campo `description`); `null` quando não existe ou vem vazio. */
    val descricao: String?
}

/** Ronda com opções, respondida com uma única mensagem `answer`. */
data class DesafioEscolha(
    override val id: String?,
    override val enunciado: String,
    override val descricao: String?,
    val opcoes: List<Opcao>,
) : Desafio

/** Circuito de Energia: ativar os nós pela ordem da lista e parar na meta. */
data class DesafioCircuito(
    override val id: String?,
    override val enunciado: String,
    override val descricao: String?,
    val nos: List<Alvo>,
    val meta: Alvo,
) : Desafio

/** Tipo de ronda que esta versão não sabe jogar: mostra «Tipo não suportado nesta versão». */
data class DesafioNaoSuportado(
    override val id: String?,
    override val enunciado: String,
    override val descricao: String?,
    val tipo: String,
) : Desafio

/** A resposta certa de uma ronda, revelada em `round_end`. Vazia nos circuitos. */
data class OpcaoCerta(
    val ids: List<String>,
    val textos: List<String>,
) {
    fun inclui(idDaOpcao: String): Boolean = idDaOpcao in ids
}

/**
 * Ordena uma lista de pontuações para ser mostrada: mais pontos primeiro; nos empates mantém a
 * ordem em que o servidor as enviou. (O `game_over` real não vem ordenado.)
 */
fun List<Pontuacao>.porPontos(): List<Pontuacao> = sortedByDescending { it.pontos }

/**
 * Lugar de cada jogador numa lista já ordenada, com empates: quem tem os mesmos pontos fica no
 * mesmo lugar e o seguinte salta (1, 1, 3).
 */
fun List<Pontuacao>.lugares(): List<Int> {
    val resultado = ArrayList<Int>(size)
    for (indice in indices) {
        resultado += if (indice > 0 && this[indice].pontos == this[indice - 1].pontos) resultado[indice - 1] else indice + 1
    }
    return resultado
}

/**
 * O lugar do jogador com este nome numa lista já ordenada, quando se sabe ao certo qual é: o nome
 * tem de aparecer uma única vez. O servidor só envia nomes; com dois jogadores com o mesmo nome não
 * há como saber qual deles é este, e sem o nome na lista (quem perdeu a ligação sai dela) não há lugar.
 */
fun List<Pontuacao>.lugarDe(nome: String): Int? {
    val unico = map { it.nome }.inequivoco(nome) ?: return null
    return lugares()[indexOfFirst { it.nome == unico }]
}

/**
 * O nome, se aparecer na lista uma única vez; senão, `null`. É o que decide se a aplicação pode
 * dizer «este és tu»: com dois jogadores com o mesmo nome não se sabe qual deles é este, e mais
 * vale não assinalar nenhum do que assinalar os dois (um deles seria outra pessoa).
 */
fun List<String>.inequivoco(nome: String?): String? = nome?.takeIf { procurado -> count { it == procurado } == 1 }

/**
 * Pontos como texto: sem casas decimais quando o valor é inteiro, uma casa (com vírgula) caso
 * contrário. As contas fazem-se em décimos e com números inteiros de tamanho livre, porque um
 * `Double` grande escrito diretamente sairia em notação científica («1.0E7»).
 */
fun Double.comoPontos(): String {
    if (isNaN() || isInfinite()) return "—" // não é um número de pontos; a leitura do JSON nunca deixa passar um destes
    val decimos = BigDecimal.valueOf(this).setScale(1, RoundingMode.HALF_UP).unscaledValue()
    val (inteiros, decima) = decimos.abs().divideAndRemainder(BigInteger.TEN)
    val sinal = if (decimos.signum() < 0) "-" else ""
    return if (decima.signum() == 0) "$sinal$inteiros" else "$sinal$inteiros,$decima"
}
