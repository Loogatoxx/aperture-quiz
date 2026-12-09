package pt.ipt.aperturequiz.rede

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import pt.ipt.aperturequiz.modelo.Alvo
import pt.ipt.aperturequiz.modelo.Desafio
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import pt.ipt.aperturequiz.modelo.DesafioEscolha
import pt.ipt.aperturequiz.modelo.DesafioNaoSuportado
import pt.ipt.aperturequiz.modelo.FaseSala
import pt.ipt.aperturequiz.modelo.InfoSala
import pt.ipt.aperturequiz.modelo.Nivel
import pt.ipt.aperturequiz.modelo.Opcao
import pt.ipt.aperturequiz.modelo.OpcaoCerta
import pt.ipt.aperturequiz.modelo.Pontuacao

/*
 * A forma exata do JSON do servidor (os «DTO», objetos que só servem para transportar dados) e a
 * conversão para os modelos da aplicação.
 *
 * Os nomes dos campos são os do servidor. Quase tudo é opcional: o enunciado e o servidor real não
 * coincidem em vários campos (docs/protocolo.md), e um campo novo ou em falta nunca pode impedir a
 * leitura do resto.
 */

// ------------------------------------------------------------------------------------------
// Tipos de ronda
// ------------------------------------------------------------------------------------------

/**
 * Tipos de ronda que a aplicação joga como escolha (uma pergunta e opções).
 *
 * O enunciado pede `multiple_choice`. O servidor real tem também rondas `true_false`, com a mesma
 * forma; enquanto a equipa não decidir o contrário, ficam de fora e são mostradas como «Tipo não
 * suportado nesta versão» (docs/protocolo.md, secção 5.3.3). Para as aceitar basta juntá-las aqui.
 */
val TIPOS_DE_ESCOLHA: Set<String> = setOf("multiple_choice")

const val TIPO_CIRCUITO: String = "energy_circuit"

/** Tempo de permanência usado quando o servidor não envia `hold_ms` (valor do enunciado). */
const val PERMANENCIA_POR_OMISSAO_MS: Long = 1000

/** Um tempo de permanência acima disto (dez minutos) só pode ser engano: usa-se o valor por omissão. */
const val PERMANENCIA_MAXIMA_MS: Long = 600_000

/** Raio usado quando um alvo não traz `radius` (o mesmo valor que o cliente web do docente usa). */
const val RAIO_POR_OMISSAO: Double = 0.04

// ------------------------------------------------------------------------------------------
// HTTP
// ------------------------------------------------------------------------------------------

/** Um nível de `GET /api/levels`. O enunciado diz `name` e `rounds_count`; o servidor, `title` e `rounds`. */
@Serializable
internal data class NivelDto(
    @Serializable(with = IdentificadorTolerante::class) val id: String,
    val title: JsonElement? = null,
    val name: JsonElement? = null,
    val description: JsonElement? = null,
    val rounds: JsonElement? = null,
    @SerialName("rounds_count") val roundsCount: JsonElement? = null,
    val status: JsonElement? = null,
) {
    /** `null` se o nível vier marcado com um estado que não é «publicado». */
    fun paraNivel(): Nivel? {
        val estado = status.comoTexto()
        if (estado != null && estado != "published") return null
        return Nivel(
            id = id,
            nome = title.comoTexto() ?: name.comoTexto() ?: id,
            descricao = description.comoTexto(),
            // O servidor envia o número de rondas; se um dia enviar a lista, conta-se o tamanho.
            rondas = (rounds as? JsonArray)?.size ?: rounds.comoInteiro() ?: roundsCount.comoInteiro(),
        )
    }
}

/** Uma sala: resposta de `POST /api/sessions`, de `GET /api/sessions/{code}` e dados de `state`. */
@Serializable
internal data class SalaDto(
    val code: JsonElement? = null,
    val status: JsonElement? = null,
    @SerialName("current_round") val currentRound: JsonElement? = null,
    @SerialName("max_players") val maxPlayers: JsonElement? = null,
    @Serializable(with = ListaTolerante::class) val players: List<JogadorDto> = emptyList(),
) {
    fun paraInfoSala(): InfoSala = InfoSala(
        codigo = code.comoTexto(),
        fase = faseDaSala(status.comoTexto()),
        jogadores = players.paraPontuacoes(),
        rondaAtual = currentRound.comoInteiro(),
        lotacao = maxPlayers.comoInteiro(),
    )
}

/** A fase de uma sala a partir do texto do campo `status`. */
internal fun faseDaSala(estado: String?): FaseSala = when (estado) {
    "lobby" -> FaseSala.LOBBY
    // «running» é o que a resposta de `start` diz; `state` e o GET dizem «active».
    "active", "running" -> FaseSala.A_JOGAR
    "finished" -> FaseSala.TERMINADA
    else -> FaseSala.DESCONHECIDA
}

