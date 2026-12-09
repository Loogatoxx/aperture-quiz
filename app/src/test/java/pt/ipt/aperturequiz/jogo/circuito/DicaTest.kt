package pt.ipt.aperturequiz.jogo.circuito

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ipt.aperturequiz.modelo.Alvo
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import kotlin.math.cos
import kotlin.math.sin

/** A dica para quem joga sem ver a arena: para que lado está o alvo, dito por palavras. */
@OptIn(ExperimentalCoroutinesApi::class)
class DicaTest {
    // Um nó no centro da arena e a meta num canto.
    private val desafio = DesafioCircuito(
        id = "c",
        enunciado = "",
        descricao = null,
        nos = listOf(Alvo("e1", 0.5, 0.5, 0.05, 1000)),
        meta = Alvo("goal", 0.9, 0.9, 0.08, 1000),
    )

    /** Uma esfera de onde o nó se vê na direção `graus` (0 = à direita, 90 = à frente), a 0,3 de distância. */
    private fun esferaQueVeONoA(graus: Double): Esfera {
        val rad = Math.toRadians(graus)
        // O nó está à direita da esfera quando a esfera está à esquerda dele; e «frente» é y menor.
        return Esfera(x = 0.5 - 0.3 * cos(rad), y = 0.5 + 0.3 * sin(rad))
    }

    @Test
    fun `cada um dos oito rumos corresponde ao seu lado do ecra`() {
        val esperado = mapOf(
            0.0 to Rumo.DIREITA,
            45.0 to Rumo.FRENTE_DIREITA,
            90.0 to Rumo.FRENTE,
            135.0 to Rumo.FRENTE_ESQUERDA,
            180.0 to Rumo.ESQUERDA,
            225.0 to Rumo.TRAS_ESQUERDA,
            270.0 to Rumo.TRAS,
            315.0 to Rumo.TRAS_DIREITA,
        )
        for ((graus, rumo) in esperado) {
            assertEquals("a $graus graus", Dica.Inclinar(1, rumo), desafio.dica(esferaQueVeONoA(graus), Percurso()))
        }
    }

    @Test
    fun `a frente e a borda de cima do ecra e a direita e a direita`() {
        // A esfera por baixo do nó (y maior): o nó está à frente. À esquerda dele: o nó está à direita.
        assertEquals(Dica.Inclinar(1, Rumo.FRENTE), desafio.dica(Esfera(x = 0.5, y = 0.9), Percurso()))
        assertEquals(Dica.Inclinar(1, Rumo.TRAS), desafio.dica(Esfera(x = 0.5, y = 0.1), Percurso()))
        assertEquals(Dica.Inclinar(1, Rumo.DIREITA), desafio.dica(Esfera(x = 0.1, y = 0.5), Percurso()))
        assertEquals(Dica.Inclinar(1, Rumo.ESQUERDA), desafio.dica(Esfera(x = 0.9, y = 0.5), Percurso()))
    }

    @Test
    fun `dentro do alvo a dica e ficar e fora dele volta a ser inclinar`() {
        // O nó tem raio 0,05: conta o centro da esfera, como nas regras do circuito.
        assertEquals(Dica.Ficar(1), desafio.dica(Esfera(x = 0.5, y = 0.5), Percurso()))
        assertEquals(Dica.Ficar(1), desafio.dica(Esfera(x = 0.549, y = 0.5), Percurso()))
        assertEquals(Dica.Inclinar(1, Rumo.ESQUERDA), desafio.dica(Esfera(x = 0.551, y = 0.5), Percurso()))
    }

    @Test
    fun `com todos os nos ativos a dica passa a ser para a meta`() {
        val percurso = Percurso(ativos = listOf("e1"))
        assertEquals(Dica.Inclinar(null, Rumo.TRAS_DIREITA), desafio.dica(Esfera(x = 0.5, y = 0.5), percurso))
        assertEquals(Dica.Ficar(null), desafio.dica(Esfera(x = 0.9, y = 0.9), percurso))
    }

    @Test
    fun `com o circuito concluido nao ha dica`() {
        assertNull(desafio.dica(Esfera(x = 0.9, y = 0.9), Percurso(ativos = listOf("e1"), concluido = true)))
    }

