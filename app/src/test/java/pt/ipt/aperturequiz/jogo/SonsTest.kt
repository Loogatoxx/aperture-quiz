package pt.ipt.aperturequiz.jogo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ipt.aperturequiz.modelo.Alvo
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import pt.ipt.aperturequiz.modelo.DesafioEscolha
import pt.ipt.aperturequiz.modelo.Opcao
import pt.ipt.aperturequiz.modelo.Pontuacao

/** O som do jogo: que som pede cada momento, e quando é que a aplicação pode fazer barulho. */
class SonsTest {
    private val sala = Sala(Sessao("KB7R7", "Ana", criador = true), listOf("Ana", "Rui"))
    private val opcoes = listOf(Opcao("a", "Marte"), Opcao("b", "Júpiter"))
    private val pergunta = DesafioEscolha("q1", "Qual é o maior planeta?", null, opcoes)
    private val circuito = DesafioCircuito("c1", "Circuito", null, listOf(Alvo("e1", 0.2, 0.2, 0.06, 1000), Alvo("e2", 0.8, 0.2, 0.06, 1000)), Alvo("goal", 0.5, 0.8, 0.1, 1000))

    private fun ronda(desafio: pt.ipt.aperturequiz.modelo.Desafio = pergunta, indice: Int = 0, fase: FaseDaRonda = FaseDaRonda.AJogar, nos: Int = 0) =
        EstadoJogo.EmRonda(sala, RondaEmCurso(indice = indice, total = 3, desafio = desafio, inicioMs = 0, prazoMs = 20_000, fase = fase, nosAtivados = nos))

    private fun fim(desfecho: Desfecho, indice: Int = 0) =
        EstadoJogo.FimDeRonda(sala, ResultadoDaRonda(indice, 3, pergunta, desfecho, listOf(Pontuacao("Ana", 10.0))))

    private fun podio(origem: OrigemDoPodio) = EstadoJogo.Podio(listOf(Pontuacao("Ana", 10.0)), origem, "Ana", sala)

    private val concluido = FaseDaRonda.CircuitoConcluido(Conclusao(listOf("e1", "e2"), 0.5, 0.8, 12_000, 0))
    private val lobby = EstadoJogo.NoLobby(sala)

    private fun efeitos(antes: EstadoJogo, depois: EstadoJogo) = sonsDaPassagem(antes, depois).map { it.efeito }

    // ---- Que som pede cada momento ----

    @Test
    fun `tocar numa opcao e a confirmacao do servidor fazem cada um o seu som`() {
        val enviada = ronda(fase = FaseDaRonda.RespostaEnviada("b"))
        val aceite = ronda(fase = FaseDaRonda.RespostaEnviada("b", Envio.ACEITE))
        assertEquals(listOf(EfeitoSonoro.TOQUE), efeitos(ronda(), enviada))
        assertEquals(listOf(EfeitoSonoro.ENVIADO), efeitos(enviada, aceite))
        // Uma resposta recusada não tem som de confirmação.
        assertEquals(emptyList<EfeitoSonoro>(), efeitos(enviada, ronda(fase = FaseDaRonda.RespostaEnviada("b", Envio.RECUSADA))))
    }

    @Test
    fun `um toque confirmado no mesmo instante soa uma vez so e nada se repete`() {
        // Tocar e ser confirmada de uma assentada: ouve-se a confirmação, e não dois sons um em cima do outro.
        val aceite = ronda(fase = FaseDaRonda.RespostaEnviada("b", Envio.ACEITE))
        assertEquals(listOf(EfeitoSonoro.ENVIADO), efeitos(ronda(), aceite))
        // Receber outra vez o mesmo estado (depois de uma religação, por exemplo) não repete nada.
        assertEquals(emptyList<EfeitoSonoro>(), efeitos(aceite, aceite))
        assertEquals(emptyList<EfeitoSonoro>(), efeitos(aceite, aceite.copy(sala = sala.copy(jogadores = listOf("Ana")))))
    }

