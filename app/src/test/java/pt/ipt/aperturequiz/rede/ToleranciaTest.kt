package pt.ipt.aperturequiz.rede

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ipt.aperturequiz.modelo.Alvo
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import pt.ipt.aperturequiz.modelo.DesafioEscolha
import pt.ipt.aperturequiz.modelo.DesafioNaoSuportado
import pt.ipt.aperturequiz.modelo.FaseSala
import pt.ipt.aperturequiz.modelo.Opcao
import pt.ipt.aperturequiz.modelo.OpcaoCerta
import pt.ipt.aperturequiz.modelo.Pontuacao

/**
 * O que o servidor ainda não enviou, mas pode vir a enviar: as formas do enunciado que diferem das
 * reais, campos novos, campos em falta, tipos trocados. Nada disto pode partir a aplicação.
 */
class ToleranciaTest {

    private fun desafio(json: String) = (lerMensagem("""{"t":"round_start","d":{"round_idx":0,"challenge":$json}}""") as MensagemServidor.InicioRonda).desafio

    @Test
    fun `ignoreUnknownKeys esta ligado`() {
        assertTrue(JsonQuiz.configuration.ignoreUnknownKeys)
    }

    @Test
    fun `campos desconhecidos sao ignorados em todos os niveis da mensagem`() {
        val lida = lerMensagem(
            """{"t":"round_end","novo":1,"d":{"round_idx":2,"extra":{"a":[1,2]},"correct_option":{"id":"A","text":"Sim","ids":["A"],"texts":["Sim"],"cor":"azul"},
               "scores":[{"name":"Ana","score":10,"correct":1,"medalha":"ouro"}]}}""",
        )
        assertEquals(MensagemServidor.FimRonda(2, OpcaoCerta(listOf("A"), listOf("Sim")), listOf(Pontuacao("Ana", 10.0))), lida)
    }

    @Test
    fun `tipo de mensagem desconhecido e ignorado sem erro`() {
        assertEquals(MensagemServidor.Desconhecida("confetti"), lerMensagem("""{"t":"confetti","d":{"cor":"azul"}}"""))
        assertEquals(MensagemServidor.Desconhecida("answer_distribution"), lerMensagem("""{"t":"answer_distribution"}"""))
    }

    @Test
    fun `o que nao e uma mensagem valida fica ilegivel, sem excecoes`() {
        for (texto in listOf("", "isto não é JSON", "[1,2]", "42", "null", """{"d":{}}""", """{"t":5,"d":{}}""", """{"t":"lobby","d":[1]}""", """{"t":"round_start","d":{}}""", """{"t":"round_end","d":{"round_idx":"x"}}""")) {
            assertTrue("devia ser ilegível: $texto", lerMensagem(texto) is MensagemServidor.Ilegivel)
        }
    }

    @Test
    fun `o campo d pode faltar ou vir a null`() {
        assertEquals(MensagemServidor.Pong, lerMensagem("""{"t":"pong","d":null}"""))
        assertEquals(MensagemServidor.Pong, lerMensagem("""{"t":"pong","d":{}}"""))
        assertEquals(MensagemServidor.Lobby(emptyList()), lerMensagem("""{"t":"lobby"}"""))
        assertEquals(MensagemServidor.FimJogo(emptyList()), lerMensagem("""{"t":"game_over"}"""))
    }

    @Test
    fun `round_end de circuito na forma do enunciado, com id e text a null`() {
        val lida = lerMensagem("""{"t":"round_end","d":{"round_idx":1,"correct_option":{"ids":[],"texts":[],"id":null,"text":null},"scores":[]}}""")
        assertEquals(MensagemServidor.FimRonda(1, OpcaoCerta(emptyList(), emptyList()), emptyList()), lida)
        val semOpcao = lerMensagem("""{"t":"round_end","d":{"round_idx":1}}""")
        assertEquals(MensagemServidor.FimRonda(1, OpcaoCerta(emptyList(), emptyList()), emptyList()), semOpcao)
    }

