package pt.ipt.aperturequiz.ui.ecras

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.jogo.Aviso
import pt.ipt.aperturequiz.modelo.Nivel
import pt.ipt.aperturequiz.ui.EstadoDosNiveis
import pt.ipt.aperturequiz.ui.FormularioDeEntrada
import pt.ipt.aperturequiz.ui.ModoDeEntrada
import pt.ipt.aperturequiz.ui.SoCodigoDeSala
import pt.ipt.aperturequiz.ui.TAMANHO_MAXIMO_DO_CODIGO_DE_CRIACAO
import pt.ipt.aperturequiz.ui.TAMANHO_MAXIMO_DO_NOME
import pt.ipt.aperturequiz.ui.componentes.ALTURA_DE_TOQUE
import pt.ipt.aperturequiz.ui.componentes.Astro
import pt.ipt.aperturequiz.ui.componentes.BotaoPrincipal
import pt.ipt.aperturequiz.ui.componentes.BotaoSecundario
import pt.ipt.aperturequiz.ui.componentes.Cabecalho
import pt.ipt.aperturequiz.ui.componentes.CaixaDeVisto
import pt.ipt.aperturequiz.ui.componentes.CampoDeTexto
import pt.ipt.aperturequiz.ui.componentes.ColunaDoEcra
import pt.ipt.aperturequiz.ui.componentes.Icone
import pt.ipt.aperturequiz.ui.componentes.Ilustracao
import pt.ipt.aperturequiz.ui.componentes.Interruptor
import pt.ipt.aperturequiz.ui.componentes.Moldura
import pt.ipt.aperturequiz.ui.componentes.OrnamentoDaMoldura
import pt.ipt.aperturequiz.ui.componentes.RodaDeEspera
import pt.ipt.aperturequiz.ui.componentes.Seletor
import pt.ipt.aperturequiz.ui.componentes.Titulo
import pt.ipt.aperturequiz.ui.componentes.TomDaMoldura
import pt.ipt.aperturequiz.ui.tema.LetraDeCodigo
import pt.ipt.aperturequiz.ui.tema.ZERO_CORTADO
import pt.ipt.aperturequiz.ui.tema.comAlgarismosLegiveis
import pt.ipt.aperturequiz.ui.textoDoAviso

/**
 * Ecrã inicial: o nome do jogador e, à escolha, o código de uma sala que já existe ou a criação de
 * uma sala de teste a partir de um nível. Não há escolha de modo de jogo: as salas criadas aqui são
 * sempre de teste, como diz o enunciado.
 */
