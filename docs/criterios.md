# Critérios de avaliação: o que está verificado e como

O enunciado (secção 9.2) avalia cinco critérios. Esta página diz, para cada um, o que a aplicação faz, onde está no código e como foi verificado. Atualiza-se no fim de cada etapa; o que ainda não está verificado vem assinalado como tal.

Estado a 9 de dezembro de 2026, depois da etapa E7 e da revisão global da E8 (275 testes unitários; telemóvel de teste: Honor Magic8 Lite, Android 16). O que se diz «no Honor» foi verificado nas etapas E4 e E5, antes de a aplicação ganhar o aspeto final; desde então o telemóvel não voltou a estar ligado: o aspeto final só foi visto em imagens desenhadas a partir das pré-visualizações dos ecrãs, e o som (etapa E7) ainda não foi ouvido num telemóvel.

## 1. Fluxo global e autonomia

| O que se avalia | Onde está | Como foi verificado |
|---|---|---|
| Ligação ao servidor e adesão à sala | `rede/ApiQuiz.kt`, `rede/LigacaoJogo.kt`, `jogo/Redutor.kt` (entrada) | No Honor, contra o servidor real: sala criada na aplicação, entrada, lobby. Testes: `ApiQuizTest`, `LigacaoJogoTest`, `PartidaDePontaAPontaTest` |
| Transição entre estados | `jogo/Redutor.kt` (uma função decide todas as transições), `ui/AppJogo.kt` | Partida completa no Honor (servidor real e de ensaio). Testes: `PartidasReaisTest` repete as cinco partidas gravadas na E1 |
| Tabelas de resultados sem discrepâncias locais | `modelo/Modelos.kt` (`porPontos`, `lugares`), `ui/componentes/Classificacao.kt` | Os pontos mostrados são os do servidor, só ordenados. Testes: `ModelosTest`, e o pódio conferido contra `game_over` nas partidas reais. Durante uma ronda não se mostram as listas de pontuações que o servidor vai enviando (revelavam quem acertou); a única pontuação à vista a meio da ronda é a do próprio jogador num circuito que concluiu (decisão n.º 25) |
| Classificação final se a ligação cair no fim | `Redutor.kt` (`salaVistaAoReligar`, `tentativaFalhada`), `ApiQuiz.classificacaoFinal` | Antes de cada tentativa de religar, a aplicação vê por HTTP como está a sala. Se o jogo acabou, não volta a entrar: pede a classificação final por HTTP (com `.../results` a responder 500, como o servidor real, recorre-se à sala). O mesmo pedido faz-se quando as cinco tentativas se esgotam. Tudo com testes. **Por verificar no telemóvel** |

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
| `answer` enviado uma única vez | `Redutor.kt` (a fase da ronda muda ao primeiro toque) | Testes (toques repetidos, antes e depois da confirmação); no Honor, o servidor de ensaio recebeu uma resposta por ronda. **Uma exceção, decidida pela equipa (decisão n.º 35):** se a ligação cair antes de o servidor confirmar a receção (`answer_ack`) e a aplicação reentrar na mesma ronda ainda a tempo, a mesma resposta segue mais uma vez, e só uma. É um desvio consciente à letra do enunciado: sem confirmação não se sabe se a resposta chegou, e o servidor trata quem reentra como um jogador novo |
| `circuit_result` enviado uma única vez | `Redutor.kt` (`MetaConcluida`) | Testes; no Honor, um único `circuit_result` registado. A mesma exceção: sem `circuit_score` a confirmar e com uma quebra de ligação pelo meio, o resultado segue mais uma vez (os testes de quebra de ligação verificam exatamente dois envios nesse caso, e nunca mais) |
| Contagem de tempo | `Redutor.kt` (prazo local a partir de `round_start`), `ui/componentes/Temporizador.kt` | Testes com relógio virtual (`MotorJogoTest`): depois do prazo, uma opção tocada já não é enviada. No circuito conta o instante em que a meta foi concluída, não o do envio: uma conclusão nos últimos milissegundos da ronda ainda segue, mesmo que a mensagem saia uns milissegundos depois do prazo local, com o tempo decorrido verdadeiro |
| `progress` a 10–15 Hz | `jogo/circuito/SimuladorDoCircuito.kt` (12,5 por segundo), `jogo/MotorJogo.kt` (nunca menos de 67 ms entre duas mensagens periódicas) | Medido no Honor: 12,3 por segundo, no máximo 13 em qualquer segundo, em duas rondas (279 e 737 mensagens). O último `progress` de um circuito concluído (`done = true`) segue logo, sem esperar pelo intervalo: é uma mensagem por ronda. Os envios periódicos param 250 ms antes do fim local da ronda, para não chegarem ao servidor com ela já fechada (decisão n.º 42) |
| Formato dos identificadores e das mensagens | `rede/Mensagens.kt` (`MensagensCliente`) | Testes comparam cada mensagem enviada com as que o servidor real aceitou (`MensagensReaisTest`) |

## 4. Mecânica gráfica da arena

