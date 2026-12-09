MODO REVISÃO (Antigravity, chamado pelo Claude através de scripts/agy_bridge.sh).
Não alteras NADA: não cries, não edites e não apagues ficheiros. Lê primeiro AGENTS.md e depois só os ficheiros
indicados no pedido. Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um
cenário concreto de falha e a correção proposta. Só assinalas o que verificaste. Responde em português de Portugal.

# Revisão de código — etapa E4 (fluxo do jogo com escolha múltipla)

## Contexto

Aplicação Android nativa (Kotlin + Jetpack Compose), cliente de jogador do Quiz Arena. `docs/protocolo.md` descreve o servidor real (manda sobre o enunciado), `docs/capturas/*.json` têm as mensagens reais e `CLAUDE.md` (secção 5) lista os requisitos do enunciado. As decisões da equipa estão em `docs/decisoes.md` (as n.os 33 a 39 são desta etapa).

A etapa E3 (modelos, HTTP, WebSocket) já foi revista e publicada. A etapa E4 acrescenta o jogo propriamente dito:

- **`jogo/Estados.kt`, `jogo/Eventos.kt`, `jogo/Redutor.kt`** — máquina de estados. `reduzir(estado, evento, agoraMs)` é uma função sem efeitos que devolve o estado seguinte e uma lista de efeitos.
- **`jogo/MotorJogo.kt`** — executa os efeitos: pedidos HTTP, ligação WebSocket, temporizadores. Uma fila, uma corrotina.
- **`ui/JogoViewModel.kt`, `ui/AppJogo.kt`, `ui/Textos.kt`, `ui/ecras/*.kt`, `ui/componentes/*.kt`** — ecrãs simples (o aspeto final é de outra etapa), `res/values/strings.xml`, `MainActivity.kt`, `app/src/debug/res/xml/network_security_config.xml`.
- **Testes** em `app/src/test/java/pt/ipt/aperturequiz/jogo/`: `RedutorTest`, `PartidasReaisTest` (repete as capturas), `MotorJogoTest` (relógio virtual), `PartidaDePontaAPontaTest` (MockWebServer).
- Pequenas alterações em `rede/ApiQuiz.kt` e `rede/LigacaoJogo.kt`: passaram a implementar as interfaces `PedidosQuiz` e `Ligacao`.

O Circuito de Energia ainda não se joga (é a etapa seguinte): nesta etapa a ronda de circuito mostra um texto provisório, mas a máquina de estados já trata `NosAtivados`, `MetaConcluida`, `circuit_score` e os efeitos `IniciarCircuito` e `PararCircuito`.

A aplicação já foi jogada num telemóvel real, contra o servidor real e contra o servidor de ensaio. Preciso de uma revisão independente antes de fechar a etapa. **Não alteres ficheiros.**

## O que procurar, por ordem de importância

**A. Regras do enunciado e do protocolo real** (`CLAUDE.md`, secção 5; `docs/protocolo.md`, secções 2 e 11). Para cada uma, diz se o código a cumpre e onde:

- `join` logo após abrir; nome nunca vazio nem só com espaços;
- `answer` com o `id` da opção, uma única vez, com bloqueio imediato; correção só em `round_end`;
- eventos com `round_idx` de outra ronda descartados em silêncio; tipos de mensagem desconhecidos ignorados;
- `lobby` nunca muda de ecrã nem altera pontuações visíveis a meio de uma ronda, e é ignorado depois de `game_over` (tal como `player_left`);
- pontuações nunca recalculadas, só ordenadas;
- botão «Começar Jogo» só para quem criou a sala na aplicação; 403 na criação mostra «Código de criação inválido»;
- mensagens em português para sala inexistente, sala cheia, sessão terminada, sessão expirada; erros `error` como aviso discreto, exceto antes de `state`;
- sem retentativas infinitas; sempre um caminho de volta ao início; o WebSocket nunca é fechado por iniciativa da aplicação a meio de um jogo, e sair pede confirmação;
- pódio com botão que fecha com 1000 e volta ao início; classificação final recuperada por HTTP quando a ligação cai no fim;
- «Tipo não suportado nesta versão» para tipos desconhecidos (incluindo `true_false`);
- `circuit_result` uma única vez, só ao concluir, com `activated` inteiro;
- texto do servidor sempre como texto simples; só a permissão INTERNET; nenhuma WebView.

**B. Erros na máquina de estados (`Redutor.kt`).** Procura sequências de eventos, plausíveis num servidor real ou numa rede má, que deixem a aplicação num estado errado ou preso:

- estados de onde não se sai (por exemplo `aArrancar` para sempre, `AEsperaDeRonda` que nunca avança, religação que não termina);
- corridas entre a resposta HTTP e as mensagens do WebSocket (criação, verificação, arranque, recuperação da classificação);
- mensagens fora de ordem: `round_start` antes de `state`, `round_end` sem `round_start`, `game_over` a meio de uma religação, `state` inesperado;
- a regra da decisão n.º 35 (repetir a resposta só se não foi confirmada): pode levar a duas respostas na mesma ligação, ou a uma resposta enviada depois do prazo?
- `reentrou` e `tentativaFalhada`: a contagem de tentativas, o `PrazoDeEntradaEsgotado` de uma tentativa antiga, o aviso de pontos perdidos;
- `pontosConhecidos` com dois jogadores com o mesmo nome.

**C. Erros no motor (`MotorJogo.kt`) e no ViewModel.** Concorrência (o que é mexido fora da corrotina do motor?), eventos de ligações antigas, temporizadores que sobrevivem ao que deviam, pedidos cancelados a meio, fugas de ligações ou corrotinas, o que acontece em `onCleared` e quando a aplicação vai para segundo plano. O `encerrar()` é seguro chamado da thread principal?

**D. Ecrãs (Compose).** Estado que se perde ou fica desatualizado (recomposição, `rememberSaveable`, recriação da atividade), o botão de voltar em cada ecrã, o diálogo de saída, o temporizador (`produceState` com `SystemClock`), o teclado a tapar o botão principal, textos cortados com letra grande, alvos de toque pequenos, o que um leitor de ecrã lê. `SoCodigoDeSala` (`InputTransformation`) e `EscondeOTexto` (`OutputTransformation`) estão bem feitos? Há algum caso em que o código de criação fique visível ou guardado sem querer?

**E. Testes.** Que regras da área A não têm teste? Há testes que possam falhar por tempos numa máquina lenta (`PartidaDePontaAPontaTest` usa tempo real)? Os testes com relógio virtual testam mesmo o que o nome diz?

**F. Qualidade.** Código morto, comentários que não correspondem ao código, complexidade a mais para dois estudantes lerem, e português que não seja de Portugal (nos comentários e em `strings.xml`).

## Formato da resposta

Cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, um cenário concreto de falha (a sequência de eventos) e a correção proposta. Só o que verificaste no código. Para a área A, uma linha por regra: cumpre ou não cumpre, e onde. Termina com o resumo dos achados por gravidade.
