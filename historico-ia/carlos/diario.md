# Diário de bordo — Carlos Gameiro (28504)

Uma entrada por dia de trabalho: contexto, o que se fez, decisões, problemas encontrados, ferramentas de IA usadas e o que fica por fazer. É escrito pelo Claude no fim de cada bloco de trabalho, a partir do que aconteceu na sessão. Os prompts de cada dia estão em [`historico_prompts.md`](historico_prompts.md).

---

## Quarta-feira, 9 de dezembro de 2026 — Preparação

**Contexto.** O docente publicou o enunciado do cliente Android do Quiz Arena (versão 1.1, de 8 de dezembro). O Carlos entregou-o ao Claude e pediu-lhe que dirigisse o projeto, com o método habitual da equipa: histórico de prompts e diário de bordo por pessoa. O Afonso não participou nesta sessão.

**O que se fez**

- Lido o enunciado completo. O Claude explicou o projeto ao Carlos e, a pedido dele, mostrou o Circuito de Energia numa simulação em que o rato faz de inclinação do telemóvel.
- Feitas oito perguntas, uma de cada vez, antes de criar o que quer que fosse; o resumo final foi validado pelo Carlos.
- Verificado o ambiente: conta GitHub, Android Studio, Codex, Antigravity e gerador de áudio local. Confirmado o telemóvel do Carlos ligado por USB (Honor, Android 16, com acelerómetro).
- Criada a pasta do projeto e o repositório Git.
- Adaptadas as bridges do Codex e do Antigravity que a equipa já usava noutro projeto, agora com registo automático de cada chamada. Testadas com um pedido de imagem a cada uma: as duas geraram um PNG de 512 × 512 com fundo transparente.
- Escritos o README, as regras para as três IA (`CLAUDE.md` e `AGENTS.md`), as decisões, o plano por etapas, a direção artística e a descrição das ferramentas.
- Criados os registos de IA: históricos, diários e transcrição integral da sessão.
- Antes do primeiro commit, pedidas duas revisões independentes (ver «Verificação»), corrigido o que encontraram e escritos testes automáticos para os scripts.
- Criado o repositório privado `aperture-quiz` no GitHub, convidado o Afonso e aberta uma sessão nova para a fase de código.

**Decisões**

- Prazo: antes do Natal; partida completa a funcionar a 18 de dezembro.
- Telemóveis de teste: Honor Magic8 Lite (Carlos) e Pocophone F1 (Afonso); `minSdk` 26.
- Não há defesa oral: o Claude avança depressa e os diários servem de registo.
- Autor de cada commit: quem escreveu o prompt; o outro é sempre coautor.
- Estética inspirada no nível «Aperture» do Geometry Dash, com dois temas (papel e céu noturno), sobre uma estrutura funcional.
- Os gráficos são imagens geradas pelo Codex e pelo Antigravity. O Claude tinha proposto desenhá-los em código; o Carlos corrigiu-o.
- Som e música entram, gerados de raiz.
- Repositório privado com o nome Aperture Quiz; autonomia total do Claude no Git, por ser um projeto privado de que o Carlos é o responsável.

A lista completa, com o porquê de cada decisão, está em [`docs/decisoes.md`](../../docs/decisoes.md).

**Verificação**

- **Documentos, pelo Antigravity** (`gemini-4-neon-xhigh`): 13 achados. O mais importante: a lista de requisitos do enunciado em `CLAUDE.md` e a lista de verificação em `AGENTS.md` estavam incompletas (faltavam, por exemplo, o campo `answer` em vez de `option_id`, `activated` como número inteiro, a recuperação da classificação final por HTTP e os erros de sala cheia e sessão terminada). Corrigidos 12; o décimo terceiro propunha trocar «carácter» por «caráter», mas a primeira forma é a habitual em Portugal e ficou.
- **Scripts, pelo Codex** (`gpt-6.2-astra`), em duas rondas. A primeira encontrou 15 problemas: formas de um termo reservado escapar ao bloqueio do commit (linha começada por `+`, ficheiro binário), chamadas a uma bridge interrompidas sem registo, registos em bruto visíveis para o Git antes de limpos. Os scripts foram reescritos. A segunda ronda confirmou 4 achados resolvidos e apontou casos-limite nos restantes (nomes de ficheiros, corridas entre processos, cadeado do índice, proveniência dos prompts); seguiu-se uma última ronda de correções.
- **Testes automáticos**: 115 casos (83 para as bridges e o commit, 32 para a exportação das conversas), com ferramentas falsas, sem gastar quota. Estão em `scripts/testes/`. A última ronda de correções foi verificada por estes testes e não por uma terceira revisão.
- **Transcrição**: ao relê-la, o Claude encontrou no histórico de prompts um pormenor que não constava da conversa (tinha sido escrito de memória) e corrigiu-o. A regra passou a estar em `CLAUDE.md`: os resumos escrevem-se a partir do que foi realmente dito.

**Problemas encontrados**

