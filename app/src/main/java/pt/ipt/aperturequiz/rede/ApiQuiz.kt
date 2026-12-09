package pt.ipt.aperturequiz.rede

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import pt.ipt.aperturequiz.modelo.InfoSala
import pt.ipt.aperturequiz.modelo.Nivel
import java.io.IOException
import java.util.concurrent.RejectedExecutionException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** O que pode correr mal num pedido HTTP. */
sealed interface FalhaHttp {
    /** Não houve resposta: sem rede, servidor inacessível ou prazo esgotado. */
    data object SemLigacao : FalhaHttp

    /** O servidor respondeu com um estado de erro. `detalhe` é o texto que ele enviou, se enviou. */
    data class Recusado(val estado: Int, val detalhe: String?) : FalhaHttp

    /** O servidor respondeu com sucesso, mas o corpo não tem o que era preciso. */
    data object RespostaIlegivel : FalhaHttp
}

/** Resultado de um pedido: ou o valor pedido, ou a razão da falha. Nunca uma exceção. */
sealed interface Resultado<out T> {
    data class Sucesso<T>(val valor: T) : Resultado<T>
    data class Falha(val falha: FalhaHttp) : Resultado<Nothing>
}

/**
 * Os pedidos HTTP de que a aplicação precisa. É uma interface (uma lista de funções sem o código
 * delas) para o jogo poder ser testado com respostas de ensaio, sem rede; a versão verdadeira é
 * [ApiQuiz].
 */
interface PedidosQuiz {
    /** Os níveis com que se pode criar uma sala de teste. */
    suspend fun niveis(): Resultado<List<Nivel>>

    /** Cria uma sala de teste e devolve o código dela. */
    suspend fun criarSala(idDoNivel: String, codigoDeCriacao: String?): Resultado<String>

    /** Fase da sala e jogadores. */
    suspend fun sala(codigo: String): Resultado<InfoSala>

    /** Arranca o jogo. */
    suspend fun arrancar(codigo: String): Resultado<Unit>

    /** A classificação de uma sala, para quando a ligação cai no fim da partida. */
    suspend fun classificacaoFinal(codigo: String): Resultado<InfoSala>
}

/**
 * Os pedidos HTTP ao servidor do Quiz Arena.
 *
 * Todas as funções são `suspend`: quem as chama fica à espera sem bloquear nenhuma thread, e a rede
 * corre nas threads do OkHttp, nunca na thread principal. Todos os pedidos levam o cabeçalho
 * `Content-Type: application/json`, como pede o enunciado.
 */
