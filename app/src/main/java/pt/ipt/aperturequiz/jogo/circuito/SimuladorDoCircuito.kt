package pt.ipt.aperturequiz.jogo.circuito

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pt.ipt.aperturequiz.jogo.Circuito
import pt.ipt.aperturequiz.jogo.Evento
import pt.ipt.aperturequiz.jogo.MARGEM_FINAL_DO_PROGRESS_MS
import pt.ipt.aperturequiz.jogo.RondaEmCurso
import pt.ipt.aperturequiz.modelo.DesafioCircuito

/** O que o ecrã precisa para desenhar o circuito num dado instante. */
data class QuadroDoCircuito(
    val indiceDaRonda: Int,
    val desafio: DesafioCircuito,
    val esfera: Esfera,
    val percurso: Percurso,
)

/** De quanto em quanto tempo a simulação dá um passo: cerca de 60 vezes por segundo. */
const val PASSO_DA_SIMULACAO_MS: Long = 16

/** Intervalo entre dois `progress`: 80 ms são 12,5 por segundo, a meio dos 10 a 15 que o enunciado pede. */
const val PERIODO_DO_PROGRESS_MS: Long = 80

/** Nunca menos do que isto entre dois `progress`, mesmo depois de um atraso: fica sempre abaixo de 15 por segundo. */
const val INTERVALO_MINIMO_DO_PROGRESS_MS: Long = 69

/**
 * Joga o Circuito de Energia: lê a inclinação do telemóvel, move a esfera, aplica as regras do
 * percurso e conta ao jogo o que vai acontecendo.
 *
 * Do acelerómetro só sai daqui a posição da esfera: as leituras do sensor nunca são enviadas a
 * ninguém. O que segue para o servidor é decidido pelo jogo (`jogo/Redutor.kt`), a partir destes
 * eventos: a posição 12,5 vezes por segundo, os nós à medida que se ativam e a conclusão, uma vez.
 *
 * `iniciar`, `parar`, `pausar` e `retomar` podem ser chamados de threads diferentes, e a simulação
 * corre numa corrotina à parte: por isso estão sincronizados, e cada simulação tem um número. O que
 * uma simulação antiga ainda tente publicar depois de ser substituída é posto de parte.
 *
 * @param ambito onde corre a simulação.
 * @param relogio relógio monotónico, em milissegundos (o mesmo que o jogo usa).
 * @param horaDoSistema hora do relógio de parede, em milissegundos (só para o campo `ts` do resultado).
 * @param entregar entrega um evento ao jogo.
 */
