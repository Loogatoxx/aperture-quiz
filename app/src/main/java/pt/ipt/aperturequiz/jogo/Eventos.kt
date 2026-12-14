package pt.ipt.aperturequiz.jogo

import pt.ipt.aperturequiz.modelo.InfoSala
import pt.ipt.aperturequiz.rede.EventoLigacao
import pt.ipt.aperturequiz.rede.Resultado

/** Tudo o que pode acontecer e fazer o jogo mudar de estado. */
sealed interface Evento {
    // ---- O jogador

    /**
     * Entrar numa sala existente. O nome e o código já foram validados pelo ecrã inicial.
     *
     * `criador` vale `true` quando a sala foi criada nesta mesma aplicação e o jogador volta a
     * entrar nela (porque saiu do lobby, ou porque o Android fechou a aplicação): continua a ser
     * ele quem a pode começar. Quem decide isso é quem envia o evento, que é quem se lembra da
     * sala criada (ver [SalaCriada]).
     */
    data class PedirEntrada(val nome: String, val codigo: String, val criador: Boolean = false) : Evento

    /** Criar uma sala de teste a partir de um nível e entrar nela. */
    data class PedirCriacao(val nome: String, val idDoNivel: String, val codigoDeCriacao: String?) : Evento

    /** Desistir de uma entrada que ainda não acabou. */
    data object CancelarEntrada : Evento

    /** Começar o jogo (só para quem criou a sala). */
    data object PedirArranque : Evento

    /**
     * Tocar numa opção de resposta. `indiceDaRonda` é a ronda do ecrã onde se tocou: um toque que
     * chegue depois de a ronda mudar (o ecrã antigo ainda se vê enquanto desaparece) é ignorado, mesmo
     * que a ronda nova tenha uma opção com o mesmo `id`. Sem ele (só nos testes antigos), não se confere.
     */
    data class EscolherOpcao(val idDaOpcao: String, val indiceDaRonda: Int? = null) : Evento

    /** Sair da sala e voltar ao início. Se for caso disso, a interface já pediu confirmação. */
    data object Sair : Evento

    /** Fechar o aviso do ecrã inicial. */
    data object DispensarAviso : Evento

    // ---- A rede

    data class SalaCriada(val resultado: Resultado<String>) : Evento

    /**
     * Resposta à verificação da sala com este código (pedida antes de abrir a ligação). `tentativa`
     * é o número da tentativa de religação que a pediu, ou `null` se foi pedida ao entrar.
     */
    data class SalaVerificada(val codigo: String, val resultado: Resultado<InfoSala>, val tentativa: Int? = null) : Evento

    data class ArranqueRespondido(val resultado: Resultado<Unit>) : Evento

    data class ClassificacaoRecuperada(val resultado: Resultado<InfoSala>) : Evento

    /** Algo aconteceu na ligação WebSocket atual (as ligações antigas já não chegam aqui). */
    data class DaLigacao(val evento: EventoLigacao) : Evento

    // ---- O relógio

    /** O tempo local da ronda com este índice chegou ao fim. */
    data class PrazoEsgotado(val indiceDaRonda: Int) : Evento

    /** O servidor não respondeu à entrada (ou à reentrada) dentro do prazo. */
    data object PrazoDeEntradaEsgotado : Evento

    /** O servidor aceitou o pedido de arranque, mas a primeira ronda não chegou a começar. */
    data object PrazoDeArranqueEsgotado : Evento

    /** Chegou a hora de tentar religar. */
    data class HoraDeReligar(val tentativa: Int) : Evento

    // ---- O circuito

    /** Onde está a esfera neste instante. Chega várias vezes por segundo, ao ritmo do `progress`. */
    data class Progresso(val indiceDaRonda: Int, val x: Double, val y: Double, val ativos: List<String>) : Evento

    /** A esfera ativou mais um nó. `ativos` são os `id` já ativados, por ordem. */
    data class NosAtivados(val indiceDaRonda: Int, val ativos: List<String>) : Evento

    /**
     * A esfera cumpriu a permanência na meta, com todos os nós ativos. `instanteMs` é o momento em
     * que isso aconteceu (relógio monotónico, o mesmo do jogo) e `tsMs` a hora do relógio de parede.
     */
    data class MetaConcluida(val indiceDaRonda: Int, val ativos: List<String>, val x: Double, val y: Double, val instanteMs: Long, val tsMs: Long) : Evento
}

/** O que a aplicação tem de fazer em consequência de uma transição. Quem os executa é o MotorJogo. */
sealed interface Efeito {
    data class CriarSala(val idDoNivel: String, val codigoDeCriacao: String?) : Efeito

    /** Ver por HTTP como está a sala. `tentativa` volta na resposta: serve para pôr de parte a de uma tentativa de religação antiga. */
    data class VerificarSala(val codigo: String, val tentativa: Int? = null) : Efeito

    /** Abrir uma ligação WebSocket nova à sala; a anterior, se existir, é largada. */
    data class AbrirLigacao(val codigo: String) : Efeito

    /** Enviar uma mensagem (já em JSON) pela ligação atual. Sem ligação, não segue. */
    data class Enviar(val mensagem: String) : Efeito

    /**
     * Enviar um `progress` de rotina, a não ser que o anterior tenha seguido há menos tempo do que o
     * intervalo mínimo. É assim que o ritmo nunca passa de 15 por segundo, peça quem pedir.
     */
    data class EnviarPosicao(val mensagem: String) : Efeito

    /** Fecho voluntário, com o código 1000. */
    data object FecharLigacao : Efeito

    /** Largar uma ligação que já não serve (caiu ou foi recusada). */
    data object LargarLigacao : Efeito

    data class Arrancar(val codigo: String) : Efeito

    data class RecuperarClassificacao(val codigo: String) : Efeito

    /** Avisar, daqui a `daquiAMs`, que o tempo da ronda acabou. Substitui um aviso anterior. */
    data class AgendarPrazo(val indiceDaRonda: Int, val daquiAMs: Long) : Efeito

    /**
     * Avisar, daqui a `daquiAMs`, se a entrada na sala ainda não tiver resposta. Substitui o anterior.
     * O aviso diz respeito à ligação que está aberta nesse momento: se ela for trocada ou largada
     * entretanto, já não é entregue.
     */
    data class AgendarPrazoDeEntrada(val daquiAMs: Long) : Efeito

    /** Avisar, daqui a `daquiAMs`, se a primeira ronda ainda não tiver começado. */
    data class AgendarPrazoDeArranque(val daquiAMs: Long) : Efeito

    /** A entrada teve resposta: o aviso anterior já não é preciso. */
    data object CancelarPrazoDeEntrada : Efeito

    data class AgendarReligacao(val tentativa: Int, val daquiAMs: Long) : Efeito

    /** Deixar de esperar por prazos, religações e pedidos HTTP em curso (ao sair de uma sala). */
    data object CancelarPendentes : Efeito

    /** Mostrar um aviso discreto. */
    data class Avisar(val aviso: AvisoBreve) : Efeito

    /** Começar a simular o circuito desta ronda e a enviar `progress`. */
    data class IniciarCircuito(val ronda: RondaEmCurso) : Efeito

    /** Parar o circuito: deixa de ler o acelerómetro e de enviar `progress`. */
    data object PararCircuito : Efeito
}

/** Resultado de aplicar um evento a um estado. */
data class Transicao(val estado: EstadoJogo, val efeitos: List<Efeito> = emptyList())
