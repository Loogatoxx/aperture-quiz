package pt.ipt.aperturequiz.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import pt.ipt.aperturequiz.ui.componentes.LocalAnimacoesReduzidas
import pt.ipt.aperturequiz.ui.componentes.animacoesReduzidasNoSistema
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.jogo.AvisoBreve
import pt.ipt.aperturequiz.jogo.EstadoJogo
import pt.ipt.aperturequiz.jogo.Evento
import pt.ipt.aperturequiz.jogo.aMeioDoJogo
import pt.ipt.aperturequiz.ui.componentes.DialogoDeConfirmacao
import pt.ipt.aperturequiz.ui.componentes.FormaDePlaca
import pt.ipt.aperturequiz.ui.componentes.FundoDaAplicacao
import pt.ipt.aperturequiz.ui.componentes.Icone
import pt.ipt.aperturequiz.ui.ecras.EcraAEntrar
import pt.ipt.aperturequiz.ui.ecras.EcraEspera
import pt.ipt.aperturequiz.ui.ecras.EcraFimDeRonda
import pt.ipt.aperturequiz.ui.ecras.EcraInicial
import pt.ipt.aperturequiz.ui.ecras.EcraLobby
import pt.ipt.aperturequiz.ui.ecras.EcraPodio
import pt.ipt.aperturequiz.ui.ecras.EcraRonda

/** Porque é que sair pede confirmação: a pergunta só vale enquanto esse motivo se mantiver. */
private enum class MotivoDaConfirmacao { LOBBY_DE_QUEM_CRIOU, A_MEIO_DO_JOGO }

/**
 * A aplicação inteira: mostra o ecrã que corresponde ao estado do jogo e trata do que é comum a
 * todos (avisos discretos, botão de voltar, confirmação antes de sair a meio de um jogo).
 *
 * Não há navegação com histórico: o ecrã é uma função do estado. Quem decide o estado é o jogo
 * (pacote `jogo`), a partir do que o servidor envia e do que o jogador faz.
 */
