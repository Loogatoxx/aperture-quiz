# Protocolo real do Quiz Arena

O que o servidor do docente faz de facto, mensagem a mensagem, medido a 9 de dezembro de 2026. Serve de referência única para a rede, os modelos de dados e a máquina de estados da aplicação. Quando este documento e o enunciado não coincidem, **vale este documento**, porque descreve o servidor contra o qual a aplicação vai ser avaliada.

## 1. Como foi obtido

O script [`scripts/capturar_protocolo.py`](../scripts/capturar_protocolo.py) joga sessões de teste com jogadores simulados e grava cada pedido HTTP e cada mensagem WebSocket, nos dois sentidos, com o instante em que aconteceu. Foram criadas cinco salas de teste (quinze rondas no total):

| Captura | Nível | O que mostra |
|---|---|---|
| [`niveis.json`](capturas/niveis.json) | — | Lista de níveis publicados (não cria sala). |
| [`partida_basics.json`](capturas/partida_basics.json) | Fundamentos | Partida completa só com perguntas: duas de escolha múltipla respondidas pelos dois jogadores e uma `true_false` a que ninguém responde. |
| [`partida_sensors.json`](capturas/partida_sensors.json) | Sensores | Partida completa com dois circuitos concluídos pelos dois jogadores e uma pergunta. |
| [`reentradas_basics.json`](capturas/reentradas_basics.json) | Fundamentos | Sair no lobby e voltar, ficar sem rede a meio de uma pergunta e reentrar, entrar com o jogo a decorrer, entrar numa sala já terminada. |
| [`circuito_sensors.json`](capturas/circuito_sensors.json) | Sensores | Circuito com paragens na borda dos nós, circuito incompleto e jogador parado. |
| [`circuito_sensors_queda.json`](capturas/circuito_sensors_queda.json) | Sensores | Um jogador com pontos fica sem rede a meio de um circuito, reentra e acaba-o. |

Nas capturas, as sequências longas de `progress` e `circuit_state` em que só mudam as coordenadas estão resumidas: uma linha com `"tipo": "omitidas"` diz quantas mensagens saíram e a que ritmo chegou a sequência inteira. O código de criação de salas aparece como `[omitido]`.

**O que não foi testado.** Não foram enviados ao servidor do docente pedidos deliberadamente inválidos (código de criação errado, sala inexistente, nome vazio ou repetido, resposta inválida ou repetida). O script tem um cenário para isso (`sondas`), que só se corre com autorização expressa da equipa; a 9 de dezembro de 2026 a equipa decidiu não o correr, por agora. O que se sabe sobre esses casos vem do enunciado e está na secção 10, com o que a aplicação assume entretanto.

Fora das capturas, antes de o script existir, foram feitos à mão alguns pedidos de leitura ao servidor (a página inicial e três caminhos à procura de documentação da API). O que se diz na secção 3 sobre caminhos desconhecidos vem daí, e não está nas capturas.

O cliente web de referência do docente (na raiz do servidor) foi lido para comparar comportamentos; ver a secção 9. Nenhum código dele foi copiado.

## 2. O que muda face ao enunciado

### 2.1 Diferenças

Pontos em que o enunciado diz uma coisa e o servidor faz outra.

| N.º | Tema | Enunciado | Servidor real | Na aplicação |
|---|---|---|---|---|
| 1 | Campos de `GET /api/levels` | `id`, `name`, `description`, `rounds_count` | `id`, `title`, `kind`, `status`, `rounds`, `tags` | O modelo aceita as duas formas; o nome mostrado é `title`, senão `name`, senão o `id`. |
| 2 | Estado de `POST /api/sessions` | 201 | **200** | Qualquer 2xx com `code` no corpo é sucesso. |
| 3 | Corpo de `POST /api/sessions` | Tem `player_count` e `current_round` | Não os tem; tem `owner_id`, `created_at`, `started_at`, `ended_at`, `expires_at` | Só o campo `code` é obrigatório. |
| 4 | Lotação | `max_players` 30 | `max_players` **40**, em `POST /api/sessions`, `GET /api/sessions/{code}` e `state` | O valor não é usado em nenhuma regra. |
| 5 | Corpo de `GET /api/sessions/{code}` | Tem `player_count`, `current_round`, `host`; jogadores com `name` e `score` | Sem esses três campos; cada jogador tem `name`, `connected` e `score`; a lista **não vem ordenada por pontos** | Todos os campos menos `code` são opcionais; a lista é ordenada na aplicação. |
| 6 | Resposta de `POST .../start` | `{"ok": true, "status": "active"}` | O objeto da sessão, com `"status": "running"` | Qualquer 2xx é sucesso; o corpo não é usado. |
| 7 | `GET .../results` | Classificação final | **500 Internal Server Error**, nas cinco partidas | Se falhar, a classificação é pedida a `GET /api/sessions/{code}` (ver 4.5). |
| 8 | Ordem depois de `join` | `state`, depois `lobby` | `lobby`, depois `state` | A aplicação não depende da ordem. |
| 9 | `host` | Nome do anfitrião | Sempre `""` nas nossas salas | Não é usado. O botão «Começar Jogo» depende só de a sala ter sido criada na aplicação. |
| 10 | Jogadores nas listas do WebSocket | `name`, `score` | `name`, `score`, `correct` | `correct` é ignorado. |
| 11 | `pong` | `{"t": "pong", "d": {}}` | `{"t": "pong"}`, **sem `d`** | O campo `d` do envelope é opcional. |
| 12 | `time_s` em `round_start` | Inteiro | Decimal (`20.0`); dentro de `challenge` é inteiro (`20`) | Lido como número decimal. |
| 13 | Tipos de ronda | `multiple_choice` e `energy_circuit` | O nível «Fundamentos» tem também uma ronda **`true_false`** | Tratada como tipo não suportado (decisão da equipa: ver 5.3.3). |
| 14 | `correct_option` num circuito | `id` e `text` a `null` | `id` e `text` são **cadeias vazias** | O modelo aceita `null`, ausente e `""`. |
| 15 | Ordem de `game_over.scores` | Pódio | **Não vem ordenada por pontos** | A aplicação ordena por pontos antes de mostrar. |
| 16 | Fim da ronda | «Ao esgotar o tempo ou concluídas as respostas» | Dura **sempre** `time_s`, mesmo com todos a responder | O ecrã de espera pode durar a ronda inteira. |
| 17 | Pontuação do circuito | 10 por nó, 100 de conclusão, até 20 de rapidez (150 no máximo com três nós) | Com três nós: **200** para o primeiro a concluir, **180** para o segundo; 10 por nó para quem não conclui | Nada muda: a aplicação só mostra o que recebe. |
| 18 | Segredo da resposta | A correção fica em segredo até `round_end` | Os pontos de quem acertou são atribuídos logo que a resposta é aceite, e um `lobby` ou um `state` enviados a meio da ronda **já os mostram** | Durante uma ronda, a aplicação nunca mostra pontuações vindas de `lobby` ou de `state`. |