    @Test
    fun `cada no ativado soa um degrau acima e a meta tem o seu som`() {
        assertEquals(listOf(Toque(EfeitoSonoro.NO, degrau = 0)), sonsDaPassagem(ronda(circuito), ronda(circuito, nos = 1)))
        assertEquals(listOf(Toque(EfeitoSonoro.NO, degrau = 1)), sonsDaPassagem(ronda(circuito, nos = 1), ronda(circuito, nos = 2)))
        assertEquals(listOf(Toque(EfeitoSonoro.META)), sonsDaPassagem(ronda(circuito, nos = 2), ronda(circuito, fase = concluido, nos = 2)))
        // Se o último nó e a meta chegarem juntos, ouve-se só a meta.
        assertEquals(listOf(Toque(EfeitoSonoro.META)), sonsDaPassagem(ronda(circuito, nos = 1), ronda(circuito, fase = concluido, nos = 2)))
        // A confirmação dos pontos pelo servidor não repete o som da meta.
        assertEquals(emptyList<Toque>(), sonsDaPassagem(ronda(circuito, fase = concluido, nos = 2), ronda(circuito, fase = concluido.copy(confirmada = true), nos = 2)))
    }

    @Test
    fun `comecar uma ronda nao faz som e o que se passou noutra ronda nao conta`() {
        assertEquals(emptyList<EfeitoSonoro>(), efeitos(lobby, ronda()))
        assertEquals(emptyList<EfeitoSonoro>(), efeitos(fim(Desfecho.SemParticipacao), ronda(indice = 1)))
        // A ronda seguinte começa já com uma resposta dada (não acontece, mas não pode soar como um toque).
        assertEquals(emptyList<EfeitoSonoro>(), efeitos(ronda(indice = 0), ronda(indice = 1, fase = FaseDaRonda.RespostaEnviada("a"))))
        assertEquals(emptyList<EfeitoSonoro>(), efeitos(ronda(circuito, indice = 0, nos = 0), ronda(circuito, indice = 1, nos = 2)))
    }

    @Test
    fun `o fim da ronda soa conforme correu`() {
        val antes = ronda(fase = FaseDaRonda.RespostaEnviada("b", Envio.ACEITE))
        assertEquals(listOf(EfeitoSonoro.CERTO), efeitos(antes, fim(Desfecho.Escolha(opcoes[1], listOf("Júpiter"), acertou = true))))
        assertEquals(listOf(EfeitoSonoro.ERRADO), efeitos(antes, fim(Desfecho.Escolha(opcoes[0], listOf("Júpiter"), acertou = false))))
        // Um circuito concluído já soou quando a meta ficou feita: o fim da ronda não lhe põe outro som em cima.
        assertEquals(emptyList<EfeitoSonoro>(), efeitos(antes, fim(Desfecho.Circuito(concluido = true, pontos = 200.0, nosAtivados = 2, totalDeNos = 2))))
        assertEquals(listOf(EfeitoSonoro.ERRADO), efeitos(antes, fim(Desfecho.Circuito(concluido = false, pontos = null, nosAtivados = 1, totalDeNos = 2))))
        // Quem não respondeu, ou não participou, não ouve nada.
        assertEquals(emptyList<EfeitoSonoro>(), efeitos(antes, fim(Desfecho.Escolha(null, listOf("Júpiter"), acertou = null))))
        assertEquals(emptyList<EfeitoSonoro>(), efeitos(antes, fim(Desfecho.SemParticipacao)))
        // E o mesmo resultado recebido outra vez não volta a soar.
        val certo = fim(Desfecho.Escolha(opcoes[1], listOf("Júpiter"), acertou = true))
        assertEquals(emptyList<EfeitoSonoro>(), efeitos(certo, certo.copy(sala = sala.copy(jogadores = listOf("Ana")))))
    }

    @Test
    fun `o podio soa quando o jogo acaba e nao quando ja tinha acabado`() {
        assertEquals(listOf(EfeitoSonoro.PODIO), efeitos(fim(Desfecho.SemParticipacao), podio(OrigemDoPodio.FIM_DO_JOGO)))
        assertEquals(listOf(EfeitoSonoro.PODIO), efeitos(ronda(), podio(OrigemDoPodio.RECUPERADA)))
        assertEquals(emptyList<EfeitoSonoro>(), efeitos(EstadoJogo.AEntrar("Ana", "KB7R7", criador = false, passo = PassoDeEntrada.A_ESPERA_DA_SALA), podio(OrigemDoPodio.SALA_JA_TERMINADA)))
        assertEquals(emptyList<EfeitoSonoro>(), efeitos(podio(OrigemDoPodio.FIM_DO_JOGO), podio(OrigemDoPodio.FIM_DO_JOGO)))
    }

