package pt.ipt.aperturequiz.ui

import android.content.res.Configuration
import android.os.SystemClock
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import kotlinx.coroutines.flow.MutableStateFlow
import pt.ipt.aperturequiz.jogo.Aviso
import pt.ipt.aperturequiz.jogo.Conclusao
import pt.ipt.aperturequiz.jogo.Desfecho
import pt.ipt.aperturequiz.jogo.Envio
import pt.ipt.aperturequiz.jogo.EstadoJogo
import pt.ipt.aperturequiz.jogo.FaseDaRonda
import pt.ipt.aperturequiz.jogo.OrigemDoPodio
import pt.ipt.aperturequiz.jogo.PassoDeEntrada
import pt.ipt.aperturequiz.jogo.Religacao
import pt.ipt.aperturequiz.jogo.Respostas
import pt.ipt.aperturequiz.jogo.ResultadoDaRonda
import pt.ipt.aperturequiz.jogo.RondaEmCurso
import pt.ipt.aperturequiz.jogo.Sala
import pt.ipt.aperturequiz.jogo.Sessao
import pt.ipt.aperturequiz.jogo.circuito.Esfera
import pt.ipt.aperturequiz.jogo.circuito.Percurso
import pt.ipt.aperturequiz.jogo.circuito.QuadroDoCircuito
import pt.ipt.aperturequiz.modelo.Alvo
import pt.ipt.aperturequiz.modelo.Desafio
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import pt.ipt.aperturequiz.modelo.DesafioEscolha
import pt.ipt.aperturequiz.modelo.DesafioNaoSuportado
import pt.ipt.aperturequiz.modelo.Nivel
import pt.ipt.aperturequiz.modelo.Opcao
import pt.ipt.aperturequiz.modelo.Pontuacao
import pt.ipt.aperturequiz.ui.componentes.FundoDaAplicacao
import pt.ipt.aperturequiz.ui.componentes.carregarPecasDoCircuito
import pt.ipt.aperturequiz.ui.ecras.EcraAEntrar
import pt.ipt.aperturequiz.ui.ecras.EcraEspera
import pt.ipt.aperturequiz.ui.ecras.EcraFimDeRonda
import pt.ipt.aperturequiz.ui.ecras.EcraInicial
import pt.ipt.aperturequiz.ui.ecras.EcraLobby
import pt.ipt.aperturequiz.ui.ecras.EcraPodio
import pt.ipt.aperturequiz.ui.ecras.EcraRonda
import pt.ipt.aperturequiz.ui.tema.TemaApertureQuiz

/*
 * Pré-visualizações de todos os ecrãs, nos temas claro e escuro. No Android Studio, abrir este
 * ficheiro e escolher «Split» ou «Design»: cada função aparece desenhada duas vezes, sem ser preciso
 * telemóvel nem servidor. Os dados são inventados aqui; os ecrãs são os verdadeiros.
 *
 * Este ficheiro está em `src/debug`: só existe nas versões de desenvolvimento.
 */

private val sessao = Sessao("KB7R7", "Ana", criador = true)
private val sala = Sala(sessao, listOf("Ana", "Rui", "Beatriz", "Um nome mesmo muito comprido"))

private val pergunta = DesafioEscolha(
    id = "q1",
    enunciado = "Qual é o maior planeta do Sistema Solar?",
    descricao = null,
    opcoes = listOf(Opcao("a", "Marte"), Opcao("b", "Júpiter"), Opcao("c", "Vénus"), Opcao("d", "Saturno")),
)

/** O segundo circuito do nível «Sensores» do servidor real (o primeiro está mais abaixo). */
private val circuito = DesafioCircuito(
    id = "c1",
    enunciado = "Circuito de energia",
    descricao = "Mundo 2",
    nos = listOf(Alvo("e1", 0.25, 0.1, 0.04, 1000), Alvo("e2", 0.5, 0.1, 0.06, 1000), Alvo("e3", 0.28, 0.92, 0.06, 1000)),
    meta = Alvo("goal", 0.75, 0.8, 0.1, 1000),
)

/** O primeiro circuito do mesmo nível: a meta é grande e fica junto à parede da direita. */
private val primeiroCircuito = DesafioCircuito(
    id = "c0",
    enunciado = "Circuito de energia",
    descricao = "Mundo 1",
    nos = listOf(Alvo("e1", 0.15, 0.2, 0.06, 1000), Alvo("e2", 0.5, 0.55, 0.06, 1000), Alvo("e3", 0.28, 0.82, 0.06, 1000)),
    meta = Alvo("goal", 0.85, 0.8, 0.12, 1000),
)