O que coincide com o enunciado: o envelope `{"t", "d"}` (com a exceção do `pong`, que vem sem `d`), o código da sala na query string (aceite também em minúsculas), `join`, os campos de `state`, a estrutura de `round_start` e de `round_end`, `answer` e `answer_ack`, `progress`, `circuit_result` e `circuit_score`, `player_left`, `error` com o campo `msg`, a difusão de `circuit_state` também aos jogadores, e o fecho com o código 1000, que o servidor confirma.

### 2.2 O que o enunciado não diz e convém saber

Comportamentos observados sobre os quais o enunciado é omisso. Não o contradizem, mas pesam no desenho da aplicação.

| Letra | Tema | O que o servidor faz | Na aplicação |
|---|---|---|---|
| a | **Perder a ligação** | Quem sai (de propósito ou por quebra de rede) deixa de existir na sala. Se reentrar com o mesmo nome, é um jogador novo, com **0 pontos** | A ligação nunca é fechada por iniciativa da aplicação a meio de um jogo; sair pede confirmação; depois de reentrar, a aplicação avisa que os pontos anteriores se perderam. |
| b | Reentrar a meio de uma ronda | `state` traz `status` `active` e `current_round`, mas o desafio em curso **não** é reenviado. Uma resposta e um `progress` enviados depois de reentrar são aceites | Se ainda tiver o desafio em memória e o prazo local não tiver passado, a aplicação retoma a ronda; senão, espera pela seguinte. |
| c | Entrar com o jogo a decorrer | É permitido; o novo jogador conta no `total` de `answer_count` e recebe o `round_end` dessa ronda | Mostra «Jogo a decorrer: entras na próxima ronda». |
| d | Entrar numa sala terminada | O `join` é aceite: `state` vem com `"status": "finished"` e a classificação, e o nome de quem entra fica na lista da sala, com 0 pontos | Mostra «Esta sessão já terminou» e sai logo, com o fecho 1000. |
| e | `lobby` fora do lobby | É difundido sempre que alguém entra, também com o jogo a decorrer ou já terminado | Nunca muda de ecrã; durante uma ronda não altera pontuações visíveis; depois de `game_over` é ignorado (tal como `player_left`). |
| f | Ordem das listas | `round_end.scores` vem por pontos. `game_over` e o `GET` não vêm (há exemplos com 0 pontos antes de 20). Em `lobby` e `state`, os exemplos gravados não permitem distinguir | Qualquer lista de pontuações é ordenada na aplicação antes de ser mostrada. |
| g | Arranque | Não é preciso anfitrião: basta o `POST .../start`. `round_start` chega ao mesmo tempo que a resposta HTTP, ou 1 ms **antes** | `round_start` é aceite em qualquer momento depois do `join`. |
| h | `answer_count` | Só nas rondas com opções; nos circuitos não é enviado | No circuito, o ecrã de espera não mostra contador de respostas. |
| i | `circuit_state` | Além de responder aos `progress`, é enviado no início de um circuito que se segue a outro (todos os jogadores em `0.5, 0.5`) e quando alguém conclui (por vezes duas vezes seguidas) | É descartado sem ser interpretado. A esfera começa no centro, como no servidor. |
| j | Pings | O servidor envia um ping de protocolo WebSocket a cada 20 s | O OkHttp responde sozinho. |
| k | `progress` tardio | Um `progress` que chegue depois de a ronda fechar recebe `error` com `round expired` | Os envios param um pouco antes do fim e logo que chega `round_end`. |

## 3. Endereços e regras gerais