- O servidor real não coincide com o enunciado: a lista de níveis usa `title` e `rounds` onde o enunciado diz `name` e `rounds_count`. Ficou decidido que manda o servidor e que a primeira etapa de código é gravar as mensagens reais.
- O disco do Mac tem 11 GB livres. Não se instala emulador; os testes fazem-se nos telemóveis.
- O código de criação de salas dado pelo docente não pode ir para o repositório. Na aplicação será um campo a preencher; os scripts bloqueiam-no nos commits e omitem-no das transcrições.
- O registo interno do Antigravity contém dados da conta; a bridge guarda só a resposta do modelo.
- A aplicação Claude não guarda o texto exato de algumas mensagens curtas de progresso: guarda um resumo. A transcrição apresenta esses resumos como tal.
- A preparação demorou bastante mais do que o previsto, por causa das duas rondas de revisão dos scripts.

**Limitações aceites nos scripts** (assinaladas pelo Codex e deixadas assim de propósito)

- Um erro anterior ao envio do pedido (ferramenta por instalar, modelo desconhecido) não gera linha no índice das bridges, porque nenhuma IA chega a ser chamada.
- Numa revisão do Antigravity, a pasta `rascunhos/` fica fora da verificação «nada foi alterado», para que as chamadas de escrita possam correr em paralelo.
- Se uma revisão for interrompida à força, essa verificação não chega a correr; a chamada fica registada como interrompida.

**Conceitos explicados ao Carlos**

- Acelerómetro: sensor que mede a inclinação do telemóvel (o mesmo que roda o ecrã).
- HTTP e WebSocket: pedidos pontuais contra uma ligação que fica aberta para o servidor avisar todos ao mesmo tempo.
- `minSdk`: versão mínima de Android que a aplicação aceita; escolhe-se pelo aparelho mais antigo a suportar.

**Ferramentas de IA.** Claude Code (Claude Fable 5.2) conduziu a sessão e escreveu todos os ficheiros. O Codex (`gpt-6.2-sol`) e o Antigravity (`gemini-4-neon-medium`) geraram uma imagem de teste cada um; o Codex (`gpt-6.2-astra`) reviu os scripts duas vezes e o Antigravity (`gemini-4-neon-xhigh`) reviu os documentos. O Carlos respondeu às perguntas e validou. Todas as chamadas estão em [`../bridges/INDICE.md`](../bridges/INDICE.md).

**Por fazer**

- Etapa E1 do plano: gravar o protocolo real do servidor.
- Ligar o Pocophone F1 do Afonso por USB quando houver um ecrã para ver.
- O Afonso tem de aceitar o convite do GitHub para o repositório.

---

## Quarta-feira, 9 de dezembro de 2026 — Protocolo real (etapa E1)

**Contexto.** Sessão 02, aberta pelo Claude da sessão de preparação a pedido do Carlos, na pasta do projeto, em Fable 5.2 com esforço «max». A meio, o Carlos pediu que o trabalho corresse em «ultracode»; o Claude verificou que «max» é o nível mais alto que consegue ver e definir, e disse-o. O Afonso não participou.

**O que se fez**

- Fechada a transcrição da sessão 01 e criada a ficha desta sessão. O exportador passou a reconhecer o «pedido de abertura» de uma sessão aberta por outra, que não é um prompt da equipa.
- Lido o cliente web de referência do docente, para comparar comportamentos.
- Escrito o script de captura (`scripts/capturar_protocolo.py`): joga sessões de teste com jogadores simulados e grava todos os pedidos HTTP e mensagens WebSocket. Não depende de nenhuma biblioteca externa.
- Jogadas cinco partidas de teste no servidor real (quinze rondas): duas partidas completas, uma com saídas e reentradas, uma com circuitos incompletos e paragens na borda dos nós, e uma com uma quebra de rede a meio de um circuito.
- Escrito um servidor de ensaio local (`scripts/servidor_de_ensaio.py`), modelado nas capturas.
- Escrito `docs/protocolo.md` e atualizadas as regras do projeto, o plano, as decisões e o README.
- Enquanto as revisões corriam: esqueleto Android da E2 e rascunho da rede e dos modelos da E3 (por publicar).

**O que o servidor real mostrou**

- Criar uma sala devolve 200 (o enunciado diz 201); o arranque devolve o objeto da sessão com o estado `running`.
- A lista de níveis usa `title` e `rounds`; o `pong` vem sem o campo `d`; `time_s` vem como número decimal.
- Cada ronda dura sempre o tempo todo, mesmo que todos respondam; entre rondas passam 8 segundos.
- `game_over` não vem ordenado por pontos.
- `GET .../results` respondeu 500 nas cinco partidas.
- O nível «Fundamentos» tem uma ronda de um tipo que o enunciado não descreve (`true_false`).
- As listas de jogadores já trazem os pontos de quem acertou antes de a ronda acabar.
- Quem perde a ligação deixa de existir na sala: se reentrar com o mesmo nome, volta com 0 pontos.
- No circuito, o servidor aceitou nós declarados cerca de 1,2 s depois de a esfera lá chegar (o cliente web espera 3 s) e paragens a 80 % do raio. Completar valeu 200 pontos ao primeiro e 180 ao segundo; dois nós sem concluir valeram 20.

