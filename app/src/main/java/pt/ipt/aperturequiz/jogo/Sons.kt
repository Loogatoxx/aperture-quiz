package pt.ipt.aperturequiz.jogo

import kotlin.math.pow

/*
 * O som do jogo, na parte que não depende do telemóvel: que som pede cada momento, e quando é que a
 * aplicação pode fazer barulho. Quem toca de facto os ficheiros é `ui/som/SomDoTelemovel`.
 *
 * O som é um extra: nada do jogo depende dele, e nenhuma informação chega só pelo som (o que soa
 * também se vê no ecrã).
 */

/** Os efeitos sonoros. Cada um corresponde a um momento do jogo e a um ficheiro em `res/raw`. */
enum class EfeitoSonoro {
    /** O jogador tocou numa opção. */
    TOQUE,

    /** O servidor confirmou que recebeu a resposta. */
    ENVIADO,

    /** Um nó do circuito ficou ativado. */
    NO,

    /** O circuito foi concluído. */
    META,

    /** A ronda acabou com a resposta certa. */
    CERTO,

    /** A ronda acabou sem acertar, ou com o circuito por concluir. */
    ERRADO,

    /** O jogo acabou: o pódio. */
    PODIO,
}

/** Um efeito a tocar. `degrau` só conta para o som dos nós: cada nó ativado soa mais agudo do que o anterior. */
data class Toque(val efeito: EfeitoSonoro, val degrau: Int = 0)

/**
 * Os sons que a passagem de um estado ao seguinte pede. Só o que muda faz som: ficar no mesmo estado,
 * ou voltar a recebê-lo depois de uma quebra de ligação, não repete nada.
 */
fun sonsDaPassagem(antes: EstadoJogo, depois: EstadoJogo): List<Toque> = when (depois) {
    is EstadoJogo.EmRonda -> {
        // Só conta o que mudou dentro da mesma ronda: começar uma ronda não faz som.
        val rondaDeAntes = (antes as? EstadoJogo.EmRonda)?.ronda?.takeIf { it.indice == depois.ronda.indice }
        if (rondaDeAntes == null) emptyList() else sonsDaRonda(rondaDeAntes, depois.ronda)
    }
    is EstadoJogo.FimDeRonda -> {
        val jaEstava = antes is EstadoJogo.FimDeRonda && antes.resultado.indice == depois.resultado.indice
        if (jaEstava) emptyList() else sonsDoDesfecho(depois.resultado.desfecho)
    }
    // Entrar numa sala cujo jogo já tinha acabado mostra a classificação, mas não é uma chegada ao pódio.
    is EstadoJogo.Podio -> if (antes is EstadoJogo.Podio || depois.origem == OrigemDoPodio.SALA_JA_TERMINADA) emptyList() else listOf(Toque(EfeitoSonoro.PODIO))
    else -> emptyList()
}

private fun sonsDaRonda(antes: RondaEmCurso, depois: RondaEmCurso): List<Toque> {
    val sons = ArrayList<Toque>(1)
    val faseDeAntes = antes.fase
    val fase = depois.fase
    if (fase is FaseDaRonda.RespostaEnviada) {
        val jaEstavaAceite = faseDeAntes is FaseDaRonda.RespostaEnviada && faseDeAntes.envio == Envio.ACEITE
        when {
            // A confirmação do servidor. Se vier colada ao toque, ouve-se só ela: dois sons no mesmo
            // instante atropelavam-se.
            fase.envio == Envio.ACEITE && !jaEstavaAceite -> sons += Toque(EfeitoSonoro.ENVIADO)
            faseDeAntes == FaseDaRonda.AJogar -> sons += Toque(EfeitoSonoro.TOQUE)
        }
    }
    val concluiuAgora = fase is FaseDaRonda.CircuitoConcluido && faseDeAntes !is FaseDaRonda.CircuitoConcluido
    when {
        concluiuAgora -> sons += Toque(EfeitoSonoro.META)
        // O degrau é o número de ordem do nó acabado de ativar, a contar de zero.
        depois.nosAtivados > antes.nosAtivados -> sons += Toque(EfeitoSonoro.NO, degrau = depois.nosAtivados - 1)
    }
    return sons
}

