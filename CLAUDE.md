# CLAUDE.md — Aperture Quiz

Cliente Android (Kotlin + Jetpack Compose) do jogo Quiz Arena. Trabalho de grupo do TeSP TPSI (IPT) de Carlos Gameiro (28504) e Afonso Trindade (28292). Entrega antes do Natal de 2026; objetivo interno: partida completa a funcionar a 18 de dezembro.

**Lê primeiro, por esta ordem:** `docs/decisoes.md`, `docs/plano.md`, `docs/enunciado/enunciado_v1.1.txt` (local, fora do Git), `docs/protocolo.md` (o que o servidor real faz, medido; manda sobre o enunciado), `docs/direcao-artistica.md`, `docs/ferramentas-ia.md` e `AMBIENTE.local.md` (local: caminhos e estado desta máquina).

## 1. Regras deste projeto que substituem as preferências globais do Carlos

1. **Língua: português de Portugal em tudo** — respostas, perguntas, comentários no código, commits, documentação e textos da aplicação. O Carlos escreve em francês porque é mais rápido; responde sempre em português. (Decisão do Carlos, 2026-12-09; substitui a regra global do francês.)
2. **Git: autonomia total.** Faz commit e push de cada etapa concluída e verificada, sem pedir. Commits pequenos, com mensagem `tipo(âmbito): descrição` em português (`feat`, `fix`, `docs`, `refactor`, `test`, `chore`). (Decisão do Carlos, 2026-12-09: é um projeto privado de que ele é o responsável; substitui as regras «nunca fazer commit sem pedir» e «pedir autorização antes de escrever no GitHub».)
3. **Método: tu diriges.** Tomas as decisões técnicas e escreves o código; o Carlos e o Afonso respondem às tuas perguntas. Só perguntas o que for mesmo decisão deles (gosto, prioridades, coisas que só eles sabem). Explica sempre o porquê de cada escolha e define numa linha cada termo técnico novo: os dois estão a aprender.

## 2. Autoria dos commits

- O **autor** de um commit é quem escreveu o prompt dessa etapa; o outro entra **sempre** como coautor, mesmo que não esteja presente.
- Uma mensagem sem indicação de autor é da mesma pessoa que a anterior. Uma sessão nova começa com o Carlos, salvo indicação em contrário.
- Usa sempre `./scripts/commit_equipa.sh <carlos|afonso> "<título>" ["<corpo>"]` depois de `git add`. O script põe as linhas de coautoria, fixa a identidade de equipa no commit e recusa o que não pode entrar no repositório: chaves de assinatura, ficheiros `.env`, ficheiros locais, binários compilados (`*.apk`, `*.aab`), termos reservados e emails pessoais na documentação. Imagens, sons, tipos de letra e os ficheiros do Gradle entram normalmente.

## 3. Registo de utilização de IA (obrigatório e avaliado)

O enunciado exige o registo integral de todos os prompts e conversas com IA, por elemento do grupo. Falhar isto custa nota. Em cada pedido:

1. **Histórico de prompts** — acrescenta uma entrada em `historico-ia/<carlos|afonso>/historico_prompts.md` com: o prompt tal como foi escrito (e a tradução, se não estiver em português), o resumo da resposta, as modificações feitas e o objetivo. O resumo escreve-se a partir do que foi realmente dito, não de memória.
2. **Diário de bordo** — no fim de cada bloco de trabalho, atualiza `historico-ia/<pessoa>/diario.md`: o que foi feito, decisões, problemas e próximos passos.
3. **Transcrição integral** — antes de cada commit que fecha uma etapa, atualiza a ficha em `historico-ia/conversas/` (autores e traduções) e corre `python3 scripts/exportar_conversa.py <ficha.json>`. Uma ficha por sessão; `--listar` mostra as sessões deste projeto. Depois de exportar, lê a parte nova da transcrição antes de a incluir num commit.
4. **Outras IA** — o Codex e o Antigravity só se chamam por `scripts/codex_bridge.sh` e `scripts/agy_bridge.sh`, que registam cada chamada em `historico-ia/bridges/`. Nunca os chames por outro caminho. Enquanto uma revisão do Antigravity corre, não alteres ficheiros do repositório: o script trata qualquer mudança como feita por ele.
5. **Geração de som ou imagem por outras ferramentas** (Audio Studio, etc.) — regista o pedido exato e o ficheiro obtido em `historico-ia/geracoes.md`.

O registo contém só este projeto: nada de dados pessoais nem de notas sobre outros projetos do Carlos.

## 4. Verificação antes de cada commit