    @Test
    fun `perto da fronteira entre dois rumos mantem-se o que ja foi dito`() {
        val direita = Dica.Inclinar(1, Rumo.DIREITA)
        // A 30 graus, sem nada dito antes, o rumo mais próximo é o da diagonal.
        assertEquals(Dica.Inclinar(1, Rumo.FRENTE_DIREITA), desafio.dica(esferaQueVeONoA(30.0), Percurso()))
        // Mas se já se disse «direita», a diagonal só entra passada a folga (22,5 + 10 graus).
        assertSame(direita, desafio.dica(esferaQueVeONoA(30.0), Percurso(), anterior = direita))
        assertSame(direita, desafio.dica(esferaQueVeONoA(-32.0), Percurso(), anterior = direita))
        assertEquals(Dica.Inclinar(1, Rumo.FRENTE_DIREITA), desafio.dica(esferaQueVeONoA(33.0), Percurso(), anterior = direita))
        assertEquals(Dica.Inclinar(1, Rumo.TRAS_DIREITA), desafio.dica(esferaQueVeONoA(-33.0), Percurso(), anterior = direita))
    }

    @Test
    fun `a folga tambem vale na passagem dos 180 graus`() {
        val esquerda = Dica.Inclinar(1, Rumo.ESQUERDA)
        assertSame(esquerda, desafio.dica(esferaQueVeONoA(-150.0), Percurso(), anterior = esquerda))
        assertSame(esquerda, desafio.dica(esferaQueVeONoA(150.0), Percurso(), anterior = esquerda))
        assertEquals(Dica.Inclinar(1, Rumo.TRAS_ESQUERDA), desafio.dica(esferaQueVeONoA(-146.0), Percurso(), anterior = esquerda))
    }

    @Test
    fun `a dica de um alvo nao se aproveita para o alvo seguinte`() {
        // Disse-se «direita» para o nó 1; ativado o nó, o alvo é a meta, que está noutra direção.
        val paraONo = Dica.Inclinar(1, Rumo.DIREITA)
        val dica = desafio.dica(Esfera(x = 0.5, y = 0.88), Percurso(ativos = listOf("e1")), anterior = paraONo)
        assertEquals(Dica.Inclinar(null, Rumo.DIREITA), dica)
    }

    @Test
    fun `enquanto nada muda devolve-se a mesma dica sem criar outra`() {
        val ficar = desafio.dica(Esfera(x = 0.5, y = 0.5), Percurso())
        assertSame(ficar, desafio.dica(Esfera(x = 0.51, y = 0.5), Percurso(), anterior = ficar))
        val inclinar = desafio.dica(Esfera(x = 0.1, y = 0.5), Percurso())
        assertSame(inclinar, desafio.dica(Esfera(x = 0.2, y = 0.5), Percurso(), anterior = inclinar))
    }

    @Test
    fun `uma posicao que nao e um numero nao da dica nenhuma`() {
        val antes = Dica.Inclinar(1, Rumo.DIREITA)
        for (esfera in listOf(Esfera(x = Double.NaN, y = 0.5), Esfera(x = 0.5, y = Double.NaN), Esfera(x = Double.POSITIVE_INFINITY, y = 0.5), Esfera(x = 0.5, y = Double.NEGATIVE_INFINITY))) {
            assertNull(desafio.dica(esfera, Percurso()))
            assertNull(desafio.dica(esfera, Percurso(), anterior = antes))
        }
    }

    // ---- O ritmo a que as dicas são ditas (tempo virtual: nenhum destes testes espera a sério) ----

    private fun quadro(graus: Double, percurso: Percurso = Percurso(), indiceDaRonda: Int = 0) = QuadroDoCircuito(indiceDaRonda, desafio, esferaQueVeONoA(graus), percurso)
    private val dentroDoNo = QuadroDoCircuito(0, desafio, Esfera(x = 0.5, y = 0.5), Percurso())

    /** Os quadros de uma simulação a 60 por segundo: em cada instante (em milissegundos), o quadro que `emCada` disser. */
    private fun quadrosAte(fimMs: Int, emCada: (Int) -> QuadroDoCircuito?): Flow<QuadroDoCircuito?> = flow {
        var t = 0
        while (t <= fimMs) {
            emit(emCada(t))
            delay(16)
            t += 16
        }
    }

    /** As dicas ditas e o instante (virtual) em que cada uma foi dita. */
    private suspend fun TestScope.ditas(quadros: Flow<QuadroDoCircuito?>): List<Pair<Long, Dica?>> {
        val ditas = mutableListOf<Pair<Long, Dica?>>()
        quadros.dicas(desafio, indiceDaRonda = 0, relogio = testScheduler.timeSource).collect { ditas += testScheduler.currentTime to it }
        return ditas
    }

