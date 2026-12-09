package pt.ipt.aperturequiz.rede

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ipt.aperturequiz.Capturas
import pt.ipt.aperturequiz.modelo.Alvo
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import pt.ipt.aperturequiz.modelo.DesafioEscolha
import pt.ipt.aperturequiz.modelo.DesafioNaoSuportado
import pt.ipt.aperturequiz.modelo.FaseSala
import pt.ipt.aperturequiz.modelo.Opcao
import pt.ipt.aperturequiz.modelo.OpcaoCerta
import pt.ipt.aperturequiz.modelo.Pontuacao
import pt.ipt.aperturequiz.modelo.porPontos

/** A leitura das mensagens, contra o que o servidor real enviou (docs/capturas). */
class MensagensReaisTest {

    private inline fun <reified T : MensagemServidor> ler(captura: String, tipo: String, quem: String? = "A", indice: Int = 0): T {
        val lida = lerMensagem(Capturas.recebidas(captura, tipo, quem)[indice])
        assertTrue("esperava ${T::class.simpleName} e veio $lida", lida is T)
        return lida as T
    }

    @Test
    fun `todas as mensagens gravadas se conseguem ler`() {
        var total = 0
        for (captura in Capturas.nomes) {
            for (texto in Capturas.recebidas(captura)) {
                val lida = lerMensagem(texto)
                assertTrue("mensagem ilegível em $captura: $texto -> $lida", lida !is MensagemServidor.Ilegivel)
                assertTrue("tipo desconhecido em $captura: $texto", lida !is MensagemServidor.Desconhecida)
                total++
            }
        }
        assertTrue("devia haver centenas de mensagens gravadas e há $total", total > 300)
    }

    @Test
    fun `lobby e state no lobby`() {
        val jogadores = listOf(Pontuacao("Ana Teste", 0.0), Pontuacao("Zé Teste", 0.0))
        assertEquals(jogadores, ler<MensagemServidor.Lobby>("partida_basics", "lobby", indice = 1).jogadores)

        val sala = ler<MensagemServidor.Estado>("partida_basics", "state", quem = "B").sala
        assertEquals("KB7R7", sala.codigo)
        assertEquals(FaseSala.LOBBY, sala.fase)
        assertEquals(jogadores, sala.jogadores)
        assertEquals(0, sala.rondaAtual)
        assertEquals(40, sala.lotacao)
    }

    @Test
    fun `state de quem reentra a meio do jogo traz a ronda em curso e os pontos a zero`() {
        val sala = ler<MensagemServidor.Estado>("circuito_sensors_queda", "state", quem = "B", indice = 1).sala
        assertEquals(FaseSala.A_JOGAR, sala.fase)
        assertEquals(1, sala.rondaAtual)
        assertEquals(listOf(Pontuacao("Ana Teste", 200.0), Pontuacao("Zé Teste", 0.0)), sala.jogadores)
    }

    @Test
    fun `state de uma sala terminada`() {
        val sala = ler<MensagemServidor.Estado>("reentradas_basics", "state", quem = "F").sala
        assertEquals(FaseSala.TERMINADA, sala.fase)
        assertEquals(3, sala.rondaAtual)
        assertEquals(4, sala.jogadores.size)
    }

    @Test
    fun `round_start de escolha multipla, com time_s decimal`() {
        val ronda = ler<MensagemServidor.InicioRonda>("partida_basics", "round_start")
        assertEquals(0, ronda.indice)
        assertEquals(3, ronda.total)
        assertEquals(20.0, ronda.tempoS!!, 0.0)
        assertEquals(
            DesafioEscolha("basics-1", "Quanto é 2 + 2?", null, listOf(Opcao("a", "3"), Opcao("b", "4"), Opcao("c", "5"))),
            ronda.desafio,
        )
    }

    @Test
    fun `round_start de true_false e tratado como tipo nao suportado`() {
        val ronda = ler<MensagemServidor.InicioRonda>("partida_basics", "round_start", indice = 2)
        assertEquals(2, ronda.indice)
        assertEquals(15.0, ronda.tempoS!!, 0.0)
        assertEquals(DesafioNaoSuportado("basics-3", "A água ferve a 100 °C ao nível do mar.", null, "true_false"), ronda.desafio)
    }