    @Test
    fun `round_end com correct_option de outra forma nao se perde`() {
        // Se a resposta certa vier com uma forma inesperada, a ronda acaba na mesma e a classificação aparece.
        for (opcao in listOf("\"\"", "\"A\"", "[]", "[\"A\"]", "5", "true", "null")) {
            val lida = lerMensagem("""{"t":"round_end","d":{"round_idx":4,"correct_option":$opcao,"scores":[{"name":"Ana","score":10}]}}""")
            assertEquals("correct_option = $opcao", MensagemServidor.FimRonda(4, OpcaoCerta(emptyList(), emptyList()), listOf(Pontuacao("Ana", 10.0))), lida)
        }
    }

    @Test
    fun `a resposta certa pode vir so em id ou so em ids`() {
        val soId = lerMensagem("""{"t":"round_end","d":{"round_idx":0,"correct_option":{"id":"B","text":"Dois"}}}""") as MensagemServidor.FimRonda
        assertEquals(OpcaoCerta(listOf("B"), listOf("Dois")), soId.certa)
        val varias = lerMensagem("""{"t":"round_end","d":{"round_idx":0,"correct_option":{"ids":["A","C"],"texts":["Um","Três"],"id":"A","text":"Um"}}}""") as MensagemServidor.FimRonda
        assertEquals(OpcaoCerta(listOf("A", "C"), listOf("Um", "Três")), varias.certa)
    }

    @Test
    fun `numeros inteiros, decimais ou entre aspas sao aceites`() {
        val ronda = lerMensagem("""{"t":"round_start","d":{"round_idx":"2","total_rounds":8.0,"time_s":"30","challenge":{"type":"multiple_choice","prompt":"P","options":[{"id":1,"text":"Um"},{"id":true,"text":"Sim"}]}}}""") as MensagemServidor.InicioRonda
        assertEquals(2, ronda.indice)
        assertEquals(8, ronda.total)
        assertEquals(30.0, ronda.tempoS!!, 0.0)
        // Um id que venha como número ou booleano é devolvido ao servidor como texto.
        assertEquals(listOf(Opcao("1", "Um"), Opcao("true", "Sim")), (ronda.desafio as DesafioEscolha).opcoes)
        assertEquals(MensagemServidor.PontosCircuito(1, 17.5), lerMensagem("""{"t":"circuit_score","d":{"round_idx":1.0,"points":17.5}}"""))
        assertEquals(MensagemServidor.RespostaAceite(false, 3), lerMensagem("""{"t":"answer_ack","d":{"accepted":"false","round":"3"}}"""))
    }

    @Test
    fun `a duracao vem da ronda e, na falta dela, do desafio`() {
        val soNoDesafio = lerMensagem("""{"t":"round_start","d":{"round_idx":0,"challenge":{"type":"multiple_choice","prompt":"P","time_s":25,"options":[{"id":"a","text":"A"}]}}}""") as MensagemServidor.InicioRonda
        assertEquals(25.0, soNoDesafio.tempoS!!, 0.0)
        assertNull(soNoDesafio.total)
        val semDuracao = lerMensagem("""{"t":"round_start","d":{"round_idx":0,"time_s":0,"challenge":{"type":"multiple_choice","prompt":"P","options":[{"id":"a","text":"A"}]}}}""") as MensagemServidor.InicioRonda
        assertNull(semDuracao.tempoS)
        // Uma duração que não serve na ronda (zero, negativa, texto) não tapa a do desafio.
        for (naRonda in listOf("0", "-5", "\"depressa\"", "null")) {
            val lida = lerMensagem("""{"t":"round_start","d":{"round_idx":0,"time_s":$naRonda,"challenge":{"type":"multiple_choice","prompt":"P","time_s":20,"options":[{"id":"a","text":"A"}]}}}""") as MensagemServidor.InicioRonda
            assertEquals("time_s = $naRonda", 20.0, lida.tempoS!!, 0.0)
        }
        // Uma duração absurda (mais de um dia) não vira um prazo: a ronda fica sem contagem local.
        for (absurda in listOf("1e18", "86401", "1e300")) {
            val lida = lerMensagem("""{"t":"round_start","d":{"round_idx":0,"time_s":$absurda,"challenge":{"type":"multiple_choice","prompt":"P","options":[{"id":"a","text":"A"}]}}}""") as MensagemServidor.InicioRonda
            assertNull("time_s = $absurda", lida.tempoS)
        }
        val asDuas = lerMensagem("""{"t":"round_start","d":{"round_idx":0,"time_s":45.0,"challenge":{"type":"multiple_choice","prompt":"P","time_s":20,"options":[{"id":"a","text":"A"}]}}}""") as MensagemServidor.InicioRonda
        assertEquals(45.0, asDuas.tempoS!!, 0.0)
    }

