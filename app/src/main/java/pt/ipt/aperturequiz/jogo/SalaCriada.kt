package pt.ipt.aperturequiz.jogo

/**
 * A última sala criada nesta aplicação, e quando foi criada.
 *
 * O botão «Começar Jogo» é só de quem criou a sala na aplicação. Sem esta lembrança, bastava essa
 * pessoa sair do lobby, ou o Android fechar a aplicação, para a sala ficar sem ninguém que a pudesse
 * começar: ao reentrar com o código era um jogador como os outros. Com ela, quem reentra na sala
 * que criou continua a ser quem a começa.
 *
 * Quem cria a sala é a aplicação, não o nome: o servidor não tem contas, e o nome é só o que os
 * outros veem. Por isso não se compara o nome (quem corrigisse o seu ao reentrar perdia o botão).
 */
data class SalaCriada(val codigo: String, val criadaEmMs: Long)

/**
 * Durante quanto tempo vale a lembrança: a validade de uma sala no servidor (duas horas, o
 * `expires_at` medido em `docs/protocolo.md`). Passado esse tempo a sala já não existe, e o servidor
 * pode vir a dar o mesmo código a uma sala de outra pessoa.
 */
const val VALIDADE_DA_SALA_CRIADA_MS: Long = 2 * 60 * 60 * 1000L

/**
 * O código que o jogador escreveu é o desta sala, e ela ainda está dentro da validade? Compara-se
 * como o jogo guarda os códigos: sem espaços à volta e em maiúsculas.
 */
fun SalaCriada?.eEsta(codigoEscrito: String, agoraMs: Long): Boolean =
    this != null && codigo.isNotEmpty() && codigoEscrito.trim().uppercase() == codigo && agoraMs - criadaEmMs in 0 until VALIDADE_DA_SALA_CRIADA_MS

/**
 * O código da sala que o servidor acabou de criar a pedido desta aplicação, se foi isso que esta
 * mudança de estado trouxe. Sabe-se logo que o servidor responde, ainda antes de se entrar nela.
 * (Reentrar na sala que se criou não conta: essa já estava criada.)
 */
val Passagem.salaAcabadaDeCriar: String?
    get() = depois.salaCriadaAqui.takeIf { (antes as? EstadoJogo.AEntrar)?.passo == PassoDeEntrada.A_CRIAR_SALA }

/**
 * O código da sala criada nesta aplicação que o jogador acabou de deixar sem ter chegado ao pódio
 * (saiu do lobby ou do jogo, ou nem chegou a entrar porque a ligação falhou). É um candidato a
 * «sala para onde voltar»: só vale se, depois desta mesma mudança, a sala continuar lembrada
 * ([depoisDe]). Se o servidor a deu por inexistente, por exemplo, o código vem na mesma, mas a
 * lembrança já se apagou e não há para onde voltar.
 */
val Passagem.salaCriadaDeixada: String?
    get() = antes.salaCriadaAqui.takeIf { depois is EstadoJogo.Inicio && antes !is EstadoJogo.Podio }

/** A sala de que esta mudança de estado trata: aquela em que se estava, ou em que se tentava entrar. */
private val Passagem.codigoEmCausa: String?
    get() = (antes as? EstadoJogo.AEntrar)?.codigo ?: antes.salaAtual?.sessao?.codigo

/**
 * A lembrança depois de uma mudança de estado do jogo.
 *
 * - A sala que o servidor acabou de criar passa a ser a lembrada (só se guarda a última).
 * - A sala lembrada esquece-se quando o servidor a dá por terminada (chegou-se ao pódio dela) ou
 *   por desaparecida (sala inexistente, sessão expirada): já não há nada para começar, e o código
 *   pode vir a ser de outra sala.
 *
 * Um caso fica lembrado de propósito: a ligação cai, o servidor diz que o jogo acabou e o pedido da
 * classificação falha a seguir (volta-se ao início sem pódio). O caminho de volta que o ecrã
 * oferece leva então à classificação final («Esta sessão já terminou»), e é aí que a sala se esquece.
 *
 * Limites conhecidos, aceites (decisão n.º 57): a validade conta-se pelo relógio do telemóvel, o
 * único que sobrevive ao fecho da aplicação, e um relógio acertado para trás estica-a; e a
 * religação automática, com a aplicação aberta, não volta a conferir a validade. Em ambos os casos
 * só haveria engano se o servidor desse o mesmo código de cinco caracteres a outra sala nesse
 * intervalo, e a consequência seria o botão de começar aparecer numa sala alheia.
 */
fun SalaCriada?.depoisDe(passagem: Passagem, agoraMs: Long): SalaCriada? {
    passagem.salaAcabadaDeCriar?.let { return SalaCriada(it, agoraMs) }
    if (this == null || passagem.codigoEmCausa != codigo) return this
    val depois = passagem.depois
    val acabou = depois is EstadoJogo.Podio
    val desapareceu = depois is EstadoJogo.Inicio && (depois.aviso == Aviso.SalaInexistente || depois.aviso == Aviso.SessaoExpirada)
    return if (acabou || desapareceu) null else this
}
