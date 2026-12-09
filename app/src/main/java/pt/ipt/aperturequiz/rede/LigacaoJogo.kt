package pt.ipt.aperturequiz.rede

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.RejectedExecutionException

/** O que acontece numa ligação WebSocket, pela ordem em que acontece. */
sealed interface EventoLigacao {
    /** O servidor aceitou a ligação. É o momento de enviar `join`. */
    data object Aberta : EventoLigacao

    /** Chegou uma mensagem do servidor. */
    data class Recebida(val mensagem: MensagemServidor) : EventoLigacao

    /**
     * A ligação fechou-se com uma trama de fecho. Quando é o servidor a fechar, `codigo` diz porquê
     * (4004 = a sala não existe); quando foi a aplicação, é a confirmação do seu próprio fecho.
     * É sempre o último evento.
     */
    data class Fechada(val codigo: Int, val motivo: String) : EventoLigacao

    /**
     * A ligação caiu sem fecho: sem rede, servidor inacessível, ou recusada logo à entrada
     * (`estadoHttp` traz então a resposta do servidor, por exemplo 403). É sempre o último evento.
     */
    data class Falhou(val estadoHttp: Int?) : EventoLigacao
}

/** Código de fecho com que o servidor diz que a sala não existe. */
const val FECHO_SALA_INEXISTENTE: Int = 4004

/** Código de fecho normal, usado quando a aplicação sai de propósito. */
const val FECHO_NORMAL: Int = 1000

/**
 * Uma ligação a uma sala, vista por quem a usa. É uma interface para o jogo poder ser testado com
 * ligações de ensaio, sem rede; a versão verdadeira é [LigacaoJogo].
 */
interface Ligacao {
    /** Os eventos desta ligação, por ordem. Acaba depois de [EventoLigacao.Fechada] ou [EventoLigacao.Falhou]. */
    val eventos: Flow<EventoLigacao>

    /** Envia uma mensagem já em texto JSON. Devolve `false` se a ligação já não aceitar envios. */
    fun enviar(mensagem: String): Boolean

    /** Fecho voluntário, com o código 1000 do enunciado. */
    fun fechar()

    /** Larga a ligação sem cerimónia. */
    fun cancelar()
}

/**
 * Uma ligação WebSocket a uma sala. Cada instância serve para uma ligação: para religar cria-se outra.
 *
 * As mensagens chegam numa thread do OkHttp, são convertidas aí mesmo e entregues por [eventos],
 * um `Flow` que quem usa a ligação recolhe na corrotina que quiser. Nada disto toca na thread
 * principal.
 *
 * A ligação abre-se logo que o objeto é criado. Quem o cria fica com duas obrigações: recolher
 * [eventos] num único sítio (com dois, cada evento só chegaria a um deles) e acabar sempre por
 * chamar [fechar] ou [cancelar], mesmo que deixe de recolher. Sem isso a ligação ficaria aberta.
 */
class LigacaoJogo(
    private val cliente: OkHttpClient,
    codigoDaSala: String,
    base: HttpUrl = Servidor.endereco,
) : Ligacao {
    // Sem limite de tamanho: perder um `round_start` seria pior do que guardar algumas mensagens.
    private val canal = Channel<EventoLigacao>(Channel.UNLIMITED)

    // As mensagens chegam numa thread e uma falha pode chegar noutra. A tranca garante que nada
    // entra no canal depois do último evento.
    private val tranca = Any()
    private var terminou = false

    override val eventos: Flow<EventoLigacao> = canal.receiveAsFlow()

    private val socket: WebSocket = cliente.newWebSocket(
        // O código da sala vai na query string (?code=), como exige o enunciado, nunca no caminho.
        Request.Builder()
            .url(base.newBuilder().addPathSegment("ws").addPathSegment("player").addQueryParameter("code", codigoDaSala).build())
            .build(),
        object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                entregar(EventoLigacao.Aberta)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val mensagem = lerMensagem(text)
                // As posições de todos os jogadores chegam várias vezes por segundo durante um
                // circuito e a aplicação não as usa: ficam já aqui, sem ocupar o canal.
                if (mensagem != MensagemServidor.EstadoCircuito) entregar(EventoLigacao.Recebida(mensagem))
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                // O servidor quer fechar: confirma-se, para o fecho ficar completo. A confirmação
                // leva sempre o código normal: o que o servidor enviou pode ser um dos que um
                // cliente está proibido de enviar (1005, quando o fecho vem sem código), e
                // repeti-lo faria o OkHttp recusar e tratar um fecho limpo como uma falha.
                webSocket.close(FECHO_NORMAL, null)
                terminar(EventoLigacao.Fechada(code, reason))
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                terminar(EventoLigacao.Fechada(code, reason))
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                terminar(EventoLigacao.Falhou(response?.code))
            }
        },
    )

    /** Entrega um evento, a não ser que o último já tenha sido entregue. */
    private fun entregar(evento: EventoLigacao) {
        synchronized(tranca) {
            if (!terminou) canal.trySend(evento)
        }
    }

    /** Entrega o último evento, uma única vez, e fecha o canal. */
    private fun terminar(evento: EventoLigacao) {
        synchronized(tranca) {
            if (!terminou) {
                terminou = true
                canal.trySend(evento)
                canal.close()
            }
        }
    }

    /**
     * Envia uma mensagem já em texto JSON (ver [MensagensCliente]). Devolve `false` se a ligação já
     * não aceitar envios.
     */
    override fun enviar(mensagem: String): Boolean = socket.send(mensagem)

    /** Fecho voluntário, com o código 1000 do enunciado. O servidor confirma e chega [EventoLigacao.Fechada]. */
    override fun fechar() {
        socket.close(FECHO_NORMAL, null)
    }

    /**
     * Larga a ligação sem cerimónia. Só para quando já não há nada a dizer ao servidor. Fecha a
     * ligação de rede, o que se entrega às threads do OkHttp para nunca acontecer na thread de quem
     * chama (que pode ser a principal).
     */
    override fun cancelar() {
        try {
            cliente.dispatcher.executorService.execute { socket.cancel() }
        } catch (erro: RejectedExecutionException) {
            // O cliente foi encerrado: as ligações dele já acabaram.
        }
    }
}