class ApiQuiz(
    private val cliente: OkHttpClient,
    private val base: HttpUrl = Servidor.endereco,
) : PedidosQuiz {
    /** `GET /api/levels`: os níveis com que se pode criar uma sala de teste. */
    override suspend fun niveis(): Resultado<List<Nivel>> = pedir("GET", "levels") { corpo ->
        val lista = JsonQuiz.parseToJsonElement(corpo) as? JsonArray ?: return@pedir null
        JsonQuiz.decodeFromJsonElement(ListaTolerante(NivelDto.serializer()), lista).mapNotNull { it.paraNivel() }
    }

    /**
     * `POST /api/sessions`: cria uma sala de teste e devolve o código dela (5 caracteres).
     * O código de criação só é enviado se o jogador o tiver escrito.
     */
    override suspend fun criarSala(idDoNivel: String, codigoDeCriacao: String?): Resultado<String> {
        val pedido = buildJsonObject {
            put("level_id", idDoNivel)
            if (!codigoDeCriacao.isNullOrBlank()) put("code", codigoDeCriacao.trim())
        }
        return pedir("POST", "sessions", corpo = pedido.toString()) { corpo ->
            JsonQuiz.decodeFromString(SalaDto.serializer(), corpo).code.comoTexto()
        }
    }

    /** `GET /api/sessions/{code}`: fase da sala e jogadores. Uma resposta sem `code` não é uma sala. */
    override suspend fun sala(codigo: String): Resultado<InfoSala> = pedir("GET", "sessions", codigo) { corpo ->
        JsonQuiz.decodeFromString(SalaDto.serializer(), corpo).paraInfoSala().takeIf { it.codigo != null }
    }

    /** `POST /api/sessions/{code}/start`: arranca o jogo. Qualquer resposta 2xx é sucesso. */
    override suspend fun arrancar(codigo: String): Resultado<Unit> = pedir("POST", "sessions", codigo, "start", corpo = "") { }

    /**
     * A classificação de uma sala, para quando a ligação cai no fim da partida. Quem a usa tem de
     * confirmar, pela fase devolvida, que o jogo acabou mesmo.
     *
     * Pede-a primeiro a `GET /api/sessions/{code}/results`, como manda o enunciado. No servidor real
     * esse endereço respondia 500 (docs/protocolo.md, secção 4.5); se falhar, pede a sala inteira.
     * Essa lista só tem quem está na sala nesse instante e não vem ordenada: não substitui um pódio
     * já recebido. Uma tentativa a cada endereço, sem repetições; se a primeira falhar por não
     * haver ligação, não vale a pena fazer a segunda.
     */
    override suspend fun classificacaoFinal(codigo: String): Resultado<InfoSala> {
        val direta = pedir("GET", "sessions", codigo, "results") { corpo ->
            JsonQuiz.decodeFromString(ResultadosDto.serializer(), corpo).paraInfoSala()
        }
        val semLigacao = direta is Resultado.Falha && direta.falha == FalhaHttp.SemLigacao
        return if (direta is Resultado.Sucesso || semLigacao) direta else sala(codigo)
    }

    /**
     * Faz um pedido a `/api/<segmentos>` e converte o corpo da resposta com `ler`.
     * `ler` devolve `null` (ou lança um erro de leitura) quando o corpo não serve.
     */
    private suspend fun <T : Any> pedir(metodo: String, vararg segmentos: String, corpo: String? = null, ler: (String) -> T?): Resultado<T> {
        val url = base.newBuilder().addPathSegment("api").apply { segmentos.forEach { addPathSegment(it) } }.build()
        // O corpo vai em bytes para o cabeçalho ficar exatamente «application/json» (com um texto,
        // o OkHttp acrescentaria «; charset=utf-8»). Nos GET não há corpo, só o cabeçalho.
        val pedido = Request.Builder()
            .url(url)
            .header("Content-Type", TIPO_JSON)
            .method(metodo, corpo?.toByteArray(Charsets.UTF_8)?.toRequestBody(TIPO_JSON.toMediaType()))
            .build()
        val resposta = try {
            cliente.newCall(pedido).aguardar()
        } catch (erro: IOException) {
            return Resultado.Falha(FalhaHttp.SemLigacao)
        }
        return withContext(Dispatchers.Default) {
            if (resposta.estado !in 200..299) {
                Resultado.Falha(FalhaHttp.Recusado(resposta.estado, detalheDoErro(resposta.corpo)))
            } else {
                val valor = try {
                    ler(resposta.corpo)
                } catch (erro: IllegalArgumentException) {
                    // Inclui `SerializationException`, que é um caso particular desta.
                    null
                }
                if (valor != null) Resultado.Sucesso(valor) else Resultado.Falha(FalhaHttp.RespostaIlegivel)
            }
        }
    }

    private class RespostaHttp(val estado: Int, val corpo: String)

    /** Corre `tarefa` numa thread do OkHttp. Se o cliente já tiver sido encerrado, não há nada a cancelar. */
    private fun foraDaThreadAtual(tarefa: () -> Unit) {
        try {
            cliente.dispatcher.executorService.execute(tarefa)
        } catch (erro: RejectedExecutionException) {
            // O cliente foi encerrado: os pedidos dele já acabaram.
        }
    }

    /**
     * Espera pela resposta sem bloquear. Cancelar quem espera cancela também o pedido. O
     * cancelamento fecha a ligação de rede; para nunca o fazer na thread de quem cancela (que pode
     * ser a principal), é entregue às threads do OkHttp.
     */
    private suspend fun Call.aguardar(): RespostaHttp = suspendCancellableCoroutine { continuacao ->
        continuacao.invokeOnCancellation { foraDaThreadAtual { cancel() } }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuacao.isActive) continuacao.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                // O corpo lê-se aqui, numa thread do OkHttp: ler da rede na thread principal é proibido.
                val lida = try {
                    response.use { RespostaHttp(it.code, it.peekBody(TAMANHO_MAXIMO).string()) }
                } catch (erro: IOException) {
                    if (continuacao.isActive) continuacao.resumeWithException(erro)
                    return
                }
                if (continuacao.isActive) continuacao.resume(lida)
            }
        })
    }

    private companion object {
        const val TIPO_JSON = "application/json"

        /** As respostas do servidor têm centenas de bytes; um megabyte é uma folga enorme. */
        const val TAMANHO_MAXIMO = 1024L * 1024L

        /** O texto de `{"detail": "..."}`, quando o servidor explica o erro dessa forma. */
        fun detalheDoErro(corpo: String): String? = try {
            (JsonQuiz.parseToJsonElement(corpo) as? JsonObject)?.get("detail").comoTexto()
        } catch (erro: IllegalArgumentException) {
            null
        }
    }
}
