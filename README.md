# Aperture Quiz

Cliente Android nativo do **Quiz Arena**, o jogo de perguntas multijogador usado nas aulas. Cada aluno entra numa sala com o telemóvel, responde a perguntas de escolha múltipla e joga o Circuito de Energia inclinando o aparelho. O servidor e o ecrã central são do docente; este repositório contém apenas a aplicação do jogador.

> **Estado em 10 de dezembro de 2026: os dois tipos de ronda jogam-se, e a aplicação tem o aspeto final (com componentes e letra próprios) e som.** Do telemóvel já se cria ou se entra numa sala, espera-se na sala de espera (o *lobby*), responde-se às perguntas, joga-se o Circuito de Energia inclinando o aparelho, vê-se a correção e a classificação de cada ronda e chega-se ao pódio. Tudo isto foi jogado num telemóvel real contra o servidor de ensaio, já com o aspeto final e o som. Contra o servidor do docente foram jogadas as perguntas, ainda antes do aspeto final; falta uma partida completa com a versão atual, o Circuito de Energia incluído. Este README é atualizado no fim de cada etapa e só dá como feito o que foi verificado, dizendo sempre como.

O enunciado pede quatro coisas neste ficheiro. Estão aqui: a [equipa](#equipa); as [funcionalidades](#funcionalidades), a [arquitetura](#arquitetura) e os [requisitos por concluir](#requisitos-estado-e-o-que-falta); o [`minSdk` e a sua justificação](#minsdk-26-android-80); e as [permissões](#permissões), comentadas.

## Equipa

| Nome | N.º de estudante | GitHub |
|---|---|---|
| Carlos Gameiro | 28504 | [Loogatoxx](https://github.com/Loogatoxx) |
| Afonso Trindade | 28292 | [Afonso4538](https://github.com/Afonso4538) |

TeSP em Tecnologias e Programação de Sistemas de Informação (TPSI), Instituto Politécnico de Tomar.

## Funcionalidades

O que a aplicação faz hoje:

1. **Entrar ou criar uma sala.** O jogador escreve o nome e o código de uma sala (5 letras ou algarismos), ou cria uma sala de teste escolhendo um dos níveis que o servidor publica. As salas criadas na aplicação são sempre de teste.
2. **Esperar no lobby (a sala de espera).** Mostra o código da sala em letras grandes, para se ditar, e a lista de jogadores em tempo real. Só quem criou a sala na aplicação vê o botão «Começar Jogo». Continua a vê-lo se sair e voltar a entrar com o código, ou se o Android fechar a aplicação entretanto (vale para a última sala que criou, durante as duas horas que uma sala dura no servidor). Quem entra com o jogo a decorrer espera pela ronda seguinte; quem escreve o código de uma sala cujo jogo já acabou vê os pontos de quem ainda lá está, sem entrar.
3. **Jogar rondas de dois tipos**, por qualquer ordem:
   - **Escolha múltipla:** uma pergunta e várias opções; a resposta é enviada uma única vez e as opções ficam logo bloqueadas. A correção só aparece quando o servidor fecha a ronda.
   - **Circuito de Energia:** uma esfera movida só pela inclinação do telemóvel (acelerómetro) tem de ativar os nós pela ordem certa, mantendo-se dentro de cada um o tempo pedido, e depois manter-se dentro da meta o mesmo tempo. Quem conclui vê os pontos que o servidor lhe deu logo que ele os comunica.
   - Um tipo de ronda que a aplicação não conhece mostra «Tipo não suportado nesta versão» e o jogo continua na ronda seguinte. É o caso das rondas `true_false` do nível «Fundamentos», que o enunciado não descreve (decisão n.º 29 da equipa).
   - Em qualquer ronda vê-se o tempo que falta e, nas perguntas, quantos jogadores já responderam.

   A exceção ao «uma única vez»: se a ligação cair antes de o servidor confirmar que recebeu a resposta (ou o resultado do circuito) e a aplicação voltar a entrar na mesma ronda ainda a tempo, o que ficou por confirmar segue mais uma vez, e só uma (decisão n.º 35). Sem isso, quem respondeu a tempo podia ficar sem resposta por causa de uma falha de rede.
4. **Ver os resultados.** No fim de cada ronda, a correção ou os pontos do circuito e a classificação; no fim do jogo, o pódio, com um botão que fecha a ligação de forma limpa e volta ao início.
5. **Aguentar os imprevistos.** Mensagens em português para sala inexistente, sala cheia, sessão terminada, sessão expirada e código de criação inválido, sempre com um caminho de volta ao início. Se a rede cair a meio, a aplicação volta a ligar-se sozinha, até cinco vezes; antes de cada tentativa vê por HTTP como está a sala. Se o jogo acabou entretanto, não volta a entrar (o servidor punha-a na sala outra vez, com zero pontos): vai buscar a classificação final por HTTP. Sair a meio de um jogo pede confirmação, porque no servidor real quem sai perde os pontos; e quem criou a sala também confirma antes de sair do lobby, porque sem ele ninguém a pode começar. Se o Android fechar a aplicação para libertar memória com o jogador numa sala, ela reabre com o nome e o código já escritos e diz o que aconteceu; quem tinha criado a sala (a última que criou) continua a poder começá-la.
6. **Cuidar do telemóvel durante o jogo.** O ecrã fica na vertical, sem ecrã dividido. Dentro de uma sala o ecrã não se apaga sozinho (um telemóvel que adormece larga a rede). Com a aplicação fora de vista, o circuito deixa de ler o acelerómetro: um telemóvel no bolso não joga sozinho.
7. **Som, se o jogador quiser.** Sete efeitos (tocar numa opção, resposta recebida, nó ativado, circuito concluído, fim de ronda certo e errado, pódio) e uma música de fundo calma nas esperas. Só há som com o interruptor «Som» do ecrã inicial ligado, a aplicação à vista e o telemóvel fora do modo silencioso; a música não interrompe uma chamada nem o que o jogador já estiver a ouvir. Tudo o que soa também se vê no ecrã.
8. **Dois temas e atenção a quem vê ou ouve pior.** Tema claro («carta celeste») e escuro («céu noturno»), conforme o telemóvel; contraste do texto medido por testes; botões com pelo menos 56 dp de altura; ecrãs conferidos com a letra do telemóvel no tamanho máximo; e, no circuito, indicações por palavras para quem usa leitor de ecrã («Nó 2: inclina para a frente e para a direita.»). Estas indicações estão implementadas e testadas, mas ainda não foram ouvidas com o TalkBack num telemóvel.
9. **Ecrãs que cabem num só ecrã, em camadas e com movimento.** Cada ecrã cabe sem deslocar (só desloca com letra muito grande, teclado aberto ou listas compridas). A interface muda por cima de um fundo parado, que desliza um pouco a cada ecrã novo; as listas chegam linha a linha e os sóis das escolhas e dos nós do circuito acendem-se; o planeta do som e do tempo rola sobre si próprio, e o pódio final é montado peça a peça, com os astros a flutuar. Com «Remover animações» ligado no Android, nada se mexe. A meta do circuito acompanha os sóis, fechada em estanho e aberta em ouro. Decisões n.º 60 a 63 em [`docs/decisoes.md`](docs/decisoes.md).

O servidor decide tudo: prazos, respostas certas e pontuações. A aplicação recolhe o que o jogador faz, envia-o e mostra o que o servidor devolve, sem recalcular nada.

## Requisitos: estado e o que falta

| Requisito do enunciado | Estado |
|---|---|
| Projeto 100 % Kotlin e Jetpack Compose, sem WebView | Feito: um clone limpo compila do zero (versão de desenvolvimento e versão final) e a aplicação abre no telemóvel |
| Ligação HTTP e WebSocket ao servidor, fora da thread principal | Feito |
| Entrar numa sala por código e criar sala de teste | Feito; verificado no telemóvel contra o servidor real |
| Lobby com lista de jogadores e arranque do jogo | Feito; verificado no telemóvel contra o servidor real |
| Ronda de escolha múltipla | Feito; verificado no telemóvel contra o servidor real |
| Ronda de Circuito de Energia com acelerómetro | Feito; jogado à mão no telemóvel contra o servidor de ensaio (dois circuitos concluídos). Contra o servidor real, a 14 de dezembro, três partidas completas no nível «Sensores» com a ronda a decorrer do princípio ao fim, mas sem ninguém a inclinar o telemóvel. Falta a equipa jogá-lo à mão contra o servidor real e dizer se a sensibilidade está boa |
| Ecrãs de espera, resultado da ronda e pódio | Feito, com o aspeto final nos temas claro e escuro; vistos no telemóvel |
| Mensagens de erro em português e saída limpa | Feito para sala inexistente, sala cheia, sessão terminada, sessão expirada, código de criação inválido e quebras de ligação; tudo verificado no telemóvel contra o servidor de ensaio |
| Ecrã bloqueado na vertical, sem permissões intrusivas | Feito (ver [Permissões](#permissões)) |
| Registo de utilização de IA | Em curso (ver [`historico-ia/`](historico-ia/)) |

**Por concluir, a 14 de dezembro de 2026:**

- jogar o Circuito de Energia à mão contra o servidor real e a equipa dizer se a sensibilidade da esfera está boa (o resto da partida já foi verificado contra o servidor real: [`docs/criterios.md`](docs/criterios.md), secção 5.2);
- ouvir as indicações do circuito com o leitor de ecrã (TalkBack) e confirmar que um aviso aparece por cima do teclado;
- testar no segundo telemóvel da equipa (o mais antigo);
- a equipa dizer se gosta dos sons e dos volumes (o som é uma decisão da equipa e não um requisito do enunciado), e ver o que acontece à música com uma chamada ou outra aplicação a tocar.

**Limitação conhecida.** Em segundo plano, o Android corta a rede à aplicação ao fim de poucos segundos (medido num Android 16), e o servidor tira o jogador da sala; quem volta ao jogo reentra sozinho, mas com zero pontos, porque o servidor trata quem reentra como um jogador novo. Evitá-lo exigiria um serviço em primeiro plano, que precisa de uma permissão que o enunciado não autoriza. Durante uma partida, a aplicação deve ficar à frente (o ecrã não se apaga sozinho dentro de uma sala). Ver a decisão n.º 59 em [`docs/decisoes.md`](docs/decisoes.md).

Na noite de 9 de dezembro, o aspeto final, o som, todos os casos de erro, a religação, a recuperação da classificação no fim e o teste de esforço da interface foram verificados no telemóvel contra o servidor de ensaio (resultados em [`docs/criterios.md`](docs/criterios.md), secção 5.1).

Quando o projeto terminar, o que ficar por concluir fica listado aqui, como pede o enunciado. O que está verificado para cada critério de avaliação, e como, está em [`docs/criterios.md`](docs/criterios.md).

## Arquitetura

O jogo é uma **máquina de estados**: em cada momento a aplicação está num estado (ecrã inicial, a entrar, lobby, ronda, fim de ronda, pódio) e só muda de estado quando acontece alguma coisa (o jogador toca num botão, chega uma mensagem do servidor, acaba um prazo).

- **`jogo/Redutor.kt`** tem as regras todas numa função que não faz mais nada: recebe o estado e o que aconteceu, devolve o estado seguinte e a lista do que há a fazer (enviar uma mensagem, abrir a ligação). Como não toca na rede nem no ecrã, testa-se sem telemóvel, repetindo as partidas reais gravadas em `docs/capturas/`.
- **`jogo/MotorJogo.kt`** executa o que essa função manda: faz os pedidos HTTP, abre e fecha o WebSocket e trata dos temporizadores. Os acontecimentos entram numa fila e são tratados um de cada vez.
- **`rede/`** fala com o servidor (pedidos HTTP e ligação WebSocket) e lê as mensagens. Os modelos de dados aceitam campos a mais, campos em falta e as duas formas em que o enunciado e o servidor real diferem.
- **`ui/`** desenha o estado. Não há navegação com histórico: o ecrã é uma função do estado do jogo.
- **`jogo/circuito/`** trata do Circuito de Energia. O telemóvel faz de tabuleiro: deitado e direito, a esfera fica parada; inclinado, rola para o lado que desce. Só o acelerómetro a move, e do sensor só sai a posição da esfera: as leituras nunca são enviadas. A arena é um quadrado desenhado num `Canvas`: as coordenadas e os raios do servidor (de 0 a 1) multiplicam-se pelo lado desse quadrado, em píxeis (o `Canvas` é um pouco maior, para o que se desenha à volta dos alvos não ficar cortado junto às paredes).

As escolhas técnicas:

- **Linguagem e interface:** Kotlin e Jetpack Compose (a interface é descrita em código Kotlin, sem ficheiros XML de layout e sem WebView).
- **Rede:** OkHttp para HTTP e WebSocket; kotlinx.serialization para JSON, configurado para ignorar campos desconhecidos.
- **Concorrência:** corrotinas e Flows do Kotlin, para a rede nunca bloquear a interface.
- **Versões:** as mesmas do Gradle, do plugin Android e do Kotlin usadas nos exercícios da disciplina, para o projeto abrir sem surpresas no Android Studio das aulas. Estão todas num só ficheiro, `gradle/libs.versions.toml`.

A lista completa das decisões e do porquê de cada uma está em [`docs/decisoes.md`](docs/decisoes.md). O plano por etapas está em [`docs/plano.md`](docs/plano.md).

## `minSdk` 26 (Android 8.0)

A aplicação instala-se em telemóveis com Android 8.0 ou mais recente. O telemóvel mais antigo da equipa é um Pocophone F1, que saiu de fábrica com Android 8.1: o nível 26 cobre-o com margem, e descer mais obrigaria a suportar versões que a equipa não tem como testar. O outro aparelho de teste é um Honor Magic8 Lite com Android 16. A aplicação tem como alvo a API 37 (`targetSdk`) e é compilada com a mesma (`compileSdk`); a versão mínima continua a ser o Android 8.0.

## O servidor real

Antes de escrever a aplicação, a equipa jogou sessões de teste contra o servidor do docente com jogadores simulados e gravou todas as mensagens ([`docs/capturas/`](docs/capturas/)). O resultado está em [`docs/protocolo.md`](docs/protocolo.md): cada mensagem com um exemplo real, as diferenças face ao enunciado e os comportamentos sobre os quais o enunciado nada diz. Os que mais pesam na aplicação:

- criar uma sala devolve 200 (e não 201) e a lista de níveis usa `title` e `rounds` (e não `name` e `rounds_count`);
- o `pong` vem sem o campo `d` e `time_s` vem como número decimal;
- cada ronda dura sempre o tempo todo, mesmo que todos já tenham respondido;
- a classificação de `game_over` não vem ordenada por pontos;
- `GET /api/sessions/{code}/results` respondia 500; a aplicação recorre a `GET /api/sessions/{code}`;
- o nível «Fundamentos» tem uma ronda de um tipo que o enunciado não descreve (`true_false`);
- quem perde a ligação e volta a entrar com o mesmo nome regressa com 0 pontos, por isso a aplicação faz tudo para manter a ligação durante o jogo;
- os pontos de quem acerta já vêm nas listas de jogadores (`lobby` e `state`) antes do fim da ronda, por isso a aplicação não mostra essas listas a meio de uma ronda. O que mostra são os pontos do próprio jogador num circuito concluído, quando o servidor lhos comunica (`circuit_score`).

Quando o enunciado e o servidor não coincidem, a aplicação segue o servidor, e os modelos de dados aceitam as duas formas.

## Permissões

A equipa declarou **uma única permissão**. No manifesto final (o que fica dentro do APK) aparece uma segunda, que não foi a equipa a escrever:

| Permissão | Quem a declara | Para quê |
|---|---|---|
| `android.permission.INTERNET` | A equipa, em `app/src/main/AndroidManifest.xml` | Falar com o servidor do Quiz Arena, por HTTP e por WebSocket. |
| `pt.ipt.aperturequiz.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | A biblioteca `androidx.core`, em todas as aplicações que a incluem | Proteger os recetores internos da própria aplicação. Aparece duas vezes no manifesto final: é criada (`<permission>`) e usada (`<uses-permission>`) pela aplicação. Tem o nível `signature`: só uma aplicação com a mesma assinatura a pode obter. Não dá acesso a nada do telemóvel nem aparece ao utilizador. |

Não pede câmara, microfone, contactos, localização nem armazenamento. O acelerómetro não precisa de permissão no Android; o manifesto só declara (`uses-feature`) que a aplicação precisa de um, por causa do Circuito de Energia.

Dois pormenores sobre a rede, para quem inspecionar o APK:

- **Tráfego sem cifra só para o servidor.** O servidor do docente usa `http://` e `ws://`, que o Android bloqueia por omissão. A exceção está em `app/src/main/res/xml/network_security_config.xml` e vale apenas para o domínio do servidor; para qualquer outro destino o tráfego sem cifra continua proibido.
- **Nas versões de desenvolvimento há mais uma exceção**, em `app/src/debug/res/xml/network_security_config.xml`: o próprio computador (`127.0.0.1` e `localhost`), para a aplicação poder falar com o servidor de ensaio. Não entra na versão final.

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

## Como testar os casos de erro sem incomodar o servidor do docente

`scripts/servidor_de_ensaio.py` imita o servidor no computador. Com o telemóvel ligado por USB:

```bash
python3 scripts/servidor_de_ensaio.py --porta 8080
```

```bash
adb reverse tcp:8080 tcp:8080
```

```bash
adb shell am start -S -n pt.ipt.aperturequiz/.MainActivity --es servidor http://127.0.0.1:8080
```

O último comando só funciona nas versões de desenvolvimento da aplicação; a versão final só conhece o endereço do enunciado. O `-S` fecha a aplicação antes de a abrir: o endereço só é lido ao arrancar, e sem ele uma aplicação que já estivesse aberta continuava a falar com o servidor do docente.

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
│       │   └── ui/        ecrãs (um por estado do jogo), componentes, tema e som, em Jetpack Compose
│       ├── main/res/      textos, imagens (drawable-nodpi), letras (font), sons (raw), ícone e configuração de rede
│       ├── debug/         só nas versões de desenvolvimento: pré-visualizações de todos os ecrãs (ui/Previsoes.kt)
│       │                  e autorização para falar com o servidor de ensaio
│       └── test/          testes unitários, feitos com as mensagens reais
├── gradle/                versões das bibliotecas (libs.versions.toml) e o Gradle do projeto
├── build.gradle.kts, settings.gradle.kts, gradlew    o projeto Gradle, na raiz
├── docs/
│   ├── decisoes.md        decisões tomadas e porquê
│   ├── plano.md           etapas do trabalho e estado de cada uma
│   ├── criterios.md       o que está verificado para cada critério de avaliação, e como
│   ├── protocolo.md       o que o servidor real faz, mensagem a mensagem
│   ├── capturas/          mensagens reais gravadas em sessões de teste
│   ├── direcao-artistica.md   direção visual e sonora
│   ├── ferramentas-ia.md  que ferramenta de IA faz o quê
│   └── licencas/          licenças das letras incluídas na aplicação
├── historico-ia/          registo integral da utilização de IA
└── scripts/               captura do protocolo e servidor de ensaio, «bridges» (scripts que chamam outras ferramentas de IA),
                           commits da equipa, exportação das conversas, limpeza de termos
                           reservados e os testes destes scripts
```

Três scripts servem diretamente o desenvolvimento da aplicação:

- `scripts/capturar_protocolo.py` joga sessões de teste contra o servidor real e grava as mensagens. Precisa do código de criação de salas na variável de ambiente `QUIZ_ARENA_CODIGO`; o código nunca fica escrito nas capturas.
- `scripts/servidor_de_ensaio.py` é uma imitação local do servidor, feita a partir das capturas, para testar os casos de erro (sala cheia, sala inexistente, sessão terminada) sem incomodar o servidor do docente.
- `scripts/gerar_sons.py` calcula os sons da aplicação e grava-os em `app/src/main/res/raw/` (só é preciso para os mudar: os ficheiros estão no repositório).

O projeto Android (Gradle) está na raiz do repositório, para abrir diretamente no Android Studio.

## Registo de utilização de IA

Este trabalho é feito com assistência de IA, de forma declarada. A pasta [`historico-ia/`](historico-ia/) guarda, para cada elemento do grupo, o histórico de prompts e um diário de bordo, e ainda a transcrição integral das conversas e o registo de cada pedido feito a outras ferramentas (Codex e Antigravity). O [`historico-ia/README.md`](historico-ia/README.md) explica como cada registo é produzido.

## Direção visual e créditos

A estética da aplicação é inspirada no ambiente de astronomia e fotografia do nível «Aperture», criado por chunlv1 no jogo Geometry Dash: cartas celestes, órbitas em traço fino, cantos de visor e o diafragma de uma objetiva. É apenas inspiração: nada é copiado do jogo.

- **Dois temas, um sistema.** «Carta celeste» (papel e tinta) no modo claro do telemóvel e «céu noturno» no escuro. As formas, os espaçamentos e a letra são os mesmos; só mudam as cores, e o contraste de cada par de cores é medido por um teste.
- **Componentes próprios.** Campos de texto, botões, opções, interruptor, molduras e temporizador são da aplicação, não os do Material sem alterações, e usam as imagens do próprio jogo: o visor que enquadra o alvo do circuito é o que enquadra o campo em que se escreve; o planeta do circuito é o do interruptor de som e o do temporizador.
- **Letras incluídas, com licença livre.** Cinzel (títulos, botões e rótulos), Spectral (texto e algarismos) e JetBrains Mono (código da sala), todas com a SIL Open Font License 1.1; os textos das licenças estão em [`docs/licencas/`](docs/licencas/).
- **Imagens geradas para este projeto.** As peças do circuito (nós, visor, anel, meta, esfera), os ícones, as ilustrações, os fundos, os ornamentos dos componentes e o ícone da aplicação foram gerados por IA (Antigravity e Codex), a pedido da equipa, quase todos a uma só cor, que a aplicação pinta com a cor do tema; os sóis das escolhas e dos nós do circuito e a meta têm cores próprias (decisões n.º 60 e 63). A lista das imagens, com o pedido que deu origem a cada uma, está em [`docs/direcao-artistica.md`](docs/direcao-artistica.md).
- **Legível e utilizável por mais gente.** O contraste do texto é medido por testes, também por cima das linhas dos fundos; os alvos de toque têm pelo menos 56 dp; e, no circuito, quem usa leitor de ecrã ouve para que lado inclinar o telemóvel (por verificar com o TalkBack num telemóvel).
- **Ver os ecrãs sem telemóvel.** `app/src/debug/java/pt/ipt/aperturequiz/ui/Previsoes.kt` tem uma pré-visualização de cada ecrã nos dois temas: basta abri-lo no Android Studio.

- **Som calculado, não gravado.** Os efeitos e a música de fundo são feitos por um script do projeto (`scripts/gerar_sons.py`): somas de ondas simples, sem gravações, amostras nem modelos de IA. Quem correr o script, em qualquer máquina, obtém exatamente os mesmos ficheiros. A lista dos sons e de quando toca cada um está em [`docs/direcao-artistica.md`](docs/direcao-artistica.md).
