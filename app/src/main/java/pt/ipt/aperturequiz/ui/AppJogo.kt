package pt.ipt.aperturequiz.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.jogo.EstadoJogo
import pt.ipt.aperturequiz.jogo.Evento
import pt.ipt.aperturequiz.jogo.aMeioDoJogo
import pt.ipt.aperturequiz.ui.ecras.EcraAEntrar
import pt.ipt.aperturequiz.ui.ecras.EcraEspera
import pt.ipt.aperturequiz.ui.ecras.EcraFimDeRonda
import pt.ipt.aperturequiz.ui.ecras.EcraInicial
import pt.ipt.aperturequiz.ui.ecras.EcraLobby
import pt.ipt.aperturequiz.ui.ecras.EcraPodio
import pt.ipt.aperturequiz.ui.ecras.EcraRonda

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

    // Avisos discretos (Snackbar): aparecem por cima do ecrã, sem o interromper nem fechar a ligação.
    val avisos = remember { SnackbarHostState() }
    val contexto = LocalContext.current
    val cicloDeVida = LocalLifecycleOwner.current
    LaunchedEffect(modelo, contexto, cicloDeVida) {
        // Só com a aplicação à vista: um aviso que chegue com ela em segundo plano espera na fila,
        // em vez de aparecer e desaparecer sem ninguém o ver.
        cicloDeVida.repeatOnLifecycle(Lifecycle.State.STARTED) {
            modelo.avisos.collect { aviso -> avisos.showSnackbar(textoDoAvisoBreve(contexto, aviso)) }
        }
    }

    // Sair a meio de um jogo é perder os pontos, por isso pede confirmação. O pedido só vale
    // enquanto o jogo decorre: se entretanto acabar, a pergunta desaparece.
    var saidaPedida by rememberSaveable { mutableStateOf(false) }
    val aConfirmarSaida = saidaPedida && estado.aMeioDoJogo
    LaunchedEffect(estado.aMeioDoJogo) {
        if (!estado.aMeioDoJogo) saidaPedida = false
    }
    val pedirSaida = { if (estado.aMeioDoJogo) saidaPedida = true else modelo.enviar(Evento.Sair) }

    // O botão de voltar do telemóvel nunca fecha a ligação sem querer.
    BackHandler(enabled = estado !is EstadoJogo.Inicio) {
        if (estado is EstadoJogo.AEntrar) modelo.enviar(Evento.CancelarEntrada) else pedirSaida()
    }

    // Com a aplicação fora de vista o circuito não lê o acelerómetro: um telemóvel no bolso não
    // joga sozinho. A ligação ao servidor mantém-se.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { modelo.aplicacaoForaDeVista() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { modelo.aplicacaoAVista() }

    // Dentro de uma sala o ecrã não se apaga sozinho: um telemóvel que adormece larga a rede.
    val vista = LocalView.current
    val naSala = estado is EstadoJogo.NoLobby || estado.aMeioDoJogo
    DisposableEffect(vista, naSala) {
        vista.keepScreenOn = naSala
        onDispose { vista.keepScreenOn = false }
    }

    Scaffold(modifier = Modifier.fillMaxSize(), snackbarHost = { SnackbarHost(avisos) }) { margens ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(margens)
                .consumeWindowInsets(margens)
                // Com o teclado aberto, o conteúdo encolhe para o botão principal continuar à vista.
                .imePadding(),
        ) {
            when (val atual = estado) {
                is EstadoJogo.Inicio -> EcraInicial(modelo, atual.aviso, niveis, aoDispensarAviso = { modelo.enviar(Evento.DispensarAviso) })
                is EstadoJogo.AEntrar -> EcraAEntrar(atual, aoCancelar = { modelo.enviar(Evento.CancelarEntrada) })
                is EstadoJogo.NoLobby -> EcraLobby(atual, aoComecar = { modelo.enviar(Evento.PedirArranque) }, aoSair = pedirSaida)
                is EstadoJogo.EmRonda ->
                    EcraRonda(
                        estado = atual,
                        quadrosDoCircuito = modelo.quadrosDoCircuito,
                        temAcelerometro = modelo.temAcelerometro,
                        aoEscolher = { modelo.enviar(Evento.EscolherOpcao(it)) },
                        aoSair = pedirSaida,
                    )
                is EstadoJogo.FimDeRonda -> EcraFimDeRonda(atual, aoSair = pedirSaida)
                is EstadoJogo.AEsperaDeRonda -> EcraEspera(atual, aoSair = pedirSaida)
                is EstadoJogo.Podio -> EcraPodio(atual, aoSair = { modelo.enviar(Evento.Sair) })
            }
        }
    }

    if (aConfirmarSaida) {
        AlertDialog(
            onDismissRequest = { saidaPedida = false },
            title = { Text(stringResource(R.string.saida_titulo)) },
            text = { Text(stringResource(R.string.saida_texto)) },
            confirmButton = {
                TextButton(onClick = {
                    saidaPedida = false
                    modelo.enviar(Evento.Sair)
                }) { Text(stringResource(R.string.saida_confirmar)) }
            },
            dismissButton = { TextButton(onClick = { saidaPedida = false }) { Text(stringResource(R.string.saida_ficar)) } },
        )
    }
}
