package pt.ipt.aperturequiz.jogo

import pt.ipt.aperturequiz.modelo.DesafioCircuito
import pt.ipt.aperturequiz.modelo.DesafioEscolha
import pt.ipt.aperturequiz.modelo.DesafioNaoSuportado
import pt.ipt.aperturequiz.modelo.FaseSala
import pt.ipt.aperturequiz.modelo.InfoSala
import pt.ipt.aperturequiz.modelo.OpcaoCerta
import pt.ipt.aperturequiz.modelo.porPontos
import pt.ipt.aperturequiz.rede.EventoLigacao
import pt.ipt.aperturequiz.rede.FECHO_SALA_INEXISTENTE
import pt.ipt.aperturequiz.rede.FalhaHttp
import pt.ipt.aperturequiz.rede.MensagemServidor
import pt.ipt.aperturequiz.rede.MensagensCliente
import pt.ipt.aperturequiz.rede.Resultado

/*
 * As regras do jogo do lado da aplicação, numa única função sem efeitos: dado o estado atual e um
 * evento, `reduzir` devolve o estado seguinte e a lista do que há a fazer (enviar uma mensagem,
 * abrir a ligação, agendar um prazo). Não fala com a rede nem com o ecrã, por isso testa-se com as
 * mensagens reais do servidor sem telemóvel nenhum. Quem executa os efeitos é o MotorJogo.
 *
 * As regras vêm do enunciado e do que o servidor real faz (docs/protocolo.md, secção 11).
 */

/** Quantas vezes a aplicação tenta religar antes de desistir. Nunca tenta sem fim. */
const val MAXIMO_DE_RELIGACOES: Int = 5

/** Espera antes de cada tentativa de religar: 1, 2, 4, 8 e 8 segundos. */
fun esperaAntesDeReligar(tentativa: Int): Long = 1000L shl (tentativa - 1).coerceIn(0, 3)

/** Quanto se espera, depois de pedir uma ligação, até o servidor confirmar a entrada com `state`. */
const val PRAZO_DE_ENTRADA_MS: Long = 15_000

/**
 * Tempo mínimo entre dois `progress` de rotina. O enunciado pede 10 a 15 por segundo: com 67 ms de
 * intervalo mínimo nunca se passa de 15, aconteça o que acontecer ao ritmo de quem os pede. Quem
 * aplica este limite é o motor, no momento do envio.
 */
const val INTERVALO_MINIMO_ENTRE_PROGRESS_MS: Long = 67

/** Nos últimos instantes da ronda já não se envia `progress`: chegaria depois de o servidor a fechar. */
const val MARGEM_FINAL_DO_PROGRESS_MS: Long = 250

/** Quanto se espera por `round_start` depois de o servidor aceitar o arranque, antes de devolver o botão. */
const val PRAZO_DE_ARRANQUE_MS: Long = 5_000

/** Aplica um evento a um estado. `agoraMs` é o relógio monotónico do telemóvel. */
fun reduzir(estado: EstadoJogo, evento: Evento, agoraMs: Long): Transicao = when (estado) {
    is EstadoJogo.Inicio -> noInicio(estado, evento)
    is EstadoJogo.AEntrar -> aEntrar(estado, evento, agoraMs)
    is EstadoJogo.Podio -> noPodio(estado, evento)
    is EstadoJogo.NoLobby -> naSala(estado, estado.sala, evento, agoraMs)
    is EstadoJogo.EmRonda -> naSala(estado, estado.sala, evento, agoraMs)
    is EstadoJogo.FimDeRonda -> naSala(estado, estado.sala, evento, agoraMs)
    is EstadoJogo.AEsperaDeRonda -> naSala(estado, estado.sala, evento, agoraMs)
}

/** O que se faz sempre que se deixa uma sala, seja por que motivo for. */
private val ARRUMAR = listOf(Efeito.PararCircuito, Efeito.CancelarPendentes)

// ------------------------------------------------------------------------------------------
// Ecrã inicial
// ------------------------------------------------------------------------------------------

private fun noInicio(estado: EstadoJogo.Inicio, evento: Evento): Transicao = when (evento) {
    is Evento.PedirEntrada -> {
        val nome = evento.nome.trim()
        val codigo = evento.codigo.trim().uppercase()
        // O enunciado proíbe nomes vazios ou só com espaços; o ecrã já o impede, aqui é a segunda barreira.
        if (nome.isEmpty() || codigo.isEmpty()) {
            Transicao(estado)
        } else {
            Transicao(EstadoJogo.AEntrar(nome, codigo, criador = evento.criador, passo = PassoDeEntrada.A_VERIFICAR_SALA), listOf(Efeito.VerificarSala(codigo)))
        }
    }
    is Evento.PedirCriacao -> {
        val nome = evento.nome.trim()
        if (nome.isEmpty() || evento.idDoNivel.isEmpty()) {
            Transicao(estado)
        } else {
            Transicao(
                EstadoJogo.AEntrar(nome, codigo = null, criador = true, passo = PassoDeEntrada.A_CRIAR_SALA),
                listOf(Efeito.CriarSala(evento.idDoNivel, evento.codigoDeCriacao?.trim()?.takeIf { it.isNotEmpty() })),
            )
        }
    }
    Evento.DispensarAviso -> Transicao(EstadoJogo.Inicio())
    else -> Transicao(estado)
}

// ------------------------------------------------------------------------------------------
// A entrar numa sala
// ------------------------------------------------------------------------------------------

