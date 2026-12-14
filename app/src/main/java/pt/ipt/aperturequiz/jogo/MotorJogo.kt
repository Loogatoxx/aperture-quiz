package pt.ipt.aperturequiz.jogo

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import pt.ipt.aperturequiz.rede.EventoLigacao
import pt.ipt.aperturequiz.rede.Ligacao
import pt.ipt.aperturequiz.rede.PedidosQuiz
import java.util.concurrent.atomic.AtomicReference

/** Quem simula o Circuito de Energia. O motor só lhe diz quando começar e quando parar. */
interface Circuito {
    fun iniciar(ronda: RondaEmCurso)

    fun parar()
}

/** Uma mudança de estado do jogo: como estava e como ficou. */
data class Passagem(val antes: EstadoJogo, val depois: EstadoJogo)

/**
 * Põe o jogo a andar: recebe os eventos (do jogador, da rede, do relógio), pede a [reduzir] o estado
 * seguinte e executa o que essa função mandar fazer.
 *
 * Os eventos entram numa fila e são tratados um de cada vez, pela ordem de chegada, por uma única
 * corrotina. É isso que dispensa trancas: o estado e a ligação atual só são mexidos nesse sítio.
 * A rede e os temporizadores correm noutras corrotinas e limitam-se a pôr eventos na fila.
 *
 * @param ambito onde as corrotinas do motor vivem; quando é cancelado, tudo para.
 * @param abrirLigacao cria uma ligação nova à sala com o código dado.
 * @param relogio relógio monotónico em milissegundos (nunca anda para trás, ao contrário da hora do sistema).
 */
