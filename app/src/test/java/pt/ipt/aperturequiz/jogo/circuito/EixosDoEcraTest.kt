package pt.ipt.aperturequiz.jogo.circuito

import org.junit.Assert.assertEquals
import org.junit.Test

/** As leituras do acelerómetro passadas dos eixos do telemóvel para os eixos do ecrã. */
class EixosDoEcraTest {
    private fun noEcra(x: Float, y: Float, quartosDeVolta: Int): Pair<Float, Float> {
        var resultado = 0f to 0f
        comOsEixosDoEcra(x, y, quartosDeVolta) { ex, ey -> resultado = ex to ey }
        return resultado
    }

    /** Confere os dois eixos, um a um (um zero negativo conta como zero). */
    private fun confere(x: Float, y: Float, obtido: Pair<Float, Float>) {
        assertEquals("eixo x", x, obtido.first, 0f)
        assertEquals("eixo y", y, obtido.second, 0f)
    }

    @Test
    fun `com o ecra na posicao natural os eixos sao os do telemovel`() {
        confere(3f, -2f, noEcra(3f, -2f, 0))
        // Um valor que não seja nenhuma das quatro posições trata-se como a natural.
        confere(3f, -2f, noEcra(3f, -2f, 7))
        confere(3f, -2f, noEcra(3f, -2f, -1))
    }

    @Test
    fun `com o ecra rodado os eixos rodam com ele`() {
        // Uma leitura só no eixo x do aparelho. Com o ecrã a um quarto de volta, o eixo x do aparelho
        // fica ao longo do eixo y do ecrã (são as contas da documentação do Android para os sensores).
        confere(0f, 5f, noEcra(5f, 0f, 1))
        // Meia volta: tudo ao contrário.
        confere(-5f, 0f, noEcra(5f, 0f, 2))
        // Três quartos: o mesmo eixo, no sentido contrário.
        confere(0f, -5f, noEcra(5f, 0f, 3))
        // E o mesmo para o outro eixo.
        confere(-4f, 0f, noEcra(0f, 4f, 1))
        confere(0f, -4f, noEcra(0f, 4f, 2))
        confere(4f, 0f, noEcra(0f, 4f, 3))
    }

    @Test
    fun `quatro quartos de volta seguidos devolvem a leitura ao principio`() {
        var x = 1.5f
        var y = -0.5f
        repeat(4) {
            val (nx, ny) = noEcra(x, y, 1)
            x = nx
            y = ny
        }
        assertEquals(1.5f, x, 0f)
        assertEquals(-0.5f, y, 0f)
    }
}