- API HTTP: `http://quiz-arena.pmonteiro.ovh/api/`
- WebSocket: `ws://quiz-arena.pmonteiro.ovh/ws/player?code={CODE}`
- Sem cifra (HTTP e WS simples) e sem autenticação.
- Todos os pedidos HTTP da aplicação levam `Content-Type: application/json`, incluindo os `GET` e o `POST` sem corpo.
- As respostas JSON vêm com `Content-Type: application/json`. O erro 500 vem em texto simples (`text/plain`).
- Os códigos de sala têm 5 caracteres de `A–Z` e `0–9` (vistos: `KB7R7`, `896A2`, `EVWLH`, `MQP8B`, `SAW2K`).
- Verificado à mão, fora das capturas: um caminho desconhecido dentro de `/api/` devolve 404 com um corpo JSON pequeno; fora de `/api/`, o servidor devolve a página do cliente web, seja qual for o caminho.

## 4. HTTP

### 4.1 `GET /api/levels`

```json
[
  {"id": "basics", "title": "Fundamentos", "kind": "normal", "status": "published", "rounds": 3, "tags": []},
  {"id": "sensors", "title": "Sensores", "kind": "normal", "status": "published", "rounds": 3, "tags": []}
]
```

Não há descrição. A aplicação mostra todos os níveis recebidos, exceto os que tragam um `status` diferente de `published`: o enunciado diz que só os níveis publicados servem para criar salas.

### 4.2 `POST /api/sessions`

Pedido (o código de criação é escrito pelo jogador; nunca fica no repositório):

```json
{"level_id": "basics", "code": "[omitido]"}
```

Resposta, com o estado **200**:

```json
{"code": "KB7R7", "level_id": "basics", "mode": "test", "status": "lobby", "owner_id": null, "max_players": 40, "created_at": 1796824895, "started_at": null, "ended_at": null, "expires_at": 1796832095}
```

`created_at` e `expires_at` são segundos desde 1970; a diferença é 7200 (duas horas de validade). Código de criação errado: 403, segundo o enunciado (não observado).

### 4.3 `GET /api/sessions/{code}`

No lobby, com dois jogadores:

```json
{"code": "KB7R7", "level_id": "basics", "mode": "test", "status": "lobby", "players": [{"name": "Ana Teste", "connected": true, "score": 0}, {"name": "Zé Teste", "connected": true, "score": 0}], "max_players": 40}
```

`status` passa por `lobby`, `active` e `finished`. Depois de terminada, a resposta traz a pontuação final de cada jogador:

```json
{"code": "KB7R7", "level_id": "basics", "mode": "test", "status": "finished", "players": [{"name": "Ana Teste", "connected": true, "score": 0}, {"name": "Zé Teste", "connected": true, "score": 20}], "max_players": 40}
```

Neste exemplo real, o jogador com 0 pontos vem antes do que tem 20: a lista **não** vem ordenada.

### 4.4 `POST /api/sessions/{code}/start`

Sem corpo. Resposta com o estado 200:

```json
{"code": "KB7R7", "level_id": "basics", "mode": "test", "status": "running", "owner_id": null, "max_players": 40, "created_at": 1796824895, "started_at": 1796824896, "ended_at": null, "expires_at": 1796832095}
```

Repare-se em `"status": "running"`: logo a seguir, `GET /api/sessions/{code}` e a mensagem `state` dizem `"active"`. A primeira ronda começa de imediato, sem contagem decrescente: nas cinco partidas, `round_start` chegou a quem arrancou o jogo 1 ms **antes** da resposta HTTP, e ao outro jogador nesse mesmo milissegundo ou 1 ms antes.

O servidor aceitou o arranque sem que ninguém se tivesse apresentado como anfitrião: basta o pedido HTTP.

### 4.5 `GET /api/sessions/{code}/results`

Nas cinco partidas, pedido logo a seguir a `game_over`, respondeu:

```
HTTP 500 Internal Server Error
Content-Type: text/plain; charset=utf-8

Internal Server Error
```

O enunciado manda usar este endereço para recuperar a classificação final se a ligação cair no fim da partida, e descreve a resposta como `{"code", "status", "scores": [{"name", "score"}]}`. A aplicação pede-o primeiro, como manda o enunciado; se a resposta não for 2xx ou não se conseguir ler, pede `GET /api/sessions/{code}`, que funciona. Faz uma tentativa a cada endereço, sem repetições automáticas.

O que esse segundo endereço devolve não é o pódio: é a lista de quem está na sala nesse instante, sem ordem. Quem já saiu não aparece (incluindo o próprio jogador, se foi a ligação dele que caiu), e quem entrou depois de o jogo acabar aparece com 0 pontos. Por isso a aplicação guarda o pódio que recebeu em `game_over` e nunca o troca por esta lista; só recorre a ela quando não chegou a receber `game_over`, e nesse caso diz que a classificação foi recuperada do servidor e pode estar incompleta.

## 5. WebSocket

### 5.1 Ligação e fecho