    @Test
    fun `a musica toca nas esperas e cala-se nas rondas e no inicio`() {
        assertTrue(lobby.temMusica())
        assertTrue(EstadoJogo.AEsperaDeRonda(sala, 1).temMusica())
        assertTrue(fim(Desfecho.SemParticipacao).temMusica())
        assertTrue(podio(OrigemDoPodio.FIM_DO_JOGO).temMusica())
        assertTrue(podio(OrigemDoPodio.RECUPERADA).temMusica())
        // Ver a classificação de uma sala onde nunca se jogou não é estar em jogo.
        assertFalse(podio(OrigemDoPodio.SALA_JA_TERMINADA).temMusica())
        assertFalse(EstadoJogo.Inicio().temMusica())
        assertFalse(EstadoJogo.AEntrar("Ana", "KB7R7", criador = false, passo = PassoDeEntrada.A_ESPERA_DA_SALA).temMusica())
        assertFalse(ronda().temMusica())
    }

    @Test
    fun `o som dos nos sobe pelas cinco notas e fica-se pela oitava`() {
        assertEquals(1f, velocidadeDoNo(0), 0f)
        // Ré, mi, sol e lá: 2, 4, 7 e 9 meios-tons acima.
        assertEquals(1.1225f, velocidadeDoNo(1), 0.001f)
        assertEquals(1.2599f, velocidadeDoNo(2), 0.001f)
        assertEquals(1.4983f, velocidadeDoNo(3), 0.001f)
        assertEquals(1.6818f, velocidadeDoNo(4), 0.001f)
        // A partir do sexto nó, uma oitava acima, e nunca mais do que isso (é o limite de quem toca).
        assertEquals(2f, velocidadeDoNo(5), 0f)
        assertEquals(2f, velocidadeDoNo(6), 0f)
        assertEquals(2f, velocidadeDoNo(40), 0f)
        assertEquals(1f, velocidadeDoNo(-3), 0f)
    }

    // ---- Quando é que pode haver som ----

    /** Uma saída de som que só toma nota do que lhe pedem. Pode recusar-se a começar ou a retomar a música. */
    private class Gravador(var aceitaMusica: Boolean = true) : SaidaDeSom {
        val tocados = mutableListOf<Toque>()
        val ordens = mutableListOf<String>()
        var aTocar = false

        override fun tocar(toque: Toque) {
            tocados += toque
        }

        override fun musica(ligada: Boolean): Boolean {
            ordens += if (ligada) "ligar" else "desligar"
            aTocar = ligada && aceitaMusica
            return aTocar
        }

        override fun suspenderMusica() {
            ordens += "suspender"
            aTocar = false
        }

        override fun retomarMusica(): Boolean {
            ordens += "retomar"
            aTocar = aceitaMusica
            return aTocar
        }
    }

    private val enviada = ronda(fase = FaseDaRonda.RespostaEnviada("b"))
    private val certa = fim(Desfecho.Escolha(opcoes[1], listOf("Júpiter"), acertou = true))

    /** Um diretor com o som ligado (como depois de lida a escolha do jogador), salvo indicação em contrário. */
    private fun diretor(gravador: Gravador, ligado: Boolean = true, emSilencio: () -> Boolean = { false }) =
        DiretorDeSom(gravador, emSilencio).also { it.ligar(ligado, confirmar = false) }

    @Test
    fun `com tudo a favor tocam os efeitos e a musica segue o estado`() {
        val gravador = Gravador()
        val diretor = diretor(gravador)
        diretor.passou(EstadoJogo.Inicio(), lobby)
        assertTrue(gravador.aTocar)
        diretor.passou(lobby, ronda())
        assertFalse("a música cala-se durante a ronda", gravador.aTocar)
        diretor.passou(ronda(), enviada)
        assertEquals(listOf(Toque(EfeitoSonoro.TOQUE)), gravador.tocados)
        diretor.passou(enviada, certa)
        assertEquals(listOf(Toque(EfeitoSonoro.TOQUE), Toque(EfeitoSonoro.CERTO)), gravador.tocados)
        assertTrue("a música volta entre rondas", gravador.aTocar)
        // Só se pediu à música o que mudou.
        assertEquals(listOf("ligar", "desligar", "ligar"), gravador.ordens)
    }

