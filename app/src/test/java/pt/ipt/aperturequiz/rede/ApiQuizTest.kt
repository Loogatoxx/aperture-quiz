package pt.ipt.aperturequiz.rede

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pt.ipt.aperturequiz.Capturas
import pt.ipt.aperturequiz.modelo.FaseSala
import pt.ipt.aperturequiz.modelo.Nivel
import pt.ipt.aperturequiz.modelo.Pontuacao
import java.util.concurrent.TimeUnit

/**
 * Os pedidos HTTP, contra um servidor de ensaio dentro do próprio teste (MockWebServer), que
 * responde com os corpos que o servidor real enviou (docs/capturas).
 */
class ApiQuizTest {
    private val servidor = MockWebServer()
    private lateinit var cliente: OkHttpClient
    private lateinit var api: ApiQuiz

    @Before
    fun preparar() {
        servidor.start()
        cliente = Servidor.novoCliente()
        api = ApiQuiz(cliente, servidor.url("/"))
    }

    @After
    fun arrumar() {
        cliente.dispatcher.executorService.shutdown()
        cliente.connectionPool.evictAll()
        runCatching { servidor.shutdown() }
    }

    private fun responder(estado: Int, corpo: String, tipo: String = "application/json") {
        servidor.enqueue(MockResponse().setResponseCode(estado).setHeader("Content-Type", tipo).setBody(corpo))
    }

    private fun corpoReal(captura: String, metodo: String, fimDoCaminho: String, indice: Int = 0): String =
        Capturas.respostas(captura, metodo, fimDoCaminho)[indice].second.toString()

    private fun <T> correr(bloco: suspend () -> T): T = runBlocking { withTimeout(10_000) { bloco() } }

    private fun pedidoFeito(): RecordedRequest = servidor.takeRequest(5, TimeUnit.SECONDS) ?: error("o pedido não chegou ao servidor")

    @Test
    fun `niveis le a resposta real e envia o cabecalho pedido pelo enunciado`() {
        responder(200, corpoReal("niveis", "GET", "/api/levels"))
        val resultado = correr { api.niveis() }
        assertEquals(Resultado.Sucesso(listOf(Nivel("basics", "Fundamentos", null, 3), Nivel("sensors", "Sensores", null, 3))), resultado)
        val pedido = pedidoFeito()
        assertEquals("GET", pedido.method)
        assertEquals("/api/levels", pedido.path)
        assertEquals("application/json", pedido.getHeader("Content-Type"))
        assertEquals(0L, pedido.bodySize)
    }

    @Test
    fun `niveis aceita a forma do enunciado e esconde os que nao estao publicados`() {
        responder(
            200,
            """[{"id":"geral_01","name":"Cultura Geral","description":"Perguntas de cultura","rounds_count":5},
                {"id":"rascunho","title":"Por publicar","status":"draft","rounds":2},
                {"title":"Sem id"},
                {"id":"","title":"Com o id vazio"},
                {"id":"   ","title":"Com o id em branco"},
                {"id":null,"title":"Com o id a null"},
                {"id":"so_id"},
                {"id":7,"title":"Com lista","rounds":[{},{}],"kind":"boss","status":"published"}]""",
        )
        assertEquals(
            Resultado.Sucesso(listOf(Nivel("geral_01", "Cultura Geral", "Perguntas de cultura", 5), Nivel("so_id", "so_id", null, null), Nivel("7", "Com lista", null, 2))),
            correr { api.niveis() },
        )
    }

    @Test
    fun `criar sala envia level_id e code e devolve o codigo da sala, com estado 200`() {
        responder(200, corpoReal("partida_basics", "POST", "/api/sessions"))
        assertEquals(Resultado.Sucesso("KB7R7"), correr { api.criarSala("basics", "  XYZ  ") })
        val pedido = pedidoFeito()
        assertEquals("POST", pedido.method)
        assertEquals("/api/sessions", pedido.path)
        assertEquals("application/json", pedido.getHeader("Content-Type"))
        assertEquals("""{"level_id":"basics","code":"XYZ"}""", pedido.body.readUtf8())
    }

    @Test
    fun `criar sala sem codigo de criacao so envia level_id, e aceita 201`() {
        responder(201, """{"code":"ABC12","level_id":"geral_01","mode":"test","status":"lobby","player_count":0,"max_players":30,"current_round":0}""")
        assertEquals(Resultado.Sucesso("ABC12"), correr { api.criarSala("geral_01", " ") })
        assertEquals("""{"level_id":"geral_01"}""", pedidoFeito().body.readUtf8())
    }

    @Test
    fun `codigo de criacao errado devolve a recusa com o estado 403`() {
        responder(403, """{"detail":"invalid creation code"}""")
        assertEquals(Resultado.Falha(FalhaHttp.Recusado(403, "invalid creation code")), correr { api.criarSala("basics", "errado") })
    }