- A ligação é aceite com o código da sala em maiúsculas ou em minúsculas (`?code=evwlh` funcionou; `state.code` veio `EVWLH`).
- O servidor não envia nada ao abrir. Só responde depois do `join`.
- O servidor envia um **ping de protocolo** (trama de controlo, não é a mensagem `ping` da aplicação) a cada 20 s, a contar da abertura (intervalos medidos entre 19,9 e 20,1 s). É o mecanismo normal do WebSocket para detetar ligações mortas; o OkHttp responde-lhe sozinho.
- Fecho voluntário: a aplicação envia a trama de fecho com o código 1000 e o servidor devolve outra com 1000 e motivo vazio.
- O servidor não fecha as ligações no fim do jogo: ficam abertas depois de `game_over`.
- Sala inexistente: o enunciado diz que a ligação é fechada com o código 4004 (não observado; ver a secção 10).

### 5.2 Mensagens do cliente para o servidor

**`join`**, logo depois de abrir:

```json
{"t": "join", "d": {"name": "Ana Teste"}}
```

Nomes com espaços e acentos são devolvidos tal como foram enviados (`"Zé Teste"`).

**`answer`**, nas rondas com opções:

```json
{"t": "answer", "d": {"answer": "b"}}
```

O valor é o `id` da opção, tal como veio em `options`. Os `id` são texto livre: vimos `"a"`, `"b"`, `"c"`; `"A"` a `"D"`; `"true"` e `"false"`.

**`progress`**, durante um circuito:

```json
{"t": "progress", "d": {"round_idx": 0, "x": 0.2066, "y": 0.2566, "active": ["e1"], "done": false}}
```

Os jogadores simulados enviaram-no a 12,5 Hz (uma mensagem a cada 80 ms) durante rondas inteiras de 60 s sem qualquer recusa. Um `progress` que chegue depois de a ronda fechar recebe `error` com `round expired`.

**`circuit_result`**, uma vez, ao concluir a meta, logo a seguir a um último `progress` com `"done": true`:

```json
{"t": "circuit_result", "d": {"round_idx": 0, "activated": 3, "completed": true, "elapsed_ms": 8723, "x": 0.85, "y": 0.8, "ts": 1796825043710}}
```

**`ping`** (opcional):

```json
{"t": "ping", "d": {}}
```

### 5.3 Mensagens do servidor para o cliente

#### 5.3.1 `lobby` (para todos)

```json
{"t": "lobby", "d": {"players": [{"name": "Ana Teste", "score": 0, "correct": 0}, {"name": "Zé Teste", "score": 0, "correct": 0}], "host": ""}}
```

É enviado sempre que alguém entra ou reentra, **também com o jogo a decorrer ou já terminado**. Não se pode contar com a ordem da lista: nos exemplos com pontos acima de zero, coincidia com a ordem interna da sala (quem reentrou por último vem no fim), que não é a ordem dos pontos.

A meio de uma ronda, a lista já traz os pontos de quem acertou nessa ronda. Este `lobby` chegou 10,5 s antes do `round_end` que revelou a resposta certa:

```json
{"t": "lobby", "d": {"players": [{"name": "Zé Teste", "score": 10, "correct": 1}, {"name": "Ana Teste", "score": 0, "correct": 0}], "host": ""}}
```

#### 5.3.2 `state` (só para quem entrou)

```json
{"t": "state", "d": {"code": "KB7R7", "level_id": "basics", "mode": "test", "status": "lobby", "player_count": 2, "max_players": 40, "current_round": 0, "host": "", "players": [{"name": "Ana Teste", "score": 0, "correct": 0}, {"name": "Zé Teste", "score": 0, "correct": 0}]}}
```

Chega logo a seguir ao `lobby` provocado pelo próprio `join`. `status` diz em que fase a sala está:

| `status` | `current_round` | Significado |
|---|---|---|
| `lobby` | 0 | À espera do arranque. |
| `active` | índice da ronda em curso (base 0) | Jogo a decorrer. O desafio da ronda em curso **não** é reenviado. |
| `finished` | número total de rondas | Jogo terminado; `players` tem a classificação final. |

O `state` recebido por um jogador que tinha 180 pontos, perdeu a ligação e reentrou com o mesmo nome:

```json
{"t": "state", "d": {"code": "SAW2K", "level_id": "sensors", "mode": "test", "status": "active", "player_count": 2, "max_players": 40, "current_round": 1, "host": "", "players": [{"name": "Ana Teste", "score": 200, "correct": 1}, {"name": "Zé Teste", "score": 0, "correct": 0}]}}
```

#### 5.3.3 `round_start` (para todos)

Escolha múltipla:

```json
{"t": "round_start", "d": {"round_idx": 0, "total_rounds": 3, "time_s": 20.0, "challenge": {"id": "basics-1", "type": "multiple_choice", "prompt": "Quanto é 2 + 2?", "media": null, "time_s": 20, "options": [{"id": "a", "text": "3"}, {"id": "b", "text": "4"}, {"id": "c", "text": "5"}], "params": {}, "fallback": null, "description": null}}}
```

Circuito de Energia:

```json
{"t": "round_start", "d": {"round_idx": 1, "total_rounds": 3, "time_s": 60.0, "challenge": {"id": "q_9956c323-85a1-48", "type": "energy_circuit", "prompt": "Circuito de energia", "media": null, "time_s": 60, "options": [], "params": {"energy_points": [{"id": "e1", "x": 0.25, "y": 0.1, "radius": 0.04}, {"id": "e2", "x": 0.5, "y": 0.1, "radius": 0.06}, {"id": "e3", "x": 0.28, "y": 0.92, "radius": 0.06}], "goal": {"x": 0.75, "y": 0.8, "radius": 0.1}, "hold_ms": 1000, "scoring": {"points_per_orb": 10, "completion_bonus": 100, "arrival_bonus": 20, "max_time_s": 60}}, "fallback": null, "description": "Mundo 2"}}}
```

