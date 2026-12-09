# Decisões do projeto

Registo das decisões tomadas pela equipa, com a data e a razão. Foram quase todas tomadas na sessão de preparação de 9 de dezembro de 2026, em que o Claude fez perguntas uma a uma e o Carlos respondeu (transcrição em `historico-ia/conversas/`). Uma decisão só muda se a equipa o disser; quando mudar, acrescenta-se uma linha nova em vez de apagar a antiga.

## Objetivo

Entregar antes do Natal de 2026 o **Aperture Quiz**: uma aplicação Android nativa (Kotlin + Jetpack Compose) que funciona como cliente de jogador do Quiz Arena, num repositório GitHub partilhado pelo Carlos e pelo Afonso, com aspeto de produto acabado.

## Decisões

| N.º | Tema | Decisão | Porquê |
|---|---|---|---|
| 1 | Prazo | Entrega antes do Natal de 2026. Objetivo interno: partida completa a funcionar a 18 de dezembro. | Sobra tempo para testes nos dois telemóveis e para o acabamento. |
| 2 | Telemóveis de teste | Honor Magic8 Lite (Carlos, Android 16) e Pocophone F1 (Afonso). | São os aparelhos da equipa; um recente e um de 2018 mostram se o jogo se comporta da mesma forma nos dois. |
| 3 | `minSdk` | 26 (Android 8.0). | O Pocophone F1 saiu com Android 8.1; o nível 26 cobre-o com margem. |
| 4 | Defesa | Não há defesa oral; a entrega é o link do repositório. | O trabalho avança depressa e os diários servem de registo, não de material de estudo. |
| 5 | Método | O Claude dirige o projeto e escreve o código; a equipa responde às perguntas dele. Cada elemento tem o seu histórico de prompts e o seu diário. | Pedido do Carlos; é o método que a equipa já usa noutros trabalhos. |
| 6 | Autoria dos commits | O autor é quem escreveu o prompt da etapa; o outro entra sempre como coautor. Há ainda uma linha de coautoria da IA. | O histórico mostra os dois a contribuir e bate certo com os diários e com o registo de IA. |
| 7 | Língua | Português de Portugal em tudo (conversa, código, commits, documentos, aplicação). O Carlos escreve os prompts em francês por rapidez. | O trabalho é avaliado em português. |
| 8 | Repositório | `aperture-quiz`, privado, na conta `Loogatoxx`, com `Afonso4538` como colaborador. Se passa a público ou se o docente entra como colaborador decide-se no dia da entrega. | Enquanto se trabalha, nenhum outro grupo vê a solução. |
| 9 | Autonomia no Git | Total: commit e push de cada etapa concluída e verificada, sem pedir. | Projeto privado de que o Carlos é o responsável; o prazo é curto. |
| 10 | Nome | A aplicação chama-se «Aperture Quiz». | Escolha do Carlos, ligada à referência visual. |
| 11 | Direção visual | Estrutura funcional com estética inspirada no nível «Aperture» (Geometry Dash, de chunlv1). Dois temas: carta celeste em papel (claro) e céu noturno (escuro). | Referência escolhida pelo Carlos; a metáfora do céu explica o circuito sem texto. |
| 12 | Gráficos | São imagens geradas pelas bridges (Codex e Antigravity), não desenhos feitos em código. O código só as posiciona e anima. | O Carlos quer um acabamento visual que o desenho por código não dá; é para isso que as bridges existem. |
| 13 | Originalidade | Todos os assets são originais e apenas inspirados na referência. Nada é copiado do Geometry Dash. | Trabalho avaliado e repositório entregue ao docente. |
| 14 | Som e música | Entram, com efeitos e faixas gerados de raiz. A aplicação respeita o modo silencioso e tem um botão de som no ecrã inicial. | Pedido do Carlos; numa sala com trinta telemóveis o som tem de se poder desligar. |
| 15 | Outras IA | O Codex e o Antigravity são usados para assets, propostas de design e revisão de código, através de scripts que registam cada chamada. Podem juntar-se outras ferramentas se for preciso. | Cada modelo faz o que sabe fazer melhor, e o revisor nunca é quem produziu. |
| 16 | Registo de IA | Prompts guardados tal como foram escritos, com tradução para português quando necessário. O registo só contém este projeto e omite dados pessoais e o código de criação de salas. | O enunciado pede o registo integral; o docente tem de o conseguir ler. |
| 17 | Bibliotecas de rede | OkHttp e kotlinx.serialization. | São as que o enunciado sugere. |
| 18 | Enunciado contra servidor | Quando não coincidem, manda o servidor real. | Já se encontraram dois campos com nomes diferentes dos do enunciado (ver abaixo). |
| 19 | Arena do circuito | Quadrada. Posição e raio em píxeis são a coordenada normalizada vezes o lado; um nó conta quando o centro da esfera está dentro do círculo. (Decisão técnica do Claude, 2026-12-09.) | É a leitura direta do enunciado e não deixa dúvida sobre a que dimensão o raio se refere. Confirmado no servidor real: paragens a 80 % do raio, na horizontal e na vertical, foram aceites com a pontuação completa. |
| 20 | Tempo de permanência | `hold_ms` tal como vem do servidor, sem acréscimos. (Decisão técnica do Claude, 2026-12-09.) | O cliente web do docente soma 2 segundos, mas o enunciado não, e o servidor aceitou e pontuou nós declarados cerca de 1,2 s depois de a esfera lá chegar, com `hold_ms` de 1 s. |
| 21 | Classificação final por HTTP | Pede-se a `.../results`, como manda o enunciado; se falhar, a `GET /api/sessions/{code}`. O pódio recebido em `game_over` nunca é trocado por esta lista. (Decisão técnica do Claude, 2026-12-09.) | No servidor real, `.../results` respondeu 500 em todas as partidas de teste (cinco, no fim do dia). O outro endereço funciona, mas só traz quem está na sala nesse instante: quem já saiu não aparece. |
| 22 | Uso do servidor do docente | Só como um cliente normal. Pedidos deliberadamente inválidos só com autorização expressa da equipa; os casos de erro testam-se num servidor de ensaio local. (2026-12-09.) | O servidor não é da equipa e é partilhado pela turma. |
| 23 | Rondas `true_false` | **Por decidir pela equipa.** Por omissão, a aplicação trata-as como tipo desconhecido. | O enunciado só pede dois tipos e manda mostrar «Tipo não suportado nesta versão» nos restantes; o servidor tem uma ronda destas no nível «Fundamentos» e aceita respostas como numa escolha múltipla. |
| 24 | Ligação durante o jogo | A aplicação nunca fecha a ligação por iniciativa própria a meio de um jogo; sair pede confirmação; se a rede cair, religa um número limitado de vezes e mostra a pontuação que o servidor indicar. (Decisão técnica do Claude, 2026-12-09.) | Medido no servidor real: quem perde a ligação e reentra com o mesmo nome volta com 0 pontos. |
| 25 | Pontuações a meio da ronda | Durante uma ronda, a aplicação não mostra pontuações; depois do fim do jogo, ignora entradas e saídas de jogadores. (Decisão técnica do Claude, 2026-12-09.) | O servidor atribui os pontos logo que aceita a resposta e já os envia nas listas de jogadores antes de `round_end`; mostrá-los revelaria quem acertou. Uma sala terminada continua a receber entradas, que não podem mexer no pódio. |
| 26 | Lista de níveis | Mostra todos os níveis recebidos, exceto os que tragam um estado diferente de `published`. (Decisão técnica do Claude, 2026-12-09.) | É o que o enunciado pede. O cliente web do docente esconde ainda os níveis de um certo género (`boss`), mas nada no enunciado nem nas capturas o justifica. |
| 27 | Posição inicial da esfera | No centro da arena (`0.5, 0.5`). (Decisão técnica do Claude, 2026-12-09.) | É onde o servidor coloca cada jogador no início de um circuito. |
| 28 | Pedidos inválidos ao servidor do docente (fecha a n.º 22) | Não se fazem, por agora. Os casos de erro seguem o enunciado e testam-se no servidor de ensaio. (Carlos, 2026-12-09: «faz o que recomendas por enquanto».) | Era a recomendação do Claude: o que se ganhava era pouco (exemplos reais das mensagens de erro) e o servidor não é da equipa. |
| 29 | Rondas `true_false` (fecha a n.º 23) | Tratadas como tipo desconhecido, com a mensagem «Tipo não suportado nesta versão», por agora. (Carlos, 2026-12-09, na mesma resposta.) | É a letra do enunciado. Mudar de ideias custa uma linha de código: o conjunto `TIPOS_DE_ESCOLHA`, em `rede/Dto.kt`. |
| 30 | Sinal de vida do WebSocket | A aplicação envia um ping do protocolo de 15 em 15 segundos e só dá a ligação por morta se a resposta demorar mais do que isso. (Decisão técnica do Claude, 2026-12-09, depois da revisão do Antigravity; a primeira versão usava 5 segundos.) | Quem perde a ligação perde os pontos (n.º 24). Com 5 segundos, uma rede sem fios cheia que parasse uns instantes levava a própria aplicação a cortar a ligação, deitando fora uma partida que ia recuperar sozinha. Com 15, uma rede que caia mesmo é detetada em 15 a 30 segundos, o que ainda dá para voltar a entrar nas rondas seguintes. |
| 31 | Circuitos com valores fora do normal | Um raio maior do que a arena (`radius` acima de 1.0) deixa a ronda como «Tipo não suportado»; um `hold_ms` que dê menos de 1 ms ou mais de dez minutos é trocado pelo valor por omissão (1000 ms); coordenadas fora de 0–1 são encostadas à borda. (Decisão técnica do Claude, 2026-12-09, depois da revisão do Antigravity.) | Nenhum destes valores apareceu no servidor real. A regra é não jogar um circuito diferente do que o servidor quis descrever, e nunca fazer contas com zero ou com números absurdos. |
| 32 | Opções e níveis sem identificador | Uma opção de resposta ou um nível cujo `id` venha vazio é posto de parte. (Decisão técnica do Claude, 2026-12-09, depois da revisão do Antigravity.) | Sem `id` não se consegue responder nem criar a sala, e uma resposta com o `id` vazio gastaria a única resposta do jogador nessa ronda. |
| 33 | Arquitetura do jogo | O jogo é uma máquina de estados: uma função sem efeitos (`reduzir`, em `jogo/Redutor.kt`) recebe o estado e um evento e devolve o estado seguinte e o que há a fazer; o `MotorJogo` executa-o (rede, temporizadores), e os ecrãs limitam-se a desenhar o estado. (Decisão técnica do Claude, 2026-12-09.) | As regras ficam todas num sítio e testam-se sem telemóvel, com as partidas reais gravadas. Um problema de protocolo nunca fica escondido atrás de um ecrã. |
| 34 | Quebras de ligação (concretiza a n.º 24) | Até cinco tentativas de religar, com esperas de 1, 2, 4, 8 e 8 segundos; cada tentativa tem 15 segundos para o servidor responder. Esgotadas: no lobby volta-se ao início; a meio do jogo pede-se a classificação por HTTP e só se mostra se o jogo tiver acabado. (Decisão técnica do Claude, 2026-12-09.) | O enunciado proíbe tentar sem fim. Cerca de meio minuto chega para uma rede que volta e ainda permite jogar as rondas seguintes. |
| 35 | Resposta depois de uma quebra | A resposta de uma ronda envia-se uma única vez. A exceção: se a ligação cair antes de o servidor confirmar a receção (`answer_ack`), a mesma resposta volta a seguir, uma só vez, logo que a aplicação reentra na mesma ronda e ainda dentro do tempo. Uma resposta já confirmada, ou recusada pelo servidor, nunca se repete. Vale o mesmo para o resultado do circuito (a confirmação é `circuit_score`). (Decisão técnica do Claude, 2026-12-09.) | Sem confirmação não se sabe se a resposta chegou; não a repetir seria deitar fora a resposta de quem respondeu a tempo. Se afinal tinha chegado, o servidor responde `already answered` e a aplicação dá-a como entregue. |
| 36 | Sessão terminada | Antes de abrir o WebSocket, a aplicação pergunta por HTTP se a sala existe. Se o jogo já acabou, mostra «Esta sessão já terminou» e a classificação, sem entrar. (Decisão técnica do Claude, 2026-12-09.) | O servidor deixa entrar numa sala terminada e acrescenta o nome à lista dela: entrar só para descobrir que acabou sujava a classificação dos outros. |
| 37 | Campos de texto | O código da sala filtra-se com uma transformação de entrada do próprio campo (`InputTransformation`), não corrigindo o texto depois de escrito. O código de criação usa o campo de palavra-passe do Compose (pontos, sem copiar, sem leitura pelo leitor de ecrã), sai do campo logo que a sala criada fica pronta e nunca é guardado; o preenchimento automático está desligado em toda a aplicação. (Decisão técnica do Claude, 2026-12-09, depois de testar no Honor e da revisão do Antigravity.) | Corrigir o texto depois baralhava o teclado: ao escrever um espaço ou um hífen perdia-se uma letra. Com o preenchimento automático ligado, o gestor de palavras-passe do telemóvel oferecia-se para guardar o código do docente. |
| 38 | Servidor de ensaio no telemóvel | Só nas versões de desenvolvimento, a aplicação aceita ser lançada apontada para o servidor de ensaio do computador (`--es servidor http://127.0.0.1:8080`, com `adb reverse`). A versão final só conhece o endereço do enunciado. (Decisão técnica do Claude, 2026-12-09.) | Os casos de erro e as quebras de rede testam-se no telemóvel verdadeiro sem tocar no servidor do docente. |
| 39 | Textos com quantidades | Singular e plural escritos à mão («1 jogador», «%d jogadores»), sem `<plurals>`. (Decisão técnica do Claude, 2026-12-09.) | Com `<plurals>` quem escolhe é a língua do telemóvel: num aparelho em português do Brasil, zero conta como singular. Assim a frase sai igual em todos. |

