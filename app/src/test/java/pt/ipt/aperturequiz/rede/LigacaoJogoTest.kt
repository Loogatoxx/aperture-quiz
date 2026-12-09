package pt.ipt.aperturequiz.rede

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pt.ipt.aperturequiz.Capturas
import pt.ipt.aperturequiz.modelo.Pontuacao
import java.io.DataInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** A ligação WebSocket, contra um servidor de ensaio dentro do próprio teste (MockWebServer). */
class LigacaoJogoTest {
    private val servidor = MockWebServer()
    private val cliente = Servidor.novoCliente()

    @Before
    fun preparar() {
        servidor.start()
    }

    @After
    fun arrumar() {
        cliente.dispatcher.executorService.shutdown()
        runCatching { servidor.shutdown() }
    }

    /** O lado do servidor de uma ligação: guarda o que recebe e faz o que o teste mandar ao abrir. */
    private class LadoDoServidor(private val aoAbrir: (WebSocket) -> Unit, private val aoReceber: (WebSocket, String) -> Unit = { _, _ -> }) : WebSocketListener() {
        val recebidas = CopyOnWriteArrayList<String>()
        val fechos = CopyOnWriteArrayList<Int>()

        override fun onOpen(webSocket: WebSocket, response: Response) = aoAbrir(webSocket)

        override fun onMessage(webSocket: WebSocket, text: String) {
            recebidas += text
            aoReceber(webSocket, text)
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            fechos += code
            webSocket.close(code, null)
        }
    }

    private fun recolher(ligacao: LigacaoJogo): List<EventoLigacao> = runBlocking { withTimeout(10_000) { ligacao.eventos.toList() } }

    @Test
    fun `liga com o codigo na query string, entrega as mensagens por ordem e fecha com 1000`() {
        val lobby = Capturas.recebidas("partida_basics", "lobby").first()
        val estado = Capturas.recebidas("partida_basics", "state").first()
        lateinit var ligacao: LigacaoJogo
        val lado = LadoDoServidor(
            aoAbrir = { },
            aoReceber = { socket, texto ->
                // Como o servidor real: só responde depois do join, com lobby e depois state.
                if (texto == MensagensCliente.join("Ana Teste")) {
                    socket.send(lobby)
                    socket.send(estado)
                    socket.send("""{"t":"novidade","d":{}}""")
                    socket.send("lixo")
                }
            },
        )
        servidor.enqueue(MockResponse().withWebSocketUpgrade(lado))
        ligacao = LigacaoJogo(cliente, "KB7R7", servidor.url("/"))

        val eventos = mutableListOf<EventoLigacao>()
        runBlocking {
            withTimeout(10_000) {
                ligacao.eventos.collect { evento ->
                    eventos += evento
                    when {
                        evento is EventoLigacao.Aberta -> assertTrue(ligacao.enviar(MensagensCliente.join("Ana Teste")))
                        evento is EventoLigacao.Recebida && evento.mensagem is MensagemServidor.Ilegivel -> ligacao.fechar()
                    }
                }
            }
        }

        val pedido = servidor.takeRequest(5, TimeUnit.SECONDS)!!
        assertEquals("/ws/player?code=KB7R7", pedido.path)
        assertEquals("websocket", pedido.getHeader("Upgrade"))
        assertEquals(listOf("""{"t":"join","d":{"name":"Ana Teste"}}"""), lado.recebidas.toList())
        assertEquals(EventoLigacao.Aberta, eventos[0])
        assertEquals(MensagemServidor.Lobby(listOf(Pontuacao("Ana Teste", 0.0))), (eventos[1] as EventoLigacao.Recebida).mensagem)
        assertTrue((eventos[2] as EventoLigacao.Recebida).mensagem is MensagemServidor.Estado)
        assertEquals(MensagemServidor.Desconhecida("novidade"), (eventos[3] as EventoLigacao.Recebida).mensagem)
        assertTrue((eventos[4] as EventoLigacao.Recebida).mensagem is MensagemServidor.Ilegivel)
        // Uma mensagem desconhecida e uma ilegível não fecharam a ligação: foi a aplicação que saiu.
        assertEquals(EventoLigacao.Fechada(1000, ""), eventos[5])
        assertEquals(6, eventos.size)
        assertEquals(listOf(1000), lado.fechos.toList())
        assertFalse("depois de fechar já não se envia nada", ligacao.enviar(MensagensCliente.ping()))
    }

