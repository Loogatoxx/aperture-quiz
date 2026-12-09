MODO REVISÃO (Antigravity, chamado pelo Claude através de scripts/agy_bridge.sh).
Não alteras NADA: não cries, não edites e não apagues ficheiros. Lê primeiro AGENTS.md e depois só os ficheiros
indicados no pedido. Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um
cenário concreto de falha e a correção proposta. Só assinalas o que verificaste. Responde em português de Portugal.

# Revisão — etapa E7 (som e música)

## Contexto

Aplicação Android nativa (Kotlin + Jetpack Compose, `minSdk` 26, `targetSdk` 37), cliente de jogador do Quiz Arena. A etapa E7 acrescenta som. **Nada disto foi ouvido num telemóvel** (não há nenhum ligado): a tua leitura é a única verificação da parte que fala com o Android, por isso lê-a com especial cuidado. **Não alteres ficheiros.**

O que há de novo (pasta de trabalho, ainda sem commit):

- `scripts/gerar_sons.py` — sintetiza os oito sons por contas (sem modelo nem amostras) e converte-os para OGG com Opus; `scripts/testes/testar_gerar_sons.py`.
- `app/src/main/res/raw/*.ogg` — sete efeitos e `musica_fundo.ogg` (24 s, para repetir; desce ao silêncio no fim e sobe no princípio).
- `app/src/main/java/pt/ipt/aperturequiz/jogo/Sons.kt` — a parte sem Android: `sonsDaPassagem` (que som pede cada mudança de estado), `temMusica`, `velocidadeDoNo`, a interface `SaidaDeSom` e o `DiretorDeSom` (só há som com o botão ligado, a aplicação à vista e o telemóvel fora do modo silencioso). Testes em `app/src/test/.../jogo/SonsTest.kt`.
- `app/src/main/java/pt/ipt/aperturequiz/ui/som/SomDoTelemovel.kt` — `SoundPool` para os efeitos, `MediaPlayer` para a música, foco de áudio, modo silencioso (`ringerMode` e um recetor), preferência guardada em `SharedPreferences`.
- `ui/JogoViewModel.kt` — fila própria para o som (`Dispatchers.Default.limitedParallelism(1)`), ligação ao estado do jogo e aos acontecimentos do telemóvel, `somLigado`, `alternarSom`.
- `ui/ecras/EcraInicial.kt` (`BotaoDeSom`), `ui/AppJogo.kt`, `MainActivity.kt`, `res/values/strings.xml`, `res/drawable-nodpi/icone_som.png` e `icone_sem_som.png`.

Regras do projeto que contam aqui (`CLAUDE.md`): só a permissão `INTERNET`; a aplicação respeita o modo silencioso e tem um botão de som no ecrã inicial; o som é um extra (nada do jogo depende dele).

## Três tarefas distintas

**1. Erros na parte que fala com o Android** (`SomDoTelemovel.kt`, `JogoViewModel.kt`). Confere com a documentação e o código do Android/AndroidX, e diz-me o que está errado ou frágil:
- `SoundPool`: criação e `load` na thread principal quando o ViewModel nasce; `setOnLoadCompleteListener` registado antes dos `load`? o conjunto `prontos`; `play` com `rate` entre 0,5 e 2; `maxStreams`; `release`.
- Ficheiros Opus dentro de `.ogg` em `res/raw`: o `SoundPool` e o `MediaPlayer` tocam-nos em todas as versões da API 26 à 37? O `aapt` guarda `.ogg` sem compressão (necessário para `openRawResourceFd`)? Há algum problema conhecido com sons muito curtos (o `som_toque` tem 0,09 s) ou com a velocidade alterada?
- `MediaPlayer`: `MediaPlayer.create(contexto, resid, atributos, sessão)` fora da thread principal e numa thread sem `Looper`; `isLooping` com Opus (há falha audível entre o fim e o princípio? a faixa desce ao silêncio nesses pontos, de propósito); `seekTo(0)` seguido de `start()`; `pause()`; os passos de volume ao parar; estados de erro (um `MediaPlayer` que entra em erro fica inutilizável: o código recupera?); `release`.
- O `return false` dentro de `runCatching { }` numa função `suspend`: compila e faz o que parece? Alguma exceção de cancelamento engolida por `runCatching` (a `delay` dentro de `pararMusica` está fora dele)?
- Foco de áudio: `AudioFocusRequest` com `AUDIOFOCUS_GAIN` para música de fundo de um jogo é o pedido certo? O ouvinte trata bem `LOSS`, `LOSS_TRANSIENT`, `CAN_DUCK` e `GAIN`? Em que thread chega?
- `activePlaybackConfigurations` para saber se outra aplicação está a tocar: devolve mesmo as reproduções das outras aplicações a uma aplicação sem privilégios? Os «usos» escolhidos fazem sentido? Os nossos próprios sons (uso `GAME`) ficam de fora?
- Modo silencioso: `ringerMode != RINGER_MODE_NORMAL` é a forma certa de «respeitar o modo silencioso» num jogo? `ContextCompat.registerReceiver(..., RECEIVER_NOT_EXPORTED)` recebe `RINGER_MODE_CHANGED_ACTION` (é uma difusão do sistema)? Precisa de alguma permissão? E o «Não incomodar»?
- `SharedPreferences` lido na thread principal ao criar o ViewModel.
- No `JogoViewModel`: as duas corrotinas na fila do som; a ordem em `onCleared` (o âmbito já foi cancelado quando `som.libertar()` corre? pode haver uma ordem a meio?); fugas de memória (o `SomDoTelemovel` guarda só o contexto da aplicação?); o que acontece quando o Android refaz a atividade.
- O manifesto final ganha alguma permissão com isto? (Não pode.)

**2. Erros na parte sem Android** (`jogo/Sons.kt`, `SonsTest.kt`) e no ecrã (`BotaoDeSom`). Algum momento do jogo em que soe o som errado, um som repetido ou nenhum? (Lê `jogo/Redutor.kt` para ver que mudanças de estado existem de facto: religações, `round_start` de uma ronda nova, `circuit_score`, resultado recuperado, etc.) O `StateFlow` do estado junta mudanças seguidas: há algum som que se perca por isso e que faça falta? O botão: semântica para leitor de ecrã, altura de toque, estado inicial.

**3. O gerador** (`scripts/gerar_sons.py` e o teste). Erros nas contas (envelopes, reverberação, normalização, escrita do WAV, o «círculo» da música), coisas que possam dar estalos ou distorção, e se o teste verifica o que diz. O comando do `ffmpeg` dá mesmo ficheiros iguais de cada vez, em qualquer máquina?

## Formato da resposta

Cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, um cenário concreto e a correção proposta, com a fonte quando for comportamento do Android. Só o que verificaste. Termina com o resumo por gravidade.