    @Test
    fun `uma resposta de sucesso sem codigo de sala e ilegivel`() {
        responder(200, """{"status":"lobby"}""")
        assertEquals(Resultado.Falha(FalhaHttp.RespostaIlegivel), correr { api.criarSala("basics", null) })
        responder(200, "<html>não é JSON</html>", "text/html")
        assertEquals(Resultado.Falha(FalhaHttp.RespostaIlegivel), correr { api.criarSala("basics", null) })
    }

    @Test
    fun `sala le a resposta real em cada fase`() {
        responder(200, corpoReal("partida_basics", "GET", "/api/sessions/KB7R7", 0))
        val vazia = (correr { api.sala("KB7R7") } as Resultado.Sucesso).valor
        assertEquals(FaseSala.LOBBY, vazia.fase)
        assertEquals("KB7R7", vazia.codigo)
        assertEquals(40, vazia.lotacao)
        assertEquals(emptyList<Pontuacao>(), vazia.jogadores)
        assertEquals("/api/sessions/KB7R7", pedidoFeito().path)

        responder(200, corpoReal("partida_basics", "GET", "/api/sessions/KB7R7", 1))
        val noLobby = (correr { api.sala("KB7R7") } as Resultado.Sucesso).valor
        assertEquals(FaseSala.LOBBY, noLobby.fase)
        assertEquals(listOf(Pontuacao("Ana Teste", 0.0), Pontuacao("Zé Teste", 0.0)), noLobby.jogadores)

        responder(200, corpoReal("partida_basics", "GET", "/api/sessions/KB7R7", 2))
        val aJogar = (correr { api.sala("KB7R7") } as Resultado.Sucesso).valor
        assertEquals(FaseSala.A_JOGAR, aJogar.fase)
        assertEquals(listOf(Pontuacao("Ana Teste", 0.0), Pontuacao("Zé Teste", 0.0)), aJogar.jogadores)

        responder(200, corpoReal("partida_basics", "GET", "/api/sessions/KB7R7", 3))
        val terminada = (correr { api.sala("KB7R7") } as Resultado.Sucesso).valor
        assertEquals(FaseSala.TERMINADA, terminada.fase)
        assertEquals(listOf(Pontuacao("Ana Teste", 0.0), Pontuacao("Zé Teste", 20.0)), terminada.jogadores)
    }

    @Test
    fun `sala poe de parte um jogador mal formado e recusa uma resposta sem codigo`() {
        responder(200, """{"code":"ABC12","status":"lobby","players":[{"name":"Ana","score":1},"lixo",{"score":2},null,{"name":"Rui"}]}""")
        assertEquals(listOf(Pontuacao("Ana", 1.0), Pontuacao("Rui", 0.0)), (correr { api.sala("ABC12") } as Resultado.Sucesso).valor.jogadores)
        // O servidor diz que só `code` é obrigatório: sem ele, não é a resposta de uma sala.
        responder(200, "{}")
        assertEquals(Resultado.Falha(FalhaHttp.RespostaIlegivel), correr { api.sala("ABC12") })
        responder(200, """{"status":"lobby","players":[]}""")
        assertEquals(Resultado.Falha(FalhaHttp.RespostaIlegivel), correr { api.sala("ABC12") })
    }

    @Test
    fun `sala inexistente devolve a recusa com o estado 404`() {
        responder(404, """{"detail":"session not found"}""")
        assertEquals(Resultado.Falha(FalhaHttp.Recusado(404, "session not found")), correr { api.sala("ZZZZ9") })
    }

    @Test
    fun `arrancar faz um POST sem corpo e aceita a resposta real`() {
        responder(200, corpoReal("partida_basics", "POST", "/start"))
        assertEquals(Resultado.Sucesso(Unit), correr { api.arrancar("KB7R7") })
        val pedido = pedidoFeito()
        assertEquals("POST", pedido.method)
        assertEquals("/api/sessions/KB7R7/start", pedido.path)
        assertEquals("application/json", pedido.getHeader("Content-Type"))
        assertEquals(0L, pedido.bodySize)
    }

    @Test
    fun `arrancar aceita tambem a resposta do enunciado e comunica as recusas`() {
        responder(200, """{"ok": true, "status": "active"}""")
        assertEquals(Resultado.Sucesso(Unit), correr { api.arrancar("ABC12") })
        responder(409, """{"detail":"session already started"}""")
        assertEquals(Resultado.Falha(FalhaHttp.Recusado(409, "session already started")), correr { api.arrancar("ABC12") })
    }