    @Test
    fun `antes de se saber a escolha do jogador nao ha som nenhum`() {
        val gravador = Gravador()
        val diretor = DiretorDeSom(gravador) { false }
        diretor.passou(EstadoJogo.Inicio(), lobby)
        diretor.passou(ronda(), enviada)
        assertEquals(emptyList<Toque>(), gravador.tocados)
        assertEquals(emptyList<String>(), gravador.ordens)
        // Lida a escolha (som ligado), a música começa, sem som de confirmação: ninguém carregou em nada.
        diretor.passou(enviada, lobby)
        diretor.ligar(true, confirmar = false)
        assertEquals(emptyList<Toque>(), gravador.tocados)
        assertTrue(gravador.aTocar)
    }

    @Test
    fun `com o som desligado pelo jogador nao se ouve nada`() {
        val gravador = Gravador()
        val diretor = diretor(gravador, ligado = false)
        diretor.passou(EstadoJogo.Inicio(), lobby)
        diretor.passou(ronda(), enviada)
        assertEquals(emptyList<Toque>(), gravador.tocados)
        assertEquals(emptyList<String>(), gravador.ordens)
        // Ao ligar no interruptor, ouve-se um som a confirmar; a música só começa num estado que a tenha.
        diretor.ligar(true, confirmar = true)
        assertEquals(listOf(Toque(EfeitoSonoro.ENVIADO)), gravador.tocados)
        assertFalse(gravador.aTocar)
        diretor.passou(enviada, lobby)
        assertTrue(gravador.aTocar)
        // E ao desligar, a música para logo, sem som nenhum.
        diretor.ligar(false, confirmar = true)
        assertFalse(gravador.aTocar)
        assertEquals(1, gravador.tocados.size)
    }

    @Test
    fun `com o telemovel em silencio nao se ouve nada e a musica para quando ele entra em silencio`() {
        val gravador = Gravador()
        var emSilencio = true
        val diretor = diretor(gravador, emSilencio = { emSilencio })
        diretor.passou(EstadoJogo.Inicio(), lobby)
        diretor.passou(ronda(), enviada)
        diretor.ligar(true, confirmar = true)
        assertEquals(emptyList<Toque>(), gravador.tocados)
        assertEquals(emptyList<String>(), gravador.ordens)

        // Sai do silêncio no lobby: a música começa. Volta a entrar: para.
        diretor.passou(enviada, lobby)
        emSilencio = false
        diretor.modoDoTelemovelMudou()
        assertTrue(gravador.aTocar)
        emSilencio = true
        diretor.modoDoTelemovelMudou()
        assertFalse(gravador.aTocar)
    }

    @Test
    fun `com a aplicacao fora de vista a musica para e os efeitos nao tocam`() {
        val gravador = Gravador()
        val diretor = diretor(gravador)
        diretor.passou(EstadoJogo.Inicio(), lobby)
        diretor.aVista(false)
        assertFalse(gravador.aTocar)
        // O jogo continua em segundo plano (a ligação mantém-se): não pode fazer barulho de lá.
        diretor.passou(lobby, ronda())
        diretor.passou(ronda(), fim(Desfecho.Escolha(opcoes[0], listOf("Júpiter"), acertou = false)))
        assertEquals(emptyList<Toque>(), gravador.tocados)
        assertFalse(gravador.aTocar)
        // De volta à vista entre rondas, a música recomeça.
        diretor.aVista(true)
        assertTrue(gravador.aTocar)
    }

