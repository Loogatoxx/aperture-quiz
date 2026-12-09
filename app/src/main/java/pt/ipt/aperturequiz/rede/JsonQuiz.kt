package pt.ipt.aperturequiz.rede

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement

/**
 * Configuração única do JSON da aplicação.
 *
 * - `ignoreUnknownKeys`: o enunciado exige que campos novos do servidor não partam a aplicação.
 * - `coerceInputValues`: um `null` num campo que tem valor por omissão passa a ser esse valor.
 * - `explicitNulls = false`: um campo que pode ser `null` e falte é lido como `null`, mesmo que
 *   quem o declarou se tenha esquecido de lhe dar esse valor por omissão.
 * - `isLenient`: aceita pequenas liberdades de formato (por exemplo, `"true"` entre aspas).
 */
val JsonQuiz: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    isLenient = true
}

/** O valor em bruto do elemento que está a ser lido, quando o formato é JSON. */
private fun Decoder.elemento(): JsonElement =
    (this as? JsonDecoder)?.decodeJsonElement() ?: throw SerializationException("só se sabe ler JSON")

/**
 * Número inteiro obrigatório, lido com tolerância: aceita `2`, `2.0` e `"2"`. Se faltar ou não for
 * um número, a leitura falha (é o caso de `round_idx`, sem o qual a mensagem não serve para nada).
 */
internal object InteiroTolerante : KSerializer<Int> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("InteiroTolerante", PrimitiveKind.INT)

    override fun deserialize(decoder: Decoder): Int {
        val elemento = decoder.elemento()
        return elemento.comoInteiro() ?: throw SerializationException("esperava um número inteiro e veio $elemento")
    }

    override fun serialize(encoder: Encoder, value: Int) = encoder.encodeInt(value)
}

/**
 * Identificador obrigatório, lido com tolerância: se vier como número ou booleano (`1`, `true`) é
 * lido como o texto correspondente, para poder ser devolvido ao servidor tal como veio. Um
 * identificador vazio ou só com espaços não identifica nada: a leitura falha, e quem o trazia
 * (uma opção de resposta, um nível) é posto de parte.
 */
internal object IdentificadorTolerante : KSerializer<String> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("IdentificadorTolerante", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String {
        val elemento = decoder.elemento()
        return elemento.comoTexto() ?: throw SerializationException("esperava um identificador e veio $elemento")
    }

    override fun serialize(encoder: Encoder, value: String) = encoder.encodeString(value)
}

/**
 * Lista lida com tolerância: um elemento que não se consiga ler é posto de parte, em vez de fazer
 * perder a lista inteira (e, com ela, a mensagem). Se o valor não for uma lista, fica vazia.
 */
internal class ListaTolerante<T>(private val deCadaElemento: KSerializer<T>) : KSerializer<List<T>> {
    private val normal = ListSerializer(deCadaElemento)
    override val descriptor: SerialDescriptor = normal.descriptor

    override fun deserialize(decoder: Decoder): List<T> {
        val json = decoder as? JsonDecoder ?: return normal.deserialize(decoder)
        val lista = json.decodeJsonElement() as? JsonArray ?: return emptyList()
        return lista.mapNotNull { elemento ->
            try {
                json.json.decodeFromJsonElement(deCadaElemento, elemento)
            } catch (_: IllegalArgumentException) {
                // Inclui `SerializationException`, que é um caso particular desta.
                null
            }
        }
    }

    override fun serialize(encoder: Encoder, value: List<T>) = normal.serialize(encoder, value)
}
