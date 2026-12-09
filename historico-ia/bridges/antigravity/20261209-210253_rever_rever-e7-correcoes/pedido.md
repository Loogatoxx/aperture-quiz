MODO REVISÃO (Antigravity, chamado pelo Claude através de scripts/agy_bridge.sh).
Não alteras NADA: não cries, não edites e não apagues ficheiros. Lê primeiro AGENTS.md e depois só os ficheiros
indicados no pedido. Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um
cenário concreto de falha e a correção proposta. Só assinalas o que verificaste. Responde em português de Portugal.

# Segunda verificação — correções da etapa E7 (som)

## Contexto

A tua revisão anterior da etapa E7 está em `historico-ia/bridges/antigravity/20261209-203818_rever_rever-e7-som/resposta.md` (4 achados altos, 6 médios, 5 baixos). Foram todos tratados. Esta verificação é sobre as correções: estão certas, estão completas e não estragaram nada? Continua a não haver telemóvel ligado: a tua leitura é a única verificação da parte que fala com o Android. **Não alteres ficheiros.**

O que mudou desde essa revisão (pasta de trabalho, ainda sem commit):

| Achado | Correção | Onde |
|---|---|---|
| Alto: corrida entre `onCleared()`/`libertar()` e a fila do som | O `SomDoTelemovel` passou a ter a sua própria fila (um executor de uma thread só); tudo o que toca corre lá, incluindo a libertação, que entra atrás do que estiver a meio; uma marca `libertado` | `ui/som/SomDoTelemovel.kt`, `ui/JogoViewModel.kt` |
| Alto: foco de áudio abandonado em perdas momentâneas | Três casos distintos: perda por momentos (pausa, mantém o foco, retoma com `GAIN`), perda de vez (para e só volta na espera seguinte) e paragens voluntárias (abandona) | `SomDoTelemovel.kt` (`pedidoDeVez`, `suspenderMusica`, `retomarMusica`), `jogo/Sons.kt` (`DiretorDeSom`) |
| Alto: `MediaPlayer` sem recuperação após erro; foco retido | `setOnErrorListener`; em qualquer falha o leitor é libertado e o foco largado (`porLeitorDeParte`); da vez seguinte cria-se outro | `SomDoTelemovel.kt` |
| Alto: Opus em `.ogg` no `SoundPool` em API 26–28 | Todos os sons passaram a WAV PCM (um canal, 16 bits, 22 050 Hz), gerados só com Python | `scripts/gerar_sons.py`, `app/src/main/res/raw/*.wav` |
| Médio: `seekTo(0)` seguido de `start()` | O leitor volta ao princípio ao parar; ao começar já lá está | `SomDoTelemovel.kt` (`pararMusica`) |
| Médio: chamadas e assistente não detetados | `AudioManager.mode` e mais usos (`ALARM`, `ASSISTANT`, `ASSISTANCE_ACCESSIBILITY`) | `SomDoTelemovel.kt` (`outroSomATocar`) |
| Médio: disco e `load` na thread principal | A preferência lê-se e os efeitos abrem-se na fila do som; `somLigado` é `null` até se saber | `SomDoTelemovel.kt`, `JogoViewModel.kt`, `ui/ecras/EcraInicial.kt` |
| Médio: a descida de volume travava o coletor; sons perdidos ou sobrepostos | A descida corre à parte, sem bloquear; o motor publica cada mudança de estado num canal (`MotorJogo.passagens`), sem perdas; toque e confirmação juntos soam uma vez; circuito concluído não volta a soar no fim da ronda | `jogo/MotorJogo.kt`, `jogo/Sons.kt`, `SomDoTelemovel.kt` |
| Médio: o teste do gerador não validava o que dizia; reprodutibilidade | O teste compara os ficheiros da aplicação, byte a byte, com uma geração nova; sem `ffmpeg`, os ficheiros são iguais em qualquer máquina | `scripts/testes/testar_gerar_sons.py`, `scripts/gerar_sons.py` |
| Baixo: recriação da atividade reiniciava a música | `ON_STOP` ignorado quando `isChangingConfigurations` | `ui/AppJogo.kt` |
| Baixo: `Handler` do foco; limpeza ao parar | `Handler(Looper.getMainLooper())`; a descida corre no âmbito do próprio `SomDoTelemovel`, que só é cancelado ao libertar | `SomDoTelemovel.kt` |
| Baixo: música numa sala já terminada | `temMusica()` devolve `false` nesse caso | `jogo/Sons.kt` |
| Baixo: semântica e margem do interruptor | A ajuda faz parte do interruptor; margem dentro da área de toque | `ui/ecras/EcraInicial.kt` (`BotaoDeSom`) |
| Baixo: normalização antes dos fades; comentário | Normaliza no fim; comentário corrigido | `scripts/gerar_sons.py` |

