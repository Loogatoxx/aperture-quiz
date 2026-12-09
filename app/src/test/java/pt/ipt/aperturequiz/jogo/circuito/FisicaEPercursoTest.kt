package pt.ipt.aperturequiz.jogo.circuito

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ipt.aperturequiz.modelo.Alvo
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import kotlin.math.exp

/** O movimento da esfera e as regras do percurso, que são contas puras: sem telemóvel e sem relógio. */
class FisicaEPercursoTest {

    /** Simula `segundos` com uma inclinação constante, em passos de 10 ms. */
    private fun Esfera.durante(segundos: Double, inclinacaoX: Double = 0.0, inclinacaoY: Double = 0.0, passoS: Double = 0.01): Esfera {
        var esfera = this
        repeat((segundos / passoS).toInt()) { esfera = esfera.avancar(inclinacaoX, inclinacaoY, passoS) }
        return esfera
    }

    // ------------------------------------------------------------------ movimento

    @Test
    fun `com o telemovel direito a esfera fica onde esta`() {
        assertEquals(Esfera(), Esfera().durante(5.0))
        // O tremor da mão (abaixo da zona morta) também não a mexe.
        assertEquals(Esfera(), Esfera().durante(5.0, inclinacaoX = Movimento.ZONA_MORTA * 0.8, inclinacaoY = -Movimento.ZONA_MORTA * 0.8))
    }

    @Test
    fun `a esfera rola para o lado da inclinacao, nos dois eixos`() {
        val direita = Esfera().durante(0.5, inclinacaoX = 3.0)
        assertTrue(direita.x > 0.5 && direita.vx > 0)
        assertEquals(0.5, direita.y, 0.0)
        val esquerda = Esfera().durante(0.5, inclinacaoX = -3.0)
        assertEquals(1.0 - direita.x, esquerda.x, 1e-9)
        val baixo = Esfera().durante(0.5, inclinacaoY = 3.0)
        assertTrue(baixo.y > 0.5 && baixo.vy > 0)
        assertEquals(direita.x, baixo.y, 1e-9)
    }

    @Test
    fun `com inclinacao constante a velocidade estabiliza, e mais inclinacao da mais velocidade`() {
        // Arena comprida a fingir: mede-se a velocidade antes de chegar à parede.
        // Meio segundo a partir de perto da parede esquerda: mede-se a velocidade antes de chegar à outra.
        val pouco = Esfera(x = 0.1).durante(0.5, inclinacaoX = 1.0)
        val muito = Esfera(x = 0.1).durante(0.5, inclinacaoX = 3.0)
        assertTrue(muito.vx > pouco.vx * 2)
        assertTrue(muito.x < 1.0)
        // Velocidade limite: aceleração a dividir pelo atrito; ao fim de t, falta-lhe exp(-atrito × t).
        val limite = (3.0 - Movimento.ZONA_MORTA) * Movimento.SENSIBILIDADE / Movimento.ATRITO
        assertEquals(limite * (1 - exp(-Movimento.ATRITO * 0.5)), muito.vx, 1e-9)
    }

    @Test
    fun `sem inclinacao o atrito para a esfera`() {
        val lancada = Esfera(x = 0.3, vx = 0.2)
        val depois = lancada.durante(3.0)
        // A solução exata: a velocidade cai com exp(-atrito × t) e a esfera nunca passa de x0 + v0 / atrito.
        val sobra = exp(-Movimento.ATRITO * 3.0)
        assertEquals(0.2 * sobra, depois.vx, 1e-9)
        assertEquals(0.3 + 0.2 / Movimento.ATRITO * (1 - sobra), depois.x, 1e-9)
        assertTrue(depois.x < 0.3 + 0.2 / Movimento.ATRITO)
    }

    @Test
    fun `as paredes param a esfera sem a deixar sair da arena`() {
        val encostada = Esfera().durante(5.0, inclinacaoX = 6.0, inclinacaoY = -6.0)
        assertEquals(1.0, encostada.x, 0.0)
        assertEquals(0.0, encostada.y, 0.0)
        assertEquals(0.0, encostada.vx, 0.0)
        assertEquals(0.0, encostada.vy, 0.0)
        // E sai da parede logo que a inclinação muda.
        assertTrue(encostada.durante(0.3, inclinacaoX = -3.0).x < 1.0)
    }

