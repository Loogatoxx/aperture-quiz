package pt.ipt.aperturequiz.jogo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ipt.aperturequiz.modelo.FaseSala
import pt.ipt.aperturequiz.modelo.InfoSala
import pt.ipt.aperturequiz.modelo.Opcao
import pt.ipt.aperturequiz.modelo.Pontuacao
import pt.ipt.aperturequiz.rede.EventoLigacao
import pt.ipt.aperturequiz.rede.FalhaHttp
import pt.ipt.aperturequiz.rede.MensagensCliente
import pt.ipt.aperturequiz.rede.Resultado

/**
 * As regras do jogo, caso a caso: o que as partidas gravadas não mostram (erros, quebras de
 * ligação, mensagens fora de ordem) e o que o enunciado exige explicitamente.
 */
class RedutorTest {

    // ------------------------------------------------------------------ mensagens de ensaio, na forma real

    private fun jogadores(vararg pontos: Pair<String, Int>) =
        pontos.joinToString(",") { (nome, valor) -> """{"name":"$nome","score":$valor,"correct":0}""" }

    private fun lobby(vararg pontos: Pair<String, Int>) = """{"t":"lobby","d":{"players":[${jogadores(*pontos)}],"host":""}}"""

    private fun state(fase: String, ronda: Int, vararg pontos: Pair<String, Int>) =
        """{"t":"state","d":{"code":"ABC12","level_id":"basics","mode":"test","status":"$fase","player_count":${pontos.size},"max_players":40,"current_round":$ronda,"host":"","players":[${jogadores(*pontos)}]}}"""

    private fun pergunta(indice: Int, segundos: Int = 20) =
        """{"t":"round_start","d":{"round_idx":$indice,"total_rounds":3,"time_s":$segundos.0,"challenge":{"id":"q$indice","type":"multiple_choice","prompt":"Quanto é 2 + 2?","media":null,"time_s":$segundos,"options":[{"id":"a","text":"3"},{"id":"b","text":"4"},{"id":"c","text":"5"}],"params":{},"fallback":null,"description":""}}}"""

    private fun circuito(indice: Int) =
        """{"t":"round_start","d":{"round_idx":$indice,"total_rounds":3,"time_s":60.0,"challenge":{"id":"c$indice","type":"energy_circuit","prompt":"Circuito de energia","time_s":60,"options":[],"params":{"energy_points":[{"id":"e1","x":0.2,"y":0.2,"radius":0.05},{"id":"e2","x":0.8,"y":0.2,"radius":0.05}],"goal":{"x":0.5,"y":0.8,"radius":0.1},"hold_ms":1000}}}}"""

    private fun fimDeRonda(indice: Int, vararg pontos: Pair<String, Int>) =
        """{"t":"round_end","d":{"round_idx":$indice,"correct_option":{"ids":["b"],"texts":["4"],"id":"b","text":"4"},"scores":[${jogadores(*pontos)}]}}"""

    private fun fimDeCircuito(indice: Int, vararg pontos: Pair<String, Int>) =
        """{"t":"round_end","d":{"round_idx":$indice,"correct_option":{"ids":[],"texts":[],"id":"","text":""},"scores":[${jogadores(*pontos)}]}}"""

    private fun fimDoJogo(vararg pontos: Pair<String, Int>) = """{"t":"game_over","d":{"scores":[${jogadores(*pontos)}]}}"""

    private fun erro(texto: String) = """{"t":"error","d":{"msg":"$texto"}}"""

    private fun ack(indice: Int, aceite: Boolean = true) = """{"t":"answer_ack","d":{"accepted":$aceite,"round":$indice}}"""

    // ------------------------------------------------------------------ pontos de partida

    private val sessao = Sessao("ABC12", "Ana", criador = true)

    private fun noLobby(criador: Boolean = true) = Banco(EstadoJogo.NoLobby(Sala(sessao.copy(criador = criador), listOf("Ana", "Rui"))))

    /** Um jogador a meio da pergunta `indice`, recebida no instante 1000 (prazo local: 21 000). */
    private fun naPergunta(indice: Int = 0): Banco = noLobby().also { it.receber(pergunta(indice), quandoMs = 1_000) }

    private fun noCircuito(indice: Int = 0): Banco = noLobby().also { it.receber(circuito(indice), quandoMs = 1_000) }

    private fun Banco.ronda() = estadoComo<EstadoJogo.EmRonda>().ronda

    private fun <T> sucesso(valor: T): Resultado<T> = Resultado.Sucesso(valor)

    private fun recusa(estado: Int): Resultado<Nothing> = Resultado.Falha(FalhaHttp.Recusado(estado, null))

    private fun sala(fase: FaseSala, vararg pontos: Pair<String, Double>) =
        InfoSala("ABC12", fase, pontos.map { Pontuacao(it.first, it.second) }, rondaAtual = null, lotacao = 40)

    /** Faz cair a ligação e esgota as tentativas de religar, uma a uma. Devolve os efeitos da última falha. */
    private fun Banco.esgotarReligacoes(): List<Efeito> {
        var ultimos = daLigacao(EventoLigacao.Falhou(null))
        for (tentativa in 1..MAXIMO_DE_RELIGACOES) {
            dar(Evento.HoraDeReligar(tentativa))
            ultimos = daLigacao(EventoLigacao.Falhou(null))
        }
        return ultimos
    }

    // ------------------------------------------------------------------ ecrã inicial e entrada

    @Test
    fun `entrar numa sala comeca por verificar se ela existe, com o codigo em maiusculas`() {
        val banco = Banco()
        assertEquals(listOf(Efeito.VerificarSala("AB12C")), banco.dar(Evento.PedirEntrada("  Ana  ", " ab12c ")))
        assertEquals(EstadoJogo.AEntrar("Ana", "AB12C", criador = false, passo = PassoDeEntrada.A_VERIFICAR_SALA), banco.estado)
    }

