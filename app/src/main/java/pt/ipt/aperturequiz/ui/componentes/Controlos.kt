package pt.ipt.aperturequiz.ui.componentes

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.ui.tema.comAlgarismosLegiveis

/*
 * Os controlos da aplicação, vestidos como peças de um observatório: campos de texto que ganham os
 * cantos de um visor quando estão em foco (como o alvo do circuito), botões que são placas gravadas,
 * opções que acendem um astro, um interruptor em que o planeta do jogo desliza de uma ponta à outra.
 *
 * A estrutura é a de sempre (alvos de toque de 56 dp, uma ação principal por ecrã, tudo dito ao
 * leitor de ecrã); o que muda é a roupa. Os desenhos são imagens geradas, pintadas com a cor do tema.
 */

// ------------------------------------------------------------------------------------------
// Campo de texto
// ------------------------------------------------------------------------------------------

/** Lado do canto de visor que aparece em cada canto de um campo em foco. */
private val CANTO_DO_VISOR = 42.dp

/** Na imagem do visor, o traço do canto começa a esta fração do quadrante, a contar da margem. */
private const val MARGEM_DO_TRACO_NO_VISOR = 0.176f

/**
 * Um campo de texto de uma linha: o rótulo em versaletes por cima, a caixa, e uma ajuda por baixo.
 * Em foco, a caixa ganha os quatro cantos de um visor, que se fecham sobre ela: é a mesma imagem
 * que enquadra o alvo no circuito.
 *
 * Com `ocultacao` preenchido é um campo de segredo: mostra pontos em vez do texto, não deixa copiar
 * e o leitor de ecrã não lê o que lá está.
 */
@Composable
fun CampoDeTexto(
    estado: TextFieldState,
    rotulo: String,
    modifier: Modifier = Modifier,
    ajuda: String? = null,
    estiloDoTexto: TextStyle = MaterialTheme.typography.bodyLarge,
    transformacao: InputTransformation? = null,
    teclado: KeyboardOptions = KeyboardOptions.Default,
    aoAcaoDoTeclado: KeyboardActionHandler? = null,
    ocultacao: TextObfuscationMode? = null,
) {
    val cores = MaterialTheme.colorScheme
    val interacoes = remember { MutableInteractionSource() }
    val emFoco by interacoes.collectIsFocusedAsState()
    // De 0 (sem foco) a 1 (em foco): conduz a cor do contorno e a chegada dos cantos do visor.
    val foco by animateFloatAsState(if (emFoco) 1f else 0f, animationSpec = tween(durationMillis = 180), label = "foco")
    val visor = ImageBitmap.imageResource(R.drawable.visor)
    val tintaDoVisor = remember(cores.primary) { ColorFilter.tint(cores.primary) }

    // O rótulo e a ajuda fazem parte do campo: tocar-lhes também o põe em foco, e o leitor de ecrã
    // lê-os com ele («Nome, caixa de edição…»).
    val decorador = TextFieldDecorator { campo ->
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(rotulo.comAlgarismosLegiveis(), style = MaterialTheme.typography.labelLarge, color = lerp(cores.onSurfaceVariant, cores.primary, foco))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = ALTURA_DE_TOQUE)
                    .drawBehind {
                        val traco = 1.dp.toPx()
                        drawRect(cores.surfaceContainerLowest)
                        drawRect(lerp(cores.outline, cores.primary, foco), topLeft = Offset(traco / 2, traco / 2), size = Size(size.width - traco, size.height - traco), style = Stroke(traco))
                        if (foco > 0f) {
                            // Os cantos chegam de fora e param encostados à caixa, como um visor a focar.
                            val lado = CANTO_DO_VISOR.toPx()
                            val encosto = lado * MARGEM_DO_TRACO_NO_VISOR + 3.dp.toPx()
                            val caminho = (1f - foco) * 6.dp.toPx()
                            cantos(size, lado, paraFora = encosto + caminho) { canto -> quadrante(visor, canto, lado, tintaDoVisor, alfa = foco) }
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                campo()
            }
            if (ajuda != null) Text(ajuda, style = MaterialTheme.typography.bodySmall, color = cores.onSurfaceVariant)
        }
    }
    val estilo = estiloDoTexto.copy(color = cores.onSurface)
    val cursor = SolidColor(cores.primary)
    if (ocultacao == null) {
        BasicTextField(
            state = estado,
            modifier = modifier.fillMaxWidth(),
            inputTransformation = transformacao,
            textStyle = estilo,
            keyboardOptions = teclado,
            onKeyboardAction = aoAcaoDoTeclado,
            lineLimits = TextFieldLineLimits.SingleLine,
            interactionSource = interacoes,
            cursorBrush = cursor,
            decorator = decorador,
        )
    } else {
        BasicSecureTextField(
            state = estado,
            modifier = modifier.fillMaxWidth(),
            inputTransformation = transformacao,
            textStyle = estilo,
            keyboardOptions = teclado,
            onKeyboardAction = aoAcaoDoTeclado,
            interactionSource = interacoes,
            cursorBrush = cursor,
            decorator = decorador,
            textObfuscationMode = ocultacao,
        )
    }
}