## Fora do âmbito

- Servidor e ecrã central (são do docente).
- WebView, setas ou joysticks no ecrã, cálculo local de pontuações.
- Permissões de câmara, microfone, contactos ou armazenamento.
- Qualquer asset copiado de um jogo existente.

## Factos verificados no servidor real

Verificado a 9 de dezembro de 2026, só com pedidos de leitura:

- `GET /api/levels` devolve, para cada nível, os campos `id`, `title`, `kind`, `status`, `rounds` e `tags`. O enunciado descreve `name`, `description` e `rounds_count`. Seguir o enunciado à letra deixaria a lista de níveis sem nomes.
- Nesse dia havia dois níveis publicados, «Fundamentos» e «Sensores», com 3 rondas cada.
- O docente tem um cliente web de referência no endereço do servidor, em que a inclinação é emulada com setas. Serve para comparar comportamentos, não como modelo visual.

Nesse mesmo dia, mais tarde, cinco partidas de teste com jogadores simulados deram a medição completa, que está em [`protocolo.md`](protocolo.md): cada mensagem com um exemplo real, os tempos entre rondas, as diferenças face ao enunciado e os comportamentos que o enunciado não descreve. As mensagens gravadas estão em [`capturas/`](capturas/).

## Critério de sucesso

- Um clone limpo do repositório abre e compila no Android Studio sem passos manuais.
- Uma partida completa, com os dois tipos de ronda, joga-se do início ao pódio nos dois telemóveis, contra o servidor real, sem erros nem diferenças de pontuação.
- Os cinco critérios de avaliação do enunciado estão cumpridos e verificados um a um.
- O README e a pasta `historico-ia/` estão completos e o histórico do Git mostra os dois elementos a contribuir.
