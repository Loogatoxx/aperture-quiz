package pt.ipt.aperturequiz.rede

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import pt.ipt.aperturequiz.modelo.Desafio
import pt.ipt.aperturequiz.modelo.InfoSala
import pt.ipt.aperturequiz.modelo.OpcaoCerta
import pt.ipt.aperturequiz.modelo.Pontuacao

/** Uma mensagem recebida do servidor pelo WebSocket, já convertida para os modelos da aplicação. */
sealed interface MensagemServidor {
    /** `lobby`: lista de jogadores, difundida sempre que alguém entra (mesmo a meio do jogo). */
    data class Lobby(val jogadores: List<Pontuacao>) : MensagemServidor

    /** `state`: fotografia da sala, enviada só a quem acabou de entrar. */
    data class Estado(val sala: InfoSala) : MensagemServidor

    /** `round_start`: começa uma ronda. `tempoS` é `null` se o servidor não indicar a duração. */
    data class InicioRonda(val indice: Int, val total: Int?, val tempoS: Double?, val desafio: Desafio) : MensagemServidor

    /** `answer_ack`: o servidor recebeu a resposta (ou o resultado do circuito). Não diz se está certa. */
    data class RespostaAceite(val aceite: Boolean, val indice: Int?) : MensagemServidor

    /** `answer_count`: quantos jogadores já responderam nesta ronda. */
    data class ContagemRespostas(val respondidas: Int, val total: Int) : MensagemServidor

    /** `circuit_score`: pontos ganhos pelo jogador no circuito desta ronda. */
    data class PontosCircuito(val indice: Int?, val pontos: Double) : MensagemServidor

    /** `round_end`: acabou a ronda; traz a resposta certa e a classificação. */
    data class FimRonda(val indice: Int, val certa: OpcaoCerta, val pontuacoes: List<Pontuacao>) : MensagemServidor

    /** `game_over`: acabou o jogo; a lista não vem ordenada. */
    data class FimJogo(val pontuacoes: List<Pontuacao>) : MensagemServidor

    /** `player_left`: um jogador saiu ou perdeu a ligação. */
    data class JogadorSaiu(val nome: String?, val ligados: Int?) : MensagemServidor

    /** `error`: o servidor recusou algo que este cliente enviou. O texto vem em inglês. */
    data class Erro(val texto: String) : MensagemServidor

    /** `pong`: resposta a um `ping`. */
    data object Pong : MensagemServidor

    /** `circuit_state`: posições de todos os jogadores, para o ecrã central. A aplicação descarta-a. */
    data object EstadoCircuito : MensagemServidor

    /** Um tipo de mensagem que esta versão não conhece. É ignorada, como manda o enunciado. */
    data class Desconhecida(val tipo: String) : MensagemServidor

    /** Uma mensagem que não se conseguiu ler. É descartada sem fechar a ligação. */
    data class Ilegivel(val tipo: String?, val motivo: String) : MensagemServidor
}

/**
 * Converte o texto de uma mensagem do WebSocket. Nunca lança exceções: o que não se percebe é
 * devolvido como [MensagemServidor.Desconhecida] ou [MensagemServidor.Ilegivel].
 */
