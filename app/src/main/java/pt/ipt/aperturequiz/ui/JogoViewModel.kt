package pt.ipt.aperturequiz.ui

import android.content.res.Resources
import android.os.SystemClock
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.then
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import okhttp3.HttpUrl
import pt.ipt.aperturequiz.jogo.Aviso
import pt.ipt.aperturequiz.jogo.AvisoBreve
import pt.ipt.aperturequiz.jogo.DiretorDeSom
import pt.ipt.aperturequiz.jogo.EstadoJogo
import pt.ipt.aperturequiz.jogo.Evento
import pt.ipt.aperturequiz.jogo.MotorJogo
import pt.ipt.aperturequiz.jogo.SalaCriada
import pt.ipt.aperturequiz.jogo.aMeioDoJogo
import pt.ipt.aperturequiz.jogo.depoisDe
import pt.ipt.aperturequiz.jogo.eEsta
import pt.ipt.aperturequiz.jogo.salaAcabadaDeCriar
import pt.ipt.aperturequiz.jogo.salaAtual
import pt.ipt.aperturequiz.jogo.salaCriadaDeixada
import pt.ipt.aperturequiz.jogo.circuito.FonteDeInclinacao
import pt.ipt.aperturequiz.jogo.circuito.QuadroDoCircuito
import pt.ipt.aperturequiz.jogo.circuito.SimuladorDoCircuito
import pt.ipt.aperturequiz.modelo.Nivel
import pt.ipt.aperturequiz.rede.ApiQuiz
import pt.ipt.aperturequiz.rede.FalhaHttp
import pt.ipt.aperturequiz.rede.LigacaoJogo
import pt.ipt.aperturequiz.rede.PedidosQuiz
import pt.ipt.aperturequiz.rede.Resultado
import pt.ipt.aperturequiz.rede.Servidor
import pt.ipt.aperturequiz.ui.componentes.PecasDoCircuito
import pt.ipt.aperturequiz.ui.componentes.carregarPecasDoCircuito
import pt.ipt.aperturequiz.ui.som.AcontecimentoDeSom
import pt.ipt.aperturequiz.ui.som.SomDoTelemovel

/**
 * O que o jogador escreveu e escolheu no ecrã inicial. Vive no ViewModel, para não se perder quando
 * uma entrada falha e se volta a esse ecrã. O código de criação nunca é guardado fora da memória.
 */
class FormularioDeEntrada {
    val nome = TextFieldState()
    val codigoDaSala = TextFieldState()
    val codigoDeCriacao = TextFieldState()
    var modo by mutableStateOf(ModoDeEntrada.COM_CODIGO)
    var idDoNivel by mutableStateOf<String?>(null)

    /** O nome não pode ser vazio nem ter só espaços (regra do enunciado). */
    val podeEntrar: Boolean get() = nome.text.isNotBlank() && codigoDaSala.text.length == TAMANHO_DO_CODIGO
    val podeCriar: Boolean get() = nome.text.isNotBlank() && idDoNivel != null
}

/** A lista de níveis para criar uma sala de teste, e em que ponto está o pedido dela. */
sealed interface EstadoDosNiveis {
    data object PorCarregar : EstadoDosNiveis
    data object ACarregar : EstadoDosNiveis
    data class Carregados(val niveis: List<Nivel>) : EstadoDosNiveis
    data class Falhou(val semLigacao: Boolean) : EstadoDosNiveis
}

/** De que maneira o jogador quer entrar: numa sala que já existe, ou numa que cria agora. */
enum class ModoDeEntrada { COM_CODIGO, CRIAR_SALA }

/** Os nomes com que se guarda o que sobrevive ao fecho da aplicação pelo Android. */
private const val CHAVE_NOME = "nome"
private const val CHAVE_CODIGO = "codigo"
private const val CHAVE_NA_SALA = "naSala"
private const val CHAVE_SALA_CRIADA = "salaCriada"
private const val CHAVE_SALA_CRIADA_EM = "salaCriadaEm"

/** Tamanho do código de uma sala. */
const val TAMANHO_DO_CODIGO: Int = 5

/** Tamanho máximo do nome, para caber nas listas sem partir a linha. */
const val TAMANHO_MAXIMO_DO_NOME: Int = 24

/** Tamanho máximo do código de criação: muito acima de qualquer código real, só para haver um limite. */
const val TAMANHO_MAXIMO_DO_CODIGO_DE_CRIACAO: Int = 64

/**
 * Deixa passar só letras sem acentos e algarismos, e põe as letras em maiúsculas. Tudo o resto
 * (espaços, hífenes) é tirado à medida que se escreve.
 *
 * É uma «transformação de entrada» do campo de texto, e não uma correção feita depois, porque só
 * assim o teclado do telemóvel fica a par do que foi aceite; corrigir depois baralhava-o e
 * perdiam-se letras. As trocas fazem-se carácter a carácter, do fim para o princípio, para o cursor
 * ficar onde o jogador o tinha.
 */