    @Test
    fun `classificacao final na forma do enunciado`() {
        responder(200, """{"code":"ABC12","status":"finished","scores":[{"name":"Ana","score":140},{"name":"Bruno","score":90}]}""")
        val sala = (correr { api.classificacaoFinal("ABC12") } as Resultado.Sucesso).valor
        assertEquals(FaseSala.TERMINADA, sala.fase)
        assertEquals("ABC12", sala.codigo)
        assertEquals(listOf(Pontuacao("Ana", 140.0), Pontuacao("Bruno", 90.0)), sala.jogadores)
        assertEquals("/api/sessions/ABC12/results", pedidoFeito().path)
        assertEquals(1, servidor.requestCount)

        // Sem o campo status, o endereço dos resultados finais conta como jogo terminado.
        responder(200, """{"scores":[{"name":"Ana","score":1}]}""")
        assertEquals(FaseSala.TERMINADA, (correr { api.classificacaoFinal("ABC12") } as Resultado.Sucesso).valor.fase)
        // Uma resposta sem pontuações não serve: passa-se ao recurso.
        responder(200, """{"code":"ABC12","status":"finished","scores":[]}""")
        responder(200, """{"code":"ABC12","status":"active","players":[{"name":"Ana","score":3}]}""")
        val recurso = (correr { api.classificacaoFinal("ABC12") } as Resultado.Sucesso).valor
        assertEquals(FaseSala.A_JOGAR, recurso.fase)
        assertEquals(listOf(Pontuacao("Ana", 3.0)), recurso.jogadores)
    }

    @Test
    fun `classificacao final recorre a sala quando results responde 500, como no servidor real`() {
        val (estado, corpo) = Capturas.respostas("partida_basics", "GET", "/results").single()
        assertEquals(500, estado)
        responder(estado, corpo.toString().trim('"'), "text/plain; charset=utf-8")
        responder(200, corpoReal("partida_basics", "GET", "/api/sessions/KB7R7", 3))
        val sala = (correr { api.classificacaoFinal("KB7R7") } as Resultado.Sucesso).valor
        assertEquals(FaseSala.TERMINADA, sala.fase)
        assertEquals(listOf(Pontuacao("Ana Teste", 0.0), Pontuacao("Zé Teste", 20.0)), sala.jogadores)
        assertEquals("/api/sessions/KB7R7/results", pedidoFeito().path)
        assertEquals("/api/sessions/KB7R7", pedidoFeito().path)
        assertEquals(2, servidor.requestCount)
    }

    @Test
    fun `classificacao final falha de vez quando os dois enderecos falham, sem repetir pedidos`() {
        responder(500, "Internal Server Error", "text/plain")
        responder(404, """{"detail":"session not found"}""")
        assertEquals(Resultado.Falha(FalhaHttp.Recusado(404, "session not found")), correr { api.classificacaoFinal("KB7R7") })
        assertEquals(2, servidor.requestCount)
    }

    @Test
    fun `um erro sem corpo JSON nao tem detalhe`() {
        responder(500, "Internal Server Error", "text/plain")
        val falha = (correr { api.niveis() } as Resultado.Falha).falha as FalhaHttp.Recusado
        assertEquals(500, falha.estado)
        assertNull(falha.detalhe)
    }

    @Test
    fun `sem servidor a falha e de ligacao, sem excecoes`() {
        servidor.shutdown()
        assertEquals(Resultado.Falha(FalhaHttp.SemLigacao), correr { api.niveis() })
        assertEquals(Resultado.Falha(FalhaHttp.SemLigacao), correr { api.classificacaoFinal("KB7R7") })
    }

    @Test
    fun `um pedido que falha nao e repetido as escondidas`() {
        assertFalse(cliente.retryOnConnectionFailure)
        // A primeira ligação é cortada logo à entrada; se o pedido fosse repetido, a segunda resposta servia-o.
        servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        responder(200, "[]")
        assertEquals(Resultado.Falha(FalhaHttp.SemLigacao), correr { api.niveis() })
        assertEquals(1, servidor.requestCount)
    }

    @Test
    fun `classificacao final sem ligacao desiste logo, sem tentar o segundo endereco`() {
        servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        responder(200, corpoReal("partida_basics", "GET", "/api/sessions/KB7R7", 3))
        assertEquals(Resultado.Falha(FalhaHttp.SemLigacao), correr { api.classificacaoFinal("KB7R7") })
        assertEquals(1, servidor.requestCount)
    }

    @Test
    fun `cancelar quem espera cancela tambem o pedido em curso`() {
        // O servidor recebe o pedido e fica meio minuto sem responder.
        servidor.enqueue(MockResponse().setHeadersDelay(30, TimeUnit.SECONDS).setBody("[]"))
        runBlocking {
            withTimeout(10_000) {
                val aEspera = launch(Dispatchers.Default) { api.niveis() }
                pedidoFeito()
                assertEquals(1, cliente.dispatcher.runningCallsCount())
                aEspera.cancelAndJoin()
                assertTrue(aEspera.isCancelled)
                // O pedido deixa de estar em curso muito antes de o servidor responder.
                while (cliente.dispatcher.runningCallsCount() > 0) delay(20)
            }
        }
    }

    @Test
    fun `o codigo da sala e escapado no caminho`() {
        responder(404, "{}")
        correr { api.sala("a/b?c") }
        assertEquals("/api/sessions/a%2Fb%3Fc", pedidoFeito().path)
    }
}
