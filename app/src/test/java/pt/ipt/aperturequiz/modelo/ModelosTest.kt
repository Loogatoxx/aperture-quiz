package pt.ipt.aperturequiz.modelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelosTest {
    private val lista = listOf(Pontuacao("Ana", 10.0), Pontuacao("Bruno", 30.0), Pontuacao("Carla", 10.0), Pontuacao("Dino", 0.0))

    @Test
    fun `porPontos ordena por pontos e mantem a ordem recebida nos empates`() {
        assertEquals(listOf("Bruno", "Ana", "Carla", "Dino"), lista.porPontos().map { it.nome })
        assertEquals(emptyList<Pontuacao>(), emptyList<Pontuacao>().porPontos())
    }

    @Test
    fun `lugares com empates saltam a posicao seguinte`() {
        assertEquals(listOf(1, 2, 2, 4), lista.porPontos().lugares())
        assertEquals(listOf(1, 1, 1), listOf(Pontuacao("a", 5.0), Pontuacao("b", 5.0), Pontuacao("c", 5.0)).lugares())
        assertEquals(emptyList<Int>(), emptyList<Pontuacao>().lugares())
    }

    @Test
    fun `o lugar de um jogador so se diz quando o nome aparece uma unica vez`() {
        val final = listOf(Pontuacao("Eva", 30.0), Pontuacao("Rui", 10.0), Pontuacao("Ana", 10.0), Pontuacao("Rui", 0.0))
        assertEquals(1, final.lugarDe("Eva"))
        // Empatada com o Rui de cima: fica no mesmo lugar que ele.
        assertEquals(2, final.lugarDe("Ana"))
        // Dois jogadores com o mesmo nome: não se sabe qual deles é este.
        assertNull(final.lugarDe("Rui"))
        // Quem não está na lista (perdeu a ligação antes do fim) não tem lugar.
        assertNull(final.lugarDe("Zé"))
        assertNull(emptyList<Pontuacao>().lugarDe("Ana"))
    }

    @Test
    fun `um nome so serve para dizer quem e o jogador quando aparece uma unica vez`() {
        val nomes = listOf("Eva", "Rui", "Ana", "Rui")
        assertEquals("Ana", nomes.inequivoco("Ana"))
        assertNull(nomes.inequivoco("Rui"))
        assertNull(nomes.inequivoco("Zé"))
        assertNull(nomes.inequivoco(null))
        assertNull(emptyList<String>().inequivoco("Ana"))
    }

    @Test
    fun `comoPontos nao mostra casas decimais quando o valor e inteiro`() {
        assertEquals("200", 200.0.comoPontos())
        assertEquals("0", 0.0.comoPontos())
        assertEquals("17,5", 17.5.comoPontos())
        assertEquals("17,3", 17.26.comoPontos())
        assertEquals("18", 17.96.comoPontos())
        assertEquals("-5", (-5.0).comoPontos())
        assertEquals("-2,5", (-2.5).comoPontos())
        assertEquals("0,2", 0.15.comoPontos())
        assertEquals("0", (-0.04).comoPontos())
    }

    @Test
    fun `comoPontos nunca usa notacao cientifica nem rebenta com valores estranhos`() {
        assertEquals("10000000", 10_000_000.0.comoPontos())
        assertEquals("10000000,5", 10_000_000.5.comoPontos())
        assertEquals("123456789012", 123_456_789_012.0.comoPontos())
        assertEquals("100000000000000000000", 1e20.comoPontos())
        assertEquals("-100000000000000000000", (-1e20).comoPontos())
        assertEquals("0", 1e-9.comoPontos())
        assertEquals("—", Double.NaN.comoPontos())
        assertEquals("—", Double.POSITIVE_INFINITY.comoPontos())
        assertEquals("—", Double.NEGATIVE_INFINITY.comoPontos())
    }
}
