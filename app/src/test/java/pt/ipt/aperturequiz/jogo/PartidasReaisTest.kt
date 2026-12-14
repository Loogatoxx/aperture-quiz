package pt.ipt.aperturequiz.jogo

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import pt.ipt.aperturequiz.modelo.DesafioEscolha
import pt.ipt.aperturequiz.modelo.DesafioNaoSuportado
import pt.ipt.aperturequiz.modelo.FaseSala
import pt.ipt.aperturequiz.modelo.InfoSala
import pt.ipt.aperturequiz.modelo.Opcao
import pt.ipt.aperturequiz.modelo.Pontuacao
import pt.ipt.aperturequiz.rede.EventoLigacao
import pt.ipt.aperturequiz.rede.MensagensCliente
import pt.ipt.aperturequiz.rede.Resultado

/**
 * As partidas gravadas no servidor real (docs/capturas), repetidas através da máquina de estados:
 * cada mensagem recebida entra pela ordem e no instante em que chegou, e confere-se o ecrã em que
 * a aplicação fica e o que ela envia.
 */
class PartidasReaisTest {

    /** Começa como a aplicação começa depois de criar ou verificar a sala: a abrir a ligação. */
    private fun aLigar(nome: String, codigo: String, criador: Boolean) =
        Banco(EstadoJogo.AEntrar(nome, codigo, criador, PassoDeEntrada.A_LIGAR))

    /**
     * Repete os passos de um jogador. Antes de cada passo, se o prazo local da ronda já tiver
     * passado, entrega primeiro o aviso do relógio, como faria o MotorJogo. `aoEnviar` é chamado
     * quando o jogador gravado enviou uma mensagem, para o teste fazer a ação correspondente.
     */
    private fun repetir(banco: Banco, passos: List<Passo>, aoEnviar: (Banco, Passo) -> Unit = { _, _ -> }) {
        for (passo in passos) {
            (banco.estado as? EstadoJogo.EmRonda)?.ronda?.let { ronda ->
                if (ronda.prazoMs != null && passo.ms >= ronda.prazoMs) banco.dar(Evento.PrazoEsgotado(ronda.indice), ronda.prazoMs)
            }
            when (passo.tipo) {
                "ws_aberto" -> banco.daLigacao(EventoLigacao.Aberta, passo.ms)
                "ws_recebido" -> banco.receber(passo.texto!!, passo.ms)
                "ws_enviado" -> {
                    banco.agoraMs = passo.ms
                    aoEnviar(banco, passo)
                }
            }
        }
    }

    private fun campo(textoDaMensagem: String, nome: String) = Json.parseToJsonElement(textoDaMensagem).jsonObject.getValue("d").jsonObject.getValue(nome)

    @Test
    fun `partida so com perguntas, do join ao podio`() {
        val banco = aLigar("Ana Teste", "KB7R7", criador = true)
        val passos = passosDe("partida_basics", "A")

        repetir(banco, passos) { b, passo ->
            when (passo.t) {
                "answer" -> {
                    val antes = b.enviadas.size
                    b.dar(Evento.EscolherOpcao(campo(passo.texto!!, "answer").jsonPrimitive.content))
                    // A aplicação envia exatamente o que o servidor real aceitou.
                    assertEquals(listOf(passo.texto), b.enviadas.drop(antes))
                    // Um segundo toque não envia mais nada.
                    b.dar(Evento.EscolherOpcao("b"))
                    b.dar(Evento.EscolherOpcao("c"))
                    assertEquals(antes + 1, b.enviadas.size)
                }
            }
        }
        // O join segue logo que a ligação abre.
        assertEquals("""{"t":"join","d":{"name":"Ana Teste"}}""", banco.enviadas.first())
        assertEquals(1 + 2, banco.enviadas.size) // join e uma resposta em cada uma das duas perguntas

        // No fim: pódio ordenado por pontos, apesar de game_over vir desordenado.
        val podio = banco.estadoComo<EstadoJogo.Podio>()
        assertEquals(OrigemDoPodio.FIM_DO_JOGO, podio.origem)
        assertEquals(listOf(Pontuacao("Zé Teste", 20.0), Pontuacao("Ana Teste", 0.0)), podio.classificacao)
        assertEquals("Ana Teste", podio.nome)

        // Sair do pódio fecha a ligação com o código 1000 e volta ao início.
        val aoSair = banco.dar(Evento.Sair)
        assertTrue(Efeito.FecharLigacao in aoSair)
        assertEquals(EstadoJogo.Inicio(), banco.estado)
    }