// ------------------------------------------------------------------------------------------
// Botões
// ------------------------------------------------------------------------------------------

/**
 * O botão da ação principal de um ecrã: uma placa gravada, cheia com o destaque do tema, com um
 * filete por dentro e uma estrela de cada lado do texto. Inativo, perde a cor, as estrelas e o
 * filete passa a tracejado: vê-se que ainda não se pode usar, mas o texto continua legível.
 */
@Composable
fun BotaoPrincipal(texto: String, aoClicar: () -> Unit, modifier: Modifier = Modifier, ativo: Boolean = true) {
    val cores = MaterialTheme.colorScheme
    val interacoes = remember { MutableInteractionSource() }
    val premido by interacoes.collectIsPressedAsState()
    val escala by animateFloatAsState(if (premido) 0.98f else 1f, animationSpec = tween(durationMillis = 90), label = "premido")
    val corDoFilete = if (ativo) cores.onPrimary.copy(alpha = 0.55f) else cores.outline
    Button(
        onClick = aoClicar,
        enabled = ativo,
        shape = FormaDePlaca,
        interactionSource = interacoes,
        colors = ButtonDefaults.buttonColors(
            containerColor = cores.primary,
            contentColor = cores.onPrimary,
            disabledContainerColor = cores.surfaceContainerHigh,
            disabledContentColor = cores.onSurfaceVariant,
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.fillMaxWidth().heightIn(min = ALTURA_DE_TOQUE).graphicsLayer { scaleX = escala; scaleY = escala },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ALTURA_DE_TOQUE)
                .drawBehind {
                    // O filete interior segue a forma da placa, um pouco para dentro.
                    val folga = 4.dp.toPx()
                    val contorno = FormaDePlaca.createOutline(Size(size.width - 2 * folga, size.height - 2 * folga), layoutDirection, this)
                    val tracejado = if (ativo) null else PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                    translate(folga, folga) { drawOutline(contorno, corDoFilete, style = Stroke(width = 1.dp.toPx(), pathEffect = tracejado)) }
                },
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (ativo) Icone(R.drawable.estrela, tamanho = 12.dp)
                Text(texto.comAlgarismosLegiveis(), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
                if (ativo) Icone(R.drawable.estrela, tamanho = 12.dp)
            }
        }
    }
}