private fun aEntrar(estado: EstadoJogo.AEntrar, evento: Evento, agoraMs: Long): Transicao {
    fun desistir(aviso: Aviso?, daLigacao: Efeito) = Transicao(EstadoJogo.Inicio(aviso), ARRUMAR + daLigacao)
    fun ligar(codigo: String) = Transicao(
        estado.copy(codigo = codigo, passo = PassoDeEntrada.A_LIGAR),
        listOf(Efeito.AbrirLigacao(codigo), Efeito.AgendarPrazoDeEntrada(PRAZO_DE_ENTRADA_MS)),
    )
    // Depois do `join`, sai-se com um fecho em regra; antes disso basta largar a tentativa de ligação.
    val sairDaLigacao = if (estado.passo == PassoDeEntrada.A_ESPERA_DA_SALA) Efeito.FecharLigacao else Efeito.LargarLigacao

    return when (evento) {
        Evento.CancelarEntrada, Evento.Sair -> desistir(null, sairDaLigacao)

        is Evento.SalaCriada ->
            if (estado.passo != PassoDeEntrada.A_CRIAR_SALA) {
                Transicao(estado)
            } else {
                when (val resultado = evento.resultado) {
                    is Resultado.Sucesso -> ligar(resultado.valor.trim().uppercase())
                    is Resultado.Falha -> desistir(avisoDeCriacao(resultado.falha), Efeito.LargarLigacao)
                }
            }

        is Evento.SalaVerificada ->
            if (estado.passo != PassoDeEntrada.A_VERIFICAR_SALA || evento.codigo != estado.codigo) {
                Transicao(estado) // resposta a um pedido antigo
            } else {
                when (val resultado = evento.resultado) {
                    is Resultado.Sucesso ->
                        if (resultado.valor.fase == FaseSala.TERMINADA) {
                            // O jogo já acabou: mostra-se a classificação sem chegar a entrar na sala.
                            Transicao(EstadoJogo.Podio(resultado.valor.jogadores.porPontos(), OrigemDoPodio.SALA_JA_TERMINADA, estado.nome, sala = null), ARRUMAR)
                        } else {
                            ligar(evento.codigo)
                        }
                    is Resultado.Falha -> when (val falha = resultado.falha) {
                        FalhaHttp.SemLigacao -> desistir(Aviso.SemLigacao, Efeito.LargarLigacao)
                        is FalhaHttp.Recusado -> if (falha.estado == 404) desistir(Aviso.SalaInexistente, Efeito.LargarLigacao) else ligar(evento.codigo)
                        // A verificação é só uma cortesia: se a resposta não se percebe, quem decide é o WebSocket.
                        FalhaHttp.RespostaIlegivel -> ligar(evento.codigo)
                    }
                }
            }

        Evento.PrazoDeEntradaEsgotado ->
            if (estado.passo == PassoDeEntrada.A_LIGAR || estado.passo == PassoDeEntrada.A_ESPERA_DA_SALA) {
                desistir(Aviso.SemResposta, Efeito.LargarLigacao)
            } else {
                Transicao(estado)
            }

        is Evento.DaLigacao -> when (val daLigacao = evento.evento) {
            EventoLigacao.Aberta ->
                if (estado.passo == PassoDeEntrada.A_LIGAR) {
                    // O `join` segue logo que a ligação abre, como manda o enunciado.
                    Transicao(estado.copy(passo = PassoDeEntrada.A_ESPERA_DA_SALA), listOf(Efeito.Enviar(MensagensCliente.join(estado.nome))))
                } else {
                    Transicao(estado)
                }
            is EventoLigacao.Recebida -> {
                val sala = Sala(Sessao(estado.codigo.orEmpty(), estado.nome, estado.criador))
                when (val mensagem = daLigacao.mensagem) {
                    is MensagemServidor.Estado -> entrou(sala, mensagem.sala)
                    // Um erro antes de `state` quer dizer que a entrada falhou (sala cheia, por exemplo).
                    is MensagemServidor.Erro -> desistir(avisoDeEntrada(mensagem.texto), Efeito.FecharLigacao)
                    // O jogo arrancou no instante em que se entrou: a ronda vale como entrada concluída.
                    is MensagemServidor.InicioRonda ->
                        comecarRonda(estado, sala, mensagem, agoraMs).let { it.copy(efeitos = listOf(Efeito.CancelarPrazoDeEntrada) + it.efeitos) }
                    else -> Transicao(estado)
                }
            }
            is EventoLigacao.Fechada ->
                desistir(if (daLigacao.codigo == FECHO_SALA_INEXISTENTE) Aviso.SalaInexistente else Aviso.LigacaoPerdida, Efeito.LargarLigacao)
            is EventoLigacao.Falhou ->
                desistir(
                    when (daLigacao.estadoHttp) {
                        null -> Aviso.SemLigacao
                        // Uma recusa logo à entrada é a outra forma de o servidor dizer que a sala não existe.
                        403, 404 -> Aviso.SalaInexistente
                        else -> Aviso.ErroDoServidor(daLigacao.estadoHttp)
                    },
                    Efeito.LargarLigacao,
                )
        }

        else -> Transicao(estado)
    }
}

private fun avisoDeCriacao(falha: FalhaHttp): Aviso = when (falha) {
    FalhaHttp.SemLigacao -> Aviso.SemLigacao
    is FalhaHttp.Recusado -> when (falha.estado) {
        401, 403 -> Aviso.CodigoDeCriacaoInvalido
        404 -> Aviso.NivelIndisponivel
        else -> Aviso.ErroDoServidor(falha.estado)
    }
    FalhaHttp.RespostaIlegivel -> Aviso.ErroDoServidor(null)
}

private fun salaCheia(textoDoServidor: String): Boolean = textoDoServidor.contains("room full", ignoreCase = true)

private fun avisoDeEntrada(textoDoServidor: String): Aviso =
    if (salaCheia(textoDoServidor)) Aviso.SalaCheia else Aviso.EntradaRecusada(textoDoServidor)

