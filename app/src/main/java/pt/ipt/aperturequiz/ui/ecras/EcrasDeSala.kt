package pt.ipt.aperturequiz.ui.ecras

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.jogo.EstadoJogo
import pt.ipt.aperturequiz.jogo.OrigemDoPodio
import pt.ipt.aperturequiz.jogo.PassoDeEntrada
import pt.ipt.aperturequiz.ui.componentes.ALTURA_DE_TOQUE
import pt.ipt.aperturequiz.ui.componentes.BotaoDeSair
import pt.ipt.aperturequiz.ui.componentes.Classificacao
import pt.ipt.aperturequiz.ui.componentes.ColunaDoEcra
import pt.ipt.aperturequiz.ui.componentes.FaixaDeLigacao
import pt.ipt.aperturequiz.ui.componentes.Icone
import pt.ipt.aperturequiz.ui.componentes.Ilustracao

/** A entrada numa sala está em curso: diz em que passo vai e deixa desistir. */
@Composable
fun EcraAEntrar(estado: EstadoJogo.AEntrar, aoCancelar: () -> Unit) {
    ColunaDoEcra(centrada = true) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Ilustracao(R.drawable.ilustracao_espera, tamanho = 140.dp)
            Column(
                // O leitor de ecrã lê a roda e o texto como uma coisa só, e anuncia cada passo novo.
                modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator()
                Text(
                    text = when (estado.passo) {
                        PassoDeEntrada.A_CRIAR_SALA -> stringResource(R.string.entrar_a_criar)
                        PassoDeEntrada.A_VERIFICAR_SALA -> stringResource(R.string.entrar_a_verificar, estado.codigo.orEmpty())
                        PassoDeEntrada.A_LIGAR -> stringResource(R.string.entrar_a_ligar, estado.codigo.orEmpty())
                        PassoDeEntrada.A_ESPERA_DA_SALA -> stringResource(R.string.entrar_a_espera, estado.codigo.orEmpty())
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            OutlinedButton(onClick = aoCancelar, shape = MaterialTheme.shapes.medium, modifier = Modifier.heightIn(min = ALTURA_DE_TOQUE)) {
                Text(stringResource(R.string.cancelar))
            }
        }
    }
}

/** O código da sala em letras grandes e espaçadas, para se ler de longe e ditar sem enganos. */
@Composable
private fun CodigoDaSala(codigo: String) {
    val descricao = stringResource(R.string.lobby_codigo_descricao, codigo.toList().joinToString(" "))
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.lobby_sala), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = codigo,
            style = MaterialTheme.typography.displaySmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 4.sp,
            // Sempre numa linha e sempre inteiro: se não couber (letra do telemóvel no tamanho
            // máximo, ecrã estreito), a letra encolhe até caber, em vez de se cortar o último carácter.
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = MaterialTheme.typography.displaySmall.fontSize, stepSize = 2.sp),
            // O leitor de ecrã soletra o código em vez de tentar lê-lo como uma palavra.
            modifier = Modifier.semantics { contentDescription = descricao },
        )
    }
}