**Decisões** (técnicas, do Claude; estão em `docs/decisoes.md`, n.os 19 a 27)

- Arena quadrada, com a esfera a começar no centro; um nó conta quando o centro da esfera está dentro do círculo.
- Tempo de permanência igual a `hold_ms`, sem os dois segundos a mais do cliente web.
- A classificação final pede-se a `.../results` e, se falhar, à sala; o pódio recebido em `game_over` nunca é trocado por essa lista.
- A aplicação nunca fecha a ligação por iniciativa própria a meio de um jogo, e sair pede confirmação.
- A meio de uma ronda não se mostram pontuações; depois do fim do jogo ignoram-se entradas e saídas.
- No servidor do docente só se joga como um cliente normal; os erros testam-se no servidor de ensaio.

**Verificação**

- **Scripts, pelo Codex** (`gpt-6.2-astra`, esforço `xhigh`), em duas passagens. A primeira encontrou 28 problemas (6 altos). Os mais importantes: o código de criação podia ir parar ao nome de um ficheiro se fosse passado num argumento, ou ficar numa captura se o servidor o devolvesse como número; os jogadores simulados podiam enviar `progress` depois do fim da ronda e, depois de um atraso, duas mensagens seguidas (acima dos 15 Hz); o cenário de sondas arrancava uma sala «inexistente» que, por azar, podia existir e ser de outra equipa; o cliente WebSocket aceitava tramas que a norma proíbe; o exportador podia confundir um aviso automático com o pedido de abertura. O script de captura foi reescrito. A segunda passagem deu 18 dos 28 como resolvidos e 10 como parcialmente resolvidos, e apontou mais 19 pontos (4 altos): pedidos HTTP que não se conseguiam cancelar, a captura que se perdia se o resumo falhasse, a retoma do circuito depois de uma reentrada falhada e um identificador errado na ficha que podia tirar um prompt à contagem da equipa. Foram todos corrigidos e cobertos por testes; esta última ronda de correções foi verificada pelos testes e não por uma terceira passagem.
- **Documento do protocolo, pelo Antigravity** (`gemini-4-neon-xhigh`): 20 achados (5 altos). Confirmou os 26 exemplos JSON nas capturas e apanhou afirmações sem prova. A mais grave era minha: eu tinha escrito que quem reentra «mantém a pontuação», quando todas as reentradas gravadas tinham sido com 0 pontos. Fiz uma partida para o medir e era o contrário: os pontos perdem-se. Apanhou também que as listas de jogadores revelam quem acertou antes do fim da ronda, e que três linhas da tabela de «diferenças» não eram diferenças.
- **Testes automáticos dos scripts**: 267 casos (132 da captura e do servidor de ensaio, 52 do exportador, 83 das bridges e do commit). Os testes da captura correm contra o servidor de ensaio, nunca contra o servidor do docente.

**Problemas encontrados**

- O classificador de segurança da aplicação Claude recusou o cenário de pedidos deliberadamente inválidos ao servidor do docente, e também a leitura do ficheiro local de termos reservados. As duas recusas foram respeitadas. Os pedidos inválidos ficaram num cenário à parte, com um pedido de cada vez e pausas entre eles, que só corre com autorização da equipa.
- `GET .../results` está avariado no servidor (500). A aplicação tem um recurso, mas esse recurso não devolve o pódio: devolve quem está na sala nesse instante.
- O disco desceu de 8,3 GB para 7,1 GB livres com as primeiras compilações do Gradle. O limite combinado é 5 GB.

**Conceitos novos desta etapa**

- Captura de protocolo: gravar o que passa na rede entre um cliente e um servidor, para saber o que o servidor faz de facto e não o que a documentação diz.
- Servidor de ensaio: uma imitação do servidor, a correr no próprio computador, para testar situações que não se devem provocar no servidor verdadeiro.

**Ferramentas de IA.** Claude Code (Claude Fable 5.2) conduziu a sessão e escreveu os scripts e os documentos. O Codex (`gpt-6.2-astra`) reviu os scripts duas vezes; o Antigravity (`gemini-4-neon-xhigh`) reviu o documento do protocolo. As três chamadas estão em [`../bridges/INDICE.md`](../bridges/INDICE.md).

**Por fazer**

- A equipa decide: autorizar ou não as sondas de pedidos inválidos; como tratar as rondas `true_false`; avisar ou não o docente de que `.../results` responde 500.
- Etapa E2: publicar o esqueleto Android e confirmar que compila num clone limpo.
- Etapa E3: rede e modelos, com revisão do Codex antes do commit.

