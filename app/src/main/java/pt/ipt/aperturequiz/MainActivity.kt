package pt.ipt.aperturequiz

import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import pt.ipt.aperturequiz.jogo.circuito.AcelerometroDoTelemovel
import pt.ipt.aperturequiz.rede.Servidor
import pt.ipt.aperturequiz.ui.AppJogo
import pt.ipt.aperturequiz.ui.JogoViewModel
import pt.ipt.aperturequiz.ui.som.SomDoTelemovel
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
        // Nada do que se escreve nesta aplicação é para os gestores de palavras-passe guardarem
        // ou preencherem: nem o nome, nem os códigos.
        window.decorView.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        val endereco = enderecoDeEnsaio() ?: Servidor.endereco
        setContent {
            TemaApertureQuiz {
                // O que o ViewModel guarda vem do contexto da aplicação, nunca deste ecrã: ele vive mais tempo.
                AppJogo(viewModel(factory = viewModelFactory { initializer { JogoViewModel(endereco, AcelerometroDoTelemovel(applicationContext), applicationContext.resources, SomDoTelemovel(applicationContext), createSavedStateHandle()) } }))
            }
        }
    }

    /**
     * Só nas versões de desenvolvimento: deixa apontar a aplicação para o servidor de ensaio que
     * corre no computador (`scripts/servidor_de_ensaio.py`), para testar os casos de erro sem
     * incomodar o servidor do docente. Lança-se com
     * `adb shell am start -n pt.ipt.aperturequiz/.MainActivity --es servidor http://127.0.0.1:8080`.
     * Na versão final este caminho não existe: o endereço é sempre o do enunciado.
     */
    private fun enderecoDeEnsaio() = if (BuildConfig.DEBUG) intent?.getStringExtra("servidor")?.toHttpUrlOrNull() else null
}