| O que se avalia | Onde está | Como foi verificado |
|---|---|---|
| Coordenadas de 0.0 a 1.0 traduzidas para o `Canvas` | `ui/ecras/EcraCircuito.kt` (`ponto`: coordenada × lado da arena, que é quadrada; o raio de cada nó é o raio do servidor × o mesmo lado, e a imagem do nó é esticada até o círculo dela ter esse raio) | No Honor, com os círculos simples da etapa E5: os nós e a meta aparecem onde o servidor os pôs (captura de ecrã conferida com as coordenadas). Com as imagens da E6: conferido nas pré-visualizações, com os dois circuitos reais do nível «Sensores»; **por ver no telemóvel** |
| O que se desenha à volta dos alvos não muda as regras | `ui/ecras/GeometriaDoCircuito.kt` (visor, anel, etiquetas e margem da arena) | `GeometriaDoCircuitoTest`: com os dois circuitos reais nada sai do desenho nem tapa outra peça. As regras continuam em `jogo/circuito/Percurso.kt`, que não conhece o desenho |
| Nós verificados em sequência | `jogo/circuito/Percurso.kt` (`alvoAtual`) | Testes: ficar num nó fora de ordem não o ativa; no Honor, os nós ativaram-se pela ordem |
| Tempo contínuo de `hold_ms` | `jogo/circuito/Percurso.kt` (`avancar`: sair do alvo repõe a contagem) | Testes: sair um instante reinicia; a meta também exige permanência |
| Controlo só por acelerómetro | `jogo/circuito/AcelerometroDoTelemovel.kt`; a arena não tem nenhum gesto de toque | Revisão do código por outra ferramenta; no Honor, a esfera só se move com a inclinação |

## 5. Robustez e segurança

| O que se avalia | Onde está | Como foi verificado |
|---|---|---|
| Campos desconhecidos no JSON | `rede/JsonQuiz.kt` (`ignoreUnknownKeys = true`), `rede/Dto.kt` | `ToleranciaTest`: campos novos, em falta, com o tipo trocado, mensagens desconhecidas e ilegíveis |
| Proteção contra injeção de texto | Todo o texto do servidor é mostrado com `Text` do Compose (texto simples); não há WebView | Duas verificações diferentes: o `ToleranciaTest` confirma que um texto com HTML atravessa a leitura do JSON sem ser alterado; que os ecrãs o mostram tal e qual foi conferido por leitura do código (só há componentes `Text`, nenhum que interprete HTML) e por revisão de outra ferramenta. O APK foi inspecionado: o código da aplicação não refere nenhuma WebView; o nome da classe aparece uma única vez, dentro da biblioteca `androidx.core` (`LinkifyCompat`), que a aplicação não usa |
| Mensagens de erro (cada `error` do servidor é um aviso discreto, sem fechar a ligação; um aviso igual ao que está à vista não se repete, e um novo toma o lugar do anterior) | `Redutor.kt` (`Aviso`, `AvisoBreve`), `ui/Textos.kt`, `ui/AppJogo.kt`, `res/values/strings.xml` | No Honor (servidor de ensaio): código de criação inválido, sala inexistente, sessão terminada, quebra de rede. Sala cheia e sessão expirada: só em testes, **por verificar no telemóvel**. Uma exceção assumida à regra do aviso: o `already answered` que responde a uma resposta (ou a um resultado de circuito) repetida depois de uma quebra de ligação não é mostrado, porque só confirma que o servidor já a tinha (decisão n.º 35) |
| Privacidade e permissões | `AndroidManifest.xml`: só `INTERNET`; as leituras do sensor nunca são enviadas | Os dois APK (desenvolvimento e final) inspecionados com `aapt2 dump permissions`: só `INTERNET` e a permissão interna do `androidx.core`; `README.md`, secção «Permissões». A dica do circuito para leitor de ecrã (decisão n.º 48) calcula-se e fica no telemóvel |

## 6. Entrega (secção 9.1 do enunciado)

Verificações da entrega feitas a 9 de dezembro de 2026, duas vezes: sobre o commit `37f968c` (fim da etapa E6) e, de novo, sobre o commit `8acbe59` (com o som e as correções da revisão global). Os números abaixo são os da segunda. **Repetem-se todas antes da entrega, sobre o último commit.**

| O que se pede | Como foi verificado |
|---|---|
| Projeto Gradle pronto a compilar, sem passos manuais | Clone novo do repositório, numa pasta vazia: `./gradlew assembleDebug assembleRelease testDebugUnitTest lintDebug` correu do princípio ao fim (275 testes, lint sem erros), só com o que está no Git. Os dois APK (desenvolvimento e final) só têm a permissão `INTERNET` e a interna do `androidx.core` |
| README com equipa, funcionalidades, arquitetura, requisitos por concluir, `minSdk` justificado e permissões comentadas | Secções com esses nomes no `README.md`, com ligações diretas logo no início; cada afirmação foi conferida contra o código por outra ferramenta (Codex), que apontou 14 imprecisões, todas corrigidas |
| Registo integral da utilização de IA | Pasta `historico-ia/`: histórico de prompts e diário de cada elemento, transcrições das sessões e registo de cada pedido a outras ferramentas. Em curso até ao fim do trabalho |
| Nenhum segredo no repositório | Nenhum ficheiro proibido (chaves, `local.properties`, `.env`, APK, ficheiros locais) está nem alguma vez esteve no Git; a ferramenta de termos reservados do projeto (`scripts/_redigir.py arvore`) passou pelos 32 commits do histórico e pelas mensagens de commit sem achados; procura por padrões de chaves, tokens e palavras-passe sem achados; os autores dos commits usam os endereços `noreply` do GitHub |
| Visibilidade do repositório | Privado, por agora. **Decisão por tomar pela equipa**: o docente tem de conseguir abri-lo (repositório público ou convite) |

