# Critérios de avaliação: o que está verificado e como

O enunciado (secção 9.2) avalia cinco critérios. Esta página diz, para cada um, o que a aplicação faz, onde está no código e como foi verificado. Atualiza-se no fim de cada etapa; o que ainda não está verificado vem assinalado como tal.

Estado na noite de 9 de dezembro de 2026, depois dos testes da etapa E8 no telemóvel (291 testes unitários a 10 de dezembro; telemóvel de teste: Honor Magic8 Lite, Android 16). O que se diz «no Honor» sem mais foi verificado nas etapas E4 e E5, antes de a aplicação ganhar o aspeto final. O que se diz «no Honor, na versão final» foi verificado nessa noite, já com o aspeto e o som definitivos, contra o servidor de ensaio (`scripts/servidor_de_ensaio.py`), com uma ponte local que regista cada pedido e deixa cortar a rede: partidas completas com os dois tipos de ronda (os dois circuitos jogados à mão pelo Carlos), nos temas claro e escuro. Contra o servidor real, a versão final ainda não foi jogada, e o segundo telemóvel (Pocophone F1) ainda não foi usado.

## 1. Fluxo global e autonomia

| O que se avalia | Onde está | Como foi verificado |
|---|---|---|
| Ligação ao servidor e adesão à sala | `rede/ApiQuiz.kt`, `rede/LigacaoJogo.kt`, `jogo/Redutor.kt` (entrada) | No Honor, contra o servidor real: sala criada na aplicação, entrada, lobby. Testes: `ApiQuizTest`, `LigacaoJogoTest`, `PartidaDePontaAPontaTest` |
| Transição entre estados | `jogo/Redutor.kt` (uma função decide todas as transições), `ui/AppJogo.kt` | Partida completa no Honor (servidor real e de ensaio). Testes: `PartidasReaisTest` repete as cinco partidas gravadas na E1 |
| Tabelas de resultados sem discrepâncias locais | `modelo/Modelos.kt` (`porPontos`, `lugares`), `ui/componentes/Classificacao.kt` | Os pontos mostrados são os do servidor, só ordenados. Testes: `ModelosTest`, e o pódio conferido contra `game_over` nas partidas reais. Durante uma ronda não se mostram as listas de pontuações que o servidor vai enviando (revelavam quem acertou); a única pontuação à vista a meio da ronda é a do próprio jogador num circuito que concluiu (decisão n.º 25) |
| Classificação final se a ligação cair no fim | `Redutor.kt` (`salaVistaAoReligar`, `tentativaFalhada`), `ApiQuiz.classificacaoFinal` | Antes de cada tentativa de religar, a aplicação vê por HTTP como está a sala. Se o jogo acabou, não volta a entrar: pede a classificação final por HTTP (com `.../results` a responder 500, como o servidor real, recorre-se à sala). O mesmo pedido faz-se quando as cinco tentativas se esgotam. Tudo com testes. No Honor, na versão final, com a rede cortada a meio da última ronda e devolvida depois de o jogo acabar: a aplicação pediu a sala, viu que tinha terminado e pediu a classificação, sem abrir ligação nem enviar `join` (pedidos conferidos no registo da ponte); repetido com `.../results` a responder 500 (foi buscar os mesmos dados à sala) e com a sala já vazia (diz que o servidor não enviou pontuações) |

## 2. Conformidade dos modos de ronda