    @Test
    fun `a primeira dica diz-se quase logo e nao se repete enquanto nada muda`() = runTest {
        val ditas = ditas(quadrosAte(5_000) { quadro(0.0) })
        assertEquals(listOf(Dica.Inclinar(1, Rumo.DIREITA)), ditas.map { it.second })
        assertEquals(ESTABILIDADE_DA_DICA_MS, ditas.single().first)
    }

    @Test
    fun `mudar so de rumo espera pela vez e entrar no alvo nao`() = runTest {
        // Direita; ao segundo 1 passa para a diagonal; ao segundo 4 a esfera entra no nó.
        val ditas = ditas(quadrosAte(6_000) { t -> if (t < 1_000) quadro(0.0) else if (t < 4_000) quadro(45.0) else dentroDoNo })
        assertEquals(listOf(Dica.Inclinar(1, Rumo.DIREITA), Dica.Inclinar(1, Rumo.FRENTE_DIREITA), Dica.Ficar(1)), ditas.map { it.second })
        // A diagonal só se diz segundo e meio depois da dica anterior.
        assertEquals(ditas[0].first + INTERVALO_ENTRE_RUMOS_MS, ditas[1].first)
        // Entrar no alvo não espera pela vez: diz-se logo que se confirma que a esfera lá ficou.
        assertEquals(4_000 + ESTABILIDADE_DA_DICA_MS, ditas[2].first)
    }

    @Test
    fun `um rumo que predomina acaba por ser dito mesmo que o anterior volte por instantes`() = runTest {
        // Direita durante um segundo; depois quase sempre a diagonal, mas com a direita a voltar por
        // um décimo de segundo à volta de cada instante em que a diagonal ia ser dita. Era assim que
        // a dica ficava presa na «direita»: cada regresso fazia a espera recomeçar do zero.
        val vez = ESTABILIDADE_DA_DICA_MS.toInt() + INTERVALO_ENTRE_RUMOS_MS.toInt()
        val regressos = (0..3).map { (vez - 50 + it * 1_500)..(vez + 50 + it * 1_500) }
        val ditas = ditas(quadrosAte(7_000) { t -> if (t < 1_000 || regressos.any { t in it }) quadro(0.0) else quadro(45.0) })
        val diagonal = ditas.firstOrNull { it.second == Dica.Inclinar(1, Rumo.FRENTE_DIREITA) }
        assertTrue("a diagonal nunca foi dita: $ditas", diagonal != null)
        assertTrue("a diagonal só foi dita aos ${diagonal!!.first} ms", diagonal.first <= vez + 50 + 32 + ESTABILIDADE_DA_DICA_MS)
        // E nunca se dizem duas dicas de rumo com menos de segundo e meio de intervalo.
        ditas.zipWithNext { a, b -> assertTrue("dicas demasiado seguidas: $ditas", b.first - a.first >= INTERVALO_ENTRE_RUMOS_MS) }
    }

    @Test
    fun `uma esfera a tremer na borda do alvo nao poe as duas frases a alternar`() = runTest {
        // Dentro e fora do nó de quadro em quadro (16 ms), durante dois segundos; depois fica dentro.
        val naBorda = QuadroDoCircuito(0, desafio, Esfera(x = 0.5505, y = 0.5), Percurso())
        val ditas = ditas(quadrosAte(4_000) { t -> if (t >= 2_000 || (t / 16) % 2 == 0) dentroDoNo else naBorda })
        // Enquanto treme não se diz nada (cada frase é logo substituída pela outra); parada, diz-se onde ficou.
        assertEquals(listOf(Dica.Ficar(1)), ditas.map { it.second })
        assertTrue("dita aos ${ditas.single().first} ms", ditas.single().first in 1_968L + ESTABILIDADE_DA_DICA_MS..2_016L + ESTABILIDADE_DA_DICA_MS)
    }

    @Test
    fun `os quadros de outra ronda nao dao dicas`() = runTest {
        assertEquals(emptyList<Dica?>(), ditas(quadrosAte(2_000) { quadro(0.0, indiceDaRonda = 3) }).map { it.second })
        assertEquals(emptyList<Dica?>(), ditas(quadrosAte(2_000) { null }).map { it.second })
    }

    @Test
    fun `quando o circuito se conclui a dica desaparece`() = runTest {
        val concluido = QuadroDoCircuito(0, desafio, Esfera(x = 0.9, y = 0.9), Percurso(ativos = listOf("e1"), concluido = true))
        val ditas = ditas(quadrosAte(3_000) { t -> if (t < 1_000) dentroDoNo else concluido })
        assertEquals(listOf(Dica.Ficar(1), null), ditas.map { it.second })
    }
}