private val classificacao = listOf(Pontuacao("Beatriz", 210.0), Pontuacao("Ana", 200.0), Pontuacao("Rui", 200.0), Pontuacao("Um nome mesmo muito comprido", 17.5), Pontuacao("Zé", 0.0))

private fun ronda(desafio: Desafio, fase: FaseDaRonda = FaseDaRonda.AJogar, nosAtivados: Int = 0, pontos: Double? = null): RondaEmCurso {
    val agora = SystemClock.elapsedRealtime()
    return RondaEmCurso(indice = 1, total = 3, desafio = desafio, inicioMs = agora - 6_000, prazoMs = agora + 14_000, fase = fase, respostas = Respostas(2, 4), nosAtivados = nosAtivados, pontosDoCircuito = pontos)
}

/** Para ver um ecrã com a letra do telemóvel no tamanho máximo (o dobro), nos dois temas. */
@Preview(name = "letra grande, claro", fontScale = 2f)
@Preview(name = "letra grande, escuro", fontScale = 2f, uiMode = Configuration.UI_MODE_NIGHT_YES)
private annotation class LetraGrande

@Composable
private fun Moldura(conteudo: @Composable () -> Unit) {
    TemaApertureQuiz { FundoDaAplicacao(cena = 0, conteudo = conteudo) }
}

@Composable
private fun Inicial(formulario: FormularioDeEntrada, aviso: Aviso? = null, niveis: EstadoDosNiveis = EstadoDosNiveis.PorCarregar) {
    EcraInicial(formulario, aviso, niveis, somLigado = true, aoAlternarSom = {}, aoEscolherModo = {}, aoEscolherNivel = {}, aoCarregarNiveis = {}, aoEntrar = {}, aoCriar = {}, aoDispensarAviso = {})
}

@PreviewLightDark
@Composable
private fun InicioComCodigo() = Moldura {
    Inicial(FormularioDeEntrada().apply {
        nome.setTextAndPlaceCursorAtEnd("Ana")
        codigoDaSala.setTextAndPlaceCursorAtEnd("KB7R7")
    })
}

@PreviewLightDark
@Composable
private fun InicioCriarSalaComAviso() = Moldura {
    Inicial(
        formulario = FormularioDeEntrada().apply {
            nome.setTextAndPlaceCursorAtEnd("Ana")
            modo = ModoDeEntrada.CRIAR_SALA
            idDoNivel = "sensors"
            codigoDeCriacao.setTextAndPlaceCursorAtEnd("exemplo")
        },
        aviso = Aviso.CodigoDeCriacaoInvalido,
        niveis = EstadoDosNiveis.Carregados(listOf(Nivel("basics", "Fundamentos", null, 3), Nivel("sensors", "Sensores", "Dois circuitos e uma pergunta", 3))),
    )
}

@PreviewLightDark
@Composable
private fun AEntrarNaSala() = Moldura {
    EcraAEntrar(EstadoJogo.AEntrar("Ana", "KB7R7", criador = false, passo = PassoDeEntrada.A_ESPERA_DA_SALA), aoCancelar = {})
}

@PreviewLightDark
@Composable
private fun LobbyDeQuemCriou() = Moldura {
    EcraLobby(EstadoJogo.NoLobby(sala), aoComecar = {}, aoSair = {})
}

@PreviewLightDark
@Composable
private fun LobbyAReligar() = Moldura {
    EcraLobby(EstadoJogo.NoLobby(sala.copy(sessao = sessao.copy(criador = false), religacao = Religacao(2))), aoComecar = {}, aoSair = {})
}

@Composable
private fun Ronda(ronda: RondaEmCurso, quadro: QuadroDoCircuito? = null) {
    // Na aplicação é o ViewModel que abre as imagens do circuito; aqui abrem-se na hora.
    val recursos = LocalResources.current
    val pecas = remember(recursos) { carregarPecasDoCircuito(recursos) }
    EcraRonda(EstadoJogo.EmRonda(sala, ronda), quadrosDoCircuito = MutableStateFlow(quadro), temAcelerometro = true, pecasDoCircuito = pecas, aoEscolher = {}, aoSair = {})
}

@PreviewLightDark
@Composable
private fun PerguntaPorResponder() = Moldura { Ronda(ronda(pergunta)) }

@PreviewLightDark
@Composable
private fun PerguntaRespondida() = Moldura { Ronda(ronda(pergunta, FaseDaRonda.RespostaEnviada("b", Envio.ACEITE))) }

@PreviewLightDark
@Composable
private fun RondaDeTipoNaoSuportado() = Moldura { Ronda(ronda(DesafioNaoSuportado("q3", "A água ferve a 100 °C ao nível do mar.", null, "true_false"))) }