O objeto `scoring` só veio num dos dois circuitos do nível. Os raios dos nós variam (0,04 e 0,06) e os da meta também (0,10 e 0,12). Há nós muito perto da margem (`y` = 0,1 e 0,92).

Verdadeiro ou falso, um tipo que o enunciado não descreve e que existe no nível «Fundamentos»:

```json
{"t": "round_start", "d": {"round_idx": 2, "total_rounds": 3, "time_s": 15.0, "challenge": {"id": "basics-3", "type": "true_false", "prompt": "A água ferve a 100 °C ao nível do mar.", "media": null, "time_s": 15, "options": [{"id": "true", "text": "Verdadeiro"}, {"id": "false", "text": "Falso"}], "params": {}, "fallback": null, "description": null}}}
```

Tem a mesma forma de uma escolha múltipla e responde-se da mesma maneira: `{"t": "answer", "d": {"answer": "true"}}` foi aceite e pontuado. O enunciado manda mostrar «Tipo não suportado nesta versão» perante tipos desconhecidos e só pede os outros dois. A equipa decidiu, a 9 de dezembro de 2026 e por agora, seguir a letra do enunciado: `true_false` é tratado como tipo desconhecido. A alternativa (tratá-lo como uma escolha múltipla de duas opções) fica a uma linha de código de distância.

#### 5.3.4 `answer_ack` (só para quem respondeu)

```json
{"t": "answer_ack", "d": {"accepted": true, "round": 0}}
```

Chega depois de `answer` e também depois de `circuit_result` (a seguir a `circuit_score`). O índice da ronda vem em `round`, não em `round_idx`.

#### 5.3.5 `answer_count` (para todos)

```json
{"t": "answer_count", "d": {"answered": 1, "total": 2}}
```

Não traz índice de ronda. Só é enviado nas rondas com opções, e chega também a quem respondeu. Com dois jogadores, `total` foi sempre 2; numa ronda em que uma terceira jogadora entrou antes da primeira resposta, veio logo 3.

#### 5.3.6 `circuit_state` (para todos)

```json
{"t": "circuit_state", "d": {"round_idx": 0, "total_points": 3, "goal": {"x": 0.85, "y": 0.8, "radius": 0.12}, "players": [{"name": "Ana Teste", "x": 0.85, "y": 0.8, "active": 3, "active_ids": ["e1", "e2", "e3"], "done": true, "arrival_pos": {"order": 1, "ts": 1796825043730, "x": 0.85, "y": 0.8}}, {"name": "Zé Teste", "x": 0.3999, "y": 0.8158, "active": 3, "active_ids": ["e1", "e2", "e3"], "done": false, "arrival_pos": null}]}}
```

É difundido em resposta aos `progress` recebidos, com um intervalo médio entre 165 e 174 ms (cerca de 6 Hz) nas séries sem interrupções, e deixa de chegar quando ninguém envia `progress`. (A série de um jogador que esteve dois segundos desligado tem um buraco desse tamanho e ficou fora desta média.) Chega também em dois outros momentos: colado ao `round_start` de um circuito que se segue a outro circuito, com todos os jogadores em `(0.5, 0.5)`, e quando alguém envia `circuit_result`, umas vezes uma vez e outras duas vezes seguidas. Um jogador que perde a ligação desaparece da lista. É para o ecrã central. A aplicação descarta-o.

#### 5.3.7 `circuit_score` (só para quem concluiu)

```json
{"t": "circuit_score", "d": {"round_idx": 0, "points": 200}}
```

`points` são os pontos ganhos **nessa ronda**, não o total: o mesmo jogador recebeu `200` nas duas rondas de circuito e o total passou de 200 para 400. Só chega a quem enviou `circuit_result`.

#### 5.3.8 `round_end` (para todos)

Ronda com opções:

```json
{"t": "round_end", "d": {"round_idx": 0, "correct_option": {"ids": ["b"], "texts": ["4"], "id": "b", "text": "4"}, "scores": [{"name": "Zé Teste", "score": 10, "correct": 1}, {"name": "Ana Teste", "score": 0, "correct": 0}]}}
```

Circuito:

```json
{"t": "round_end", "d": {"round_idx": 0, "correct_option": {"ids": [], "texts": [], "id": "", "text": ""}, "scores": [{"name": "Ana Teste", "score": 200, "correct": 1}, {"name": "Zé Teste", "score": 180, "correct": 1}]}}
```

`scores` traz o total acumulado de cada jogador, por ordem decrescente de pontos. Não diz se a resposta de cada um estava certa: a aplicação compara o `id` que enviou com `correct_option.ids` (ou com `id`).

#### 5.3.9 `game_over` (para todos)

```json
{"t": "game_over", "d": {"scores": [{"name": "Ana Teste", "score": 0, "correct": 0}, {"name": "Zé Teste", "score": 20, "correct": 2}]}}
```

Neste exemplo real, o jogador com 0 pontos vem antes do que tem 20: a lista **não** vem ordenada.

#### 5.3.10 `player_left` (para os restantes)

