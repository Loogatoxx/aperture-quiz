package pt.ipt.aperturequiz.jogo

import pt.ipt.aperturequiz.modelo.Desafio
import pt.ipt.aperturequiz.modelo.Opcao
import pt.ipt.aperturequiz.modelo.Pontuacao

/*
 * Os estados do jogo: em cada momento a aplicação está exatamente num deles, e é ele que decide o
 * ecrã que se vê. As regras para passar de um a outro estão em Redutor.kt.
 */

/** Quem é o jogador e em que sala está. */
data class Sessao(
    /** Código da sala (5 caracteres), em maiúsculas. */
    val codigo: String,
    /** Nome com que o jogador entrou. */
    val nome: String,
    /** A sala foi criada nesta aplicação. Só nesse caso aparece o botão «Começar Jogo». */
    val criador: Boolean,
)

/** A ligação caiu e a aplicação está a tentar voltar a entrar. */
data class Religacao(
    /** Número da tentativa em curso, a contar de 1. */
    val tentativa: Int,
    /** As tentativas esgotaram-se e está a ver-se, por HTTP, se o jogo entretanto acabou. */
    val aRecuperarClassificacao: Boolean = false,
)

/** O que é comum a todos os estados em que o jogador está dentro de uma sala. */
data class Sala(
    val sessao: Sessao,
    /** Nomes dos jogadores na sala, pela ordem em que o servidor os enviou. */
    val jogadores: List<String> = emptyList(),
    /** `null` enquanto a ligação está boa. */
    val religacao: Religacao? = null,
    /**
     * Os pontos deste jogador na última classificação que o servidor enviou. Só serve para perceber,
     * depois de uma quebra de ligação, se o servidor os pôs a zero.
     */
    val pontosConhecidos: Double? = null,
)

/** Passos da entrada numa sala, pela ordem em que acontecem. */
enum class PassoDeEntrada { A_CRIAR_SALA, A_VERIFICAR_SALA, A_LIGAR, A_ESPERA_DA_SALA }

/** Quantos jogadores já responderam na ronda em curso (mensagem `answer_count`). */
data class Respostas(val respondidas: Int, val total: Int)

/** O que se sabe sobre a entrega de uma resposta ao servidor. */
enum class Envio {
    /** Saiu do telemóvel; o servidor ainda não disse nada. */
    ENVIADA,

    /** O servidor confirmou que a recebeu (não diz se está certa). */
    ACEITE,

    /** O servidor disse que não a aceitou. */
    RECUSADA,
}

/** Os dados com que um circuito foi concluído, tal como seguem em `circuit_result`. */
data class Conclusao(
    /** Os `id` dos nós ativados, por ordem. */
    val ativos: List<String>,
    val x: Double,
    val y: Double,
    /** Tempo desde o início da ronda até à conclusão. */
    val decorridoMs: Long,
    /** Hora do relógio de parede no momento da conclusão (campo `ts`). */
    val tsMs: Long,
)

/** Em que ponto da ronda está este jogador. */
sealed interface FaseDaRonda {
    /** Ainda pode responder (ou jogar o circuito). */
    data object AJogar : FaseDaRonda

    /**
     * Já escolheu uma opção: os botões ficam bloqueados. `reenviada` diz se a resposta já voltou a
     * seguir depois de uma quebra de ligação (só o pode fazer uma vez).
     */
    data class RespostaEnviada(val idDaOpcao: String, val envio: Envio = Envio.ENVIADA, val reenviada: Boolean = false) : FaseDaRonda

    /**
     * Chegou à meta. `enviada` diz se o resultado já seguiu para o servidor (não segue enquanto a
     * ligação estiver caída); `confirmada` passa a `true` quando o servidor responde com
     * `circuit_score`; `reenviada` diz se o resultado já voltou a seguir depois de uma quebra;
     * `recusada` passa a `true` se o servidor disser que já não o aceita (a ronda tinha fechado do
     * lado dele): nesse caso o circuito não conta como concluído.
     */
    data class CircuitoConcluido(
        val conclusao: Conclusao,
        val enviada: Boolean = true,
        val confirmada: Boolean = false,
        val reenviada: Boolean = false,
        val recusada: Boolean = false,
    ) : FaseDaRonda