    @Test
    fun `se outra aplicacao precisar do som por momentos a musica suspende-se e continua depois`() {
        val gravador = Gravador()
        val diretor = diretor(gravador)
        diretor.passou(EstadoJogo.Inicio(), lobby)
        diretor.somTomadoPorMomentos()
        assertFalse(gravador.aTocar)
        // Suspensa não é parada: mudanças no lobby não a fazem recomeçar por cima de quem tem o som.
        diretor.passou(lobby, lobby.copy(sala = sala.copy(jogadores = listOf("Ana", "Rui", "Zé"))))
        assertFalse(gravador.aTocar)
        diretor.somDevolvido()
        assertTrue(gravador.aTocar)
        assertEquals(listOf("ligar", "suspender", "retomar"), gravador.ordens)
        // Um «devolvido» sem nada suspenso não faz nada.
        diretor.somDevolvido()
        assertEquals(3, gravador.ordens.size)
    }

    @Test
    fun `se a ronda comecar com a musica suspensa ela fica parada e nao volta a meio da ronda`() {
        val gravador = Gravador()
        val diretor = diretor(gravador)
        diretor.passou(EstadoJogo.Inicio(), lobby)
        diretor.somTomadoPorMomentos()
        diretor.passou(lobby, ronda())
        assertEquals(listOf("ligar", "suspender", "desligar"), gravador.ordens)
        diretor.somDevolvido()
        assertFalse(gravador.aTocar)
        assertEquals(3, gravador.ordens.size)
    }

    @Test
    fun `se outra aplicacao ficar com o som de vez a musica so volta na espera seguinte`() {
        val gravador = Gravador()
        val diretor = diretor(gravador)
        diretor.passou(EstadoJogo.Inicio(), lobby)
        diretor.somPerdido()
        assertFalse(gravador.aTocar)
        // Na mesma espera, nada a faz recomeçar: nem um jogador novo, nem sair e voltar à aplicação.
        diretor.passou(lobby, lobby.copy(sala = sala.copy(jogadores = listOf("Ana", "Rui", "Zé"))))
        diretor.aVista(false)
        diretor.aVista(true)
        assertFalse(gravador.aTocar)
        assertEquals(listOf("ligar", "desligar"), gravador.ordens)
        // Passada uma ronda, a espera seguinte pode ter música outra vez.
        diretor.passou(lobby, ronda())
        diretor.passou(ronda(), certa)
        assertTrue(gravador.aTocar)
    }

    @Test
    fun `se o leitor da musica avariar tenta-se de novo na ocasiao seguinte`() {
        val gravador = Gravador()
        val diretor = diretor(gravador)
        diretor.passou(EstadoJogo.Inicio(), lobby)
        diretor.musicaFalhou()
        assertEquals(listOf("ligar", "desligar"), gravador.ordens)
        diretor.passou(lobby, lobby.copy(sala = sala.copy(jogadores = listOf("Ana", "Rui", "Zé"))))
        assertTrue(gravador.aTocar)
    }

    @Test
    fun `se a musica nao puder comecar tenta-se de novo na mudanca seguinte e nunca se insiste sem razao`() {
        // Outra aplicação está a tocar música: a nossa recusa-se a começar.
        val gravador = Gravador(aceitaMusica = false)
        val diretor = diretor(gravador)
        diretor.passou(EstadoJogo.Inicio(), lobby)
        assertEquals(listOf("ligar"), gravador.ordens)
        assertFalse(gravador.aTocar)
        // A outra aplicação calou-se: na mudança seguinte, a música começa.
        gravador.aceitaMusica = true
        diretor.passou(lobby, lobby.copy(sala = sala.copy(jogadores = listOf("Ana", "Rui", "Zé"))))
        assertTrue(gravador.aTocar)
        // E, já a tocar, mais mudanças no mesmo estado não lhe pedem nada.
        diretor.passou(lobby, lobby)
        assertEquals(listOf("ligar", "ligar"), gravador.ordens)
    }

    @Test
    fun `se a musica suspensa nao conseguir retomar fica parada`() {
        val gravador = Gravador()
        val diretor = diretor(gravador)
        diretor.passou(EstadoJogo.Inicio(), lobby)
        diretor.somTomadoPorMomentos()
        gravador.aceitaMusica = false
        diretor.somDevolvido()
        assertFalse(gravador.aTocar)
        assertEquals(listOf("ligar", "suspender", "retomar", "desligar"), gravador.ordens)
    }
}
