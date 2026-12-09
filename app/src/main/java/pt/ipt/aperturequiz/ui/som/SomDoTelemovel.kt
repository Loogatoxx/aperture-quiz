package pt.ipt.aperturequiz.ui.som

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityManager
import androidx.annotation.RawRes
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.jogo.EfeitoSonoro
import pt.ipt.aperturequiz.jogo.SaidaDeSom
import pt.ipt.aperturequiz.jogo.Toque
import pt.ipt.aperturequiz.jogo.velocidadeDoNo
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/** O que pode acontecer no telemóvel que interessa ao som do jogo. */
enum class AcontecimentoDeSom {
    /** O telemóvel entrou ou saiu do modo silencioso. */
    MODO_DO_TELEMOVEL_MUDOU,

    /** Outra aplicação precisa do som por momentos (um aviso de voz, uma notificação). */
    SOM_TOMADO_POR_MOMENTOS,

    /** Quem tinha tomado o som por momentos devolveu-o. */
    SOM_DEVOLVIDO,

    /** Outra aplicação ficou com o som de vez (o jogador pôs música a tocar, por exemplo). */
    SOM_PERDIDO,

    /** O leitor da música avariou e foi posto de parte. */
    MUSICA_FALHOU,
}

/** O volume dos efeitos e da música, de 0 a 1, em relação ao volume de multimédia do telemóvel. */
private const val VOLUME_DOS_EFEITOS = 0.6f
private const val VOLUME_DA_MUSICA = 0.35f

/** Ao parar, a música desce de volume nestes passos, em vez de se calar de repente (ouvia-se um estalo). */
private const val PASSOS_A_DESCER = 8
private const val PASSO_A_DESCER_MS = 25L

/**
 * O som no telemóvel: toca os efeitos e a música de fundo, sabe se o telemóvel está em silêncio e
 * guarda a escolha do jogador (som ligado ou desligado).
 *
 * Os ficheiros estão em `res/raw` e são gerados por `scripts/gerar_sons.py`. Os efeitos tocam com
 * um `SoundPool` (sons curtos, guardados em memória, que tocam sem atraso e por cima uns dos
 * outros); a música toca com um `MediaPlayer`, que lê o ficheiro aos poucos e o repete.
 *
 * **Tudo o que aqui toca corre numa thread só, a fila do som** ([fila]): abrir os ficheiros, tocar,
 * parar e, no fim, libertar. O `MediaPlayer` não aguenta ordens de duas threads ao mesmo tempo, e
 * assim também nada disto ocupa a thread principal. Quem usa esta classe chama `tocar`, `musica`,
 * `suspenderMusica`, `retomarMusica`, `lerEscolha` e `guardarEscolha` a partir dessa fila.
 *
 * O som é um extra do jogo: se alguma coisa falhar aqui (um ficheiro que não abre, um telemóvel
 * sem saída de som), o jogo continua em silêncio. Por isso nada daqui deixa passar erros.
 */
class SomDoTelemovel(contexto: Context) : SaidaDeSom {
    private val contexto = contexto.applicationContext
    private val gestor: AudioManager? = this.contexto.getSystemService(AudioManager::class.java)

    private val executor = Executors.newSingleThreadScheduledExecutor { tarefa -> Thread(tarefa, "som").apply { isDaemon = true } }

    /** A fila do som, para quem dirige o som lançar lá as suas corrotinas. */
    val fila: CoroutineDispatcher = executor.asCoroutineDispatcher()

    private val ambito = CoroutineScope(SupervisorJob() + fila)

    /** Depois de libertado, já não se toca nada. Só é lido e escrito na fila do som. */
    private var libertado = false

    private val acontecimentosEmitidos = MutableSharedFlow<AcontecimentoDeSom>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** O que vai acontecendo no telemóvel, para quem dirige o som reagir. */
    val acontecimentos: Flow<AcontecimentoDeSom> = acontecimentosEmitidos

    // ---- A escolha do jogador ----

    private val preferencias by lazy { this.contexto.getSharedPreferences("preferencias", Context.MODE_PRIVATE) }