    @Test
    fun `o movimento depende do tempo que passou, nao do numero de passos`() {
        val passosCurtos = Esfera().durante(0.6, inclinacaoX = 2.0, passoS = 0.005)
        val passosLongos = Esfera().durante(0.6, inclinacaoX = 2.0, passoS = 0.03)
        assertEquals(passosCurtos.x, passosLongos.x, 1e-9)
        assertEquals(passosCurtos.vx, passosLongos.vx, 1e-9)
    }

    @Test
    fun `depois de uma pausa longa a esfera nao da um salto`() {
        val umPasso = Esfera(vx = 0.5).avancar(0.0, 0.0, dtS = 10.0)
        assertEquals(Esfera(vx = 0.5).avancar(0.0, 0.0, dtS = Movimento.PASSO_MAXIMO_S), umPasso)
        assertTrue(umPasso.x < 0.53)
        // Tempo nulo ou negativo: nada muda.
        assertEquals(Esfera(vx = 0.5), Esfera(vx = 0.5).avancar(3.0, 3.0, dtS = 0.0))
        assertEquals(Esfera(vx = 0.5), Esfera(vx = 0.5).avancar(3.0, 3.0, dtS = -1.0))
    }

    @Test
    fun `valores que nao sao numeros nunca estragam a esfera nem o percurso`() {
        val esfera = Esfera(x = 0.4, y = 0.6, vx = 0.1, vy = -0.1)
        for (estragado in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            // Uma inclinação estragada conta como telemóvel direito; um tempo estragado não conta.
            assertEquals(0.0, comZonaMorta(estragado), 0.0)
            assertEquals(esfera.avancar(0.0, 0.0, 0.016), esfera.avancar(estragado, estragado, 0.016))
            if (!estragado.isInfinite() || estragado < 0) assertEquals(esfera, esfera.avancar(1.0, 1.0, dtS = estragado))
            // E não faz ativar um nó de uma vez.
            assertEquals(Percurso(), Percurso().avancar(circuito, em(e1), estragado))
        }
        val depois = esfera.avancar(Double.NaN, 2.0, 0.016)
        assertTrue(depois.x.isFinite() && depois.y.isFinite() && depois.vx.isFinite() && depois.vy.isFinite())
        // No sensor, uma leitura estragada fica de fora da média.
        val inclinacao = Inclinacao()
        inclinacao.ler(1f, 1f, instanteMs = 0)
        inclinacao.ler(Float.NaN, Float.POSITIVE_INFINITY, instanteMs = 20)
        inclinacao.ler(1f, 1f, instanteMs = 40)
        assertEquals(-1.0, inclinacao.atual(40).first, 1e-9)
        assertEquals(1.0, inclinacao.atual(40).second, 1e-9)
    }

    @Test
    fun `zona morta e inclinacao maxima`() {
        assertEquals(0.0, comZonaMorta(0.0), 0.0)
        assertEquals(0.0, comZonaMorta(Movimento.ZONA_MORTA), 0.0)
        assertEquals(0.0, comZonaMorta(-Movimento.ZONA_MORTA), 0.0)
        assertEquals(1.0, comZonaMorta(1.0 + Movimento.ZONA_MORTA), 1e-12)
        assertEquals(-1.0, comZonaMorta(-1.0 - Movimento.ZONA_MORTA), 1e-12)
        // Telemóvel ao alto (9,8 m/s²) não acelera mais do que a inclinação máxima.
        assertEquals(comZonaMorta(Movimento.INCLINACAO_MAXIMA), comZonaMorta(9.81), 0.0)
    }

    // ------------------------------------------------------------------ percurso

    private val e1 = Alvo("e1", 0.2, 0.2, 0.05, 1000)
    private val e2 = Alvo("e2", 0.8, 0.2, 0.05, 1000)
    private val meta = Alvo("goal", 0.5, 0.8, 0.1, 1000)
    private val circuito = DesafioCircuito("c1", "Circuito", null, listOf(e1, e2), meta)

    private fun em(alvo: Alvo, desvio: Double = 0.0) = Esfera(x = alvo.x + desvio, y = alvo.y)

    /** Mantém a esfera parada num sítio durante `ms`, em passos de 16 ms (como a simulação). */
    private fun Percurso.parado(esfera: Esfera, ms: Int): Percurso {
        var percurso = this
        var falta = ms.toDouble()
        while (falta > 0) {
            val passo = minOf(16.0, falta)
            percurso = percurso.avancar(circuito, esfera, passo)
            falta -= passo
        }
        return percurso
    }

