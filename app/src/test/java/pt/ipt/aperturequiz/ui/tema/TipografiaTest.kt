package pt.ipt.aperturequiz.ui.tema

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Num texto em versaletes, os algarismos (e só eles) passam para a letra de texto. */
class TipografiaTest {

    private fun trocos(texto: String) = texto.comAlgarismosLegiveis().spanStyles.map { texto.substring(it.start, it.end) to it.item.fontFamily }

    @Test
    fun `cada seguida de algarismos muda de letra, e as palavras nao`() {
        assertEquals(listOf("1" to LetraDeTexto, "3" to LetraDeTexto), trocos("Ronda 1 de 3"))
        assertEquals(listOf("10" to LetraDeTexto), trocos("10 jogadores"))
        assertEquals(listOf("2026" to LetraDeTexto), trocos("Circuito 2026"))
    }

    @Test
    fun `um texto sem algarismos fica como estava, e o texto nunca muda`() {
        assertTrue("Classificação".comAlgarismosLegiveis().spanStyles.isEmpty())
        assertTrue("".comAlgarismosLegiveis().spanStyles.isEmpty())
        for (texto in listOf("Fim da ronda 2", "Classificação", "1.º", "")) assertEquals(texto, texto.comAlgarismosLegiveis().text)
    }
}