    /** A escolha guardada: som ligado ou desligado. De origem, ligado. Lê do disco: chama-se na fila do som. */
    fun lerEscolha(): Boolean = runCatching { preferencias.getBoolean(CHAVE_DO_SOM, true) }.getOrDefault(true)

    /** Guarda a escolha do jogador, para a vez seguinte. */
    fun guardarEscolha(ligado: Boolean) {
        runCatching { preferencias.edit { putBoolean(CHAVE_DO_SOM, ligado) } }
    }

    /**
     * `true` com o telemóvel em silêncio ou só a vibrar. O Android não cala os jogos sozinho (o modo
     * silencioso é para toques e avisos), por isso é a aplicação que tem de o respeitar.
     */
    fun telemovelEmSilencio(): Boolean = gestor?.ringerMode != AudioManager.RINGER_MODE_NORMAL

    // ---- Efeitos ----

    private val atributosDosEfeitos = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private var efeitos: SoundPool? = null
    private var idDoEfeito: Map<EfeitoSonoro, Int> = emptyMap()

    /** Os efeitos que já acabaram de abrir. O aviso de que abriram chega noutra thread: daí o conjunto próprio para isso. */
    private val prontos: MutableSet<Int> = ConcurrentHashMap.newKeySet()

    /** Abre os sete efeitos para a memória. Corre uma vez, na fila do som, logo que a aplicação arranca. */
    private fun abrirEfeitos() {
        if (libertado) return
        runCatching {
            val piscina = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(atributosDosEfeitos).build()
            piscina.setOnLoadCompleteListener { _, id, estado -> if (estado == 0) prontos += id }
            efeitos = piscina
            idDoEfeito = EfeitoSonoro.entries.associateWith { efeito -> piscina.load(contexto, ficheiroDe(efeito), 1) }
        }
    }

    override fun tocar(toque: Toque) {
        if (libertado) return
        val id = idDoEfeito[toque.efeito] ?: return
        if (id !in prontos) return
        // Só o som dos nós muda de altura: cada nó ativado soa mais agudo do que o anterior.
        val velocidade = if (toque.efeito == EfeitoSonoro.NO) velocidadeDoNo(toque.degrau) else 1f
        runCatching { efeitos?.play(id, VOLUME_DOS_EFEITOS, VOLUME_DOS_EFEITOS, 1, 0, velocidade) }
    }

    // ---- Música ----

    private val atributosDaMusica = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    /**
     * O pedido para ficar com a vez no som do telemóvel enquanto a música toca. O que interessa é
     * o aviso que vem com ele: se chegar uma chamada ou outra aplicação começar a tocar, o Android
     * diz-nos, e a música cede a vez. Pede-se para ser avisado mesmo quando bastava baixar o volume
     * (`setWillPauseWhenDucked`): a música cala-se, em vez de continuar baixinho por baixo de uma voz.
     */
    private val pedidoDeVez = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(atributosDaMusica)
        .setWillPauseWhenDucked(true)
        .setOnAudioFocusChangeListener({ mudanca -> naFila { aoMudarAVez(mudanca) } }, Handler(Looper.getMainLooper()))
        .build()

    private var leitor: MediaPlayer? = null

    /** Se a aplicação tem a vez no som do telemóvel (pediu-a e ainda ninguém lha tirou de vez). */
    private var temAVez = false
    private var descida: Job? = null

    /** O Android avisou que a vez no som mudou. Corre na fila do som. */
    private fun aoMudarAVez(mudanca: Int) {
        if (libertado) return
        when (mudanca) {
            AudioManager.AUDIOFOCUS_GAIN -> acontecimentosEmitidos.tryEmit(AcontecimentoDeSom.SOM_DEVOLVIDO)
            AudioManager.AUDIOFOCUS_LOSS -> {
                // Perdida de vez: a música cala-se já, sem descer devagar por cima de quem ficou com o som.
                temAVez = false
                pararMusicaJa()
                acontecimentosEmitidos.tryEmit(AcontecimentoDeSom.SOM_PERDIDO)
            }
            // Perdida por momentos (com ou sem licença para continuar baixinho).
            else -> if (descida?.isActive == true) {
                // A música já estava a parar: acaba de parar agora mesmo e larga a vez.
                pararMusicaJa()
                largarAVez()
            } else {
                acontecimentosEmitidos.tryEmit(AcontecimentoDeSom.SOM_TOMADO_POR_MOMENTOS)
            }
        }
    }

