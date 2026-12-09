package pt.ipt.aperturequiz.ui.ecras

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.StateFlow
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.jogo.Desfecho
import pt.ipt.aperturequiz.jogo.Envio
import pt.ipt.aperturequiz.jogo.EstadoJogo
import pt.ipt.aperturequiz.jogo.FaseDaRonda
import pt.ipt.aperturequiz.jogo.RondaEmCurso
import pt.ipt.aperturequiz.jogo.circuito.QuadroDoCircuito
import pt.ipt.aperturequiz.modelo.DesafioCircuito
import pt.ipt.aperturequiz.modelo.DesafioEscolha
import pt.ipt.aperturequiz.modelo.DesafioNaoSuportado
import pt.ipt.aperturequiz.modelo.comoPontos
import pt.ipt.aperturequiz.ui.componentes.ALTURA_DE_TOQUE
import pt.ipt.aperturequiz.ui.componentes.BotaoDeSair
import pt.ipt.aperturequiz.ui.componentes.Classificacao
import pt.ipt.aperturequiz.ui.componentes.ColunaDoEcra
import pt.ipt.aperturequiz.ui.componentes.FaixaDeLigacao
import pt.ipt.aperturequiz.ui.componentes.Icone
import pt.ipt.aperturequiz.ui.componentes.PecasDoCircuito
import pt.ipt.aperturequiz.ui.componentes.Temporizador

/** «Ronda 2 de 5» (os índices do servidor começam em zero; para as pessoas, em um). */
@Composable
private fun tituloDaRonda(indice: Int, total: Int?): String =
    if (total != null) stringResource(R.string.ronda_n_de_m, indice + 1, total) else stringResource(R.string.ronda_n, indice + 1)