private object SoLetrasEAlgarismos : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        for (posicao in length - 1 downTo 0) {
            val escrito = charAt(posicao)
            val maiuscula = escrito.uppercaseChar()
            when {
                maiuscula !in 'A'..'Z' && maiuscula !in '0'..'9' -> replace(posicao, posicao + 1, "")
                maiuscula != escrito -> replace(posicao, posicao + 1, maiuscula.toString())
            }
        }
    }
}

/**
 * O que se pode escrever no campo do código da sala: letras e algarismos, em maiúsculas, até cinco.
 * Com os cinco já escritos, o que se tente acrescentar é recusado (não empurra nada para fora).
 */
val SoCodigoDeSala: InputTransformation = SoLetrasEAlgarismos.then(InputTransformation.maxLength(TAMANHO_DO_CODIGO))

/**
 * Liga os ecrãs ao jogo. Um ViewModel sobrevive às recriações do ecrã (mudar para o tema escuro,
 * por exemplo), por isso é aqui que vivem a ligação ao servidor e o estado da partida: se vivessem
 * no ecrã, cada recriação fechava a ligação, e quem perde a ligação perde os pontos.
 */
class JogoViewModel(
    endereco: HttpUrl,
    acelerometro: FonteDeInclinacao,
    recursos: Resources,
    private val som: SomDoTelemovel,
    /**
     * O pouco que o Android guarda se fechar a aplicação para libertar memória (acontece nos
     * telemóveis com menos memória, quando se atende uma chamada a meio do jogo): o nome, o código
     * da sala, se o jogador lá estava dentro e qual foi a última sala que criou, e quando (para
     * continuar a ser ele quem a pode começar). O código de criação nunca é guardado.
     */
    private val guardado: SavedStateHandle,
) : ViewModel() {
    // Se a aplicação foi fechada pelo Android com o jogador numa sala, volta a abrir no início, com
    // o nome e o código já escritos e a explicação do que aconteceu.
    private val foiFechadaNaSala = guardado.get<Boolean>(CHAVE_NA_SALA) == true

    private val cliente = Servidor.novoCliente()
    private val pedidos: PedidosQuiz = ApiQuiz(cliente, endereco)

    // O jogo trabalha fora da thread principal; os ecrãs só leem o estado que ele publica.
    private val foraDaPrincipal = viewModelScope + Dispatchers.Default

    // A simulação do Circuito de Energia. Os eventos dela entram na fila do motor como os outros.
    private val circuito = SimuladorDoCircuito(
        ambito = foraDaPrincipal,
        fonte = acelerometro,
        relogio = SystemClock::elapsedRealtime,
        horaDoSistema = System::currentTimeMillis,
        entregar = { evento -> motor.enviar(evento) },
    )

    private val motor: MotorJogo = MotorJogo(
        ambito = foraDaPrincipal,
        pedidos = pedidos,
        abrirLigacao = { codigo -> LigacaoJogo(cliente, codigo, endereco) },
        relogio = SystemClock::elapsedRealtime,
        circuito = circuito,
        estadoInicial = EstadoJogo.Inicio(if (foiFechadaNaSala) Aviso.AplicacaoReaberta else null),
    )

    /** O circuito em curso, quadro a quadro, para a arena o desenhar. */
    val quadrosDoCircuito: StateFlow<QuadroDoCircuito?> = circuito.quadro

    /** `false` num telemóvel sem acelerómetro, onde o circuito não se pode jogar. */
    val temAcelerometro: Boolean = acelerometro.disponivel

    /**
     * As imagens da arena do circuito. Abrem-se uma só vez, em segundo plano, logo que a aplicação
     * arranca: quando a primeira ronda de circuito começar já estão prontas, e o tempo da ronda (que
     * é contado) não se gasta a abri-las. Ficam aqui, e não no ecrã, para sobreviverem quando o
     * Android refaz o ecrã (ao mudar de tema, por exemplo). Vale `null` enquanto não chegam.
     */
    val pecasDoCircuito: StateFlow<PecasDoCircuito?> = flow<PecasDoCircuito?> { emit(carregarPecasDoCircuito(recursos)) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // O som tem a sua própria fila, que é uma thread só para ele: as ordens chegam-lhe uma de cada
    // vez e nunca ocupam a thread principal. Tudo o que mexe no diretor de som corre aqui.
    private val filaDoSom = viewModelScope + som.fila
    private val diretorDeSom = DiretorDeSom(saida = som, telemovelEmSilencio = som::telemovelEmSilencio)
    private val somEstaLigado = MutableStateFlow<Boolean?>(null)

    /**
     * Se o jogador tem o som ligado (o interruptor do ecrã inicial). A escolha fica guardada no
     * telemóvel; vale `null` no primeiro instante, enquanto ainda não foi lida.
     */
    val somLigado: StateFlow<Boolean?> = somEstaLigado.asStateFlow()

    /** Liga o som se estava desligado, e desliga-o se estava ligado. */
    fun alternarSom() {
        val ligado = !(somEstaLigado.value ?: return)
        somEstaLigado.value = ligado
        filaDoSom.launch {
            som.guardarEscolha(ligado)
            diretorDeSom.ligar(ligado, confirmar = true)
        }
    }

    /**
     * A aplicação deixou de estar à vista: o circuito para de ler o sensor, o som cala-se e, se a
     * ligação cair entretanto (o Android corta a rede às aplicações em segundo plano), as tentativas
     * de religar esperam que ela volte.
     */
    fun aplicacaoForaDeVista() {
        motor.definirAVista(false)
        circuito.pausar()
        filaDoSom.launch { diretorDeSom.aVista(false) }
    }

    /** A aplicação voltou a estar à vista. */
    fun aplicacaoAVista() {
        motor.definirAVista(true)
        circuito.retomar()
        filaDoSom.launch { diretorDeSom.aVista(true) }
    }

    /** O estado do jogo: decide o ecrã que se vê. */
    val estado: StateFlow<EstadoJogo> = motor.estado

    /** Avisos discretos, para mostrar por cima do ecrã atual. */
    val avisos: Flow<AvisoBreve> = motor.avisos

    private val estadoDosNiveis = MutableStateFlow<EstadoDosNiveis>(EstadoDosNiveis.PorCarregar)
    val niveis: StateFlow<EstadoDosNiveis> = estadoDosNiveis.asStateFlow()

    /** O que o jogador escreveu no ecrã inicial. */
    val formulario = FormularioDeEntrada().apply {
        guardado.get<String>(CHAVE_NOME)?.let { nome.setTextAndPlaceCursorAtEnd(it) }
        guardado.get<String>(CHAVE_CODIGO)?.let { codigoDaSala.setTextAndPlaceCursorAtEnd(it) }
    }

    /**
     * A última sala criada nesta aplicação (ver [SalaCriada]). Guarda-se com o resto do que
     * sobrevive ao fecho da aplicação pelo Android.
     */
    private var salaCriada: SalaCriada?
        get() {
            val codigo = guardado.get<String>(CHAVE_SALA_CRIADA) ?: return null
            val criadaEm = guardado.get<Long>(CHAVE_SALA_CRIADA_EM) ?: return null
            return SalaCriada(codigo, criadaEm)
        }
        set(valor) {
            guardado[CHAVE_SALA_CRIADA] = valor?.codigo
            guardado[CHAVE_SALA_CRIADA_EM] = valor?.criadaEmMs
        }

    /**
     * O código da sala em que se está (ou que se acabou de criar) fica guardado e escrito no campo
     * do ecrã inicial. Quem criou a sala nunca o escreveu: se sair e quiser voltar, encontra-o lá.
     */
    private fun lembrarCodigoDaSala(codigo: String) {
        guardado[CHAVE_CODIGO] = codigo
        if (formulario.codigoDaSala.text.toString() != codigo) formulario.codigoDaSala.setTextAndPlaceCursorAtEnd(codigo)
    }

    fun escolherNivel(id: String) {
        formulario.idDoNivel = id
    }

    fun escolherModo(novo: ModoDeEntrada) {
        formulario.modo = novo
        if (novo == ModoDeEntrada.CRIAR_SALA && estadoDosNiveis.value == EstadoDosNiveis.PorCarregar) carregarNiveis()
    }

    fun entrar() {
        if (!formulario.podeEntrar) return
        val codigo = formulario.codigoDaSala.text.toString()
        // Quem criou a sala nesta aplicação e volta a entrar nela (porque saiu do lobby, ou porque o
        // Android fechou a aplicação) continua a ser quem a pode começar.
        val criador = salaCriada.eEsta(codigo, System.currentTimeMillis())
        motor.enviar(Evento.PedirEntrada(formulario.nome.text.toString(), codigo, criador))
    }

    fun criar() {
        val nivel = formulario.idDoNivel
        if (formulario.podeCriar && nivel != null) motor.enviar(Evento.PedirCriacao(formulario.nome.text.toString(), nivel, formulario.codigoDeCriacao.text.toString()))
    }

    /** Pede a lista de níveis. Só se repete se o jogador carregar em «Tentar de novo». */
    fun carregarNiveis() {
        if (estadoDosNiveis.value == EstadoDosNiveis.ACarregar) return
        estadoDosNiveis.value = EstadoDosNiveis.ACarregar
        viewModelScope.launch {
            estadoDosNiveis.value = when (val resultado = pedidos.niveis()) {
                is Resultado.Sucesso -> {
                    // Se o nível escolhido deixou de existir, a escolha deixa de valer.
                    if (resultado.valor.none { it.id == formulario.idDoNivel }) formulario.idDoNivel = resultado.valor.singleOrNull()?.id
                    EstadoDosNiveis.Carregados(resultado.valor)
                }
                is Resultado.Falha -> EstadoDosNiveis.Falhou(semLigacao = resultado.falha == FalhaHttp.SemLigacao)
            }
        }
    }

    /** Entrega ao jogo uma ação do jogador. */
    fun enviar(evento: Evento) = motor.enviar(evento)

    init {
        // Segue-se mudança a mudança, e não pelo estado: o passo «sala criada» pode durar um instante.
        viewModelScope.launch {
            motor.passagens.collect { passagem ->
                // O código de criação é do docente: mal o servidor cria a sala, sai do campo, para não
                // ficar à mão de quem pegar no telemóvel a seguir. E o código da sala nova fica logo
                // escrito e guardado: se a entrada falhar a seguir, o jogador ainda sabe que sala criou.
                passagem.salaAcabadaDeCriar?.let { codigo ->
                    formulario.codigoDeCriacao.clearText()
                    lembrarCodigoDaSala(codigo)
                    (passagem.depois as? EstadoJogo.AEntrar)?.let { guardado[CHAVE_NOME] = it.nome }
                }
                // A sala criada aqui fica lembrada: quem a criou e volta a entrar nela continua a ser
                // quem a pode começar. Esquece-se quando o servidor a dá por terminada ou desaparecida.
                salaCriada = salaCriada.depoisDe(passagem, System.currentTimeMillis())
                // Quem deixa a sala que criou (ou não chegou a entrar nela) e quer voltar, volta por
                // «Tenho um código», onde o código já está escrito.
                val deixada = passagem.salaCriadaDeixada
                if (deixada != null && deixada == salaCriada?.codigo) formulario.modo = ModoDeEntrada.COM_CODIGO
            }
        }
        viewModelScope.launch {
            motor.estado.collect { estado ->
                // O que fica guardado para o caso de o Android fechar a aplicação. Só conta como
                // «estava numa sala» antes de o jogo acabar: no pódio já não há nada a retomar.
                val sessao = estado.salaAtual?.sessao
                if (sessao != null) {
                    guardado[CHAVE_NOME] = sessao.nome
                    lembrarCodigoDaSala(sessao.codigo)
                }
                guardado[CHAVE_NA_SALA] = estado is EstadoJogo.NoLobby || estado.aMeioDoJogo

                // O nível escolhido deixou de existir: vai-se buscar a lista outra vez.
                if (estado is EstadoJogo.Inicio && estado.aviso == Aviso.NivelIndisponivel) carregarNiveis()
            }
        }
        // O som segue o jogo: a cada mudança de estado, o diretor decide o que há a tocar. Primeiro
        // lê-se a escolha do jogador (está no disco: lê-se aqui, fora da thread principal).
        filaDoSom.launch {
            val ligado = som.lerEscolha()
            somEstaLigado.value = ligado
            diretorDeSom.ligar(ligado, confirmar = false)
            motor.passagens.collect { diretorDeSom.passou(it.antes, it.depois) }
        }
        // E segue o telemóvel: modo silencioso, chamadas, outra aplicação a tocar.
        filaDoSom.launch {
            som.acontecimentos.collect { acontecimento ->
                when (acontecimento) {
                    AcontecimentoDeSom.MODO_DO_TELEMOVEL_MUDOU -> diretorDeSom.modoDoTelemovelMudou()
                    AcontecimentoDeSom.SOM_TOMADO_POR_MOMENTOS -> diretorDeSom.somTomadoPorMomentos()
                    AcontecimentoDeSom.SOM_DEVOLVIDO -> diretorDeSom.somDevolvido()
                    AcontecimentoDeSom.SOM_PERDIDO -> diretorDeSom.somPerdido()
                    AcontecimentoDeSom.MUSICA_FALHOU -> diretorDeSom.musicaFalhou()
                }
            }
        }
    }

    override fun onCleared() {
        // O ecrã foi fechado de vez: sai-se da sala com um fecho em regra, larga-se o sensor e o som
        // (o som liberta-se na fila dele, atrás do que lá estiver a meio).
        motor.encerrar()
        circuito.parar()
        som.libertar()
        // E larga-se a rede: as threads e as ligações paradas do cliente HTTP não ficam à espera de
        // prazo nenhum. (O fecho da ligação à sala, pedido acima, ainda segue.)
        // (Fechar ligações é trabalho de rede: faz-se nas threads do cliente, não na principal.)
        runCatching { cliente.dispatcher.executorService.execute { cliente.connectionPool.evictAll() } }
        cliente.dispatcher.executorService.shutdown()
    }
}
