package pt.ipt.aperturequiz.ui.componentes

import android.content.res.Resources
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import pt.ipt.aperturequiz.R

/**
 * As imagens das peças do Circuito de Energia, já abertas e prontas a desenhar. São imagens geradas,
 * com fundo transparente. Quase todas são a uma só cor, e quem as desenha é que lhes dá a cor do
 * tema; os sóis dos nós (apagado e aceso) e a meta (fechada e aberta) já vêm com as suas cores
 * (decisões n.º 60 e 63).
 */
class PecasDoCircuito(
    val solApagado: ImageBitmap,
    val solAceso: ImageBitmap,
    val visor: ImageBitmap,
    val anel: ImageBitmap,
    val metaFechada: ImageBitmap,
    val metaAberta: ImageBitmap,
    val esfera: ImageBitmap,
    val carta: ImageBitmap,
)

/**
 * Abre as oito imagens. Demora umas dezenas de milissegundos, por isso faz-se uma só vez, fora da
 * thread principal, quando a aplicação arranca (ver `JogoViewModel.pecasDoCircuito`), e não ao
 * entrar numa ronda, que tem o tempo contado.
 */
fun carregarPecasDoCircuito(recursos: Resources): PecasDoCircuito = PecasDoCircuito(
    solApagado = ImageBitmap.imageResource(recursos, R.drawable.sol_apagado),
    solAceso = ImageBitmap.imageResource(recursos, R.drawable.sol_aceso),
    visor = ImageBitmap.imageResource(recursos, R.drawable.visor),
    anel = ImageBitmap.imageResource(recursos, R.drawable.anel),
    metaFechada = ImageBitmap.imageResource(recursos, R.drawable.meta_fechada),
    metaAberta = ImageBitmap.imageResource(recursos, R.drawable.meta_aberta),
    esfera = ImageBitmap.imageResource(recursos, R.drawable.esfera),
    carta = ImageBitmap.imageResource(recursos, R.drawable.arena_carta),
)