    @Test
    fun `os ecras de uma partida so com perguntas, um a um`() {
        val banco = aLigar("Ana Teste", "KB7R7", criador = true)
        val passos = passosDe("partida_basics", "A")
        val recebidas = passos.filter { it.tipo == "ws_recebido" }

        banco.daLigacao(EventoLigacao.Aberta)
        assertEquals(PassoDeEntrada.A_ESPERA_DA_SALA, banco.estadoComo<EstadoJogo.AEntrar>().passo)

        // lobby chega antes de state: a entrada só fica concluída com state.
        banco.receber(recebidas[0].texto!!)
        assertTrue(banco.estado is EstadoJogo.AEntrar)
        banco.receber(recebidas[1].texto!!)
        val lobby = banco.estadoComo<EstadoJogo.NoLobby>()
        assertEquals(Sessao("KB7R7", "Ana Teste", criador = true), lobby.sala.sessao)
        assertEquals(listOf("Ana Teste"), lobby.sala.jogadores)

        // Entra o segundo jogador.
        banco.receber(recebidas[2].texto!!)
        assertEquals(listOf("Ana Teste", "Zé Teste"), banco.estadoComo<EstadoJogo.NoLobby>().sala.jogadores)

        // Quem criou a sala arranca o jogo; a ronda começa com round_start, com ou sem resposta HTTP.
        assertEquals(listOf(Efeito.Arrancar("KB7R7")), banco.dar(Evento.PedirArranque))
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.PedirArranque)) // segundo toque ignorado
        val inicio = recebidas.first { it.t == "round_start" }
        val aoComecar = banco.receber(inicio.texto!!, quandoMs = 1_000)
        val ronda = banco.estadoComo<EstadoJogo.EmRonda>().ronda
        assertEquals(0, ronda.indice)
        assertEquals(3, ronda.total)
        assertEquals(1_000L, ronda.inicioMs)
        assertEquals(21_000L, ronda.prazoMs) // 20 s depois de a mensagem chegar
        assertTrue(ronda.desafio is DesafioEscolha)
        assertTrue(Efeito.AgendarPrazo(0, 20_000) in aoComecar)
        assertEquals(FaseDaRonda.AJogar, ronda.fase)

        // Um toque que vem do ecrã de outra ronda (ainda a desaparecer) não responde a esta, mesmo
        // com um id de opção que também existe aqui.
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.EscolherOpcao("a", indiceDaRonda = 7), 1_500))
        assertEquals(FaseDaRonda.AJogar, banco.estadoComo<EstadoJogo.EmRonda>().ronda.fase)

        banco.dar(Evento.EscolherOpcao("a", indiceDaRonda = 0), 2_000)
        assertEquals(FaseDaRonda.RespostaEnviada("a"), banco.estadoComo<EstadoJogo.EmRonda>().ronda.fase)
        banco.receber(recebidas.first { it.t == "answer_ack" }.texto!!)
        assertEquals(FaseDaRonda.RespostaEnviada("a", Envio.ACEITE), banco.estadoComo<EstadoJogo.EmRonda>().ronda.fase)
        banco.receber(recebidas.first { it.t == "answer_count" }.texto!!)
        assertEquals(Respostas(1, 2), banco.estadoComo<EstadoJogo.EmRonda>().ronda.respostas)

        // O tempo local acaba: quem já respondeu continua à espera, sem mudar de fase.
        banco.dar(Evento.PrazoEsgotado(0), 21_000)
        assertEquals(FaseDaRonda.RespostaEnviada("a", Envio.ACEITE), banco.estadoComo<EstadoJogo.EmRonda>().ronda.fase)

        banco.receber(recebidas.first { it.t == "round_end" }.texto!!)
        val resultado = banco.estadoComo<EstadoJogo.FimDeRonda>().resultado
        assertEquals(Desfecho.Escolha(escolhida = Opcao("a", "3"), textosCertos = listOf("4"), acertou = false), resultado.desfecho)
        assertEquals(listOf(Pontuacao("Zé Teste", 10.0), Pontuacao("Ana Teste", 0.0)), resultado.classificacao)
    }

    @Test
    fun `ronda de tipo nao suportado, sem resposta ate ao fim do tempo`() {
        val banco = aLigar("Ana Teste", "KB7R7", criador = true)
        val passos = passosDe("partida_basics", "A")
        val inicioDaTerceira = passos.indexOfFirst { it.t == "round_start" && it.texto!!.contains("true_false") }
        repetir(banco, passos.take(inicioDaTerceira + 1))

        val ronda = banco.estadoComo<EstadoJogo.EmRonda>().ronda
        assertEquals(DesafioNaoSuportado("basics-3", "A água ferve a 100 °C ao nível do mar.", null, "true_false"), ronda.desafio)
        // Não há nada para escolher: um toque não envia resposta nenhuma.
        val antes = banco.enviadas.size
        banco.dar(Evento.EscolherOpcao("true"))
        assertEquals(antes, banco.enviadas.size)

        repetir(banco, passos.drop(inicioDaTerceira + 1).takeWhile { it.t != "game_over" })
        val resultado = banco.estadoComo<EstadoJogo.FimDeRonda>().resultado
        assertEquals(Desfecho.SemParticipacao, resultado.desfecho)
        assertEquals(2, resultado.indice)
    }

    @Test
    fun `partida com dois circuitos e uma pergunta`() {
        val banco = aLigar("Ana Teste", "896A2", criador = true)
        var ultimosAtivos = emptyList<String>()

        repetir(banco, passosDe("partida_sensors", "A")) { b, passo ->
            val ronda = (b.estado as? EstadoJogo.EmRonda)?.ronda ?: return@repetir
            when (passo.t) {
                // O jogador gravado declarou mais um nó: a simulação do circuito avisa a máquina de estados.
                "progress" -> {
                    val ativos = campo(passo.texto!!, "active").jsonArray.map { it.jsonPrimitive.content }
                    if (ativos != ultimosAtivos && !campo(passo.texto, "done").jsonPrimitive.content.toBoolean()) {
                        ultimosAtivos = ativos
                        b.dar(Evento.NosAtivados(ronda.indice, ativos))
                    }
                }
                "circuit_result" -> {
                    val x = campo(passo.texto!!, "x").jsonPrimitive.content.toDouble()
                    val y = campo(passo.texto, "y").jsonPrimitive.content.toDouble()
                    val ts = campo(passo.texto, "ts").jsonPrimitive.content.toLong()
                    val todos = (ronda.desafio as DesafioCircuito).nos.map { it.id }
                    val antes = b.enviadas.size
                    val efeitos = b.dar(Evento.MetaConcluida(ronda.indice, todos, x, y, instanteMs = b.agoraMs, tsMs = ts))
                    ultimosAtivos = emptyList()
                    // Primeiro o último progress, com done a true; depois o circuit_result, uma única vez.
                    val novas = b.enviadas.drop(antes)
                    assertEquals(MensagensCliente.progress(ronda.indice, x, y, todos, concluido = true), novas[0])
                    assertEquals(MensagensCliente.circuitResult(ronda.indice, 3, b.agoraMs - ronda.inicioMs, x, y, ts), novas[1])
                    assertEquals(2, novas.size)
                    assertTrue(Efeito.PararCircuito in efeitos)
                    // Só difere do que o jogador gravado enviou no tempo decorrido, que cada cliente mede à sua maneira.
                    val semTempo = Regex(""""elapsed_ms":\d+""")
                    assertEquals(passo.texto.replace(semTempo, ""), novas[1].replace(semTempo, ""))
                    // Uma segunda conclusão não volta a enviar nada.
                    b.dar(Evento.MetaConcluida(ronda.indice, todos, x, y, instanteMs = b.agoraMs, tsMs = ts))
                    assertEquals(antes + 2, b.enviadas.size)
                }
                "answer" -> b.dar(Evento.EscolherOpcao(campo(passo.texto!!, "answer").jsonPrimitive.content))
            }
        }
        val podio = banco.estadoComo<EstadoJogo.Podio>()
        assertEquals(listOf(Pontuacao("Ana Teste", 410.0), Pontuacao("Zé Teste", 360.0)), podio.classificacao)
        // join, 2 x (progress final + circuit_result) e uma resposta: nada mais saiu desta máquina.
        assertEquals(1 + 2 * 2 + 1, banco.enviadas.size)
    }

    @Test
    fun `circuito concluido, pontuacao do servidor e resultado da ronda`() {
        val banco = aLigar("Ana Teste", "896A2", criador = true)
        val passos = passosDe("partida_sensors", "A")
        val fimDaPrimeira = passos.indexOfFirst { it.t == "round_end" }
        repetir(banco, passos.take(fimDaPrimeira)) { b, passo ->
            val ronda = (b.estado as? EstadoJogo.EmRonda)?.ronda ?: return@repetir
            if (passo.t == "circuit_result") b.dar(Evento.MetaConcluida(ronda.indice, listOf("e1", "e2", "e3"), 0.85, 0.8, instanteMs = b.agoraMs, tsMs = 1L))
        }
        // circuit_score traz os pontos da ronda; a aplicação só os guarda.
        val ronda = banco.estadoComo<EstadoJogo.EmRonda>().ronda
        assertTrue(ronda.fase is FaseDaRonda.CircuitoConcluido)
        assertEquals(200.0, ronda.pontosDoCircuito!!, 0.0)
        assertEquals(3, ronda.nosAtivados)
        // O prazo local passa e nada muda: quem concluiu fica à espera de round_end.
        banco.dar(Evento.PrazoEsgotado(0), ronda.prazoMs!!)
        assertEquals(ronda, banco.estadoComo<EstadoJogo.EmRonda>().ronda)

        banco.receber(passos[fimDaPrimeira].texto!!)
        val resultado = banco.estadoComo<EstadoJogo.FimDeRonda>().resultado
        assertEquals(Desfecho.Circuito(concluido = true, pontos = 200.0, nosAtivados = 3, totalDeNos = 3), resultado.desfecho)
        assertEquals(listOf(Pontuacao("Ana Teste", 200.0), Pontuacao("Zé Teste", 180.0)), resultado.classificacao)
    }

    @Test
    fun `circuito por concluir, sem circuit_result e sem pontos inventados`() {
        val banco = aLigar("Zé Teste", "MQP8B", criador = false)
        val passos = passosDe("circuito_sensors", "B")
        val fimDaPrimeira = passos.indexOfFirst { it.t == "round_end" }
        repetir(banco, passos.take(fimDaPrimeira + 1)) { b, passo ->
            val ronda = (b.estado as? EstadoJogo.EmRonda)?.ronda ?: return@repetir
            if (passo.t == "progress") b.dar(Evento.NosAtivados(ronda.indice, campo(passo.texto!!, "active").jsonArray.map { it.jsonPrimitive.content }))
        }
        val resultado = banco.estadoComo<EstadoJogo.FimDeRonda>().resultado
        // Ativou dois dos três nós e o tempo acabou: a aplicação diz o que fez, os pontos (20) vêm na tabela do servidor.
        assertEquals(Desfecho.Circuito(concluido = false, pontos = null, nosAtivados = 2, totalDeNos = 3), resultado.desfecho)
        assertEquals(listOf(Pontuacao("Ana Teste", 200.0), Pontuacao("Zé Teste", 20.0)), resultado.classificacao)
        assertTrue(banco.enviadas.none { it.contains("circuit_result") })
    }

    @Test
    fun `quem entra a meio do jogo espera pela ronda seguinte e ve a classificacao`() {
        val banco = aLigar("Lia Teste", "EVWLH", criador = false)
        val passos = passosDe("reentradas_basics", "L")
        val ateAoEstado = passos.indexOfFirst { it.t == "state" }
        repetir(banco, passos.take(ateAoEstado + 1))
        val espera = banco.estadoComo<EstadoJogo.AEsperaDeRonda>()
        assertEquals(2, espera.rondaEmCurso)
        assertEquals(listOf("Zé Teste", "Ana Teste", "Lia Teste"), espera.sala.jogadores)

        // answer_count da ronda que não viu: nada muda.
        repetir(banco, passos.drop(ateAoEstado + 1).takeWhile { it.t != "round_end" })
        assertTrue(banco.estado is EstadoJogo.AEsperaDeRonda)

        repetir(banco, passos.dropWhile { it.t != "round_end" }.take(1))
        val resultado = banco.estadoComo<EstadoJogo.FimDeRonda>().resultado
        assertNull(resultado.desafio)
        assertEquals(Desfecho.SemParticipacao, resultado.desfecho)
        assertEquals(listOf("Ana Teste", "Zé Teste", "Lia Teste"), resultado.classificacao.map { it.nome })

        // Depois do fim do jogo, quem entra ou sai da sala já não mexe no pódio.
        repetir(banco, passos.dropWhile { it.t != "game_over" })
        val podio = banco.estadoComo<EstadoJogo.Podio>()
        assertEquals(listOf(Pontuacao("Zé Teste", 10.0), Pontuacao("Ana Teste", 10.0), Pontuacao("Lia Teste", 0.0)), podio.classificacao)
        assertEquals(1, banco.enviadas.size) // só o join
    }

    @Test
    fun `entrar numa sala ja terminada mostra a classificacao e sai logo`() {
        val banco = aLigar("Fim Teste", "EVWLH", criador = false)
        val efeitos = mutableListOf<Efeito>()
        for (passo in passosDe("reentradas_basics", "F").takeWhile { it.tipo != "ws_fecho_enviado" }) {
            when (passo.tipo) {
                "ws_aberto" -> efeitos += banco.daLigacao(EventoLigacao.Aberta, passo.ms)
                "ws_recebido" -> efeitos += banco.receber(passo.texto!!, passo.ms)
            }
        }
        val podio = banco.estadoComo<EstadoJogo.Podio>()
        assertEquals(OrigemDoPodio.SALA_JA_TERMINADA, podio.origem)
        assertNull(podio.sala)
        assertEquals(listOf("Zé Teste", "Ana Teste", "Lia Teste", "Fim Teste"), podio.classificacao.map { it.nome })
        assertTrue(Efeito.FecharLigacao in efeitos)
    }

    @Test
    fun `quebra de rede a meio de um circuito, reentrada e conclusao`() {
        val banco = aLigar("Zé Teste", "SAW2K", criador = false)
        val passos = passosDe("circuito_sensors_queda", "B")
        var avisouDosPontos = false
        var ativos = emptyList<String>()

        for (passo in passos) {
            val ronda = (banco.estado as? EstadoJogo.EmRonda)?.ronda
            when (passo.tipo) {
                "ws_aberto" -> {
                    val sala = banco.estado.salaAtual
                    if (sala?.religacao != null) {
                        // Reentrada: a máquina pediu uma ligação nova e volta a enviar o join.
                        assertEquals(listOf(Efeito.Enviar(MensagensCliente.join("Zé Teste"))), banco.daLigacao(EventoLigacao.Aberta, passo.ms))
                    } else {
                        banco.daLigacao(EventoLigacao.Aberta, passo.ms)
                    }
                }
                "ws_cortado_pelo_cliente" -> {
                    // A rede cai sem trama de fecho.
                    val aoCair = banco.daLigacao(EventoLigacao.Falhou(null), passo.ms)
                    assertEquals(listOf(Efeito.LargarLigacao, Efeito.CancelarPrazoDeEntrada, Efeito.AgendarReligacao(1, 1_000)), aoCair)
                    assertEquals(Religacao(1), banco.estadoComo<EstadoJogo.EmRonda>().sala.religacao)
                    // Passado um segundo, a aplicação tenta religar.
                    // Primeiro vê por HTTP se a sala lá está (está, a meio do jogo) e só depois abre a ligação.
                    assertEquals(
                        listOf(Efeito.VerificarSala("SAW2K", 1), Efeito.AgendarPrazoDeEntrada(PRAZO_DE_ENTRADA_MS)),
                        banco.dar(Evento.HoraDeReligar(1), passo.ms + 1_000),
                    )
                    val aMeioDoJogo = Resultado.Sucesso(InfoSala("SAW2K", FaseSala.A_JOGAR, emptyList(), rondaAtual = null, lotacao = 40))
                    assertEquals(
                        listOf(Efeito.AbrirLigacao("SAW2K"), Efeito.AgendarPrazoDeEntrada(PRAZO_DE_ENTRADA_MS)),
                        banco.dar(Evento.SalaVerificada("SAW2K", aMeioDoJogo, 1), passo.ms + 1_050),
                    )
                }
                "ws_recebido" -> {
                    val efeitos = banco.receber(passo.texto!!, passo.ms)
                    if (Efeito.Avisar(AvisoBreve.PontosPerdidos) in efeitos) {
                        avisouDosPontos = true
                        // A ronda é a mesma e o tempo não acabou: a aplicação retoma o circuito onde estava.
                        val retomada = banco.estadoComo<EstadoJogo.EmRonda>()
                        assertNull(retomada.sala.religacao)
                        assertEquals(1, retomada.ronda.indice)
                        assertEquals(FaseDaRonda.AJogar, retomada.ronda.fase)
                        assertEquals(1, retomada.ronda.nosAtivados)
                        // Tinha 180 pontos da primeira ronda e o servidor devolve-o com 0.
                        assertEquals(0.0, retomada.sala.pontosConhecidos!!, 0.0)
                    }
                }
                "ws_enviado" -> if (ronda != null) {
                    banco.agoraMs = passo.ms
                    when (passo.t) {
                        "progress" -> {
                            val novos = campo(passo.texto!!, "active").jsonArray.map { it.jsonPrimitive.content }
                            if (novos != ativos && !campo(passo.texto, "done").jsonPrimitive.content.toBoolean()) {
                                ativos = novos
                                banco.dar(Evento.NosAtivados(ronda.indice, novos))
                            }
                        }
                        "circuit_result" -> {
                            banco.dar(Evento.MetaConcluida(ronda.indice, listOf("e1", "e2", "e3"), 0.75, 0.8, instanteMs = banco.agoraMs, tsMs = 1L))
                            ativos = emptyList()
                        }
                        "answer" -> banco.dar(Evento.EscolherOpcao(campo(passo.texto!!, "answer").jsonPrimitive.content))
                    }
                }
            }
        }
        assertTrue("devia ter avisado de que os pontos se perderam", avisouDosPontos)
        // No fim do jogo: 190 pontos, e não 370. Os 180 da primeira ronda perderam-se na quebra.
        val podio = banco.estadoComo<EstadoJogo.Podio>()
        assertEquals(listOf(Pontuacao("Ana Teste", 410.0), Pontuacao("Zé Teste", 190.0)), podio.classificacao)
        // Dois join (entrada e reentrada), dois circuitos concluídos e uma resposta.
        assertEquals(2, banco.enviadas.count { it.contains("\"join\"") })
        assertEquals(2, banco.enviadas.count { it.contains("\"circuit_result\"") })
        assertEquals(1, banco.enviadas.count { it.contains("\"answer\"") })
    }
}