@Composable
fun AppJogo(modelo: JogoViewModel) {
    val estado by modelo.estado.collectAsStateWithLifecycle()
    val niveis by modelo.niveis.collectAsStateWithLifecycle()
    val somLigado by modelo.somLigado.collectAsStateWithLifecycle()

    // Avisos discretos (Snackbar): aparecem por cima do ecrã, sem o interromper nem fechar a ligação.
    val avisos = remember { SnackbarHostState() }
    val contexto = LocalContext.current
    val cicloDeVida = LocalLifecycleOwner.current
    LaunchedEffect(modelo, contexto, cicloDeVida) {
        // Só com a aplicação à vista: um aviso que chegue com ela em segundo plano espera na fila,
        // em vez de aparecer e desaparecer sem ninguém o ver.
        cicloDeVida.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var aVista: Job? = null
            var avisoAVista: AvisoBreve? = null
            modelo.avisos.collect { aviso ->
                // Uma rajada de erros do servidor (acontece com a rede fraca) não fica a desfilar
                // pelo ecrã durante a ronda seguinte: um aviso igual ao que ainda está à vista não
                // volta a aparecer, e um erro do servidor dá logo o lugar ao aviso seguinte. Os
                // outros avisos (a perda de pontos, por exemplo) ficam à vista o seu tempo todo.
                if (aVista?.isActive == true) {
                    if (aviso == avisoAVista) return@collect
                    if (avisoAVista is AvisoBreve.ErroDoServidor) aVista?.cancel() else aVista?.join()
                }
                avisoAVista = aviso
                aVista = launch { avisos.showSnackbar(textoDoAvisoBreve(contexto, aviso)) }
            }
        }
    }

    // Sair a meio de um jogo é perder os pontos, por isso pede confirmação. E quem criou a sala
    // também confirma antes de sair do lobby: sem ele, ninguém consegue começar o jogo (quem volta
    // a entrar com o código entra como um jogador qualquer). O pedido só vale enquanto a situação
    // se mantiver: se entretanto mudar, a pergunta desaparece.
    val lobbyDeQuemCriou = (estado as? EstadoJogo.NoLobby)?.sala?.sessao?.criador == true
    // A pergunta fica associada à situação em que foi feita: se o jogo começar com a pergunta do
    // lobby aberta, ela fecha-se, em vez de ficar por cima da ronda com o texto trocado.
    val motivoAgora = when {
        estado.aMeioDoJogo -> MotivoDaConfirmacao.A_MEIO_DO_JOGO
        lobbyDeQuemCriou -> MotivoDaConfirmacao.LOBBY_DE_QUEM_CRIOU
        else -> null
    }
    var saidaPedida by rememberSaveable { mutableStateOf<MotivoDaConfirmacao?>(null) }
    val aConfirmarSaida = saidaPedida != null && saidaPedida == motivoAgora
    LaunchedEffect(motivoAgora) {
        if (saidaPedida != motivoAgora) saidaPedida = null
    }
    val pedirSaida = { if (motivoAgora != null) saidaPedida = motivoAgora else modelo.enviar(Evento.Sair) }
    val pedidaNoLobby = saidaPedida == MotivoDaConfirmacao.LOBBY_DE_QUEM_CRIOU

    // O botão de voltar do telemóvel nunca fecha a ligação sem querer.
    BackHandler(enabled = estado !is EstadoJogo.Inicio) {
        if (estado is EstadoJogo.AEntrar) modelo.enviar(Evento.CancelarEntrada) else pedirSaida()
    }

    // Com a aplicação fora de vista o circuito não lê o acelerómetro (um telemóvel no bolso não
    // joga sozinho) e o som cala-se. O Android corta a rede às aplicações em segundo plano ao fim de
    // poucos segundos; se a ligação cair, a aplicação só tenta religar quando voltar a estar à vista
    // (ver `MotorJogo.definirAVista`). Não conta como «fora de vista»
    // quando o Android só está a refazer o ecrã (ao mudar de tema, por exemplo): a música não tem
    // de parar e recomeçar por causa disso.
    val atividade = LocalActivity.current
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (atividade?.isChangingConfigurations != true) modelo.aplicacaoForaDeVista() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { modelo.aplicacaoAVista() }

    // Dentro de uma sala o ecrã não se apaga sozinho: um telemóvel que adormece larga a rede.
    val vista = LocalView.current
    val naSala = estado is EstadoJogo.NoLobby || estado.aMeioDoJogo
    DisposableEffect(vista, naSala) {
        vista.keepScreenOn = naSala
        onDispose { vista.keepScreenOn = false }
    }

    val pecasDoCircuito by modelo.pecasDoCircuito.collectAsStateWithLifecycle()

    // Cada mudança de ecrã faz andar o fundo um passo (ver `FundoDaAplicacao`).
    val chave = chaveDoEcra(estado)
    var cena by remember { mutableIntStateOf(0) }
    LaunchedEffect(chave) { cena++ }
    val animacoesReduzidas = animacoesReduzidasNoSistema()

    // O Scaffold é transparente: por trás dele fica o fundo da aplicação, que ocupa o ecrã todo
    // (também por baixo das barras do sistema).
    CompositionLocalProvider(LocalAnimacoesReduzidas provides animacoesReduzidas) {
        FundoDaAplicacao(cena) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                // Com um contentor transparente, a cor do texto tem de ser dita: é a do tema.
                contentColor = MaterialTheme.colorScheme.onSurface,
                // As margens contam com as barras do sistema e com o teclado. Com o teclado aberto, o
                // conteúdo encolhe (o botão principal continua à vista) e os avisos discretos aparecem
                // por cima do teclado, em vez de ficarem tapados por ele.
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(avisos) { dados ->
                        // O aviso discreto é uma pequena placa escura, com a estrela do tema antes do texto.
                        Snackbar(
                            shape = FormaDePlaca,
                            containerColor = MaterialTheme.colorScheme.inverseSurface,
                            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icone(R.drawable.estrela, cor = MaterialTheme.colorScheme.inversePrimary, tamanho = 12.dp)
                                Text(dados.visuals.message, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                },
            ) { margens ->
                // A camada da interface: quando muda o ecrã, o novo aparece por cima do fundo parado
                // (a subir um pouco) e o antigo desvanece-se. Dentro do mesmo ecrã (o lobby a receber
                // um jogador, o tempo a passar) não há transição: o ecrã atualiza-se no sítio.
                AnimatedContent(
                    targetState = estado,
                    contentKey = ::chaveDoEcra,
                    // Uma ronda nova aparece logo, inteira: com o tempo a contar e uma só resposta, nada
                    // pode estar meio transparente no instante em que se toca. (O fundo mexe-se na mesma.)
                    transitionSpec = { if (animacoesReduzidas || targetState is EstadoJogo.EmRonda) TRANSICAO_NENHUMA else TRANSICAO_ENTRE_ECRAS },
                    label = "ecras",
                    modifier = Modifier.fillMaxSize().padding(margens).consumeWindowInsets(margens),
                ) { atual ->
                    // O ecrã que está de saída já não age: as ações dele só seguem se ele ainda for o
                    // ecrã em vigor no instante em que acontecem. Apanha o toque que começou antes da
                    // mudança e acabou durante ela, e a tecla de ação do teclado. (Lê-se `estado` no
                    // momento da ação, e não quando o ecrã foi desenhado.)
                    val emVigor = { chaveDoEcra(estado) == chaveDoEcra(atual) }
                    fun seEmVigor(acao: () -> Unit): () -> Unit = { if (emVigor()) acao() }
                    // Por cima dele, uma película apanha os toques novos.
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (atual) {
                            is EstadoJogo.Inicio ->
                                EcraInicial(
                                    formulario = modelo.formulario,
                                    aviso = atual.aviso,
                                    niveis = niveis,
                                    somLigado = somLigado,
                                    aoAlternarSom = seEmVigor(modelo::alternarSom),
                                    aoEscolherModo = { modo -> if (emVigor()) modelo.escolherModo(modo) },
                                    aoEscolherNivel = { nivel -> if (emVigor()) modelo.escolherNivel(nivel) },
                                    aoCarregarNiveis = seEmVigor(modelo::carregarNiveis),
                                    aoEntrar = seEmVigor(modelo::entrar),
                                    aoCriar = seEmVigor(modelo::criar),
                                    aoDispensarAviso = seEmVigor { modelo.enviar(Evento.DispensarAviso) },
                                )
                            is EstadoJogo.AEntrar -> EcraAEntrar(atual, aoCancelar = seEmVigor { modelo.enviar(Evento.CancelarEntrada) })
                            is EstadoJogo.NoLobby -> EcraLobby(atual, aoComecar = seEmVigor { modelo.enviar(Evento.PedirArranque) }, aoSair = seEmVigor(pedirSaida))
                            is EstadoJogo.EmRonda ->
                                EcraRonda(
                                    estado = atual,
                                    quadrosDoCircuito = modelo.quadrosDoCircuito,
                                    temAcelerometro = modelo.temAcelerometro,
                                    pecasDoCircuito = pecasDoCircuito,
                                    aoEscolher = { id -> if (emVigor()) modelo.enviar(Evento.EscolherOpcao(id, atual.ronda.indice)) },
                                    aoSair = seEmVigor(pedirSaida),
                                )
                            is EstadoJogo.FimDeRonda -> EcraFimDeRonda(atual, aoSair = seEmVigor(pedirSaida))
                            is EstadoJogo.AEsperaDeRonda -> EcraEspera(atual, aoSair = seEmVigor(pedirSaida))
                            is EstadoJogo.Podio -> EcraPodio(atual, aoSair = seEmVigor { modelo.enviar(Evento.Sair) })
                        }
                        if (transition.targetState != EnterExitState.Visible) BloqueioDeToques()
                    }
                }
            }
        }
    }

    if (aConfirmarSaida) {
        DialogoDeConfirmacao(
            titulo = stringResource(if (pedidaNoLobby) R.string.saida_do_lobby_titulo else R.string.saida_titulo),
            texto = stringResource(if (pedidaNoLobby) R.string.saida_do_lobby_texto else R.string.saida_texto),
            confirmar = stringResource(R.string.saida_confirmar),
            desistir = stringResource(if (pedidaNoLobby) R.string.saida_do_lobby_ficar else R.string.saida_ficar),
            aoConfirmar = {
                saidaPedida = null
                modelo.enviar(Evento.Sair)
            },
            aoDesistir = { saidaPedida = null },
        )
    }
}