    @Test
    fun `um nome vazio ou so com espacos nunca chega ao servidor`() {
        val banco = Banco()
        for (nome in listOf("", "   ", "\t\n")) {
            assertEquals(emptyList<Efeito>(), banco.dar(Evento.PedirEntrada(nome, "ABC12")))
            assertEquals(emptyList<Efeito>(), banco.dar(Evento.PedirCriacao(nome, "basics", null)))
        }
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.PedirEntrada("Ana", "  ")))
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.PedirCriacao("Ana", "", null)))
        assertEquals(EstadoJogo.Inicio(), banco.estado)
    }

    @Test
    fun `a sala existe e esta no lobby - abre a ligacao, envia join e espera por state`() {
        val banco = Banco()
        banco.dar(Evento.PedirEntrada("Ana", "ABC12"))
        val aoVerificar = banco.dar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.LOBBY))))
        assertEquals(listOf(Efeito.AbrirLigacao("ABC12"), Efeito.AgendarPrazoDeEntrada(PRAZO_DE_ENTRADA_MS)), aoVerificar)
        assertEquals(PassoDeEntrada.A_LIGAR, banco.estadoComo<EstadoJogo.AEntrar>().passo)

        assertEquals(listOf(Efeito.Enviar("""{"t":"join","d":{"name":"Ana"}}""")), banco.daLigacao(EventoLigacao.Aberta))
        assertEquals(PassoDeEntrada.A_ESPERA_DA_SALA, banco.estadoComo<EstadoJogo.AEntrar>().passo)

        // lobby chega primeiro e não chega para dar a entrada por feita.
        banco.receber(lobby("Rui" to 0, "Ana" to 0))
        assertTrue(banco.estado is EstadoJogo.AEntrar)
        assertEquals(listOf(Efeito.CancelarPrazoDeEntrada), banco.receber(state("lobby", 0, "Rui" to 0, "Ana" to 0)))
        // Quem entrou com um código não criou a sala: não vai ter o botão de começar.
        assertEquals(EstadoJogo.NoLobby(Sala(Sessao("ABC12", "Ana", criador = false), listOf("Rui", "Ana"))), banco.estado)
    }

    @Test
    fun `quem criou a sala e volta a entrar nela com o codigo continua a poder comeca-la`() {
        val banco = Banco()
        banco.dar(Evento.PedirEntrada("Ana", "abc12", criador = true))
        assertTrue(banco.estadoComo<EstadoJogo.AEntrar>().criador)
        banco.dar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.LOBBY))))
        banco.daLigacao(EventoLigacao.Aberta)
        banco.receber(state("lobby", 0, "Rui" to 0, "Ana" to 0))
        assertEquals(EstadoJogo.NoLobby(Sala(Sessao("ABC12", "Ana", criador = true), listOf("Rui", "Ana"))), banco.estado)
        assertEquals(listOf(Efeito.Arrancar("ABC12")), banco.dar(Evento.PedirArranque))
    }

    @Test
    fun `a sala criada nesta aplicacao reconhece-se em cada estado, e so ela`() {
        // Sabe-se o código logo que o servidor cria a sala, ainda antes de entrar nela.
        val banco = Banco()
        banco.dar(Evento.PedirCriacao("Ana", "basics", null))
        assertNull(banco.estado.salaCriadaAqui)
        banco.dar(Evento.SalaCriada(sucesso(" abc12 ")))
        assertEquals("ABC12", banco.estado.salaCriadaAqui)
        banco.daLigacao(EventoLigacao.Aberta)
        banco.receber(state("lobby", 0, "Ana" to 0))
        assertEquals("ABC12", banco.estado.salaCriadaAqui)
        banco.receber(pergunta(0))
        assertEquals("ABC12", banco.estado.salaCriadaAqui)

        // Quem entrou com um código não criou sala nenhuma, nem no lobby nem a entrar.
        assertNull(noLobby(criador = false).estado.salaCriadaAqui)
        val convidado = Banco()
        convidado.dar(Evento.PedirEntrada("Ana", "ABC12"))
        assertNull(convidado.estado.salaCriadaAqui)
        assertNull(EstadoJogo.Inicio().salaCriadaAqui)
    }

    @Test
    fun `sala inexistente - mensagem certa sem chegar a abrir a ligacao`() {
        val banco = Banco()
        banco.dar(Evento.PedirEntrada("Ana", "ZZZZ9"))
        val efeitos = banco.dar(Evento.SalaVerificada("ZZZZ9", recusa(404)))
        assertEquals(EstadoJogo.Inicio(Aviso.SalaInexistente), banco.estado)
        assertTrue(efeitos.none { it is Efeito.AbrirLigacao })
    }

    @Test
    fun `sessao terminada - mostra a classificacao sem entrar na sala`() {
        val banco = Banco()
        banco.dar(Evento.PedirEntrada("Ana", "ABC12"))
        val efeitos = banco.dar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.TERMINADA, "Rui" to 10.0, "Eva" to 30.0))))
        val podio = banco.estadoComo<EstadoJogo.Podio>()
        assertEquals(OrigemDoPodio.SALA_JA_TERMINADA, podio.origem)
        assertEquals(listOf(Pontuacao("Eva", 30.0), Pontuacao("Rui", 10.0)), podio.classificacao)
        assertNull(podio.sala)
        // Não se abriu ligação nenhuma: o nome do jogador não fica na lista de uma sala onde não jogou.
        assertTrue(efeitos.none { it is Efeito.AbrirLigacao || it is Efeito.Enviar })
        banco.dar(Evento.Sair)
        assertEquals(EstadoJogo.Inicio(), banco.estado)
    }

    @Test
    fun `sem rede na verificacao volta ao inicio, e uma resposta estranha deixa a decisao ao WebSocket`() {
        val semRede = Banco()
        semRede.dar(Evento.PedirEntrada("Ana", "ABC12"))
        semRede.dar(Evento.SalaVerificada("ABC12", Resultado.Falha(FalhaHttp.SemLigacao)))
        assertEquals(EstadoJogo.Inicio(Aviso.SemLigacao), semRede.estado)

        for (falha in listOf(FalhaHttp.RespostaIlegivel, FalhaHttp.Recusado(500, null))) {
            val banco = Banco()
            banco.dar(Evento.PedirEntrada("Ana", "ABC12"))
            assertTrue(banco.dar(Evento.SalaVerificada("ABC12", Resultado.Falha(falha))).contains(Efeito.AbrirLigacao("ABC12")))
        }
    }

    @Test
    fun `a resposta a uma verificacao antiga e ignorada`() {
        val banco = Banco()
        banco.dar(Evento.PedirEntrada("Ana", "ABC12"))
        banco.dar(Evento.CancelarEntrada)
        banco.dar(Evento.PedirEntrada("Ana", "XYZ99"))
        // Chega a resposta do primeiro pedido, que dizia que a sala não existia.
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.SalaVerificada("ABC12", recusa(404))))
        assertEquals(EstadoJogo.AEntrar("Ana", "XYZ99", criador = false, passo = PassoDeEntrada.A_VERIFICAR_SALA), banco.estado)
        // E chegar depois de já se ter voltado ao início também não faz nada.
        banco.dar(Evento.CancelarEntrada)
        banco.dar(Evento.SalaVerificada("XYZ99", sucesso(sala(FaseSala.LOBBY))))
        banco.dar(Evento.SalaCriada(sucesso("NOVA1")))
        assertEquals(EstadoJogo.Inicio(), banco.estado)
    }

    @Test
    fun `criar uma sala - o codigo de criacao so segue se foi escrito, e quem cria fica como criador`() {
        val comCodigo = Banco()
        assertEquals(listOf(Efeito.CriarSala("basics", "segredo")), comCodigo.dar(Evento.PedirCriacao(" Ana ", "basics", "  segredo ")))
        val semCodigo = Banco()
        assertEquals(listOf(Efeito.CriarSala("basics", null)), semCodigo.dar(Evento.PedirCriacao("Ana", "basics", "   ")))

        // A sala acabada de criar não precisa de verificação: liga-se logo.
        assertEquals(
            listOf(Efeito.AbrirLigacao("KB7R7"), Efeito.AgendarPrazoDeEntrada(PRAZO_DE_ENTRADA_MS)),
            comCodigo.dar(Evento.SalaCriada(sucesso("kb7r7"))),
        )
        comCodigo.daLigacao(EventoLigacao.Aberta)
        comCodigo.receber(state("lobby", 0, "Ana" to 0))
        assertTrue(comCodigo.estadoComo<EstadoJogo.NoLobby>().sala.sessao.criador)
    }

    @Test
    fun `falhas ao criar a sala - cada uma com a sua mensagem`() {
        fun aoFalhar(falha: FalhaHttp): EstadoJogo {
            val banco = Banco()
            banco.dar(Evento.PedirCriacao("Ana", "basics", "errado"))
            banco.dar(Evento.SalaCriada(Resultado.Falha(falha)))
            return banco.estado
        }
        assertEquals(EstadoJogo.Inicio(Aviso.CodigoDeCriacaoInvalido), aoFalhar(FalhaHttp.Recusado(403, "invalid creation code")))
        assertEquals(EstadoJogo.Inicio(Aviso.NivelIndisponivel), aoFalhar(FalhaHttp.Recusado(404, "level not found")))
        assertEquals(EstadoJogo.Inicio(Aviso.ErroDoServidor(500)), aoFalhar(FalhaHttp.Recusado(500, null)))
        assertEquals(EstadoJogo.Inicio(Aviso.SemLigacao), aoFalhar(FalhaHttp.SemLigacao))
        assertEquals(EstadoJogo.Inicio(Aviso.ErroDoServidor(null)), aoFalhar(FalhaHttp.RespostaIlegivel))
    }

    /** Um jogador que já abriu a ligação e enviou o `join`, à espera de `state`. */
    private fun aEsperaDaSala(): Banco = Banco().also {
        it.dar(Evento.PedirEntrada("Ana", "ABC12"))
        it.dar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.LOBBY))))
        it.daLigacao(EventoLigacao.Aberta)
    }

    @Test
    fun `sala cheia - o erro antes de state fecha a ligacao e volta ao inicio com a mensagem certa`() {
        val banco = aEsperaDaSala()
        val efeitos = banco.receber(erro("room full"))
        assertEquals(EstadoJogo.Inicio(Aviso.SalaCheia), banco.estado)
        assertTrue(Efeito.FecharLigacao in efeitos)
        assertTrue(Efeito.CancelarPendentes in efeitos)
    }

    @Test
    fun `outro erro antes de state mostra o texto do servidor`() {
        val banco = aEsperaDaSala()
        banco.receber(erro("name already taken"))
        assertEquals(EstadoJogo.Inicio(Aviso.EntradaRecusada("name already taken")), banco.estado)
    }

    @Test
    fun `a ligacao recusada ou fechada a entrada - sala inexistente, sem rede ou erro do servidor`() {
        fun aoLigar(evento: EventoLigacao): EstadoJogo {
            val banco = Banco()
            banco.dar(Evento.PedirEntrada("Ana", "ABC12"))
            banco.dar(Evento.SalaVerificada("ABC12", Resultado.Falha(FalhaHttp.RespostaIlegivel)))
            if (evento is EventoLigacao.Fechada) banco.daLigacao(EventoLigacao.Aberta)
            banco.daLigacao(evento)
            return banco.estado
        }
        assertEquals(EstadoJogo.Inicio(Aviso.SalaInexistente), aoLigar(EventoLigacao.Fechada(4004, "room not found")))
        assertEquals(EstadoJogo.Inicio(Aviso.SalaInexistente), aoLigar(EventoLigacao.Falhou(403)))
        assertEquals(EstadoJogo.Inicio(Aviso.SalaInexistente), aoLigar(EventoLigacao.Falhou(404)))
        assertEquals(EstadoJogo.Inicio(Aviso.SemLigacao), aoLigar(EventoLigacao.Falhou(null)))
        assertEquals(EstadoJogo.Inicio(Aviso.ErroDoServidor(502)), aoLigar(EventoLigacao.Falhou(502)))
        assertEquals(EstadoJogo.Inicio(Aviso.LigacaoPerdida), aoLigar(EventoLigacao.Fechada(1011, "")))
    }

    @Test
    fun `se o servidor nao responder a entrada, a espera tem fim`() {
        val banco = aEsperaDaSala()
        val efeitos = banco.dar(Evento.PrazoDeEntradaEsgotado)
        assertEquals(EstadoJogo.Inicio(Aviso.SemResposta), banco.estado)
        assertTrue(Efeito.LargarLigacao in efeitos)
        // Antes de haver ligação, esse prazo não diz respeito a nada.
        val aVerificar = Banco().also { it.dar(Evento.PedirEntrada("Ana", "ABC12")) }
        aVerificar.dar(Evento.PrazoDeEntradaEsgotado)
        assertTrue(aVerificar.estado is EstadoJogo.AEntrar)
    }

    @Test
    fun `desistir da entrada volta sempre ao inicio e arruma o que ficou a meio`() {
        val aVerificar = Banco().also { it.dar(Evento.PedirEntrada("Ana", "ABC12")) }
        assertEquals(listOf(Efeito.PararCircuito, Efeito.CancelarPendentes, Efeito.LargarLigacao), aVerificar.dar(Evento.CancelarEntrada))
        assertEquals(EstadoJogo.Inicio(), aVerificar.estado)

        // Depois do join, sai-se com o fecho 1000.
        val aEspera = aEsperaDaSala()
        assertEquals(listOf(Efeito.PararCircuito, Efeito.CancelarPendentes, Efeito.FecharLigacao), aEspera.dar(Evento.CancelarEntrada))
        assertEquals(EstadoJogo.Inicio(), aEspera.estado)
    }

    @Test
    fun `entrar com o jogo a decorrer - espera pela ronda seguinte`() {
        val banco = aEsperaDaSala()
        banco.receber(state("active", 1, "Rui" to 10, "Ana" to 0))
        assertEquals(EstadoJogo.AEsperaDeRonda(Sala(Sessao("ABC12", "Ana", false), listOf("Rui", "Ana")), rondaEmCurso = 1), banco.estado)
        // O fim de uma ronda que não é a que está a decorrer é descartado.
        banco.receber(fimDeRonda(0, "Rui" to 10, "Ana" to 0))
        assertTrue(banco.estado is EstadoJogo.AEsperaDeRonda)
        banco.receber(pergunta(2))
        assertEquals(2, banco.ronda().indice)
    }

    @Test
    fun `o jogo arranca no instante em que se entra - round_start antes de state`() {
        val banco = aEsperaDaSala()
        val efeitos = banco.receber(pergunta(0), quandoMs = 500)
        assertEquals(0, banco.ronda().indice)
        assertTrue(Efeito.CancelarPrazoDeEntrada in efeitos)
        assertTrue(Efeito.AgendarPrazo(0, 20_000) in efeitos)
    }

    @Test
    fun `fechar o aviso do ecra inicial`() {
        val banco = Banco(EstadoJogo.Inicio(Aviso.SalaCheia))
        banco.dar(Evento.DispensarAviso)
        assertEquals(EstadoJogo.Inicio(), banco.estado)
    }

    // ------------------------------------------------------------------ lobby

    @Test
    fun `so quem criou a sala pode comecar o jogo, e um toque chega`() {
        val convidado = noLobby(criador = false)
        assertEquals(emptyList<Efeito>(), convidado.dar(Evento.PedirArranque))

        val criador = noLobby()
        assertEquals(listOf(Efeito.Arrancar("ABC12")), criador.dar(Evento.PedirArranque))
        assertTrue(criador.estadoComo<EstadoJogo.NoLobby>().aArrancar)
        assertEquals(emptyList<Efeito>(), criador.dar(Evento.PedirArranque))
        // A resposta de sucesso não muda nada: quem começa a ronda é round_start.
        criador.dar(Evento.ArranqueRespondido(sucesso(Unit)))
        assertTrue(criador.estado is EstadoJogo.NoLobby)
        criador.receber(pergunta(0))
        assertTrue(criador.estado is EstadoJogo.EmRonda)
        // E se a resposta HTTP chegar depois de round_start, também não.
        criador.dar(Evento.ArranqueRespondido(sucesso(Unit)))
        assertTrue(criador.estado is EstadoJogo.EmRonda)
    }

    @Test
    fun `se o arranque falhar, avisa e deixa tentar outra vez`() {
        val banco = noLobby()
        banco.dar(Evento.PedirArranque)
        assertEquals(listOf(Efeito.Avisar(AvisoBreve.ArranqueFalhou(409))), banco.dar(Evento.ArranqueRespondido(recusa(409))))
        assertFalse(banco.estadoComo<EstadoJogo.NoLobby>().aArrancar)
        assertEquals(listOf(Efeito.Arrancar("ABC12")), banco.dar(Evento.PedirArranque))
        assertEquals(listOf(Efeito.Avisar(AvisoBreve.ArranqueFalhou(null))), banco.dar(Evento.ArranqueRespondido(Resultado.Falha(FalhaHttp.SemLigacao))))
    }

    @Test
    fun `a lista do lobby acompanha quem entra e quem sai`() {
        val banco = noLobby()
        banco.receber(lobby("Ana" to 0, "Rui" to 0, "Eva" to 0))
        assertEquals(listOf("Ana", "Rui", "Eva"), banco.estadoComo<EstadoJogo.NoLobby>().sala.jogadores)
        banco.receber("""{"t":"player_left","d":{"name":"Rui","player_count":2}}""")
        assertEquals(listOf("Ana", "Eva"), banco.estadoComo<EstadoJogo.NoLobby>().sala.jogadores)
        banco.receber("""{"t":"player_left","d":{"player_count":2}}""")
        assertEquals(listOf("Ana", "Eva"), banco.estadoComo<EstadoJogo.NoLobby>().sala.jogadores)
    }

    @Test
    fun `um erro do servidor com o jogador ja na sala e so um aviso discreto`() {
        val banco = noLobby()
        val antes = banco.estado
        assertEquals(listOf(Efeito.Avisar(AvisoBreve.ErroDoServidor("invalid option"))), banco.receber(erro("invalid option")))
        assertEquals(antes, banco.estado)
        // Mesmo «room full», depois de se estar dentro, não expulsa ninguém.
        banco.receber(erro("room full"))
        assertEquals(antes, banco.estado)
    }

    @Test
    fun `mensagens desconhecidas, ilegiveis, pong e posicoes dos outros nao mudam nada`() {
        val banco = naPergunta()
        val antes = banco.estado
        for (texto in listOf("""{"t":"confetti","d":{}}""", "lixo", """{"t":"pong"}""", """{"t":"circuit_state","d":{"players":[]}}""", """{"t":"round_start","d":{}}""")) {
            assertEquals(texto, emptyList<Efeito>(), banco.receber(texto))
            assertEquals(texto, antes, banco.estado)
        }
    }

    // ------------------------------------------------------------------ escolha múltipla

    @Test
    fun `a resposta segue uma unica vez, com o id da opcao, e os botoes ficam logo bloqueados`() {
        val banco = naPergunta()
        assertEquals(listOf(Efeito.Enviar("""{"t":"answer","d":{"answer":"b"}}""")), banco.dar(Evento.EscolherOpcao("b"), 5_000))
        assertEquals(FaseDaRonda.RespostaEnviada("b", Envio.ENVIADA), banco.ronda().fase)
        // Mais toques, na mesma opção ou noutra, antes ou depois da confirmação: nada.
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.EscolherOpcao("b")))
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.EscolherOpcao("a")))
        banco.receber(ack(0))
        assertEquals(FaseDaRonda.RespostaEnviada("b", Envio.ACEITE), banco.ronda().fase)
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.EscolherOpcao("c")))
        assertEquals(1, banco.enviadas.size)
    }

    @Test
    fun `uma opcao que nao existe nao e enviada`() {
        val banco = naPergunta()
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.EscolherOpcao("z")))
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.EscolherOpcao("")))
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.EscolherOpcao("4"))) // o texto não é o id
        assertEquals(FaseDaRonda.AJogar, banco.ronda().fase)
    }

    @Test
    fun `depois de o tempo local acabar ja nao se responde`() {
        val banco = naPergunta()
        // O relógio passou do prazo, mesmo que o aviso do temporizador ainda não tenha chegado.
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.EscolherOpcao("b"), 21_000))
        banco.dar(Evento.PrazoEsgotado(0), 21_000)
        assertEquals(FaseDaRonda.TempoEsgotado, banco.ronda().fase)
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.EscolherOpcao("b"), 21_500))

        banco.receber(fimDeRonda(0, "Ana" to 0, "Rui" to 10))
        val resultado = banco.estadoComo<EstadoJogo.FimDeRonda>().resultado
        assertEquals(Desfecho.Escolha(escolhida = null, textosCertos = listOf("4"), acertou = null), resultado.desfecho)
    }

    @Test
    fun `o prazo de outra ronda nao bloqueia esta`() {
        val banco = naPergunta(indice = 1)
        banco.dar(Evento.PrazoEsgotado(0), 5_000)
        assertEquals(FaseDaRonda.AJogar, banco.ronda().fase)
    }

    @Test
    fun `a correcao so aparece em round_end, com o que o servidor disse`() {
        val certo = naPergunta()
        certo.dar(Evento.EscolherOpcao("b"), 3_000)
        certo.receber(ack(0))
        // Durante a ronda, o estado não sabe qual é a resposta certa.
        assertEquals(FaseDaRonda.RespostaEnviada("b", Envio.ACEITE), certo.ronda().fase)
        certo.receber(fimDeRonda(0, "Rui" to 0, "Ana" to 10))
        val resultado = certo.estadoComo<EstadoJogo.FimDeRonda>().resultado
        assertEquals(Desfecho.Escolha(Opcao("b", "4"), listOf("4"), acertou = true), resultado.desfecho)
        // A classificação vem ordenada por pontos, com os valores do servidor.
        assertEquals(listOf(Pontuacao("Ana", 10.0), Pontuacao("Rui", 0.0)), resultado.classificacao)
        assertEquals(10.0, certo.estadoComo<EstadoJogo.FimDeRonda>().sala.pontosConhecidos!!, 0.0)

        val errado = naPergunta()
        errado.dar(Evento.EscolherOpcao("c"), 3_000)
        errado.receber(fimDeRonda(0, "Rui" to 0, "Ana" to 0))
        assertEquals(Desfecho.Escolha(Opcao("c", "5"), listOf("4"), acertou = false), errado.estadoComo<EstadoJogo.FimDeRonda>().resultado.desfecho)
    }

    @Test
    fun `se o servidor nao disser qual era a certa, a aplicacao nao adivinha`() {
        val banco = naPergunta()
        banco.dar(Evento.EscolherOpcao("b"), 3_000)
        banco.receber("""{"t":"round_end","d":{"round_idx":0,"scores":[]}}""")
        assertEquals(Desfecho.Escolha(Opcao("b", "4"), emptyList(), acertou = null), banco.estadoComo<EstadoJogo.FimDeRonda>().resultado.desfecho)
    }

    @Test
    fun `a resposta recusada pelo servidor fica marcada como recusada`() {
        val banco = naPergunta()
        banco.dar(Evento.EscolherOpcao("b"), 3_000)
        banco.receber(ack(0, aceite = false))
        assertEquals(FaseDaRonda.RespostaEnviada("b", Envio.RECUSADA), banco.ronda().fase)
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.EscolherOpcao("a")))
    }

    @Test
    fun `eventos de outra ronda sao descartados em silencio`() {
        val banco = naPergunta(indice = 1)
        banco.dar(Evento.EscolherOpcao("b"), 3_000)
        val antes = banco.estado
        for (texto in listOf(fimDeRonda(0, "Ana" to 10), fimDeRonda(2, "Ana" to 10), ack(0), ack(7), """{"t":"circuit_score","d":{"round_idx":1,"points":200}}""", pergunta(1), pergunta(0))) {
            assertEquals(texto, emptyList<Efeito>(), banco.receber(texto))
            assertEquals(texto, antes, banco.estado)
        }
        banco.receber(fimDeRonda(1, "Ana" to 10))
        assertEquals(1, banco.estadoComo<EstadoJogo.FimDeRonda>().resultado.indice)
        // Entre rondas, a ronda que acabou de passar também já não volta a começar.
        assertEquals(emptyList<Efeito>(), banco.receber(pergunta(1)))
        assertTrue(banco.estado is EstadoJogo.FimDeRonda)
    }

    @Test
    fun `lobby a meio de uma ronda nao muda de ecra nem mostra pontos`() {
        val banco = naPergunta()
        banco.dar(Evento.EscolherOpcao("b"), 3_000)
        val ronda = banco.ronda()
        // O servidor volta a difundir lobby, já com os pontos de quem acertou.
        banco.receber(lobby("Ana" to 10, "Rui" to 0, "Eva" to 0))
        val depois = banco.estadoComo<EstadoJogo.EmRonda>()
        assertEquals(ronda, depois.ronda)
        assertEquals(listOf("Ana", "Rui", "Eva"), depois.sala.jogadores)
        // No estado da sala só há nomes: as pontuações a meio da ronda não chegam ao ecrã.
        assertNull(depois.sala.pontosConhecidos)
    }

    @Test
    fun `a contagem de respostas so se usa nas rondas com opcoes`() {
        val pergunta = naPergunta()
        pergunta.receber("""{"t":"answer_count","d":{"answered":1,"total":2}}""")
        assertEquals(Respostas(1, 2), pergunta.ronda().respostas)
        val circuito = noCircuito()
        circuito.receber("""{"t":"answer_count","d":{"answered":1,"total":2}}""")
        assertNull(circuito.ronda().respostas)
    }

    @Test
    fun `se o fim de uma ronda se perder, a ronda seguinte comeca na mesma`() {
        val banco = naPergunta(indice = 0)
        banco.receber(pergunta(1), quandoMs = 30_000)
        assertEquals(1, banco.ronda().indice)
        assertEquals(50_000L, banco.ronda().prazoMs)
    }

    @Test
    fun `uma ronda sem duracao nao tem prazo local`() {
        val banco = noLobby()
        val efeitos = banco.receber("""{"t":"round_start","d":{"round_idx":0,"challenge":{"type":"multiple_choice","prompt":"P","options":[{"id":"a","text":"A"}]}}}""", quandoMs = 1_000)
        assertNull(banco.ronda().prazoMs)
        assertTrue(efeitos.none { it is Efeito.AgendarPrazo })
        assertEquals(listOf(Efeito.Enviar(MensagensCliente.answer("a"))), banco.dar(Evento.EscolherOpcao("a"), 999_999))
    }

    // ------------------------------------------------------------------ circuito

    @Test
    fun `o circuito comeca com a ronda e para com o fim dela`() {
        val banco = noLobby()
        val aoComecar = banco.receber(circuito(0), quandoMs = 1_000)
        assertTrue(aoComecar.last() is Efeito.IniciarCircuito)
        assertEquals(banco.ronda(), (aoComecar.last() as Efeito.IniciarCircuito).ronda)
        banco.dar(Evento.NosAtivados(0, listOf("e1")), 4_000)
        assertEquals(1, banco.ronda().nosAtivados)
        // Tocar em opções num circuito não faz nada.
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.EscolherOpcao("a")))

        val aoAcabar = banco.receber(fimDeCircuito(0, "Ana" to 10, "Rui" to 200))
        assertTrue(Efeito.PararCircuito in aoAcabar)
        assertEquals(Desfecho.Circuito(concluido = false, pontos = null, nosAtivados = 1, totalDeNos = 2), banco.estadoComo<EstadoJogo.FimDeRonda>().resultado.desfecho)
    }

    @Test
    fun `a posicao da esfera segue como progress, com os campos do enunciado`() {
        val banco = noCircuito() // a ronda começou aos 1000 ms
        val antes = banco.estado
        assertEquals(
            listOf(Efeito.EnviarPosicao("""{"t":"progress","d":{"round_idx":0,"x":0.5,"y":0.5,"active":[],"done":false}}""")),
            banco.dar(Evento.Progresso(0, 0.5, 0.5, emptyList()), 1_080),
        )
        // A lista `active` leva os nós ativados, por ordem; as coordenadas vão com quatro casas.
        assertEquals(
            listOf(Efeito.EnviarPosicao("""{"t":"progress","d":{"round_idx":0,"x":0.2346,"y":0.2,"active":["e1"],"done":false}}""")),
            banco.dar(Evento.Progresso(0, 0.234567, 0.2, listOf("e1")), 1_160),
        )
        // Pedir o envio não muda o estado: o ecrã não tem nada para redesenhar.
        assertEquals(antes, banco.estado)
    }

    @Test
    fun `progress deixa de seguir quando a ronda fecha para este jogador`() {
        fun segue(banco: Banco, quandoMs: Long, indice: Int = 0) = banco.dar(Evento.Progresso(indice, 0.4, 0.4, emptyList()), quandoMs).isNotEmpty()

        // Nos últimos 250 ms do tempo local (a ronda de 60 s começou aos 1000 ms).
        val noFim = noCircuito()
        assertTrue(segue(noFim, 61_000 - MARGEM_FINAL_DO_PROGRESS_MS - 1))
        assertFalse(segue(noFim, 61_000 - MARGEM_FINAL_DO_PROGRESS_MS))
        assertFalse(segue(noFim, 61_500))

        // Depois de concluir (já seguiu o `circuit_result`).
        val concluido = noCircuito()
        concluido.dar(Evento.MetaConcluida(0, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 9_000, tsMs = 1L), 9_000)
        assertFalse(segue(concluido, 9_500))

        // Depois de `round_end`, mesmo que a simulação ainda mande uma posição.
        val acabada = noCircuito()
        acabada.receber(fimDeCircuito(0, "Ana" to 0), 30_000)
        assertFalse(segue(acabada, 30_050))

        // De outra ronda, numa ronda de perguntas, ou sem ligação.
        assertFalse(segue(noCircuito(indice = 1), 5_000, indice = 0))
        assertFalse(segue(naPergunta(), 5_000))
        val semLigacao = noCircuito().also { it.daLigacao(EventoLigacao.Falhou(null), 4_000) }
        assertFalse(segue(semLigacao, 5_000))
        // Ao religar na mesma ronda, volta a seguir.
        semLigacao.dar(Evento.HoraDeReligar(1), 5_100)
        semLigacao.daLigacao(EventoLigacao.Aberta, 5_200)
        semLigacao.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 5_300)
        assertTrue(segue(semLigacao, 5_400))
    }

    @Test
    fun `ao concluir a meta - progress final e circuit_result, uma unica vez`() {
        val banco = noCircuito()
        banco.dar(Evento.NosAtivados(0, listOf("e1", "e2")), 9_000)
        val efeitos = banco.dar(Evento.MetaConcluida(0, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 12_500, tsMs = 1_796_000_000_000), 12_500)
        assertEquals(
            listOf(
                Efeito.PararCircuito,
                Efeito.Enviar("""{"t":"progress","d":{"round_idx":0,"x":0.5,"y":0.8,"active":["e1","e2"],"done":true}}"""),
                // activated é um número inteiro, nunca a lista; elapsed_ms conta desde a chegada de round_start.
                Efeito.Enviar("""{"t":"circuit_result","d":{"round_idx":0,"activated":2,"completed":true,"elapsed_ms":11500,"x":0.5,"y":0.8,"ts":1796000000000}}"""),
            ),
            efeitos,
        )
        assertTrue(banco.ronda().fase is FaseDaRonda.CircuitoConcluido)
        // Nem uma segunda conclusão nem mais nós mudam o que já seguiu.
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.MetaConcluida(0, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 13_000, tsMs = 1L), 13_000))
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.NosAtivados(0, listOf("e1")), 13_000))
        assertEquals(2, banco.ronda().nosAtivados)

        banco.receber("""{"t":"circuit_score","d":{"round_idx":0,"points":200}}""")
        banco.receber(ack(0)) // o servidor confirma também com answer_ack; num circuito não há nada a marcar
        banco.receber(fimDeCircuito(0, "Ana" to 200, "Rui" to 20))
        assertEquals(Desfecho.Circuito(concluido = true, pontos = 200.0, nosAtivados = 2, totalDeNos = 2), banco.estadoComo<EstadoJogo.FimDeRonda>().resultado.desfecho)
    }

    @Test
    fun `se o tempo acabar antes da meta, nao se envia circuit_result`() {
        val banco = noCircuito()
        banco.dar(Evento.NosAtivados(0, listOf("e1")), 30_000)
        assertEquals(listOf(Efeito.PararCircuito), banco.dar(Evento.PrazoEsgotado(0), 61_000))
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.MetaConcluida(0, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 61_100, tsMs = 1L), 61_100))
        assertTrue(banco.enviadas.isEmpty())
    }

    @Test
    fun `conclusoes de outra ronda ou fora de um circuito sao ignoradas`() {
        val circuito = noCircuito(indice = 1)
        assertEquals(emptyList<Efeito>(), circuito.dar(Evento.MetaConcluida(0, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 0L, tsMs = 1L)))
        assertEquals(emptyList<Efeito>(), circuito.dar(Evento.NosAtivados(0, listOf("e1"))))
        val pergunta = naPergunta()
        assertEquals(emptyList<Efeito>(), pergunta.dar(Evento.MetaConcluida(0, emptyList(), 0.5, 0.8, instanteMs = 0L, tsMs = 1L)))
        assertEquals(emptyList<Efeito>(), pergunta.dar(Evento.NosAtivados(0, listOf("e1"))))
    }

    @Test
    fun `os pontos de circuito de outra ronda nao entram nesta`() {
        val banco = noCircuito(indice = 1)
        banco.dar(Evento.MetaConcluida(1, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 9_000, tsMs = 1L), 9_000)
        val antes = banco.estado
        assertEquals(emptyList<Efeito>(), banco.receber("""{"t":"circuit_score","d":{"round_idx":0,"points":200}}"""))
        assertEquals(antes, banco.estado)
        banco.receber("""{"t":"circuit_score","d":{"round_idx":1,"points":180}}""")
        assertEquals(180.0, banco.ronda().pontosDoCircuito!!, 0.0)
    }

    @Test
    fun `os pontos do circuito que cheguem depois de round_end ainda entram no resultado`() {
        val banco = noCircuito()
        banco.dar(Evento.MetaConcluida(0, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 59_900, tsMs = 1L), 59_900)
        banco.receber(fimDeCircuito(0, "Ana" to 200))
        banco.receber("""{"t":"circuit_score","d":{"round_idx":0,"points":200}}""")
        assertEquals(200.0, (banco.estadoComo<EstadoJogo.FimDeRonda>().resultado.desfecho as Desfecho.Circuito).pontos!!, 0.0)
        // Os de outra ronda, não.
        banco.receber("""{"t":"circuit_score","d":{"round_idx":3,"points":999}}""")
        assertEquals(200.0, (banco.estadoComo<EstadoJogo.FimDeRonda>().resultado.desfecho as Desfecho.Circuito).pontos!!, 0.0)
    }

    // ------------------------------------------------------------------ quebras de ligação

    @Test
    fun `a religacao tenta cinco vezes, cada vez com mais espera, e nunca sem fim`() {
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 8_000L), (1..MAXIMO_DE_RELIGACOES).map { esperaAntesDeReligar(it) })
        val banco = naPergunta()
        assertEquals(
            listOf(Efeito.LargarLigacao, Efeito.CancelarPrazoDeEntrada, Efeito.AgendarReligacao(1, 1_000)),
            banco.daLigacao(EventoLigacao.Falhou(null)),
        )
        for (tentativa in 1 until MAXIMO_DE_RELIGACOES) {
            assertEquals(Religacao(tentativa), banco.estado.salaAtual!!.religacao)
            // Primeiro vê-se a sala por HTTP; se lá estiver, abre-se a ligação. Cada passo tem o seu prazo.
            assertEquals(listOf(Efeito.VerificarSala("ABC12", tentativa), Efeito.AgendarPrazoDeEntrada(PRAZO_DE_ENTRADA_MS)), banco.dar(Evento.HoraDeReligar(tentativa)))
            assertEquals(
                listOf(Efeito.AbrirLigacao("ABC12"), Efeito.AgendarPrazoDeEntrada(PRAZO_DE_ENTRADA_MS)),
                banco.dar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.A_JOGAR)), tentativa)),
            )
            assertEquals(
                listOf(Efeito.LargarLigacao, Efeito.CancelarPrazoDeEntrada, Efeito.AgendarReligacao(tentativa + 1, esperaAntesDeReligar(tentativa + 1))),
                banco.daLigacao(EventoLigacao.Falhou(null)),
            )
        }
        // A quinta tentativa também falha: acabaram-se. A meio do jogo, vê-se por HTTP se ele acabou.
        banco.dar(Evento.HoraDeReligar(MAXIMO_DE_RELIGACOES))
        banco.dar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.A_JOGAR)), MAXIMO_DE_RELIGACOES))
        assertEquals(
            listOf(Efeito.LargarLigacao, Efeito.CancelarPrazoDeEntrada, Efeito.PararCircuito, Efeito.RecuperarClassificacao("ABC12")),
            banco.daLigacao(EventoLigacao.Falhou(null)),
        )
        assertEquals(Religacao(MAXIMO_DE_RELIGACOES, aRecuperarClassificacao = true), banco.estado.salaAtual!!.religacao)
        // A partir daqui já não se abre mais nenhuma ligação, aconteça o que acontecer.
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.HoraDeReligar(MAXIMO_DE_RELIGACOES)))
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.HoraDeReligar(MAXIMO_DE_RELIGACOES + 1)))
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.PrazoDeEntradaEsgotado))
        assertEquals(emptyList<Efeito>(), banco.daLigacao(EventoLigacao.Falhou(null)))
        assertEquals(emptyList<Efeito>(), banco.daLigacao(EventoLigacao.Aberta))
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.A_JOGAR)), MAXIMO_DE_RELIGACOES)))
        // Ao todo: cinco verificações e cinco ligações, nem mais uma.
        assertEquals(MAXIMO_DE_RELIGACOES, banco.efeitos.count { it is Efeito.VerificarSala })
        assertEquals(MAXIMO_DE_RELIGACOES, banco.efeitos.count { it is Efeito.AbrirLigacao })
    }

    @Test
    fun `a ligacao cai no fim da partida - a classificacao final recupera-se por HTTP`() {
        val banco = naPergunta(indice = 2)
        banco.esgotarReligacoes()
        val efeitos = banco.dar(Evento.ClassificacaoRecuperada(sucesso(sala(FaseSala.TERMINADA, "Ana" to 10.0, "Rui" to 30.0))))
        val podio = banco.estadoComo<EstadoJogo.Podio>()
        assertEquals(OrigemDoPodio.RECUPERADA, podio.origem)
        assertEquals(listOf(Pontuacao("Rui", 30.0), Pontuacao("Ana", 10.0)), podio.classificacao)
        assertNull(podio.sala)
        assertTrue(Efeito.CancelarPendentes in efeitos)
    }

    @Test
    fun `esgotadas as tentativas com o jogo ainda a decorrer - volta ao inicio com a mensagem certa`() {
        val aDecorrer = naPergunta().also { it.esgotarReligacoes() }
        aDecorrer.dar(Evento.ClassificacaoRecuperada(sucesso(sala(FaseSala.A_JOGAR, "Rui" to 30.0))))
        assertEquals(EstadoJogo.Inicio(Aviso.LigacaoPerdida), aDecorrer.estado)

        val semRede = naPergunta().also { it.esgotarReligacoes() }
        semRede.dar(Evento.ClassificacaoRecuperada(Resultado.Falha(FalhaHttp.SemLigacao)))
        assertEquals(EstadoJogo.Inicio(Aviso.LigacaoPerdida), semRede.estado)

        val expirada = naPergunta().also { it.esgotarReligacoes() }
        expirada.dar(Evento.ClassificacaoRecuperada(recusa(404)))
        assertEquals(EstadoJogo.Inicio(Aviso.SessaoExpirada), expirada.estado)
    }

    @Test
    fun `no lobby, esgotadas as tentativas, volta ao inicio sem pedir classificacao nenhuma`() {
        val banco = noLobby()
        val efeitos = banco.esgotarReligacoes()
        assertEquals(EstadoJogo.Inicio(Aviso.LigacaoPerdida), banco.estado)
        assertTrue(efeitos.none { it is Efeito.RecuperarClassificacao })
        assertTrue(Efeito.CancelarPendentes in efeitos)
    }

    @Test
    fun `uma classificacao recuperada que ninguem pediu e ignorada`() {
        val banco = naPergunta()
        val antes = banco.estado
        banco.dar(Evento.ClassificacaoRecuperada(sucesso(sala(FaseSala.TERMINADA, "Rui" to 30.0))))
        assertEquals(antes, banco.estado)
    }

    @Test
    fun `sessao expirada - a sala deixou de existir quando se tentou religar`() {
        for (evento in listOf(EventoLigacao.Fechada(4004, "room not found"), EventoLigacao.Falhou(404), EventoLigacao.Falhou(403))) {
            val banco = noLobby()
            banco.daLigacao(EventoLigacao.Falhou(null))
            banco.dar(Evento.HoraDeReligar(1))
            if (evento is EventoLigacao.Fechada) banco.daLigacao(EventoLigacao.Aberta)
            banco.daLigacao(evento)
            assertEquals(EstadoJogo.Inicio(Aviso.SessaoExpirada), banco.estado)
        }
    }

    @Test
    fun `ao religar volta a enviar join com o mesmo nome e retoma a mesma ronda`() {
        val banco = naPergunta()
        banco.receber(lobby("Ana" to 0, "Rui" to 0))
        banco.daLigacao(EventoLigacao.Fechada(1006, ""), 4_000)
        // Sem ligação não se responde: os botões ficam à espera.
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.EscolherOpcao("b"), 4_500))
        banco.dar(Evento.HoraDeReligar(1), 5_000)
        assertEquals(listOf(Efeito.Enviar(MensagensCliente.join("Ana"))), banco.daLigacao(EventoLigacao.Aberta, 5_200))
        banco.receber(lobby("Rui" to 0, "Ana" to 0), 5_300)
        assertEquals(Religacao(1), banco.estado.salaAtual!!.religacao)
        assertEquals(listOf(Efeito.CancelarPrazoDeEntrada), banco.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 5_300))
        // A ronda é a mesma e o tempo é o mesmo: a pergunta continua no ecrã e já se pode responder.
        val retomada = banco.estadoComo<EstadoJogo.EmRonda>()
        assertNull(retomada.sala.religacao)
        assertEquals(21_000L, retomada.ronda.prazoMs)
        assertEquals(listOf(Efeito.Enviar(MensagensCliente.answer("b"))), banco.dar(Evento.EscolherOpcao("b"), 6_000))
    }

    @Test
    fun `quem tinha pontos e volta com zero e avisado, quem nao tinha nao`() {
        val comPontos = naPergunta(indice = 0)
        comPontos.receber(fimDeRonda(0, "Ana" to 10, "Rui" to 0))
        comPontos.receber(pergunta(1), 30_000)
        comPontos.daLigacao(EventoLigacao.Falhou(null), 31_000)
        comPontos.dar(Evento.HoraDeReligar(1), 32_000)
        comPontos.daLigacao(EventoLigacao.Aberta, 32_100)
        assertEquals(
            listOf(Efeito.CancelarPrazoDeEntrada, Efeito.Avisar(AvisoBreve.PontosPerdidos)),
            comPontos.receber(state("active", 1, "Rui" to 0, "Ana" to 0), 32_200),
        )

        val semPontos = naPergunta(indice = 0)
        semPontos.receber(fimDeRonda(0, "Ana" to 0, "Rui" to 10))
        semPontos.receber(pergunta(1), 30_000)
        semPontos.daLigacao(EventoLigacao.Falhou(null), 31_000)
        semPontos.dar(Evento.HoraDeReligar(1), 32_000)
        semPontos.daLigacao(EventoLigacao.Aberta, 32_100)
        assertEquals(listOf(Efeito.CancelarPrazoDeEntrada), semPontos.receber(state("active", 1, "Rui" to 10, "Ana" to 0), 32_200))

        // Se um dia o servidor passar a guardar os pontos de quem volta, a aplicação não inventa perdas.
        val guardados = naPergunta(indice = 0)
        guardados.receber(fimDeRonda(0, "Ana" to 10, "Rui" to 0))
        guardados.daLigacao(EventoLigacao.Falhou(null), 22_000)
        guardados.dar(Evento.HoraDeReligar(1), 23_000)
        guardados.daLigacao(EventoLigacao.Aberta, 23_100)
        assertEquals(listOf(Efeito.CancelarPrazoDeEntrada), guardados.receber(state("active", 0, "Rui" to 0, "Ana" to 10), 23_200))
    }

    /** Responde, perde a ligação (com ou sem confirmação da resposta) e volta a entrar na mesma ronda. */
    private fun respondeECai(confirmada: Boolean): Banco = naPergunta().also {
        it.dar(Evento.EscolherOpcao("b"), 3_000)
        if (confirmada) it.receber(ack(0), 3_100)
        it.daLigacao(EventoLigacao.Falhou(null), 4_000)
        it.dar(Evento.HoraDeReligar(1), 5_000)
        it.daLigacao(EventoLigacao.Aberta, 5_100)
    }

    @Test
    fun `uma resposta que o servidor nao chegou a confirmar volta a seguir depois de religar`() {
        val banco = respondeECai(confirmada = false)
        val efeitos = banco.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 5_200)
        assertEquals(listOf(Efeito.CancelarPrazoDeEntrada, Efeito.Enviar(MensagensCliente.answer("b"))), efeitos)
        assertEquals(FaseDaRonda.RespostaEnviada("b", Envio.ENVIADA, reenviada = true), banco.ronda().fase)
        // Os botões continuam bloqueados: a escolha do jogador é a mesma.
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.EscolherOpcao("a"), 6_000))
        // Se afinal o servidor já a tinha, diz «already answered»: fica dada como entregue, sem alarme.
        assertEquals(emptyList<Efeito>(), banco.receber(erro("already answered"), 6_100))
        assertEquals(FaseDaRonda.RespostaEnviada("b", Envio.ACEITE, reenviada = true), banco.ronda().fase)
    }

    @Test
    fun `a resposta por confirmar so volta a seguir uma vez, por muitas quebras que haja`() {
        val banco = respondeECai(confirmada = false)
        banco.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 5_200)
        assertEquals(2, banco.enviadas.count { it.contains("\"answer\"") })
        // Segunda quebra, ainda sem confirmação do servidor.
        banco.daLigacao(EventoLigacao.Falhou(null), 6_000)
        banco.dar(Evento.HoraDeReligar(1), 7_000)
        banco.daLigacao(EventoLigacao.Aberta, 7_100)
        assertEquals(listOf(Efeito.CancelarPrazoDeEntrada), banco.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 7_200))
        assertEquals(2, banco.enviadas.count { it.contains("\"answer\"") })
    }

    @Test
    fun `uma resposta que o servidor diz que nao serviu fica recusada e nao e dada como certa`() {
        for (motivo in listOf("round expired", "invalid option", "answer required")) {
            val banco = naPergunta()
            banco.dar(Evento.EscolherOpcao("b"), 3_000)
            // O aviso discreto aparece, e a resposta deixa de estar por confirmar.
            assertEquals(motivo, listOf(Efeito.Avisar(AvisoBreve.ErroDoServidor(motivo))), banco.receber(erro(motivo)))
            assertEquals(motivo, FaseDaRonda.RespostaEnviada("b", Envio.RECUSADA), banco.ronda().fase)
            // A opção «b» era a certa, mas a resposta não contou: não se diz «Acertaste».
            banco.receber(fimDeRonda(0, "Ana" to 0, "Rui" to 10))
            assertEquals(motivo, Desfecho.Escolha(Opcao("b", "4"), listOf("4"), acertou = null, recusada = true), banco.estadoComo<EstadoJogo.FimDeRonda>().resultado.desfecho)
        }
        // Depois de recusada, uma quebra de ligação não a faz seguir outra vez.
        val banco = naPergunta()
        banco.dar(Evento.EscolherOpcao("b"), 3_000)
        banco.receber(ack(0, aceite = false))
        banco.daLigacao(EventoLigacao.Falhou(null), 4_000)
        banco.dar(Evento.HoraDeReligar(1), 5_000)
        banco.daLigacao(EventoLigacao.Aberta, 5_100)
        assertEquals(listOf(Efeito.CancelarPrazoDeEntrada), banco.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 5_200))
    }

    @Test
    fun `uma resposta ja confirmada nunca e repetida`() {
        val banco = respondeECai(confirmada = true)
        assertEquals(listOf(Efeito.CancelarPrazoDeEntrada), banco.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 5_200))
        assertEquals(1, banco.enviadas.count { it.contains("\"answer\"") })
        // Fora desse caso, «already answered» é um erro como os outros: aparece como aviso.
        assertEquals(listOf(Efeito.Avisar(AvisoBreve.ErroDoServidor("already answered"))), banco.receber(erro("already answered")))
    }

    @Test
    fun `religar depois de o tempo local acabar - nao envia nada e espera pelo fim da ronda`() {
        val banco = naPergunta()
        banco.dar(Evento.EscolherOpcao("b"), 3_000)
        banco.daLigacao(EventoLigacao.Falhou(null), 4_000)
        banco.dar(Evento.PrazoEsgotado(0), 21_000)
        banco.dar(Evento.HoraDeReligar(1), 21_500)
        banco.daLigacao(EventoLigacao.Aberta, 21_600)
        val efeitos = banco.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 21_700)
        assertTrue(efeitos.none { it is Efeito.Enviar })
        assertEquals(FaseDaRonda.RespostaEnviada("b", Envio.ENVIADA), banco.ronda().fase)

        val semResposta = naPergunta()
        semResposta.daLigacao(EventoLigacao.Falhou(null), 4_000)
        semResposta.dar(Evento.HoraDeReligar(1), 21_500)
        semResposta.daLigacao(EventoLigacao.Aberta, 21_600)
        semResposta.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 21_700)
        assertEquals(FaseDaRonda.TempoEsgotado, semResposta.ronda().fase)
        // O fim da ronda chega e mostra-se como de costume.
        semResposta.receber(fimDeRonda(0, "Rui" to 10, "Ana" to 0), 21_800)
        assertEquals(0, semResposta.estadoComo<EstadoJogo.FimDeRonda>().resultado.indice)
    }

    @Test
    fun `religar com outra ronda ja a decorrer - espera pela seguinte`() {
        val banco = naPergunta(indice = 0)
        banco.daLigacao(EventoLigacao.Falhou(null), 4_000)
        banco.dar(Evento.HoraDeReligar(1), 30_000)
        banco.daLigacao(EventoLigacao.Aberta, 30_100)
        val efeitos = banco.receber(state("active", 1, "Rui" to 10, "Ana" to 0), 30_200)
        assertEquals(EstadoJogo.AEsperaDeRonda(Sala(sessao, listOf("Rui", "Ana"), pontosConhecidos = 0.0), rondaEmCurso = 1), banco.estado)
        assertTrue(Efeito.PararCircuito in efeitos)

        // Entre rondas é igual: se a seguinte já começou, o desafio dela não volta a ser enviado.
        val entreRondas = naPergunta(indice = 0)
        entreRondas.receber(fimDeRonda(0, "Rui" to 10, "Ana" to 0))
        entreRondas.daLigacao(EventoLigacao.Falhou(null))
        entreRondas.dar(Evento.HoraDeReligar(1))
        entreRondas.daLigacao(EventoLigacao.Aberta)
        entreRondas.receber(state("active", 1, "Rui" to 10, "Ana" to 0))
        assertTrue(entreRondas.estado is EstadoJogo.AEsperaDeRonda)

        // Se ainda for a mesma, o resultado continua no ecrã.
        val mesma = naPergunta(indice = 0)
        mesma.receber(fimDeRonda(0, "Rui" to 10, "Ana" to 0))
        mesma.daLigacao(EventoLigacao.Falhou(null))
        mesma.dar(Evento.HoraDeReligar(1))
        mesma.daLigacao(EventoLigacao.Aberta)
        mesma.receber(state("active", 0, "Rui" to 10, "Ana" to 0))
        assertEquals(0, mesma.estadoComo<EstadoJogo.FimDeRonda>().resultado.indice)
        assertNull(mesma.estado.salaAtual!!.religacao)
    }

    @Test
    fun `religar com o jogo ja terminado - mostra a classificacao que o servidor tiver`() {
        val banco = naPergunta(indice = 2)
        banco.daLigacao(EventoLigacao.Falhou(null))
        banco.dar(Evento.HoraDeReligar(1))
        banco.daLigacao(EventoLigacao.Aberta)
        banco.receber(state("finished", 3, "Rui" to 30, "Ana" to 0))
        val podio = banco.estadoComo<EstadoJogo.Podio>()
        assertEquals(OrigemDoPodio.RECUPERADA, podio.origem)
        assertEquals(listOf(Pontuacao("Rui", 30.0), Pontuacao("Ana", 0.0)), podio.classificacao)
        // A ligação está aberta: ao sair, fecha-se com 1000.
        assertTrue(Efeito.FecharLigacao in banco.dar(Evento.Sair))
    }

    @Test
    fun `ao religar, uma recusa que nao seja sala cheia conta como tentativa falhada`() {
        val banco = naPergunta()
        banco.daLigacao(EventoLigacao.Falhou(null))
        banco.dar(Evento.HoraDeReligar(1))
        banco.daLigacao(EventoLigacao.Aberta)
        // O servidor ainda não deu pela quebra e acha que o nome está ocupado.
        assertEquals(
            listOf(Efeito.FecharLigacao, Efeito.CancelarPrazoDeEntrada, Efeito.AgendarReligacao(2, 2_000)),
            banco.receber(erro("name already taken")),
        )
        assertEquals(Religacao(2), banco.estado.salaAtual!!.religacao)

        val cheia = naPergunta()
        cheia.daLigacao(EventoLigacao.Falhou(null))
        cheia.dar(Evento.HoraDeReligar(1))
        cheia.daLigacao(EventoLigacao.Aberta)
        cheia.receber(erro("room full"))
        assertEquals(EstadoJogo.Inicio(Aviso.SalaCheia), cheia.estado)
    }

    @Test
    fun `no lobby, se o servidor recusar sempre a reentrada, a mensagem final traz o motivo`() {
        val banco = noLobby()
        banco.daLigacao(EventoLigacao.Falhou(null))
        for (tentativa in 1..MAXIMO_DE_RELIGACOES) {
            banco.dar(Evento.HoraDeReligar(tentativa))
            banco.daLigacao(EventoLigacao.Aberta)
            banco.receber(erro("name already taken"))
        }
        assertEquals(EstadoJogo.Inicio(Aviso.EntradaRecusada("name already taken")), banco.estado)
    }

    @Test
    fun `uma tentativa de religar sem resposta conta como falhada`() {
        val banco = naPergunta()
        banco.daLigacao(EventoLigacao.Falhou(null))
        banco.dar(Evento.HoraDeReligar(1))
        banco.daLigacao(EventoLigacao.Aberta)
        assertEquals(
            listOf(Efeito.LargarLigacao, Efeito.CancelarPrazoDeEntrada, Efeito.AgendarReligacao(2, 2_000)),
            banco.dar(Evento.PrazoDeEntradaEsgotado),
        )
        // Com a ligação boa, esse prazo não faz nada.
        val ligado = naPergunta()
        assertEquals(emptyList<Efeito>(), ligado.dar(Evento.PrazoDeEntradaEsgotado))
    }

    @Test
    fun `o aviso de uma religacao antiga nao abre uma ligacao a mais`() {
        val banco = naPergunta()
        banco.daLigacao(EventoLigacao.Falhou(null))
        banco.dar(Evento.HoraDeReligar(1))
        banco.daLigacao(EventoLigacao.Falhou(null))
        // Está à espera da tentativa 2; o aviso da 1 (repetido) e o de uma futura não contam.
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.HoraDeReligar(1)))
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.HoraDeReligar(3)))
        // E com a ligação boa, nenhum conta.
        val ligado = naPergunta()
        assertEquals(emptyList<Efeito>(), ligado.dar(Evento.HoraDeReligar(1)))
    }

    @Test
    fun `circuito concluido sem ligacao - o resultado segue ao religar, uma unica vez`() {
        val banco = noCircuito()
        banco.dar(Evento.NosAtivados(0, listOf("e1", "e2")), 8_000)
        banco.daLigacao(EventoLigacao.Falhou(null), 9_000)
        // O jogador chega à meta enquanto a aplicação tenta religar.
        banco.dar(Evento.MetaConcluida(0, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 10_000, tsMs = 77L), 10_000)
        assertTrue(banco.ronda().fase is FaseDaRonda.CircuitoConcluido)
        banco.dar(Evento.HoraDeReligar(1), 10_500)
        banco.daLigacao(EventoLigacao.Aberta, 10_600)
        val efeitos = banco.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 10_700)
        assertEquals(
            listOf(
                Efeito.CancelarPrazoDeEntrada,
                Efeito.Enviar(MensagensCliente.progress(0, 0.5, 0.8, listOf("e1", "e2"), concluido = true)),
                // O tempo decorrido é o do momento em que chegou à meta, não o da religação.
                Efeito.Enviar(MensagensCliente.circuitResult(0, 2, 9_000, 0.5, 0.8, 77L)),
            ),
            efeitos,
        )
        // Confirmado pelo servidor, já não volta a seguir numa segunda quebra. Como o servidor
        // devolve o jogador com 0 pontos, os 180 perderam-se: aparece o aviso, e mais nada.
        banco.receber("""{"t":"circuit_score","d":{"round_idx":0,"points":180}}""", 10_800)
        banco.daLigacao(EventoLigacao.Falhou(null), 11_000)
        banco.dar(Evento.HoraDeReligar(1), 12_000)
        banco.daLigacao(EventoLigacao.Aberta, 12_100)
        assertEquals(
            listOf(Efeito.CancelarPrazoDeEntrada, Efeito.Avisar(AvisoBreve.PontosPerdidos)),
            banco.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 12_200),
        )
        assertEquals(1, banco.enviadas.count { it.contains("\"circuit_result\"") })
    }

    @Test
    fun `circuito concluido com a ligacao nova ja aberta mas ainda sem state - um unico envio`() {
        val banco = noCircuito()
        banco.dar(Evento.NosAtivados(0, listOf("e1", "e2")), 8_000)
        banco.daLigacao(EventoLigacao.Falhou(null), 9_000)
        banco.dar(Evento.HoraDeReligar(1), 10_000)
        banco.daLigacao(EventoLigacao.Aberta, 10_100) // o join já seguiu pela ligação nova
        // A meta é concluída neste intervalo: ainda não se envia nada, apesar de haver ligação.
        assertEquals(listOf<Efeito>(Efeito.PararCircuito), banco.dar(Evento.MetaConcluida(0, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 10_200, tsMs = 77L), 10_200))
        banco.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 10_300)
        assertEquals(1, banco.enviadas.count { it.contains("\"circuit_result\"") })
        assertEquals(1, banco.enviadas.count { it.contains("\"done\":true") })
        // Uma segunda quebra antes de `circuit_score`: como não há confirmação, volta a seguir uma vez...
        banco.daLigacao(EventoLigacao.Falhou(null), 11_000)
        banco.dar(Evento.HoraDeReligar(1), 12_000)
        banco.daLigacao(EventoLigacao.Aberta, 12_100)
        banco.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 12_200)
        assertEquals(2, banco.enviadas.count { it.contains("\"circuit_result\"") })
        // ...e só uma: uma terceira quebra já não o repete.
        banco.daLigacao(EventoLigacao.Falhou(null), 13_000)
        banco.dar(Evento.HoraDeReligar(1), 14_000)
        banco.daLigacao(EventoLigacao.Aberta, 14_100)
        banco.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 14_200)
        assertEquals(2, banco.enviadas.count { it.contains("\"circuit_result\"") })
    }

    @Test
    fun `quem conclui mesmo antes do fim conta, ainda que o aviso do temporizador passe a frente`() {
        val banco = noCircuito() // começou aos 1000 ms; 60 s de ronda: acaba aos 61 000
        // O temporizador avisa aos 61 000; a conclusão, feita aos 60 960, só é tratada depois.
        banco.dar(Evento.PrazoEsgotado(0), 61_000)
        assertEquals(FaseDaRonda.TempoEsgotado, banco.ronda().fase)
        val efeitos = banco.dar(Evento.MetaConcluida(0, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 60_960, tsMs = 9L), 61_002)
        assertEquals(1, efeitos.count { it is Efeito.Enviar && it.mensagem.contains("\"circuit_result\"") })
        // O tempo decorrido é o do instante da conclusão, não o do tratamento.
        assertTrue(banco.enviadas.last().contains("\"elapsed_ms\":59960"))
        assertTrue(banco.ronda().fase is FaseDaRonda.CircuitoConcluido)
    }

    @Test
    fun `chegar a meta sem ligacao e nunca conseguir enviar nao conta como circuito concluido`() {
        val banco = noCircuito()
        banco.dar(Evento.NosAtivados(0, listOf("e1", "e2")), 50_000)
        banco.daLigacao(EventoLigacao.Falhou(null), 55_000)
        banco.dar(Evento.MetaConcluida(0, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 58_000, tsMs = 9L), 58_000)
        val fase = banco.ronda().fase as FaseDaRonda.CircuitoConcluido
        assertFalse(fase.enviada)
        // A ligação só volta depois de o tempo acabar: o resultado já não segue.
        banco.dar(Evento.PrazoEsgotado(0), 61_000)
        banco.dar(Evento.HoraDeReligar(1), 62_000)
        banco.daLigacao(EventoLigacao.Aberta, 62_100)
        banco.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 62_200)
        assertTrue(banco.enviadas.none { it.contains("circuit_result") })
        banco.receber(fimDeCircuito(0, "Rui" to 200, "Ana" to 20), 62_300)
        // O ecrã não diz «Circuito concluído»: o servidor nunca soube.
        assertEquals(Desfecho.Circuito(concluido = false, pontos = null, nosAtivados = 2, totalDeNos = 2), banco.estadoComo<EstadoJogo.FimDeRonda>().resultado.desfecho)
    }

    @Test
    fun `a meta concluida depois do prazo local ja nao e enviada, mesmo antes do aviso do temporizador`() {
        val banco = noCircuito() // começou aos 1000 ms; 60 s de ronda
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.MetaConcluida(0, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 61_000, tsMs = 1L), 61_000))
        assertEquals(FaseDaRonda.AJogar, banco.ronda().fase)
        assertTrue(banco.enviadas.isEmpty())
        // Um instante antes ainda vai.
        val aTempo = noCircuito()
        aTempo.dar(Evento.MetaConcluida(0, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 60_999, tsMs = 1L), 60_999)
        assertEquals(1, aTempo.enviadas.count { it.contains("\"circuit_result\"") })
    }

    @Test
    fun `round_start a meio de uma religacao, antes de state, da a reentrada por feita`() {
        val banco = naPergunta(indice = 0)
        banco.receber(fimDeRonda(0, "Rui" to 10, "Ana" to 0))
        banco.daLigacao(EventoLigacao.Falhou(null))
        banco.dar(Evento.HoraDeReligar(1))
        banco.daLigacao(EventoLigacao.Aberta)
        // A ronda seguinte arranca neste instante e a mensagem dela chega antes de `state`.
        val efeitos = banco.receber(pergunta(1), 30_000)
        assertTrue(Efeito.CancelarPrazoDeEntrada in efeitos)
        val emRonda = banco.estadoComo<EstadoJogo.EmRonda>()
        assertNull(emRonda.sala.religacao)
        // Já se pode responder, sem esperar por `state`.
        assertEquals(listOf(Efeito.Enviar(MensagensCliente.answer("b"))), banco.dar(Evento.EscolherOpcao("b"), 31_000))
        // O `state` que chega atrasado, ainda com a fotografia de antes da ronda, não a tira do ecrã.
        banco.receber(state("active", 0, "Rui" to 10, "Ana" to 0), 31_100)
        assertEquals(1, banco.ronda().indice)
        banco.receber(state("lobby", 0, "Rui" to 10, "Ana" to 0), 31_200)
        assertEquals(1, banco.ronda().indice)
        // E o prazo de entrada, que já não diz respeito a nada, também não.
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.PrazoDeEntradaEsgotado, 45_000))
    }

    @Test
    fun `se o servidor aceitar o arranque mas a ronda nao comecar, o botao volta`() {
        val banco = noLobby()
        banco.dar(Evento.PedirArranque)
        assertEquals(listOf(Efeito.AgendarPrazoDeArranque(PRAZO_DE_ARRANQUE_MS)), banco.dar(Evento.ArranqueRespondido(sucesso(Unit))))
        assertTrue(banco.estadoComo<EstadoJogo.NoLobby>().aArrancar)
        banco.dar(Evento.PrazoDeArranqueEsgotado)
        assertFalse(banco.estadoComo<EstadoJogo.NoLobby>().aArrancar)
        assertEquals(listOf(Efeito.Arrancar("ABC12")), banco.dar(Evento.PedirArranque))
        // Com a ronda já a decorrer, esse prazo não faz nada.
        val aJogar = naPergunta()
        val antes = aJogar.estado
        aJogar.dar(Evento.PrazoDeArranqueEsgotado)
        assertEquals(antes, aJogar.estado)
    }

    @Test
    fun `religar de volta ao lobby devolve o botao de comecar`() {
        val banco = noLobby()
        banco.dar(Evento.PedirArranque)
        banco.daLigacao(EventoLigacao.Falhou(null))
        banco.dar(Evento.HoraDeReligar(1))
        banco.daLigacao(EventoLigacao.Aberta)
        banco.receber(state("lobby", 0, "Rui" to 0, "Ana" to 0))
        assertFalse(banco.estadoComo<EstadoJogo.NoLobby>().aArrancar)
        assertEquals(listOf(Efeito.Arrancar("ABC12")), banco.dar(Evento.PedirArranque))
    }

    @Test
    fun `com dois jogadores com o mesmo nome a aplicacao nao adivinha qual e o seu`() {
        val banco = naPergunta(indice = 0)
        // Duas «Ana» na classificação: não se sabe qual é a deste telemóvel.
        banco.receber(fimDeRonda(0, "Ana" to 20, "Rui" to 0, "Ana" to 10))
        assertNull(banco.estadoComo<EstadoJogo.FimDeRonda>().sala.pontosConhecidos)
        // Ao reentrar, quem acabou de entrar é o último da lista: é esse que conta.
        val unico = naPergunta(indice = 0)
        unico.receber(fimDeRonda(0, "Ana" to 10, "Rui" to 0))
        unico.daLigacao(EventoLigacao.Falhou(null))
        unico.dar(Evento.HoraDeReligar(1))
        unico.daLigacao(EventoLigacao.Aberta)
        val efeitos = unico.receber(state("active", 0, "Ana" to 20, "Rui" to 0, "Ana" to 0))
        assertTrue(Efeito.Avisar(AvisoBreve.PontosPerdidos) in efeitos)
        assertEquals(0.0, unico.estado.salaAtual!!.pontosConhecidos!!, 0.0)
    }

    @Test
    fun `os pontos de um circuito tambem contam para o aviso de pontos perdidos`() {
        val banco = noCircuito() // primeira ronda: ainda não houve nenhuma classificação
        banco.dar(Evento.MetaConcluida(0, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 9_000, tsMs = 1L), 9_000)
        banco.receber("""{"t":"circuit_score","d":{"round_idx":0,"points":200}}""", 9_100)
        assertEquals(FaseDaRonda.CircuitoConcluido(Conclusao(listOf("e1", "e2"), 0.5, 0.8, 8_000, 1L), enviada = true, confirmada = true), banco.ronda().fase)
        banco.daLigacao(EventoLigacao.Falhou(null), 10_000)
        banco.dar(Evento.HoraDeReligar(1), 11_000)
        banco.daLigacao(EventoLigacao.Aberta, 11_100)
        // O servidor devolve o jogador com 0 pontos: os 200 do circuito foram-se.
        val efeitos = banco.receber(state("active", 0, "Rui" to 0, "Ana" to 0), 11_200)
        assertEquals(listOf(Efeito.CancelarPrazoDeEntrada, Efeito.Avisar(AvisoBreve.PontosPerdidos)), efeitos)
        // Deixam de ser mostrados, e o resultado já confirmado não volta a seguir.
        assertNull(banco.ronda().pontosDoCircuito)
        banco.receber(fimDeCircuito(0, "Rui" to 20, "Ana" to 0))
        assertEquals(Desfecho.Circuito(concluido = true, pontos = null, nosAtivados = 2, totalDeNos = 2), banco.estadoComo<EstadoJogo.FimDeRonda>().resultado.desfecho)
    }

    @Test
    fun `depois de religar com sucesso, a contagem de tentativas recomeca`() {
        val banco = noLobby()
        banco.daLigacao(EventoLigacao.Falhou(null))
        banco.dar(Evento.HoraDeReligar(1))
        banco.daLigacao(EventoLigacao.Falhou(null))
        banco.dar(Evento.HoraDeReligar(2))
        banco.daLigacao(EventoLigacao.Aberta)
        banco.receber(state("lobby", 0, "Rui" to 0, "Ana" to 0))
        assertNull(banco.estadoComo<EstadoJogo.NoLobby>().sala.religacao)
        assertEquals(Efeito.AgendarReligacao(1, 1_000), banco.daLigacao(EventoLigacao.Falhou(null)).last())
    }

    @Test
    fun `sem ligacao nao se pode comecar o jogo`() {
        val banco = noLobby()
        banco.daLigacao(EventoLigacao.Falhou(null))
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.PedirArranque))
    }

    // ------------------------------------------------------------------ pódio e saída

    @Test
    fun `depois de game_over nada mexe no podio`() {
        val banco = naPergunta(indice = 2)
        banco.receber(fimDeRonda(2, "Ana" to 10, "Rui" to 30))
        val aoAcabar = banco.receber(fimDoJogo("Ana" to 10, "Eva" to 30, "Rui" to 30))
        assertTrue(Efeito.CancelarPendentes in aoAcabar)
        val podio = banco.estado
        // Ordenado por pontos; nos empates fica a ordem do servidor.
        assertEquals(listOf("Eva", "Rui", "Ana"), (podio as EstadoJogo.Podio).classificacao.map { it.nome })
        assertEquals(OrigemDoPodio.FIM_DO_JOGO, podio.origem)
        for (texto in listOf(lobby("Ana" to 10, "Eva" to 30, "Rui" to 30, "Zé" to 0), """{"t":"player_left","d":{"name":"Eva","player_count":2}}""", state("finished", 3, "Zé" to 0), pergunta(3), fimDeRonda(2, "Ana" to 999), fimDoJogo("Zé" to 999), erro("room full"))) {
            assertEquals(texto, emptyList<Efeito>(), banco.receber(texto))
            assertEquals(texto, podio, banco.estado)
        }
        // Nem a ligação a cair: não se tenta religar com o jogo acabado.
        assertEquals(emptyList<Efeito>(), banco.daLigacao(EventoLigacao.Falhou(null)))
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.HoraDeReligar(1)))
        assertEquals(podio, banco.estado)
    }

    @Test
    fun `o botao do podio fecha a ligacao com 1000 e volta ao inicio`() {
        val banco = naPergunta(indice = 2)
        banco.receber(fimDoJogo("Ana" to 10))
        assertEquals(listOf(Efeito.PararCircuito, Efeito.CancelarPendentes, Efeito.FecharLigacao), banco.dar(Evento.Sair))
        assertEquals(EstadoJogo.Inicio(), banco.estado)
    }

    // ------------------------------------------------------------------ ver a sala antes de religar

    /** Uma pergunta a decorrer, com a ligação caída e a primeira tentativa de religar a começar. */
    private fun aVerASala(): Banco = naPergunta().also {
        it.daLigacao(EventoLigacao.Falhou(null), 5_000)
        it.dar(Evento.HoraDeReligar(1), 6_000)
    }

    @Test
    fun `se o jogo acabou enquanto nao havia ligacao nao se volta a entrar - pede-se a classificacao final`() {
        val banco = aVerASala()
        val efeitos = banco.dar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.TERMINADA, "Ana" to 30.0, "Rui" to 10.0)), 1), 6_200)
        // Nem ligação nova nem `join`: o servidor punha este jogador outra vez na sala, com zero pontos.
        assertEquals(listOf(Efeito.CancelarPrazoDeEntrada, Efeito.PararCircuito, Efeito.RecuperarClassificacao("ABC12")), efeitos)
        assertTrue(banco.efeitos.none { it is Efeito.AbrirLigacao })
        assertEquals(Religacao(1, aRecuperarClassificacao = true), banco.estado.salaAtual!!.religacao)

        // A classificação chega pelo pedido próprio (o que tenta `/results` e recorre à sala).
        banco.dar(Evento.ClassificacaoRecuperada(sucesso(sala(FaseSala.TERMINADA, "Rui" to 10.0, "Ana" to 30.0))), 6_500)
        val podio = banco.estadoComo<EstadoJogo.Podio>()
        assertEquals(OrigemDoPodio.RECUPERADA, podio.origem)
        assertEquals(listOf(Pontuacao("Ana", 30.0), Pontuacao("Rui", 10.0)), podio.classificacao)
        assertTrue("nunca se enviou join", banco.enviadas.none { "join" in it })
    }

    @Test
    fun `se a sala deixou de existir ao religar a sessao expirou`() {
        val banco = aVerASala()
        val efeitos = banco.dar(Evento.SalaVerificada("ABC12", recusa(404), 1))
        assertEquals(EstadoJogo.Inicio(Aviso.SessaoExpirada), banco.estado)
        assertEquals(listOf(Efeito.PararCircuito, Efeito.CancelarPendentes, Efeito.LargarLigacao), efeitos)
    }

    @Test
    fun `se nao se conseguir ver a sala a tentativa conta como falhada`() {
        for (falha in listOf<Resultado<Nothing>>(Resultado.Falha(FalhaHttp.SemLigacao), recusa(500))) {
            val banco = aVerASala()
            assertEquals(
                listOf(Efeito.LargarLigacao, Efeito.CancelarPrazoDeEntrada, Efeito.AgendarReligacao(2, 2_000)),
                banco.dar(Evento.SalaVerificada("ABC12", falha, 1)),
            )
            assertEquals(Religacao(2), banco.estado.salaAtual!!.religacao)
        }
        // E o prazo vale também para este passo: sem resposta nenhuma, passa-se à tentativa seguinte.
        val semResposta = aVerASala()
        semResposta.dar(Evento.PrazoDeEntradaEsgotado)
        assertEquals(Religacao(2), semResposta.estado.salaAtual!!.religacao)
    }

    @Test
    fun `a resposta a verificacao de uma tentativa que ja passou e posta de parte`() {
        val banco = aVerASala()
        // A primeira tentativa ficou sem resposta até ao prazo; a segunda ainda não começou.
        banco.dar(Evento.PrazoDeEntradaEsgotado)
        val terminada = sucesso(sala(FaseSala.TERMINADA, "Ana" to 30.0))
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.SalaVerificada("ABC12", terminada, 1)))
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.SalaVerificada("ABC12", Resultado.Falha(FalhaHttp.SemLigacao), 1)))
        assertEquals(Religacao(2), banco.estado.salaAtual!!.religacao)
        // Uma verificação sem número de tentativa (a da entrada na sala) também não conta aqui.
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.SalaVerificada("ABC12", terminada)))
        // Com a ligação boa, uma resposta atrasada não mexe em nada.
        val ligado = naPergunta()
        assertEquals(emptyList<Efeito>(), ligado.dar(Evento.SalaVerificada("ABC12", terminada, 1)))
        assertTrue(ligado.estado is EstadoJogo.EmRonda)
    }

    @Test
    fun `no lobby tambem se ve a sala antes de religar`() {
        val banco = noLobby().also { it.daLigacao(EventoLigacao.Falhou(null)) }
        assertEquals(listOf(Efeito.VerificarSala("ABC12", 1), Efeito.AgendarPrazoDeEntrada(PRAZO_DE_ENTRADA_MS)), banco.dar(Evento.HoraDeReligar(1)))
        assertEquals(
            listOf(Efeito.AbrirLigacao("ABC12"), Efeito.AgendarPrazoDeEntrada(PRAZO_DE_ENTRADA_MS)),
            banco.dar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.LOBBY)), 1)),
        )
    }

    @Test
    fun `no lobby, se o jogo comecou enquanto a ligacao esteve caida espera-se pela ronda seguinte`() {
        val banco = noLobby().also { it.daLigacao(EventoLigacao.Falhou(null)) }
        banco.dar(Evento.HoraDeReligar(1))
        banco.dar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.A_JOGAR)), 1))
        assertEquals(listOf(Efeito.Enviar(MensagensCliente.join("Ana"))), banco.daLigacao(EventoLigacao.Aberta))
        banco.receber(state("active", 1, "Rui" to 10, "Ana" to 0))
        val espera = banco.estadoComo<EstadoJogo.AEsperaDeRonda>()
        assertEquals(1, espera.rondaEmCurso)
        assertNull(espera.sala.religacao)
    }

    @Test
    fun `no lobby, se o jogo ja acabou enquanto a ligacao esteve caida mostra-se a classificacao sem voltar a entrar`() {
        val banco = noLobby().also { it.daLigacao(EventoLigacao.Falhou(null)) }
        banco.dar(Evento.HoraDeReligar(1))
        val efeitos = banco.dar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.TERMINADA, "Rui" to 20.0)), 1))
        assertEquals(listOf(Efeito.CancelarPrazoDeEntrada, Efeito.PararCircuito, Efeito.RecuperarClassificacao("ABC12")), efeitos)
        banco.dar(Evento.ClassificacaoRecuperada(sucesso(sala(FaseSala.TERMINADA, "Rui" to 20.0))))
        assertEquals(listOf(Pontuacao("Rui", 20.0)), banco.estadoComo<EstadoJogo.Podio>().classificacao)
        assertTrue(banco.enviadas.none { "join" in it })
    }

    // ------------------------------------------------------------------ o servidor recusa o resultado do circuito

    @Test
    fun `se os pontos do circuito chegarem depois de um erro o circuito conta como concluido`() {
        // O erro era a resposta a uma posição enviada mesmo no fim, e não ao resultado: o servidor
        // aceitou o resultado e dá os pontos. Os pontos é que mandam.
        val banco = circuitoPorConfirmar()
        banco.receber(erro("round expired"), 60_950)
        banco.receber("""{"t":"circuit_score","d":{"round_idx":0,"points":200}}""", 60_980)
        val fase = banco.ronda().fase as FaseDaRonda.CircuitoConcluido
        assertTrue(fase.confirmada)
        assertFalse(fase.recusada)
        banco.receber(fimDeCircuito(0, "Ana" to 200), 61_200)
        val desfecho = banco.estadoComo<EstadoJogo.FimDeRonda>().resultado.desfecho as Desfecho.Circuito
        assertTrue(desfecho.concluido)
        assertEquals(200.0, desfecho.pontos!!, 0.0)

        // E se os pontos só chegarem depois de a ronda fechar, o resultado também fica certo.
        val tarde = circuitoPorConfirmar()
        tarde.receber(erro("round expired"), 60_950)
        tarde.receber(fimDeCircuito(0, "Ana" to 200), 61_200)
        assertFalse((tarde.estadoComo<EstadoJogo.FimDeRonda>().resultado.desfecho as Desfecho.Circuito).concluido)
        tarde.receber("""{"t":"circuit_score","d":{"round_idx":0,"points":200}}""", 61_250)
        val depois = tarde.estadoComo<EstadoJogo.FimDeRonda>().resultado.desfecho as Desfecho.Circuito
        assertTrue(depois.concluido)
        assertEquals(200.0, depois.pontos!!, 0.0)
    }

    /** Um circuito concluído mesmo no fim do tempo, com o resultado enviado e ainda sem resposta. */
    private fun circuitoPorConfirmar(): Banco = noCircuito().also {
        it.dar(Evento.MetaConcluida(0, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 60_900, tsMs = 1L), 60_900)
    }

    @Test
    fun `se o servidor disser que a ronda ja fechou o circuito nao conta como concluido`() {
        val banco = circuitoPorConfirmar()
        assertTrue((banco.ronda().fase as FaseDaRonda.CircuitoConcluido).enviada)
        val efeitos = banco.receber(erro("round expired"), 61_050)
        assertEquals(listOf(Efeito.Avisar(AvisoBreve.ErroDoServidor("round expired"))), efeitos)
        assertTrue((banco.ronda().fase as FaseDaRonda.CircuitoConcluido).recusada)

        // No fim da ronda, o resultado não diz «concluído»: os pontos são os que o servidor der.
        banco.receber(fimDeCircuito(0, "Ana" to 20), 61_200)
        val desfecho = banco.estadoComo<EstadoJogo.FimDeRonda>().resultado.desfecho as Desfecho.Circuito
        assertFalse(desfecho.concluido)
        assertEquals(2, desfecho.nosAtivados)
    }

    @Test
    fun `um resultado recusado nao volta a seguir depois de uma quebra de ligacao`() {
        val banco = circuitoPorConfirmar()
        banco.receber(erro("round expired"), 60_950)
        val enviadasAntes = banco.enviadas.size
        banco.daLigacao(EventoLigacao.Falhou(null), 60_960)
        banco.dar(Evento.HoraDeReligar(1), 60_970)
        banco.dar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.A_JOGAR)), 1), 60_975)
        banco.daLigacao(EventoLigacao.Aberta, 60_980)
        banco.receber(state("active", 0, "Ana" to 0), 60_990)
        // Só seguiu o `join` da reentrada: nem `progress` final nem `circuit_result`.
        assertEquals(listOf(MensagensCliente.join("Ana")), banco.enviadas.drop(enviadasAntes))
    }

    @Test
    fun `se o servidor ja tinha o resultado do circuito fica dado como entregue, sem alarme`() {
        val banco = circuitoPorConfirmar()
        assertEquals(emptyList<Efeito>(), banco.receber(erro("already answered"), 60_950))
        val fase = banco.ronda().fase as FaseDaRonda.CircuitoConcluido
        assertTrue(fase.confirmada)
        assertFalse(fase.recusada)
        // E um erro que não tem a ver com o resultado é só um aviso: o circuito continua concluído.
        val outro = circuitoPorConfirmar()
        assertEquals(listOf(Efeito.Avisar(AvisoBreve.ErroDoServidor("qualquer coisa"))), outro.receber(erro("qualquer coisa"), 60_950))
        assertFalse((outro.ronda().fase as FaseDaRonda.CircuitoConcluido).recusada)
    }

    @Test
    fun `depois de se desistir de religar o circuito para e ja nao se conclui`() {
        val banco = noCircuito()
        assertTrue(Efeito.PararCircuito in banco.esgotarReligacoes())
        assertEquals(emptyList<Efeito>(), banco.dar(Evento.MetaConcluida(0, listOf("e1", "e2"), 0.5, 0.8, instanteMs = 30_000, tsMs = 1L), 30_000))
        assertEquals(FaseDaRonda.AJogar, banco.ronda().fase)
    }

    @Test
    fun `sair a meio do jogo ou do lobby fecha a ligacao e arruma tudo`() {
        for (banco in listOf(noLobby(), naPergunta(), noCircuito(), naPergunta().also { it.receber(fimDeRonda(0, "Ana" to 0)) })) {
            assertEquals(listOf(Efeito.PararCircuito, Efeito.CancelarPendentes, Efeito.FecharLigacao), banco.dar(Evento.Sair))
            assertEquals(EstadoJogo.Inicio(), banco.estado)
        }
        // A meio de uma religação é igual: o fecho em regra vai para a ligação nova, se já ia a meio de
        // abrir; se não há ligação nenhuma, não faz nada.
        val semLigacao = naPergunta().also { it.daLigacao(EventoLigacao.Falhou(null)) }
        assertEquals(listOf(Efeito.PararCircuito, Efeito.CancelarPendentes, Efeito.FecharLigacao), semLigacao.dar(Evento.Sair))
        val aReentrar = naPergunta().also {
            it.daLigacao(EventoLigacao.Falhou(null))
            it.dar(Evento.HoraDeReligar(1))
            it.dar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.A_JOGAR)), 1))
            it.daLigacao(EventoLigacao.Aberta)
        }
        assertEquals(listOf(Efeito.PararCircuito, Efeito.CancelarPendentes, Efeito.FecharLigacao), aReentrar.dar(Evento.Sair))
    }

    @Test
    fun `sair pede confirmacao so quando ha pontos a perder`() {
        assertFalse(EstadoJogo.Inicio().aMeioDoJogo)
        assertFalse(noLobby().estado.aMeioDoJogo)
        assertTrue(naPergunta().estado.aMeioDoJogo)
        assertTrue(naPergunta().also { it.receber(fimDeRonda(0, "Ana" to 0)) }.estado.aMeioDoJogo)
        assertTrue(EstadoJogo.AEsperaDeRonda(Sala(sessao), rondaEmCurso = 1).aMeioDoJogo)
        assertFalse(EstadoJogo.AEntrar("Ana", "ABC12", criador = false, passo = PassoDeEntrada.A_LIGAR).aMeioDoJogo)
        assertFalse(naPergunta().also { it.receber(fimDoJogo("Ana" to 0)) }.estado.aMeioDoJogo)
    }

    @Test
    fun `o que nao faz sentido no estado em que se esta e ignorado`() {
        val inicio = Banco()
        for (evento in listOf(Evento.PedirArranque, Evento.EscolherOpcao("a"), Evento.Sair, Evento.CancelarEntrada, Evento.PrazoEsgotado(0), Evento.HoraDeReligar(1), Evento.PrazoDeEntradaEsgotado, Evento.DaLigacao(EventoLigacao.Aberta), Evento.DaLigacao(EventoLigacao.Falhou(null)), Evento.ArranqueRespondido(sucesso(Unit)))) {
            assertEquals(evento.toString(), emptyList<Efeito>(), inicio.dar(evento))
            assertEquals(evento.toString(), EstadoJogo.Inicio(), inicio.estado)
        }
        // Com o jogador numa sala, um novo pedido de entrada não o tira de lá.
        val lobby = noLobby()
        val antes = lobby.estado
        lobby.dar(Evento.PedirEntrada("Ana", "XYZ99"))
        lobby.dar(Evento.PedirCriacao("Ana", "basics", null))
        assertEquals(antes, lobby.estado)
    }
}
