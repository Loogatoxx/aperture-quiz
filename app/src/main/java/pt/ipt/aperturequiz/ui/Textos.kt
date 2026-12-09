package pt.ipt.aperturequiz.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import pt.ipt.aperturequiz.R
import pt.ipt.aperturequiz.jogo.Aviso
import pt.ipt.aperturequiz.jogo.AvisoBreve

/** A frase, em português, que explica porque se voltou ao ecrã inicial. */
@Composable
fun textoDoAviso(aviso: Aviso): String = when (aviso) {
    Aviso.SalaInexistente -> stringResource(R.string.aviso_sala_inexistente)
    Aviso.SalaCheia -> stringResource(R.string.aviso_sala_cheia)
    Aviso.SessaoExpirada -> stringResource(R.string.aviso_sessao_expirada)
    Aviso.CodigoDeCriacaoInvalido -> stringResource(R.string.aviso_codigo_de_criacao_invalido)
    Aviso.NivelIndisponivel -> stringResource(R.string.aviso_nivel_indisponivel)
    Aviso.SemLigacao -> stringResource(R.string.aviso_sem_ligacao)
    Aviso.SemResposta -> stringResource(R.string.aviso_sem_resposta)
    Aviso.LigacaoPerdida -> stringResource(R.string.aviso_ligacao_perdida)
    // Sem texto do servidor, a frase acaba onde deve, em vez de ficar com dois pontos pendurados.
    is Aviso.EntradaRecusada ->
        if (aviso.textoDoServidor.isBlank()) stringResource(R.string.aviso_entrada_recusada_sem_texto) else stringResource(R.string.aviso_entrada_recusada, aviso.textoDoServidor)
    Aviso.AplicacaoReaberta -> stringResource(R.string.aviso_aplicacao_reaberta)
    is Aviso.ErroDoServidor ->
        if (aviso.estadoHttp != null) stringResource(R.string.aviso_erro_do_servidor, aviso.estadoHttp) else stringResource(R.string.aviso_erro_do_servidor_sem_codigo)
}

/**
 * A frase de um aviso discreto. Os erros de validação que o enunciado enumera têm tradução; os
 * outros mostram o texto do servidor tal como veio, sempre como texto simples.
 */
fun textoDoAvisoBreve(contexto: Context, aviso: AvisoBreve): String = when (aviso) {
    is AvisoBreve.ErroDoServidor -> {
        val texto = aviso.textoDoServidor.lowercase()
        when {
            "round expired" in texto -> contexto.getString(R.string.breve_ronda_expirada)
            "already answered" in texto -> contexto.getString(R.string.breve_ja_respondida)
            "invalid option" in texto -> contexto.getString(R.string.breve_opcao_invalida)
            "answer required" in texto -> contexto.getString(R.string.breve_resposta_em_falta)
            aviso.textoDoServidor.isBlank() -> contexto.getString(R.string.breve_erro_do_servidor_sem_texto)
            else -> contexto.getString(R.string.breve_erro_do_servidor, aviso.textoDoServidor)
        }
    }
    is AvisoBreve.ArranqueFalhou ->
        if (aviso.estadoHttp != null) contexto.getString(R.string.breve_arranque_falhou, aviso.estadoHttp) else contexto.getString(R.string.breve_arranque_sem_ligacao)
    AvisoBreve.PontosPerdidos -> contexto.getString(R.string.breve_pontos_perdidos)
}
