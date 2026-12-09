package pt.ipt.aperturequiz.jogo.circuito

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ipt.aperturequiz.jogo.Evento
import pt.ipt.aperturequiz.jogo.MARGEM_FINAL_DO_PROGRESS_MS
import pt.ipt.aperturequiz.jogo.RondaEmCurso
import pt.ipt.aperturequiz.modelo.Alvo
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import pt.ipt.aperturequiz.modelo.DesafioEscolha
import pt.ipt.aperturequiz.modelo.Opcao
import kotlin.math.hypot
import kotlin.math.sign

/**
 * A simulação do circuito com um acelerómetro de ensaio e um relógio virtual. Um «piloto» inclina o
 * telemóvel de ensaio em direção ao alvo, como faria uma pessoa, e confere-se o que a simulação
 * conta ao jogo: os nós pela ordem, a conclusão uma única vez e as posições ao ritmo certo.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SimuladorDoCircuitoTest {

    private class AcelerometroDeEnsaio(override val disponivel: Boolean = true) : FonteDeInclinacao {
        private var aoLer: ((Float, Float) -> Unit)? = null
        var vezesLigado = 0
        val ligado: Boolean get() = aoLer != null

        override fun ligar(aoLer: (x: Float, y: Float) -> Unit) {
            vezesLigado += 1
            this.aoLer = aoLer
        }

        override fun desligar() {
            aoLer = null
        }

        /** Uma leitura do sensor, nos eixos do telemóvel (m/s²). */
        fun ler(x: Double, y: Double) {
            aoLer?.invoke(x.toFloat(), y.toFloat())
        }
    }

    private val permanencia = 400L
    private val nos = listOf(Alvo("e1", 0.25, 0.3, 0.06, permanencia), Alvo("e2", 0.7, 0.45, 0.06, permanencia), Alvo("e3", 0.4, 0.75, 0.05, permanencia))
    private val meta = Alvo("goal", 0.8, 0.85, 0.1, permanencia)
    private val circuito = DesafioCircuito("c1", "Circuito de energia", null, nos, meta)

    private fun ronda(indice: Int = 0, desafio: DesafioCircuito = circuito, prazoMs: Long? = 60_000) = RondaEmCurso(indice, 3, desafio, inicioMs = 0, prazoMs = prazoMs)

    private class Cena(private val ambito: TestScope, sensor: AcelerometroDeEnsaio = AcelerometroDeEnsaio(), onde: CoroutineScope = ambito.backgroundScope) {
        val sensor = sensor
        val eventos = mutableListOf<Pair<Long, Evento>>()

        /** Em cada instante jogado pelo piloto: o alvo que estava em jogo e se a esfera estava dentro dele. */
        val historia = mutableListOf<Triple<Long, String, Boolean>>()
        val simulador = SimuladorDoCircuito(
            ambito = onde,
            fonte = sensor,
            relogio = { ambito.testScheduler.currentTime },
            horaDoSistema = { 1_796_000_000_000 + ambito.testScheduler.currentTime },
            entregar = { eventos += ambito.testScheduler.currentTime to it },
        )

        val agora: Long get() = ambito.testScheduler.currentTime

        fun passam(ms: Long) {
            ambito.advanceTimeBy(ms)
            ambito.runCurrent()
        }

        /**
         * Joga durante `ms`, ou até o circuito ficar concluído: em cada passo (o ritmo do sensor)
         * inclina o telemóvel em direção ao alvo atual, travando ao chegar.
         */
        fun pilotar(ms: Long, passos: List<Long> = listOf(20)) {
            var falta = ms
            var vez = 0
            while (falta > 0) {
                val quadro = simulador.quadro.value ?: return
                val alvo = quadro.desafio.alvoAtual(quadro.percurso) ?: return
                historia += Triple(agora, alvo.id, alvo.contem(quadro.esfera))
                // Aceleração pedida: puxa para o alvo e trava em função da velocidade.
                val ax = (9.0 * (alvo.x - quadro.esfera.x) - 5.0 * quadro.esfera.vx).coerceIn(-4.0, 4.0)
                val ay = (9.0 * (alvo.y - quadro.esfera.y) - 5.0 * quadro.esfera.vy).coerceIn(-4.0, 4.0)
                // Dos eixos do ecrã para os do sensor (x troca de sinal), por cima da zona morta.
                sensor.ler(-(ax + sign(ax) * Movimento.ZONA_MORTA), ay + sign(ay) * Movimento.ZONA_MORTA)
                val passo = passos[vez++ % passos.size]
                passam(passo)
                falta -= passo
            }
        }

        inline fun <reified T : Evento> doTipo(): List<T> = eventos.map { it.second }.filterIsInstance<T>()
    }

    @Test
    fun `um circuito inteiro - nos pela ordem, conclusao unica e posicoes ao ritmo certo`() = runTest {
        val cena = Cena(this)
        cena.simulador.iniciar(ronda())
        assertTrue(cena.sensor.ligado)
        // A esfera começa parada no centro, onde o servidor a põe.
        assertEquals(Esfera(), cena.simulador.quadro.value!!.esfera)

        cena.pilotar(30_000)

        // Os nós foram ativados um a um, pela ordem da lista.
        val ativacoes = cena.eventos.filter { it.second is Evento.NosAtivados }
        assertEquals(
            listOf(listOf("e1"), listOf("e1", "e2"), listOf("e1", "e2", "e3")),
            ativacoes.map { (it.second as Evento.NosAtivados).ativos },
        )
        // Cada nó só foi ativado depois de a esfera lá ter ficado o tempo de permanência, sem sair.
        for ((instante, evento) in ativacoes) {
            val no = (evento as Evento.NosAtivados).ativos.last()
            // (com uma folga de 40 ms: a simulação e o piloto não olham para a esfera nos mesmos instantes)
            val antes = cena.historia.filter { it.second == no && it.first > instante - permanencia + 40 && it.first < instante }
            assertTrue("o nó $no foi ativado sem a permanência cumprida", antes.isNotEmpty() && antes.all { it.third })
            val chegada = cena.historia.first { it.second == no && it.third }.first
            assertTrue("o nó $no foi ativado cedo de mais", instante - chegada >= permanencia - 40)
        }
        // A conclusão foi comunicada uma única vez, com a esfera dentro da meta, e com o instante em que aconteceu.
        val (instanteDaEntrega, ultimo) = cena.eventos.last()
        val conclusao = cena.doTipo<Evento.MetaConcluida>().single()
        assertEquals(conclusao, ultimo)
        assertEquals(listOf("e1", "e2", "e3"), conclusao.ativos)
        assertTrue(hypot(conclusao.x - meta.x, conclusao.y - meta.y) <= meta.raio)
        assertEquals(instanteDaEntrega, conclusao.instanteMs)
        assertEquals(1_796_000_000_000 + instanteDaEntrega, conclusao.tsMs)
        assertTrue(cena.simulador.quadro.value!!.percurso.concluido)
        // Com quatro alvos de 400 ms, é impossível acabar em menos de 1,6 s.
        assertTrue(conclusao.instanteMs >= 4 * permanencia)

        // As posições saíram a 12,5 por segundo e nunca acima de 15.
        val instantes = cena.eventos.filter { it.second is Evento.Progresso }.map { it.first }
        val intervalos = instantes.zipWithNext { a, b -> b - a }
        assertTrue("intervalo mínimo ${intervalos.min()}", intervalos.min() >= INTERVALO_MINIMO_DO_PROGRESS_MS)
        assertEquals(PERIODO_DO_PROGRESS_MS.toDouble(), intervalos.average(), 2.0)
        assertTrue("intervalo máximo ${intervalos.max()}", intervalos.max() <= 100)
        // Cada posição leva os nós ativos até esse momento, por ordem, e nunca sai da arena.
        val posicoes = cena.doTipo<Evento.Progresso>()
        assertTrue(posicoes.all { it.x in 0.0..1.0 && it.y in 0.0..1.0 })
        assertEquals(emptyList<String>(), posicoes.first().ativos)
        assertEquals(listOf("e1", "e2", "e3"), posicoes.last().ativos)
        assertTrue(posicoes.zipWithNext().all { (antes, depois) -> depois.ativos.take(antes.ativos.size) == antes.ativos })

        // Depois da conclusão o sensor é desligado e não sai mais nada, por muito tempo que passe.
        assertFalse(cena.sensor.ligado)
        val total = cena.eventos.size
        cena.passam(3_000)
        assertEquals(total, cena.eventos.size)
    }

    @Test
    fun `com o relogio aos solavancos o ritmo das posicoes continua abaixo do limite`() = runTest {
        val cena = Cena(this)
        cena.simulador.iniciar(ronda())
        // O telemóvel engasga-se: passos de 20 ms misturados com paragens de 90, 150 e 300 ms.
        cena.pilotar(20_000, passos = listOf(20, 20, 90, 20, 150, 20, 20, 300, 20))
        val instantes = cena.eventos.filter { it.second is Evento.Progresso }.map { it.first }
        assertTrue(instantes.size > 20)
        assertTrue(instantes.zipWithNext { a, b -> b - a }.min() >= INTERVALO_MINIMO_DO_PROGRESS_MS)
        for (inicio in instantes) assertTrue(instantes.count { it >= inicio && it < inicio + 1_000 } <= 15)
        // Mesmo assim o circuito joga-se: depois de uma paragem a esfera não dá um salto para fora da arena.
        assertTrue(cena.doTipo<Evento.Progresso>().all { it.x in 0.0..1.0 && it.y in 0.0..1.0 })
        assertEquals(1, cena.doTipo<Evento.MetaConcluida>().size)
    }

    @Test
    fun `nos ultimos instantes da ronda ja nao se pede o envio de posicoes, mas a conclusao ainda segue`() = runTest {
        val cena = Cena(this)
        // Uma ronda curta: o piloto conclui mais ou menos quando ela acaba.
        cena.simulador.iniciar(ronda(prazoMs = 3_000))
        repeat(200) {
            cena.sensor.ler(0.0, 0.0)
            cena.passam(20)
        }
        val instantes = cena.eventos.filter { it.second is Evento.Progresso }.map { it.first }
        assertTrue(instantes.isNotEmpty())
        assertTrue(instantes.max() < 3_000 - MARGEM_FINAL_DO_PROGRESS_MS)
        // A meta concluída dentro da margem final é comunicada na mesma, sem espera.
        val soMeta = DesafioCircuito(null, "C", null, emptyList(), Alvo("goal", 0.5, 0.5, 0.1, 200))
        val outra = Cena(this)
        outra.simulador.iniciar(RondaEmCurso(0, 1, soMeta, inicioMs = currentTimeMs(), prazoMs = currentTimeMs() + 250))
        repeat(20) {
            outra.sensor.ler(0.0, 0.0)
            outra.passam(20)
        }
        val conclusao = outra.doTipo<Evento.MetaConcluida>().single()
        assertTrue(conclusao.instanteMs < currentTimeMs() - 100)
    }

    private fun TestScope.currentTimeMs() = testScheduler.currentTime

    @Test
    fun `parar desliga o sensor e cala a simulacao`() = runTest {
        val cena = Cena(this)
        cena.simulador.iniciar(ronda())
        cena.pilotar(1_000)
        assertTrue(cena.eventos.isNotEmpty())
        cena.simulador.parar()
        assertFalse(cena.sensor.ligado)
        val total = cena.eventos.size
        cena.passam(5_000)
        assertEquals(total, cena.eventos.size)
        // O último quadro continua disponível para o ecrã mostrar onde a esfera ficou.
        assertNotNull(cena.simulador.quadro.value)
        // Parar outra vez não faz mal.
        cena.simulador.parar()
    }

    @Test
    fun `se a aplicacao fechar a meio, o sensor nao fica ligado`() = runTest {
        val onde = CoroutineScope(StandardTestDispatcher(testScheduler) + Job())
        val cena = Cena(this, onde = onde)
        cena.simulador.iniciar(ronda())
        cena.passam(500)
        assertTrue(cena.sensor.ligado)
        // O sítio onde a simulação corria deixa de existir, sem ninguém chamar `parar`.
        onde.cancel()
        runCurrent()
        assertFalse(cena.sensor.ligado)
        // E começar um circuito num sítio que já fechou não deixa o sensor ligado.
        cena.simulador.iniciar(ronda(indice = 1))
        assertFalse(cena.sensor.ligado)
        assertTrue(cena.eventos.none { (it.second as? Evento.Progresso)?.indiceDaRonda == 1 })
    }

    @Test
    fun `com a aplicacao fora de vista o circuito fica parado, e retoma ao voltar`() = runTest {
        val cena = Cena(this)
        cena.simulador.iniciar(ronda())
        repeat(25) {
            cena.sensor.ler(-3.0, 0.0)
            cena.passam(20)
        }
        cena.simulador.pausar()
        assertFalse(cena.sensor.ligado)
        val parada = cena.simulador.quadro.value!!
        val eventosAntes = cena.eventos.size
        // No bolso: passam dez segundos e nada mexe nem é enviado.
        cena.passam(10_000)
        assertEquals(parada, cena.simulador.quadro.value)
        assertEquals(eventosAntes, cena.eventos.size)

        cena.simulador.retomar()
        assertTrue(cena.sensor.ligado)
        cena.pilotar(30_000)
        assertEquals(1, cena.doTipo<Evento.MetaConcluida>().size)

        // Pausar sem circuito a decorrer não liga nada ao retomar; e um circuito iniciado em pausa
        // só liga o sensor quando a aplicação volta a estar à vista.
        cena.simulador.pausar()
        cena.simulador.retomar()
        assertFalse(cena.sensor.ligado)
        cena.simulador.pausar()
        cena.simulador.iniciar(ronda(indice = 2))
        assertFalse(cena.sensor.ligado)
        cena.simulador.retomar()
        assertTrue(cena.sensor.ligado)
    }

    @Test
    fun `cada ronda comeca do zero, com a esfera no centro`() = runTest {
        val cena = Cena(this)
        cena.simulador.iniciar(ronda(indice = 0))
        cena.pilotar(4_000)
        assertTrue(cena.doTipo<Evento.NosAtivados>().isNotEmpty())

        cena.simulador.iniciar(ronda(indice = 2))
        assertEquals(2, cena.sensor.vezesLigado)
        val quadro = cena.simulador.quadro.value!!
        assertEquals(2, quadro.indiceDaRonda)
        assertEquals(Esfera(), quadro.esfera)
        assertEquals(Percurso(), quadro.percurso)
        cena.eventos.clear()
        cena.passam(500)
        // Só saem eventos da ronda nova, e o quadro nunca volta a ser o da antiga.
        assertTrue(cena.eventos.isNotEmpty())
        assertTrue(cena.doTipo<Evento.Progresso>().all { it.indiceDaRonda == 2 })
        assertEquals(2, cena.simulador.quadro.value!!.indiceDaRonda)
    }

    @Test
    fun `se o sensor se calar a esfera para em vez de continuar a acelerar`() = runTest {
        val cena = Cena(this)
        cena.simulador.iniciar(ronda())
        // Inclinado para a direita durante meio segundo (no sensor, x negativo).
        repeat(25) {
            cena.sensor.ler(-3.0, 0.0)
            cena.passam(20)
        }
        val emMovimento = cena.simulador.quadro.value!!.esfera
        assertTrue(emMovimento.vx > 0.0)
        // O sensor deixa de dar leituras.
        cena.passam(5_000)
        val parada = cena.simulador.quadro.value!!.esfera
        assertEquals(0.0, parada.vx, 1e-3)
        // Parou pelo atrito: a última leitura ainda valeu uns instantes, e depois a esfera só deslizou.
        val velocidadeLimite = (3.0 - Movimento.ZONA_MORTA) * Movimento.SENSIBILIDADE / Movimento.ATRITO
        val maisLonge = emMovimento.x + velocidadeLimite * (VALIDADE_DA_LEITURA_MS / 1000.0) + velocidadeLimite / Movimento.ATRITO + 0.01
        assertTrue(parada.x < maisLonge)
        assertTrue(maisLonge < 1.0) // senão o teste não distinguia «parou» de «bateu na parede»
    }

    @Test
    fun `com o telemovel pousado nada se ativa e as posicoes continuam a sair`() = runTest {
        val cena = Cena(this)
        cena.simulador.iniciar(ronda())
        repeat(150) {
            // O ruído de um telemóvel em cima da mesa, e de vez em quando uma leitura estragada.
            cena.sensor.ler(Movimento.ZONA_MORTA * 0.3, -Movimento.ZONA_MORTA * 0.4)
            if (it % 50 == 0) cena.sensor.ler(Double.NaN, Double.POSITIVE_INFINITY)
            cena.passam(20)
        }
        assertEquals(Esfera(), cena.simulador.quadro.value!!.esfera)
        assertTrue(cena.doTipo<Evento.NosAtivados>().isEmpty())
        assertTrue(cena.doTipo<Evento.MetaConcluida>().isEmpty())
        // Três segundos a 12,5 por segundo.
        assertEquals(37.0, cena.doTipo<Evento.Progresso>().size.toDouble(), 1.0)
    }

    @Test
    fun `sem acelerometro, ou fora de um circuito, nao se simula nem se envia nada`() = runTest {
        val semSensor = Cena(this, sensor = AcelerometroDeEnsaio(disponivel = false))
        // Um circuito cuja meta está mesmo no centro: sem esta regra concluía-se sozinho.
        val soMeta = DesafioCircuito(null, "C", null, emptyList(), Alvo("goal", 0.5, 0.5, 0.1, 200))
        semSensor.simulador.iniciar(ronda(desafio = soMeta))
        semSensor.passam(2_000)
        assertFalse(semSensor.sensor.ligado)
        assertTrue(semSensor.eventos.isEmpty())

        val cena = Cena(this)
        val pergunta = DesafioEscolha("q1", "P", null, listOf(Opcao("a", "A")))
        cena.simulador.iniciar(RondaEmCurso(0, 1, pergunta, inicioMs = 0, prazoMs = 20_000))
        assertFalse(cena.sensor.ligado)
        cena.passam(1_000)
        assertTrue(cena.eventos.isEmpty())
        assertNull(cena.simulador.quadro.value)
    }
}