- Depois de criar ou alterar algo, lança verificadores independentes com tarefas distintas (erros no código, conformidade com o enunciado, coerência entre documentos), corrige o que encontrarem e diz ao Carlos o que apanharam. (Pedido permanente do Carlos.)
- **O revisor nunca é o produtor.** Código e scripts escritos pelo Claude são revistos pelo Codex ou pelo Antigravity, através das bridges; o que uma bridge produz é verificado pelo Claude. Os subagentes do Claude servem para verificações internas em paralelo (procurar incoerências, conferir requisitos), mas não substituem a revisão por outra ferramenta.
- A aplicação testa-se num telemóvel real ligado por USB (`adb`), não num emulador: o disco tem pouco espaço e o acelerómetro só se avalia a sério num aparelho.
- **O servidor do docente não é nosso.** Nele só se joga como um cliente normal. Pedidos deliberadamente inválidos (o cenário `sondas` de `scripts/capturar_protocolo.py`) só com autorização expressa da equipa, e nunca em série. Os casos de erro testam-se contra `scripts/servidor_de_ensaio.py`, que corre nesta máquina.
- O Carlos não vê o navegador integrado da aplicação Claude. Para lhe mostrar algo, abre-o no Mac dele (`open`) ou mostra uma captura do telemóvel (`adb exec-out screencap -p`).

## 5. Requisitos do enunciado que não podem falhar

**Base técnica**

- 100 % Kotlin + Jetpack Compose; **nenhuma WebView**. Projeto Gradle na **raiz** do repositório, a compilar num clone limpo, sem passos manuais.
- `minSdk` 26, justificado no README. Ecrã bloqueado na vertical.
- OkHttp (HTTP e WebSocket) e kotlinx.serialization com `ignoreUnknownKeys = true`. Toda a rede fora da thread principal, com corrotinas e Flows.
- Só a permissão `INTERNET`. Nenhuma permissão de câmara, microfone, contactos ou armazenamento.
- Texto vindo do servidor (`prompt`, `description`, `name`, `options[].text`) é sempre mostrado como texto simples.

**Sessão e HTTP**

- Todos os pedidos HTTP levam o cabeçalho `Content-Type: application/json`.
- Ecrã inicial: nome do jogador e, à escolha, o código de uma sala existente (5 caracteres alfanuméricos) ou a criação de uma sala de teste a partir de um nível de `GET /api/levels`. Não há escolha de modo: as salas criadas na aplicação são sempre de teste.
- `POST /api/sessions` leva `level_id` e, quando há código de criação, também `code`. A resposta 403 mostra «Código de criação inválido».
- O botão «Começar Jogo» (`POST /api/sessions/{code}/start`) só aparece a quem criou a sala na própria aplicação.
- Se a ligação cair no fim da partida, a classificação final recupera-se com `GET /api/sessions/{code}/results`. No servidor real esse endereço respondia 500 em dezembro de 2026: se falhar, usa-se `GET /api/sessions/{code}`, que traz os mesmos dados em `players`.

**WebSocket**

- Código da sala na query string (`?code=`), nunca no caminho do URL. `join` enviado logo após abrir, com um nome que não pode ser vazio nem ter só espaços.
- Fecho voluntário com o código 1000; fecho 4004 = sala inexistente.
- Tipos de mensagem desconhecidos são ignorados; eventos com `round_idx` diferente da ronda atual são descartados em silêncio.
- O campo `d` do envelope é opcional (o `pong` real vem sem ele) e `time_s` é decimal (`20.0`).
- `lobby` volta a ser difundido sempre que alguém entra, também a meio do jogo e depois de ele acabar: nunca muda de ecrã, nunca altera pontuações visíveis durante uma ronda (já traz os pontos de quem acertou, antes de `round_end`) e é ignorado depois de `game_over`, tal como `player_left`. A fase da sala lê-se em `state.status` (`lobby`, `active`, `finished`).
- **Quem perde a ligação perde os pontos**: o servidor trata quem reentra com o mesmo nome como um jogador novo. A aplicação nunca fecha o WebSocket por iniciativa própria a meio de um jogo, e sair pede confirmação.
- Mensagens `error` do servidor aparecem como aviso discreto (Snackbar), sem fechar a ligação nem bloquear a interface. A exceção são os erros que chegam antes de `state` (sala cheia, por exemplo): a entrada falhou, e a aplicação volta ao início com a mensagem certa.

**Escolha múltipla**

- Enviar `{"t":"answer","d":{"answer":"<id da opção>"}}`: o campo chama-se `answer` e leva o `id` da opção (nunca `option_id`, o índice ou o texto). Uma única vez, com os botões bloqueados de imediato.
- A correção só se mostra em `round_end`.

**Circuito de Energia**

- Controlo **só** por acelerómetro: setas, joysticks e toques de direção são proibidos. As leituras brutas do sensor nunca saem do telemóvel.
- Coordenadas e raios vêm normalizados entre 0.0 e 1.0, com a origem no canto superior esquerdo; convertem-se proporcionalmente para o tamanho real do `Canvas`.
- Nós pela ordem de `energy_points`; `hold_ms` contado no telemóvel e contínuo (sair do nó reinicia a contagem). Depois do último nó, a meta também exige permanência.
- `progress` a 10–15 Hz, com `round_idx`, `x`, `y`, `active` (lista ordenada dos `id` já ativados) e `done`.
- `circuit_result` enviado uma única vez, só ao concluir a meta (`completed = true`), com `activated` inteiro (nunca uma lista) e `elapsed_ms`. Se o tempo acabar antes, não se envia nada: o servidor fecha a ronda e pontua os nós validados.
- No `round_end` de um circuito, `correct_option` traz as listas vazias e `id` e `text` sem valor (`null` no enunciado, cadeias vazias no servidor real): os modelos de dados têm de aceitar as duas formas.
- A arena é quadrada: posição e raio em píxeis são a coordenada normalizada vezes o lado. Um nó conta quando o centro da esfera está dentro do círculo.