| O que se avalia | Onde está | Como foi verificado |
|---|---|---|
| Escolha múltipla | `ui/ecras/EcrasDeRonda.kt`, `Redutor.kt` (`EscolherOpcao`) | No Honor, contra o servidor real (uma resposta certa e uma errada) |
| Circuito de Energia | `jogo/circuito/`, `ui/ecras/EcraCircuito.kt` | No Honor, contra o servidor de ensaio: três nós, meta, 200 pontos. Na versão final, os dois circuitos do nível de ensaio jogados à mão até ao fim (40 e 35 segundos), com um único `circuit_result` em cada (`activated` 3, `completed` verdadeiro) e os 200 pontos dados pelo servidor; `progress` a cerca de 12 mensagens por segundo. **Por verificar contra o servidor real** (nível «Sensores») |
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
| Coordenadas de 0.0 a 1.0 traduzidas para o `Canvas` | `ui/ecras/EcraCircuito.kt` (`ponto`: coordenada × lado da arena, que é quadrada; o raio de cada nó é o raio do servidor × o mesmo lado, e a imagem do nó é esticada até o círculo dela ter esse raio) | No Honor, com os círculos simples da etapa E5: os nós e a meta aparecem onde o servidor os pôs (captura de ecrã conferida com as coordenadas). Com as imagens da E6: conferido nas pré-visualizações, com os dois circuitos reais do nível «Sensores», e no Honor, na versão final, com os dois circuitos do nível de ensaio nos dois temas (peças, visor, etiquetas e caminho no sítio; a esfera parada com o telemóvel pousado) |
| O que se desenha à volta dos alvos não muda as regras | `ui/ecras/GeometriaDoCircuito.kt` (visor, anel, etiquetas e margem da arena) | `GeometriaDoCircuitoTest`: com os dois circuitos reais nada sai do desenho nem tapa outra peça. As regras continuam em `jogo/circuito/Percurso.kt`, que não conhece o desenho |
| Nós verificados em sequência | `jogo/circuito/Percurso.kt` (`alvoAtual`) | Testes: ficar num nó fora de ordem não o ativa; no Honor, os nós ativaram-se pela ordem |
| Tempo contínuo de `hold_ms` | `jogo/circuito/Percurso.kt` (`avancar`: sair do alvo repõe a contagem) | Testes: sair um instante reinicia; a meta também exige permanência |
| Controlo só por acelerómetro | `jogo/circuito/AcelerometroDoTelemovel.kt`; a arena não tem nenhum gesto de toque | Revisão do código por outra ferramenta; no Honor, a esfera só se move com a inclinação |

## 5. Robustez e segurança

| O que se avalia | Onde está | Como foi verificado |
|---|---|---|
| Campos desconhecidos no JSON | `rede/JsonQuiz.kt` (`ignoreUnknownKeys = true`), `rede/Dto.kt` | `ToleranciaTest`: campos novos, em falta, com o tipo trocado, mensagens desconhecidas e ilegíveis |
| Proteção contra injeção de texto | Todo o texto do servidor é mostrado com `Text` do Compose (texto simples); não há WebView | Duas verificações diferentes: o `ToleranciaTest` confirma que um texto com HTML atravessa a leitura do JSON sem ser alterado; que os ecrãs o mostram tal e qual foi conferido por leitura do código (só há componentes `Text`, nenhum que interprete HTML) e por revisão de outra ferramenta. O APK foi inspecionado: o código da aplicação não refere nenhuma WebView; o nome da classe aparece uma única vez, dentro da biblioteca `androidx.core` (`LinkifyCompat`), que a aplicação não usa |
| Mensagens de erro (cada `error` do servidor é um aviso discreto, sem fechar a ligação; um aviso igual ao que está à vista não se repete, e um novo toma o lugar do anterior) | `Redutor.kt` (`Aviso`, `AvisoBreve`), `ui/Textos.kt`, `ui/AppJogo.kt`, `res/values/strings.xml` | No Honor, na versão final (servidor de ensaio): código de criação inválido (403), sala inexistente, sessão terminada, sala cheia (`room full` antes de `state`: volta ao início e fecha com 1000), sessão expirada (fecho 4004 no lobby), quebra de rede com religação (verificação por HTTP, `join`, aviso de que a pontuação voltou a zero) e as cinco tentativas esgotadas (volta ao início com a mensagem certa). Uma exceção assumida à regra do aviso: o `already answered` que responde a uma resposta (ou a um resultado de circuito) repetida depois de uma quebra de ligação não é mostrado, porque só confirma que o servidor já a tinha (decisão n.º 35) |
| Privacidade e permissões | `AndroidManifest.xml`: só `INTERNET`; as leituras do sensor nunca são enviadas | Os dois APK (desenvolvimento e final) inspecionados com `aapt2 dump permissions`: só `INTERNET` e a permissão interna do `androidx.core`; `README.md`, secção «Permissões». A dica do circuito para leitor de ecrã (decisão n.º 48) calcula-se e fica no telemóvel |