/** Chegou `state` depois do `join`: a entrada está concluída. O ecrã depende da fase da sala. */
private fun entrou(sala: Sala, info: InfoSala): Transicao {
    val comJogadores = sala.copy(jogadores = info.jogadores.map { it.nome })
    return when (info.fase) {
        FaseSala.TERMINADA ->
            // Entrou-se numa sala cujo jogo já acabou: mostra-se a classificação e sai-se logo.
            Transicao(EstadoJogo.Podio(info.jogadores.porPontos(), OrigemDoPodio.SALA_JA_TERMINADA, sala.sessao.nome, sala = null), ARRUMAR + Efeito.FecharLigacao)
        // O desafio da ronda em curso não é reenviado: espera-se pela seguinte.
        FaseSala.A_JOGAR -> Transicao(EstadoJogo.AEsperaDeRonda(comJogadores, info.rondaAtual), listOf(Efeito.CancelarPrazoDeEntrada))
        FaseSala.LOBBY, FaseSala.DESCONHECIDA -> Transicao(EstadoJogo.NoLobby(comJogadores), listOf(Efeito.CancelarPrazoDeEntrada))
    }
}

// ------------------------------------------------------------------------------------------
// Dentro de uma sala: lobby, ronda, fim de ronda, à espera de ronda
// ------------------------------------------------------------------------------------------

private fun naSala(estado: EstadoJogo, sala: Sala, evento: Evento, agoraMs: Long): Transicao {
    val aReligar = sala.religacao != null && !sala.religacao.aRecuperarClassificacao
    return when (evento) {
        // Sair por vontade própria é sempre um fecho em regra, com o código 1000. Se a ligação estava
        // caída, o fecho não faz nada; se uma ligação nova já ia a meio de abrir, é ela que o recebe.
        Evento.Sair, Evento.CancelarEntrada -> Transicao(EstadoJogo.Inicio(), ARRUMAR + Efeito.FecharLigacao)

        is Evento.DaLigacao -> when (val daLigacao = evento.evento) {
            EventoLigacao.Aberta ->
                // Só acontece ao religar: volta a entrar com o mesmo nome.
                if (aReligar) Transicao(estado, listOf(Efeito.Enviar(MensagensCliente.join(sala.sessao.nome)))) else Transicao(estado)
            is EventoLigacao.Fechada, is EventoLigacao.Falhou -> ligacaoPerdida(estado, sala, daLigacao)
            is EventoLigacao.Recebida -> recebida(estado, sala, daLigacao.mensagem, agoraMs)
        }

        is Evento.HoraDeReligar ->
            if (aReligar && sala.religacao?.tentativa == evento.tentativa) {
                // Antes de voltar a entrar, vê-se por HTTP como está a sala: se o jogo acabou
                // entretanto, não se entra (ver `salaVistaAoReligar`). Este passo tem o seu prazo.
                Transicao(estado, listOf(Efeito.VerificarSala(sala.sessao.codigo, evento.tentativa), Efeito.AgendarPrazoDeEntrada(PRAZO_DE_ENTRADA_MS)))
            } else {
                Transicao(estado)
            }

        // Só conta a resposta pedida pela tentativa em curso: a de uma tentativa que já passou do prazo é posta de parte.
        is Evento.SalaVerificada ->
            if (aReligar && evento.tentativa != null && evento.tentativa == sala.religacao?.tentativa) salaVistaAoReligar(estado, sala, evento.resultado) else Transicao(estado)

        // A tentativa de religar ficou sem resposta: conta como falhada.
        Evento.PrazoDeEntradaEsgotado -> if (aReligar) tentativaFalhada(estado, sala, Efeito.LargarLigacao) else Transicao(estado)

        is Evento.ClassificacaoRecuperada ->
            if (sala.religacao?.aRecuperarClassificacao != true) {
                Transicao(estado)
            } else {
                val resultado = evento.resultado
                if (resultado is Resultado.Sucesso && resultado.valor.fase == FaseSala.TERMINADA) {
                    // O jogo acabou enquanto não havia ligação: mostra-se o que o servidor ainda tem.
                    Transicao(EstadoJogo.Podio(resultado.valor.jogadores.porPontos(), OrigemDoPodio.RECUPERADA, sala.sessao.nome, sala = null), ARRUMAR + Efeito.LargarLigacao)
                } else {
                    val expirou = resultado is Resultado.Falha && (resultado.falha as? FalhaHttp.Recusado)?.estado == 404
                    Transicao(EstadoJogo.Inicio(if (expirou) Aviso.SessaoExpirada else Aviso.LigacaoPerdida), ARRUMAR + Efeito.LargarLigacao)
                }
            }

        Evento.PedirArranque ->
            if (estado is EstadoJogo.NoLobby && sala.sessao.criador && !estado.aArrancar && sala.religacao == null) {
                Transicao(estado.copy(aArrancar = true), listOf(Efeito.Arrancar(sala.sessao.codigo)))
            } else {
                Transicao(estado)
            }

        is Evento.ArranqueRespondido -> {
            val resultado = evento.resultado
            when {
                // A ronda já começou (`round_start` chegou primeiro), ou ninguém pediu o arranque.
                estado !is EstadoJogo.NoLobby || !estado.aArrancar -> Transicao(estado)
                resultado is Resultado.Falha -> {
                    val estadoHttp = (resultado.falha as? FalhaHttp.Recusado)?.estado
                    Transicao(estado.copy(aArrancar = false), listOf(Efeito.Avisar(AvisoBreve.ArranqueFalhou(estadoHttp))))
                }
                // Com sucesso, quem muda de ecrã é `round_start`. Se não chegar, o botão volta ao fim de um prazo.
                else -> Transicao(estado, listOf(Efeito.AgendarPrazoDeArranque(PRAZO_DE_ARRANQUE_MS)))
            }
        }

        Evento.PrazoDeArranqueEsgotado ->
            if (estado is EstadoJogo.NoLobby && estado.aArrancar) Transicao(estado.copy(aArrancar = false)) else Transicao(estado)

        is Evento.EscolherOpcao, is Evento.PrazoEsgotado, is Evento.Progresso, is Evento.NosAtivados, is Evento.MetaConcluida ->
            if (estado is EstadoJogo.EmRonda) naRonda(estado, evento, agoraMs) else Transicao(estado)

        else -> Transicao(estado)
    }
}