class SimuladorDoCircuito(
    private val ambito: CoroutineScope,
    private val fonte: FonteDeInclinacao,
    private val relogio: () -> Long,
    private val horaDoSistema: () -> Long,
    private val entregar: (Evento) -> Unit,
) : Circuito {
    private val quadroAtual = MutableStateFlow<QuadroDoCircuito?>(null)

    /** O estado do circuito, para o ecrã desenhar. Fica com o último quadro até começar outro circuito. */
    val quadro: StateFlow<QuadroDoCircuito?> = quadroAtual.asStateFlow()

    private val inclinacao = Inclinacao()

    // Tudo isto só se mexe dentro de métodos sincronizados.
    private var simulacao: Job? = null
    private var numero = 0
    private var emPausa = false

    @Synchronized
    override fun iniciar(ronda: RondaEmCurso) {
        pararSimulacao()
        val desafio = ronda.desafio as? DesafioCircuito ?: return
        // Sem acelerómetro não há como jogar: não se simula nem se envia nada.
        if (!fonte.disponivel) return
        val meuNumero = numero
        inclinacao.esquecer()
        quadroAtual.value = QuadroDoCircuito(ronda.indice, desafio, Esfera(), Percurso())
        if (!emPausa) ligarSensor()
        val nova = ambito.launch { simular(meuNumero, ronda.indice, desafio, ronda.prazoMs) }
        if (!nova.isActive) {
            // O sítio onde a simulação devia correr já fechou: não fica nada ligado.
            fonte.desligar()
            return
        }
        simulacao = nova
        // Quando a simulação acaba, seja como for (concluiu, foi cancelada, o âmbito fechou), o
        // sensor é desligado, a não ser que entretanto já tenha começado outra.
        nova.invokeOnCompletion { aoAcabar(meuNumero) }
    }

    @Synchronized
    override fun parar() = pararSimulacao()

    /**
     * A aplicação deixou de estar à vista: larga o sensor e a esfera fica onde está. Sem isto, um
     * telemóvel guardado no bolso continuava a jogar sozinho.
     */
    @Synchronized
    fun pausar() {
        emPausa = true
        fonte.desligar()
        inclinacao.esquecer()
    }

    /** A aplicação voltou a estar à vista: se houver um circuito a decorrer, retoma-o. */
    @Synchronized
    fun retomar() {
        emPausa = false
        if (simulacao?.isActive == true) ligarSensor()
    }

    private fun ligarSensor() {
        fonte.ligar { x, y -> inclinacao.ler(x, y, relogio()) }
    }

    private fun pararSimulacao() {
        numero += 1 // o que a simulação antiga ainda tente publicar deixa de contar
        simulacao?.cancel()
        simulacao = null
        fonte.desligar()
    }

    @Synchronized
    private fun aoAcabar(meuNumero: Int) {
        if (meuNumero == numero) {
            simulacao = null
            fonte.desligar()
        }
    }

    /** Publica um quadro e entrega eventos, mas só se esta simulação ainda for a atual. */
    @Synchronized
    private fun publicar(meuNumero: Int, quadro: QuadroDoCircuito, eventos: List<Evento>): Boolean {
        if (meuNumero != numero) return false
        quadroAtual.value = quadro
        eventos.forEach(entregar)
        return true
    }

    @Synchronized
    private fun parada(): Boolean = emPausa

    private suspend fun simular(meuNumero: Int, indiceDaRonda: Int, desafio: DesafioCircuito, prazoMs: Long?) {
        var esfera = Esfera()
        var percurso = Percurso()
        var anterior = relogio()
        var proximoEnvio = anterior + PERIODO_DO_PROGRESS_MS

        while (true) {
            delay(PASSO_DA_SIMULACAO_MS)
            val agora = relogio()
            // O tempo que passou de verdade (o `delay` nunca é exato), limitado para a esfera não
            // dar um salto se a aplicação tiver estado parada.
            val dtMs = (agora - anterior).coerceIn(0, (Movimento.PASSO_MAXIMO_S * 1000).toLong())
            anterior = agora
            // Com a aplicação fora de vista o tempo não conta: nem a esfera anda, nem a permanência soma.
            if (parada()) continue

            val (inclinacaoX, inclinacaoY) = inclinacao.atual(agora)
            esfera = esfera.avancar(inclinacaoX, inclinacaoY, dtMs / 1000.0)
            val nosAntes = percurso.ativos.size
            percurso = percurso.avancar(desafio, esfera, dtMs.toDouble())

            val eventos = buildList {
                if (percurso.ativos.size != nosAntes) add(Evento.NosAtivados(indiceDaRonda, percurso.ativos))
                if (percurso.concluido) {
                    // Segue logo, com o instante exato: esperar aqui podia fazer perder uma conclusão
                    // feita mesmo no fim da ronda.
                    add(Evento.MetaConcluida(indiceDaRonda, percurso.ativos, esfera.x, esfera.y, instanteMs = agora, tsMs = horaDoSistema()))
                } else if (agora >= proximoEnvio) {
                    // Nos últimos instantes da ronda já não se pede o envio da posição.
                    if (prazoMs == null || agora < prazoMs - MARGEM_FINAL_DO_PROGRESS_MS) add(Evento.Progresso(indiceDaRonda, esfera.x, esfera.y, percurso.ativos))
                    // Ritmo constante; depois de um atraso não se enviam dois seguidos para compensar.
                    proximoEnvio = maxOf(proximoEnvio + PERIODO_DO_PROGRESS_MS, agora + INTERVALO_MINIMO_DO_PROGRESS_MS)
                }
            }
            val atual = publicar(meuNumero, QuadroDoCircuito(indiceDaRonda, desafio, esfera, percurso), eventos)
            if (!atual || percurso.concluido) return
        }
    }
}