@PreviewLightDark
@Composable
private fun CircuitoAMeio() = Moldura {
    // Um nó ativo, a esfera dentro do segundo há 0,6 s.
    Ronda(ronda(circuito, nosAtivados = 1), QuadroDoCircuito(1, circuito, Esfera(x = 0.52, y = 0.12), Percurso(ativos = listOf("e1"), permanenciaMs = 600.0)))
}

@PreviewLightDark
@Composable
private fun CircuitoAComecar() = Moldura {
    // Acabou de começar: a esfera no centro, o visor aberto sobre o primeiro nó, junto a um canto.
    Ronda(ronda(primeiroCircuito), QuadroDoCircuito(1, primeiroCircuito, Esfera(), Percurso()))
}

@PreviewLightDark
@Composable
private fun CircuitoNaMeta() = Moldura {
    // Todos os nós ativos, a esfera dentro da meta há 0,4 s: o visor e o anel junto à parede.
    Ronda(ronda(primeiroCircuito, nosAtivados = 3), QuadroDoCircuito(1, primeiroCircuito, Esfera(x = 0.83, y = 0.78), Percurso(listOf("e1", "e2", "e3"), permanenciaMs = 400.0)))
}

@PreviewLightDark
@Composable
private fun CircuitoConcluido() = Moldura {
    val fase = FaseDaRonda.CircuitoConcluido(Conclusao(listOf("e1", "e2", "e3"), 0.76, 0.81, 22_700, 0), confirmada = true)
    Ronda(ronda(circuito, fase, nosAtivados = 3, pontos = 200.0), QuadroDoCircuito(1, circuito, Esfera(x = 0.76, y = 0.81), Percurso(listOf("e1", "e2", "e3"), 1000.0, concluido = true)))
}

@PreviewLightDark
@Composable
private fun FimDeRondaCerta() = Moldura {
    EcraFimDeRonda(EstadoJogo.FimDeRonda(sala, ResultadoDaRonda(1, 3, pergunta, Desfecho.Escolha(Opcao("b", "Júpiter"), listOf("Júpiter"), acertou = true), classificacao)), aoSair = {})
}

@PreviewLightDark
@Composable
private fun FimDeRondaErrada() = Moldura {
    EcraFimDeRonda(EstadoJogo.FimDeRonda(sala, ResultadoDaRonda(1, 3, pergunta, Desfecho.Escolha(Opcao("a", "Marte"), listOf("Júpiter"), acertou = false), classificacao)), aoSair = {})
}

@PreviewLightDark
@Composable
private fun FimDeRondaDeCircuito() = Moldura {
    EcraFimDeRonda(EstadoJogo.FimDeRonda(sala, ResultadoDaRonda(1, 3, circuito, Desfecho.Circuito(concluido = true, pontos = 200.0, nosAtivados = 3, totalDeNos = 3), classificacao)), aoSair = {})
}

@PreviewLightDark
@Composable
private fun AEsperaDaProximaRonda() = Moldura {
    EcraEspera(EstadoJogo.AEsperaDeRonda(sala, rondaEmCurso = 1), aoSair = {})
}

@PreviewLightDark
@Composable
private fun PodioFinal() = Moldura {
    EcraPodio(EstadoJogo.Podio(classificacao, OrigemDoPodio.FIM_DO_JOGO, "Ana", sala), aoSair = {})
}

@PreviewLightDark
@Composable
private fun SessaoJaTerminada() = Moldura {
    EcraPodio(EstadoJogo.Podio(classificacao, OrigemDoPodio.SALA_JA_TERMINADA, "Ana", sala = null), aoSair = {})
}

// ---- Os mesmos ecrãs com a letra do telemóvel no tamanho máximo: nada pode ficar cortado.

@LetraGrande
@Composable
private fun InicioComAvisoEmLetraGrande() = Moldura {
    Inicial(
        formulario = FormularioDeEntrada().apply {
            nome.setTextAndPlaceCursorAtEnd("Um nome mesmo muito comprido")
            codigoDaSala.setTextAndPlaceCursorAtEnd("KB7R7")
        },
        aviso = Aviso.AplicacaoReaberta,
    )
}

@LetraGrande
@Composable
private fun LobbyEmLetraGrande() = Moldura {
    EcraLobby(EstadoJogo.NoLobby(sala.copy(sessao = sessao.copy(nome = "Um nome mesmo muito comprido"))), aoComecar = {}, aoSair = {})
}

@LetraGrande
@Composable
private fun PodioEmLetraGrande() = Moldura {
    EcraPodio(EstadoJogo.Podio(classificacao, OrigemDoPodio.FIM_DO_JOGO, "Um nome mesmo muito comprido", sala), aoSair = {})
}