/**
 * O que identifica um ecrã para efeitos de transição: muda quando o jogador passa para outro ecrã
 * (e a cada ronda nova), não quando o mesmo ecrã recebe dados novos.
 */
private fun chaveDoEcra(estado: EstadoJogo): String = when (estado) {
    is EstadoJogo.Inicio -> "inicio"
    is EstadoJogo.AEntrar -> "a-entrar"
    is EstadoJogo.NoLobby -> "lobby"
    is EstadoJogo.EmRonda -> "ronda-${estado.ronda.indice}"
    is EstadoJogo.FimDeRonda -> "fim-de-ronda-${estado.resultado.indice}"
    is EstadoJogo.AEsperaDeRonda -> "espera"
    is EstadoJogo.Podio -> "podio"
}

/** O ecrã novo aparece a subir um pouco, logo a seguir ao antigo começar a desvanecer-se. */
private val TRANSICAO_ENTRE_ECRAS: ContentTransform =
    (fadeIn(tween(durationMillis = 260, delayMillis = 80)) + slideInVertically(tween(durationMillis = 340, easing = FastOutSlowInEasing)) { altura -> altura / 28 })
        .togetherWith(fadeOut(tween(durationMillis = 160)))

/** Sem animações no Android, ou ao começar uma ronda: o ecrã novo substitui o antigo de uma vez. */
private val TRANSICAO_NENHUMA: ContentTransform = EnterTransition.None togetherWith ExitTransition.None

/** Uma película invisível que apanha todos os toques, por cima do ecrã que está de saída. */
@Composable
private fun BloqueioDeToques() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            },
    )
}