```json
{"t": "player_left", "d": {"name": "Zé Teste", "player_count": 1}}
```

É enviado tanto num fecho limpo como numa quebra de rede, no lobby, durante o jogo e depois de terminado. `player_count` conta os jogadores ainda ligados.

#### 5.3.11 `error` (só para quem o provocou)

```json
{"t": "error", "d": {"msg": "round expired"}}
```

A única mensagem de erro observada (três ocorrências em `circuito_sensors.json`, todas iguais): resposta a um `progress` que chegou depois de a ronda ter fechado. A ligação continuou aberta e a funcionar.

#### 5.3.12 `pong` (só para quem enviou `ping`)

```json
{"t": "pong"}
```

Sem o campo `d`.

## 6. Linha do tempo de uma partida

Medido nas cinco partidas (quinze rondas):

| Passo | Tempo |
|---|---|
| `POST .../start` até ao primeiro `round_start` | imediato (a mensagem chega com a resposta HTTP, ou 1 ms antes) |
| `round_start` até `round_end` | exatamente `time_s` (desvio máximo medido: 0,1 s), responda quem responder |
| `round_end` até ao `round_start` seguinte | 8,0 s (entre 7,9 e 8,2) |
| último `round_end` até `game_over` | 8,0 s (entre 7,9 e 8,1) |

Tempos das rondas vistas: 15, 20 e 30 s nas perguntas; 60 s nos circuitos.

O servidor não envia a hora nem o tempo restante: só `time_s`. O cronómetro da aplicação parte do instante em que `round_start` chega e conta com o relógio monotónico do telemóvel (o que não anda para trás nem salta quando a hora do sistema é acertada). O `round_end` pode chegar um pouco antes de o cronómetro local chegar a zero (até 0,1 s, nas medições).

## 7. Saídas, quebras de rede e entradas tardias

Observado em [`reentradas_basics.json`](capturas/reentradas_basics.json) e em [`circuito_sensors_queda.json`](capturas/circuito_sensors_queda.json).

- **Quem sai perde os pontos.** Um jogador com 180 pontos ficou sem rede a meio de um circuito. Os outros receberam `player_left` e ele desapareceu de `circuit_state`. Dois segundos depois reentrou com o mesmo nome: o `lobby` e o `state` mostraram-no com **0 pontos**, no fim da lista. O servidor não guarda nada de quem sai; quem reentra é um jogador novo.
- **Reentrar a meio de uma ronda.** O `state` traz `status` `active` e `current_round` com o índice da ronda em curso, mas `round_start` **não** é reenviado. A ronda continua aberta para quem reentra: uma resposta enviada depois de reentrar foi aceite. No circuito, o jogador tinha dois nós ativados quando a rede caiu (o segundo acabado de ativar, ainda sem o ter comunicado). O primeiro `progress` depois de reentrar levava os dois; o `circuit_state` seguinte ainda o mostrava sem nenhum, e o que veio a seguir ao `progress` seguinte já mostrava os dois. O jogador concluiu o circuito e recebeu os pontos dessa ronda (180), que passaram a ser o seu total.
- **Sair no lobby e voltar.** Os outros recebem `player_left`; ao reentrar, todos recebem `lobby` e quem entra recebe `state`.
- **Entrar com o jogo a decorrer.** É permitido. O novo jogador recebe `lobby` e `state` (`active`), não recebe o desafio em curso, passa a contar no `total` de `answer_count` e recebe o `round_end` dessa ronda.
- **Entrar numa sala terminada.** É permitido. Recebe `lobby` e `state` com `status` `finished`, `current_round` igual ao número de rondas e a classificação final em `players`. O nome fica acrescentado à lista da sala, com 0 pontos, e os jogadores que ainda lá estão recebem esse `lobby`.

Consequências para a aplicação:

1. **A ligação é para manter.** A aplicação nunca fecha o WebSocket por iniciativa própria a meio de um jogo (por exemplo, por ir para segundo plano). Sair de uma sala a meio do jogo pede confirmação e avisa que os pontos se perdem.
2. Se a ligação cair, a aplicação tenta religar um número limitado de vezes, com o mesmo nome. Depois de reentrar, avisa o jogador de que os pontos anteriores se perderam. Os valores só voltam a aparecer com o `round_end` seguinte: a meio de uma ronda, a aplicação não mostra pontuações (regra 6).
3. Ao reentrar durante a mesma ronda (mesmo `current_round`, prazo local ainda por esgotar), a aplicação retoma a ronda com o desafio que tinha em memória: se já tinha respondido, continua no ecrã de espera; num circuito, continua com a posição e os nós que tinha. A retoma de uma pergunta e a de um circuito foram ambas observadas.
4. Sem desafio em memória (entrada tardia ou aplicação reaberta), mostra «Jogo a decorrer: entras na próxima ronda» e aceita o `round_end` da ronda indicada em `current_round`.
5. Se `state` vier com `finished`, mostra a classificação final e «Esta sessão já terminou», fecha a ligação com 1000 e oferece o regresso ao início.
6. `lobby` nunca faz a aplicação voltar ao ecrã do lobby, nunca altera pontuações visíveis durante uma ronda e, depois de `game_over`, é ignorado, tal como `player_left`: o pódio não muda porque alguém entrou ou saiu da sala terminada.

## 8. Circuito de Energia: o que foi medido

