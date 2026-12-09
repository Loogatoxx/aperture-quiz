package pt.ipt.aperturequiz.jogo.circuito

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.HandlerThread
import android.view.Display
import android.view.Surface

/**
 * O acelerómetro verdadeiro do telemóvel. Só está ligado enquanto se joga um circuito: fora disso
 * não gasta bateria. Ler o acelerómetro não precisa de nenhuma permissão no Android.
 */
class AcelerometroDoTelemovel(contexto: Context) : FonteDeInclinacao, SensorEventListener {
    private val sensores = contexto.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val acelerometro: Sensor? = sensores.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    /** O ecrã do telemóvel, para saber se está rodado em relação à posição natural do aparelho. */
    private val ecra: Display? = (contexto.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager)?.getDisplay(Display.DEFAULT_DISPLAY)

    // Escrito por quem liga e desliga, lido pela thread do sensor: `@Volatile` garante que uma vê o que a outra escreveu.
    @Volatile
    private var aoLer: ((Float, Float) -> Unit)? = null

    /** A thread onde chegam as leituras, para não ocuparem a thread principal, que desenha o ecrã. */
    private var thread: HandlerThread? = null

    override val disponivel: Boolean get() = acelerometro != null

    @Synchronized
    override fun ligar(aoLer: (x: Float, y: Float) -> Unit) {
        desligar()
        val sensor = acelerometro ?: return
        this.aoLer = aoLer
        val nova = HandlerThread("acelerometro").also { it.start() }
        thread = nova
        // SENSOR_DELAY_GAME: cerca de 50 leituras por segundo, o ritmo pensado para jogos.
        sensores.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME, Handler(nova.looper))
    }

    @Synchronized
    override fun desligar() {
        if (aoLer != null) {
            sensores.unregisterListener(this)
            aoLer = null
        }
        thread?.quitSafely()
        thread = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        // values[0] e values[1] são a aceleração nos eixos x e y do telemóvel, em m/s². Quem as
        // recebe quer-nas nos eixos do ecrã, que só diferem se o ecrã estiver rodado.
        val receber = aoLer ?: return
        comOsEixosDoEcra(event.values[0], event.values[1], ecra?.rotation ?: Surface.ROTATION_0, receber)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