/** Uma ronda a decorrer: o número, o tempo que falta e o desafio. */
@Composable
fun EcraRonda(
    estado: EstadoJogo.EmRonda,
    quadrosDoCircuito: StateFlow<QuadroDoCircuito?>,
    temAcelerometro: Boolean,
    pecasDoCircuito: PecasDoCircuito?,
    aoEscolher: (idDaOpcao: String) -> Unit,
    aoSair: () -> Unit,
) {
    val ronda = estado.ronda
    ColunaDoEcra {
        FaixaDeLigacao(estado.sala.religacao)
        Text(tituloDaRonda(ronda.indice, ronda.total), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (ronda.prazoMs != null) Temporizador(ronda.inicioMs, ronda.prazoMs)

        when (val desafio = ronda.desafio) {
            is DesafioEscolha -> Pergunta(desafio, ronda, ligado = estado.sala.religacao == null, aoEscolher = aoEscolher)
            is DesafioNaoSuportado -> {
                // A frase exata que o enunciado pede para tipos de ronda que a aplicação não conhece.
                Text(stringResource(R.string.ronda_nao_suportada), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                if (desafio.enunciado.isNotBlank()) Text(desafio.enunciado, style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.ronda_nao_suportada_texto), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            is DesafioCircuito -> Circuito(desafio, ronda, quadrosDoCircuito, temAcelerometro, pecasDoCircuito)
        }

        BotaoDeSair(stringResource(R.string.sair_do_jogo), aoSair)
    }
}

/** Uma pergunta de escolha múltipla. Depois do primeiro toque, todas as opções ficam bloqueadas. */
@Composable
private fun Pergunta(desafio: DesafioEscolha, ronda: RondaEmCurso, ligado: Boolean, aoEscolher: (String) -> Unit) {
    val fase = ronda.fase
    val escolhida = (fase as? FaseDaRonda.RespostaEnviada)?.idDaOpcao
    val podeResponder = fase == FaseDaRonda.AJogar && ligado

    // O enunciado, a descrição e as opções vêm do servidor: são sempre texto simples.
    Text(desafio.enunciado, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    if (desafio.descricao != null) Text(desafio.descricao, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        desafio.opcoes.forEach { opcao ->
            val modificador = Modifier.fillMaxWidth().heightIn(min = ALTURA_DE_TOQUE)
            val margens = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
            if (opcao.id == escolhida) {
                // A opção escolhida mantém a cor cheia, mesmo bloqueada, para se ver qual foi. Ao
                // leitor de ecrã diz-se o mesmo por palavras: o texto da opção e «a tua resposta».
                val aTuaResposta = stringResource(R.string.ronda_a_tua_resposta)
                Button(
                    shape = MaterialTheme.shapes.medium,
                    onClick = {},
                    enabled = false,
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = MaterialTheme.colorScheme.primary,
                        disabledContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    contentPadding = margens,
                    modifier = modificador.semantics { stateDescription = aTuaResposta },
                ) {
                    Text(opcao.texto, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                }
            } else {
                OutlinedButton(
                    onClick = { aoEscolher(opcao.id) },
                    shape = MaterialTheme.shapes.medium,
                    enabled = podeResponder,
                    // Bloqueadas, as outras opções continuam legíveis: o jogador pode querer relê-las.
                    colors = ButtonDefaults.outlinedButtonColors(disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                    contentPadding = margens,
                    modifier = modificador,
                ) {
                    Text(opcao.texto, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                }
            }
        }
    }

    // O que aconteceu à resposta. A correção só aparece no fim da ronda.
    val situacao = when (fase) {
        FaseDaRonda.AJogar -> null
        is FaseDaRonda.RespostaEnviada -> when (fase.envio) {
            Envio.ENVIADA -> stringResource(R.string.ronda_resposta_enviada)
            Envio.ACEITE -> stringResource(R.string.ronda_resposta_aceite)
            Envio.RECUSADA -> stringResource(R.string.ronda_resposta_recusada)
        } + " " + stringResource(R.string.ronda_a_espera_do_resultado)
        FaseDaRonda.TempoEsgotado -> stringResource(R.string.ronda_tempo_esgotado)
        is FaseDaRonda.CircuitoConcluido -> null
    }
    if (situacao != null) {
        Text(situacao, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    // Quantos já responderam. A linha existe desde o início da ronda, vazia até o servidor enviar a
    // primeira contagem: se só aparecesse nessa altura, empurrava o botão de sair para baixo no
    // instante em que outro jogador responde, e um toque a caminho do botão falhava-o. Pelo mesmo
    // motivo ocupa sempre uma linha só: com a letra do telemóvel muito grande, encolhe até caber.
    val respostas = ronda.respostas
    val contagem = if (respostas != null && respostas.total > 0) stringResource(R.string.ronda_respostas, respostas.respondidas, respostas.total) else ""
    val estiloDaContagem = MaterialTheme.typography.bodyMedium
    Text(
        contagem,
        style = estiloDaContagem,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = estiloDaContagem.fontSize, stepSize = 1.sp),
        // Vazia, não é nada para o leitor de ecrã: não deve parar nela.
        modifier = Modifier.fillMaxWidth().then(if (contagem.isEmpty()) Modifier.clearAndSetSemantics { } else Modifier),
    )
}

/** Entre duas rondas: o que aconteceu a este jogador e a classificação que o servidor enviou. */
@Composable
fun EcraFimDeRonda(estado: EstadoJogo.FimDeRonda, aoSair: () -> Unit) {
    val resultado = estado.resultado
    ColunaDoEcra {
        FaixaDeLigacao(estado.sala.religacao)
        Text(stringResource(R.string.fim_ronda_titulo, resultado.indice + 1), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

        when (val desfecho = resultado.desfecho) {
            is Desfecho.Escolha -> {
                val acertou = desfecho.escolhida != null && !desfecho.recusada && desfecho.acertou == true
                val errou = desfecho.escolhida != null && !desfecho.recusada && desfecho.acertou == false
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    // O ícone repete o que o texto diz (certo ou errado): a cor nunca é a única pista.
                    if (acertou) Icone(R.drawable.icone_certo, cor = MaterialTheme.colorScheme.secondary, tamanho = 40.dp)
                    if (errou) Icone(R.drawable.icone_errado, cor = MaterialTheme.colorScheme.error, tamanho = 40.dp)
                    Text(
                        text = when {
                            desfecho.escolhida == null -> stringResource(R.string.fim_nao_respondeste)
                            desfecho.recusada -> stringResource(R.string.fim_resposta_recusada)
                            acertou -> stringResource(R.string.fim_acertaste)
                            errou -> stringResource(R.string.fim_nao_acertaste)
                            // Respondeu, mas o servidor não disse qual era a certa: não se adivinha.
                            else -> stringResource(R.string.fim_resposta_registada)
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                if (desfecho.textosCertos.isNotEmpty()) {
                    Text(stringResource(R.string.fim_resposta_certa, desfecho.textosCertos.joinToString(", ")), style = MaterialTheme.typography.titleMedium)
                }
                if (desfecho.escolhida != null && desfecho.acertou != true) {
                    Text(stringResource(R.string.fim_a_tua_resposta, desfecho.escolhida.texto), style = MaterialTheme.typography.bodyLarge)
                }
            }
            is Desfecho.Circuito -> {
                Text(
                    text = if (desfecho.concluido) stringResource(R.string.fim_circuito_concluido) else stringResource(R.string.fim_circuito_por_concluir, desfecho.nosAtivados, desfecho.totalDeNos),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )
                if (desfecho.pontos != null) {
                    Text(
                        text = if (desfecho.pontos == 1.0) stringResource(R.string.fim_circuito_um_ponto) else stringResource(R.string.fim_circuito_pontos, desfecho.pontos.comoPontos()),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            Desfecho.SemParticipacao ->
                Text(
                    text = stringResource(if (resultado.desafio == null) R.string.fim_entraste_a_meio else R.string.fim_ronda_de_fora),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
        }

        Text(stringResource(R.string.classificacao), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Classificacao(resultado.classificacao, meuNome = estado.sala.sessao.nome)

        val ultima = resultado.total != null && resultado.indice + 1 >= resultado.total
        Text(
            stringResource(if (ultima) R.string.fim_ultima else R.string.fim_proxima),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BotaoDeSair(stringResource(R.string.sair_do_jogo), aoSair)
    }
}
