package pt.ipt.aperturequiz.jogo

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ipt.aperturequiz.Capturas
import pt.ipt.aperturequiz.modelo.DesafioEscolha
import pt.ipt.aperturequiz.modelo.Pontuacao
import pt.ipt.aperturequiz.rede.ApiQuiz
import pt.ipt.aperturequiz.rede.LigacaoJogo
import pt.ipt.aperturequiz.rede.Servidor
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

/**
 * Uma partida inteira com as peças verdadeiras (motor, pedidos HTTP, ligação WebSocket) contra um
 * servidor de ensaio dentro do próprio teste, que responde com as mensagens reais de docs/capturas.
 * É o mais perto de um telemóvel a jogar que se consegue sem telemóvel.
 */
class PartidaDePontaAPontaTest {
    private val servidor = MockWebServer()
    private val cliente = Servidor.novoCliente()
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var motor: MotorJogo? = null

    @After
    fun arrumar() {
        // Se o teste falhar a meio, a ligação não fica aberta.
        motor?.encerrar()
        ambito.cancel()
        cliente.dispatcher.executorService.shutdown()
        cliente.connectionPool.evictAll()
        runCatching { servidor.shutdown() }
    }

    private fun real(tipo: String) = Capturas.recebidas("partida_basics", tipo, quem = "A").first()

    @Test
    fun `da criacao da sala a saida do podio`() {
        val recebidasPeloServidor = CopyOnWriteArrayList<String>()
        val fechos = CopyOnWriteArrayList<Int>()
        val pedidosHttp = CopyOnWriteArrayList<RecordedRequest>()
        val socketDoJogador = CompletableFuture<WebSocket>()

        val ladoDoServidor = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                socketDoJogador.complete(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                recebidasPeloServidor += text
                when {
                    // Como o servidor real: depois do join, lobby e a seguir state.
                    text.contains("\"join\"") -> listOf("lobby", "state").forEach { webSocket.send(real(it)) }
                    // Para o teste ser curto, a ronda acaba logo que chega a resposta e o jogo acaba a seguir.
                    text.contains("\"answer\"") -> listOf("answer_ack", "answer_count", "round_end", "game_over").forEach { webSocket.send(real(it)) }
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                fechos += code
                webSocket.close(code, null)
            }
        }
        servidor.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                pedidosHttp += request
                val caminho = request.path.orEmpty()
                return when {
                    request.method == "POST" && caminho == "/api/sessions" ->
                        MockResponse().setBody(Capturas.respostas("partida_basics", "POST", "/api/sessions").first().second.toString())
                    caminho.startsWith("/ws/player") -> MockResponse().withWebSocketUpgrade(ladoDoServidor)
                    request.method == "POST" && caminho.endsWith("/start") -> {
                        // No servidor real, round_start chega com a resposta HTTP ou um instante antes.
                        socketDoJogador.get(5, TimeUnit.SECONDS).send(real("round_start"))
                        MockResponse().setBody(Capturas.respostas("partida_basics", "POST", "/start").first().second.toString())
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        servidor.start()
        val base = servidor.url("/")
        val motor = MotorJogo(ambito, ApiQuiz(cliente, base), { codigo -> LigacaoJogo(cliente, codigo, base) }, { System.nanoTime() / 1_000_000 })
        this.motor = motor

        runBlocking {
            withTimeout(20_000) {
                motor.enviar(Evento.PedirCriacao("Ana Teste", "basics", "codigo-de-ensaio"))
                val lobby = motor.estado.first { it is EstadoJogo.NoLobby } as EstadoJogo.NoLobby
                assertEquals(Sessao("KB7R7", "Ana Teste", criador = true), lobby.sala.sessao)
                assertEquals(listOf("Ana Teste"), lobby.sala.jogadores)

                motor.enviar(Evento.PedirArranque)
                val emRonda = motor.estado.first { it is EstadoJogo.EmRonda } as EstadoJogo.EmRonda
                assertEquals(0, emRonda.ronda.indice)
                assertEquals(3, emRonda.ronda.total)
                assertEquals(listOf("a", "b", "c"), (emRonda.ronda.desafio as DesafioEscolha).opcoes.map { it.id })

                motor.enviar(Evento.EscolherOpcao("a"))
                motor.enviar(Evento.EscolherOpcao("b")) // um segundo toque, que não pode chegar ao servidor
                val podio = motor.estado.first { it is EstadoJogo.Podio } as EstadoJogo.Podio
                assertEquals(OrigemDoPodio.FIM_DO_JOGO, podio.origem)
                assertEquals(listOf(Pontuacao("Zé Teste", 20.0), Pontuacao("Ana Teste", 0.0)), podio.classificacao)

                motor.enviar(Evento.Sair)
                motor.estado.first { it is EstadoJogo.Inicio }
                while (fechos.isEmpty()) delay(20)
            }
        }

        // O que o servidor viu deste jogador: um join, uma resposta e um fecho normal.
        assertEquals(listOf("""{"t":"join","d":{"name":"Ana Teste"}}""", """{"t":"answer","d":{"answer":"a"}}"""), recebidasPeloServidor.toList())
        assertEquals(listOf(1000), fechos.toList())

        val (criacao, ligacao, arranque) = pedidosHttp.toList()
        assertEquals("POST /api/sessions", "${criacao.method} ${criacao.path}")
        assertEquals("""{"level_id":"basics","code":"codigo-de-ensaio"}""", criacao.body.readUtf8())
        assertEquals("application/json", criacao.getHeader("Content-Type"))
        // O código da sala vai na query string, nunca no caminho.
        assertEquals("/ws/player?code=KB7R7", ligacao.path)
        assertEquals("POST /api/sessions/KB7R7/start", "${arranque.method} ${arranque.path}")
        assertEquals("application/json", arranque.getHeader("Content-Type"))
        assertEquals(3, pedidosHttp.size)
        assertTrue(servidor.requestCount == 3)
    }
}