Todos os jogadores simulados jogaram dentro das regras: foram até cada nó, ficaram parados o tempo de permanência e só então o declararam em `active`. Os jogadores enviam uma posição a cada 80 ms, por isso as paragens duram um múltiplo desse intervalo.

| Experiência | Resultado |
|---|---|
| Parar no centro de cada nó cerca de 1,2 s (`hold_ms` de 1 s mais uma margem), concluir na meta | 200 pontos (primeiro a chegar) |
| O mesmo, com paragens de cerca de 1,9 s (chega 2,9 s depois) | 180 pontos (segundo a chegar) |
| Paragens de 1,2 s a 80 % do raio, à direita do centro de cada alvo | 200 pontos |
| Paragens de 1,2 s a 80 % do raio, abaixo do centro de cada alvo | 200 pontos |
| Ativar dois dos três nós e não concluir | 20 pontos no `round_end`, sem `circuit_score` |
| Ficar parado num canto, a enviar `progress` sem ativar nenhum nó | 0 pontos |
| Ativar dois nós, perder a ligação, reentrar e concluir | 180 pontos nessa ronda (segundo a chegar); os pontos anteriores perderam-se |

O que isto diz:

- **Não são precisos os três segundos do cliente web.** Declarar um nó 1,2 s depois de chegar a ele, com `hold_ms` igual a 1000, foi aceite e pontuado. O limiar exato não foi medido: a regra da aplicação é a do enunciado, `hold_ms` contínuos dentro do nó.
- **A distância ao centro mede-se em unidades normalizadas.** Uma paragem a 0,8 × `radius` do centro, na horizontal ou na vertical, foi aceite. A regra da aplicação é a leitura direta do enunciado: o nó conta quando o centro da esfera está a menos de `radius` do centro do nó, numa arena **quadrada** em que `x`, `y` e `radius` se multiplicam todos pelo lado. Assim os círculos são círculos e não há dúvida sobre a que dimensão o raio se refere.
- **Quem não conclui é pontuado pelos nós**, no `round_end`: com dois nós ativados recebeu 20 pontos, com nenhum recebeu 0 (os únicos casos medidos).
- **A ronda dura os 60 s inteiros** mesmo que todos concluam. Quem conclui recebe logo `circuit_score` e `answer_ack` e fica à espera.
- Depois de `circuit_result`, o jogador deixa de enviar `progress`.
- **Quem reentra pode continuar com o que tinha.** O jogador que reentrou declarou os dois nós que já tinha ativado e o servidor, que acabara de o registar como jogador novo, passou a mostrá-los ao segundo `progress`. Nesse momento a esfera ainda estava dentro do segundo nó, por isso daqui não se conclui se o servidor confere posições. Não foi testado o que acontece com uma lista fora de ordem, porque isso seria declarar algo falso.

## 9. O cliente web de referência

O docente tem um cliente web no endereço do servidor, em que a inclinação é emulada com setas. Comparação com o que a aplicação vai fazer:

| Tema | Cliente web | Aplicação Android |
|---|---|---|
| Quem cria a sala | Entra como anfitrião sem nome (`join` com `is_creator`) e não joga | Entra como jogador, com nome, e arranca o jogo por HTTP (é o que o enunciado pede) |
| `join` e `answer` | Levam campos a mais (`code` no `join`, `name` no `answer`) | Só os campos do enunciado; o servidor aceita |
| Tempo de permanência | `hold_ms` **+ 2000 ms** | `hold_ms`, como diz o enunciado (aceite pelo servidor) |
| Geometria do nó | Tabuleiro retangular com a proporção 9 por 5,2 (largura por altura); raio = `radius` × altura; a esfera tem de caber toda dentro do círculo | Arena quadrada; raio = `radius` × lado; conta o centro da esfera |
| Ordem dos nós | Só o próximo nó da lista conta; sair do círculo repõe a contagem a zero | Igual |
| Meta | Só conta com todos os nós ativos; exige permanência | Igual |
| Posição inicial | Junto à margem esquerda (`0.06, 0.5`) | No centro (`0.5, 0.5`), como o servidor a anuncia |
| Ritmo do `progress` | No máximo uma mensagem a cada 100 ms (10 Hz ou menos) | 12,5 Hz, constante |
| `circuit_result` | Automático ao concluir a meta, uma vez | Igual |
| Cronómetro | Calcula o instante-limite ao receber a ronda e mostra os segundos em falta, arredondados para cima | Igual, com relógio monotónico |
| Pódio | Ordena por pontos antes de mostrar | Igual |
| Mensagem `error` | Lê `d.message` (o servidor envia `msg`, por isso mostra «Desconhecido») | Lê `msg` e aceita também `message` |
| Nome dos níveis | Procura um campo aninhado `doc.title` e depois `name` (o servidor envia `title`, por isso mostra o `id`) | Lê `title`, depois `name` |

O ecrã central do docente desenha o circuito no mesmo tabuleiro de 9 por 5,2 e calcula por si uma barra de permanência com as regras do cliente web. Como a arena da aplicação é quadrada, uma esfera parada perto da borda de um nó pode aparecer ligeiramente fora do círculo nesse ecrã. A posição enviada (`x`, `y`) é sempre a verdadeira e os nós ativados aparecem corretos.

## 10. Por confirmar