    @Test
    fun `round_start de circuito`() {
        val ronda = ler<MensagemServidor.InicioRonda>("partida_sensors", "round_start", indice = 1)
        assertEquals(1, ronda.indice)
        assertEquals(60.0, ronda.tempoS!!, 0.0)
        assertEquals(
            DesafioCircuito(
                id = "q_9956c323-85a1-48",
                enunciado = "Circuito de energia",
                descricao = "Mundo 2",
                nos = listOf(Alvo("e1", 0.25, 0.1, 0.04, 1000), Alvo("e2", 0.5, 0.1, 0.06, 1000), Alvo("e3", 0.28, 0.92, 0.06, 1000)),
                meta = Alvo("goal", 0.75, 0.8, 0.1, 1000),
            ),
            ronda.desafio,
        )
    }

    @Test
    fun `answer_ack, answer_count e circuit_score`() {
        assertEquals(MensagemServidor.RespostaAceite(true, 0), ler<MensagemServidor.RespostaAceite>("partida_basics", "answer_ack"))
        assertEquals(MensagemServidor.ContagemRespostas(1, 2), ler<MensagemServidor.ContagemRespostas>("partida_basics", "answer_count"))
        assertEquals(MensagemServidor.PontosCircuito(0, 200.0), ler<MensagemServidor.PontosCircuito>("partida_sensors", "circuit_score"))
    }

    @Test
    fun `round_end de uma pergunta traz a resposta certa e a classificacao`() {
        val fim = ler<MensagemServidor.FimRonda>("partida_basics", "round_end")
        assertEquals(0, fim.indice)
        assertEquals(OpcaoCerta(listOf("b"), listOf("4")), fim.certa)
        assertTrue(fim.certa.inclui("b"))
        assertEquals(listOf(Pontuacao("Zé Teste", 10.0), Pontuacao("Ana Teste", 0.0)), fim.pontuacoes)
    }

    @Test
    fun `round_end de um circuito traz a resposta certa vazia`() {
        val fim = ler<MensagemServidor.FimRonda>("partida_sensors", "round_end")
        assertEquals(OpcaoCerta(emptyList(), emptyList()), fim.certa)
        assertEquals(listOf(Pontuacao("Ana Teste", 200.0), Pontuacao("Zé Teste", 180.0)), fim.pontuacoes)
    }

    @Test
    fun `game_over nao vem ordenado e a aplicacao ordena`() {
        val fim = ler<MensagemServidor.FimJogo>("partida_basics", "game_over")
        assertEquals(listOf(Pontuacao("Ana Teste", 0.0), Pontuacao("Zé Teste", 20.0)), fim.pontuacoes)
        assertEquals(listOf(Pontuacao("Zé Teste", 20.0), Pontuacao("Ana Teste", 0.0)), fim.pontuacoes.porPontos())
    }

    @Test
    fun `player_left, error, pong sem d e circuit_state`() {
        assertEquals(MensagemServidor.JogadorSaiu("Ana Teste", 1), ler<MensagemServidor.JogadorSaiu>("partida_basics", "player_left", quem = "B"))
        assertEquals(MensagemServidor.Erro("round expired"), ler<MensagemServidor.Erro>("circuito_sensors", "error", quem = "B"))
        assertEquals("""{"t":"pong"}""", Capturas.recebidas("partida_basics", "pong").single())
        assertEquals(MensagemServidor.Pong, ler<MensagemServidor.Pong>("partida_basics", "pong"))
        assertEquals(MensagemServidor.EstadoCircuito, ler<MensagemServidor.EstadoCircuito>("partida_sensors", "circuit_state"))
    }

    @Test
    fun `as mensagens que a aplicacao envia tem a forma das que o servidor aceitou`() {
        assertEquals(Capturas.enviadas("partida_basics", "join").first(), MensagensCliente.join("Ana Teste"))
        assertEquals(Capturas.enviadas("partida_basics", "answer").first(), MensagensCliente.answer("a"))
        assertEquals(Capturas.enviadas("partida_basics", "ping").single(), MensagensCliente.ping())
        assertEquals(
            """{"t":"progress","d":{"round_idx":0,"x":0.2066,"y":0.2566,"active":["e1"],"done":false}}""",
            MensagensCliente.progress(0, 0.2066, 0.2566, listOf("e1"), false),
        )
        assertTrue(Capturas.enviadas("partida_sensors", "progress").contains(MensagensCliente.progress(0, 0.2066, 0.2566, listOf("e1"), false)))
        assertEquals(
            Capturas.enviadas("partida_sensors", "circuit_result").first(),
            MensagensCliente.circuitResult(indiceDaRonda = 0, ativados = 3, decorridoMs = 8723, x = 0.85, y = 0.8, agoraMs = 1796825043710),
        )
    }
}
