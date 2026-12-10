package pt.ipt.aperturequiz.ui.tema

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * O contraste das duas paletas, medido pela fórmula das normas de acessibilidade (WCAG 2.1): texto
 * normal precisa de pelo menos 4,5 para 1 sobre o fundo; contornos e elementos gráficos, de 3 para 1.
 * Conta também o que está por trás do texto quando o fundo não é liso (as linhas dos padrões).
 */
class CoresTest {
    private fun contraste(a: Color, b: Color): Double {
        val clara = maxOf(a.luminance(), b.luminance()) + 0.05
        val escura = minOf(a.luminance(), b.luminance()) + 0.05
        return (clara / escura).toDouble()
    }

    private fun conferir(nome: String, cores: ColorScheme, decoracao: CoresDeDecoracao) {
        fun minimo(oQue: String, frente: Color, fundo: Color, razao: Double) {
            val medido = contraste(frente, fundo)
            assertTrue("$nome: $oQue tem contraste ${"%.2f".format(medido)}, abaixo de $razao", medido >= razao)
        }
        // Texto sobre os fundos em que aparece.
        minimo("texto sobre o fundo", cores.onSurface, cores.surface, 7.0)
        minimo("texto secundário sobre o fundo", cores.onSurfaceVariant, cores.surface, 4.5)
        minimo("texto secundário sobre a superfície variante", cores.onSurfaceVariant, cores.surfaceVariant, 4.5)
        minimo("texto sobre os cartões", cores.onSurface, cores.surfaceContainerHighest, 7.0)
        minimo("destaque usado como texto (botões de texto)", cores.primary, cores.surface, 4.5)
        minimo("texto do botão principal", cores.onPrimary, cores.primary, 4.5)
        minimo("texto sobre o destaque suave", cores.onPrimaryContainer, cores.primaryContainer, 4.5)
        minimo("ativado usado como texto", cores.secondary, cores.surface, 4.5)
        minimo("texto sobre o ativado", cores.onSecondary, cores.secondary, 4.5)
        minimo("texto sobre a linha do próprio jogador", cores.onSecondaryContainer, cores.secondaryContainer, 4.5)
        minimo("erro usado como texto", cores.error, cores.surface, 4.5)
        minimo("texto sobre o erro", cores.onError, cores.error, 4.5)
        minimo("texto do aviso de erro", cores.onErrorContainer, cores.errorContainer, 4.5)
        minimo("texto dos avisos discretos", cores.inverseOnSurface, cores.inverseSurface, 4.5)
        // Contornos e peças do jogo.
        minimo("contornos", cores.outline, cores.surface, 3.0)
        minimo("alvo atual do circuito", cores.primary, cores.surface, 3.0)
        minimo("esfera", cores.onSurface, cores.surfaceVariant, 3.0)

        // Os componentes próprios (campos, placas, molduras, interruptor): cada par de cores que usam.
        minimo("texto escrito num campo", cores.onSurface, cores.surfaceContainerLowest, 7.0)
        minimo("opção bloqueada e alternativa por escolher no seletor", cores.onSurfaceVariant, cores.surfaceContainerLowest, 4.5)
        minimo("contorno dos campos e das opções", cores.outline, cores.surfaceContainerLowest, 3.0)
        minimo("campo em foco: contorno e cantos de visor", cores.primary, cores.surfaceContainerLowest, 3.0)
        minimo("botão principal inativo", cores.onSurfaceVariant, cores.surfaceContainerHigh, 4.5)
        minimo("texto dentro de uma moldura", cores.onSurface, cores.surfaceContainerLow, 7.0)
        minimo("texto secundário dentro de uma moldura", cores.onSurfaceVariant, cores.surfaceContainerLow, 4.5)
        minimo("botões de texto dentro de uma moldura (diálogo)", cores.primary, cores.surfaceContainerLow, 4.5)
        minimo("filete e ornamentos de uma moldura", cores.outline, cores.surfaceContainerLow, 3.0)
        minimo("sinal e filete de um aviso", cores.error, cores.errorContainer, 3.0)
        minimo("estrela do aviso discreto", cores.inversePrimary, cores.inverseSurface, 3.0)
        minimo("planeta do interruptor desligado", cores.onSurfaceVariant, cores.surface, 3.0)
        minimo("coroa de louros do pódio", cores.primary, cores.surface, 3.0)

        // O fundo dos ecrãs não é liso: tem um padrão de linhas, e o texto passa por cima delas. O
        // contraste tem de chegar também aí, no pior sítio: em cima de uma linha.
        val textosSobreOFundo = mapOf(
            "texto" to cores.onSurface,
            "texto secundário" to cores.onSurfaceVariant,
            "destaque usado como texto" to cores.primary,
            "ativado usado como texto" to cores.secondary,
            "erro usado como texto" to cores.error,
        )
        for ((oQue, cor) in textosSobreOFundo) minimo("$oQue em cima de uma linha do padrão do fundo", cor, decoracao.tracoDoFundo, 4.5)

        // Na arena, as peças passam por cima das linhas da carta celeste.
        val pecasDaArena = mapOf(
            "nó por ativar" to cores.outline,
            "alvo atual" to cores.primary,
            "nó ativado" to cores.secondary,
            "esfera" to cores.onSurface,
        )
        for ((oQue, cor) in pecasDaArena) minimo("$oQue em cima de uma linha da carta da arena", cor, decoracao.tracoDaArena, 3.0)

        // A esfera passa por cima de nós já ativados, que são discos cheios: não se desenha
        // diretamente sobre eles (não tinha contraste), mas sobre um disco da cor do fundo.
        minimo("esfera sobre o disco que a separa do resto", cores.onSurface, cores.surface, 3.0)
        minimo("disco da esfera sobre um nó ativado", cores.surface, cores.secondary, 3.0)
        minimo("disco da esfera sobre o alvo atual", cores.surface, cores.primary, 3.0)

        // E os dois padrões têm de se ver: não vale resolver o contraste apagando-os.
        minimo("padrão do fundo", decoracao.tracoDoFundo, cores.surface, 1.08)
        minimo("carta da arena", decoracao.tracoDaArena, cores.surface, 1.25)
    }

    @Test
    fun `a carta celeste tem contraste suficiente`() = conferir("carta celeste", CartaCeleste, DecoracaoDaCartaCeleste)

    @Test
    fun `o ceu noturno tem contraste suficiente`() = conferir("céu noturno", CeuNoturno, DecoracaoDoCeuNoturno)

    @Test
    fun `os dois temas usam as mesmas funcoes com valores diferentes`() {
        assertTrue(CartaCeleste.surface.luminance() > 0.7f)
        assertTrue(CeuNoturno.surface.luminance() < 0.05f)
        // O fundo escuro é azul, não roxo: mais azul do que vermelho.
        assertTrue(CeuNoturno.surface.blue > CeuNoturno.surface.red * 2)
    }
}
