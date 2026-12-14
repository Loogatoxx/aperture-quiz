package pt.ipt.aperturequiz.ui.ecras

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.jogo.EstadoJogo
import pt.ipt.aperturequiz.jogo.OrigemDoPodio
import pt.ipt.aperturequiz.jogo.PassoDeEntrada
import pt.ipt.aperturequiz.modelo.inequivoco
import pt.ipt.aperturequiz.modelo.lugarDe
import pt.ipt.aperturequiz.ui.componentes.BotaoDeSair
import pt.ipt.aperturequiz.ui.componentes.BotaoPrincipal
import pt.ipt.aperturequiz.ui.componentes.BotaoSecundario
import pt.ipt.aperturequiz.ui.componentes.Cabecalho
import pt.ipt.aperturequiz.ui.componentes.Classificacao
import pt.ipt.aperturequiz.ui.componentes.ColunaDoEcra
import pt.ipt.aperturequiz.ui.componentes.FaixaDeLigacao
import pt.ipt.aperturequiz.ui.componentes.Icone
import pt.ipt.aperturequiz.ui.componentes.Ilustracao
import pt.ipt.aperturequiz.ui.componentes.IlustracaoFlexivel
import pt.ipt.aperturequiz.ui.componentes.Moldura
import pt.ipt.aperturequiz.ui.componentes.OrnamentoDaMoldura
import pt.ipt.aperturequiz.ui.componentes.RodaDeEspera
import pt.ipt.aperturequiz.ui.componentes.Titulo
import pt.ipt.aperturequiz.ui.componentes.aparecerACrescer
import pt.ipt.aperturequiz.ui.componentes.entrada
import pt.ipt.aperturequiz.ui.tema.EstiloDeNumero
import pt.ipt.aperturequiz.ui.tema.LetraDeCodigo
import pt.ipt.aperturequiz.ui.tema.ZERO_CORTADO

/** A entrada numa sala está em curso: diz em que passo vai e deixa desistir. */
@Composable
fun EcraAEntrar(estado: EstadoJogo.AEntrar, aoCancelar: () -> Unit) {
    ColunaDoEcra(centrada = true) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Ilustracao(R.drawable.ilustracao_espera, tamanho = 140.dp, modifier = Modifier.entrada())
            Column(
                // O leitor de ecrã lê a roda e o texto como uma coisa só, e anuncia cada passo novo.
                modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                RodaDeEspera()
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
            BotaoSecundario(stringResource(R.string.cancelar), aoCancelar)
        }
    }
}

/**
 * O código da sala em letras grandes e espaçadas, para se ler de longe e ditar sem enganos, numa
 * placa com quadrantes de astrolábio nos cantos. Para quem criou a sala, a placa também o diz.
 */