/** Resposta de `GET /api/sessions/{code}/results`, na forma descrita pelo enunciado. */
@Serializable
internal data class ResultadosDto(
    val code: JsonElement? = null,
    val status: JsonElement? = null,
    @Serializable(with = ListaTolerante::class) val scores: List<JogadorDto> = emptyList(),
) {
    /** `null` se a resposta não trouxer nenhuma pontuação. */
    fun paraInfoSala(): InfoSala? {
        val pontuacoes = scores.paraPontuacoes()
        if (pontuacoes.isEmpty()) return null
        return InfoSala(
            codigo = code.comoTexto(),
            // Este endereço serve para os resultados finais: sem indicação em contrário, o jogo acabou.
            fase = status.comoTexto()?.let { faseDaSala(it) } ?: FaseSala.TERMINADA,
            jogadores = pontuacoes,
            rondaAtual = null,
            lotacao = null,
        )
    }
}

// ------------------------------------------------------------------------------------------
// WebSocket
// ------------------------------------------------------------------------------------------

/** Um jogador numa lista. O servidor acrescenta campos (`correct`, `connected`) que não são usados. */
@Serializable
internal data class JogadorDto(
    val name: JsonElement? = null,
    val score: JsonElement? = null,
)

internal fun List<JogadorDto>.paraPontuacoes(): List<Pontuacao> = mapNotNull { jogador ->
    val nome = jogador.name.comoTexto() ?: return@mapNotNull null
    Pontuacao(nome = nome, pontos = jogador.score.comoNumero() ?: 0.0)
}

@Serializable
internal data class LobbyDto(
    @Serializable(with = ListaTolerante::class) val players: List<JogadorDto> = emptyList(),
)

/** Uma opção de resposta. Sem `id` não se consegue responder com ela: fica fora da lista. */
@Serializable
internal data class OpcaoDto(
    @Serializable(with = IdentificadorTolerante::class) val id: String,
    val text: JsonElement? = null,
)

@Serializable
internal data class DesafioDto(
    val id: JsonElement? = null,
    val type: JsonElement? = null,
    val prompt: JsonElement? = null,
    val description: JsonElement? = null,
    @SerialName("time_s") val timeS: JsonElement? = null,
    @Serializable(with = ListaTolerante::class) val options: List<OpcaoDto> = emptyList(),
    val params: JsonElement? = null,
) {
    fun paraDesafio(): Desafio {
        val tipo = type.comoTexto().orEmpty()
        val identificador = id.comoTexto()
        val enunciado = prompt.comoTexto().orEmpty()
        val descricao = description.comoTexto()
        if (tipo in TIPOS_DE_ESCOLHA) {
            val opcoes = options.map { Opcao(id = it.id, texto = it.text.comoTexto() ?: it.id) }
            // Uma pergunta sem opções não se consegue responder: trata-se como não suportada.
            if (opcoes.isNotEmpty()) return DesafioEscolha(identificador, enunciado, descricao, opcoes)
        }
        if (tipo == TIPO_CIRCUITO) {
            lerCircuito(params)?.let { (nos, meta) -> return DesafioCircuito(identificador, enunciado, descricao, nos, meta) }
        }
        return DesafioNaoSuportado(identificador, enunciado, descricao, tipo)
    }
}

/**
 * Lê `params` de um circuito. Devolve `null` se faltar algo sem o qual não se pode jogar (a meta, ou
 * as coordenadas ou o `id` de um nó) ou se um raio for maior do que a própria arena: nesse caso a
 * ronda é mostrada como não suportada, em vez de se jogar um circuito diferente do que o servidor
 * espera.
 */
internal fun lerCircuito(params: JsonElement?): Pair<List<Alvo>, Alvo>? {
    val objeto = params as? JsonObject ?: return null
    val permanencia = objeto["hold_ms"].comoPermanencia() ?: PERMANENCIA_POR_OMISSAO_MS
    val pontos = objeto["energy_points"] as? JsonArray ?: return null
    val nos = pontos.map { ponto ->
        val no = ponto as? JsonObject ?: return null
        lerAlvo(no, no["id"].comoTexto() ?: return null, permanencia) ?: return null
    }
    val meta = lerAlvo(objeto["goal"] as? JsonObject ?: return null, "goal", permanencia) ?: return null
    return nos to meta
}