private fun sonsDoDesfecho(desfecho: Desfecho): List<Toque> = when (desfecho) {
    // Sem resposta, ou sem o servidor dizer qual era a certa, não há nada a festejar nem a lamentar.
    is Desfecho.Escolha -> when (desfecho.acertou) {
        true -> listOf(Toque(EfeitoSonoro.CERTO))
        false -> listOf(Toque(EfeitoSonoro.ERRADO))
        null -> emptyList()
    }
    // Um circuito concluído já teve o seu som, no momento em que a meta ficou feita: repeti-lo
    // agora podia cair-lhe em cima, se a ronda acabar logo a seguir.
    is Desfecho.Circuito -> if (desfecho.concluido) emptyList() else listOf(Toque(EfeitoSonoro.ERRADO))
    Desfecho.SemParticipacao -> emptyList()
}

/**
 * A música de fundo toca nas esperas (lobby, entre rondas, pódio) e cala-se durante as rondas, que
 * pedem atenção, e enquanto o jogador não está em jogo nenhum: no ecrã inicial, e ao ver a
 * classificação de uma sala cujo jogo já tinha acabado.
 */
fun EstadoJogo.temMusica(): Boolean = when (this) {
    is EstadoJogo.NoLobby, is EstadoJogo.AEsperaDeRonda, is EstadoJogo.FimDeRonda -> true
    is EstadoJogo.Podio -> origem != OrigemDoPodio.SALA_JA_TERMINADA
    is EstadoJogo.Inicio, is EstadoJogo.AEntrar, is EstadoJogo.EmRonda -> false
}

/** As cinco notas que os sons usam, em meios-tons acima da primeira (dó, ré, mi, sol, lá). */
private val ESCALA = intArrayOf(0, 2, 4, 7, 9)

/** O mais agudo que o som de um nó chega a tocar: uma oitava acima, o dobro da velocidade. */
private const val MEIOS_TONS_NO_MAXIMO = 12

/**
 * A que velocidade tocar o som do nó no degrau `degrau`: 1 é o som como foi gravado, 2 é uma oitava
 * acima. Cada nó sobe uma nota da escala; ao fim de uma oitava, fica por aí (tocar ainda mais
 * depressa já não soava a sino).
 */
fun velocidadeDoNo(degrau: Int): Float {
    val passo = degrau.coerceAtLeast(0)
    val meiosTons = (ESCALA[passo % ESCALA.size] + 12 * (passo / ESCALA.size)).coerceAtMost(MEIOS_TONS_NO_MAXIMO)
    return 2f.pow(meiosTons / 12f)
}

/**
 * Quem faz o barulho de facto. No telemóvel é `SomDoTelemovel`; nos testes, um que só toma nota.
 * Nenhum destes métodos demora nem deixa passar erros: o som nunca pode atrasar nem parar o jogo.
 */
interface SaidaDeSom {
    /** Toca um efeito, por cima do que estiver a tocar. */
    fun tocar(toque: Toque)

    /**
     * Liga ou desliga a música de fundo. Devolve se a música ficou a tocar: pode recusar-se a
     * começar (se outra aplicação já estiver a tocar música, por exemplo).
     */
    fun musica(ligada: Boolean): Boolean

    /** Cala a música por momentos, sem largar a vez dela: é para quando outra aplicação precisa do som por um instante. */
    fun suspenderMusica()

    /** Volta a tocar a música que estava suspensa, de onde ia. Devolve se voltou mesmo. */
    fun retomarMusica(): Boolean
}