## Três tarefas distintas

**1. Erros no `SomDoTelemovel.kt` e na ligação ao `JogoViewModel.kt`**, linha a linha:
- A fila: `Executors.newSingleThreadScheduledExecutor` + `asCoroutineDispatcher()` + um `CoroutineScope` próprio para a descida de volume. Todas as leituras e escritas de `leitor`, `temAVez`, `descida`, `efeitos`, `idDoEfeito` e `libertado` acontecem mesmo nessa thread? (Atenção aos ouvintes: erro do `MediaPlayer`, foco, `SoundPool`, recetor do modo silencioso.) A ordem dos inicializadores da classe está certa (a tarefa `abrirEfeitos` é posta na fila dentro do `init`)?
- `libertar()`: chamado na thread principal em `onCleared()`, com o `viewModelScope` já cancelado. O que acontece às corrotinas do ViewModel que estavam na fila do som? Depois de `executor.shutdown()`, alguma tarefa rejeitada rebenta (`RejectedExecutionException`) em vez de ser ignorada? Fica alguma coisa a tocar ou por libertar em algum cenário (por exemplo, `MediaPlayer.create` a meio)? A thread acaba?
- A máquina de estados do foco entre `SomDoTelemovel` e `DiretorDeSom`: percorre as sequências `GAIN` pedido → `LOSS_TRANSIENT` → `GAIN`; → `LOSS`; → `LOSS_TRANSIENT` → mudança de estado do jogo → `GAIN`; `CAN_DUCK`; perda durante a descida de volume; `musica(true)` durante a descida. Em alguma delas a música fica a tocar quando não devia, calada quando devia tocar, ou o foco fica retido ou pedido duas vezes?
- `pararMusica()`: `pause()` seguido de `seekTo(0)` deixa o leitor pronto a recomeçar do princípio em todas as versões? O `MediaPlayer` com um WAV em `res/raw` e `isLooping = true`: algum problema conhecido?
- `SoundPool` com WAV PCM de 22 050 Hz, mono, 16 bits: abre e toca da API 26 à 37? Com `rate` até 2,0? O `som_toque` tem 0,09 s (1 984 amostras): é curto de mais para algum telemóvel?
- `outroSomATocar`: `AudioManager.mode` e os usos escolhidos. Incluir `USAGE_ASSISTANCE_ACCESSIBILITY` pode impedir a música de alguma vez começar para quem usa TalkBack? E `USAGE_UNKNOWN` apanha sons do próprio sistema (toques no ecrã, teclado) que bloqueiem a música sem razão?
- `JogoViewModel`: a ordem em `init` (ler a escolha, `ligar(confirmar = false)`, depois recolher `passagens`); `alternarSom` antes de a escolha estar lida; o canal `passagens` com capacidade 64 e `DROP_OLDEST`.
- `AppJogo`: `LocalActivity.current?.isChangingConfigurations` lido dentro de `ON_STOP`: nesse instante o valor já está certo?

**2. Erros na parte sem Android** (`jogo/Sons.kt`, `jogo/MotorJogo.kt`, `SonsTest.kt`, o teste novo em `MotorJogoTest.kt`). O `DiretorDeSom` tem algum estado de onde não sai, ou em que pede à saída uma coisa impossível? `passagens` muda alguma coisa no comportamento do motor (ordem, desempenho com `progress` a 12,5 por segundo)? Os testes verificam o que dizem?

**3. Coerência entre documentos e código.** `docs/decisoes.md` (n.os 51 a 53), `docs/direcao-artistica.md` (secção «O que ficou na etapa E7»), `docs/plano.md` (linha da E7), `README.md` e `historico-ia/geracoes.md` dizem o que o código faz? Algum número, nome de ficheiro ou comentário no código que tenha ficado desatualizado (procura restos de «.ogg», «Opus», «ffmpeg», «botão de som»)?

No fim, diz para cada um dos 15 achados da primeira revisão se o dás por resolvido.

## Formato da resposta

Cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, um cenário concreto e a correção proposta, com a fonte quando for comportamento do Android. Só o que verificaste. Termina com o resumo por gravidade.