    override fun musica(ligada: Boolean): Boolean {
        if (libertado) return false
        if (!ligada) {
            pararMusica()
            return false
        }
        val gestor = gestor ?: return false
        // Quem já está a ouvir outra coisa (música, um podcast, uma chamada) não é interrompido, e
        // quem usa leitor de ecrã não tem música por baixo da voz. (Se a música ainda estava a
        // descer para parar, continua a descer.)
        if (naoHaLugarParaMusica(gestor)) return false
        // Se a música ainda estava a descer para parar, deixa de descer e continua.
        descida?.cancel()
        descida = null
        return runCatching {
            val leitor = leitor ?: criarLeitor(gestor) ?: return false
            if (!temAVez) {
                if (gestor.requestAudioFocus(pedidoDeVez) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
                temAVez = true
            }
            leitor.setVolume(VOLUME_DA_MUSICA, VOLUME_DA_MUSICA)
            // Um leitor novo, ou um que parou, está no princípio da faixa, onde ela sobe do silêncio.
            if (!leitor.isPlaying) leitor.start()
            true
        }.getOrElse {
            porLeitorDeParte()
            false
        }
    }

    override fun suspenderMusica() {
        descida?.cancel()
        descida = null
        // Só pausa: a vez no som do telemóvel mantém-se, para o Android avisar quando o devolver.
        runCatching { leitor?.pause() }
    }

    override fun retomarMusica(): Boolean {
        if (libertado) return false
        val leitor = leitor ?: return false
        return runCatching {
            leitor.setVolume(VOLUME_DA_MUSICA, VOLUME_DA_MUSICA)
            leitor.start()
            true
        }.getOrElse {
            porLeitorDeParte()
            false
        }
    }

    private fun criarLeitor(gestor: AudioManager): MediaPlayer? =
        MediaPlayer.create(contexto, R.raw.musica_fundo, atributosDaMusica, gestor.generateAudioSessionId())?.also { novo ->
            novo.isLooping = true
            // Um leitor que entra em erro não volta a tocar: põe-se de parte, e da próxima vez cria-se outro.
            novo.setOnErrorListener { _, _, _ ->
                naFila {
                    // Só conta se for o leitor em uso: o erro atrasado de um que já foi trocado não para o novo.
                    if (leitor === novo) {
                        porLeitorDeParte()
                        acontecimentosEmitidos.tryEmit(AcontecimentoDeSom.MUSICA_FALHOU)
                    }
                }
                true
            }
            leitor = novo
        }

    /**
     * Para a música sem estalo: o volume desce em poucos passos e só depois se pausa. Não espera
     * pela descida (corre à parte, na mesma fila): um efeito que tenha de tocar entretanto toca logo.
     */
    private fun pararMusica() {
        val leitor = leitor
        // Parada, suspensa ou já sem a vez no som (outra aplicação ficou com ele): não há descida a
        // fazer. Fica pronta a recomeçar do princípio e larga a vez.
        if (leitor == null || !temAVez || !runCatching { leitor.isPlaying }.getOrDefault(false)) {
            pararMusicaJa()
            largarAVez()
            return
        }
        if (descida?.isActive == true) return
        descida = ambito.launch {
            for (passo in PASSOS_A_DESCER - 1 downTo 0) {
                val volume = VOLUME_DA_MUSICA * passo / PASSOS_A_DESCER
                runCatching { leitor.setVolume(volume, volume) }
                delay(PASSO_A_DESCER_MS)
            }
            // Parada, volta ao princípio: quando recomeçar, já lá está há muito tempo.
            runCatching {
                leitor.pause()
                leitor.seekTo(0)
            }
            largarAVez()
            descida = null
        }
    }

    /** Cala a música neste instante, sem descida, e deixa-a no princípio da faixa. */
    private fun pararMusicaJa() {
        descida?.cancel()
        descida = null
        runCatching {
            leitor?.let {
                if (it.isPlaying) it.pause()
                it.seekTo(0)
            }
        }
    }

    private fun largarAVez() {
        if (temAVez) {
            runCatching { gestor?.abandonAudioFocusRequest(pedidoDeVez) }
            temAVez = false
        }
    }

    private fun porLeitorDeParte() {
        descida?.cancel()
        descida = null
        runCatching { leitor?.release() }
        leitor = null
        largarAVez()
    }

    private val acessibilidade: AccessibilityManager? = this.contexto.getSystemService(AccessibilityManager::class.java)

    /**
     * Se agora não é altura de pôr música a tocar: o telemóvel está numa chamada, outra aplicação
     * está a tocar ou a falar, ou há um leitor de ecrã ligado (quem ouve o ecrã não precisa de
     * música por baixo da voz; os efeitos, que são curtos, mantêm-se). Os sons deste jogo estão
     * marcados como «jogo» e não entram na conta.
     */
    private fun naoHaLugarParaMusica(gestor: AudioManager): Boolean = runCatching {
        gestor.mode != AudioManager.MODE_NORMAL ||
            acessibilidade?.isTouchExplorationEnabled == true ||
            gestor.activePlaybackConfigurations.any { it.audioAttributes.usage in USOS_DE_OUTRAS_APLICACOES }
    }.getOrDefault(false)

    // ---- Modo silencioso ----

    private val ouvinteDoModo = object : BroadcastReceiver() {
        override fun onReceive(contexto: Context?, intencao: Intent?) {
            acontecimentosEmitidos.tryEmit(AcontecimentoDeSom.MODO_DO_TELEMOVEL_MUDOU)
        }
    }

    init {
        // O sistema avisa quando o telemóvel entra ou sai do modo silencioso. O recetor não fica
        // exposto a outras aplicações: só o sistema lhe pode falar.
        runCatching {
            ContextCompat.registerReceiver(this.contexto, ouvinteDoModo, IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        naFila(::abrirEfeitos)
    }

    /** Põe uma tarefa na fila do som. Se a fila já fechou, a tarefa já não interessa. */
    private fun naFila(tarefa: () -> Unit) {
        runCatching { executor.execute(tarefa) }
    }

    /**
     * Larga tudo: chama-se uma vez, quando a aplicação fecha de vez. A libertação vai para a fila
     * do som, atrás do que lá estiver a meio (abrir a música, por exemplo): assim nunca se liberta
     * uma coisa que outra thread está a usar, nem fica nada a tocar depois de a aplicação fechar.
     */
    fun libertar() {
        runCatching { contexto.unregisterReceiver(ouvinteDoModo) }
        naFila {
            libertado = true
            ambito.cancel()
            porLeitorDeParte()
            runCatching {
                efeitos?.setOnLoadCompleteListener(null)
                efeitos?.release()
            }
            efeitos = null
        }
        // Não aceita mais tarefas; as que já lá estão (incluindo a de cima) ainda correm.
        runCatching { executor.shutdown() }
    }

    private companion object {
        const val CHAVE_DO_SOM = "som"

        /** Como o Android marca o som das outras aplicações que não devem ser interrompidas nem ter música por cima. */
        val USOS_DE_OUTRAS_APLICACOES = setOf(
            AudioAttributes.USAGE_MEDIA,
            AudioAttributes.USAGE_VOICE_COMMUNICATION,
            AudioAttributes.USAGE_ALARM,
            AudioAttributes.USAGE_ASSISTANT,
            AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE,
        )

        @RawRes
        fun ficheiroDe(efeito: EfeitoSonoro): Int = when (efeito) {
            EfeitoSonoro.TOQUE -> R.raw.som_toque
            EfeitoSonoro.ENVIADO -> R.raw.som_enviado
            EfeitoSonoro.NO -> R.raw.som_no
            EfeitoSonoro.META -> R.raw.som_meta
            EfeitoSonoro.CERTO -> R.raw.som_certo
            EfeitoSonoro.ERRADO -> R.raw.som_errado
            EfeitoSonoro.PODIO -> R.raw.som_podio
        }
    }
}