## 5.1. O que mais se viu no Honor, na versão final (noite de 9 de dezembro)

| O quê | Resultado |
|---|---|
| Aspeto | Ecrã inicial, lobby, pergunta, fim de ronda, circuito e pódio nos temas claro e escuro; ícone da aplicação; letra do sistema a dobrar (nada cortado, a ligação aguenta a mudança) |
| Componentes e letra próprios (10 de dezembro, decisão n.º 58) | Todos os ecrãs vistos de novo nos dois temas e com a letra do sistema a dobrar, depois de os controlos do Material darem lugar aos da aplicação. Lido no telemóvel o que cada controlo diz ao sistema de acessibilidade: todos os alvos de toque têm pelo menos 56 dp de altura; o seletor e a lista de níveis são botões de rádio com o estado certo, o interruptor e a caixa de visto são marcáveis, o código de criação continua um campo de segredo, e as opções ficam todas inativas logo que se responde. O temporizador marcava 16 s, a aplicação esteve 9 s em segundo plano e ao voltar marcava 7 s |
| Uma resposta só | Toques simultâneos em todas as opções, duas vezes: uma única mensagem `answer` saiu do telemóvel |
| Toques repetidos | Seis toques em «Criar sala e entrar»: um pedido de criação e um `join`. Seis em «Começar Jogo»: um pedido de arranque. Seis em «Entrar na sala»: uma verificação, uma ligação, um `join`. Quatro em «Sair»: um fecho com o código 1000 |
| Sair e voltar atrás | O botão de voltar do telemóvel pede confirmação no lobby de quem criou a sala e a meio do jogo; o diálogo abre e fecha quatro vezes seguidas sem o botão morrer; sair fecha sempre com 1000 |
| Cancelar a entrada a meio | Com as respostas do servidor atrasadas 1,5 s: cancelar durante a verificação, com a ligação a abrir e à espera da sala volta sempre ao início; as respostas atrasadas são ignoradas e nada fica pendurado |
| Segundo plano e ecrã apagado | Dentro de uma sala o ecrã não se apaga sozinho. A música cala-se e volta. **Corrigido a 14 de dezembro:** a ligação só se mantinha em segundo plano por poucos segundos (ver a secção 5.2 e a decisão n.º 59) |
| Fecho pelo Android | Processo morto (`am kill`) com o jogador no lobby: reabre com o nome, o código e o aviso; quem criou a sala volta a ter «Começar Jogo» (decisão n.º 57) |
| Som | Lido no estado de áudio do Android: a música toca no lobby, no fim de ronda e no pódio, para durante as rondas, em segundo plano e com o ecrã apagado; em modo de vibração e com o interruptor desligado não toca; a aplicação só tem a vez do som enquanto a música toca. O Carlos confirmou que se ouve. Vinte e um toques seguidos no interruptor: nenhum perdido nem a dobrar |
| Texto estranho | Nome com marcas de HTML, «&» e aspas: aparece tal e qual no lobby e chega intacto ao servidor; nome só com espaços: o botão de entrar fica desativado |
| Toques ao acaso | 240 toques dentro da área da aplicação: não rebentou nem bloqueou. **O teste foi interrompido**: alguns toques acertaram numa notificação e foram parar a outra aplicação do telemóvel; não se repete num telemóvel pessoal sem o prender primeiro à aplicação |

Por verificar num telemóvel: as dicas do circuito ditas pelo TalkBack (o texto da dica está exposto e muda com a esfera, mas o leitor de ecrã não foi ligado), um aviso discreto por cima do teclado, chamadas e outras aplicações a tocar durante a música.

## 5.2. Partidas contra o servidor real (14 de dezembro)

Três partidas no nível «Sensores» (dois circuitos e uma pergunta), com a sala criada no Honor e dois jogadores simulados (`scripts/capturar_protocolo.py`, como clientes normais) a entrar pelo código. O código de criação foi escrito no telemóvel a partir da variável de ambiente, sem nunca aparecer.