/** Um botão para uma ação que não é a principal: a mesma placa, só com o contorno. */
@Composable
fun BotaoSecundario(texto: String, aoClicar: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = aoClicar,
        shape = FormaDePlaca,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
        modifier = modifier.heightIn(min = ALTURA_DE_TOQUE),
    ) {
        Text(texto.comAlgarismosLegiveis(), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

// ------------------------------------------------------------------------------------------
// Opção de resposta
// ------------------------------------------------------------------------------------------

/**
 * Uma opção de uma pergunta de escolha múltipla: uma etiqueta de papel com um astro por acender à
 * esquerda. A opção escolhida enche-se com o destaque do tema e o astro acende: é assim que se vê
 * qual foi, mesmo depois de todas ficarem bloqueadas.
 *
 * O texto vem do servidor e é mostrado tal e qual, como texto simples.
 */
@Composable
fun OpcaoDeResposta(texto: String, escolhida: Boolean, ativa: Boolean, aoEscolher: () -> Unit, modifier: Modifier = Modifier, descricaoDaEscolha: String? = null) {
    val cores = MaterialTheme.colorScheme
    val forma = RoundedCornerShape(4.dp)
    Surface(
        onClick = aoEscolher,
        enabled = ativa && !escolhida,
        shape = forma,
        color = if (escolhida) cores.primary else cores.surfaceContainerLowest,
        // Bloqueadas, as outras opções continuam legíveis: o jogador pode querer relê-las.
        contentColor = when {
            escolhida -> cores.onPrimary
            ativa -> cores.onSurface
            else -> cores.onSurfaceVariant
        },
        border = if (escolhida) null else BorderStroke(1.dp, if (ativa) cores.outline else cores.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ALTURA_DE_TOQUE)
            // Ao leitor de ecrã diz-se que é um botão e, na escolhida, por palavras o que a cor diz aos olhos.
            .semantics {
                role = Role.Button
                if (escolhida && descricaoDaEscolha != null) stateDescription = descricaoDaEscolha
            },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Astro(aceso = escolhida, tenue = !ativa && !escolhida)
            Text(texto, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        }
    }
}

/** Quanto o sol roda ao acender: um oitavo de volta, o intervalo entre dois raios iguais. */
private const val VOLTA_DO_SOL_AO_ACENDER = 45f

/**
 * O sol que marca uma escolha: apagado (cor de estanho) ou aceso (ouro). São duas imagens geradas,
 * a cores, com o mesmo desenho: ao acender, a acesa aparece por cima da apagada enquanto o sol dá
 * um ressalto e roda um oitavo de volta (como os raios são iguais de oito em oito, acaba com o
 * mesmo aspeto com que começou). `tenue` é para as opções que já não se podem escolher.
 *
 * Ao contrário dos ícones, os sóis não são pintados com a cor do tema: as cores fazem parte do
 * desenho e funcionam nos dois temas (decisão n.º 60).
 */
@Composable
fun Astro(aceso: Boolean, modifier: Modifier = Modifier, tenue: Boolean = false, tamanho: Dp = 30.dp) {
    val reduzidas = LocalAnimacoesReduzidas.current
    val luz by animateFloatAsState(if (aceso) 1f else 0f, animationSpec = if (reduzidas) snap() else tween(durationMillis = 320), label = "sol")
    // O ressalto só quando o sol se acende diante do jogador, não quando o ecrã já abre com ele aceso.
    val impulso = remember { Animatable(1f) }
    var estavaAceso by remember { mutableStateOf(aceso) }
    LaunchedEffect(aceso) {
        if (aceso && !estavaAceso && !reduzidas) {
            impulso.snapTo(0.6f)
            impulso.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow))
        }
        estavaAceso = aceso
    }
    Box(modifier = modifier.size(tamanho).graphicsLayer { alpha = if (tenue) 0.55f else 1f }) {
        Image(
            painter = painterResource(R.drawable.sol_apagado),
            contentDescription = null,
            modifier = Modifier.matchParentSize().graphicsLayer { alpha = 1f - luz },
        )
        Image(
            painter = painterResource(R.drawable.sol_aceso),
            contentDescription = null,
            modifier = Modifier.matchParentSize().graphicsLayer {
                alpha = luz
                scaleX = impulso.value
                scaleY = impulso.value
                rotationZ = luz * VOLTA_DO_SOL_AO_ACENDER
            },
        )
    }
}

// ------------------------------------------------------------------------------------------
// Seletor de duas escolhas
// ------------------------------------------------------------------------------------------

/**
 * Escolha entre poucas alternativas lado a lado (as duas maneiras de entrar, no ecrã inicial). A
 * escolhida fica com o fundo do destaque, a letra mais carregada e um traço grosso por baixo.
 * As partes têm sempre a mesma altura: a da mais alta.
 */