/** Uma mensagem do servidor, com o jogador dentro de uma sala. */
private fun recebida(estado: EstadoJogo, sala: Sala, mensagem: MensagemServidor, agoraMs: Long): Transicao = when (mensagem) {
    // `lobby` chega sempre que alguém entra, mesmo a meio do jogo. Só atualiza os nomes: nunca muda
    // de ecrã, e as pontuações que traz não são mostradas (revelariam quem acertou antes do fim).
    is MensagemServidor.Lobby -> Transicao(estado.comSala(sala.copy(jogadores = mensagem.jogadores.map { it.nome })))

    is MensagemServidor.JogadorSaiu ->
        if (mensagem.nome == null) Transicao(estado) else Transicao(estado.comSala(sala.copy(jogadores = sala.jogadores - mensagem.nome)))

    is MensagemServidor.Estado ->
        if (sala.religacao != null) reentrou(estado, sala, mensagem.sala, agoraMs) else Transicao(estado.comSala(sala.copy(jogadores = mensagem.sala.jogadores.map { it.nome })))

    is MensagemServidor.Erro -> erroDoServidor(estado, sala, mensagem.texto)

    is MensagemServidor.InicioRonda -> comecarRonda(estado, sala, mensagem, agoraMs)

    is MensagemServidor.FimRonda -> fimDaRonda(estado, sala, mensagem)

    is MensagemServidor.FimJogo ->
        // A lista de `game_over` não vem ordenada: ordena-se aqui. Os pontos são os do servidor.
        Transicao(EstadoJogo.Podio(mensagem.pontuacoes.porPontos(), OrigemDoPodio.FIM_DO_JOGO, sala.sessao.nome, sala.copy(religacao = null)), ARRUMAR)

    is MensagemServidor.RespostaAceite, is MensagemServidor.ContagemRespostas -> if (estado is EstadoJogo.EmRonda) daRonda(estado, mensagem) else Transicao(estado)

    is MensagemServidor.PontosCircuito -> when (estado) {
        is EstadoJogo.EmRonda -> daRonda(estado, mensagem)
        // Se os pontos do circuito chegarem já depois de `round_end`, ainda entram no resultado da ronda.
        is EstadoJogo.FimDeRonda -> {
            val desfecho = estado.resultado.desfecho
            if (desfecho is Desfecho.Circuito && (mensagem.indice == null || mensagem.indice == estado.resultado.indice)) {
                // O servidor só dá pontos de circuito a quem o concluiu: se chegaram, o circuito contou.
                Transicao(estado.copy(resultado = estado.resultado.copy(desfecho = desfecho.copy(concluido = true, pontos = mensagem.pontos))))
            } else {
                Transicao(estado)
            }
        }
        else -> Transicao(estado)
    }

    // Mensagens que não interessam à aplicação, tipos desconhecidos e mensagens ilegíveis: ignoradas.
    MensagemServidor.Pong, MensagemServidor.EstadoCircuito, is MensagemServidor.Desconhecida, is MensagemServidor.Ilegivel -> Transicao(estado)
}

/** Uma mensagem `error` do servidor, com o jogador dentro de uma sala. */
private fun erroDoServidor(estado: EstadoJogo, sala: Sala, texto: String): Transicao {
    if (sala.religacao != null) {
        // Ao religar, um erro antes de `state` quer dizer que não se conseguiu voltar a entrar.
        return if (salaCheia(texto)) {
            Transicao(EstadoJogo.Inicio(Aviso.SalaCheia), ARRUMAR + Efeito.FecharLigacao)
        } else {
            // O mais provável é o servidor ainda não ter dado pela quebra e achar que o nome está
            // em uso: tenta-se outra vez daqui a pouco, enquanto houver tentativas.
            tentativaFalhada(estado, sala, Efeito.FecharLigacao, recusa = texto)
        }
    }
    val aviso = listOf(Efeito.Avisar(AvisoBreve.ErroDoServidor(texto)))
    if (estado is EstadoJogo.EmRonda) {
        val fase = estado.ronda.fase
        if (fase is FaseDaRonda.RespostaEnviada && fase.envio == Envio.ENVIADA) {
            fun contem(parte: String) = texto.contains(parte, ignoreCase = true)
            when {
                // Só acontece com uma resposta repetida depois de uma quebra de ligação: o servidor
                // já a tinha. Fica dada como entregue, sem alarme.
                contem("already answered") -> return Transicao(estado.copy(ronda = estado.ronda.copy(fase = fase.copy(envio = Envio.ACEITE))))
                // O servidor diz que a resposta não serviu: deixa de estar «por confirmar».
                contem("round expired") || contem("invalid option") || contem("answer required") ->
                    return Transicao(estado.copy(ronda = estado.ronda.copy(fase = fase.copy(envio = Envio.RECUSADA))), aviso)
            }
        }
        // O mesmo para o resultado de um circuito que o servidor ainda não confirmou.
        if (fase is FaseDaRonda.CircuitoConcluido && fase.enviada && !fase.confirmada && !fase.recusada) {
            fun contem(parte: String) = texto.contains(parte, ignoreCase = true)
            when {
                // O servidor já o tinha (foi repetido depois de uma quebra de ligação): está entregue.
                contem("already answered") -> return Transicao(estado.copy(ronda = estado.ronda.copy(fase = fase.copy(confirmada = true))))
                // A ronda já tinha fechado do lado do servidor quando o resultado lá chegou: o circuito
                // não conta como concluído, e o resultado não volta a seguir.
                contem("round expired") -> return Transicao(estado.copy(ronda = estado.ronda.copy(fase = fase.copy(recusada = true))), aviso)
            }
        }
    }
    // Aviso discreto: a ligação fica aberta e o ecrã não é interrompido.
    return Transicao(estado, aviso)
}

