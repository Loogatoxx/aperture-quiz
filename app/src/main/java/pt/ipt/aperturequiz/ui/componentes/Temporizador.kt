package pt.ipt.aperturequiz.ui.componentes

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import pt.ipt.aperturequiz.R

/**
 * Quanto falta para o fim da ronda, em segundos e numa barra que encolhe.
 *
 * O servidor só diz quanto dura a ronda; a contagem é feita no telemóvel a partir do instante em que
 * `round_start` chegou, com o relógio monotónico (o mesmo que o motor do jogo usa).
 */
@Composable
fun Temporizador(inicioMs: Long, prazoMs: Long, modifier: Modifier = Modifier) {
    val agora by produceState(initialValue = SystemClock.elapsedRealtime(), inicioMs, prazoMs) {
        // Atualiza dez vezes por segundo e para quando o tempo acaba: a partir daí já não há nada a mudar.
        do {
            value = SystemClock.elapsedRealtime()
            delay(100)
        } while (value < prazoMs)
        value = SystemClock.elapsedRealtime()
    }
    val duracaoMs = (prazoMs - inicioMs).coerceAtLeast(1)
    val restanteMs = (prazoMs - agora).coerceIn(0, duracaoMs)
    val segundos = ((restanteMs + 999) / 1000).toInt()
    val descricao = if (segundos == 1) stringResource(R.string.ronda_tempo_descricao_um) else stringResource(R.string.ronda_tempo_descricao, segundos)
    Column(
        // Lido como uma frase só quando o jogador lá chega; não interrompe a leitura da pergunta a cada segundo.
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = descricao },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(stringResource(R.string.ronda_segundos, segundos), style = MaterialTheme.typography.titleLarge)
        LinearProgressIndicator(
            progress = { (restanteMs.toFloat() / duracaoMs).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            // A parte que já passou fica num tom neutro: o destaque é só o tempo que falta.
            trackColor = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}
