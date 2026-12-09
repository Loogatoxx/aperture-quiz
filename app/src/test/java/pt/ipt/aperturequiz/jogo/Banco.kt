package pt.ipt.aperturequiz.jogo

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import pt.ipt.aperturequiz.Capturas
import pt.ipt.aperturequiz.rede.EventoLigacao
import pt.ipt.aperturequiz.rede.lerMensagem

/**
 * Banco de ensaio da máquina de estados: guarda o estado, aplica eventos e junta os efeitos pedidos.
 * Faz o papel do MotorJogo, sem rede nem relógio verdadeiros.
 */
class Banco(inicial: EstadoJogo = EstadoJogo.Inicio()) {
    var estado: EstadoJogo = inicial
        private set
    val efeitos = mutableListOf<Efeito>()
    var agoraMs = 0L

    /** Aplica um evento e devolve os efeitos que ele provocou. */
    fun dar(evento: Evento, quandoMs: Long = agoraMs): List<Efeito> {
        agoraMs = quandoMs
        val transicao = reduzir(estado, evento, quandoMs)
        estado = transicao.estado
        efeitos += transicao.efeitos
        return transicao.efeitos
    }

    fun daLigacao(evento: EventoLigacao, quandoMs: Long = agoraMs): List<Efeito> = dar(Evento.DaLigacao(evento), quandoMs)

    /** Entrega uma mensagem do servidor, em texto JSON, como se tivesse chegado pelo WebSocket. */
    fun receber(textoDaMensagem: String, quandoMs: Long = agoraMs): List<Efeito> =
        daLigacao(EventoLigacao.Recebida(lerMensagem(textoDaMensagem)), quandoMs)

    /** As mensagens que a aplicação enviou até agora, em texto. */
    val enviadas: List<String> get() = efeitos.filterIsInstance<Efeito.Enviar>().map { it.mensagem }

    inline fun <reified T : EstadoJogo> estadoComo(): T = estado as? T ?: error("esperava ${T::class.simpleName} e o estado é $estado")
}

/** Um passo de uma captura, do ponto de vista de um jogador. */
data class Passo(val ms: Long, val tipo: String, val t: String?, val texto: String?)

/** Os eventos de uma captura que dizem respeito a um jogador, por ordem. */
fun passosDe(captura: String, quem: String): List<Passo> =
    Capturas.eventos(captura)
        .filter { it["quem"]?.jsonPrimitive?.content == quem }
        .map { evento: JsonObject ->
            Passo(
                ms = evento.getValue("ms").jsonPrimitive.content.toLong(),
                tipo = evento.getValue("tipo").jsonPrimitive.content,
                t = evento["t"]?.jsonPrimitive?.takeIf { it.isString }?.content,
                texto = evento["mensagem"]?.toString(),
            )
        }