/** Começa uma ronda. Uma `round_start` repetida ou de uma ronda que já passou é descartada. */
private fun comecarRonda(estado: EstadoJogo, sala: Sala, mensagem: MensagemServidor.InicioRonda, agoraMs: Long): Transicao {
    val ultimaRonda = when (estado) {
        is EstadoJogo.EmRonda -> estado.ronda.indice
        is EstadoJogo.FimDeRonda -> estado.resultado.indice
        else -> null
    }
    if (ultimaRonda != null && mensagem.indice <= ultimaRonda) return Transicao(estado)

    // O servidor só diz quanto dura a ronda: o prazo local conta a partir deste instante.
    val duracaoMs = mensagem.tempoS?.let { (it * 1000).toLong() }
    val ronda = RondaEmCurso(mensagem.indice, mensagem.total, mensagem.desafio, inicioMs = agoraMs, prazoMs = duracaoMs?.let { agoraMs + it })
    val efeitos = buildList {
        // Se isto chegou a meio de uma religação, antes de `state`, a reentrada está feita: o
        // servidor só envia rondas a quem está dentro da sala.
        if (sala.religacao != null) add(Efeito.CancelarPrazoDeEntrada)
        add(Efeito.PararCircuito) // um circuito anterior que tenha ficado a meio
        if (duracaoMs != null) add(Efeito.AgendarPrazo(mensagem.indice, duracaoMs))
        if (mensagem.desafio is DesafioCircuito) add(Efeito.IniciarCircuito(ronda))
    }
    return Transicao(EstadoJogo.EmRonda(sala.copy(religacao = null), ronda), efeitos)
}

/** Chegou `round_end`. Só conta se for o da ronda em que a aplicação está. */
private fun fimDaRonda(estado: EstadoJogo, sala: Sala, mensagem: MensagemServidor.FimRonda): Transicao {
    val classificacao = mensagem.pontuacoes.porPontos()
    // Guarda-se a pontuação deste jogador tal como o servidor a enviou, para comparar se a ligação
    // cair. Se houver mais do que um jogador com o mesmo nome, não se sabe qual é a dele: não se guarda.
    val comOMeuNome = mensagem.pontuacoes.filter { it.nome == sala.sessao.nome }
    val salaAtualizada = when (comOMeuNome.size) {
        0 -> sala
        1 -> sala.copy(pontosConhecidos = comOMeuNome.single().pontos)
        else -> sala.copy(pontosConhecidos = null)
    }
    return when (estado) {
        is EstadoJogo.EmRonda ->
            if (mensagem.indice != estado.ronda.indice) {
                Transicao(estado) // de outra ronda: descartado em silêncio, como manda o enunciado
            } else {
                val resultado = ResultadoDaRonda(mensagem.indice, estado.ronda.total, estado.ronda.desafio, desfecho(estado.ronda, mensagem.certa), classificacao)
                Transicao(EstadoJogo.FimDeRonda(salaAtualizada, resultado), listOf(Efeito.PararCircuito))
            }
        is EstadoJogo.AEsperaDeRonda ->
            if (estado.rondaEmCurso != null && mensagem.indice != estado.rondaEmCurso) {
                Transicao(estado)
            } else {
                // Quem entrou a meio não viu o desafio, mas vê a classificação.
                Transicao(EstadoJogo.FimDeRonda(salaAtualizada, ResultadoDaRonda(mensagem.indice, total = null, desafio = null, Desfecho.SemParticipacao, classificacao)))
            }
        else -> Transicao(estado)
    }
}

/** O que aconteceu ao jogador na ronda, a partir do que ele fez e da resposta certa. Sem contas de pontos. */
private fun desfecho(ronda: RondaEmCurso, certa: OpcaoCerta): Desfecho = when (val desafio = ronda.desafio) {
    is DesafioEscolha -> {
        val enviada = ronda.fase as? FaseDaRonda.RespostaEnviada
        val escolhida = enviada?.let { desafio.opcoes.firstOrNull { opcao -> opcao.id == it.idDaOpcao } }
        // Uma resposta que o servidor recusou não contou: não se diz se estava certa.
        val recusada = enviada?.envio == Envio.RECUSADA
        Desfecho.Escolha(
            escolhida = escolhida,
            textosCertos = certa.textos.ifEmpty { desafio.opcoes.filter { certa.inclui(it.id) }.map { it.texto } },
            acertou = if (escolhida == null || recusada || certa.ids.isEmpty()) null else certa.inclui(escolhida.id),
            recusada = recusada,
        )
    }
    is DesafioCircuito ->
        Desfecho.Circuito(
            // Só conta como concluído se o resultado chegou a seguir para o servidor e ele não o recusou.
            concluido = (ronda.fase as? FaseDaRonda.CircuitoConcluido)?.let { it.enviada && !it.recusada } == true,
            pontos = ronda.pontosDoCircuito,
            nosAtivados = ronda.nosAtivados,
            totalDeNos = desafio.nos.size,
        )
    is DesafioNaoSuportado -> Desfecho.SemParticipacao
}

// ------------------------------------------------------------------------------------------
// Durante uma ronda
// ------------------------------------------------------------------------------------------

