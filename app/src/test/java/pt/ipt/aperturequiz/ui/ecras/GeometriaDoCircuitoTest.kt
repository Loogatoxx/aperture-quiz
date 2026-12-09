package pt.ipt.aperturequiz.ui.ecras

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ipt.aperturequiz.modelo.Alvo
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import kotlin.math.hypot

/** O visor, o anel e as etiquetas dos números da arena: têm de caber e de não tapar as peças. */
class GeometriaDoCircuitoTest {
    private fun circuito(vararg nos: Alvo, meta: Alvo) = DesafioCircuito(id = "c", enunciado = "", descricao = null, nos = nos.toList(), meta = meta)

    // Os dois circuitos do nível «Sensores» do servidor real (docs/capturas/circuito_sensors.json).
    private val mundo1 = circuito(
        Alvo("e1", 0.15, 0.2, 0.06, 1000),
        Alvo("e2", 0.5, 0.55, 0.06, 1000),
        Alvo("e3", 0.28, 0.82, 0.06, 1000),
        meta = Alvo("goal", 0.85, 0.8, 0.12, 1000),
    )
    private val mundo2 = circuito(
        Alvo("e1", 0.25, 0.1, 0.04, 1000),
        Alvo("e2", 0.5, 0.1, 0.06, 1000),
        Alvo("e3", 0.28, 0.92, 0.06, 1000),
        meta = Alvo("goal", 0.75, 0.8, 0.1, 1000),
    )

    /** Os centros possíveis da etiqueta de cada nó: encostada ao círculo e encostada ao visor aberto. */
    private fun centrosDasEtiquetas(desafio: DesafioCircuito): List<List<Pair<Double, Double>>> {
        val cantos = cantosDasEtiquetas(desafio)
        return desafio.nos.mapIndexed { indice, no ->
            afastamentosDaEtiqueta(no.raio).map { no.x + cantos[indice].dx * it to no.y + cantos[indice].dy * it }
        }
    }