@Composable
fun EcraInicial(
    formulario: FormularioDeEntrada,
    aviso: Aviso?,
    niveis: EstadoDosNiveis,
    somLigado: Boolean?,
    aoAlternarSom: () -> Unit,
    aoEscolherModo: (ModoDeEntrada) -> Unit,
    aoEscolherNivel: (idDoNivel: String) -> Unit,
    aoCarregarNiveis: () -> Unit,
    aoEntrar: () -> Unit,
    aoCriar: () -> Unit,
    aoDispensarAviso: () -> Unit,
) {
    ColunaDoEcra {
        Titulo(stringResource(R.string.app_name), estilo = MaterialTheme.typography.headlineLarge)

        if (aviso != null) CartaoDeAviso(textoDoAviso(aviso), aoDispensarAviso)

        CampoDeTexto(
            estado = formulario.nome,
            rotulo = stringResource(R.string.inicio_nome),
            ajuda = stringResource(R.string.inicio_nome_ajuda),
            transformacao = InputTransformation.maxLength(TAMANHO_MAXIMO_DO_NOME),
            teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )

        // As duas metades têm sempre a mesma altura: a da mais alta (com a letra do telemóvel grande,
        // um dos textos parte-se em duas linhas e o outro não).
        Seletor(
            alternativas = listOf(
                ModoDeEntrada.COM_CODIGO to stringResource(R.string.inicio_modo_entrar),
                ModoDeEntrada.CRIAR_SALA to stringResource(R.string.inicio_modo_criar),
            ),
            escolhida = formulario.modo,
            aoEscolher = aoEscolherModo,
        )

        when (formulario.modo) {
            ModoDeEntrada.COM_CODIGO -> EntrarComCodigo(formulario, aoEntrar)
            ModoDeEntrada.CRIAR_SALA -> {
                Text(stringResource(R.string.inicio_criar_explicacao), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                CriarSala(formulario, niveis, aoEscolherNivel, aoCarregarNiveis, aoCriar)
            }
        }

        InterruptorDeSom(somLigado, aoAlternarSom)

        // Por baixo do que interessa, onde sobra espaço: um observatório, a dar o tom.
        if (formulario.modo == ModoDeEntrada.COM_CODIGO) Ilustracao(R.drawable.ilustracao_entrada, modifier = Modifier.padding(top = 8.dp), tamanho = 200.dp)
    }
}

/**
 * Liga ou desliga o som da aplicação (efeitos e música). A escolha fica guardada no telemóvel. Numa
 * sala de aula com trinta telemóveis, o som tem de se poder desligar antes de entrar.
 *
 * `escolha` vale `null` no primeiro instante, enquanto a escolha guardada ainda não foi lida: o
 * interruptor já ocupa o seu lugar (para o resto do ecrã não saltar quando ele aparece), mas ainda
 * não se vê nem se pode tocar.
 */
@Composable
private fun InterruptorDeSom(escolha: Boolean?, aoAlternar: () -> Unit) {
    val jaSeSabe = escolha != null
    val ligado = escolha ?: true
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ALTURA_DE_TOQUE)
            .alpha(if (jaSeSabe) 1f else 0f)
            .clip(MaterialTheme.shapes.medium)
            // O bloco inteiro é o interruptor, com a explicação incluída: o leitor de ecrã lê tudo
            // de uma vez («Som. Com o telemóvel em silêncio… Interruptor, ligado»).
            .then(if (jaSeSabe) Modifier.toggleable(value = ligado, onValueChange = { aoAlternar() }, role = Role.Switch) else Modifier.clearAndSetSemantics { })
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.som_titulo).comAlgarismosLegiveis(), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            // Nas pontas, o altifalante calado e o altifalante a soar: diz-se de que é o interruptor.
            Interruptor(ligado, imagemDesligado = R.drawable.icone_sem_som, imagemLigado = R.drawable.icone_som)
        }
        // A explicação fica por baixo, a toda a largura: ao lado do interruptor, com a letra do
        // telemóvel grande, ficava espremida numa coluna estreita.
        Text(stringResource(R.string.som_ajuda), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** O motivo por que se voltou a este ecrã, com um botão para o fechar. */
@Composable
private fun CartaoDeAviso(texto: String, aoFechar: () -> Unit) {
    // O botão fica por baixo do texto, e não ao lado: com a letra do telemóvel grande, ao lado
    // ficava com metade da largura e espremia a mensagem.
    Moldura(
        tom = TomDaMoldura.AVISO,
        ornamento = OrnamentoDaMoldura.ESTRELAS,
        margens = PaddingValues(start = 16.dp, top = 14.dp, end = 6.dp, bottom = 4.dp),
        espacamento = 0.dp,
        alinhamento = Alignment.End,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(end = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icone(R.drawable.icone_aviso, cor = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 2.dp))
            Text(
                text = texto,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onErrorContainer,
                // Lido logo pelo leitor de ecrã: é a razão de se estar outra vez aqui.
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }
        TextButton(
            onClick = aoFechar,
            // Dentro do aviso, o botão usa a cor do texto do aviso: o âmbar dos outros botões de
            // texto não tem contraste que chegue sobre este fundo.
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer),
            modifier = Modifier.heightIn(min = ALTURA_DE_TOQUE),
        ) {
            Text(stringResource(R.string.fechar_aviso))
        }
    }
}

@Composable
private fun EntrarComCodigo(formulario: FormularioDeEntrada, aoEntrar: () -> Unit) {
    CampoDeTexto(
        estado = formulario.codigoDaSala,
        rotulo = stringResource(R.string.inicio_codigo),
        ajuda = stringResource(R.string.inicio_codigo_ajuda),
        // O código escreve-se com a letra em que aparece no lobby: largura fixa e zero cortado.
        estiloDoTexto = EstiloDoCodigo,
        transformacao = SoCodigoDeSala,
        teclado = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Go,
        ),
        // A tecla de ação do teclado faz o mesmo que o botão.
        aoAcaoDoTeclado = { aoEntrar() },
    )
    BotaoPrincipal(stringResource(R.string.inicio_entrar), aoEntrar, ativo = formulario.podeEntrar)
}