    @Test
    fun `sala inexistente com fecho 4004 depois de aceite`() {
        servidor.enqueue(MockResponse().withWebSocketUpgrade(LadoDoServidor(aoAbrir = { it.close(4004, "room not found") })))
        val eventos = recolher(LigacaoJogo(cliente, "ZZZZ9", servidor.url("/")))
        assertEquals(listOf(EventoLigacao.Aberta, EventoLigacao.Fechada(FECHO_SALA_INEXISTENTE, "room not found")), eventos)
    }

    @Test
    fun `ligacao recusada a entrada com um estado HTTP`() {
        servidor.enqueue(MockResponse().setResponseCode(403))
        assertEquals(listOf<EventoLigacao>(EventoLigacao.Falhou(403)), recolher(LigacaoJogo(cliente, "ZZZZ9", servidor.url("/"))))
    }

    @Test
    fun `servidor inacessivel`() {
        val endereco = servidor.url("/")
        servidor.shutdown()
        assertEquals(listOf<EventoLigacao>(EventoLigacao.Falhou(null)), recolher(LigacaoJogo(cliente, "KB7R7", endereco)))
    }

    @Test
    fun `quebra de rede a meio entrega Falhou depois das mensagens ja recebidas`() {
        val ronda = Capturas.recebidas("partida_basics", "round_start").first()
        servidor.enqueue(MockResponse().withWebSocketUpgrade(LadoDoServidor(aoAbrir = { it.send(ronda) })))
        val ligacao = LigacaoJogo(cliente, "KB7R7", servidor.url("/"))
        val eventos = mutableListOf<EventoLigacao>()
        runBlocking {
            withTimeout(10_000) {
                ligacao.eventos.collect { evento ->
                    eventos += evento
                    // Recebida a ronda, o servidor desaparece sem trama de fecho, como uma rede que cai.
                    if (evento is EventoLigacao.Recebida) servidor.shutdown()
                }
            }
        }
        assertEquals(EventoLigacao.Aberta, eventos[0])
        assertTrue((eventos[1] as EventoLigacao.Recebida).mensagem is MensagemServidor.InicioRonda)
        assertEquals(EventoLigacao.Falhou(null), eventos[2])
        assertEquals(3, eventos.size)
        assertFalse("numa ligação caída já não se envia nada", ligacao.enviar(MensagensCliente.ping()))
    }

    @Test
    fun `as posicoes dos outros jogadores ficam logo a entrada`() {
        val posicoes = Capturas.recebidas("partida_sensors", "circuit_state").first()
        val lobby = Capturas.recebidas("partida_sensors", "lobby").first()
        servidor.enqueue(
            MockResponse().withWebSocketUpgrade(
                LadoDoServidor(aoAbrir = {
                    it.send(posicoes)
                    it.send(lobby)
                    it.send(posicoes)
                    it.close(1000, null)
                }),
            ),
        )
        val eventos = recolher(LigacaoJogo(cliente, "896A2", servidor.url("/")))
        assertEquals(EventoLigacao.Aberta, eventos[0])
        assertTrue((eventos[1] as EventoLigacao.Recebida).mensagem is MensagemServidor.Lobby)
        assertEquals(EventoLigacao.Fechada(1000, ""), eventos[2])
        assertEquals(3, eventos.size)
    }