**Estado ao fim deste bloco (15:20).** O bloco parou por ter sido atingido o limite de utilização da conta do Claude. A E1 está fechada e publicada. O esqueleto da E2 está publicado e compila num clone limpo do GitHub. O código da E3 (modelos, HTTP, WebSocket e 57 testes) está na pasta de trabalho, sem commit; a revisão do Codex às etapas E2 e E3 ficou a correr e o registo dela aparece em `historico-ia/bridges/codex/` quando terminar. A sessão seguinte começa por ler essa revisão, corrigir, publicar a E3 e completar o README.

### Esqueleto Android, rede e modelos (etapas E2 e E3) — 15:20 às 15:50

**Feito**

- As duas decisões do Carlos ficaram registadas: sem pedidos inválidos ao servidor do docente e rondas `true_false` como «Tipo não suportado», as duas por agora.
- A E3 ficou fechada: modelos de dados que aceitam tanto a forma do enunciado como a do servidor real, cliente HTTP, ligação WebSocket com Flows e 69 testes unitários feitos com as mensagens reais de `docs/capturas/`.
- O README ganhou as secções «Permissões» e «Como compilar».

**Revisão por outra ferramenta**

- O Codex estava sem quota (a chamada falhou em 22 segundos e ficou registada como falhada). A revisão foi feita pelo Antigravity (`gemini-4-neon-xhigh`): 15 achados, 2 deles altos, todos tratados. Os dois altos eram na ligação WebSocket: um fecho do servidor sem código era tratado como falha, e uma mensagem podia chegar depois do evento final.
- O achado com mais peso para o jogo foi o do sinal de vida: de 5 em 5 segundos, uma paragem curta da rede sem fios levava a própria aplicação a cortar a ligação, e quem perde a ligação perde os pontos. Passou a 15 segundos (decisão n.º 30).
- Para ter a certeza de que os testes novos servem, repus de propósito dois dos erros corrigidos: os testes falharam, como deviam. Desfiz a seguir.

**Conceitos novos desta etapa**

- DTO (objeto de transporte de dados): uma classe que copia a forma exata do JSON do servidor e só serve para o ler; os modelos da aplicação são outras classes, mais simples, feitas a partir dessas.
- Condição de corrida: um erro que só aparece quando duas threads fazem coisas ao mesmo tempo numa certa ordem. Resolve-se com uma tranca (`synchronized`), que obriga uma a esperar pela outra.
- Teste de mutação (feito à mão): estragar o código de propósito para ver se o teste dá por isso. Um teste que continua a passar com o código estragado não testa nada.

**Por fazer**

- Etapa E4: trazer a máquina de estados da cópia de trabalho para o repositório, escrever o motor e os ecrãs, e jogar uma partida de escolha múltipla no Honor.
- Avisar o docente de que `GET .../results` responde 500 (texto sugerido na resposta do Claude).

### Fluxo do jogo com escolha múltipla (etapa E4) — 15:50 às 16:45

**Feito**

- O jogo ficou escrito como uma máquina de estados (`jogo/`), com um motor que trata da rede e dos temporizadores, e ecrãs simples que desenham o estado (`ui/`).
- Uma partida de escolha múltipla foi jogada no Honor do princípio ao pódio, contra o servidor real (sala de teste criada no telemóvel) e contra o servidor de ensaio.
- No servidor de ensaio testaram-se também os erros: código de criação errado, sala inexistente, sessão terminada e uma quebra de rede a meio de uma ronda.

**Decisões** (`docs/decisoes.md`, n.os 33 a 39)

- Até cinco tentativas de religar (1, 2, 4, 8 e 8 segundos); esgotadas, a classificação final pede-se por HTTP.
- A resposta só volta a seguir depois de uma quebra se o servidor não a tinha confirmado, e uma única vez.
- Uma sala cujo jogo já acabou mostra a classificação sem se entrar nela.
- O código de criação aparece como pontos, sai do campo depois de usado e nunca é guardado.

**Problemas encontrados**

- No telemóvel, o campo do código da sala perdia letras ao escrever um espaço ou um hífen. A causa era corrigir o texto depois de escrito; a solução foi usar a transformação de entrada do próprio campo.
- O gestor de palavras-passe do Honor oferecia-se para guardar o código de criação. Desligou-se o preenchimento automático em toda a aplicação.
- A revisão do Antigravity encontrou 17 problemas (4 altos), quase todos em situações de rede má: resultado do circuito em duplicado, prazos de uma ligação antiga a contarem contra a nova, ronda que começa a meio de uma religação. Todos corrigidos e com teste.
- O disco desceu para 4,5 GB livres. O que cresceu foi a memória de troca do macOS (10,5 GB), não o projeto.

**Conceitos novos desta etapa**

- Máquina de estados: descrever um programa como um conjunto de estados e as regras para passar de um a outro. O ecrã passa a ser uma consequência do estado, em vez de cada botão decidir para onde se vai.
- Função pura (ou «sem efeitos»): devolve sempre o mesmo resultado para os mesmos dados e não mexe em mais nada. Testa-se sem rede, sem relógio e sem telemóvel.
- Relógio virtual nos testes: o tempo só avança quando o teste manda, por isso um prazo de 15 segundos confere-se num milésimo de segundo.
- ViewModel: objeto do Android que sobrevive à recriação do ecrã. É lá que vive a ligação ao servidor, para uma mudança de tema não a fechar.