    /** O tempo local acabou sem resposta: a interação fica bloqueada até chegar `round_end`. */
    data object TempoEsgotado : FaseDaRonda
}

/** A ronda que está a decorrer. Os instantes vêm do relógio monotónico do telemóvel. */
data class RondaEmCurso(
    val indice: Int,
    val total: Int?,
    val desafio: Desafio,
    /** Instante em que `round_start` chegou. */
    val inicioMs: Long,
    /** Instante em que o tempo local acaba; `null` se o servidor não disse quanto dura a ronda. */
    val prazoMs: Long?,
    val fase: FaseDaRonda = FaseDaRonda.AJogar,
    val respostas: Respostas? = null,
    /** Circuito: quantos nós este jogador já ativou. */
    val nosAtivados: Int = 0,
    /** Circuito: os pontos que o servidor atribuiu a este jogador nesta ronda (`circuit_score`). */
    val pontosDoCircuito: Double? = null,
)

/** O que aconteceu a este jogador numa ronda que acabou. */
sealed interface Desfecho {
    /**
     * Ronda com opções. `escolhida` é `null` se não respondeu; `acertou` é `null` se não respondeu,
     * se o servidor não disse qual era a resposta certa ou se recusou a resposta (`recusada`).
     */
    data class Escolha(val escolhida: Opcao?, val textosCertos: List<String>, val acertou: Boolean?, val recusada: Boolean = false) : Desfecho

    /** Circuito. `pontos` só existe se o servidor os enviou (`circuit_score`); nunca é calculado aqui. */
    data class Circuito(val concluido: Boolean, val pontos: Double?, val nosAtivados: Int, val totalDeNos: Int) : Desfecho

    /** Não participou: tipo de ronda não suportado, ou entrou com a ronda a meio. */
    data object SemParticipacao : Desfecho
}

/** Resultado de uma ronda, como chegou em `round_end`. */
data class ResultadoDaRonda(
    val indice: Int,
    val total: Int?,
    /** `null` para quem entrou a meio e nunca viu o desafio. */
    val desafio: Desafio?,
    val desfecho: Desfecho,
    /** Classificação depois desta ronda, já ordenada por pontos. Os valores são os do servidor. */
    val classificacao: List<Pontuacao>,
)

/** De onde veio a classificação mostrada no ecrã final. */
enum class OrigemDoPodio {
    /** Da mensagem `game_over`: é o pódio do jogo. */
    FIM_DO_JOGO,

    /** O jogador tentou entrar numa sala cujo jogo já tinha acabado. */
    SALA_JA_TERMINADA,

    /** A ligação caiu e a lista foi pedida de novo ao servidor: pode faltar quem já saiu. */
    RECUPERADA,
}

/** Porque é que a aplicação voltou ao ecrã inicial. A interface traduz cada caso para uma frase. */
sealed interface Aviso {
    data object SalaInexistente : Aviso
    data object SalaCheia : Aviso
    data object SessaoExpirada : Aviso
    data object CodigoDeCriacaoInvalido : Aviso
    data object NivelIndisponivel : Aviso

    /** Não se chegou ao servidor: sem rede, ou servidor em baixo. */
    data object SemLigacao : Aviso

    /** O servidor aceitou a ligação mas não respondeu à entrada dentro do prazo. */
    data object SemResposta : Aviso

    /** A ligação caiu e não foi possível voltar a entrar. */
    data object LigacaoPerdida : Aviso

    /** O servidor recusou a entrada com este texto (em inglês, tal como veio). */
    data class EntradaRecusada(val textoDoServidor: String) : Aviso

    /** O Android fechou a aplicação com o jogador dentro de uma sala, e ela voltou a abrir no início. */
    data object AplicacaoReaberta : Aviso