@Composable
fun <T> Seletor(alternativas: List<Pair<T, String>>, escolhida: T, aoEscolher: (T) -> Unit, modifier: Modifier = Modifier) {
    val cores = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .selectableGroup()
            .background(cores.surfaceContainerLowest)
            .drawBehind {
                val traco = 1.dp.toPx()
                drawRect(cores.outline, topLeft = Offset(traco / 2, traco / 2), size = Size(size.width - traco, size.height - traco), style = Stroke(traco))
            },
    ) {
        alternativas.forEach { (valor, texto) ->
            val eEsta = valor == escolhida
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = ALTURA_DE_TOQUE)
                    .selectable(selected = eEsta, onClick = { aoEscolher(valor) }, role = Role.RadioButton)
                    .drawBehind {
                        if (eEsta) {
                            val traco = 1.dp.toPx()
                            val grosso = 3.dp.toPx()
                            drawRect(cores.primaryContainer, topLeft = Offset(traco, traco), size = Size(size.width - 2 * traco, size.height - 2 * traco))
                            drawRect(cores.primary, topLeft = Offset(traco, size.height - traco - grosso), size = Size(size.width - 2 * traco, grosso))
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    texto.comAlgarismosLegiveis(),
                    // Um ponto abaixo dos botões: as versaletes são largas e cada metade é estreita.
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, letterSpacing = 0.3.sp),
                    fontWeight = if (eEsta) FontWeight.Bold else FontWeight.Medium,
                    color = if (eEsta) cores.onPrimaryContainer else cores.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// ------------------------------------------------------------------------------------------
// Interruptor e caixa de visto
// ------------------------------------------------------------------------------------------

private val LARGURA_DO_INTERRUPTOR = 96.dp
private val ALTURA_DO_INTERRUPTOR = 32.dp
private val LADO_DA_PONTA_DO_INTERRUPTOR = 20.dp
private val LADO_DO_PLANETA = 28.dp

/**
 * O desenho de um interruptor: uma órbita com uma imagem em cada ponta (a do estado desligado e a
 * do ligado) e o planeta do jogo, que desliza de uma para a outra. Ligado, a órbita e o planeta
 * ganham o destaque do tema. As imagens das pontas dizem de que é o interruptor: no do som, o
 * altifalante calado e o altifalante a soar.
 *
 * É só o desenho. Quem o usa põe o toque e o que o leitor de ecrã lê na linha inteira onde ele
 * está (ver `Modifier.toggleable`).
 */
@Composable
fun Interruptor(ligado: Boolean, @DrawableRes imagemDesligado: Int, @DrawableRes imagemLigado: Int, modifier: Modifier = Modifier) {
    val cores = MaterialTheme.colorScheme
    // De 0 (desligado, junto da primeira imagem) a 1 (ligado, junto da segunda).
    // Um pouco mais longa do que um simples deslizar, para se ver o planeta a rolar.
    val posicao by animateFloatAsState(if (ligado) 1f else 0f, animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing), label = "interruptor")
    val pontaDesligado = ImageBitmap.imageResource(imagemDesligado)
    val pontaLigado = ImageBitmap.imageResource(imagemLigado)
    val planeta = ImageBitmap.imageResource(R.drawable.esfera)
    val buraco = remember { Path() }
    Box(
        modifier = modifier
            .width(LARGURA_DO_INTERRUPTOR)
            .height(ALTURA_DO_INTERRUPTOR)
            .drawBehind {
                val ponta = LADO_DA_PONTA_DO_INTERRUPTOR.toPx()
                val ladoDoPlaneta = LADO_DO_PLANETA.toPx()
                val meio = size.height / 2
                val inicio = ponta + 4.dp.toPx()
                val fim = size.width - ponta - 4.dp.toPx()
                // A ponta que corresponde ao estado atual fica bem visível; a outra, apagada.
                imagem(pontaDesligado, Offset(0f, meio - ponta / 2), ponta, ColorFilter.tint(lerp(cores.onSurface, cores.outlineVariant, posicao)))
                imagem(pontaLigado, Offset(size.width - ponta, meio - ponta / 2), ponta, ColorFilter.tint(lerp(cores.outlineVariant, cores.primary, posicao)))
                // O planeta rola pela órbita de uma ponta à outra; a órbita para antes de lhe tocar.
                val percurso = (fim - inicio - ladoDoPlaneta).coerceAtLeast(0f)
                val centro = Offset(inicio + ladoDoPlaneta / 2 + percurso * posicao, meio)
                foraDoPlaneta(buraco, centro, ladoDoPlaneta / 2 + 2.dp.toPx()) {
                    drawLine(lerp(cores.outline, cores.primary, posicao), Offset(inicio, meio), Offset(fim, meio), strokeWidth = 2.dp.toPx())
                }
                planetaARolar(planeta, centro, ladoDoPlaneta, grausARolar(posicao, percurso, ladoDoPlaneta), ColorFilter.tint(lerp(cores.onSurfaceVariant, cores.primary, posicao)))
            },
    )
}

/**
 * O desenho de uma caixa de visto: um pequeno quadro, com um visto feito à pena quando está
 * marcada. Como no interruptor, o toque e a leitura ficam na linha inteira.
 */
@Composable
fun CaixaDeVisto(marcada: Boolean, modifier: Modifier = Modifier) {
    val cores = MaterialTheme.colorScheme
    val visto = ImageBitmap.imageResource(R.drawable.visto)
    val presenca by animateFloatAsState(if (marcada) 1f else 0f, animationSpec = tween(durationMillis = 120), label = "visto")
    Box(
        modifier = modifier.size(26.dp).drawBehind {
            val traco = 1.5.dp.toPx()
            drawRect(cores.surfaceContainerLowest)
            drawRect(lerp(cores.outline, cores.primary, presenca), topLeft = Offset(traco / 2, traco / 2), size = Size(size.width - traco, size.height - traco), style = Stroke(traco))
            if (presenca > 0f) {
                val lado = size.minDimension * 0.78f
                imagem(visto, Offset((size.width - lado) / 2, (size.height - lado) / 2), lado, ColorFilter.tint(cores.primary), alfa = presenca)
            }
        },
    )
}