/** Ações do jogador, do relógio e do circuito durante uma ronda. */
private fun naRonda(estado: EstadoJogo.EmRonda, evento: Evento, agoraMs: Long): Transicao {
    val ronda = estado.ronda
    val aTempo = ronda.prazoMs == null || agoraMs < ronda.prazoMs
    return when (evento) {
        is Evento.EscolherOpcao -> {
            val desafio = ronda.desafio as? DesafioEscolha
            val daRondaAtual = evento.indiceDaRonda == null || evento.indiceDaRonda == ronda.indice
            val podeResponder = desafio != null && daRondaAtual && ronda.fase == FaseDaRonda.AJogar && aTempo && estado.sala.religacao == null && desafio.opcoes.any { it.id == evento.idDaOpcao }
            if (!podeResponder) {
                Transicao(estado) // segundo toque, toque de uma ronda anterior, tempo esgotado ou sem ligação: ignorado
            } else {
                // A resposta segue uma única vez e os botões ficam logo bloqueados (a fase muda já,
                // sem esperar pela confirmação do servidor).
                Transicao(estado.copy(ronda = ronda.copy(fase = FaseDaRonda.RespostaEnviada(evento.idDaOpcao))), listOf(Efeito.Enviar(MensagensCliente.answer(evento.idDaOpcao))))
            }
        }

        is Evento.PrazoEsgotado ->
            if (evento.indiceDaRonda == ronda.indice && ronda.fase == FaseDaRonda.AJogar) {
                Transicao(estado.copy(ronda = ronda.copy(fase = FaseDaRonda.TempoEsgotado)), listOf(Efeito.PararCircuito))
            } else {
                Transicao(estado)
            }

        is Evento.Progresso -> {
            // A posição só segue enquanto a ronda está aberta para este jogador: depois de concluir,
            // depois de `round_end` (o estado já não é este) ou nos últimos instantes, não.
            val aindaDaTempo = ronda.prazoMs == null || agoraMs < ronda.prazoMs - MARGEM_FINAL_DO_PROGRESS_MS
            val segue = evento.indiceDaRonda == ronda.indice && ronda.fase == FaseDaRonda.AJogar && ronda.desafio is DesafioCircuito &&
                estado.sala.religacao == null && aindaDaTempo
            if (segue) {
                // O estado não muda (o ecrã não tem nada para redesenhar): só sai o pedido de envio.
                Transicao(estado, listOf(Efeito.EnviarPosicao(MensagensCliente.progress(ronda.indice, evento.x, evento.y, evento.ativos, concluido = false))))
            } else {
                Transicao(estado)
            }
        }

        is Evento.NosAtivados ->
            if (evento.indiceDaRonda == ronda.indice && ronda.fase == FaseDaRonda.AJogar && ronda.desafio is DesafioCircuito) {
                Transicao(estado.copy(ronda = ronda.copy(nosAtivados = evento.ativos.size)))
            } else {
                Transicao(estado)
            }

        is Evento.MetaConcluida -> {
            // Conta o instante em que a esfera cumpriu a meta, não aquele em que o aviso foi tratado:
            // quem conclui a 40 ms do fim concluiu dentro do tempo, mesmo que o aviso do
            // temporizador tenha passado à frente na fila.
            val concluiuATempo = ronda.prazoMs == null || evento.instanteMs < ronda.prazoMs
            val podeConcluir = ronda.fase == FaseDaRonda.AJogar || ronda.fase == FaseDaRonda.TempoEsgotado
            // Se já se desistiu de religar, o resultado não tem para onde seguir.
            val semVolta = estado.sala.religacao?.aRecuperarClassificacao == true
            if (evento.indiceDaRonda != ronda.indice || !podeConcluir || ronda.desafio !is DesafioCircuito || !concluiuATempo || semVolta) {
                Transicao(estado) // o resultado do circuito envia-se uma única vez, e só dentro do tempo
            } else {
                val conclusao = Conclusao(evento.ativos, evento.x, evento.y, decorridoMs = (evento.instanteMs - ronda.inicioMs).coerceAtLeast(0), tsMs = evento.tsMs)
                // A meio de uma religação não se envia nada, mesmo que a ligação nova já esteja
                // aberta: o resultado segue uma única vez, quando o servidor confirmar a reentrada.
                val ligado = estado.sala.religacao == null
                Transicao(
                    estado.copy(ronda = ronda.copy(fase = FaseDaRonda.CircuitoConcluido(conclusao, enviada = ligado), nosAtivados = evento.ativos.size)),
                    listOf(Efeito.PararCircuito) + if (ligado) enviosDaConclusao(ronda.indice, conclusao) else emptyList(),
                )
            }
        }

        else -> Transicao(estado)
    }
}

/** O último `progress`, com `done` a `true`, e logo a seguir o `circuit_result`. */
private fun enviosDaConclusao(indiceDaRonda: Int, conclusao: Conclusao): List<Efeito> = listOf(
    Efeito.Enviar(MensagensCliente.progress(indiceDaRonda, conclusao.x, conclusao.y, conclusao.ativos, concluido = true)),
    Efeito.Enviar(MensagensCliente.circuitResult(indiceDaRonda, conclusao.ativos.size, conclusao.decorridoMs, conclusao.x, conclusao.y, conclusao.tsMs)),
)

