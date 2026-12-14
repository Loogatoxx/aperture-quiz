package pt.ipt.aperturequiz.jogo

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ipt.aperturequiz.modelo.FaseSala
import pt.ipt.aperturequiz.modelo.InfoSala
import pt.ipt.aperturequiz.modelo.Nivel
import pt.ipt.aperturequiz.modelo.Pontuacao
import pt.ipt.aperturequiz.rede.EventoLigacao
import pt.ipt.aperturequiz.rede.FalhaHttp
import pt.ipt.aperturequiz.rede.Ligacao
import pt.ipt.aperturequiz.rede.PedidosQuiz
import pt.ipt.aperturequiz.rede.Resultado
import pt.ipt.aperturequiz.rede.lerMensagem

/**
 * O motor do jogo com ligações e pedidos de ensaio e um relógio virtual: os segundos passam quando
 * o teste manda, por isso os prazos e as esperas conferem-se ao milissegundo sem esperar de verdade.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MotorJogoTest {

    /** Uma ligação de ensaio: o teste faz de servidor e vê o que a aplicação enviou. */
    private class LigacaoDeEnsaio(val codigo: String) : Ligacao {
        private val canal = Channel<EventoLigacao>(Channel.UNLIMITED)
        override val eventos: Flow<EventoLigacao> = canal.receiveAsFlow()
        val enviadas = mutableListOf<String>()
        var fechada = false
        var cancelada = false

        override fun enviar(mensagem: String): Boolean {
            if (fechada || cancelada) return false
            enviadas += mensagem
            return true
        }

        override fun fechar() {
            fechada = true
        }

        override fun cancelar() {
            cancelada = true
        }

        fun acontece(evento: EventoLigacao) {
            canal.trySend(evento)
        }

        fun chega(textoDaMensagem: String) = acontece(EventoLigacao.Recebida(lerMensagem(textoDaMensagem)))
    }

    /** Pedidos de ensaio: respondem logo com sucesso, a não ser que o teste diga outra coisa. */
    private class PedidosDeEnsaio : PedidosQuiz {
        val feitos = mutableListOf<String>()
        var aoVerificar: suspend () -> Resultado<InfoSala> = { Resultado.Sucesso(InfoSala("ABC12", FaseSala.LOBBY, emptyList(), 0, 40)) }
        var aoCriar: suspend () -> Resultado<String> = { Resultado.Sucesso("NOVA1") }
        var aoArrancar: suspend () -> Resultado<Unit> = { Resultado.Sucesso(Unit) }
        var aoRecuperar: suspend () -> Resultado<InfoSala> = { Resultado.Sucesso(InfoSala("ABC12", FaseSala.TERMINADA, emptyList(), null, null)) }

        override suspend fun niveis(): Resultado<List<Nivel>> = Resultado.Sucesso(emptyList())

        override suspend fun criarSala(idDoNivel: String, codigoDeCriacao: String?): Resultado<String> {
            feitos += "criar $idDoNivel"
            return aoCriar()
        }

        override suspend fun sala(codigo: String): Resultado<InfoSala> {
            feitos += "verificar $codigo"
            return aoVerificar()
        }

        override suspend fun arrancar(codigo: String): Resultado<Unit> {
            feitos += "arrancar $codigo"
            return aoArrancar()
        }

        override suspend fun classificacaoFinal(codigo: String): Resultado<InfoSala> {
            feitos += "recuperar $codigo"
            return aoRecuperar()
        }
    }

    private class CircuitoDeEnsaio : Circuito {
        val ordens = mutableListOf<String>()

        override fun iniciar(ronda: RondaEmCurso) {
            ordens += "iniciar ${ronda.indice}"
        }

        override fun parar() {
            ordens += "parar"
        }
    }

    /** Tudo o que um teste precisa: o motor, as ligações que ele abriu, os pedidos que fez e os avisos que deu. */
    private class Cena(private val ambito: TestScope) {
        val pedidos = PedidosDeEnsaio()
        val circuito = CircuitoDeEnsaio()
        val ligacoes = mutableListOf<LigacaoDeEnsaio>()
        val avisos = mutableListOf<AvisoBreve>()
        val passagens = mutableListOf<Passagem>()
        val motor = MotorJogo(
            ambito = ambito.backgroundScope,
            pedidos = pedidos,
            abrirLigacao = { codigo -> LigacaoDeEnsaio(codigo).also { ligacoes += it } },
            relogio = { ambito.testScheduler.currentTime },
            circuito = circuito,
        )

        init {
            ambito.backgroundScope.launch { motor.avisos.collect { avisos += it } }
            ambito.backgroundScope.launch { motor.passagens.collect { passagens += it } }
            // Quem quer as passagens tem de estar à escuta antes de elas acontecerem.
            ambito.runCurrent()
        }

        val estado: EstadoJogo get() = motor.estado.value
        val ligacao: LigacaoDeEnsaio get() = ligacoes.last()

        fun dar(evento: Evento) {
            motor.enviar(evento)
            ambito.runCurrent()
        }

        fun acontece(evento: EventoLigacao, em: LigacaoDeEnsaio = ligacao) {
            em.acontece(evento)
            ambito.runCurrent()
        }

        fun chega(textoDaMensagem: String, em: LigacaoDeEnsaio = ligacao) {
            em.chega(textoDaMensagem)
            ambito.runCurrent()
        }

        fun passam(ms: Long) {
            ambito.advanceTimeBy(ms)
            ambito.runCurrent()
        }

        /** Entra na sala ABC12 como «Ana» e fica no lobby. */
        fun entrarNoLobby() {
            dar(Evento.PedirEntrada("Ana", "abc12"))
            acontece(EventoLigacao.Aberta)
            chega(ESTADO_LOBBY)
        }
    }

    private companion object {
        const val ESTADO_LOBBY = """{"t":"state","d":{"code":"ABC12","status":"lobby","current_round":0,"players":[{"name":"Ana","score":0}]}}"""
        const val ESTADO_ATIVO = """{"t":"state","d":{"code":"ABC12","status":"active","current_round":0,"players":[{"name":"Ana","score":0}]}}"""

        fun pergunta(indice: Int, segundos: Int = 20) =
            """{"t":"round_start","d":{"round_idx":$indice,"total_rounds":3,"time_s":$segundos.0,"challenge":{"type":"multiple_choice","prompt":"P","options":[{"id":"a","text":"A"},{"id":"b","text":"B"}]}}}"""

        const val CIRCUITO =
            """{"t":"round_start","d":{"round_idx":0,"total_rounds":1,"time_s":60.0,"challenge":{"type":"energy_circuit","prompt":"C","params":{"energy_points":[{"id":"e1","x":0.2,"y":0.2,"radius":0.05}],"goal":{"x":0.5,"y":0.8,"radius":0.1},"hold_ms":1000}}}}"""

        fun fimDeRonda(indice: Int) = """{"t":"round_end","d":{"round_idx":$indice,"correct_option":{"ids":["b"],"texts":["B"]},"scores":[{"name":"Ana","score":10}]}}"""
    }

    @Test
    fun `entrar numa sala - verifica, liga, envia join e chega ao lobby`() = runTest {
        val cena = Cena(this)
        cena.dar(Evento.PedirEntrada("Ana", "abc12"))
        assertEquals(listOf("verificar ABC12"), cena.pedidos.feitos)
        assertEquals(1, cena.ligacoes.size)
        assertEquals("ABC12", cena.ligacao.codigo)
        // Antes de a ligação abrir não se envia nada.
        assertTrue(cena.ligacao.enviadas.isEmpty())

        cena.acontece(EventoLigacao.Aberta)
        assertEquals(listOf("""{"t":"join","d":{"name":"Ana"}}"""), cena.ligacao.enviadas)
        cena.chega(ESTADO_LOBBY)
        assertEquals(EstadoJogo.NoLobby(Sala(Sessao("ABC12", "Ana", criador = false), listOf("Ana"))), cena.estado)

        // O prazo de entrada foi cancelado: passado muito tempo, continua no lobby.
        cena.passam(60_000)
        assertTrue(cena.estado is EstadoJogo.NoLobby)
    }

    @Test
    fun `cada mudanca de estado e publicada uma vez, pela ordem, sem saltar nenhuma`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.chega(pergunta(0))
        // Tocar numa opção e a confirmação do servidor entram na fila do motor de seguida, antes de
        // ele tratar a primeira: quem só visse o estado final perdia o passo do meio.
        cena.motor.enviar(Evento.EscolherOpcao("b"))
        cena.motor.enviar(Evento.DaLigacao(EventoLigacao.Recebida(lerMensagem("""{"t":"answer_ack","d":{"round_idx":0}}"""))))
        runCurrent()
        cena.chega(fimDeRonda(0))

        // Cada passagem começa onde a anterior acabou, desde o ecrã inicial até ao estado de agora.
        assertEquals(EstadoJogo.Inicio(), cena.passagens.first().antes)
        cena.passagens.zipWithNext { uma, seguinte -> assertEquals(uma.depois, seguinte.antes) }
        assertEquals(cena.estado, cena.passagens.last().depois)
        assertTrue("nenhuma passagem é de um estado para ele próprio", cena.passagens.none { it.antes == it.depois })

        // E lá estão os dois passos da resposta, um a seguir ao outro.
        val fases = cena.passagens.mapNotNull { ((it.depois as? EstadoJogo.EmRonda)?.ronda?.fase as? FaseDaRonda.RespostaEnviada)?.envio }
        assertEquals(listOf(Envio.ENVIADA, Envio.ACEITE), fases)
        assertTrue(cena.passagens.last().depois is EstadoJogo.FimDeRonda)

        // Um evento que não muda nada não publica passagem nenhuma.
        val quantas = cena.passagens.size
        cena.dar(Evento.DispensarAviso)
        assertEquals(quantas, cena.passagens.size)
    }

    @Test
    fun `criar uma sala e comecar o jogo`() = runTest {
        val cena = Cena(this)
        cena.dar(Evento.PedirCriacao("Ana", "basics", null))
        assertEquals(listOf("criar basics"), cena.pedidos.feitos)
        assertEquals("NOVA1", cena.ligacao.codigo)
        cena.acontece(EventoLigacao.Aberta)
        cena.chega(ESTADO_LOBBY)
        cena.dar(Evento.PedirArranque)
        cena.dar(Evento.PedirArranque)
        assertEquals(listOf("criar basics", "arrancar NOVA1"), cena.pedidos.feitos)
    }

    @Test
    fun `o tempo da ronda conta no telemovel a partir da chegada de round_start`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.passam(5_000)
        cena.chega(pergunta(0, segundos = 20))
        assertEquals(25_000L, (cena.estado as EstadoJogo.EmRonda).ronda.prazoMs)

        cena.passam(19_999)
        assertEquals(FaseDaRonda.AJogar, (cena.estado as EstadoJogo.EmRonda).ronda.fase)
        cena.passam(1)
        assertEquals(FaseDaRonda.TempoEsgotado, (cena.estado as EstadoJogo.EmRonda).ronda.fase)
        // Depois do prazo, tocar numa opção já não envia nada.
        cena.dar(Evento.EscolherOpcao("a"))
        assertEquals(1, cena.ligacao.enviadas.size) // só o join
    }

    @Test
    fun `o prazo de uma ronda nao sobra para a seguinte`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.chega(pergunta(0, segundos = 20))
        cena.passam(5_000)
        cena.chega(fimDeRonda(0))
        cena.passam(8_000)
        cena.chega(pergunta(1, segundos = 30)) // começa aos 13 s; acaba aos 43 s
        cena.passam(7_500) // 20,5 s: o prazo da primeira ronda já teria passado
        assertEquals(FaseDaRonda.AJogar, (cena.estado as EstadoJogo.EmRonda).ronda.fase)
        cena.passam(22_500)
        assertEquals(FaseDaRonda.TempoEsgotado, (cena.estado as EstadoJogo.EmRonda).ronda.fase)
    }

    @Test
    fun `a resposta sai pela ligacao uma unica vez`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.chega(pergunta(0))
        cena.dar(Evento.EscolherOpcao("b"))
        cena.dar(Evento.EscolherOpcao("b"))
        cena.dar(Evento.EscolherOpcao("a"))
        assertEquals(listOf("""{"t":"join","d":{"name":"Ana"}}""", """{"t":"answer","d":{"answer":"b"}}"""), cena.ligacao.enviadas)
    }

    @Test
    fun `sair fecha a ligacao com o fecho normal e as mensagens que ainda cheguem ja nao contam`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.chega(pergunta(0))
        val antiga = cena.ligacao
        cena.dar(Evento.Sair)
        assertEquals(EstadoJogo.Inicio(), cena.estado)
        assertTrue(antiga.fechada)
        assertFalse(antiga.cancelada)

        // O servidor ainda manda coisas pela ligação que está a fechar: nada muda.
        cena.chega(fimDeRonda(0), em = antiga)
        cena.acontece(EventoLigacao.Fechada(1000, ""), em = antiga)
        assertEquals(EstadoJogo.Inicio(), cena.estado)
        // E o prazo da ronda que ficou para trás também foi cancelado.
        cena.passam(60_000)
        assertEquals(EstadoJogo.Inicio(), cena.estado)
        assertEquals(1, cena.ligacoes.size)
    }

    @Test
    fun `se o servidor nao responder a entrada, desiste ao fim do prazo`() = runTest {
        val cena = Cena(this)
        cena.dar(Evento.PedirEntrada("Ana", "ABC12"))
        cena.acontece(EventoLigacao.Aberta)
        cena.passam(PRAZO_DE_ENTRADA_MS - 1)
        assertTrue(cena.estado is EstadoJogo.AEntrar)
        cena.passam(1)
        assertEquals(EstadoJogo.Inicio(Aviso.SemResposta), cena.estado)
        assertTrue(cena.ligacao.cancelada)
    }

    @Test
    fun `desistir da entrada cancela o pedido que estava a meio`() = runTest {
        val cena = Cena(this)
        val resposta = CompletableDeferred<Resultado<InfoSala>>()
        var cancelado = false
        cena.pedidos.aoVerificar = {
            try {
                resposta.await()
            } catch (erro: CancellationException) {
                cancelado = true
                throw erro
            }
        }
        cena.dar(Evento.PedirEntrada("Ana", "ABC12"))
        assertTrue(cena.estado is EstadoJogo.AEntrar)
        assertFalse(cancelado)
        cena.dar(Evento.CancelarEntrada)
        assertEquals(EstadoJogo.Inicio(), cena.estado)
        // O pedido que estava à espera de resposta foi mesmo cancelado, não só ignorado.
        assertTrue(cancelado)
        // A resposta chega tarde: ninguém está à espera dela e não se abre ligação nenhuma.
        resposta.complete(Resultado.Sucesso(InfoSala("ABC12", FaseSala.LOBBY, emptyList(), 0, 40)))
        runCurrent()
        assertEquals(EstadoJogo.Inicio(), cena.estado)
        assertTrue(cena.ligacoes.isEmpty())
    }

    @Test
    fun `quando a ligacao cai, abre outra ao fim de um segundo e volta a entrar`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.chega(pergunta(0))
        val primeira = cena.ligacao
        cena.acontece(EventoLigacao.Falhou(null))
        assertTrue(primeira.cancelada)
        assertEquals(Religacao(1), cena.estado.salaAtual!!.religacao)

        cena.passam(999)
        assertEquals(1, cena.ligacoes.size)
        cena.passam(1)
        assertEquals(2, cena.ligacoes.size)
        val segunda = cena.ligacao
        assertEquals("ABC12", segunda.codigo)

        cena.acontece(EventoLigacao.Aberta)
        assertEquals(listOf("""{"t":"join","d":{"name":"Ana"}}"""), segunda.enviadas)
        cena.chega(ESTADO_ATIVO)
        assertNull(cena.estado.salaAtual!!.religacao)
        // A resposta já segue pela ligação nova.
        cena.dar(Evento.EscolherOpcao("a"))
        assertEquals("""{"t":"answer","d":{"answer":"a"}}""", segunda.enviadas.last())
        assertEquals(1, primeira.enviadas.size)
        // O que ainda chegar pela ligação antiga é ignorado.
        cena.chega(fimDeRonda(0), em = primeira)
        assertTrue(cena.estado is EstadoJogo.EmRonda)
    }

    @Test
    fun `com a aplicacao fora de vista nao se gastam tentativas, e ao voltar religa logo`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.chega(pergunta(0, segundos = 120))
        // O Android corta a rede seis segundos depois de a aplicação sair de vista.
        cena.motor.definirAVista(false)
        cena.passam(6_000)
        val pedidosAntes = cena.pedidos.feitos.size
        cena.acontece(EventoLigacao.Falhou(null))
        assertEquals(Religacao(1), cena.estado.salaAtual!!.religacao)

        // Em segundo plano não sai nenhuma tentativa, por muito tempo que passe.
        cena.passam(60_000)
        assertEquals(1, cena.ligacoes.size)
        assertEquals(Religacao(1), cena.estado.salaAtual!!.religacao)
        // Nem sequer se pergunta ao servidor como está a sala (é o primeiro passo de cada tentativa).
        assertEquals(pedidosAntes, cena.pedidos.feitos.size)

        // Ao voltar, a espera já passou: a primeira tentativa sai logo.
        cena.motor.definirAVista(true)
        cena.passam(0)
        assertEquals(2, cena.ligacoes.size)
        cena.acontece(EventoLigacao.Aberta)
        cena.chega(ESTADO_ATIVO)
        assertNull(cena.estado.salaAtual!!.religacao)
        assertTrue(cena.estado is EstadoJogo.EmRonda)
    }

    @Test
    fun `uma tentativa que chega a fila com a aplicacao ja fora de vista volta a esperar`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.acontece(EventoLigacao.Falhou(null))
        cena.motor.definirAVista(false)
        val pedidosAntes = cena.pedidos.feitos.size
        // O caso em que a espera acabou à vista e a aplicação saiu de vista antes de o evento ser tratado.
        cena.dar(Evento.HoraDeReligar(1))
        assertEquals(pedidosAntes, cena.pedidos.feitos.size)
        assertEquals(Religacao(1), cena.estado.salaAtual!!.religacao)
        cena.motor.definirAVista(true)
        cena.passam(0)
        assertEquals("verificar ABC12", cena.pedidos.feitos.last())
        assertEquals(2, cena.ligacoes.size)
    }

    @Test
    fun `sair da sala com uma tentativa a espera da aplicacao nao deixa nada pendurado`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.motor.definirAVista(false)
        cena.acontece(EventoLigacao.Falhou(null))
        cena.passam(5_000)
        val pedidosAntes = cena.pedidos.feitos.size
        cena.dar(Evento.Sair)
        assertEquals(EstadoJogo.Inicio(), cena.estado)
        cena.motor.definirAVista(true)
        cena.passam(60_000)
        assertEquals(pedidosAntes, cena.pedidos.feitos.size)
        assertEquals(1, cena.ligacoes.size)
    }

    @Test
    fun `uma hora de religar antiga, de antes de sair, nao mexe na tentativa seguinte`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.acontece(EventoLigacao.Falhou(null))
        cena.motor.definirAVista(false)
        cena.dar(Evento.Sair)
        // A hora da tentativa antiga chega depois de sair, com a aplicação fora de vista.
        cena.dar(Evento.HoraDeReligar(1))
        assertEquals(EstadoJogo.Inicio(), cena.estado)
        cena.motor.definirAVista(true)

        // Entra-se outra vez e a ligação cai: a tentativa nova guarda a sua espera de um segundo.
        cena.entrarNoLobby()
        cena.acontece(EventoLigacao.Falhou(null))
        val ligacoesAntes = cena.ligacoes.size
        val pedidosAntes = cena.pedidos.feitos.size
        cena.passam(999)
        assertEquals(ligacoesAntes, cena.ligacoes.size)
        cena.passam(1)
        assertEquals(ligacoesAntes + 1, cena.ligacoes.size)
        assertEquals(pedidosAntes + 1, cena.pedidos.feitos.size)
    }

    @Test
    fun `sair de vista por pouco tempo nao atrasa a tentativa que ja estava marcada`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.acontece(EventoLigacao.Falhou(null))
        cena.passam(200)
        cena.motor.definirAVista(false)
        cena.passam(300)
        cena.motor.definirAVista(true)
        // A espera de um segundo conta desde a quebra, com ou sem a aplicação à vista.
        cena.passam(499)
        assertEquals(1, cena.ligacoes.size)
        cena.passam(1)
        assertEquals(2, cena.ligacoes.size)
    }

    @Test
    fun `as tentativas de religar acabam, e a classificacao final vem por HTTP`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.chega(pergunta(0))
        cena.acontece(EventoLigacao.Falhou(null))
        // Cinco tentativas, com esperas de 1, 2, 4, 8 e 8 segundos; todas falham logo.
        for (espera in listOf(1_000L, 2_000L, 4_000L, 8_000L, 8_000L)) {
            val antes = cena.ligacoes.size
            cena.passam(espera - 1)
            assertEquals(antes, cena.ligacoes.size)
            cena.passam(1)
            assertEquals(antes + 1, cena.ligacoes.size)
            cena.acontece(EventoLigacao.Falhou(null))
        }
        assertEquals(1 + MAXIMO_DE_RELIGACOES, cena.ligacoes.size)
        assertEquals("recuperar ABC12", cena.pedidos.feitos.last())
        assertTrue(cena.estado is EstadoJogo.Podio)
        // Daqui em diante não há mais ligações, por muito tempo que passe.
        cena.passam(600_000)
        assertEquals(1 + MAXIMO_DE_RELIGACOES, cena.ligacoes.size)
    }

    @Test
    fun `uma tentativa de religar que fica sem resposta e largada ao fim do prazo`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.acontece(EventoLigacao.Falhou(null))
        cena.passam(1_000)
        val segunda = cena.ligacao
        cena.acontece(EventoLigacao.Aberta)
        cena.passam(PRAZO_DE_ENTRADA_MS)
        assertTrue(segunda.cancelada)
        assertEquals(Religacao(2), cena.estado.salaAtual!!.religacao)
        cena.passam(2_000)
        assertEquals(3, cena.ligacoes.size)
    }

    // ---- Ver a sala por HTTP antes de religar

    private val salaNoLobby: Resultado<InfoSala> = Resultado.Sucesso(InfoSala("ABC12", FaseSala.LOBBY, emptyList(), 0, 40))

    @Test
    fun `uma verificacao da sala que fica sem resposta conta como tentativa falhada ao fim do prazo`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        val semResposta = CompletableDeferred<Resultado<InfoSala>>()
        cena.pedidos.aoVerificar = { semResposta.await() }
        cena.acontece(EventoLigacao.Falhou(null))
        cena.passam(1_000)
        // A verificação está pendurada: ainda não se abriu ligação nenhuma.
        assertEquals(1, cena.ligacoes.size)
        assertEquals(Religacao(1), cena.estado.salaAtual!!.religacao)
        cena.passam(PRAZO_DE_ENTRADA_MS)
        assertEquals(Religacao(2), cena.estado.salaAtual!!.religacao)

        // A resposta da primeira tentativa chega agora, atrasada: já não conta para nada.
        cena.pedidos.aoVerificar = { salaNoLobby }
        semResposta.complete(Resultado.Falha(FalhaHttp.SemLigacao))
        runCurrent()
        assertEquals(Religacao(2), cena.estado.salaAtual!!.religacao)
        assertEquals(1, cena.ligacoes.size)

        // A segunda tentativa vê a sala e abre a ligação.
        cena.passam(2_000)
        assertEquals(2, cena.ligacoes.size)
    }

    @Test
    fun `a resposta atrasada de uma quebra anterior nao mexe na religacao seguinte`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        val atrasada = CompletableDeferred<Resultado<InfoSala>>()
        var verificacoes = 0
        cena.pedidos.aoVerificar = { if (verificacoes++ == 0) atrasada.await() else salaNoLobby }

        // Primeira quebra: a verificação da tentativa 1 fica pendurada; a tentativa 2 resulta.
        cena.acontece(EventoLigacao.Falhou(null))
        cena.passam(1_000)
        cena.passam(PRAZO_DE_ENTRADA_MS)
        cena.passam(2_000)
        assertEquals(2, cena.ligacoes.size)
        cena.acontece(EventoLigacao.Aberta)
        cena.chega(ESTADO_LOBBY)
        assertNull(cena.estado.salaAtual!!.religacao)

        // Segunda quebra: volta a haver uma «tentativa 1».
        cena.acontece(EventoLigacao.Falhou(null))
        assertEquals(Religacao(1), cena.estado.salaAtual!!.religacao)

        // A resposta da primeira quebra chega agora, e diz que falhou. Não pode gastar a tentativa
        // nova (os números das tentativas coincidem, mas a ligação em causa já não é a mesma).
        atrasada.complete(Resultado.Falha(FalhaHttp.SemLigacao))
        runCurrent()
        assertEquals(Religacao(1), cena.estado.salaAtual!!.religacao)
        assertEquals(2, cena.ligacoes.size)

        // A tentativa nova segue o seu caminho.
        cena.passam(1_000)
        assertEquals(3, cena.ligacoes.size)
        assertEquals(Religacao(1), cena.estado.salaAtual!!.religacao)
    }

    @Test
    fun `se o jogo acabou enquanto a ligacao esteve caida mostra-se o podio sem voltar a entrar`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.chega(pergunta(0))
        cena.pedidos.aoVerificar = { Resultado.Sucesso(InfoSala("ABC12", FaseSala.TERMINADA, listOf(Pontuacao("Ana", 10.0)), null, null)) }
        cena.pedidos.aoRecuperar = { Resultado.Sucesso(InfoSala("ABC12", FaseSala.TERMINADA, listOf(Pontuacao("Rui", 5.0), Pontuacao("Ana", 10.0)), null, null)) }
        cena.acontece(EventoLigacao.Falhou(null))
        cena.passam(1_000)

        val podio = cena.estado as EstadoJogo.Podio
        assertEquals(OrigemDoPodio.RECUPERADA, podio.origem)
        assertEquals(listOf(Pontuacao("Ana", 10.0), Pontuacao("Rui", 5.0)), podio.classificacao)
        // Só existiu a ligação inicial, com um único `join`: não se voltou a entrar na sala terminada.
        assertEquals(1, cena.ligacoes.size)
        assertEquals(1, cena.ligacoes.single().enviadas.count { "\"join\"" in it })
        assertTrue("recuperar ABC12" in cena.pedidos.feitos)
        // E passado muito tempo não há mais tentativas.
        cena.passam(120_000)
        assertEquals(1, cena.ligacoes.size)
    }

    @Test
    fun `os avisos discretos chegam a quem os mostra, sem mudar de ecra`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.chega("""{"t":"error","d":{"msg":"round expired"}}""")
        assertEquals(listOf<AvisoBreve>(AvisoBreve.ErroDoServidor("round expired")), cena.avisos)
        assertTrue(cena.estado is EstadoJogo.NoLobby)
    }

    @Test
    fun `o circuito e mandado comecar e parar nos momentos certos`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.chega(CIRCUITO)
        assertEquals(listOf("parar", "iniciar 0"), cena.circuito.ordens)
        cena.dar(Evento.MetaConcluida(0, listOf("e1"), 0.5, 0.8, instanteMs = 0L, tsMs = 5L))
        assertEquals("parar", cena.circuito.ordens.last())
        assertEquals(3, cena.ligacao.enviadas.size) // join, progress final e circuit_result
        assertTrue(cena.ligacao.enviadas[2].contains(""""activated":1"""))
    }

    @Test
    fun `as posicoes do circuito nunca saem a mais de 15 por segundo, peca quem pedir`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.chega(CIRCUITO)
        val instantes = mutableListOf<Long>()
        // Uma simulação com pressa pede um envio de 10 em 10 ms durante três segundos.
        repeat(300) {
            val antes = cena.ligacao.enviadas.size
            cena.dar(Evento.Progresso(0, 0.4, 0.4, emptyList()))
            if (cena.ligacao.enviadas.size > antes) instantes += testScheduler.currentTime
            cena.passam(10)
        }
        val intervalos = instantes.zipWithNext { a, b -> b - a }
        assertTrue(intervalos.min() >= INTERVALO_MINIMO_ENTRE_PROGRESS_MS)
        for (inicio in instantes) assertTrue(instantes.count { it >= inicio && it < inicio + 1_000 } <= 15)
        // E saíram mesmo: pelo menos dez por segundo, como pede o enunciado.
        assertTrue(instantes.size >= 30)
        // A conclusão não fica à espera do intervalo: segue logo, com o último progress.
        val antes = cena.ligacao.enviadas.size
        cena.dar(Evento.MetaConcluida(0, listOf("e1"), 0.5, 0.8, instanteMs = testScheduler.currentTime, tsMs = 5L))
        assertEquals(antes + 2, cena.ligacao.enviadas.size)
    }

    @Test
    fun `encerrar fecha a ligacao com o fecho normal, para o circuito e nao deixa abrir mais nada`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.chega(CIRCUITO)
        cena.motor.encerrar()
        assertTrue(cena.ligacao.fechada)
        assertEquals("parar", cena.circuito.ordens.last())
        // Depois de encerrado, o motor já não trata eventos: nem pedidos, nem ligações novas.
        val pedidosAntes = cena.pedidos.feitos.size
        cena.dar(Evento.Sair)
        cena.dar(Evento.PedirEntrada("Ana", "XYZ99"))
        cena.passam(60_000)
        assertEquals(pedidosAntes, cena.pedidos.feitos.size)
        assertEquals(1, cena.ligacoes.size)
        // Chamado outra vez, ou sem ligação nenhuma, não faz mal.
        cena.motor.encerrar()
        Cena(this).motor.encerrar()
    }

    @Test
    fun `o prazo de entrada de uma ligacao que ja falhou nao conta contra a tentativa seguinte`() = runTest {
        val cena = Cena(this)
        cena.entrarNoLobby()
        cena.acontece(EventoLigacao.Falhou(null))
        cena.passam(1_000) // tentativa 1: abre a segunda ligação, com 15 s para dar sinal
        cena.passam(PRAZO_DE_ENTRADA_MS - 100)
        cena.acontece(EventoLigacao.Falhou(null)) // falha mesmo antes de o prazo acabar
        assertEquals(Religacao(2), cena.estado.salaAtual!!.religacao)
        // O prazo da ligação que falhou acabaria agora: não pode gastar a tentativa 2.
        cena.passam(200)
        assertEquals(Religacao(2), cena.estado.salaAtual!!.religacao)
        cena.passam(1_800) // dois segundos depois da falha, a tentativa 2 abre a terceira ligação
        assertEquals(3, cena.ligacoes.size)
        assertEquals(Religacao(2), cena.estado.salaAtual!!.religacao)
    }

    @Test
    fun `se o arranque for aceite mas a ronda nao comecar, o botao volta ao fim de cinco segundos`() = runTest {
        val cena = Cena(this)
        cena.dar(Evento.PedirCriacao("Ana", "basics", null))
        cena.acontece(EventoLigacao.Aberta)
        cena.chega(ESTADO_LOBBY)
        cena.dar(Evento.PedirArranque)
        assertTrue((cena.estado as EstadoJogo.NoLobby).aArrancar)
        cena.passam(PRAZO_DE_ARRANQUE_MS - 1)
        assertTrue((cena.estado as EstadoJogo.NoLobby).aArrancar)
        cena.passam(1)
        assertFalse((cena.estado as EstadoJogo.NoLobby).aArrancar)
    }
}
