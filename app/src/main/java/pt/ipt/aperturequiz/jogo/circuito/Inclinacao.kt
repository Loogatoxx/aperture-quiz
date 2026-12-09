package pt.ipt.aperturequiz.jogo.circuito

import kotlin.math.exp

/** De onde vêm as leituras do acelerómetro. No telemóvel é o sensor; nos testes, uma lista de valores. */
interface FonteDeInclinacao {
    /** `false` se o telemóvel não tiver acelerómetro. */
    val disponivel: Boolean

    /** Começa a entregar leituras: os valores `x` e `y` do acelerómetro, em m/s², tal como o Android os dá. */
    fun ligar(aoLer: (x: Float, y: Float) -> Unit)

    /** Deixa de entregar leituras (e de gastar bateria). */
    fun desligar()
}

/**
 * Guarda a inclinação mais recente, já nos eixos do ecrã e sem o tremor das leituras.
 *
 * O telemóvel faz de tabuleiro: deitado e direito, a esfera fica parada; inclinado, a esfera rola
 * para o lado que desce. O ecrã está bloqueado na vertical, por isso os eixos do sensor são sempre
 * os do ecrã:
 *  - `x` do sensor é positivo quando o lado esquerdo desce: a esfera vai para a esquerda (−x do ecrã);
 *  - `y` do sensor é positivo quando o fundo do telemóvel desce: a esfera vai para baixo (+y do ecrã).
 *
 * Isto vale para telemóveis, cuja posição natural é a vertical. Num tablet cuja posição natural
 * seja a horizontal, os eixos do sensor vêm rodados em relação a um ecrã bloqueado na vertical; a
 * aplicação é para telemóveis e não trata esse caso.
 *
 * As leituras chegam numa thread e a simulação lê-as noutra, por isso os métodos são sincronizados.
 * Nada disto sai do telemóvel: ao servidor só vai a posição da esfera.
 */
class Inclinacao {
    private var x = 0.0
    private var y = 0.0
    private var ultimaLeituraMs: Long? = null

    /** Recebe uma leitura do acelerómetro e junta-a, suavizada, às anteriores. */
    @Synchronized
    fun ler(sensorX: Float, sensorY: Float, instanteMs: Long) {
        // Uma leitura que não seja um número estragaria a média para sempre: fica de fora.
        if (!sensorX.isFinite() || !sensorY.isFinite()) return
        val novoX = -sensorX.toDouble()
        val novoY = sensorY.toDouble()
        val anterior = ultimaLeituraMs
        if (anterior == null || instanteMs - anterior > VALIDADE_DA_LEITURA_MS) {
            // Primeira leitura (ou a primeira depois de uma pausa): não há nada para suavizar.
            x = novoX
            y = novoY
        } else {
            // Média móvel: cada leitura puxa o valor guardado um pouco para si. Tira o tremor sem
            // atrasar a resposta de forma que se note (a constante de tempo é de 60 ms).
            val peso = 1.0 - exp(-(instanteMs - anterior).coerceAtLeast(0) / SUAVIZACAO_DA_LEITURA_MS)
            x += (novoX - x) * peso
            y += (novoY - y) * peso
        }
        ultimaLeituraMs = instanteMs
    }

    /**
     * A inclinação neste instante, em m/s², nos eixos do ecrã. Se o sensor se calou (a aplicação foi
     * para segundo plano, por exemplo), é zero: a esfera não continua a acelerar com uma leitura velha.
     */
    @Synchronized
    fun atual(agoraMs: Long): Pair<Double, Double> {
        val ultima = ultimaLeituraMs ?: return 0.0 to 0.0
        return if (agoraMs - ultima > VALIDADE_DA_LEITURA_MS) 0.0 to 0.0 else x to y
    }

    @Synchronized
    fun esquecer() {
        x = 0.0
        y = 0.0
        ultimaLeituraMs = null
    }

}

/** Uma leitura do sensor com mais do que isto (milissegundos) já não diz como o telemóvel está. */
const val VALIDADE_DA_LEITURA_MS: Long = 300

/** Constante de tempo da suavização das leituras, em milissegundos. */
const val SUAVIZACAO_DA_LEITURA_MS: Double = 60.0