/**
 * Decide quando é que a aplicação pode fazer barulho, e pede-o à saída de som.
 *
 * Só há som com três condições ao mesmo tempo: o jogador tem o som ligado no ecrã inicial, a
 * aplicação está à vista e o telemóvel não está em modo silencioso nem só a vibrar. Faltando uma, os
 * efeitos não tocam e a música para.
 *
 * A música cede sempre a vez a outra aplicação que precise do som. Se for por momentos (um aviso
 * de voz, por exemplo), fica suspensa e volta quando o som for devolvido; se for de vez (o jogador
 * pôs outra aplicação a tocar música), para e não volta sozinha enquanto durar essa espera.
 *
 * As ordens têm de chegar sempre da mesma fila, uma de cada vez (a fila do som).
 */
class DiretorDeSom(
    private val saida: SaidaDeSom,
    private val telemovelEmSilencio: () -> Boolean,
) {
    private enum class Musica { PARADA, A_TOCAR, SUSPENSA }

    // Enquanto não se souber a escolha do jogador (lê-se do disco ao arrancar), não há som.
    private var ligado = false
    private var aVista = true
    private var estado: EstadoJogo = EstadoJogo.Inicio()
    private var musica = Musica.PARADA
    private var somPerdidoNestaEspera = false

    private fun podeSoar() = ligado && aVista && !telemovelEmSilencio()

    private fun deveHaverMusica() = podeSoar() && estado.temMusica() && !somPerdidoNestaEspera

    /** O jogo passou de um estado a outro. */
    fun passou(antes: EstadoJogo, depois: EstadoJogo) {
        estado = depois
        if (podeSoar()) sonsDaPassagem(antes, depois).forEach(saida::tocar)
        acertarMusica()
    }

    /**
     * O som fica ligado ou desligado. Com `confirmar`, ao ligar ouve-se logo um som: é para quando
     * foi o jogador a mexer no interruptor, e não para quando a aplicação arranca com o som já ligado.
     */
    fun ligar(ligado: Boolean, confirmar: Boolean) {
        this.ligado = ligado
        if (ligado && confirmar && podeSoar()) saida.tocar(Toque(EfeitoSonoro.ENVIADO))
        acertarMusica()
    }

    /** A aplicação passou a estar à vista, ou deixou de estar. */
    fun aVista(aVista: Boolean) {
        this.aVista = aVista
        acertarMusica()
    }

    /** O telemóvel entrou ou saiu do modo silencioso. */
    fun modoDoTelemovelMudou() = acertarMusica()

    /** Outra aplicação precisa do som por momentos: a música cala-se, mas guarda a vez. */
    fun somTomadoPorMomentos() {
        if (musica == Musica.A_TOCAR) {
            saida.suspenderMusica()
            musica = Musica.SUSPENSA
        }
    }

    /** Quem tinha tomado o som por momentos devolveu-o: a música suspensa continua de onde ia. */
    fun somDevolvido() {
        if (musica != Musica.SUSPENSA) return
        if (deveHaverMusica() && saida.retomarMusica()) {
            musica = Musica.A_TOCAR
        } else {
            saida.musica(false)
            musica = Musica.PARADA
        }
    }

    /** Outra aplicação ficou com o som de vez: a música para e, nesta espera, já não volta sozinha. */
    fun somPerdido() {
        somPerdidoNestaEspera = estado.temMusica()
        pararMusica()
    }

    /** A música deixou de poder tocar (o leitor avariou): fica parada até à próxima ocasião. */
    fun musicaFalhou() = pararMusica()

    private fun pararMusica() {
        if (musica != Musica.PARADA) {
            saida.musica(false)
            musica = Musica.PARADA
        }
    }

    private fun acertarMusica() {
        // Acabada a espera em que outra aplicação ficou com o som, a seguinte pode voltar a ter música.
        if (!estado.temMusica()) somPerdidoNestaEspera = false
        when {
            !deveHaverMusica() -> pararMusica()
            musica == Musica.PARADA -> if (saida.musica(true)) musica = Musica.A_TOCAR
            // A tocar, ou suspensa à espera de que lhe devolvam o som: fica como está.
            else -> Unit
        }
    }
}