    @Test
    fun `cancelar larga a ligacao e o ultimo evento e Falhou`() {
        servidor.enqueue(MockResponse().withWebSocketUpgrade(LadoDoServidor(aoAbrir = { })))
        val ligacao = LigacaoJogo(cliente, "KB7R7", servidor.url("/"))
        val eventos = mutableListOf<EventoLigacao>()
        runBlocking {
            withTimeout(10_000) {
                ligacao.eventos.collect { evento ->
                    eventos += evento
                    if (evento is EventoLigacao.Aberta) ligacao.cancelar()
                }
            }
        }
        assertEquals(listOf(EventoLigacao.Aberta, EventoLigacao.Falhou(null)), eventos)
        assertFalse(ligacao.enviar(MensagensCliente.ping()))
        // Cancelar outra vez, ou fechar depois de cancelar, não faz mal nenhum.
        ligacao.cancelar()
        ligacao.fechar()
    }

    @Test
    fun `fecho do servidor sem codigo e um fecho limpo, confirmado com 1000`() {
        // O MockWebServer não sabe enviar uma trama de fecho sem código (é o OkHttp que a monta), por
        // isso este teste faz de servidor à mão: aceita a ligação, fecha sem código e lê a confirmação.
        val confirmacao = CompletableFuture<Int>()
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { escuta ->
            thread(name = "servidor-cru") {
                try {
                    escuta.accept().use { socket ->
                        val entrada = DataInputStream(socket.getInputStream())
                        val saida = socket.getOutputStream()
                        // Aperto de mão do WebSocket (RFC 6455, secção 4.2.2).
                        var chave = ""
                        while (true) {
                            @Suppress("DEPRECATION")
                            val linha = entrada.readLine() ?: break
                            if (linha.isEmpty()) break
                            if (linha.startsWith("Sec-WebSocket-Key:", ignoreCase = true)) chave = linha.substringAfter(":").trim()
                        }
                        val aceite = Base64.getEncoder().encodeToString(
                            MessageDigest.getInstance("SHA-1").digest((chave + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray()),
                        )
                        saida.write("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: $aceite\r\n\r\n".toByteArray())
                        // Trama de fecho sem conteúdo: 0x88 (fim + fecho), comprimento 0.
                        saida.write(byteArrayOf(0x88.toByte(), 0x00))
                        saida.flush()
                        // A confirmação do cliente: 0x88, comprimento com a marca de máscara, 4 bytes de máscara, conteúdo.
                        val primeiro = entrada.readUnsignedByte()
                        val comprimento = entrada.readUnsignedByte() and 0x7F
                        val mascara = ByteArray(4).also { entrada.readFully(it) }
                        val conteudo = ByteArray(comprimento).also { entrada.readFully(it) }
                        for (i in conteudo.indices) conteudo[i] = (conteudo[i].toInt() xor mascara[i % 4].toInt()).toByte()
                        check(primeiro == 0x88) { "esperava uma trama de fecho e veio $primeiro" }
                        confirmacao.complete(((conteudo[0].toInt() and 0xFF) shl 8) or (conteudo[1].toInt() and 0xFF))
                    }
                } catch (erro: Exception) {
                    confirmacao.completeExceptionally(erro)
                }
            }
            val eventos = recolher(LigacaoJogo(cliente, "KB7R7", "http://127.0.0.1:${escuta.localPort}/".toHttpUrl()))
            // 1005 é o código com que o OkHttp assinala «fecho sem código». Não é uma falha.
            assertEquals(listOf(EventoLigacao.Aberta, EventoLigacao.Fechada(1005, "")), eventos)
            assertEquals(1000, confirmacao.get(5, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `o codigo da sala e escapado na query string`() {
        servidor.enqueue(MockResponse().setResponseCode(404))
        recolher(LigacaoJogo(cliente, "a b&c", servidor.url("/")))
        assertEquals("/ws/player?code=a%20b%26c", servidor.takeRequest(5, TimeUnit.SECONDS)!!.path)
    }
}
