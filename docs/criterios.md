# Critérios de avaliação: o que está verificado e como

O enunciado (secção 9.2) avalia cinco critérios. Esta página diz, para cada um, o que a aplicação faz, onde está no código e como foi verificado. Atualiza-se no fim de cada etapa; o que ainda não está verificado vem assinalado como tal.

Estado a 9 de dezembro de 2026, fim da etapa E5 (209 testes unitários no fim dessa etapa; telemóvel de teste: Honor Magic8 Lite, Android 16).

## 1. Fluxo global e autonomia

| O que se avalia | Onde está | Como foi verificado |
|---|---|---|
| Ligação ao servidor e adesão à sala | `rede/ApiQuiz.kt`, `rede/LigacaoJogo.kt`, `jogo/Redutor.kt` (entrada) | No Honor, contra o servidor real: sala criada na aplicação, entrada, lobby. Testes: `ApiQuizTest`, `LigacaoJogoTest`, `PartidaDePontaAPontaTest` |
| Transição entre estados | `jogo/Redutor.kt` (uma função decide todas as transições), `ui/AppJogo.kt` | Partida completa no Honor (servidor real e de ensaio). Testes: `PartidasReaisTest` repete as cinco partidas gravadas na E1 |
| Tabelas de resultados sem discrepâncias locais | `modelo/Modelos.kt` (`porPontos`, `lugares`), `ui/componentes/Classificacao.kt` | Os pontos mostrados são os do servidor, só ordenados. Testes: `ModelosTest`, e o pódio conferido contra `game_over` nas partidas reais |
| Classificação final se a ligação cair no fim | `ApiQuiz.classificacaoFinal`, `Redutor.kt` (religação) | Testes com `.../results` a responder 500, como o servidor real. **Por verificar no telemóvel** |

## 2. Conformidade dos modos de ronda

| O que se avalia | Onde está | Como foi verificado |
|---|---|---|
| Escolha múltipla | `ui/ecras/EcrasDeRonda.kt`, `Redutor.kt` (`EscolherOpcao`) | No Honor, contra o servidor real (uma resposta certa e uma errada) |
| Circuito de Energia | `jogo/circuito/`, `ui/ecras/EcraCircuito.kt` | No Honor, contra o servidor de ensaio: três nós, meta, 200 pontos. **Por verificar contra o servidor real** (nível «Sensores») |
| Alternância dos dois na mesma sessão | `Redutor.kt` (`comecarRonda`) | Testes com a partida real de dois circuitos e uma pergunta; no Honor, nível de ensaio com circuito, pergunta e circuito |
| Tipo de ronda desconhecido | `rede/Dto.kt` (`paraDesafio`), `EcrasDeRonda.kt` | No Honor, contra o servidor real: a ronda `true_false` do nível «Fundamentos» mostra «Tipo não suportado nesta versão» |

## 3. Rigor protocolar

| O que se avalia | Onde está | Como foi verificado |
|---|---|---|
| `answer` enviado uma única vez | `Redutor.kt` (a fase da ronda muda ao primeiro toque) | Testes (toques repetidos, antes e depois da confirmação); no Honor, o servidor de ensaio recebeu uma resposta por ronda |
| `circuit_result` enviado uma única vez | `Redutor.kt` (`MetaConcluida`) | Testes, incluindo quebras de ligação a meio; no Honor, um único `circuit_result` registado |
| Contagem de tempo | `Redutor.kt` (prazo local a partir de `round_start`), `ui/componentes/Temporizador.kt` | Testes com relógio virtual (`MotorJogoTest`); nada é enviado depois do prazo |
| `progress` a 10–15 Hz | `jogo/circuito/SimuladorDoCircuito.kt` (12,5 por segundo), `jogo/MotorJogo.kt` (nunca menos de 67 ms entre dois) | Medido no Honor: 12,3 por segundo, no máximo 13 em qualquer segundo, em duas rondas (279 e 737 mensagens) |
| Formato dos identificadores e das mensagens | `rede/Mensagens.kt` (`MensagensCliente`) | Testes comparam cada mensagem enviada com as que o servidor real aceitou (`MensagensReaisTest`) |

## 4. Mecânica gráfica da arena

| O que se avalia | Onde está | Como foi verificado |
|---|---|---|
| Coordenadas de 0.0 a 1.0 traduzidas para o `Canvas` | `ui/ecras/EcraCircuito.kt` (`ponto`: coordenada × lado; arena quadrada) | No Honor: os nós e a meta aparecem onde o servidor os pôs (captura de ecrã conferida com as coordenadas) |
| Nós verificados em sequência | `jogo/circuito/Percurso.kt` (`alvoAtual`) | Testes: ficar num nó fora de ordem não o ativa; no Honor, os nós ativaram-se pela ordem |
| Tempo contínuo de `hold_ms` | `jogo/circuito/Percurso.kt` (`avancar`: sair do alvo repõe a contagem) | Testes: sair um instante reinicia; a meta também exige permanência |
| Controlo só por acelerómetro | `jogo/circuito/AcelerometroDoTelemovel.kt`; a arena não tem nenhum gesto de toque | Revisão do código por outra ferramenta; no Honor, a esfera só se move com a inclinação |

## 5. Robustez e segurança

| O que se avalia | Onde está | Como foi verificado |
|---|---|---|
| Campos desconhecidos no JSON | `rede/JsonQuiz.kt` (`ignoreUnknownKeys = true`), `rede/Dto.kt` | `ToleranciaTest`: campos novos, em falta, com o tipo trocado, mensagens desconhecidas e ilegíveis |
| Proteção contra injeção de texto | Todo o texto do servidor é mostrado com `Text` do Compose (texto simples); não há WebView | `ToleranciaTest` (texto com HTML chega intacto e é mostrado tal e qual) |
| Mensagens de erro | `Redutor.kt` (`Aviso`, `AvisoBreve`), `ui/Textos.kt`, `res/values/strings.xml` | No Honor (servidor de ensaio): código de criação inválido, sala inexistente, sessão terminada, quebra de rede. Sala cheia e sessão expirada: só em testes, **por verificar no telemóvel** |
| Privacidade e permissões | `AndroidManifest.xml`: só `INTERNET`; as leituras do sensor nunca são enviadas | Manifesto conferido; `README.md`, secção «Permissões» |
