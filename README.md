# Aperture Quiz

Cliente Android nativo do **Quiz Arena**, o jogo de perguntas multijogador usado nas aulas. Cada aluno entra numa sala com o telemóvel, responde a perguntas de escolha múltipla e joga o Circuito de Energia inclinando o aparelho. O servidor e o ecrã central são do docente; este repositório contém apenas a aplicação do jogador.

> **Estado em 9 de dezembro de 2026: os dois tipos de ronda jogam-se e a aplicação já tem o aspeto final (etapa E6 de 9).** Do telemóvel já se cria ou se entra numa sala, espera-se no lobby, responde-se às perguntas, joga-se o Circuito de Energia inclinando o aparelho, vê-se a correção e a classificação de cada ronda e chega-se ao pódio. As perguntas foram jogadas num telemóvel real contra o servidor do docente; o circuito, por agora, só contra o servidor de ensaio. O aspeto final (duas paletas, imagens geradas) foi visto em imagens desenhadas a partir das pré-visualizações dos ecrãs e ainda não num telemóvel. Falta o som. Este README é atualizado no fim de cada etapa e só dá como feito o que foi verificado, dizendo sempre como.

## Equipa

| Nome | N.º de estudante | GitHub |
|---|---|---|
| Carlos Gameiro | 28504 | [Loogatoxx](https://github.com/Loogatoxx) |
| Afonso Trindade | 28292 | [Afonso4538](https://github.com/Afonso4538) |

TeSP em Tecnologias e Programação de Sistemas de Informação (TPSI), Instituto Politécnico de Tomar.

## O que a aplicação tem de fazer

1. **Entrar ou criar uma sala.** O jogador escreve o nome e o código de uma sala (5 caracteres), ou cria uma sala de teste a partir de um nível publicado.
2. **Esperar no lobby.** Mostra o código da sala e a lista de jogadores em tempo real. Quem criou a sala pode começar o jogo.
3. **Jogar rondas de dois tipos**, por qualquer ordem:
   - **Escolha múltipla:** uma pergunta e várias opções; a resposta é enviada uma única vez.
   - **Circuito de Energia:** uma esfera controlada pela inclinação do telemóvel (acelerómetro) tem de ativar vários nós pela ordem certa e parar na meta.
4. **Ver os resultados.** Correção da ronda, classificação intermédia e pódio final.

O servidor decide tudo: prazos, respostas certas e pontuações. A aplicação recolhe o que o jogador faz, envia-o e mostra o que o servidor devolve.

## Estado dos requisitos

| Requisito do enunciado | Estado |
|---|---|
| Projeto 100 % Kotlin e Jetpack Compose, sem WebView | Feito: compila num clone limpo e abre no telemóvel |
| Ligação HTTP e WebSocket ao servidor, fora da thread principal | Feito |
| Entrar numa sala por código e criar sala de teste | Feito; verificado no telemóvel contra o servidor real |
| Lobby com lista de jogadores e arranque do jogo | Feito; verificado no telemóvel contra o servidor real |
| Ronda de escolha múltipla | Feito; verificado no telemóvel contra o servidor real |
| Ronda de Circuito de Energia com acelerómetro | Feito; jogado no telemóvel contra o servidor de ensaio. Falta jogá-lo contra o servidor real e afinar a sensibilidade |
| Ecrãs de espera, resultado da ronda e pódio | Feito, com o aspeto final nos temas claro e escuro; por ver num telemóvel |
| Mensagens de erro em português e saída limpa | Feito para sala inexistente, sessão terminada, código de criação inválido e quebras de ligação (verificado no telemóvel contra o servidor de ensaio); sala cheia e sessão expirada só em testes automáticos, por agora |
| Ecrã bloqueado na vertical, sem permissões intrusivas | Feito (ver [Permissões](#permissões)) |
| Registo de utilização de IA | Em curso (ver [`historico-ia/`](historico-ia/)) |

Esta tabela é a lista do que falta. Quando o projeto terminar, os requisitos que ficarem por concluir são listados aqui, como pede o enunciado.

## Decisões técnicas já tomadas

- **Linguagem e interface:** Kotlin e Jetpack Compose (a interface é descrita em código Kotlin, sem ficheiros XML de layout).
- **`minSdk` 26 (Android 8.0).** O telemóvel mais antigo da equipa é um Pocophone F1, que saiu de fábrica com Android 8.1. O nível 26 cobre-o com margem; descer mais obrigaria a suportar versões que a equipa não tem como testar. O outro aparelho de teste é um Honor Magic8 Lite com Android 16.
- **Rede:** OkHttp para HTTP e WebSocket; kotlinx.serialization para JSON, configurado para ignorar campos desconhecidos.
- **Concorrência:** corrotinas e Flows do Kotlin, para a rede nunca bloquear a interface.
- **Versões:** as mesmas do Gradle, do plugin Android e do Kotlin usadas nos exercícios da disciplina, para o projeto abrir sem surpresas no Android Studio das aulas. Estão todas num só ficheiro, `gradle/libs.versions.toml`.

A lista completa das decisões e do porquê de cada uma está em [`docs/decisoes.md`](docs/decisoes.md). O plano por etapas está em [`docs/plano.md`](docs/plano.md). O que está verificado para cada critério de avaliação, e como, está em [`docs/criterios.md`](docs/criterios.md).

## O servidor real

Antes de escrever a aplicação, a equipa jogou sessões de teste contra o servidor do docente com jogadores simulados e gravou todas as mensagens ([`docs/capturas/`](docs/capturas/)). O resultado está em [`docs/protocolo.md`](docs/protocolo.md): cada mensagem com um exemplo real, as diferenças face ao enunciado e os comportamentos sobre os quais o enunciado nada diz. Os que mais pesam na aplicação:

- criar uma sala devolve 200 (e não 201) e a lista de níveis usa `title` e `rounds` (e não `name` e `rounds_count`);
- o `pong` vem sem o campo `d` e `time_s` vem como número decimal;
- cada ronda dura sempre o tempo todo, mesmo que todos já tenham respondido;
- a classificação de `game_over` não vem ordenada por pontos;
- `GET /api/sessions/{code}/results` respondia 500; a aplicação recorre a `GET /api/sessions/{code}`;
- o nível «Fundamentos» tem uma ronda de um tipo que o enunciado não descreve (`true_false`);
- quem perde a ligação e volta a entrar com o mesmo nome regressa com 0 pontos, por isso a aplicação faz tudo para manter a ligação durante o jogo;
- os pontos de quem acerta já vêm nas listas de jogadores antes do fim da ronda, por isso a aplicação não mostra pontuações a meio de uma ronda.

Quando o enunciado e o servidor não coincidem, a aplicação segue o servidor, e os modelos de dados aceitam as duas formas.

## Permissões

A aplicação pede **uma única permissão**:

| Permissão | Para quê |
|---|---|
| `android.permission.INTERNET` | Falar com o servidor do Quiz Arena, por HTTP e por WebSocket. |

Não pede câmara, microfone, contactos, localização nem armazenamento. O acelerómetro não precisa de permissão no Android; o manifesto só declara (`uses-feature`) que a aplicação precisa de um, por causa do Circuito de Energia.

Dois pormenores para quem inspecionar o APK:

- **Tráfego sem cifra só para o servidor.** O servidor do docente usa `http://` e `ws://`, que o Android bloqueia por omissão. A exceção está em `app/src/main/res/xml/network_security_config.xml` e vale apenas para o domínio do servidor; para qualquer outro destino o tráfego sem cifra continua proibido.
- **Uma segunda linha de permissão que não é um pedido.** No manifesto final aparece `pt.ipt.aperturequiz.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. Não foi a equipa que a escreveu nem dá acesso a nada do telemóvel: é uma permissão privada (nível `signature`, ou seja, só a própria aplicação a pode usar) que a biblioteca `androidx.core` declara em todas as aplicações que a incluem.

## Como compilar

1. Clonar o repositório.
2. Abrir a pasta no Android Studio (**File > Open**) e esperar que o Gradle sincronize. Na primeira vez é preciso Internet, porque o Gradle descarrega as bibliotecas.
3. Ligar um telemóvel com a depuração USB ativa e carregar em **Run**.

Não há chaves, ficheiros locais nem passos manuais: o que está no Git chega. O projeto foi criado com o Android Studio 2026.1 e traz o seu próprio Gradle (`./gradlew`).

Pela linha de comandos, com o JDK que vem no Android Studio:

```bash
./gradlew assembleDebug        # compila; o APK fica em app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # corre os testes unitários
```

Os testes não precisam de telemóvel nem de rede: usam as mensagens reais do servidor guardadas em `docs/capturas/` e um servidor de ensaio que corre dentro do próprio teste.

## Como a aplicação está organizada

O jogo é uma **máquina de estados**: em cada momento a aplicação está num estado (ecrã inicial, a entrar, lobby, ronda, fim de ronda, pódio) e só muda de estado quando acontece alguma coisa (o jogador toca num botão, chega uma mensagem do servidor, acaba um prazo).

- **`jogo/Redutor.kt`** tem as regras todas numa função que não faz mais nada: recebe o estado e o que aconteceu, devolve o estado seguinte e a lista do que há a fazer (enviar uma mensagem, abrir a ligação). Como não toca na rede nem no ecrã, testa-se sem telemóvel, repetindo as partidas reais gravadas em `docs/capturas/`.
- **`jogo/MotorJogo.kt`** executa o que essa função manda: faz os pedidos HTTP, abre e fecha o WebSocket e trata dos temporizadores. Os acontecimentos entram numa fila e são tratados um de cada vez.
- **`ui/`** desenha o estado. Não há navegação com histórico: o ecrã é uma função do estado do jogo.
- **`jogo/circuito/`** trata do Circuito de Energia. O telemóvel faz de tabuleiro: deitado e direito, a esfera fica parada; inclinado, rola para o lado que desce. Só o acelerómetro a move, e do sensor só sai a posição da esfera: as leituras nunca são enviadas. A arena é um quadrado desenhado num `Canvas`: as coordenadas e os raios do servidor (de 0 a 1) multiplicam-se pelo lado desse quadrado, em píxeis (o `Canvas` é um pouco maior, para o que se desenha à volta dos alvos não ficar cortado junto às paredes).

## Como testar os casos de erro sem incomodar o servidor do docente

`scripts/servidor_de_ensaio.py` imita o servidor no computador. Com o telemóvel ligado por USB:

```bash
python3 scripts/servidor_de_ensaio.py --porta 8080
```

```bash
adb reverse tcp:8080 tcp:8080
```

```bash
adb shell am start -n pt.ipt.aperturequiz/.MainActivity --es servidor http://127.0.0.1:8080
```

O último comando só funciona nas versões de desenvolvimento da aplicação; a versão final só conhece o endereço do enunciado.

## Estrutura do repositório

```
aperture-quiz/
├── README.md              este ficheiro
├── CLAUDE.md              regras do projeto para o Claude Code
├── AGENTS.md              regras do projeto para o Codex e o Antigravity
├── app/                   a aplicação Android
│   └── src/
│       ├── main/java/pt/ipt/aperturequiz/
│       │   ├── modelo/    os dados do jogo como a aplicação os usa (níveis, salas, desafios, pontuações)
│       │   ├── rede/      pedidos HTTP, ligação WebSocket e leitura das mensagens do servidor
│       │   ├── jogo/      as regras do jogo: os estados, o que faz passar de um a outro e o motor que os põe a andar
│       │   │   └── circuito/  o Circuito de Energia: movimento da esfera, regras dos nós, acelerómetro e simulação
│       │   └── ui/        ecrãs (um por estado do jogo), componentes e tema, em Jetpack Compose
│       ├── main/res/      textos, imagens (drawable-nodpi), ícone e configuração de rede
│       ├── debug/         só nas versões de desenvolvimento: pré-visualizações de todos os ecrãs (ui/Previsoes.kt)
│       │                  e autorização para falar com o servidor de ensaio
│       └── test/          testes unitários, feitos com as mensagens reais
├── gradle/                versões das bibliotecas (libs.versions.toml) e o Gradle do projeto
├── build.gradle.kts, settings.gradle.kts, gradlew    o projeto Gradle, na raiz
├── docs/
│   ├── decisoes.md        decisões tomadas e porquê
│   ├── plano.md           etapas do trabalho e estado de cada uma
│   ├── protocolo.md       o que o servidor real faz, mensagem a mensagem
│   ├── capturas/          mensagens reais gravadas em sessões de teste
│   ├── direcao-artistica.md   direção visual e sonora
│   └── ferramentas-ia.md  que ferramenta de IA faz o quê
├── historico-ia/          registo integral da utilização de IA
└── scripts/               captura do protocolo e servidor de ensaio, bridges para outras IA,
                           commits da equipa, exportação das conversas, limpeza de termos
                           reservados e os testes destes scripts
```

Dois scripts servem diretamente o desenvolvimento da aplicação:

- `scripts/capturar_protocolo.py` joga sessões de teste contra o servidor real e grava as mensagens. Precisa do código de criação de salas na variável de ambiente `QUIZ_ARENA_CODIGO`; o código nunca fica escrito nas capturas.
- `scripts/servidor_de_ensaio.py` é uma imitação local do servidor, feita a partir das capturas, para testar os casos de erro (sala cheia, sala inexistente, sessão terminada) sem incomodar o servidor do docente.

O projeto Android (Gradle) está na raiz do repositório, para abrir diretamente no Android Studio.

## Registo de utilização de IA

Este trabalho é feito com assistência de IA, de forma declarada. A pasta [`historico-ia/`](historico-ia/) guarda, para cada elemento do grupo, o histórico de prompts e um diário de bordo, e ainda a transcrição integral das conversas e o registo de cada pedido feito a outras ferramentas (Codex e Antigravity). O [`historico-ia/README.md`](historico-ia/README.md) explica como cada registo é produzido.

## Direção visual e créditos

A estética da aplicação é inspirada no ambiente de astronomia e fotografia do nível «Aperture», criado por chunlv1 no jogo Geometry Dash: cartas celestes, órbitas em traço fino, cantos de visor e o diafragma de uma objetiva. É apenas inspiração: nada é copiado do jogo.

- **Dois temas, um sistema.** «Carta celeste» (papel e tinta) no modo claro do telemóvel e «céu noturno» no escuro. As formas, os espaçamentos e a letra são os mesmos; só mudam as cores, e o contraste de cada par de cores é medido por um teste.
- **Imagens geradas para este projeto.** As peças do circuito (nós, visor, anel, meta, esfera), os ícones, as ilustrações, os fundos e o ícone da aplicação foram gerados por IA (Antigravity e Codex), a pedido da equipa, a uma só cor; a aplicação pinta-os com a cor do tema. A lista das imagens, com o pedido que deu origem a cada uma, está em [`docs/direcao-artistica.md`](docs/direcao-artistica.md).
- **Legível e utilizável por mais gente.** O contraste do texto é medido por testes, também por cima das linhas dos fundos; os alvos de toque têm pelo menos 56 dp; e, no circuito, quem usa leitor de ecrã ouve para que lado inclinar o telemóvel (por verificar com o TalkBack num telemóvel).
- **Ver os ecrãs sem telemóvel.** `app/src/debug/java/pt/ipt/aperturequiz/ui/Previsoes.kt` tem uma pré-visualização de cada ecrã nos dois temas: basta abri-lo no Android Studio.

O som e a música (etapa seguinte) também vão ser originais, gerados para este projeto.