    @Test
    fun `uma opcao sem identificador fica fora da pergunta`() {
        // Sem id não se consegue responder com ela: enviar «answer» com um id vazio seria gastar a única resposta.
        val lido = desafio("""{"type":"multiple_choice","prompt":"P","options":[{"id":"","text":"Vazio"},{"id":"a","text":"A"},{"id":"  ","text":"Branco"},{"text":"Sem id"},{"id":null,"text":"Null"},{"id":"b"}]}""") as DesafioEscolha
        assertEquals(listOf(Opcao("a", "A"), Opcao("b", "b")), lido.opcoes)
        // Se nenhuma opção se aproveitar, a pergunta não se consegue jogar.
        assertEquals(DesafioNaoSuportado(null, "P", null, "multiple_choice"), desafio("""{"type":"multiple_choice","prompt":"P","options":[{"id":"","text":"Vazio"}]}"""))
    }

    @Test
    fun `um jogador mal formado numa lista e posto de parte sem perder os outros`() {
        val lida = lerMensagem("""{"t":"lobby","d":{"players":[{"name":"Ana","score":5},"lixo",{"score":3},{"name":"","score":1},{"name":"Rui"},null,{"name":"Eva","score":"x"}]}}""")
        assertEquals(MensagemServidor.Lobby(listOf(Pontuacao("Ana", 5.0), Pontuacao("Rui", 0.0), Pontuacao("Eva", 0.0))), lida)
        assertEquals(MensagemServidor.Lobby(emptyList()), lerMensagem("""{"t":"lobby","d":{"players":"nenhum"}}"""))
    }

    @Test
    fun `tipo de ronda desconhecido ou sem tipo fica nao suportado`() {
        assertEquals(DesafioNaoSuportado("x1", "Ordena", null, "ordering"), desafio("""{"id":"x1","type":"ordering","prompt":"Ordena","options":[{"id":"a","text":"A"}]}"""))
        assertEquals(DesafioNaoSuportado(null, "", null, ""), desafio("""{}"""))
        // Uma escolha múltipla sem opções não se consegue jogar.
        assertEquals(DesafioNaoSuportado(null, "P", null, "multiple_choice"), desafio("""{"type":"multiple_choice","prompt":"P","options":[]}"""))
    }

    @Test
    fun `descricao vazia, nula ou ausente e sempre null`() {
        for (descricao in listOf(""""description":null,""", """"description":"",""", """"description":"   ",""", "")) {
            assertNull(desafio("""{"type":"multiple_choice",$descricao"prompt":"P","options":[{"id":"a","text":"A"}]}""").descricao)
        }
    }

    @Test
    fun `texto com HTML chega intacto, para ser mostrado como texto simples`() {
        val malicioso = """<b onclick=\"x()\">Olá</b><script>alert(1)</script>"""
        val lido = desafio("""{"type":"multiple_choice","prompt":"$malicioso","description":"<i>d</i>","options":[{"id":"a","text":"<img src=x>"}]}""") as DesafioEscolha
        assertEquals("""<b onclick="x()">Olá</b><script>alert(1)</script>""", lido.enunciado)
        assertEquals("<i>d</i>", lido.descricao)
        assertEquals("<img src=x>", lido.opcoes.single().texto)
    }