private fun lerAlvo(objeto: JsonObject, id: String, permanenciaGeral: Long): Alvo? {
    val x = objeto["x"].comoNumero() ?: return null
    val y = objeto["y"].comoNumero() ?: return null
    // Sem raio, ou com raio zero, usa-se o valor por omissão. Um raio maior do que o lado da arena
    // (1.0) não é um raio normalizado: não se adivinha o que o servidor queria dizer.
    val raio = objeto["radius"].comoNumero()?.takeIf { it > 0 } ?: RAIO_POR_OMISSAO
    if (raio > 1.0) return null
    return Alvo(
        id = id,
        x = x.coerceIn(0.0, 1.0),
        y = y.coerceIn(0.0, 1.0),
        raio = raio,
        // Um alvo pode trazer o seu próprio tempo de permanência (o cliente web do docente prevê-o).
        permanenciaMs = objeto["hold_ms"].comoPermanencia() ?: permanenciaGeral,
    )
}

/**
 * Um tempo de permanência em milissegundos inteiros, ou `null` se não servir: tem de dar pelo menos
 * 1 ms depois de arredondado (com 0 não haveria nada para contar) e não passar do máximo.
 */
private fun JsonElement?.comoPermanencia(): Long? =
    comoNumero()?.takeIf { it <= PERMANENCIA_MAXIMA_MS }?.let { Math.round(it) }?.takeIf { it >= 1 }

@Serializable
internal data class InicioRondaDto(
    @SerialName("round_idx") @Serializable(with = InteiroTolerante::class) val roundIdx: Int,
    @SerialName("total_rounds") val totalRounds: JsonElement? = null,
    @SerialName("time_s") val timeS: JsonElement? = null,
    val challenge: DesafioDto,
)

@Serializable
internal data class RespostaAceiteDto(
    val accepted: JsonElement? = null,
    val round: JsonElement? = null,
)

@Serializable
internal data class ContagemDto(
    val answered: JsonElement? = null,
    val total: JsonElement? = null,
)

@Serializable
internal data class PontosCircuitoDto(
    @SerialName("round_idx") val roundIdx: JsonElement? = null,
    val points: JsonElement? = null,
)

/** No fim de um circuito, o enunciado diz que `id` e `text` vêm a `null`; o servidor envia `""`. */
@Serializable
internal data class OpcaoCertaDto(
    val id: JsonElement? = null,
    val text: JsonElement? = null,
    val ids: JsonElement? = null,
    val texts: JsonElement? = null,
) {
    fun paraOpcaoCerta(): OpcaoCerta = OpcaoCerta(
        ids = (ids.comoListaDeTextos() + listOfNotNull(id.comoTexto())).distinct(),
        textos = (texts.comoListaDeTextos() + listOfNotNull(text.comoTexto())).distinct(),
    )
}

@Serializable
internal data class FimRondaDto(
    @SerialName("round_idx") @Serializable(with = InteiroTolerante::class) val roundIdx: Int,
    // Fica em bruto: se um dia vier com outra forma (um texto, uma lista), a ronda acaba na mesma.
    @SerialName("correct_option") val correctOption: JsonElement? = null,
    @Serializable(with = ListaTolerante::class) val scores: List<JogadorDto> = emptyList(),
)

@Serializable
internal data class FimJogoDto(
    @Serializable(with = ListaTolerante::class) val scores: List<JogadorDto> = emptyList(),
)

@Serializable
internal data class JogadorSaiuDto(
    val name: JsonElement? = null,
    @SerialName("player_count") val playerCount: JsonElement? = null,
)

/** O servidor envia `msg`; o cliente web do docente procura `message`. Aceitam-se os dois. */
@Serializable
internal data class ErroDto(
    val msg: JsonElement? = null,
    val message: JsonElement? = null,
)

// ------------------------------------------------------------------------------------------
// Leitura tolerante de valores soltos
// ------------------------------------------------------------------------------------------

/** O valor como texto, ou `null` se faltar, for `null`, estiver vazio ou não for um valor simples. */
internal fun JsonElement?.comoTexto(): String? {
    val primitivo = this as? JsonPrimitive ?: return null
    if (primitivo is JsonNull) return null
    return primitivo.content.takeIf { it.isNotBlank() }
}

/** O valor como número (aceita `20`, `20.0` e `"20"`), ou `null` se não for um número finito. */
internal fun JsonElement?.comoNumero(): Double? = comoTexto()?.toDoubleOrNull()?.takeIf { it.isFinite() }

internal fun JsonElement?.comoInteiro(): Int? =
    comoNumero()?.takeIf { it >= Int.MIN_VALUE && it <= Int.MAX_VALUE }?.let { Math.round(it).toInt() }

/** `true`, `false`, ou `null` se o valor não for um booleano reconhecível. */
internal fun JsonElement?.comoBooleano(): Boolean? = when (comoTexto()?.lowercase()) {
    "true", "1" -> true
    "false", "0" -> false
    else -> null
}

internal fun JsonElement?.comoListaDeTextos(): List<String> =
    (this as? JsonArray)?.mapNotNull { it.comoTexto() } ?: emptyList()