fun lerMensagem(texto: String): MensagemServidor {
    val raiz = try {
        JsonQuiz.parseToJsonElement(texto)
    } catch (erro: SerializationException) {
        return MensagemServidor.Ilegivel(null, "não é JSON")
    }
    val objeto = raiz as? JsonObject ?: return MensagemServidor.Ilegivel(null, "não é um objeto")
    val tipo = (objeto["t"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        ?: return MensagemServidor.Ilegivel(null, "falta o campo t")
    // O campo «d» pode faltar (o `pong` real vem sem ele) ou vir a null: conta como objeto vazio.
    val dados = when (val d = objeto["d"]) {
        null, JsonNull -> JsonObject(emptyMap())
        is JsonObject -> d
        else -> return MensagemServidor.Ilegivel(tipo, "o campo d não é um objeto")
    }
    return try {
        when (tipo) {
            "lobby" -> MensagemServidor.Lobby(JsonQuiz.decodeFromJsonElement(LobbyDto.serializer(), dados).players.paraPontuacoes())
            "state" -> MensagemServidor.Estado(JsonQuiz.decodeFromJsonElement(SalaDto.serializer(), dados).paraInfoSala())
            "round_start" -> JsonQuiz.decodeFromJsonElement(InicioRondaDto.serializer(), dados).let { ronda ->
                MensagemServidor.InicioRonda(
                    indice = ronda.roundIdx,
                    total = ronda.totalRounds.comoInteiro()?.takeIf { it > 0 },
                    // A duração vem em dois sítios; manda a da ronda e, se essa não servir, a do desafio.
                    tempoS = ronda.timeS.comoDuracao() ?: ronda.challenge.timeS.comoDuracao(),
                    desafio = ronda.challenge.paraDesafio(),
                )
            }
            "answer_ack" -> JsonQuiz.decodeFromJsonElement(RespostaAceiteDto.serializer(), dados).let {
                MensagemServidor.RespostaAceite(aceite = it.accepted.comoBooleano() ?: true, indice = it.round.comoInteiro())
            }
            "answer_count" -> JsonQuiz.decodeFromJsonElement(ContagemDto.serializer(), dados).let {
                MensagemServidor.ContagemRespostas(respondidas = it.answered.comoInteiro() ?: 0, total = it.total.comoInteiro() ?: 0)
            }
            "circuit_score" -> JsonQuiz.decodeFromJsonElement(PontosCircuitoDto.serializer(), dados).let {
                MensagemServidor.PontosCircuito(indice = it.roundIdx.comoInteiro(), pontos = it.points.comoNumero() ?: 0.0)
            }
            "round_end" -> JsonQuiz.decodeFromJsonElement(FimRondaDto.serializer(), dados).let {
                MensagemServidor.FimRonda(
                    indice = it.roundIdx,
                    certa = (it.correctOption as? JsonObject)
                        ?.let { opcao -> JsonQuiz.decodeFromJsonElement(OpcaoCertaDto.serializer(), opcao).paraOpcaoCerta() }
                        ?: OpcaoCerta(emptyList(), emptyList()),
                    pontuacoes = it.scores.paraPontuacoes(),
                )
            }
            "game_over" -> MensagemServidor.FimJogo(JsonQuiz.decodeFromJsonElement(FimJogoDto.serializer(), dados).scores.paraPontuacoes())
            "player_left" -> JsonQuiz.decodeFromJsonElement(JogadorSaiuDto.serializer(), dados).let {
                MensagemServidor.JogadorSaiu(nome = it.name.comoTexto(), ligados = it.playerCount.comoInteiro())
            }
            "error" -> JsonQuiz.decodeFromJsonElement(ErroDto.serializer(), dados).let {
                MensagemServidor.Erro(it.msg.comoTexto() ?: it.message.comoTexto() ?: "")
            }
            "pong" -> MensagemServidor.Pong
            "circuit_state" -> MensagemServidor.EstadoCircuito
            else -> MensagemServidor.Desconhecida(tipo)
        }
    } catch (erro: IllegalArgumentException) {
        // Inclui `SerializationException`, que é um caso particular desta.
        MensagemServidor.Ilegivel(tipo, erro.message ?: "dados inesperados")
    }
}

/** Uma ronda com mais de um dia só pode ser engano: fica sem prazo, e acaba quando o servidor disser. */
const val DURACAO_MAXIMA_DA_RONDA_S: Double = 86_400.0

/** A duração de uma ronda em segundos, ou `null` se não for um número positivo e plausível. */
private fun JsonElement?.comoDuracao(): Double? = comoNumero()?.takeIf { it > 0 && it <= DURACAO_MAXIMA_DA_RONDA_S }

/**
 * As mensagens que a aplicação envia, já em texto JSON. São montadas campo a campo, para levarem
 * exatamente os campos do enunciado, nem mais nem menos.
 */
object MensagensCliente {
    private fun envelope(tipo: String, dados: JsonObject): String =
        buildJsonObject {
            put("t", tipo)
            put("d", dados)
        }.toString()

    /** Coordenada com quatro casas decimais: chega e sobra para o servidor, e a mensagem fica curta. */
    private fun coordenada(valor: Double): Double = Math.round(valor.coerceIn(0.0, 1.0) * 10_000.0) / 10_000.0

    /** `join`: entrar na sala com um nome. Envia-se logo depois de abrir a ligação. */
    fun join(nome: String): String = envelope("join", buildJsonObject { put("name", nome) })

    /** `answer`: a opção escolhida, identificada pelo `id` (nunca pelo índice nem pelo texto). */
    fun answer(idDaOpcao: String): String = envelope("answer", buildJsonObject { put("answer", idDaOpcao) })

    /** `progress`: posição da esfera e nós já ativados, pela ordem de ativação. */
    fun progress(indiceDaRonda: Int, x: Double, y: Double, ativos: List<String>, concluido: Boolean): String =
        envelope(
            "progress",
            buildJsonObject {
                put("round_idx", indiceDaRonda)
                put("x", coordenada(x))
                put("y", coordenada(y))
                putJsonArray("active") { ativos.forEach { add(JsonPrimitive(it)) } }
                put("done", concluido)
            },
        )

    /** `circuit_result`: enviado uma única vez, ao concluir a meta. `ativados` é um número, não uma lista. */
    fun circuitResult(indiceDaRonda: Int, ativados: Int, decorridoMs: Long, x: Double, y: Double, agoraMs: Long): String =
        envelope(
            "circuit_result",
            buildJsonObject {
                put("round_idx", indiceDaRonda)
                put("activated", ativados)
                put("completed", true)
                put("elapsed_ms", decorridoMs.coerceAtLeast(0))
                put("x", coordenada(x))
                put("y", coordenada(y))
                put("ts", agoraMs)
            },
        )

    /** `ping`: pedido opcional de sinal de vida. */
    fun ping(): String = buildJsonObject {
        put("t", "ping")
        putJsonObject("d") {}
    }.toString()
}