| O quê | Resultado |
|---|---|
| Criar a sala na aplicação, com o código de criação | Sala criada; «Começar Jogo» só aparece a quem a criou e arranca o jogo |
| Circuito com a aplicação à frente, a 60 s inteiros, com o telemóvel a julgar-se só na bateria (`dumpsys battery unplug`, reposto no fim) | Sem quebras: o jogador aparece no `round_end`. A esfera não foi inclinada à mão (o telemóvel estava pousado), por isso não houve nós ativados |
| Primeira partida: o telemóvel saiu do cabo e a aplicação foi para segundo plano a meio do primeiro circuito | O servidor tirou o jogador da sala; a aplicação reentrou duas vezes e desistiu. Não rebentou (o Android não registou nenhuma saída dela) |
| Causa | No registo do Android, seis a sete segundos depois de a aplicação sair de vista: «Destroyed live tcp sockets» para a aplicação, com ou sem carregador. É o próprio Android 16 a cortar a rede às aplicações em segundo plano |
| Antes da correção: 45 s em segundo plano | Ao voltar: «A ligação à sala caiu e não foi possível voltar a entrar», com o jogo ainda a decorrer (as cinco tentativas gastaram-se sem rede) |
| Depois da correção (decisão n.º 59): 15 s em segundo plano a meio do segundo circuito | Ao voltar, a aplicação reentrou sozinha e continuou na mesma ronda; o servidor voltou a mostrá-la na sala |
| Entrar numa sala com o jogo já a decorrer, pelo código | «O jogo já começou. Entras na próxima ronda.» |
| Pergunta respondida no telemóvel | «Resposta recebida pelo servidor»; a correção só aparece no fim da ronda; 10 pontos dados pelo servidor e mostrados tal e qual |
| Pódio e «Voltar ao início» | Classificação ordenada por pontos, «Ficaste em 3.º lugar», saída limpa (o servidor envia `player_left` aos outros) |

Por verificar contra o servidor real: o circuito jogado à mão (sensibilidade) e o segundo telemóvel da equipa.

## 6. Entrega (secção 9.1 do enunciado)

Verificações da entrega feitas três vezes: a 9 de dezembro de 2026, sobre o commit `37f968c` (fim da etapa E6) e sobre o `8acbe59` (com o som e as correções da revisão global); e a 14 de dezembro, sobre o `9765a35` (com a correção da religação, decisão n.º 59). Os números abaixo são os da terceira. **Repetem-se todas antes da entrega, se o código voltar a mudar.**

| O que se pede | Como foi verificado |
|---|---|
| Projeto Gradle pronto a compilar, sem passos manuais | Clone novo do repositório, numa pasta vazia: `./gradlew assembleDebug assembleRelease testDebugUnitTest lintDebug` correu do princípio ao fim (296 testes, lint sem erros), só com o que está no Git. Os dois APK (desenvolvimento e final) só têm a permissão `INTERNET` e a interna do `androidx.core`; versão `0.1.1` (código 2). Dentro do APK de desenvolvimento não há termos reservados (as duas «moradas de email» que a ferramenta assinala no código compilado são sequências de caracteres com uma arroba, não endereços) |
| README com equipa, funcionalidades, arquitetura, requisitos por concluir, `minSdk` justificado e permissões comentadas | Secções com esses nomes no `README.md`, com ligações diretas logo no início; cada afirmação foi conferida contra o código por outra ferramenta (Codex), que apontou 14 imprecisões, todas corrigidas |
| Registo integral da utilização de IA | Pasta `historico-ia/`: histórico de prompts e diário de cada elemento, transcrições das sessões e registo de cada pedido a outras ferramentas. Em curso até ao fim do trabalho |
| Nenhum segredo no repositório | Nenhum ficheiro proibido (chaves, `local.properties`, `.env`, APK, ficheiros locais) está nem alguma vez esteve no Git; a ferramenta de termos reservados do projeto (`scripts/_redigir.py arvore`) passou pelos 47 commits do histórico e pelas mensagens de commit sem achados; procura por padrões de chaves, tokens e palavras-passe sem achados; os autores dos commits usam os endereços `noreply` do GitHub |
| Visibilidade do repositório | Privado, por agora. **Decisão por tomar pela equipa**: o docente tem de conseguir abri-lo (repositório público ou convite) |

