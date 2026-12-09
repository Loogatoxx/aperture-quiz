MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão — correções saídas dos testes no telemóvel (etapa E8)

## Contexto

Aperture Quiz: cliente Android (Kotlin + Jetpack Compose) do jogo Quiz Arena. As regras do projeto estão em `CLAUDE.md` (secção 5: requisitos do enunciado) e as decisões em `docs/decisoes.md`.

Na noite de 9 de dezembro a aplicação foi testada num telemóvel real (Honor, Android 16) contra `scripts/servidor_de_ensaio.py`. Os testes mostraram dois defeitos pequenos, corrigidos pelo Claude. Esta revisão é sobre essas correções. **As alterações estão na pasta de trabalho, ainda sem commit: `git diff` mostra tudo** (sete ficheiros de código e dois documentos).

### Defeito 1 — a sala ficava sem ninguém que a pudesse começar

O botão «Começar Jogo» só aparece a quem criou a sala na aplicação (`Sessao.criador`). Se essa pessoa saísse do lobby, ou se o Android fechasse a aplicação com ela no lobby, ao reentrar com o código era um jogador como os outros: ninguém conseguia arrancar o jogo, e o aviso de reabertura não o dizia.

Correção (decisão n.º 57):

- `jogo/Eventos.kt`: `Evento.PedirEntrada(nome, codigo, criador = false)`.
- `jogo/Redutor.kt` (`noInicio`): `AEntrar(..., criador = evento.criador, ...)`.
- `jogo/Estados.kt`: `EstadoJogo.salaCriadaAqui` (o código da sala que o estado mostra ter sido criada nesta aplicação) e `eASalaCriadaAqui(codigoEscrito, salaCriada)`.
- `ui/JogoViewModel.kt`: guarda o código da última sala criada em `SavedStateHandle` (`CHAVE_SALA_CRIADA`), a partir de `motor.passagens`; `entrar()` envia `criador = eASalaCriadaAqui(...)`; o campo do código da sala passa a ficar com o código da sala em que se está.
- `res/values/strings.xml`: `saida_do_lobby_texto` deixou de dizer que quem volta a entrar é «um jogador qualquer».
- `RedutorTest.kt`: dois testes novos.

### Defeito 2 — o botão «Sair do jogo» saltava de sítio

No ecrã da pergunta, a linha «N de M já responderam» só aparecia quando chegava a primeira contagem do servidor e empurrava o botão de sair para baixo nesse instante.

Correção: em `ui/ecras/EcrasDeRonda.kt` (`Pergunta`), a linha existe desde o início da ronda, vazia até haver contagem (e sem semântica enquanto está vazia).

### Já verificado pelo Claude

277 testes unitários a passar, lint sem erros, cinco mutações das linhas novas apanhadas pelos testes. No telemóvel: quem criou a sala sai do lobby e reentra com o código (volta a ter o botão); o processo é morto com `am kill` no lobby, a aplicação reabre e, ao reentrar, o botão volta; o botão de sair fica na mesma posição com e sem contagem.

## Três tarefas distintas

**1. Erros nas correções.** Lê o `git diff` e os ficheiros à volta.

- `JogoViewModel.kt`: o coletor de `motor.passagens` e `entrar()` leem e escrevem `SavedStateHandle` na thread certa? Há algum caminho em que a sala criada não fique guardada (por exemplo, a entrada falhar logo a seguir à criação) ou em que fique guardada uma sala que a aplicação não criou?
- O `criador = true` enviado em `PedirEntrada` pode dar o botão «Começar Jogo» a quem não deve? Pensa em: código escrito com outra capitalização ou espaços; sala antiga já terminada ou expirada; reentrada a meio do jogo; religação; duas salas criadas de seguida; o campo do código alterado pela própria aplicação enquanto se está na sala.
- A linha nova no coletor de `motor.estado` que escreve no campo `formulario.codigoDaSala`: algum efeito indesejado (cursor, transformação de entrada `SoCodigoDeSala`, código do servidor com tamanho diferente de 5, escrita fora da thread principal, ciclo de recomposição)?
- O coletor de `passagens` continua a limpar o código de criação nos mesmos casos de antes? Passa a limpá-lo em algum caso novo indesejado?
- `EcrasDeRonda.kt`: um `Text("")` ocupa mesmo a altura de uma linha no Compose (Material 3)? `clearAndSetSemantics { }` num texto vazio é a forma certa de o esconder do TalkBack? Há algum efeito na ordem de leitura ou na região viva do texto anterior?
- Os dois testes novos verificam o que dizem? Falta algum caso importante?

**2. Conformidade com o enunciado.** Em `CLAUDE.md`, secção 5: «O botão "Começar Jogo" (`POST /api/sessions/{code}/start`) só aparece a quem criou a sala na própria aplicação.» A correção respeita esta regra à letra e no espírito? Há algum outro requisito da secção 5 (sessão e HTTP, WebSocket, resultados e erros) que estas alterações possam ter estragado?

**3. Coerência entre documentos e código.** `docs/decisoes.md` (n.º 57, e as n.os 55 e 56, que falam do mesmo assunto), `README.md` (funcionalidades 2 e 5) e os textos em `res/values/strings.xml` (`saida_do_lobby_*`, `aviso_aplicacao_reaberta`) dizem o que o código faz agora? Algum sítio que ainda descreva o comportamento antigo («entra como um jogador qualquer»)?

## Formato da resposta

Cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, um cenário concreto e a correção proposta. Só o que verificaste no código. Termina com o resumo por gravidade e diz, para cada um dos dois defeitos, se o dás por resolvido.