    /** O servidor respondeu com um erro que não é nenhum dos anteriores. */
    data class ErroDoServidor(val estadoHttp: Int?) : Aviso
}

/** Avisos discretos, mostrados por cima do ecrã em que se está, sem o interromper. */
sealed interface AvisoBreve {
    /** Mensagem `error` do servidor, com o texto original. */
    data class ErroDoServidor(val textoDoServidor: String) : AvisoBreve

    /** O pedido para começar o jogo não foi aceite. */
    data class ArranqueFalhou(val estadoHttp: Int?) : AvisoBreve

    /** A ligação caiu e voltou, e o servidor pôs a pontuação deste jogador a zero. */
    data object PontosPerdidos : AvisoBreve
}

sealed interface EstadoJogo {
    /** Ecrã inicial. `aviso` explica, quando é o caso, porque se voltou aqui. */
    data class Inicio(val aviso: Aviso? = null) : EstadoJogo

    /** A entrar numa sala. `codigo` é `null` enquanto a sala está a ser criada. */
    data class AEntrar(val nome: String, val codigo: String?, val criador: Boolean, val passo: PassoDeEntrada) : EstadoJogo

    /** No lobby, à espera de que o jogo comece. */
    data class NoLobby(val sala: Sala, val aArrancar: Boolean = false) : EstadoJogo

    /** Uma ronda a decorrer. */
    data class EmRonda(val sala: Sala, val ronda: RondaEmCurso) : EstadoJogo

    /** Entre duas rondas: correção e classificação. */
    data class FimDeRonda(val sala: Sala, val resultado: ResultadoDaRonda) : EstadoJogo

    /** O jogo está a decorrer mas este jogador não tem o desafio (entrou a meio ou reentrou tarde). */
    data class AEsperaDeRonda(val sala: Sala, val rondaEmCurso: Int?) : EstadoJogo

    /** Ecrã final. `sala` é `null` quando já não há ligação a fechar. */
    data class Podio(val classificacao: List<Pontuacao>, val origem: OrigemDoPodio, val nome: String?, val sala: Sala?) : EstadoJogo
}

/** A sala em que o jogador está, se estiver em alguma. */
val EstadoJogo.salaAtual: Sala?
    get() = when (this) {
        is EstadoJogo.NoLobby -> sala
        is EstadoJogo.EmRonda -> sala
        is EstadoJogo.FimDeRonda -> sala
        is EstadoJogo.AEsperaDeRonda -> sala
        is EstadoJogo.Podio -> sala
        is EstadoJogo.Inicio, is EstadoJogo.AEntrar -> null
    }

/**
 * O código da sala que este estado mostra ter sido criada nesta aplicação, se for o caso. Sabe-se
 * logo que o servidor responde ao pedido de criação, ainda antes de o jogador entrar nela.
 */
val EstadoJogo.salaCriadaAqui: String?
    get() = when (this) {
        is EstadoJogo.AEntrar -> codigo?.takeIf { criador }
        else -> salaAtual?.sessao?.takeIf { it.criador }?.codigo
    }

/** O jogo está a decorrer para este jogador: sair agora é perder os pontos, por isso pede confirmação. */
val EstadoJogo.aMeioDoJogo: Boolean
    get() = this is EstadoJogo.EmRonda || this is EstadoJogo.FimDeRonda || this is EstadoJogo.AEsperaDeRonda

/** O mesmo estado com outra `Sala` (só para os estados que a têm). */
internal fun EstadoJogo.comSala(nova: Sala): EstadoJogo = when (this) {
    is EstadoJogo.NoLobby -> copy(sala = nova)
    is EstadoJogo.EmRonda -> copy(sala = nova)
    is EstadoJogo.FimDeRonda -> copy(sala = nova)
    is EstadoJogo.AEsperaDeRonda -> copy(sala = nova)
    is EstadoJogo.Podio -> copy(sala = nova)
    is EstadoJogo.Inicio, is EstadoJogo.AEntrar -> this
}