class MotorJogo(
    private val ambito: CoroutineScope,
    private val pedidos: PedidosQuiz,
    private val abrirLigacao: (codigoDaSala: String) -> Ligacao,
    private val relogio: () -> Long,
    private val circuito: Circuito? = null,
    estadoInicial: EstadoJogo = EstadoJogo.Inicio(),
) {
    /**
     * O que entra na fila: um evento de fora, ou um evento que diz respeito a uma ligação (o que ela
     * recebeu, ou o fim do prazo para ela dar sinal), marcado com o número dessa ligação.
     */
    private sealed interface Entrada {
        data class DeFora(val evento: Evento) : Entrada

        data class DaLigacao(val numero: Int, val evento: EventoLigacao) : Entrada

        data class PrazoDeEntrada(val numero: Int) : Entrada

        /** A resposta à verificação da sala pedida por uma tentativa de religação, com o número da ligação em uso quando foi pedida. */
        data class DaVerificacao(val numero: Int, val evento: Evento) : Entrada
    }

    private val fila = Channel<Entrada>(Channel.UNLIMITED)

    private val estadoAtual = MutableStateFlow(estadoInicial)

    /** O estado do jogo. A interface desenha o ecrã a partir daqui. */
    val estado: StateFlow<EstadoJogo> = estadoAtual.asStateFlow()

    private val filaDeAvisos = Channel<AvisoBreve>(Channel.BUFFERED)

    /** Os avisos discretos, um de cada vez, para quem os mostra (um único sítio). */
    val avisos: Flow<AvisoBreve> = filaDeAvisos.receiveAsFlow()

    private val passagensPublicadas = MutableSharedFlow<Passagem>(extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /**
     * Cada mudança de estado, uma a uma e pela ordem, para quem precisa de saber o que mudou e não
     * só como as coisas estão (o som; a limpeza do código de criação). `estado` não serve para
     * isso: quem o observa pode ver só o fim de duas mudanças muito seguidas. Só recebe as mudanças
     * quem já estiver à escuta quando elas acontecem.
     */
    val passagens: SharedFlow<Passagem> = passagensPublicadas.asSharedFlow()

    // A ligação atual. Só a corrotina do motor a troca; `encerrar` pode tirá-la de outra thread.
    private val ligacao = AtomicReference<Ligacao?>(null)

    /**
     * Se a aplicação está à vista. Em segundo plano o Android corta a rede às aplicações ao fim de
     * poucos segundos (visto num Honor com Android 16, a 14/12/2026: «Destroyed live tcp sockets»
     * seis segundos depois de sair de vista), por isso uma tentativa de religar feita nessa altura
     * falha sempre e gasta uma das poucas que há. As religações esperam que a aplicação volte.
     */
    private val aVista = MutableStateFlow(true)

    /** Passa a `true` em `encerrar`: a partir daí o motor não abre nem usa mais nenhuma ligação. */
    @Volatile
    private var encerrado = false

    // Daqui para baixo, só a corrotina do motor mexe.
    /** Cresce cada vez que a ligação atual muda: o que disser respeito a uma ligação antiga já não conta. */
    private var numeroDaLigacao = 0
    private var escutaDaLigacao: Job? = null
    private var prazoDaRonda: Job? = null
    private var prazoDeEntrada: Job? = null
    private var prazoDeArranque: Job? = null
    private var religacao: Job? = null
    private val pedidosEmCurso = mutableListOf<Job>()

    /** Instante em que seguiu o último `progress` de rotina, para respeitar o intervalo mínimo. */
    private var ultimaPosicaoMs: Long? = null

    init {
        ambito.launch {
            for (entrada in fila) tratar(entrada)
        }
    }

    /** Entrega um evento ao jogo. Pode ser chamada de qualquer thread; nunca bloqueia. */
    fun enviar(evento: Evento) {
        fila.trySend(Entrada.DeFora(evento))
    }

    /**
     * Diz ao motor se a aplicação está à vista. Pode ser chamada de qualquer thread. Não muda o
     * estado do jogo: só decide quando sai a próxima tentativa de religar.
     */
    fun definirAVista(estaAVista: Boolean) {
        aVista.value = estaAVista
    }

    /**
     * Fecha a ligação atual com o código 1000 e para o circuito, sem passar pela fila. É para quando
     * a aplicação vai deixar de existir (o ecrã foi fechado de vez) e já não há quem trate eventos.
     * Pode ser chamada de qualquer thread: fechar só põe o fecho na fila de saída da ligação.
     */
    fun encerrar() {
        encerrado = true
        ligacao.getAndSet(null)?.fechar()
        circuito?.parar()
    }

    private fun tratar(entrada: Entrada) {
        if (encerrado) return
        // A tentativa de religar só saiu da espera com a aplicação à vista, mas ela pode ter saído de
        // vista enquanto o evento esperava na fila: volta a esperar, com a mesma tentativa por gastar.
        if (entrada is Entrada.DeFora && entrada.evento is Evento.HoraDeReligar && !aVista.value && eDaTentativaEmCurso(entrada.evento)) {
            religacao?.cancel()
            religacao = ambito.launch {
                aVista.first { it }
                enviar(entrada.evento)
            }
            return
        }
        val evento = when (entrada) {
            is Entrada.DeFora -> entrada.evento
            // O que vem de uma ligação que já foi trocada ou fechada não pode mexer no jogo.
            is Entrada.DaLigacao -> if (entrada.numero == numeroDaLigacao) Evento.DaLigacao(entrada.evento) else return
            is Entrada.PrazoDeEntrada -> if (entrada.numero == numeroDaLigacao) Evento.PrazoDeEntradaEsgotado else return
            // Idem para a verificação da sala de uma tentativa de religação que já ficou para trás.
            is Entrada.DaVerificacao -> if (entrada.numero == numeroDaLigacao) entrada.evento else return
        }
        val antes = estadoAtual.value
        val transicao = reduzir(antes, evento, relogio())
        estadoAtual.value = transicao.estado
        if (transicao.estado != antes) passagensPublicadas.tryEmit(Passagem(antes, transicao.estado))
        transicao.efeitos.forEach(::executar)
    }

    /**
     * Se a hora de religar é a da tentativa marcada agora. Uma antiga (de antes de sair da sala,
     * por exemplo) não pode mexer na espera em curso: segue para o redutor, que a ignora.
     */
    private fun eDaTentativaEmCurso(evento: Evento.HoraDeReligar): Boolean {
        val religacao = estadoAtual.value.salaAtual?.religacao ?: return false
        return !religacao.aRecuperarClassificacao && religacao.tentativa == evento.tentativa
    }

    /** Deixa de contar com a ligação atual: o que ainda vier dela, ou do prazo dela, é posto de parte. */
    private fun esquecerLigacao() {
        numeroDaLigacao += 1
        escutaDaLigacao?.cancel()
        escutaDaLigacao = null
        prazoDeEntrada?.cancel()
        prazoDeEntrada = null
    }

    private fun executar(efeito: Efeito) {
        when (efeito) {
            is Efeito.CriarSala -> pedir { Evento.SalaCriada(pedidos.criarSala(efeito.idDoNivel, efeito.codigoDeCriacao)) }
            is Efeito.VerificarSala ->
                if (efeito.tentativa == null) {
                    pedir { Evento.SalaVerificada(efeito.codigo, pedidos.sala(efeito.codigo)) }
                } else {
                    // Pedida por uma tentativa de religação: a resposta só vale enquanto a tentativa
                    // for a mesma. Se entretanto passar do prazo, ou a ligação for trocada, o número
                    // muda e a resposta, quando chegar, é posta de parte (como o prazo de entrada).
                    val numero = numeroDaLigacao
                    pedidosEmCurso.removeAll { it.isCompleted }
                    pedidosEmCurso += ambito.launch {
                        fila.trySend(Entrada.DaVerificacao(numero, Evento.SalaVerificada(efeito.codigo, pedidos.sala(efeito.codigo), efeito.tentativa)))
                    }
                }
            is Efeito.Arrancar -> pedir { Evento.ArranqueRespondido(pedidos.arrancar(efeito.codigo)) }
            is Efeito.RecuperarClassificacao -> pedir { Evento.ClassificacaoRecuperada(pedidos.classificacaoFinal(efeito.codigo)) }

            is Efeito.AbrirLigacao -> {
                ligacao.getAndSet(null)?.cancelar()
                esquecerLigacao()
                val numero = numeroDaLigacao
                val nova = abrirLigacao(efeito.codigo)
                ligacao.set(nova)
                if (encerrado) {
                    // A aplicação fechou neste preciso instante: a ligação acabada de abrir não fica esquecida.
                    ligacao.getAndSet(null)?.cancelar()
                } else {
                    escutaDaLigacao = ambito.launch { nova.eventos.collect { fila.trySend(Entrada.DaLigacao(numero, it)) } }
                }
            }
            is Efeito.Enviar -> ligacao.get()?.enviar(efeito.mensagem)
            is Efeito.EnviarPosicao -> {
                val agora = relogio()
                val ultima = ultimaPosicaoMs
                if (ultima == null || agora - ultima >= INTERVALO_MINIMO_ENTRE_PROGRESS_MS) {
                    ultimaPosicaoMs = agora
                    ligacao.get()?.enviar(efeito.mensagem)
                }
            }
            Efeito.FecharLigacao -> {
                ligacao.getAndSet(null)?.fechar()
                esquecerLigacao()
            }
            Efeito.LargarLigacao -> {
                ligacao.getAndSet(null)?.cancelar()
                esquecerLigacao()
            }

            is Efeito.AgendarPrazo -> {
                prazoDaRonda?.cancel()
                prazoDaRonda = daquiA(efeito.daquiAMs) { Evento.PrazoEsgotado(efeito.indiceDaRonda) }
            }
            is Efeito.AgendarPrazoDeEntrada -> {
                prazoDeEntrada?.cancel()
                // O prazo é desta ligação. Se ela falhar no mesmo instante em que ele acaba, os dois
                // avisos entram na fila; o número deixa pôr de parte o que chegar em segundo lugar.
                val numero = numeroDaLigacao
                prazoDeEntrada = ambito.launch {
                    delay(efeito.daquiAMs)
                    fila.trySend(Entrada.PrazoDeEntrada(numero))
                }
            }
            Efeito.CancelarPrazoDeEntrada -> {
                prazoDeEntrada?.cancel()
                prazoDeEntrada = null
            }
            is Efeito.AgendarPrazoDeArranque -> {
                prazoDeArranque?.cancel()
                prazoDeArranque = daquiA(efeito.daquiAMs) { Evento.PrazoDeArranqueEsgotado }
            }
            is Efeito.AgendarReligacao -> {
                religacao?.cancel()
                // A espera conta sempre, mas a tentativa só sai com a aplicação à vista: em segundo
                // plano não há rede, e uma tentativa gasta aí deixava o jogador fora da sala quando
                // voltasse. Assim, quem volta ao jogo religa logo (com zero pontos, como o servidor
                // trata quem reentra) em vez de encontrar a sala perdida.
                religacao = ambito.launch {
                    delay(efeito.daquiAMs)
                    aVista.first { it }
                    enviar(Evento.HoraDeReligar(efeito.tentativa))
                }
            }
            Efeito.CancelarPendentes -> {
                prazoDaRonda?.cancel()
                prazoDeEntrada?.cancel()
                prazoDeArranque?.cancel()
                religacao?.cancel()
                pedidosEmCurso.forEach { it.cancel() }
                pedidosEmCurso.clear()
            }

            is Efeito.Avisar -> filaDeAvisos.trySend(efeito.aviso)

            is Efeito.IniciarCircuito -> {
                circuito?.iniciar(efeito.ronda)
                // Se a aplicação fechou neste preciso instante, o circuito (e o sensor) não ficam ligados.
                if (encerrado) circuito?.parar()
            }
            Efeito.PararCircuito -> circuito?.parar()
        }
    }

    /** Faz um pedido HTTP noutra corrotina e põe o resultado na fila, como um evento. */
    private fun pedir(pedido: suspend () -> Evento) {
        pedidosEmCurso.removeAll { it.isCompleted }
        pedidosEmCurso += ambito.launch { enviar(pedido()) }
    }

    /** Põe um evento na fila daqui a `ms` milissegundos, a não ser que seja cancelado entretanto. */
    private fun daquiA(ms: Long, evento: () -> Evento): Job = ambito.launch {
        delay(ms)
        enviar(evento())
    }
}