    @Test
    fun `um no so se ativa depois de hold_ms seguidos la dentro`() {
        val quase = Percurso().parado(em(e1), 999)
        assertEquals(emptyList<String>(), quase.ativos)
        assertEquals(999.0, quase.permanenciaMs, 1e-9)
        val ativado = quase.parado(em(e1), 1)
        assertEquals(listOf("e1"), ativado.ativos)
        // O alvo seguinte começa do zero.
        assertEquals(0.0, ativado.permanenciaMs, 0.0)
        assertSame(e2, circuito.alvoAtual(ativado))
    }

    @Test
    fun `sair do no reinicia a contagem`() {
        var percurso = Percurso().parado(em(e1), 900)
        percurso = percurso.parado(em(e1, desvio = 0.051), 16) // um passo fora do círculo
        assertEquals(0.0, percurso.permanenciaMs, 0.0)
        percurso = percurso.parado(em(e1), 900)
        assertEquals(emptyList<String>(), percurso.ativos)
        assertEquals(listOf("e1"), percurso.parado(em(e1), 100).ativos)
    }

    @Test
    fun `conta o centro da esfera, com a borda do circulo incluida`() {
        assertTrue(e1.contem(em(e1)))
        assertTrue(e1.contem(em(e1, desvio = 0.05)))
        assertTrue(e1.contem(em(e1, desvio = -0.0499)))
        assertFalse(e1.contem(em(e1, desvio = 0.0501)))
        assertFalse(e1.contem(Esfera(x = e1.x + 0.04, y = e1.y + 0.04))) // na diagonal já está fora
    }

    @Test
    fun `os nos ativam-se pela ordem da lista e so o proximo conta`() {
        // Ficar no segundo nó antes do primeiro não ativa nada.
        val foraDeOrdem = Percurso().parado(em(e2), 5_000)
        assertEquals(Percurso(), foraDeOrdem)
        // Nem ficar na meta antes dos nós.
        assertEquals(Percurso(), Percurso().parado(em(meta), 5_000))

        val comUm = Percurso().parado(em(e1), 1_000)
        // Continuar no primeiro depois de ativo não o ativa outra vez nem conta para o segundo.
        assertEquals(comUm, comUm.parado(em(e1), 3_000))
        val comDois = comUm.parado(em(e2), 1_000)
        assertEquals(listOf("e1", "e2"), comDois.ativos)
        assertSame(meta, circuito.alvoAtual(comDois))
    }

    @Test
    fun `a meta tambem exige permanencia e so conclui com todos os nos ativos`() {
        val comDois = Percurso().parado(em(e1), 1_000).parado(em(e2), 1_000)
        val quase = comDois.parado(em(meta), 984)
        assertFalse(quase.concluido)
        val concluido = quase.parado(em(meta), 16)
        assertTrue(concluido.concluido)
        assertEquals(listOf("e1", "e2"), concluido.ativos)
        // A meta não entra na lista de nós ativos: `activated` conta só os nós.
        assertNull(circuito.alvoAtual(concluido))
        // Depois de concluído, nada muda.
        assertEquals(concluido, concluido.parado(em(e1), 2_000))
    }

    @Test
    fun `sair da meta tambem reinicia a contagem`() {
        val comDois = Percurso().parado(em(e1), 1_000).parado(em(e2), 1_000)
        var percurso = comDois.parado(em(meta), 900)
        percurso = percurso.parado(em(meta, desvio = 0.11), 16)
        assertEquals(0.0, percurso.permanenciaMs, 0.0)
        assertFalse(percurso.parado(em(meta), 900).concluido)
        assertTrue(percurso.parado(em(meta), 1_000).concluido)
    }

    @Test
    fun `dois nos sobrepostos ativam-se um de cada vez, cada um com a sua permanencia`() {
        val a = Alvo("a", 0.5, 0.5, 0.1, 500)
        val b = Alvo("b", 0.55, 0.5, 0.1, 500)
        val sobrepostos = DesafioCircuito(null, "C", null, listOf(a, b), Alvo("goal", 0.52, 0.5, 0.1, 500))
        val noMeio = Esfera(x = 0.52, y = 0.5) // dentro dos dois nós e da meta
        var percurso = Percurso()
        var passos = 0
        while (!percurso.concluido && passos < 1_000) {
            percurso = percurso.avancar(sobrepostos, noMeio, 16.0)
            passos++
            // Meio segundo para cada um: nunca dois ao mesmo tempo.
            assertTrue(percurso.ativos.size <= passos * 16 / 500)
        }
        assertEquals(listOf("a", "b"), percurso.ativos)
        // Três permanências de 500 ms seguidas, em passos de 16 ms: 32 passos cada.
        assertEquals(96, passos)
    }