/** O código da sala enquanto se escreve: a mesma letra de largura fixa do lobby, mais pequena. */
private val EstiloDoCodigo = TextStyle(fontFamily = LetraDeCodigo, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 32.sp, letterSpacing = 4.sp, fontFeatureSettings = ZERO_CORTADO)

@Composable
private fun CriarSala(
    formulario: FormularioDeEntrada,
    niveis: EstadoDosNiveis,
    aoEscolherNivel: (String) -> Unit,
    aoCarregarNiveis: () -> Unit,
    aoCriar: () -> Unit,
) {
    Cabecalho(stringResource(R.string.inicio_nivel))
    when (niveis) {
        EstadoDosNiveis.PorCarregar, EstadoDosNiveis.ACarregar ->
            Row(
                // O leitor de ecrã lê a roda e o texto como uma coisa só.
                modifier = Modifier.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RodaDeEspera(tamanho = 32.dp)
                Text(stringResource(R.string.inicio_niveis_a_carregar), style = MaterialTheme.typography.bodyLarge)
            }
        is EstadoDosNiveis.Falhou -> {
            Text(
                text = stringResource(if (niveis.semLigacao) R.string.inicio_niveis_sem_ligacao else R.string.inicio_niveis_falhou),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
            )
            // Não se repete sozinho: só quando o jogador pede.
            BotaoSecundario(stringResource(R.string.inicio_tentar_de_novo), aoCarregarNiveis)
        }
        is EstadoDosNiveis.Carregados ->
            if (niveis.niveis.isEmpty()) {
                Text(stringResource(R.string.inicio_niveis_vazio), style = MaterialTheme.typography.bodyLarge)
                BotaoSecundario(stringResource(R.string.inicio_tentar_de_novo), aoCarregarNiveis)
            } else {
                Column(modifier = Modifier.selectableGroup()) {
                    niveis.niveis.forEach { nivel -> LinhaDeNivel(nivel, escolhido = nivel.id == formulario.idDoNivel, aoEscolher = { aoEscolherNivel(nivel.id) }) }
                }
            }
    }

    // De propósito sem `rememberSaveable`: se o ecrã for recriado, o código volta a ficar escondido.
    var codigoVisivel by remember { mutableStateOf(false) }
    // Campo de palavra-passe: mostra pontos, não deixa copiar o texto e o leitor de ecrã não o lê.
    // Escondido por omissão, porque é um código que não deve aparecer num ecrã projetado: nem a
    // última letra escrita se vê, a não ser que o jogador peça para o mostrar.
    CampoDeTexto(
        estado = formulario.codigoDeCriacao,
        rotulo = stringResource(R.string.inicio_codigo_de_criacao),
        ajuda = stringResource(R.string.inicio_codigo_de_criacao_ajuda),
        transformacao = InputTransformation.maxLength(TAMANHO_MAXIMO_DO_CODIGO_DE_CRIACAO),
        teclado = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        // A tecla de ação do teclado faz o mesmo que o botão.
        aoAcaoDoTeclado = { aoCriar() },
        ocultacao = if (codigoVisivel) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ALTURA_DE_TOQUE)
            // A linha inteira é o alvo de toque, não só o quadrado.
            .toggleable(value = codigoVisivel, onValueChange = { codigoVisivel = it }, role = Role.Checkbox),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CaixaDeVisto(codigoVisivel)
        Text(stringResource(R.string.inicio_mostrar_codigo), style = MaterialTheme.typography.bodyLarge)
    }
    BotaoPrincipal(stringResource(R.string.inicio_criar), aoCriar, ativo = formulario.podeCriar)
}

@Composable
private fun LinhaDeNivel(nivel: Nivel, escolhido: Boolean, aoEscolher: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ALTURA_DE_TOQUE)
            // A linha inteira é o alvo de toque, não só o círculo.
            .selectable(selected = escolhido, onClick = aoEscolher, role = Role.RadioButton),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // O nível escolhido é o astro aceso; os outros ficam por acender.
        Astro(aceso = escolhido)
        Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
            // Nome e descrição vêm do servidor: texto simples.
            Text(nivel.nome, style = MaterialTheme.typography.bodyLarge)
            val pormenores = listOfNotNull(
                nivel.rondas?.let { if (it == 1) stringResource(R.string.inicio_nivel_uma_ronda) else stringResource(R.string.inicio_nivel_rondas, it) },
                nivel.descricao,
            )
            if (pormenores.isNotEmpty()) {
                Text(pormenores.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