**Por fazer**

- Etapa E5: o Circuito de Energia. O movimento, as regras e a simulação já estão escritos e testados numa pasta de trabalho; falta trazê-los para o repositório, ligar a arena e o acelerómetro e experimentar no telemóvel. A sensibilidade só se afina com o telemóvel na mão.
- Sala cheia e sessão expirada ainda só foram testadas em testes automáticos.

### Circuito de Energia (etapa E5) — 16:20 às 17:15

**Feito**

- O circuito joga-se: o acelerómetro move a esfera, os nós ativam-se pela ordem depois de um segundo seguido lá dentro, a meta conclui, e o resultado segue uma única vez.
- Jogado no Honor contra o servidor de ensaio: três nós, meta e 200 pontos, à primeira tentativa de quem pegou no telemóvel.
- Medido no aparelho: `progress` a 12,3 por segundo, no máximo 13 num segundo (o enunciado pede 10 a 15).

**Decisões** (`docs/decisoes.md`, n.os 40 a 43)

- O telemóvel faz de tabuleiro, sem calibração: deitado e direito, a esfera fica parada.
- Os números do movimento (sensibilidade, atrito, zona morta) estão todos no objeto `Movimento`, para a equipa os afinar.
- Em segundo plano o circuito para; a atividade é única.

**Problemas encontrados**

- A revisão do Antigravity (15 achados, 3 altos) apanhou uma espera que podia fazer perder um circuito concluído no último instante, e o sensor a continuar ligado em segundo plano.
- Ao testar a pausa em segundo plano apareceu outro defeito: voltar à aplicação por outro caminho abria um segundo ecrã inicial por cima do jogo.

**Conceitos novos desta etapa**

- Integração no tempo: calcular a posição seguinte a partir da velocidade e do tempo que passou. Aqui usa-se a solução exata da equação, por isso a esfera anda o mesmo num telemóvel rápido e num lento.
- Zona morta: uma faixa de inclinações pequenas que contam como zero, para o tremor da mão não mexer a esfera.
- Teste de mutação: quase cinquenta regras foram estragadas de propósito, uma de cada vez; os testes apanharam todas as que mudavam o comportamento.

**Por fazer**

- A equipa: jogar o nível «Sensores» no servidor real e dizer se a esfera está fácil de controlar.
- Etapa E6: direção artística (paletas, tipografia e imagens geradas pelas bridges).

### Direção artística, primeira parte (etapa E6) — 17:15 às 17:30

**Feito**

- As duas paletas, com o contraste medido por um teste, a tipografia e as formas; vistas no Honor nos temas claro e escuro.
- Primeiras imagens geradas pelo Antigravity (cinco peças do circuito) e postas na arena, pintadas com a cor do tema.
- `docs/criterios.md`: o que está verificado para cada critério de avaliação.

**Decisões** (`docs/decisoes.md`, n.os 44 e 45)

- As imagens são geradas a uma só cor e pintadas pela aplicação: uma imagem serve os dois temas e as cores são exatamente as da paleta.
- Letras do sistema, por agora (incluir uma letra própria obriga a descarregar ficheiros, o que precisa de autorização).

**Problemas encontrados**

- A ferramenta de imagens do Antigravity esgotou a quota a meio do primeiro lote: ficou a faltar a meta aberta, e os lotes de ícones, ilustrações e fundos podem ficar incompletos.
- O Honor foi desligado do Mac a meio: a arena com as imagens ficou por ver no telemóvel e, por isso, por publicar.
- A linha do enunciado com o código de criação apareceu na saída de um comando. Não foi escrita em ficheiro nenhum.

**Por fazer**

- Voltar a ligar o Honor e ver a arena com as imagens nos dois temas.
- Gerar o que falta (meta aberta, esfera, ícones, ilustrações, fundos, ícone da aplicação) e pô-lo nos ecrãs.
- Revisão da etapa por outra ferramenta, e só depois publicar.

### Direção artística, segunda parte (etapa E6), sem telemóvel — 17:20 às 18:30

**Feito**

- Pré-visualizações de todos os ecrãs nos dois temas (`Previsoes.kt`), para se verem no Android Studio sem telemóvel; os ecrãs foram desenhados em imagens a partir delas.
- Todas as imagens da etapa postas nos ecrãs: esfera, meta aberta, ícones, ilustrações, padrão de fundo, carta da arena e ícone da aplicação.
- Revisão da etapa pelo Codex (11 achados) e correções: dica do circuito para leitor de ecrã, geometria do visor e dos números da arena, contraste garantido por cima dos padrões, avisos por cima do teclado, imagens abertas ao arrancar.
- Segunda verificação pelo Codex, só das correções (9 pontos, todos tratados): a dica podia ficar presa num rumo antigo, duas etiquetas podiam tapar-se, a esfera perdia contraste em cima de um nó ativado.
- 237 testes a passar, lint sem erros; dez erros repostos de propósito, todos apanhados pelos testes novos.