@Composable
private fun CodigoDaSala(codigo: String, criador: Boolean) {
    val descricao = stringResource(R.string.lobby_codigo_descricao, codigo.toList().joinToString(" "))
    Moldura(
        ornamento = OrnamentoDaMoldura.QUADRANTES,
        margens = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
        espacamento = 6.dp,
        alinhamento = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.lobby_sala), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = codigo,
            // Largura fixa e zero cortado: o zero não se confunde com a letra O.
            style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = ZERO_CORTADO),
            fontFamily = LetraDeCodigo,
            fontWeight = FontWeight.Bold,
            letterSpacing = 6.sp,
            // Sempre numa linha e sempre inteiro: se não couber (letra do telemóvel no tamanho
            // máximo, ecrã estreito), a letra encolhe até caber, em vez de se cortar o último carácter.
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = MaterialTheme.typography.displaySmall.fontSize, stepSize = 2.sp),
            // O leitor de ecrã soletra o código em vez de tentar lê-lo como uma palavra.
            modifier = Modifier.semantics { contentDescription = descricao },
        )
        if (criador) {
            // Dito uma só vez, por palavras e junto ao código. Na lista não dava: o servidor só envia
            // nomes e, havendo dois iguais, não se sabia qual deles tinha criado a sala.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icone(R.drawable.icone_criador, cor = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.lobby_criaste), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A lista dos jogadores na sala, com o próprio assinalado. */
@Composable
private fun Jogadores(nomes: List<String>, meuNome: String) {
    Moldura(espacamento = 10.dp, modifier = Modifier.fillMaxWidth()) {
        Cabecalho(if (nomes.size == 1) stringResource(R.string.lobby_um_jogador) else stringResource(R.string.lobby_jogadores, nomes.size))
        // O servidor só envia nomes: se houver dois jogadores com o mesmo, não há como saber qual
        // deles é este, e nenhum fica assinalado (como na classificação).
        val eu = nomes.inequivoco(meuNome)
        nomes.forEachIndexed { ordem, nome ->
            val sou = nome == eu
            // O leitor de ecrã lê a linha de uma vez («Ana (tu)»).
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.entrada(ordem).semantics(mergeDescendants = true) { },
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
        CodigoDaSala(sala.sessao.codigo, criador = sala.sessao.criador)
        Text(stringResource(R.string.lobby_partilhar), style = MaterialTheme.typography.bodyLarge)
        // O botão de começar fica antes da lista de jogadores: com uma turma inteira na sala, a
        // lista é comprida e empurrava-o para fora do ecrã.
        if (sala.sessao.criador) {
            BotaoPrincipal(
                texto = stringResource(if (estado.aArrancar) R.string.lobby_a_comecar else R.string.lobby_comecar),
                aoClicar = aoComecar,
                ativo = !estado.aArrancar && sala.religacao == null,
            )
        } else {
            Text(stringResource(R.string.lobby_a_espera), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Jogadores(sala.jogadores, sala.sessao.nome)
        // A esfera armilar ocupa o espaço que sobra e encolhe à medida que a lista cresce; o botão
        // de sair fica sempre no fundo do ecrã.
        IlustracaoFlexivel(R.drawable.ilustracao_espera, tamanho = 168.dp)
        BotaoDeSair(stringResource(R.string.sair_da_sala), aoSair)
    }
}

/** O jogo está a decorrer e este jogador ainda não tem ronda para jogar. */
@Composable
fun EcraEspera(estado: EstadoJogo.AEsperaDeRonda, aoSair: () -> Unit) {
    ColunaDoEcra(centrada = true) {
        FaixaDeLigacao(estado.sala.religacao)
        IlustracaoFlexivel(R.drawable.ilustracao_espera, tamanho = 140.dp, ocupaOQueSobra = false)
        Titulo(stringResource(R.string.espera_titulo), estilo = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.espera_texto), style = MaterialTheme.typography.bodyLarge)
        Jogadores(estado.sala.jogadores, estado.sala.sessao.nome)
        BotaoDeSair(stringResource(R.string.sair_do_jogo), aoSair)
    }
}

/** Ecrã final: a classificação e um botão que sai de forma limpa. */
@Composable
fun EcraPodio(estado: EstadoJogo.Podio, aoSair: () -> Unit) {
    ColunaDoEcra(centrada = true) {
        // O pódio de astros por cima do título: com muitos jogadores, encolhe ou sai.
        IlustracaoFlexivel(R.drawable.ilustracao_podio, tamanho = 160.dp, cor = MaterialTheme.colorScheme.onSurfaceVariant, ocupaOQueSobra = false)
        Titulo(stringResource(if (estado.origem == OrigemDoPodio.SALA_JA_TERMINADA) R.string.podio_sessao_terminada else R.string.podio_titulo))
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
        // Só quando o jogo acabou com este jogador ligado se sabe quem ele é na lista. Numa lista
        // recuperada por HTTP faltam os que já saíram (ele incluído, se a ligação caiu): os lugares
        // podem não ser os verdadeiros, e um nome igual ao dele seria de outra pessoa.
        val meuNome = if (estado.origem == OrigemDoPodio.FIM_DO_JOGO) estado.nome else null
        // O lugar deste jogador, numa coroa de louros, quando se sabe ao certo qual é (ver `lugarDe`).
        val meuLugar = meuNome?.let { estado.classificacao.lugarDe(it) }
        if (meuLugar != null) LugarDoJogador(meuLugar)
        if (!terminadaEVazia) {
            // Só a lista do fim do jogo está completa: as outras mostram-se sem lugares.
            Classificacao(estado.classificacao, meuNome = meuNome, comLugares = estado.origem == OrigemDoPodio.FIM_DO_JOGO)
        }
        BotaoPrincipal(stringResource(R.string.podio_voltar), aoSair)
    }
}

/** O lugar em que este jogador ficou, dentro de uma coroa de louros. */
@Composable
private fun LugarDoJogador(lugar: Int) {
    val descricao = stringResource(R.string.podio_teu_lugar_descricao, lugar)
    Column(
        // O leitor de ecrã lê uma frase («Ficaste em 2.º lugar.») em vez de dois bocados soltos.
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = descricao },
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.aparecerACrescer()) {
            Image(
                painter = painterResource(R.drawable.louros),
                contentDescription = null,
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                modifier = Modifier.size(112.dp),
            )
            // O número cabe sempre dentro da coroa: se for comprido (ou a letra do telemóvel grande), encolhe.
            Text(
                text = stringResource(R.string.classificacao_lugar, lugar),
                style = EstiloDeNumero,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 28.sp, stepSize = 1.sp),
                textAlign = TextAlign.Center,
                modifier = Modifier.width(54.dp).padding(bottom = 6.dp),
            )
        }
        Text(stringResource(R.string.podio_teu_lugar), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