/** Mensagens do servidor que só fazem sentido durante uma ronda. As de outra ronda são descartadas. */
private fun daRonda(estado: EstadoJogo.EmRonda, mensagem: MensagemServidor): Transicao {
    val ronda = estado.ronda
    return when (mensagem) {
        is MensagemServidor.RespostaAceite -> {
            val fase = ronda.fase
            if ((mensagem.indice != null && mensagem.indice != ronda.indice) || fase !is FaseDaRonda.RespostaEnviada) {
                Transicao(estado)
            } else {
                Transicao(estado.copy(ronda = ronda.copy(fase = fase.copy(envio = if (mensagem.aceite) Envio.ACEITE else Envio.RECUSADA))))
            }
        }
        // `answer_count` não traz o índice da ronda; só se aceita numa ronda que não seja de circuito.
        is MensagemServidor.ContagemRespostas ->
            if (ronda.desafio is DesafioCircuito) Transicao(estado) else Transicao(estado.copy(ronda = ronda.copy(respostas = Respostas(mensagem.respondidas, mensagem.total))))
        is MensagemServidor.PontosCircuito ->
            if ((mensagem.indice != null && mensagem.indice != ronda.indice) || ronda.desafio !is DesafioCircuito) {
                Transicao(estado)
            } else {
                // Os pontos são os que o servidor atribuiu; a aplicação limita-se a guardá-los. A
                // chegada deles confirma que o resultado do circuito foi recebido e aceite: se um
                // erro anterior (em resposta a um `progress` atrasado, por exemplo) o tinha dado como
                // recusado, deixa de estar.
                val fase = (ronda.fase as? FaseDaRonda.CircuitoConcluido)?.copy(confirmada = true, recusada = false) ?: ronda.fase
                Transicao(estado.copy(ronda = ronda.copy(fase = fase, pontosDoCircuito = mensagem.pontos)))
            }
        else -> Transicao(estado)
    }
}

// ------------------------------------------------------------------------------------------
// Quebras de ligação
// ------------------------------------------------------------------------------------------

/** A ligação caiu, ou uma tentativa de religar não chegou a abrir. */
private fun ligacaoPerdida(estado: EstadoJogo, sala: Sala, evento: EventoLigacao): Transicao {
    val salaDesapareceu = (evento is EventoLigacao.Fechada && evento.codigo == FECHO_SALA_INEXISTENTE) ||
        (evento is EventoLigacao.Falhou && (evento.estadoHttp == 403 || evento.estadoHttp == 404))
    if (salaDesapareceu) {
        // A sala existia e deixou de existir: expirou (as salas de teste duram duas horas).
        return Transicao(EstadoJogo.Inicio(Aviso.SessaoExpirada), ARRUMAR + Efeito.LargarLigacao)
    }
    return tentativaFalhada(estado, sala, Efeito.LargarLigacao)
}

/**
 * Conta mais uma tentativa de ligação falhada e decide o passo seguinte: tentar outra vez daqui a
 * pouco ou, esgotadas as tentativas, desistir. `daLigacao` é o que se faz à ligação que falhou.
 */
private fun tentativaFalhada(estado: EstadoJogo, sala: Sala, daLigacao: Efeito, recusa: String? = null): Transicao {
    if (sala.religacao?.aRecuperarClassificacao == true) return Transicao(estado) // já se desistiu de religar
    val tentativa = (sala.religacao?.tentativa ?: 0) + 1
    if (tentativa <= MAXIMO_DE_RELIGACOES) {
        return Transicao(
            estado.comSala(sala.copy(religacao = Religacao(tentativa))),
            listOf(daLigacao, Efeito.CancelarPrazoDeEntrada, Efeito.AgendarReligacao(tentativa, esperaAntesDeReligar(tentativa))),
        )
    }
    // Tentativas esgotadas.
    return if (estado is EstadoJogo.NoLobby) {
        Transicao(EstadoJogo.Inicio(recusa?.let { Aviso.EntradaRecusada(it) } ?: Aviso.LigacaoPerdida), ARRUMAR + daLigacao)
    } else {
        // A meio de um jogo, vê-se primeiro por HTTP se ele entretanto acabou (o enunciado pede que a
        // classificação final se recupere assim quando a ligação cai no fim da partida).
        // Já não se volta a esta ronda: o circuito, se estava a decorrer, para de ler o sensor.
        Transicao(
            estado.comSala(sala.copy(religacao = Religacao(MAXIMO_DE_RELIGACOES, aRecuperarClassificacao = true))),
            listOf(daLigacao, Efeito.CancelarPrazoDeEntrada, Efeito.PararCircuito, Efeito.RecuperarClassificacao(sala.sessao.codigo)),
        )
    }
}

/**
 * A meio de uma religação, o estado da sala visto por HTTP, antes de se abrir a ligação.
 *
 * Se o jogo acabou enquanto não havia ligação, não se volta a entrar: o servidor aceitava o `join`
 * e punha este jogador outra vez na sala, com zero pontos, numa classificação que já estava fechada.
 * Pede-se a classificação final por HTTP, como o enunciado manda.
 */
private fun salaVistaAoReligar(estado: EstadoJogo, sala: Sala, resultado: Resultado<InfoSala>): Transicao {
    val recusa = (resultado as? Resultado.Falha)?.falha as? FalhaHttp.Recusado
    return when {
        resultado is Resultado.Sucesso && resultado.valor.fase == FaseSala.TERMINADA ->
            Transicao(
                estado.comSala(sala.copy(religacao = Religacao(sala.religacao?.tentativa ?: MAXIMO_DE_RELIGACOES, aRecuperarClassificacao = true))),
                listOf(Efeito.CancelarPrazoDeEntrada, Efeito.PararCircuito, Efeito.RecuperarClassificacao(sala.sessao.codigo)),
            )
        // A sala lá está, por começar ou a meio do jogo: volta-se a entrar. O prazo recomeça para a ligação nova.
        resultado is Resultado.Sucesso -> Transicao(estado, listOf(Efeito.AbrirLigacao(sala.sessao.codigo), Efeito.AgendarPrazoDeEntrada(PRAZO_DE_ENTRADA_MS)))
        // A sala deixou de existir.
        recusa?.estado == 404 -> Transicao(EstadoJogo.Inicio(Aviso.SessaoExpirada), ARRUMAR + Efeito.LargarLigacao)
        // Sem rede, ou o servidor a falhar: é uma tentativa perdida.
        else -> tentativaFalhada(estado, sala, Efeito.LargarLigacao)
    }
}

