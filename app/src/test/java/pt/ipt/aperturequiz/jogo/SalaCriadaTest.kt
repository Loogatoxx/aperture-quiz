package pt.ipt.aperturequiz.jogo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ipt.aperturequiz.modelo.FaseSala
import pt.ipt.aperturequiz.modelo.InfoSala
import pt.ipt.aperturequiz.modelo.Pontuacao
import pt.ipt.aperturequiz.rede.EventoLigacao
import pt.ipt.aperturequiz.rede.FalhaHttp
import pt.ipt.aperturequiz.rede.Resultado

/**
 * A lembrança da sala criada nesta aplicação: quem a criou e volta a entrar nela continua a ser
 * quem a pode começar. Os testes seguem o jogo verdadeiro, mudança de estado a mudança de estado,
 * como o `JogoViewModel` faz com as passagens que o motor publica.
 */
class SalaCriadaTest {

    private val agora = 1_000_000L

    /** Aplica o evento e devolve a mudança de estado que ele provocou. */
    private fun Banco.passar(evento: Evento): Passagem {
        val antes = estado
        dar(evento)
        return Passagem(antes, estado)
    }

    private fun Banco.passarComMensagem(texto: String): Passagem {
        val antes = estado
        receber(texto)
        return Passagem(antes, estado)
    }

    /** Segue uma série de eventos como o ViewModel: a lembrança vai sendo atualizada a cada passagem. */
    private fun Banco.seguir(lembranca: SalaCriada?, vararg eventos: Evento, quandoMs: Long = agora): SalaCriada? =
        eventos.fold(lembranca) { atual, evento -> atual.depoisDe(passar(evento), quandoMs) }

    private fun state(fase: String, codigo: String = "ABC12") =
        """{"t":"state","d":{"code":"$codigo","level_id":"basics","mode":"test","status":"$fase","player_count":1,"max_players":40,"current_round":0,"host":"","players":[{"name":"Ana","score":0,"correct":0}]}}"""

    private val fimDoJogo = """{"t":"game_over","d":{"scores":[{"name":"Ana","score":10,"correct":1}]}}"""

    private fun sala(fase: FaseSala, codigo: String = "ABC12") = InfoSala(codigo, fase, listOf(Pontuacao("Rui", 10.0)), rondaAtual = null, lotacao = 40)

    private fun <T> sucesso(valor: T): Resultado<T> = Resultado.Sucesso(valor)

    /** Uma sala acabada de criar, com o jogador já no lobby dela. Devolve o banco e a lembrança. */
    private fun salaCriadaNoLobby(codigo: String = "ABC12", quandoMs: Long = agora): Pair<Banco, SalaCriada?> {
        val banco = Banco()
        var lembranca = banco.seguir(null, Evento.PedirCriacao("Ana", "basics", null), Evento.SalaCriada(sucesso(codigo)), Evento.DaLigacao(EventoLigacao.Aberta), quandoMs = quandoMs)
        lembranca = lembranca.depoisDe(banco.passarComMensagem(state("lobby", codigo)), quandoMs)
        assertTrue(banco.estado is EstadoJogo.NoLobby)
        return banco to lembranca
    }

    @Test
    fun `a sala fica lembrada logo que o servidor a cria, antes de se entrar nela`() {
        val banco = Banco()
        assertNull(null.depoisDe(banco.passar(Evento.PedirCriacao("Ana", "basics", null)), agora))
        val criacao = banco.passar(Evento.SalaCriada(sucesso(" abc12 ")))
        assertEquals("ABC12", criacao.salaAcabadaDeCriar)
        assertEquals(SalaCriada("ABC12", agora), null.depoisDe(criacao, agora))
        // Os passos seguintes já não são «acabada de criar», e a lembrança fica como estava.
        val abertura = banco.passar(Evento.DaLigacao(EventoLigacao.Aberta))
        assertNull(abertura.salaAcabadaDeCriar)
        assertEquals(SalaCriada("ABC12", agora), SalaCriada("ABC12", agora).depoisDe(abertura, agora + 5_000))
    }

    @Test
    fun `se a criacao falhar nao ha sala nenhuma para lembrar`() {
        val banco = Banco()
        banco.passar(Evento.PedirCriacao("Ana", "basics", "errado"))
        val recusa = banco.passar(Evento.SalaCriada(Resultado.Falha(FalhaHttp.Recusado(403, null))))
        assertNull(recusa.salaAcabadaDeCriar)
        assertNull(null.depoisDe(recusa, agora))
        // E a sala que já estava lembrada não se perde por causa disso.
        assertEquals(SalaCriada("XYZ99", 5), SalaCriada("XYZ99", 5).depoisDe(recusa, agora))
    }

    @Test
    fun `a entrada que falha logo a seguir a criacao deixa a sala lembrada e o caminho de volta`() {
        val banco = Banco()
        val lembranca = banco.seguir(null, Evento.PedirCriacao("Ana", "basics", null), Evento.SalaCriada(sucesso("ABC12")))
        val falha = banco.passar(Evento.DaLigacao(EventoLigacao.Falhou(null)))
        assertTrue(banco.estado is EstadoJogo.Inicio)
        assertEquals("ABC12", falha.salaCriadaDeixada)
        assertEquals(SalaCriada("ABC12", agora), lembranca.depoisDe(falha, agora))
    }

