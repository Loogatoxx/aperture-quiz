package pt.ipt.aperturequiz

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/**
 * Acesso, nos testes, às mensagens reais gravadas na etapa E1 (pasta `docs/capturas/`). Os modelos
 * da aplicação são testados contra o que o servidor do docente enviou de facto.
 */
object Capturas {
    /** A pasta das capturas, procurada a partir da pasta onde os testes correm (o módulo `app`). */
    private val pasta: File by lazy {
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "docs/capturas") }
            .firstOrNull { it.isDirectory }
            ?: error("não encontrei docs/capturas a partir de ${File("").absolutePath}")
    }

    val nomes: List<String> by lazy { pasta.listFiles { f -> f.extension == "json" }!!.map { it.nameWithoutExtension }.sorted() }

    /** Todos os eventos de uma captura. */
    fun eventos(nome: String): List<JsonObject> =
        Json.parseToJsonElement(File(pasta, "$nome.json").readText()).jsonObject.getValue("eventos").jsonArray.map { it.jsonObject }

    /** As mensagens WebSocket recebidas numa captura, em texto, tal como chegaram do servidor. */
    fun recebidas(nome: String, tipo: String? = null, quem: String? = null): List<String> =
        eventos(nome)
            .filter { it["tipo"]?.jsonPrimitive?.content == "ws_recebido" && it["mensagem"] != null }
            .filter { tipo == null || it["t"]?.jsonPrimitive?.content == tipo }
            .filter { quem == null || it["quem"]?.jsonPrimitive?.content == quem }
            .map { it.getValue("mensagem").toString() }

    /** As mensagens WebSocket enviadas pelos jogadores simulados, em texto. */
    fun enviadas(nome: String, tipo: String): List<String> =
        eventos(nome)
            .filter { it["tipo"]?.jsonPrimitive?.content == "ws_enviado" && it["t"]?.jsonPrimitive?.content == tipo }
            .map { it.getValue("mensagem").toString() }

    /** Os corpos das respostas HTTP de uma captura cujo pedido corresponde ao método e ao fim do caminho. */
    fun respostas(nome: String, metodo: String, fimDoCaminho: String): List<Pair<Int, JsonElement>> =
        eventos(nome)
            .filter { it["tipo"]?.jsonPrimitive?.content == "http" }
            .filter {
                val pedido = it.getValue("pedido").jsonObject
                pedido.getValue("metodo").jsonPrimitive.content == metodo && pedido.getValue("caminho").jsonPrimitive.content.endsWith(fimDoCaminho)
            }
            .map {
                val resposta = it.getValue("resposta").jsonObject
                resposta.getValue("estado").jsonPrimitive.content.toInt() to resposta.getValue("corpo")
            }
}