**Decisões** (`docs/decisoes.md`, n.os 46 a 50)

- Ver os ecrãs por pré-visualizações enquanto não há telemóvel; a ferramenta de capturas fica fora do projeto.
- Os fundos usam só o traço das imagens geradas em papel, pintado com cores próprias de cada tema, ténues ao ponto de o texto se ler mesmo em cima de uma linha.
- O leitor de ecrã diz para que lado inclinar o telemóvel no circuito; não é um comando.
- Visor, anel e números da arena com medidas conferidas contra os dois circuitos reais.
- Imagens do circuito abertas em segundo plano ao arrancar.

**Problemas encontrados**

- A quota de imagens do Antigravity esgotou-se pela segunda vez: os dois fundos noturnos não foram gerados (deixaram de ser precisos, ver decisão n.º 44).
- A primeira versão do fundo tirava contraste ao texto onde as linhas lhe passavam por trás; só a revisão deu por isso, porque o teste media fundos lisos.
- A primeira correção da dica tinha ela própria um erro (a espera recomeçava do zero e a dica podia nunca ser dita): a lógica do tempo estava dentro do ecrã, onde não havia teste. Passou para o pacote do jogo, com testes em tempo virtual.
- Com os dados reais do nível «Sensores», o visor da meta saía do desenho: as pré-visualizações usavam só o segundo circuito, onde isso não acontecia. Passaram a ter os dois.

**Por fazer**

- Com um telemóvel ligado: ver os dois temas, o ícone e a abertura da aplicação; ouvir as dicas do circuito com o TalkBack; confirmar os avisos por cima do teclado; repor o modo escuro do Honor (ficou forçado: `adb shell cmd uimode night no`).
- Jogar o nível «Sensores» no servidor real e afinar a sensibilidade da esfera.
- Etapa E7 (som e música).

### Entrega adiantada (E9) e som (E7), sem telemóvel — 20:15 às 21:25

**Feito**

- Registo da etapa E6 publicado, com a transcrição.
- Verificações da entrega feitas uma primeira vez: clone limpo a compilar do zero, APK inspecionados, procura de segredos nos ficheiros e em todo o histórico; README organizado pelo que o enunciado pede e conferido contra o código pelo Codex (14 imprecisões corrigidas).
- Som: oito sons calculados por um script do projeto, as regras de quando há som, a parte que fala com o Android e o interruptor no ecrã inicial. Revisto duas vezes pelo Antigravity (15 e 7 achados, todos tratados).
- 257 testes da aplicação a passar; 29 erros repostos de propósito, todos apanhados.

**Decisões** (`docs/decisoes.md`, n.os 51 a 53; 25, 34 e 45 precisadas)

- Sons calculados por script, em vez de gerados pelo Stable Audio: o modelo não cabia no disco.
- Só há som com o interruptor ligado, a aplicação à vista e o telemóvel fora do modo silencioso; a música só nas esperas, e cede sempre a vez.
- WAV sem compressão, depois de a revisão apontar que o Opus em OGG pode falhar no Android 8 e 9.

**Problemas encontrados**

- O gerador de áudio local não tinha o modelo (5,9 GB) e o Mac tinha 5,2 GB livres e a memória de troca quase cheia.
- O Codex ficou sem quota a meio da revisão do som; fez-se com o Antigravity.
- A primeira versão da parte Android do som tinha quatro erros sérios que nenhum teste podia apanhar (só correm num telemóvel): foi a revisão por outra ferramenta que os encontrou. Continua por ouvir num aparelho.
- A linha do enunciado com o código de criação voltou a aparecer na saída de um comando. Não foi escrita em ficheiro nenhum.

**Por fazer**

- Com um telemóvel ligado: ouvir o som (volumes, repetição da música, modo silencioso, uma chamada a meio), além do que já vinha da E6 (temas, ícone, TalkBack, avisos por cima do teclado) e dos casos de erro da E8.
- O Carlos e o Afonso ouvirem a amostra dos sons e dizerem se gostam; se preferirem os do Stable Audio, libertar cerca de 8 GB e autorizar a descarga do modelo.
- Jogar o nível «Sensores» no servidor real; decidir a visibilidade do repositório para a entrega.

### Revisão global da aplicação (etapa E8, sem telemóvel) — 21:15 às 22:05

**Feito**

- Revisão cruzada pelo Antigravity: a aplicação inteira contra os 36 requisitos do enunciado e contra o que pode correr mal numa demonstração. Nada crítico nem alto; 13 achados médios e baixos, todos tratados.
- Verificação das correções (mais 9 pontos, tratados). 275 testes a passar; 16 erros repostos de propósito, todos apanhados.

**Decisões** (`docs/decisoes.md`, n.os 54 a 56; n.º 34 revista)