    @Test
    fun `circuito na forma do enunciado`() {
        val lido = desafio(
            """{"id":"ec1","type":"energy_circuit","prompt":"Ativa os nós","description":"Inclina o telemóvel","media":null,"time_s":45,"options":[],
               "params":{"energy_points":[{"id":"e1","x":0.25,"y":0.30,"radius":0.06},{"id":"e2","x":0.70,"y":0.45,"radius":0.06},{"id":"e3","x":0.40,"y":0.75,"radius":0.06}],
               "goal":{"x":0.80,"y":0.85,"radius":0.08},"hold_ms":1000},"fallback":null}""",
        )
        assertEquals(
            DesafioCircuito("ec1", "Ativa os nós", "Inclina o telemóvel", listOf(Alvo("e1", 0.25, 0.3, 0.06, 1000), Alvo("e2", 0.7, 0.45, 0.06, 1000), Alvo("e3", 0.4, 0.75, 0.06, 1000)), Alvo("goal", 0.8, 0.85, 0.08, 1000)),
            lido,
        )
    }

    @Test
    fun `circuito com valores em falta usa os valores por omissao`() {
        val lido = desafio("""{"type":"energy_circuit","prompt":"C","params":{"energy_points":[{"id":"e1","x":1.4,"y":-0.2},{"id":"e2","x":0.5,"y":0.5,"radius":0,"hold_ms":2500}],"goal":{"x":0.9,"y":0.9}}}""") as DesafioCircuito
        // Sem hold_ms: 1000 ms. Sem raio ou com raio 0: 0.04. Coordenadas fora de 0..1: encostadas ao limite.
        assertEquals(listOf(Alvo("e1", 1.0, 0.0, 0.04, 1000), Alvo("e2", 0.5, 0.5, 0.04, 2500)), lido.nos)
        assertEquals(Alvo("goal", 0.9, 0.9, 0.04, 1000), lido.meta)
        val semNos = desafio("""{"type":"energy_circuit","prompt":"C","params":{"energy_points":[],"goal":{"x":0.5,"y":0.5,"radius":0.1},"hold_ms":"300"}}""") as DesafioCircuito
        assertEquals(emptyList<Alvo>(), semNos.nos)
        assertEquals(300L, semNos.meta.permanenciaMs)
    }

    @Test
    fun `tempos de permanencia estranhos nunca dao zero nem numeros absurdos`() {
        fun permanencias(geral: String, doNo: String): Pair<Long, Long> {
            val lido = desafio("""{"type":"energy_circuit","prompt":"C","params":{"hold_ms":$geral,"energy_points":[{"id":"e1","x":0.2,"y":0.2,"hold_ms":$doNo}],"goal":{"x":0.5,"y":0.5}}}""") as DesafioCircuito
            return lido.meta.permanenciaMs to lido.nos.single().permanenciaMs
        }
        // Valores com casas decimais são arredondados; o que der menos de 1 ms cai no valor por omissão.
        assertEquals(2501L to 1L, permanencias("2500.6", "0.5"))
        assertEquals(1000L to 1000L, permanencias("0.4", "0"))
        assertEquals(1000L to 1000L, permanencias("-300", "\"muito\""))
        // Um valor enorme é engano: o nó herda o tempo geral, e o geral cai no valor por omissão.
        assertEquals(1000L to 1000L, permanencias("1e30", "1e300"))
        assertEquals(600_000L to 600_000L, permanencias("600000", "600001"))
        assertEquals(750L to 750L, permanencias("\"750\"", "null"))
    }