/** A lista dos jogadores na sala, com o próprio assinalado. */
@Composable
private fun Jogadores(nomes: List<String>, meuNome: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = if (nomes.size == 1) stringResource(R.string.lobby_um_jogador) else stringResource(R.string.lobby_jogadores, nomes.size),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        nomes.forEach { nome ->
            // O servidor só envia nomes: se houver dois jogadores com o mesmo, não há como saber
            // qual deles é este, e os dois ficam assinalados (como na classificação).
            val sou = nome == meuNome
            // O leitor de ecrã lê a linha de uma vez («Ana (tu)»).
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics(mergeDescendants = true) { },
            ) {
                Icone(R.drawable.icone_jogador, cor = MaterialTheme.colorScheme.onSurfaceVariant)
                // Um nome comprido encurta-se com reticências; a marca «(tu)» fica sempre inteira.
                Text(
                    text = nome,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (sou) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (sou) Text(stringResource(R.string.lobby_marca_tu), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Lobby: o código para partilhar, quem já entrou e, só para quem criou a sala, o botão de começar. */
@Composable
fun EcraLobby(estado: EstadoJogo.NoLobby, aoComecar: () -> Unit, aoSair: () -> Unit) {
    val sala = estado.sala
    ColunaDoEcra {
        FaixaDeLigacao(sala.religacao)
        CodigoDaSala(sala.sessao.codigo)
        if (sala.sessao.criador) {
            // Dito uma só vez, por palavras e junto ao código. Na lista não dava: o servidor só envia
            // nomes e, havendo dois iguais, não se sabia qual deles tinha criado a sala.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icone(R.drawable.icone_criador, cor = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.lobby_criaste), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(stringResource(R.string.lobby_partilhar), style = MaterialTheme.typography.bodyLarge)
        // O botão de começar fica antes da lista de jogadores: com uma turma inteira na sala, a
        // lista é comprida e empurrava-o para fora do ecrã.
        if (sala.sessao.criador) {
            Button(
                shape = MaterialTheme.shapes.medium,
                onClick = aoComecar,
                enabled = !estado.aArrancar && sala.religacao == null,
                modifier = Modifier.fillMaxWidth().heightIn(min = ALTURA_DE_TOQUE),
            ) {
                Text(stringResource(if (estado.aArrancar) R.string.lobby_a_comecar else R.string.lobby_comecar))
            }
        } else {
            Text(stringResource(R.string.lobby_a_espera), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Jogadores(sala.jogadores, sala.sessao.nome)
        BotaoDeSair(stringResource(R.string.sair_da_sala), aoSair)
        Ilustracao(R.drawable.ilustracao_espera, modifier = Modifier.padding(top = 16.dp))
    }
}

/** O jogo está a decorrer e este jogador ainda não tem ronda para jogar. */
@Composable
fun EcraEspera(estado: EstadoJogo.AEsperaDeRonda, aoSair: () -> Unit) {
    ColunaDoEcra(centrada = true) {
        FaixaDeLigacao(estado.sala.religacao)
        Ilustracao(R.drawable.ilustracao_espera, tamanho = 140.dp)
        Text(stringResource(R.string.espera_titulo), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.espera_texto), style = MaterialTheme.typography.bodyLarge)
        Jogadores(estado.sala.jogadores, estado.sala.sessao.nome)
        BotaoDeSair(stringResource(R.string.sair_do_jogo), aoSair)
    }
}

/** Ecrã final: a classificação e um botão que sai de forma limpa. */
@Composable
fun EcraPodio(estado: EstadoJogo.Podio, aoSair: () -> Unit) {
    ColunaDoEcra {
        Ilustracao(R.drawable.ilustracao_podio, tamanho = 160.dp, cor = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = stringResource(if (estado.origem == OrigemDoPodio.SALA_JA_TERMINADA) R.string.podio_sessao_terminada else R.string.podio_titulo),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        val terminadaEVazia = estado.origem == OrigemDoPodio.SALA_JA_TERMINADA && estado.classificacao.isEmpty()
        when (estado.origem) {
            OrigemDoPodio.SALA_JA_TERMINADA ->
                Text(
                    stringResource(if (terminadaEVazia) R.string.podio_sessao_terminada_vazia else R.string.podio_sessao_terminada_texto),
                    style = MaterialTheme.typography.bodyLarge,
                )
            OrigemDoPodio.RECUPERADA -> Text(stringResource(R.string.podio_recuperada_texto), style = MaterialTheme.typography.bodyLarge)
            OrigemDoPodio.FIM_DO_JOGO -> Unit
        }
        if (!terminadaEVazia) {
            Classificacao(estado.classificacao, meuNome = if (estado.origem == OrigemDoPodio.SALA_JA_TERMINADA) null else estado.nome)
        }
        Button(onClick = aoSair, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().heightIn(min = ALTURA_DE_TOQUE)) {
            Text(stringResource(R.string.podio_voltar))
        }
    }
}