    @Test
    fun `um circuito sem nos tem so a meta`() {
        val soMeta = DesafioCircuito(null, "C", null, emptyList(), meta)
        assertSame(meta, soMeta.alvoAtual(Percurso()))
        var percurso = Percurso()
        repeat(63) { percurso = percurso.avancar(soMeta, em(meta), 16.0) }
        assertTrue(percurso.concluido)
        assertEquals(emptyList<String>(), percurso.ativos)
    }

    @Test
    fun `cada alvo pode ter o seu tempo de permanencia`() {
        val rapido = Alvo("r", 0.2, 0.2, 0.05, 200)
        val desafio = DesafioCircuito(null, "C", null, listOf(rapido), meta)
        var percurso = Percurso()
        repeat(12) { percurso = percurso.avancar(desafio, Esfera(0.2, 0.2), 16.0) }
        assertEquals(emptyList<String>(), percurso.ativos)
        percurso = percurso.avancar(desafio, Esfera(0.2, 0.2), 16.0)
        assertEquals(listOf("r"), percurso.ativos)
    }

    @Test
    fun `a fracao de permanencia vai de zero a um`() {
        assertEquals(0f, circuito.fracaoDePermanencia(Percurso()), 0f)
        assertEquals(0.5f, circuito.fracaoDePermanencia(Percurso().parado(em(e1), 500)), 0.001f)
        val concluido = Percurso().parado(em(e1), 1_000).parado(em(e2), 1_000).parado(em(meta), 1_000)
        assertEquals(1f, circuito.fracaoDePermanencia(concluido), 0f)
    }

    @Test
    fun `tempo negativo nao desconta permanencia`() {
        val percurso = Percurso().parado(em(e1), 500)
        assertEquals(percurso, percurso.avancar(circuito, em(e1), -100.0))
    }

    // ------------------------------------------------------------------ inclinação

    @Test
    fun `os eixos do sensor passam para os do ecra`() {
        val inclinacao = Inclinacao()
        // Lado esquerdo a descer: o sensor dá x positivo e a esfera tem de ir para a esquerda.
        inclinacao.ler(sensorX = 3f, sensorY = 0f, instanteMs = 0)
        assertEquals(-3.0, inclinacao.atual(agoraMs = 10).first, 0.0)
        assertEquals(0.0, inclinacao.atual(agoraMs = 10).second, 0.0)
        // Fundo do telemóvel a descer: o sensor dá y positivo e a esfera tem de descer no ecrã.
        val outra = Inclinacao()
        outra.ler(sensorX = 0f, sensorY = 2f, instanteMs = 0)
        assertEquals(0.0, outra.atual(agoraMs = 10).first, 0.0)
        assertEquals(2.0, outra.atual(agoraMs = 10).second, 0.0)
    }

    @Test
    fun `as leituras sao suavizadas e uma leitura velha deixa de contar`() {
        val inclinacao = Inclinacao()
        assertEquals(0.0 to 0.0, inclinacao.atual(0)) // sem leituras, telemóvel direito
        inclinacao.ler(0f, 0f, instanteMs = 0)
        inclinacao.ler(-4f, 0f, instanteMs = 20) // um salto brusco chega aos poucos
        val (aposUma, _) = inclinacao.atual(20)
        assertTrue(aposUma > 0.5 && aposUma < 2.0)
        for (instante in 40..600 step 20) inclinacao.ler(-4f, 0f, instante.toLong())
        assertEquals(4.0, inclinacao.atual(600).first, 0.02)
        // O sensor cala-se: enquanto a última leitura for recente ainda vale; depois, é como se o telemóvel estivesse direito.
        assertEquals(4.0, inclinacao.atual(600 + VALIDADE_DA_LEITURA_MS).first, 0.02)
        assertEquals(0.0 to 0.0, inclinacao.atual(600 + VALIDADE_DA_LEITURA_MS + 1))
        // Quando volta, a primeira leitura vale por inteiro.
        inclinacao.ler(1f, 1f, instanteMs = 5_000)
        assertEquals(-1.0 to 1.0, inclinacao.atual(5_000))
        inclinacao.esquecer()
        assertEquals(0.0 to 0.0, inclinacao.atual(5_000))
    }
}
