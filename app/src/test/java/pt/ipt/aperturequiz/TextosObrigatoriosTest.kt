package pt.ipt.aperturequiz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * As frases que o enunciado dita à letra, e as mensagens de erro que exige em português. Lê
 * `strings.xml` diretamente, para um descuido num texto não passar sem ninguém dar por isso.
 */
class TextosObrigatoriosTest {
    private val textos: Map<String, String> by lazy {
        val ficheiro = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/res/values/strings.xml") }
            .firstOrNull { it.isFile } ?: error("não encontrei strings.xml")
        val elementos = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ficheiro).getElementsByTagName("string")
        (0 until elementos.length).associate { elementos.item(it).attributes.getNamedItem("name").nodeValue to elementos.item(it).textContent }
    }

    private fun texto(nome: String) = textos[nome] ?: error("falta o texto «$nome» em strings.xml")

    @Test
    fun `as frases que o enunciado dita a letra`() {
        assertEquals("Código de criação inválido", texto("aviso_codigo_de_criacao_invalido"))
        assertEquals("Tipo não suportado nesta versão", texto("ronda_nao_suportada"))
        assertEquals("Começar Jogo", texto("lobby_comecar"))
    }

    @Test
    fun `as mensagens de erro exigidas existem e dizem o que aconteceu`() {
        assertTrue(texto("aviso_sala_inexistente").startsWith("Sala inexistente"))
        assertTrue(texto("aviso_sala_cheia").startsWith("Sala cheia"))
        assertTrue(texto("aviso_sessao_expirada").startsWith("Sessão expirada"))
        assertTrue(texto("podio_sessao_terminada").contains("sessão já terminou"))
    }

    @Test
    fun `nenhum texto ficou vazio nem com marcas de formatacao por fechar`() {
        assertTrue(textos.size > 60)
        for ((nome, valor) in textos) {
            assertTrue("«$nome» está vazio", valor.isNotBlank())
            // Um «%» que não seja de um argumento (%1$d, %1$s) rebenta ao formatar o texto.
            assertTrue("«$nome» tem um % solto: $valor", Regex("%(?!\\d\\$[ds])").find(valor) == null)
        }
    }
}