**Resultados e erros**

- Pontuações: mostrar apenas o que o servidor envia; nunca recalcular. As listas ordenam-se por pontos antes de serem mostradas (o `game_over` real não vem ordenado).
- Tipo de ronda desconhecido: mostrar «Tipo não suportado nesta versão». O nível «Fundamentos» tem uma ronda `true_false`, que o enunciado não prevê; enquanto a equipa não decidir o contrário, é tratada como tipo desconhecido.
- Mensagens em português de Portugal para sala inexistente, sala cheia (`room full`), sessão terminada, sessão expirada e código de criação inválido; sem retentativas infinitas e sempre com um caminho de volta ao início.
- No fim (`game_over`), o pódio tem um botão para sair de forma limpa: fecha o WebSocket com o código 1000 e volta ao início.

**Entrega**

- README final com equipa (nome e número de estudante), funcionalidades, arquitetura, requisitos por concluir, `minSdk` justificado e permissões comentadas.
- Pasta `historico-ia/` com o registo integral (secção 3).
- Nenhum segredo, token ou palavra-passe no repositório.

**Quando o enunciado e o servidor real não coincidem, manda o servidor.** As diferenças medidas estão em `docs/protocolo.md` (secção 2) e as mensagens reais em `docs/capturas/`. Exemplos: `GET /api/levels` devolve `title` e `rounds` onde o enunciado diz `name` e `rounds_count`; criar uma sala devolve 200 e não 201; a ronda dura sempre `time_s`, mesmo com todos a responder. Os modelos de dados aceitam as duas formas e são testados contra as mensagens reais.

## 6. Segredos

- O código de criação de salas dado pelo docente está só no anexo do enunciado (ficheiro local). **Nunca** o escrevas em código, documentação, commits, pedidos às bridges ou registos: na aplicação é um campo que o jogador preenche; em scripts de teste passa-o pela variável de ambiente `QUIZ_ARENA_CODIGO`.
- `historico-ia/redigir.local.txt` (local) lista os termos reservados, um por linha. É **obrigatório**: sem ele, as bridges, o script de commit e a exportação das conversas recusam-se a trabalhar. Num computador novo cria-se à mão (ver `scripts/_redigir.py`).
- Ficam fora do Git: `local.properties`, chaves de assinatura, `.env`, `*.apk`, `*.aab`, `.mcp.json`, tudo o que tem `.local.` no nome (`AMBIENTE.local.md`, `historico-ia/redigir.local.txt`), ficheiros `*.jsonl` (registos de sessão em bruto), `execucao.log` e `.em-curso/` das bridges, o enunciado, `referencias/` e `rascunhos/`.

## 7. Direção artística

- Estrutura funcional, estética inspirada no nível «Aperture»: carta celeste em papel no tema claro, céu noturno no tema escuro. Um só sistema (formas, espaçamentos, letra) com duas paletas.
- **Os gráficos são imagens geradas** pelas bridges (fundos, esfera, nós, meta, molduras, ícones, ilustrações), não desenhos feitos em código. O código só posiciona e anima essas imagens. A arena do circuito é um `Canvas` do Compose que desenha as imagens nas posições que o servidor envia.
- Som e música entram, gerados de raiz; a aplicação respeita o modo silencioso e tem um botão de som no ecrã inicial.
- Tudo original: nada copiado do Geometry Dash nem de qualquer outro jogo. As imagens em `referencias/` servem para ver o ambiente, não para reproduzir.
- Sem cara de «feito por IA»: nada de gradientes roxos e néon, brilhos, emojis ou cartões todos com o mesmo peso. Usa as skills de design (`design:design-critique`, `design:accessibility-review`, `design:ux-copy`) e a `chaos-qa-engineer` para testar a interface.

## 8. Continuidade entre sessões

O estado durável vive nos ficheiros: no fim de cada etapa atualiza `docs/plano.md`, os diários e o README, para que uma sessão nova consiga continuar sem esta conversa.

Termina cada resposta com as duas linhas da skill `auto-power` do Carlos, em português: `🎯 Próxima etapa: …` e `⚡ Potência recomendada para a próxima etapa: [nível] - …`. O nível é um destes seis, escritos tal como aparecem no menu da aplicação do Carlos (que está em francês; é a única exceção à regra da língua): Faible, Moyen, Élevé, Extra, Max, Hypercode.
