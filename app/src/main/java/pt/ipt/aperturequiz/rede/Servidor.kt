package pt.ipt.aperturequiz.rede

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Onde está o servidor do Quiz Arena e como a aplicação fala com ele. */
object Servidor {
    /** Endereço oficial dado no enunciado. O servidor só fala HTTP e WebSocket sem cifra. */
    const val ENDERECO: String = "http://quiz-arena.pmonteiro.ovh"

    val endereco: HttpUrl get() = ENDERECO.toHttpUrl()

    /**
     * Cliente HTTP partilhado por toda a aplicação (pedidos e WebSocket).
     *
     * - Prazos curtos: num jogo em direto, esperar muito por uma resposta é pior do que avisar.
     * - Sem repetições automáticas: um pedido que falha é comunicado a quem o fez (o enunciado
     *   proíbe retentativas sem fim, e repetir às escondidas a criação de uma sala criaria duas).
     * - Sinal de vida de 15 em 15 segundos no WebSocket (um ping do protocolo, a que o servidor
     *   responde sozinho): se a rede cair sem aviso, a aplicação dá por isso em 15 a 30 segundos,
     *   em vez de ficar para sempre à espera de mensagens que já não chegam. O intervalo é largo
     *   de propósito: se a resposta a um ping demorar mais do que ele, é a própria aplicação que
     *   corta a ligação, e quem perde a ligação perde os pontos. Uma rede sem fios cheia pode
     *   parar uns segundos e recuperar; não se deita fora uma partida por isso. Os prazos de
     *   leitura e de chamada só contam para os pedidos HTTP e para a abertura do WebSocket; uma
     *   ligação aberta pode ficar calada o tempo que for preciso.
     */
    fun novoCliente(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()
}
