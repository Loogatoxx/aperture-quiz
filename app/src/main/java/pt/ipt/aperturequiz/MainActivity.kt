package pt.ipt.aperturequiz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.ipt.aperturequiz.ui.tema.TemaApertureQuiz

/**
 * A única atividade da aplicação. Toda a interface é desenhada em Jetpack Compose, sem ficheiros XML
 * de layout e sem WebView.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Desenha por baixo das barras do sistema; o Scaffold devolve as margens a respeitar.
        enableEdgeToEdge()
        setContent {
            TemaApertureQuiz {
                EcraProvisorio()
            }
        }
    }
}

/** Ecrã da etapa E2: só confirma que a aplicação compila, instala e abre. */
@Composable
fun EcraProvisorio() {
    Scaffold(modifier = Modifier.fillMaxSize()) { margens ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(margens)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.provisorio_titulo),
                style = MaterialTheme.typography.headlineLarge,
            )
            Text(
                text = stringResource(R.string.provisorio_texto),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.provisorio_versao, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun EcraProvisorioPreview() {
    TemaApertureQuiz {
        EcraProvisorio()
    }
}
