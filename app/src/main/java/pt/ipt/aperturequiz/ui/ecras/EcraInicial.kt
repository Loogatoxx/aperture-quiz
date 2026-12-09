package pt.ipt.aperturequiz.ui.ecras

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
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
import pt.ipt.aperturequiz.ui.componentes.ColunaDoEcra
import pt.ipt.aperturequiz.ui.componentes.Icone
import pt.ipt.aperturequiz.ui.componentes.Ilustracao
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
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.semantics { heading() },
        )

        if (aviso != null) CartaoDeAviso(textoDoAviso(aviso), aoDispensarAviso)

        OutlinedTextField(
            state = formulario.nome,
            label = { Text(stringResource(R.string.inicio_nome)) },
            supportingText = { Text(stringResource(R.string.inicio_nome_ajuda)) },
            lineLimits = TextFieldLineLimits.SingleLine,
            inputTransformation = InputTransformation.maxLength(TAMANHO_MAXIMO_DO_NOME),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )

        // As duas metades têm sempre a mesma altura: a da mais alta (com a letra do telemóvel grande,
        // um dos textos parte-se em duas linhas e o outro não).
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            val modos = listOf(ModoDeEntrada.COM_CODIGO to R.string.inicio_modo_entrar, ModoDeEntrada.CRIAR_SALA to R.string.inicio_modo_criar)
            modos.forEachIndexed { indice, (modo, texto) ->
                SegmentedButton(
                    selected = formulario.modo == modo,
                    onClick = { aoEscolherModo(modo) },
                    shape = SegmentedButtonDefaults.itemShape(index = indice, count = modos.size, baseShape = MaterialTheme.shapes.medium),
                    // A escolha feita usa o destaque do tema (âmbar), como o resto do ecrã.
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier.heightIn(min = ALTURA_DE_TOQUE).fillMaxHeight(),
                ) {
                    Text(stringResource(texto))
                }
            }
        }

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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ALTURA_DE_TOQUE)
            .alpha(if (jaSeSabe) 1f else 0f)
            .clip(MaterialTheme.shapes.medium)
            // A linha inteira é o interruptor, com a explicação incluída: o leitor de ecrã lê tudo
            // de uma vez («Som. Com o telemóvel em silêncio… Interruptor, ligado»).
            .then(if (jaSeSabe) Modifier.toggleable(value = ligado, onValueChange = { aoAlternar() }, role = Role.Switch) else Modifier.clearAndSetSemantics { })
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icone(if (ligado) R.drawable.icone_som else R.drawable.icone_sem_som, cor = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.som_titulo), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.som_ajuda), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = ligado, onCheckedChange = null)
    }
}

/** O motivo por que se voltou a este ecrã, com um botão para o fechar. */
@Composable
private fun CartaoDeAviso(texto: String, aoFechar: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        // O botão fica por baixo do texto, e não ao lado: com a letra do telemóvel grande, ao lado
        // ficava com metade da largura e espremia a mensagem.
        Column(modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp, end = 4.dp), horizontalAlignment = Alignment.End) {
            Text(
                text = texto,
                style = MaterialTheme.typography.bodyLarge,
                // Lido logo pelo leitor de ecrã: é a razão de se estar outra vez aqui.
                modifier = Modifier.fillMaxWidth().padding(end = 12.dp).semantics { liveRegion = LiveRegionMode.Assertive },
            )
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
}

@Composable
private fun EntrarComCodigo(formulario: FormularioDeEntrada, aoEntrar: () -> Unit) {
    OutlinedTextField(
        state = formulario.codigoDaSala,
        label = { Text(stringResource(R.string.inicio_codigo)) },
        supportingText = { Text(stringResource(R.string.inicio_codigo_ajuda)) },
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.headlineSmall,
        inputTransformation = SoCodigoDeSala,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Go,
        ),
        // A tecla de ação do teclado faz o mesmo que o botão.
        onKeyboardAction = { aoEntrar() },
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        shape = MaterialTheme.shapes.medium,
        onClick = aoEntrar,
        enabled = formulario.podeEntrar,
        modifier = Modifier.fillMaxWidth().heightIn(min = ALTURA_DE_TOQUE),
    ) {
        Text(stringResource(R.string.inicio_entrar))
    }
}

@Composable
private fun CriarSala(
    formulario: FormularioDeEntrada,
    niveis: EstadoDosNiveis,
    aoEscolherNivel: (String) -> Unit,
    aoCarregarNiveis: () -> Unit,
    aoCriar: () -> Unit,
) {
    Text(
        text = stringResource(R.string.inicio_nivel),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() },
    )
    when (niveis) {
        EstadoDosNiveis.PorCarregar, EstadoDosNiveis.ACarregar ->
            Row(
                // O leitor de ecrã lê a roda e o texto como uma coisa só.
                modifier = Modifier.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator()
                Text(stringResource(R.string.inicio_niveis_a_carregar), style = MaterialTheme.typography.bodyLarge)
            }
        is EstadoDosNiveis.Falhou -> {
            Text(
                text = stringResource(if (niveis.semLigacao) R.string.inicio_niveis_sem_ligacao else R.string.inicio_niveis_falhou),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
            )
            // Não se repete sozinho: só quando o jogador pede.
            OutlinedButton(onClick = aoCarregarNiveis, shape = MaterialTheme.shapes.medium, modifier = Modifier.heightIn(min = ALTURA_DE_TOQUE)) {
                Text(stringResource(R.string.inicio_tentar_de_novo))
            }
        }
        is EstadoDosNiveis.Carregados ->
            if (niveis.niveis.isEmpty()) {
                Text(stringResource(R.string.inicio_niveis_vazio), style = MaterialTheme.typography.bodyLarge)
                OutlinedButton(onClick = aoCarregarNiveis, shape = MaterialTheme.shapes.medium, modifier = Modifier.heightIn(min = ALTURA_DE_TOQUE)) {
                    Text(stringResource(R.string.inicio_tentar_de_novo))
                }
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
    OutlinedSecureTextField(
        state = formulario.codigoDeCriacao,
        label = { Text(stringResource(R.string.inicio_codigo_de_criacao)) },
        supportingText = { Text(stringResource(R.string.inicio_codigo_de_criacao_ajuda)) },
        inputTransformation = InputTransformation.maxLength(TAMANHO_MAXIMO_DO_CODIGO_DE_CRIACAO),
        textObfuscationMode = if (codigoVisivel) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        // A tecla de ação do teclado faz o mesmo que o botão.
        onKeyboardAction = { aoCriar() },
        modifier = Modifier.fillMaxWidth(),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ALTURA_DE_TOQUE)
            // A linha inteira é o alvo de toque, não só o quadrado.
            .toggleable(value = codigoVisivel, onValueChange = { codigoVisivel = it }, role = Role.Checkbox),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = codigoVisivel, onCheckedChange = null)
        Text(stringResource(R.string.inicio_mostrar_codigo), style = MaterialTheme.typography.bodyLarge)
    }
    Button(
        shape = MaterialTheme.shapes.medium,
        onClick = aoCriar,
        enabled = formulario.podeCriar,
        modifier = Modifier.fillMaxWidth().heightIn(min = ALTURA_DE_TOQUE),
    ) {
        Text(stringResource(R.string.inicio_criar))
    }
}

@Composable
private fun LinhaDeNivel(nivel: Nivel, escolhido: Boolean, aoEscolher: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ALTURA_DE_TOQUE)
            // A linha inteira é o alvo de toque, não só o círculo.
            .selectable(selected = escolhido, onClick = aoEscolher, role = Role.RadioButton),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = escolhido, onClick = null)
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