- Antes de religar, ver por HTTP como está a sala; se o jogo acabou, pedir a classificação sem voltar a entrar.
- Guardar o nome e o código da sala para o caso de o Android fechar a aplicação.
- Pormenores de ecrã: sem ecrã dividido, botão de começar antes da lista, confirmação ao sair do lobby para quem criou a sala, nada cortado com letra grande, avisos sem fila.

**Problemas encontrados**

- Uma correção trouxe um problema novo que só a segunda leitura apanhou: a resposta atrasada de um pedido de uma quebra anterior podia estragar a religação seguinte.
- O disco desceu para 4,5 GB livres (limite combinado: 5 GB) por causa da memória de troca do macOS.

**Por fazer**

- Tudo o que precisa de um telemóvel: ver e ouvir a aplicação, os casos de erro da E8 (sala cheia, sessão expirada, classificação no fim), o teste de esforço da interface, o nível «Sensores» no servidor real e o segundo telemóvel.
- Antes da entrega: repetir as verificações da E9 sobre o último commit e decidir a visibilidade do repositório.

### Testes no telemóvel (etapas E6, E7 e E8) — 22:15 às 23:52

**Feito**

- O Honor só apareceu no `adb` às 22:42: a depuração USB estava desligada no telemóvel.
- Na versão final, contra o servidor de ensaio e com uma ponte local que regista cada pedido e deixa cortar a rede: os dois temas e o ícone; uma partida completa de perguntas; todos os casos de erro (sala inexistente, sala cheia, sessão terminada, sessão expirada, código de criação inválido); a religação com verificação por HTTP e as cinco tentativas esgotadas; a classificação recuperada quando o jogo acaba durante a quebra (também com os resultados a responder 500); a saída com confirmação; o segundo plano; a letra a dobrar; o fecho da aplicação pelo Android.
- O Carlos jogou à mão os dois circuitos do nível de ensaio e concluiu-os (200 pontos cada); o telemóvel envia a posição cerca de 12 vezes por segundo.
- Som: a música toca e cala-se nos momentos certos (lido no estado de áudio do Android) e o Carlos confirmou que se ouve.
- Teste de esforço da interface: toques repetidos, respostas a dobrar, cancelamentos a meio com o servidor atrasado, interruptor de som, nome com HTML. Tudo se aguentou.
- Dois defeitos pequenos encontrados e corrigidos. Revisão do Codex: três achados médios e três baixos, tratados (um deles, comparar também o nome do jogador, não foi seguido). Verificação das correções: os seis dados por resolvidos ou encerrados, mais dois médios e três baixos sobre casos muito raros; dois ficaram como limites conhecidos na decisão n.º 57, o resto foi acertado. 287 testes a passar; 15 erros repostos de propósito, todos apanhados.

**Decisões** (`docs/decisoes.md`, n.º 57)

- Quem criou a sala e volta a entrar nela continua a poder começá-la (a aplicação lembra-se da última sala criada durante duas horas, e esquece-a quando o servidor a dá por acabada).
- A linha da contagem de respostas existe desde o início da ronda, para o botão de sair não saltar.
- Não se compara o nome do jogador para decidir quem criou a sala (o Codex preferia que sim; a decisão explica porquê).

**Problemas encontrados**

- **Toques fora da aplicação.** O último teste eram 240 toques ao acaso dentro da área da aplicação. Uma notificação apareceu por cima dela e alguns toques foram parar ao WhatsApp do telemóvel durante cerca de vinte segundos. O teste foi parado e o Carlos avisado para confirmar se saiu alguma mensagem sem querer. Não se repete num telemóvel pessoal sem o prender primeiro à aplicação. (Às 00:01 o Carlos confirmou que não saiu nenhuma mensagem.)
- O disco voltou a descer abaixo do limite combinado (3,3 GB livres), por causa da memória de troca do macOS.
- O painel de volume do telemóvel tapa a leitura do ecrã pelas ferramentas de teste: dois guiões pararam por causa disso.

**Por fazer**

- Uma partida completa contra o servidor real com a versão final (nível «Sensores» incluído), e o Carlos dizer como está a sensibilidade da esfera e se gosta dos sons.
- O Pocophone F1 do Afonso; as dicas do circuito com o TalkBack ligado; um aviso por cima do teclado.
- Antes da entrega: repetir as verificações da E9 sobre o último commit e decidir a visibilidade do repositório.

## 14 de dezembro de 2026

### Partidas contra o servidor do docente e religação em segundo plano (E9) — 14:07 às 14:45

**Feito**

- Três partidas no nível «Sensores», com a sala criada na aplicação do Honor e dois jogadores simulados: criação com o código (escrito a partir da variável de ambiente), «Começar Jogo», circuitos, pergunta respondida no telemóvel, pódio e saída limpa.
- Encontrada e corrigida uma falha séria: em segundo plano, o Android corta a rede à aplicação ao fim de seis a sete segundos, e as tentativas de religar gastavam-se todas sem rede. Agora esperam que a aplicação volte a estar à vista (decisão n.º 59). Confirmado no telemóvel: 15 s fora e a aplicação voltou à mesma ronda.
- O exportador das conversas passou a registar as mensagens que chegam de outra sessão do Claude.
- Verificações da entrega repetidas sobre o commit `9765a35`, e pré-release `v0.1.1` publicada com o APK (instalada no Honor).