/** Depois de uma quebra, a aplicação voltou a entrar na sala e chegou `state`. */
private fun reentrou(estado: EstadoJogo, sala: Sala, info: InfoSala, agoraMs: Long): Transicao {
    // Quem reentra fica no fim da lista: se houver outro jogador com o mesmo nome, o último é este.
    val meusPontos = info.jogadores.lastOrNull { it.nome == sala.sessao.nome }?.pontos
    val ligada = sala.copy(jogadores = info.jogadores.map { it.nome }, religacao = null, pontosConhecidos = meusPontos)
    // O servidor trata quem reentra como um jogador novo. Só se avisa quando se vê que os pontos
    // baixaram: os do fim da última ronda, mais os do circuito desta, se já tinham chegado.
    val pontosDesteCircuito = (estado as? EstadoJogo.EmRonda)?.ronda?.pontosDoCircuito ?: 0.0
    val antes = (sala.pontosConhecidos ?: 0.0) + pontosDesteCircuito
    val perdeuPontos = antes > 0.0 && (meusPontos ?: 0.0) < antes
    val avisos = if (perdeuPontos) listOf(Efeito.Avisar(AvisoBreve.PontosPerdidos)) else emptyList()
    val base = listOf(Efeito.CancelarPrazoDeEntrada) + avisos

    return when (info.fase) {
        FaseSala.TERMINADA -> Transicao(EstadoJogo.Podio(info.jogadores.porPontos(), OrigemDoPodio.RECUPERADA, sala.sessao.nome, ligada), ARRUMAR + avisos)
        // De volta ao lobby, o botão de começar fica outra vez disponível, mesmo que um arranque tivesse ficado a meio.
        FaseSala.LOBBY, FaseSala.DESCONHECIDA -> Transicao(EstadoJogo.NoLobby(ligada), base + Efeito.PararCircuito)
        FaseSala.A_JOGAR -> when (estado) {
            is EstadoJogo.EmRonda -> {
                // Se os pontos se perderam, os do circuito desta ronda também: deixam de ser mostrados.
                val ronda = if (perdeuPontos) estado.ronda.copy(pontosDoCircuito = null) else estado.ronda
                val mesmaRonda = info.rondaAtual == null || info.rondaAtual == ronda.indice
                val aTempo = ronda.prazoMs == null || agoraMs < ronda.prazoMs
                when {
                    // A ronda mudou enquanto não havia ligação: sem o desafio novo, espera-se pela seguinte.
                    !mesmaRonda -> Transicao(EstadoJogo.AEsperaDeRonda(ligada, info.rondaAtual), base + Efeito.PararCircuito)
                    // A mesma ronda, mas o tempo local já acabou: espera-se por `round_end` sem enviar nada.
                    !aTempo -> {
                        val fase = if (ronda.fase == FaseDaRonda.AJogar) FaseDaRonda.TempoEsgotado else ronda.fase
                        Transicao(estado.copy(sala = ligada, ronda = ronda.copy(fase = fase)), base + Efeito.PararCircuito)
                    }
                    // A mesma ronda continua: retoma-se com o que estava em memória.
                    else -> {
                        val (fase, envios) = porConfirmar(ronda)
                        Transicao(estado.copy(sala = ligada, ronda = ronda.copy(fase = fase)), base + envios)
                    }
                }
            }
            is EstadoJogo.FimDeRonda ->
                if (info.rondaAtual != null && info.rondaAtual > estado.resultado.indice) {
                    // Começou outra ronda entretanto, e o desafio dela não é reenviado.
                    Transicao(EstadoJogo.AEsperaDeRonda(ligada, info.rondaAtual), base)
                } else {
                    Transicao(estado.copy(sala = ligada), base)
                }
            else -> Transicao(EstadoJogo.AEsperaDeRonda(ligada, info.rondaAtual), base)
        }
    }
}

/**
 * O que saiu do telemóvel nesta ronda sem o servidor chegar a confirmar. Depois de uma quebra de
 * ligação não se sabe se chegou, por isso volta a seguir, uma única vez (a fase devolvida fica
 * marcada como reenviada, para uma segunda quebra não repetir o envio). O que já estava confirmado
 * nunca se repete.
 */
private fun porConfirmar(ronda: RondaEmCurso): Pair<FaseDaRonda, List<Efeito>> = when (val fase = ronda.fase) {
    is FaseDaRonda.RespostaEnviada ->
        if (fase.envio == Envio.ENVIADA && !fase.reenviada) {
            fase.copy(reenviada = true) to listOf(Efeito.Enviar(MensagensCliente.answer(fase.idDaOpcao)))
        } else {
            fase to emptyList()
        }
    is FaseDaRonda.CircuitoConcluido -> when {
        // Chegou à meta sem ligação: o resultado segue agora, pela primeira vez.
        !fase.enviada -> fase.copy(enviada = true) to enviosDaConclusao(ronda.indice, fase.conclusao)
        !fase.confirmada && !fase.reenviada && !fase.recusada -> fase.copy(reenviada = true) to enviosDaConclusao(ronda.indice, fase.conclusao)
        else -> fase to emptyList()
    }
    FaseDaRonda.AJogar, FaseDaRonda.TempoEsgotado -> fase to emptyList()
}

// ------------------------------------------------------------------------------------------
// Ecrã final
// ------------------------------------------------------------------------------------------

private fun noPodio(estado: EstadoJogo.Podio, evento: Evento): Transicao = when (evento) {
    // Saída limpa: fecha a ligação com o código 1000 e volta ao início.
    Evento.Sair -> Transicao(EstadoJogo.Inicio(), ARRUMAR + if (estado.sala != null) Efeito.FecharLigacao else Efeito.LargarLigacao)
    // Depois do fim, nada muda o pódio: nem `lobby`, nem `player_left`, nem a ligação a cair.
    else -> Transicao(estado)
}