    @Test
    fun `nos circuitos reais as etiquetas ficam dentro do desenho e fora das outras pecas`() {
        for ((nome, desafio) in listOf("Mundo 1" to mundo1, "Mundo 2" to mundo2)) {
            val pecas = desafio.nos + desafio.meta
            centrosDasEtiquetas(desafio).forEachIndexed { indice, centros ->
                for ((x, y) in centros) {
                    val margem = margemDaArena(desafio)
                    for (v in listOf(x, y)) {
                        assertTrue("$nome, nó ${indice + 1}: etiqueta fora do desenho ($x, $y)", v - MEIA_ETIQUETA >= -margem && v + MEIA_ETIQUETA <= 1 + margem)
                    }
                    pecas.forEachIndexed { outro, peca ->
                        if (outro != indice) {
                            val distancia = hypot(x - peca.x, y - peca.y)
                            assertTrue("$nome, nó ${indice + 1}: etiqueta em cima da peça ${outro + 1}", distancia >= peca.raio + MEIA_ETIQUETA)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `nos circuitos reais a arena fica com a margem minima e nada sai do desenho`() {
        for ((nome, desafio) in listOf("Mundo 1" to mundo1, "Mundo 2" to mundo2)) {
            val margem = margemDaArena(desafio)
            assertEquals("$nome: a arena não precisa de encolher", MARGEM_MINIMA, margem, 0.0)
            for (peca in desafio.nos + desafio.meta) {
                // Nem com o visor todo aberto.
                val alcance = maxOf(visorAberto(peca.raio), alcanceDoAlvo(peca.raio))
                for (v in listOf(peca.x, peca.y)) {
                    assertTrue("$nome, ${peca.id}: o visor ou o anel saem do desenho", v - alcance >= -margem && v + alcance <= 1 + margem)
                }
            }
        }
    }

    @Test
    fun `um alvo grande encostado a uma parede faz a arena encolher em vez de ficar cortado`() {
        // Cabem inteiros na arena, mas os adornos saem dela mais do que a margem mínima.
        for (raio in listOf(0.2, 0.3, 0.45)) {
            val desafio = circuito(Alvo("e1", 0.5, 0.5, 0.05, 1000), meta = Alvo("goal", raio, 0.5, raio, 1000))
            val margem = margemDaArena(desafio)
            assertTrue("raio $raio: margem $margem", margem > MARGEM_MINIMA && margem <= MARGEM_MAXIMA)
            // O anel (com as marcas compridas) e o visor focado cabem; o visor aberto fecha-se ao espaço que houver.
            assertTrue("raio $raio: o anel sai do desenho", raio - alcanceDoAlvo(raio) >= -margem - 1e-9)
            assertTrue("raio $raio: o visor focado sai do desenho", raio - visorFocado(raio) >= -margem)
        }
    }

    @Test
    fun `a margem tem limites mesmo com medidas absurdas`() {
        assertEquals(MARGEM_MAXIMA, margemDaArena(circuito(meta = Alvo("goal", 0.5, 0.5, 1.0, 1000))), 0.0)
        assertEquals(MARGEM_MAXIMA, margemDaArena(circuito(meta = Alvo("goal", Double.NaN, 0.5, 0.1, 1000))), 0.0)
        assertEquals(MARGEM_MINIMA, margemDaArena(circuito(meta = Alvo("goal", 0.5, 0.5, 0.01, 1000))), 0.0)
    }

    @Test
    fun `o visor focado fica por fora do anel e o aberto por fora do focado`() {
        for (raio in listOf(0.04, 0.06, 0.1, 0.12, 0.2)) {
            assertTrue(raioDoAnel(raio) > raio)
            assertTrue(visorFocado(raio) > raioDoAnel(raio))
            assertTrue(visorAberto(raio) > visorFocado(raio))
        }
    }

    @Test
    fun `num canto da arena a etiqueta vai para dentro`() {
        // Um nó em cada canto oposto. Para fora não há espaço: a etiqueta vai para dentro, mesmo
        // ficando em cima do caminho pontilhado (que passa pela diagonal).
        val desafio = circuito(Alvo("e1", 0.08, 0.08, 0.06, 1000), Alvo("e2", 0.92, 0.92, 0.06, 1000), meta = Alvo("goal", 0.5, 0.5, 0.1, 1000))
        assertEquals(listOf(Canto(1, 1), Canto(-1, -1)), cantosDasEtiquetas(desafio))
        centrosDasEtiquetas(desafio).forEach { centros ->
            for ((x, y) in centros) assertTrue("etiqueta fora da arena ($x, $y)", x in 0.0..1.0 && y in 0.0..1.0)
        }
    }

    @Test
    fun `com dois nos lado a lado a etiqueta de um nao cai em cima do outro`() {
        // Dois nós quase encostados, na horizontal.
        val desafio = circuito(Alvo("e1", 0.4, 0.5, 0.06, 1000), Alvo("e2", 0.55, 0.5, 0.06, 1000), meta = Alvo("goal", 0.5, 0.85, 0.1, 1000))
        val pecas = desafio.nos + desafio.meta
        centrosDasEtiquetas(desafio).forEachIndexed { indice, centros ->
            // Encostada ao próprio nó (a primeira posição), a etiqueta não toca no vizinho.
            val (x, y) = centros.first()
            pecas.forEachIndexed { outro, peca ->
                if (outro != indice) assertTrue("nó ${indice + 1} em cima da peça ${outro + 1}", hypot(x - peca.x, y - peca.y) >= peca.raio + MEIA_ETIQUETA)
            }
        }
        // O da esquerda põe a etiqueta à esquerda; o da direita, à direita.
        val cantos = cantosDasEtiquetas(desafio)
        assertEquals(-1, cantos[0].dx)
        assertEquals(1, cantos[1].dx)
    }

    @Test
    fun `as etiquetas de dois nos vizinhos nao se tapam uma a outra`() {
        // Dois nós lado a lado junto à parede de cima: para as duas etiquetas, o melhor sítio é o
        // espaço por baixo, entre os nós. Só uma pode ficar com ele.
        val desafio = circuito(Alvo("e1", 0.15, 0.15, 0.06, 1000), Alvo("e2", 0.30, 0.15, 0.06, 1000), meta = Alvo("goal", 0.85, 0.85, 0.08, 1000))
        for (meiaEtiqueta in listOf(MEIA_ETIQUETA, 0.03, 0.06)) {
            val cantos = cantosDasEtiquetas(desafio, meiaEtiqueta)
            val posicoes = desafio.nos.mapIndexed { indice, no -> afastamentosDaEtiqueta(no.raio, meiaEtiqueta).map { no.x + cantos[indice].dx * it to no.y + cantos[indice].dy * it } }
            // Encostadas aos nós (as duas), e uma encostada ao visor com a outra encostada ao nó.
            for ((a, b) in listOf(0 to 0, 0 to 1, 1 to 0)) {
                val (xa, ya) = posicoes[0][a]
                val (xb, yb) = posicoes[1][b]
                assertTrue("etiquetas de lado $meiaEtiqueta em cima uma da outra ($a, $b)", hypot(xa - xb, ya - yb) >= 2 * meiaEtiqueta)
            }
        }
    }

    @Test
    fun `um circuito sem nos nao tem etiquetas`() {
        assertEquals(emptyList<Canto>(), cantosDasEtiquetas(circuito(meta = Alvo("goal", 0.5, 0.5, 0.1, 1000))))
    }
}