    @Test
    fun `sair do lobby da sala criada nao a esquece, e reentrar nela nao a cria outra vez`() {
        val (banco, lembranca) = salaCriadaNoLobby()
        val saida = banco.passar(Evento.Sair)
        assertEquals("ABC12", saida.salaCriadaDeixada)
        val depoisDeSair = lembranca.depoisDe(saida, agora + 60_000)
        assertEquals(SalaCriada("ABC12", agora), depoisDeSair)

        // Reentra como quem a criou: a hora da criação não muda, e não conta como sala nova.
        assertTrue(depoisDeSair.eEsta("abc12", agora + 60_000))
        val pedido = banco.passar(Evento.PedirEntrada("Ana", "abc12", criador = true))
        val verificada = banco.passar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.LOBBY))))
        assertNull(pedido.salaAcabadaDeCriar)
        assertNull(verificada.salaAcabadaDeCriar)
        assertEquals(SalaCriada("ABC12", agora), depoisDeSair.depoisDe(pedido, agora + 60_000).depoisDe(verificada, agora + 60_000))
    }

    @Test
    fun `quem so entrou com um codigo nao deixa nada lembrado`() {
        val banco = Banco()
        val passagens = listOf(
            banco.passar(Evento.PedirEntrada("Ana", "ABC12")),
            banco.passar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.LOBBY)))),
            banco.passar(Evento.DaLigacao(EventoLigacao.Aberta)),
            banco.passarComMensagem(state("lobby")),
            banco.passar(Evento.Sair),
        )
        assertTrue(passagens.all { it.salaAcabadaDeCriar == null && it.salaCriadaDeixada == null })
        assertNull(passagens.fold(null as SalaCriada?) { atual, passagem -> atual.depoisDe(passagem, agora) })
    }

    @Test
    fun `a sala esquece-se quando o jogo dela acaba`() {
        val (banco, lembranca) = salaCriadaNoLobby()
        val fim = banco.passarComMensagem(fimDoJogo)
        assertTrue(banco.estado is EstadoJogo.Podio)
        assertNull(lembranca.depoisDe(fim, agora))
        // Do pódio para o início já não há sala para onde voltar.
        assertNull(banco.passar(Evento.Sair).salaCriadaDeixada)
    }

    @Test
    fun `a sala esquece-se quando o servidor a da por terminada ou desaparecida`() {
        val lembrada = SalaCriada("ABC12", agora)

        // Tenta reentrar e o servidor diz que o jogo já acabou.
        val terminada = Banco()
        terminada.passar(Evento.PedirEntrada("Ana", "ABC12", criador = true))
        assertNull(lembrada.depoisDe(terminada.passar(Evento.SalaVerificada("ABC12", sucesso(sala(FaseSala.TERMINADA)))), agora))

        // Tenta reentrar e a sala já não existe.
        val inexistente = Banco()
        inexistente.passar(Evento.PedirEntrada("Ana", "ABC12", criador = true))
        val recusa = inexistente.passar(Evento.SalaVerificada("ABC12", Resultado.Falha(FalhaHttp.Recusado(404, null))))
        assertEquals(EstadoJogo.Inicio(Aviso.SalaInexistente), inexistente.estado)
        assertNull(lembrada.depoisDe(recusa, agora))
        // (O ecrã só oferece o caminho de volta a uma sala que continue lembrada; esta deixou de estar.)
        assertEquals("ABC12", recusa.salaCriadaDeixada)

        // Está no lobby e o servidor fecha a sala por ter expirado.
        val (noLobby, lembranca) = salaCriadaNoLobby()
        val expirou = noLobby.passar(Evento.DaLigacao(EventoLigacao.Fechada(4004, "session expired")))
        assertEquals(EstadoJogo.Inicio(Aviso.SessaoExpirada), noLobby.estado)
        assertNull(lembranca.depoisDe(expirou, agora))
    }

    @Test
    fun `o que acontece a outra sala nao apaga a lembranca desta`() {
        val lembrada = SalaCriada("ABC12", agora)
        val outra = Banco()
        outra.passar(Evento.PedirEntrada("Ana", "ZZZ99"))
        assertEquals(lembrada, lembrada.depoisDe(outra.passar(Evento.SalaVerificada("ZZZ99", Resultado.Falha(FalhaHttp.Recusado(404, null)))), agora))

        val terminada = Banco()
        terminada.passar(Evento.PedirEntrada("Ana", "ZZZ99"))
        assertEquals(lembrada, lembrada.depoisDe(terminada.passar(Evento.SalaVerificada("ZZZ99", sucesso(sala(FaseSala.TERMINADA, "ZZZ99")))), agora))
    }

    @Test
    fun `criar outra sala troca a lembranca pela nova`() {
        val (_, primeira) = salaCriadaNoLobby("ABC12")
        val banco = Banco()
        val segunda = banco.seguir(primeira, Evento.PedirCriacao("Ana", "basics", null), Evento.SalaCriada(sucesso("NOVA1")), quandoMs = agora + 10_000)
        assertEquals(SalaCriada("NOVA1", agora + 10_000), segunda)
        assertFalse(segunda.eEsta("ABC12", agora + 10_000))
    }

    @Test
    fun `o codigo escrito compara-se como o jogo o guarda e a lembranca tem validade`() {
        val lembrada = SalaCriada("ABC12", agora)
        assertTrue(lembrada.eEsta("ABC12", agora))
        assertTrue(lembrada.eEsta(" abc12 ", agora + 1))
        assertFalse(lembrada.eEsta("ABC13", agora))
        assertFalse(null.eEsta("ABC12", agora))
        assertFalse(SalaCriada("", agora).eEsta("", agora))

        // Vale durante a validade de uma sala no servidor, e nem um milissegundo mais.
        assertTrue(lembrada.eEsta("ABC12", agora + VALIDADE_DA_SALA_CRIADA_MS - 1))
        assertFalse(lembrada.eEsta("ABC12", agora + VALIDADE_DA_SALA_CRIADA_MS))
        // Se o relógio do telemóvel andou para trás, não se arrisca.
        assertFalse(lembrada.eEsta("ABC12", agora - 1))
    }
}