Casos que só se observam com pedidos inválidos. O que se segue vem do enunciado; a aplicação está preparada para variações.

| Caso | Segundo o enunciado | A aplicação assume |
|---|---|---|
| Código de criação errado ou em falta | 403 | 403 mostra «Código de criação inválido». Outros 4xx e 5xx mostram uma mensagem genérica em português. |
| Sala inexistente, por HTTP | Erro 4xx, com a mensagem «Sala inexistente» | 404 em `GET /api/sessions/{code}` mostra «Sala inexistente». |
| Sala inexistente, por WebSocket | Fecho com o código 4004 | Tanto o fecho 4004 como uma recusa da ligação (403 ou 404 na abertura) mostram «Sala inexistente». |
| Sala cheia | `error` com `room full` | Um `error` com esse texto antes de chegar `state` mostra «Sala cheia», fecha a ligação e volta ao início. |
| Nome vazio | `error` | A aplicação não deixa enviar um nome vazio ou só com espaços. |
| Nome já em uso na sala | — | Desconhecido. Um `error` antes de `state` mostra o texto do erro e deixa mudar o nome. |
| Resposta repetida, inválida ou fora de tempo | `already answered`, `invalid option`, `round expired`, `answer required` | Aviso discreto, sem fechar a ligação. A aplicação bloqueia os botões ao primeiro toque, por isso só `round expired` é provável. |
| Sessão expirada (duas horas) | A sala expira; mensagem «Sessão expirada» | Uma sala a que a aplicação já esteve ligada e que deixa de existir mostra «Sessão expirada»; uma sala que nunca chegou a abrir mostra «Sala inexistente». |
| Arrancar uma sala já arrancada | — | Qualquer resposta que não seja 2xx mostra um aviso; o jogo segue pelas mensagens do WebSocket. |
| Lista `active` fora de ordem | Os nós validam-se «em sequência» | A aplicação só declara nós pela ordem da lista. |

## 11. Regras para a aplicação

Resumo operacional do que ficou dito acima, para a implementação e para as revisões.

**Leitura de JSON**

- `ignoreUnknownKeys = true` em tudo.
- Envelope: `t` obrigatório; `d` opcional (falta em `pong`). Um `t` desconhecido é ignorado.
- Números de pontos e de tempo lidos como decimais e mostrados sem casas quando são inteiros.
- `id` de opção e de nó tratados como texto, sem lhes atribuir significado.
- Campos ausentes, `null` e `""` tratados da mesma maneira em `description`, `correct_option.id` e `correct_option.text`.
- Nome de um nível: `title`, senão `name`, senão o `id`. Texto de um erro: `msg`, senão `message`.
- Uma mensagem que não se consiga ler é descartada sem fechar a ligação.

**Fluxo**

- `join` logo ao abrir. A entrada só está concluída quando chega `state`.
- A fase do jogo vem de `state.status`: `lobby`, `active` ou `finished`.
- `round_start` é aceite em qualquer momento depois do `join`, mesmo antes da resposta HTTP de `start`.
- Eventos com `round_idx` (ou `round`, em `answer_ack`) diferente do da ronda atual são descartados. `answer_count` não traz índice e só é aceite com uma ronda de opções em curso. `circuit_state` é descartado sempre.
- A ronda acaba com `round_end`, nunca por iniciativa da aplicação. Ao chegar a zero, o cronómetro local bloqueia a interação.
- `lobby` nunca muda de ecrã. Durante uma ronda, nenhuma pontuação vinda de `lobby` ou de `state` é mostrada. Depois de `game_over`, `lobby` e `player_left` são ignorados.
- As listas de pontos são ordenadas por pontos antes de serem mostradas; a aplicação nunca calcula pontos.
- A classificação final por HTTP pede-se a `.../results` e, se falhar, a `GET /api/sessions/{code}`.
- A ligação não se fecha por iniciativa da aplicação a meio de um jogo: quem sai perde os pontos. Sair pede confirmação.
- Uma mensagem `error` mostra um aviso discreto e não fecha a ligação. A exceção são os erros que chegam antes de `state` (sala cheia, por exemplo): a entrada falhou, a ligação fecha-se e a aplicação volta ao início com a mensagem certa.
- Depois de `game_over`, o botão de saída fecha a ligação com 1000.

**Circuito**

- Arena quadrada. Posição em píxeis = coordenada normalizada × lado; raio em píxeis = `radius` × lado. A esfera começa no centro.
- Só o próximo nó da lista conta. A permanência é contínua: sair do círculo repõe a contagem a zero. A meta só conta com todos os nós ativos.
- `progress` a 12,5 Hz e nunca acima de 15 Hz, com `active` pela ordem de ativação. Os envios de rotina param em três casos: depois de `circuit_result`, logo que chega `round_end`, e um quarto de segundo antes de o tempo local acabar.
- Ao concluir a meta: um último `progress` com `done` a `true` e, logo a seguir, `circuit_result`, uma única vez, com `activated` em número inteiro, `completed` a `true` e `elapsed_ms`. Estas duas mensagens enviam-se sempre que a meta é concluída antes de o tempo local acabar, mesmo no último quarto de segundo; se chegarem tarde, o servidor responde `round expired`, que é tratado como qualquer outro aviso.
- Se o tempo acabar antes, não se envia `circuit_result`: o servidor pontua os nós que recebeu em `active`.