    @Test
    fun `um raio maior do que a arena deixa o circuito por jogar`() {
        fun comRaio(doNo: String, daMeta: String) =
            desafio("""{"type":"energy_circuit","prompt":"C","params":{"energy_points":[{"id":"e1","x":0.2,"y":0.2,"radius":$doNo}],"goal":{"x":0.5,"y":0.5,"radius":$daMeta}}}""")
        assertEquals(DesafioNaoSuportado(null, "C", null, "energy_circuit"), comRaio("50", "0.1"))
        assertEquals(DesafioNaoSuportado(null, "C", null, "energy_circuit"), comRaio("0.05", "1e300"))
        assertEquals(DesafioNaoSuportado(null, "C", null, "energy_circuit"), comRaio("1.01", "0.1"))
        // O lado inteiro da arena ainda é um raio normalizado; zero, negativo ou ilegível dá o valor por omissão.
        val noLimite = comRaio("1.0", "-3") as DesafioCircuito
        assertEquals(1.0, noLimite.nos.single().raio, 0.0)
        assertEquals(0.04, noLimite.meta.raio, 0.0)
        assertEquals(0.04, (comRaio("\"grande\"", "0.2") as DesafioCircuito).nos.single().raio, 0.0)
    }

    @Test
    fun `circuito que nao se consegue jogar fica nao suportado`() {
        val semMeta = """{"type":"energy_circuit","prompt":"C","params":{"energy_points":[{"id":"e1","x":0.1,"y":0.1}]}}"""
        val noSemId = """{"type":"energy_circuit","prompt":"C","params":{"energy_points":[{"x":0.1,"y":0.1}],"goal":{"x":0.5,"y":0.5}}}"""
        val noSemPosicao = """{"type":"energy_circuit","prompt":"C","params":{"energy_points":[{"id":"e1","x":"?"}],"goal":{"x":0.5,"y":0.5}}}"""
        val semParams = """{"type":"energy_circuit","prompt":"C"}"""
        for (json in listOf(semMeta, noSemId, noSemPosicao, semParams)) {
            assertEquals(DesafioNaoSuportado(null, "C", null, "energy_circuit"), desafio(json))
        }
    }

    @Test
    fun `fase da sala`() {
        fun fase(json: String) = (lerMensagem("""{"t":"state","d":$json}""") as MensagemServidor.Estado).sala.fase
        assertEquals(FaseSala.LOBBY, fase("""{"status":"lobby"}"""))
        assertEquals(FaseSala.A_JOGAR, fase("""{"status":"active"}"""))
        assertEquals(FaseSala.A_JOGAR, fase("""{"status":"running"}"""))
        assertEquals(FaseSala.TERMINADA, fase("""{"status":"finished"}"""))
        assertEquals(FaseSala.DESCONHECIDA, fase("""{"status":"paused"}"""))
        assertEquals(FaseSala.DESCONHECIDA, fase("""{}"""))
    }

    @Test
    fun `o texto do erro vem de msg ou de message`() {
        assertEquals(MensagemServidor.Erro("room full"), lerMensagem("""{"t":"error","d":{"msg":"room full"}}"""))
        assertEquals(MensagemServidor.Erro("already answered"), lerMensagem("""{"t":"error","d":{"message":"already answered"}}"""))
        assertEquals(MensagemServidor.Erro(""), lerMensagem("""{"t":"error","d":{}}"""))
    }

    @Test
    fun `as mensagens enviadas escapam o texto e limitam as coordenadas`() {
        assertEquals("""{"t":"join","d":{"name":"Zé \"o\" <b>"}}""", MensagensCliente.join("""Zé "o" <b>"""))
        assertEquals("""{"t":"answer","d":{"answer":"true"}}""", MensagensCliente.answer("true"))
        assertEquals("""{"t":"progress","d":{"round_idx":3,"x":1.0,"y":0.0,"active":[],"done":true}}""", MensagensCliente.progress(3, 1.7, -0.3, emptyList(), true))
        assertEquals("""{"t":"progress","d":{"round_idx":0,"x":0.1235,"y":0.5,"active":["e1","e2"],"done":false}}""", MensagensCliente.progress(0, 0.123456, 0.5, listOf("e1", "e2"), false))
        assertEquals(
            """{"t":"circuit_result","d":{"round_idx":2,"activated":3,"completed":true,"elapsed_ms":0,"x":0.81,"y":0.79,"ts":1730000017400}}""",
            MensagensCliente.circuitResult(2, 3, -5, 0.81, 0.79, 1730000017400),
        )
    }
}