**Decisões**

- N.º 59: religar só com a aplicação à vista. Um serviço em primeiro plano resolveria de vez, mas pede uma permissão que o enunciado não autoriza; fica como limitação conhecida no README.

**Problemas encontrados**

- O Honor saiu do USB a meio da primeira partida e o Mac deixou de ver qualquer aparelho USB; voltou depois de o Carlos trocar o cabo.
- O registo do Android no Honor só guarda poucos minutos: o momento da primeira queda já se tinha perdido quando o telemóvel voltou.
- Nos circuitos contra o servidor real, ninguém inclinou o telemóvel: o fluxo foi verificado, a sensibilidade à mão não.

**Por fazer (equipa)**

- Jogar o circuito à mão contra o servidor real e dizer como está a sensibilidade.
- A partida no Pocophone do Afonso.
- Decidir a visibilidade do repositório para a entrega.

### Sóis a cores, ecrãs sem deslocar, camadas e animações — 14:53 às 15:40

**Feito**

- Dois sóis a cores gerados pelo Codex (apagado e aceso), recortados do fundo verde por um script novo, nas opções, nos níveis e nos nós do circuito (decisão n.º 60).
- Ecrãs que cabem sem deslocar, fundo em camadas com paralaxe, transições e pequenas animações (decisão n.º 61).
- Revisão do Codex em duas rondas; o achado mais sério (uma resposta podia passar para a ronda seguinte durante a transição) ficou corrigido no redutor e verificado por mutação.

**Decisões**

- Os sóis são a exceção à regra das imagens a uma só cor (n.º 44): as cores fazem parte do desenho.
- As opções de resposta e as rondas novas não são animadas: com o tempo a contar, aparecem logo inteiras.

**Problemas encontrados**

- O telemóvel estava desligado do Mac durante o trabalho: a verificação dos ecrãs ficou para depois da instalação.
- O disco do Mac desceu para cerca de 2,7 GB livres (memória de troca do macOS), o que impediu acrescentar testes de captura de ecrã no computador.

**Por fazer**

- Ver os ecrãs novos no telemóvel (instalar quando estiver ligado).
- Responder às perguntas da equipa sobre funcionalidades extra (histórico de partidas, conta).

### Planeta a rolar e pódio animado — 15:19 às 15:45

**Feito**

- O planeta do som e do tempo rola sobre si próprio e já não tem a mancha clara por baixo.
- Pódio do fim do jogo montado a partir de cinco peças geradas pelo Codex, com subida, astros a flutuar, raios a rodar e estrelas a cintilar (decisão n.º 62).
- Revisão do Codex: cinco achados (três médios), todos corrigidos.

**Problemas encontrados**

- O «pequeno problema» que o Carlos queria mostrar no ecrã não ficou visível na captura (o telemóvel estava nas definições): falta saber qual é.

**Por fazer**

- Ver o pódio animado no telemóvel no fim de uma partida.

### Erro na linha «Nível» do «Criar sala» — 15:36

- O Carlos viu o modo «Criar sala» com o aviso das salas de teste escrito uma letra por linha. Causa: o cabeçalho «Nível» esticava-se à largura toda da linha (commit `81cd9e7`). Corrigido e visto no telemóvel.
- Lição: as revisões estáticas e a estimativa de alturas não chegam para a disposição dos ecrãs; depois de mexer num ecrã, abri-lo no telemóvel antes do commit.

### Meta a cores e segredo do observatório — 16:05

**Feito**

- Meta do circuito a cores, no estilo dos sóis (decisão n.º 63).
- Segredo: sete toques seguidos no observatório abrem a cúpula e fazem cair uma chuva de estrelas cadentes com os nomes da equipa.
- Revisão do Codex: três achados baixos, dois corrigidos e um aceite.

**Por fazer**

- Ver a meta nova numa ronda de circuito no telemóvel.

### Segredo visto no telemóvel e release 0.2.1 — 16:30

- No Honor, o `Toast` cancelado continuava por cima do cartão da cúpula: trocado por um aviso desenhado pela aplicação. Estrelas cadentes maiores. Publicada a 0.2.1.
- Por ver numa partida: a meta a cores e o pódio animado.

## 16 de dezembro de 2026

### Registo do Carlos reconstruído — sessão 01

- A partir de `cc977e2` (14/12, 15:30), cada registo da sessão 02 substituiu este diário e o histórico de prompts do Carlos em vez de lhes acrescentar uma entrada. Ficaram só as últimas entradas.
- Reconstruídos a partir do Git: a última versão inteira (`81cd9e7`) e, por ordem, as entradas escritas em cada commit seguinte. Nada da versão atual se perdeu. O registo do Afonso e as transcrições estavam intactos.
- Regra para as próximas entradas: acrescentar sempre no fim do ficheiro, nunca o reescrever inteiro.
