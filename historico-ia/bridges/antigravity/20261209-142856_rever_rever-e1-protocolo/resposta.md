Revisão independente concluída em modo só de leitura, sem alterações em ficheiros.

---

## 1. Exemplos e números

**Confirmado sem desvios:** os 26 blocos JSON e o bloco HTTP 500 das secções 4 e 5 de [`docs/protocolo.md`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md) existem exatamente (valores, tipos numéricos e ordem das chaves) nas capturas. Também se confirmam: 4 partidas/salas (`KB7R7`, `896A2`, `EVWLH`, `MQP8B`), 12 rondas, `expires_at - created_at = 7200`, `max_players = 40`, `GET .../results` com 500 nas 4 partidas, `ws_ping_do_servidor` a cada ~20 s (19,91–20,11 s), duração das rondas igual a `time_s` com desvio máximo de 98 ms (0,1 s), intervalos `round_end → round_start` entre 7,96 e 8,18 s e último `round_end → game_over` entre 7,92 e 8,10 s, `progress` a 12,5 Hz (80 ms), paragens a 80 % do raio em `borda_x`/`borda_y`, e pontuações 200, 180, 20 e 0.

### Achados

1. **[Médio]** [`docs/protocolo.md:249`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L249)
   - **O que está errado:** Afirma que `circuit_state` chega «com um intervalo mediano de 163 ms (cerca de 6 Hz)». Essa mediana não se confirma sobre o conjunto das 1662 mensagens capturadas.
   - **Verificação:** Nas capturas condensadas ([`partida_sensors.json:39-120`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/partida_sensors.json#L39-L120) e [`circuito_sensors.json:38-119`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/circuito_sensors.json#L38-L119)), `resumo.ritmos` (calculado antes da condensação) regista `intervalo_medio_ms` entre **170,1 e 174,4 ms** (`5,7–5,9 Hz`), e os blocos `omitidas` (que concentram >85 % das mensagens) têm médias de `160,0–182,4 ms`. O valor exato `163 ms` corresponde apenas à mediana dos 106 pares consecutivos não omitidos das capturas condensadas, enviesados para baixo pelas rajadas duplicadas de `0–1 ms` junto a `circuit_result`.
   - **Cenário concreto de falha:** Um servidor de ensaio ou teste de ritmo (`scripts/servidor_de_ensaio.py` ou E3/E5) calibrado por `163 ms` diverge do ritmo real medido no servidor (~170–174 ms / 5,7–5,9 Hz).
   - **Correção proposta:** Substituir «intervalo mediano de 163 ms» por «intervalo médio de ~170–174 ms (5,7–5,9 Hz, conforme `resumo.ritmos` das capturas)».

2. **[Médio]** [`docs/protocolo.md:344-345`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L344-L345) (e [`:353`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L353))
   - **O que está errado:** A tabela diz que o primeiro jogador parou «`hold_ms` + 150 ms» e o segundo fez «O mesmo, com mais 900 ms de margem em cada paragem (chega 3 s depois)». Há dois problemas: (a) «O mesmo, com mais 900 ms» sobre 4 paragens (3 nós + meta) daria `+3,6 s`, não `~3 s`; (b) os valores `150 ms` e `900 ms` não são observáveis diretamente nas capturas condensadas (os instantes de chegada aos nós estão em `omitidas`) e, reconstruindo o trajeto a partir do passo de `0,04` por ciclo de 80 ms, a permanência efetiva até à ativação foi **1200 ms** (`hold_ms + 200 ms`, 15 ciclos) para A e **1920 ms** (`hold_ms + 920 ms`, 24 ciclos) para B — diferença exata de `+720 ms` por paragem e `+2880 ms` no total.
   - **Verificação:** [`partida_sensors.json:228,241`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/partida_sensors.json#L228) (ronda 0: `elapsed_ms` 8723 vs 11603, diferença 2880 ms) e [`partida_sensors.json:335,352`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/partida_sensors.json#L335) (ronda 1: `elapsed_ms` 9122 vs 12002, diferença 2880 ms; 9 ciclos de 80 ms a mais em cada uma das 4 paragens).
   - **Cenário concreto de falha:** Quem reproduzir a experiência ou ajustar tolerâncias de `hold_ms` na E5 a partir da tabela assume erradamente que `+150 ms` foi o tempo efetivamente validado pelo servidor (quando foi `~1200 ms`) ou interpreta mal a diferença de chegada entre 1.º e 2.º.
   - **Correção proposta:** Indicar os valores efetivamente observados nas capturas (`~1,2 s` por paragem para o 1.º e `~1,92 s` — mais `0,72 s` por paragem, chegando `2,9 s` depois — para o 2.º), ou explicitar que `150 ms` e `900 ms` (em vez de «mais 900 ms») eram os parâmetros de margem do script, arredondados à cadência de 80 ms.

3. **[Baixo]** [`docs/protocolo.md:113`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L113)
   - **O que está errado:** Diz que «`round_start` chegou aos jogadores no mesmo milissegundo em que a resposta HTTP chegou a quem arrancou», o que contradiz as capturas e a própria linha 48 («por vezes antes»).
   - **Verificação:** Em todas as quatro partidas, `round_start` chegou 1 ms *antes* da resposta HTTP para A — e em [`partida_sensors.json:143-145`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/partida_sensors.json#L143-L145) para ambos os jogadores (`ms=1254` vs HTTP `ms=1255`); ver também [`partida_basics.json:58-60`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/partida_basics.json#L58-L60) (`1332` vs `1333`), [`reentradas_basics.json:58-60`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/reentradas_basics.json#L58-L60) (`3327` vs `3328`) e [`circuito_sensors.json:133-135`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/circuito_sensors.json#L133-L135) (`761` vs `762`).
   - **Cenário concreto de falha:** Leitura isolada da secção 4.4 pode subestimar a condição de corrida em que `round_start` chega antes da resposta HTTP de `POST .../start`.
   - **Correção proposta:** Alinhar com a linha 48: «`round_start` chegou aos jogadores ao mesmo tempo ou 1 ms antes da resposta HTTP de `start`».

---

## 2. Tabela de diferenças (secção 2)

### Achados

4. **[Alto]** [`docs/protocolo.md:25-48`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L25-L48) (em falta na tabela)
   - **O que está errado:** Falta na tabela a diferença relativa à exposição antecipada de pontuações: quando alguém entra ou reentra a meio de uma ronda ativa, o servidor difunde `lobby` (a todos) e envia `state` (a quem entrou) **já com `score` e `correct` atualizados** para quem respondeu certo nessa ronda, antes de `round_end`.
   - **Verificação:** Em [`reentradas_basics.json:97-99`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/reentradas_basics.json#L97-L99) (`ms=40737`), durante a ronda 1 (cujo `round_end` só chegou 10,5 s depois, em [`reentradas_basics.json:100`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/reentradas_basics.json#L100), `ms=51255`), `lobby` e `state` já traziam `{"name": "Zé Teste", "score": 10, "correct": 1}`. Isto entra em tensão direta com [`enunciado_v1.1.txt:370`](file:///Users/carlos/Projets/aperture-quiz/docs/enunciado/enunciado_v1.1.txt#L370) («mantendo em segredo a correção até à receção do evento global `round_end`»).
   - **Cenário concreto de falha:** Se a aplicação atualizar a classificação ou os pontos do jogador a partir de `lobby`/`state` durante a ronda, revela se a resposta estava certa 10 segundos antes de `round_end`.
   - **Correção proposta:** Acrescentar esta diferença à tabela (ou integrá-la na linha de `lobby` durante o jogo) com a regra «na aplicação: ignorar `score`/`correct` de `lobby` e `state` enquanto a ronda estiver ativa».

5. **[Médio]** [`docs/protocolo.md:44`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L44), [`:45`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L45) e [`:48`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L48)
   - **O que está errado:** A tabela lista entradas como «diferenças face ao enunciado» onde não existe contradição:
     - **Linha 18 (`circuit_state`, [`:44`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L44)):** Não há diferença. [`enunciado_v1.1.txt:222,246-248,365`](file:///Users/carlos/Projets/aperture-quiz/docs/enunciado/enunciado_v1.1.txt#L246-L248) já define `circuit_state` como *Difusão* («enviada em simultâneo a todos os jogadores ligados àquela sala») e diz explicitamente que «a app móvel pode descartar».
     - **Linha 22 (`Arranque`, [`:48`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L48)):** Não há diferença — a própria coluna «Enunciado» tem `—`, porque o enunciado não fixa a ordem relativa entre a resposta HTTP de `start` e a difusão WebSocket de `round_start`.
     - **Linha 19 (`Pings`, [`:45`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L45)):** A coluna «Enunciado» diz «Só o `ping` de aplicação», mas [`enunciado_v1.1.txt:213-219`](file:///Users/carlos/Projets/aperture-quiz/docs/enunciado/enunciado_v1.1.txt#L213-L219) apenas descreve o `ping` de aplicação sem negar pings de controlo WebSocket (RFC 6455).
   - **Verificação:** Comparação direta com [`enunciado_v1.1.txt:105-109,213-222,246-248,365`](file:///Users/carlos/Projets/aperture-quiz/docs/enunciado/enunciado_v1.1.txt#L213-L222).
   - **Cenário concreto de falha:** Incha artificialmente o catálogo de divergências («22 diferenças» citado no README e nas decisões), levando o leitor ou o docente a procurar contradições inexistentes no enunciado.
   - **Correção proposta:** Retirar as linhas 18, 19 e 22 da tabela de *diferenças* e movê-las para uma subsecção curta de «Comportamentos operacionais observados (não especificados no enunciado)», atualizando a contagem onde é citada.

6. **[Médio]** [`docs/protocolo.md:29-30`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L29-L30) e [`:35`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L35)
   - **O que está errado:** Três lacunas nas linhas 3, 4 e 9:
     - `max_players` é `40` (em vez dos `30` do enunciado) também em `GET /api/sessions/{code}` e em `state` ([`enunciado_v1.1.txt:135,285`](file:///Users/carlos/Projets/aperture-quiz/docs/enunciado/enunciado_v1.1.txt#L135)), não apenas em `POST /api/sessions`.
     - Na linha 4 (`GET /api/sessions/{code}`), falta registar que `players` **não vem ordenado por pontos**, apesar de este endpoint ser o recurso de recuperação da classificação final quando `.../results` devolve 500.
     - Na linha 9 («Jogadores nas listas»), afirma-se `name`, `score`, `correct`, mas em `GET /api/sessions/{code}` cada jogador tem `name`, `connected`, `score` (sem `correct`).
   - **Verificação:** [`partida_basics.json:103`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/partida_basics.json#L103) (`GET /api/sessions/KB7R7` após `finished`: `Ana Teste` com `0` antes de `Zé Teste` com `20`, `max_players: 40`, sem `correct`) e [`partida_basics.json:52`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/partida_basics.json#L52) (`state` com `max_players: 40`).
   - **Cenário concreto de falha:** Ao implementar o recurso HTTP da secção 4.5, um programador que só leia as linhas 4 e 14 pode assumir que apenas `game_over` precisa de ordenação e mostrar o pódio recuperado por `GET /api/sessions/{code}` desordenado.
   - **Correção proposta:** Indicar `max_players: 40` em todas as mensagens de sessão, assinalar na linha 4 (e em 4.3/4.5) que `players` em `GET /api/sessions/{code}` não vem ordenado por pontos, e precisar na linha 9 «Jogadores nas listas WebSocket».

7. **[Baixo]** [`docs/protocolo.md:46-47`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L46-L47) e [`:50`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L50)
   - **O que está errado:** Imprecisões de descrição:
     - Linha 20 ([`:46`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L46)): atribui ao enunciado «"Sessão finalizada" como erro», mas [`enunciado_v1.1.txt:419`](file:///Users/carlos/Projets/aperture-quiz/docs/enunciado/enunciado_v1.1.txt#L419) não especifica o mecanismo de protocolo (erro vs `status: "finished"`); além disso, omite que o servidor acrescenta quem entra à lista da sala.
     - Linha 21 ([`:47`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L47)): atribui ao enunciado «Só no lobby», quando [`enunciado_v1.1.txt:222`](file:///Users/carlos/Projets/aperture-quiz/docs/enunciado/enunciado_v1.1.txt#L222) define `lobby` como notificação de entrada de colegas (apenas o fluxo passo a passo o ilustra no lobby); e na coluna do servidor real falta «ou já terminado» (presente na linha 187).
     - Linha 50 ([`:50`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L50)): inclui «o envelope `{"t", "d"}`» no que coincide com o enunciado, contradizendo a linha 10 (que mostra `pong` sem `d`).
   - **Verificação:** [`enunciado_v1.1.txt:154,222,419`](file:///Users/carlos/Projets/aperture-quiz/docs/enunciado/enunciado_v1.1.txt#L154) e [`reentradas_basics.json:139-143`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/reentradas_basics.json#L139-L143).
   - **Cenário concreto de falha:** Leitura rápida da linha 50 pode levar a manter `d` obrigatório no envelope ou a ignorar `lobby` chegado após `game_over`.
   - **Correção proposta:** Ajustar a linha 50 para «o envelope `{"t", "d"}` (exceto `pong`, sem `d`)», completar a linha 21 com «ou já terminado» e reformular a coluna «Enunciado» das linhas 20–21 como «Não especificado / implícito no fluxo».

---

## 3. O que se afirma sem prova (e contradições na secção 10)

### Achados

8. **[Alto]** [`docs/protocolo.md:324`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L324) e [`:327`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L327)
   - **O que está errado:** Sob «Tudo observado em `reentradas_basics.json`», afirma que «Ao reentrar **com o mesmo nome**, o jogador mantém a pontuação». Isso nunca foi observado em nenhuma captura.
   - **Verificação:** Nas cinco capturas existem apenas três reentradas, todas em `reentradas_basics.json`, e em todas o jogador tinha **0 pontos** antes de sair: `Zé Teste` em [`reentradas_basics.json:53`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/reentradas_basics.json#L53) (`ms=2925`, lobby, 0 pts), `Zé Teste` em [`reentradas_basics.json:81`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/reentradas_basics.json#L81) (`ms=34902`, ronda 1, 0 pts) e `Ana Teste` em [`reentradas_basics.json:96`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/reentradas_basics.json#L96) (`ms=40673`, ronda 1, 0 pts — respondera errado nas rondas 0 e 1). Mesmo que o servidor repusesse a pontuação a zero ao reentrar, a captura seria idêntica.
   - **Cenário concreto de falha:** Assumir como facto verificado na máquina de estados ou no `servidor_de_ensaio.py` que a pontuação sobrevive a uma reconexão, sem o ter medido no servidor real com `score > 0`.
   - **Correção proposta:** Remover «mantém a pontuação» da lista de factos observados em `reentradas_basics.json` e movê-lo para a secção 10 («Por confirmar: todas as reentradas testadas ocorreram com 0 pontos»).

9. **[Alto]** [`docs/protocolo.md:187`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L187)
   - **O que está errado:** Na secção 5.3.1 (`lobby`), afirma categoricamente: «A lista vem ordenada por pontos.» As capturas não sustentam esta afirmação.
   - **Verificação:** Em `partida_basics.json`, `partida_sensors.json` e `circuito_sensors.json`, todas as mensagens `lobby` ocorrem com todos os jogadores a `0` pontos. Os únicos `lobby` com pontuações > 0 surgem em [`reentradas_basics.json:97-98,109-111,139-142`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/reentradas_basics.json#L97-L98), logo após `Ana Teste` sair (`ms=38906`) e reentrar (`ms=40673`). A ordem `[Zé Teste, Ana Teste, ...]` é indistinguível da ordem de ligação/reinserção — e, de facto, em [`reentradas_basics.json:130,135`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/reentradas_basics.json#L130) (`game_over` e `GET /api/sessions/EVWLH`, que [`partida_basics.json:98,103`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/partida_basics.json#L98) provou **não** serem ordenados por pontos), a ordem também passou a `[Zé Teste (10), Ana Teste (10), Lia Teste (0)]`, ao passo que `round_end` ([`reentradas_basics.json:124`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/reentradas_basics.json#L124)) trouxe `[Ana Teste (10), Zé Teste (10), Lia Teste (0)]`.
   - **Cenário concreto de falha:** Um ecrã ou teste que assuma `lobby.players` (ou `state.players` em sala terminada) ordenado por pontos apresentará classificações trocadas sempre que o primeiro jogador a entrar tiver menos pontos do que um colega posterior.
   - **Correção proposta:** Substituir «A lista vem ordenada por pontos» por «Não foi possível confirmar se `lobby.players` vem ordenado por pontos; a aplicação ordena sempre antes de mostrar pontuações».

10. **[Médio]** [`docs/protocolo.md:249`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L249)
    - **O que está errado:** Diz que `circuit_state` «É difundido em resposta aos `progress` recebidos». Na verdade, também é difundido no arranque da ronda 1 antes de qualquer `progress` e em duplicado quando chega `circuit_result`.
    - **Verificação:** Em [`partida_sensors.json:254-260`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/partida_sensors.json#L254-L260) (`ms=69253–69254`) e [`circuito_sensors.json:223-230`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/circuito_sensors.json#L223-L230) (`ms=68764`), `circuit_state` da ronda 1 chega colado a `round_start`, antes da primeira mensagem `progress` enviada por A ou B; e em [`partida_sensors.json:229-234,353-358`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/partida_sensors.json#L229-L234) chegam duas difusões consecutivas no mesmo milissegundo após `circuit_result`.
    - **Cenário concreto de falha:** Uma máquina de estados que espere `circuit_state` apenas depois do primeiro `progress` (ou um teste com asserção rígida de ordem) pode falhar perante o `circuit_state` inicial de rondas seguintes.
    - **Correção proposta:** Reescrever: «É difundido no início de rondas de circuito seguintes, em resposta aos `progress` recebidos (média de ~170–174 ms / 5,7–5,9 Hz) e ao concluir (`circuit_result`); deixa de chegar quando ninguém envia `progress`.»

11. **[Médio]** [`docs/protocolo.md:60`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L60)
    - **O que está errado:** Afirma que «Um caminho desconhecido dentro de `/api/` devolve 404 com um corpo JSON pequeno. Fora de `/api/`, o servidor devolve sempre a página do cliente web, seja qual for o caminho.» Nenhuma das cinco capturas contém qualquer pedido com resposta 404 nem qualquer pedido fora de `/api/`.
    - **Verificação:** Verificação integral de todos os eventos `tipo: "http"` nas cinco capturas: todos os caminhos começam por `/api/` e todos os estados devolvidos são `200` ou `500`.
    - **Cenário concreto de falha:** Documenta como medido nas capturas um comportamento de erro que não tem prova arquivada em `docs/capturas/` (e contraria o espírito da secção 1, linha 19, de só apresentar factos das capturas fora da secção 10).
    - **Correção proposta:** Indicar a fonte dessa verificação (se veio de inspeção manual anterior fora das capturas) ou remover a frase / movê-la para a secção 10.

12. **[Baixo]** [`docs/protocolo.md:349`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L349)
    - **O que está errado:** Na tabela da secção 8, descreve a experiência como «Não fazer nada | 0 pontos». O jogador simulado não ficou inativo na rede: enviou 752 mensagens `progress` parado num canto sem ativar nós.
    - **Verificação:** [`circuito_sensors.json:113,228-236`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/circuito_sensors.json#L228-L236) (`B` segue «parado», enviando `progress` a 12,5 Hz em `(0.95, 0.05)` com `active: []`). Um cliente que não envia nenhum `progress` não foi testado.
    - **Cenário concreto de falha:** Leitor assume que o caso de 0 mensagens `progress` foi testado no servidor real.
    - **Correção proposta:** Alterar para «Ficar parado num canto (enviando `progress` sem ativar nenhum nó)».

13. **[Baixo]** [`docs/protocolo.md:389`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L389) (Secção 10 vs enunciado)
    - **O que está errado:** A linha «Sala inexistente, por HTTP» tem `—` na coluna «Segundo o enunciado», mas o enunciado trata explicitamente erros HTTP 4xx para esse caso.
    - **Verificação:** [`enunciado_v1.1.txt:145`](file:///Users/carlos/Projets/aperture-quiz/docs/enunciado/enunciado_v1.1.txt#L145): «O cliente deve tratar com clareza os erros HTTP 4xx, apresentando mensagens de erro em português de Portugal (ex.: "Sala inexistente", "Sessão expirada", "Código de criação inválido") e evitando retentativas infinitas.»
    - **Cenário concreto de falha:** Aparenta que o tratamento HTTP de sala inexistente foi inventado sem base no enunciado.
    - **Correção proposta:** Preencher a coluna «Segundo o enunciado» com «Erro HTTP 4xx («Sala inexistente»)».

---

## 4. Regras para a aplicação (secções 7, 8 e 11)

### Achados

14. **[Alto]** [`docs/protocolo.md:336`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L336) e [`:411-419`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L411-L419)
    - **O que está errado:** Faltam duas regras de proteção sobre `lobby` (e `player_left`) que as capturas tornam necessárias: (a) durante uma ronda ativa, nunca usar `score`/`correct` vindos em `lobby` ou `state` para atualizar pontuações visíveis; (b) depois de `game_over`, ignorar `lobby` e `player_left` para não alterar o pódio final quando alguém entra ou sai da sala já terminada.
    - **Verificação:** [`reentradas_basics.json:97-99`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/reentradas_basics.json#L97-L99) (`lobby` a meio da ronda 1 traz `Zé Teste` já com `score: 10` antes de `round_end`) e [`reentradas_basics.json:139-142,148-150`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/reentradas_basics.json#L139-L142) (`Fim Teste` entra após `game_over` e é difundido em `lobby` para A, B e L com `0` pontos, seguido de `player_left`).
    - **Cenário concreto de falha:** (1) Um colega reentra a meio de uma pergunta e a interface revela antecipadamente quem acertou, violando [`enunciado_v1.1.txt:370`](file:///Users/carlos/Projets/aperture-quiz/docs/enunciado/enunciado_v1.1.txt#L370); (2) um aluno entra numa sala já terminada e aparece subitamente no pódio dos jogadores que estão a ver o ecrã final.
    - **Correção proposta:** Acrescentar à secção 7 e à secção 11 («Fluxo»): «`lobby` nunca muda de ecrã, nunca atualiza pontuações durante uma ronda ativa e é ignorado (tal como `player_left`) depois de `game_over`.»

15. **[Alto]** [`docs/protocolo.md:417`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L417) e [`:425-426`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L425-L426)
    - **O que está errado:** O resumo operacional da secção 11 («Circuito») tem três omissões que provocam erros em tempo de execução:
      1. Diz que `progress` «para ao enviar `circuit_result` e quando o tempo local chega a zero», mas omite que também tem de parar **imediatamente ao receber `round_end`** (que nas capturas chegou até 98 ms *antes* do cronómetro local atingir zero).
      2. Omite que, ao concluir a meta, o último `progress` deve levar `done = true` antes de `circuit_result`.
      3. Omite que `circuit_result` tem de enviar `activated` como inteiro (nunca lista) e `elapsed_ms`.
    - **Verificação:** [`partida_sensors.json:365,380`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/partida_sensors.json#L365) (`round_end` chegou 98 ms antes de `time_s = 30.0`), [`circuito_sensors.json:219-222,296-300`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/circuito_sensors.json#L219-L222) (`progress` na fronteira do fim da ronda gerou três `error: round expired`), [`partida_sensors.json:227-228,240-241,334-335,351-352`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/partida_sensors.json#L227-L228) e [`enunciado_v1.1.txt:194,211`](file:///Users/carlos/Projets/aperture-quiz/docs/enunciado/enunciado_v1.1.txt#L194).
    - **Cenário concreto de falha:** Um implementador que siga a secção 11 envia um `progress` residual após `round_end` (disparando um Snackbar `round expired` por cima do ecrã de resultado) ou nunca envia `done = true` em `progress` (o ecrã central do docente pode não marcar a chegada no estado de progresso).
    - **Correção proposta:** Atualizar a linha 425–426 para incluir: parar `progress` também em `round_end` (e tratar discretamente `error: round expired` residual), enviar `progress` com `done = true` ao concluir a meta, e explicitar `activated` inteiro e `elapsed_ms` em `circuit_result`.

16. **[Médio]** [`docs/protocolo.md:73`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L73), [`:333`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L333) e [`:402-426`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L402-L426)
    - **O que está errado:**
      - A regra de filtrar `kind != "boss"` em `GET /api/levels` ([`:73`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L73)) não consta do enunciado ([`enunciado_v1.1.txt:68`](file:///Users/carlos/Projets/aperture-quiz/docs/enunciado/enunciado_v1.1.txt#L68) só exige níveis com estado publicado) nem é justificada pelas capturas (os dois níveis capturados têm `kind: "normal"`), e não aparece na secção 11 nem em `docs/decisoes.md`.
      - A regra 1 da secção 7 ([`:333`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L333)) generaliza a retoma da ronda em memória após reconexão, mas `reentradas_basics.json` só testou escolha múltipla (nunca `energy_circuit`).
      - O resumo operacional da secção 11 omite regras definidas acima no próprio documento: descartar `circuit_state` sem interpretar (linhas 44 e 249), recurso HTTP de `.../results` para `GET /api/sessions/{code}` (linha 128), fallback `title → name → id` (linha 27) e leitura de `msg`/`message` em `error` (linha 377).
    - **Verificação:** [`niveis.json:25`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/niveis.json#L25), [`reentradas_basics.json`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/reentradas_basics.json) (nível `basics`, sem circuitos) e leitura integral da secção 11 ([`docs/protocolo.md:398-426`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L398-L426)).
    - **Cenário concreto de falha:** Se o docente publicar um nível de avaliação com `kind: "boss"`, a aplicação esconde-o sem justificação no enunciado; ou a implementação guiada pela secção 11 esquece o recurso HTTP de resultados ou o descarte de `circuit_state`.
    - **Correção proposta:** Registar a decisão sobre `kind != "boss"` (ou filtrar apenas `status == "published"` como pede o enunciado), ressalvar na secção 7 que a reconexão em circuito não foi testada, e completar a secção 11 com `circuit_state`, recurso HTTP de resultados, nome dos níveis e `error` (`msg`/`message`).

---

## 5. Coerência entre documentos

**Confirmado coerente:** os pontos `200`/`180` pontos, `8 s` entre rondas, `12,5 Hz` (dentro da faixa `10–15 Hz`), `40` jogadores (`max_players`), arena quadrada, permanência de `hold_ms` sem acréscimos, recurso a `GET /api/sessions/{code}` quando `.../results` falha com 500 e `true_false` por decidir pela equipa (tratado por omissão como tipo desconhecido) estão coerentes entre os documentos que os referem.

### Achados

17. **[Médio]** [`README.md:56`](file:///Users/carlos/Projets/aperture-quiz/README.md#L56) e [`docs/decisoes.md:52`](file:///Users/carlos/Projets/aperture-quiz/docs/decisoes.md#L52)
    - **O que está errado:** Ambos fixam o número exato «22 diferenças face ao enunciado», que hoje inclui entradas que não são diferenças (achado 5) e omite diferenças reais (achados 4 e 6).
    - **Verificação:** Comparação com [`docs/protocolo.md:25-48`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L25-L48).
    - **Cenário concreto de falha:** Ao corrigir a tabela de `docs/protocolo.md`, a contagem em `README.md` e `docs/decisoes.md` fica desfasada.
    - **Correção proposta:** Atualizar o número depois de corrigir a secção 2 de `docs/protocolo.md` (ou evitar repetir a contagem fixa fora de `docs/protocolo.md`, usando p. ex. «as diferenças face ao enunciado»).

18. **[Médio]** [`docs/decisoes.md:32`](file:///Users/carlos/Projets/aperture-quiz/docs/decisoes.md#L32)
    - **O que está errado:** A decisão 20 justifica a escolha dizendo que «o servidor aceitou a ativação com `hold_ms` mais 150 ms», repetindo a imprecisão da secção 8 de `docs/protocolo.md` (achado 2).
    - **Verificação:** Em [`partida_sensors.json`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/partida_sensors.json) e [`circuito_sensors.json`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/circuito_sensors.json), devido à cadência de 80 ms, a permanência efetiva observada foi de 15 ciclos = `1200 ms` (`hold_ms + 200 ms`), e o valor `150 ms` não aparece nas capturas.
    - **Cenário concreto de falha:** Registo de decisões entregue ao docente afirma um tempo medido que não coincide com os registos em `docs/capturas/`.
    - **Correção proposta:** Ajustar para «o servidor aceitou a ativação com ~1,2 s (`hold_ms` de 1 s mais margem de ~200 ms à cadência de 80 ms)».

19. **[Baixo]** [`CLAUDE.md:63-64`](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L63-L64), [`AGENTS.md:41`](file:///Users/carlos/Projets/aperture-quiz/AGENTS.md#L41) e [`docs/plano.md:36`](file:///Users/carlos/Projets/aperture-quiz/docs/plano.md#L36)
    - **O que está errado:** Três pequenos desalinhamentos face a `docs/protocolo.md`:
      1. [`CLAUDE.md:63`](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L63) e [`docs/plano.md:36`](file:///Users/carlos/Projets/aperture-quiz/docs/plano.md#L36) dizem que `lobby` chega «a meio do jogo», omitindo que também é difundido após `game_over` ([`docs/protocolo.md:187`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L187)).
      2. [`CLAUDE.md:64`](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L64) e [`AGENTS.md:41`](file:///Users/carlos/Projets/aperture-quiz/AGENTS.md#L41) afirmam sem exceção que mensagens `error` aparecem sem fechar a ligação nem bloquear a interface, ao passo que [`docs/protocolo.md:391`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L391) define que `error` com `room full` antes de `state` volta ao início (e fecha/descarta a tentativa de ligação).
      3. A regra `kind != "boss"` de [`docs/protocolo.md:73`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L73) não consta de `CLAUDE.md`, `AGENTS.md`, `docs/plano.md` nem `docs/decisoes.md`.
    - **Verificação:** Leitura cruzada de [`docs/protocolo.md:73,187,391`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L73), [`CLAUDE.md:63-64`](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L63-L64), [`AGENTS.md:41`](file:///Users/carlos/Projets/aperture-quiz/AGENTS.md#L41) e [`docs/plano.md:36`](file:///Users/carlos/Projets/aperture-quiz/docs/plano.md#L36).
    - **Cenário concreto de falha:** Um revisor que aplique `AGENTS.md:41` à letra assinalará como erro o regresso ao início em `room full`, ou o código de `E4` só protegerá contra `lobby` durante o jogo e esquecerá o ecrã de pódio.
    - **Correção proposta:** Acrescentar «ou após `game_over`» em `CLAUDE.md:63` e `docs/plano.md:36`, ressalvar em `CLAUDE.md:64` e `AGENTS.md:41` a exceção dos erros de entrada antes de `state` (`room full`), e alinhar a decisão sobre `kind != "boss"`.

---

## 6. Língua

O português de Portugal é respeitado em todos os documentos (sem brasileirismos detetados). Há apenas passagens pontuais ambíguas ou opacas para quem não participou na sessão.

### Achados

20. **[Baixo]** [`docs/protocolo.md:241`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L241), [`:297`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L297), [`:370`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L370), [`:378`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L378) e [`:395`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L395)
    - **O que está errado:** Cinco formulações ambíguas para quem lê o documento sem contexto prévio:
      - [`:241`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L241): «`total` passou de 2 para 3 quando um jogador entrou a meio da ronda» sugere que `total` mudou entre dois `answer_count` dentro da mesma ronda, quando em [`reentradas_basics.json:103-118`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/reentradas_basics.json#L103-L118) a jogadora entrou antes da primeira resposta da ronda 2 (era `2` nas rondas anteriores e veio logo `3` na ronda 2).
      - [`:297`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L297): «O único exemplo real» pode confundir quem abre [`circuito_sensors.json:222,298,300`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/circuito_sensors.json#L222), onde existem **três** eventos `error`, todos com a mesma mensagem `round expired`.
      - [`:370`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L370) e [`:380`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L380): «Tabuleiro de 9 por 5,2» não indica se são unidades de cena 3D ou proporção largura:altura.
      - [`:378`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L378): «Procura `doc.title` e `name`» não esclarece o que é `doc` a quem não leu o código do cliente web.
      - [`:395`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md#L395): «com a mensagem "Sessão expirada" quando a sala existia antes» não explica o critério observável pela aplicação (i.e., quando já tinha estado ligada à sala e esta desaparece ao reconectar).
    - **Verificação:** Leitura de [`docs/protocolo.md`](file:///Users/carlos/Projets/aperture-quiz/docs/protocolo.md) cruzada com [`reentradas_basics.json:103-118`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/reentradas_basics.json#L103-L118) e [`circuito_sensors.json:222,298,300`](file:///Users/carlos/Projets/aperture-quiz/docs/capturas/circuito_sensors.json#L222).
    - **Cenário concreto de falha:** Um colega de grupo ou o docente interpreta mal o que foi efetivamente observado ou não percebe o critério de UI para distinguir «Sala inexistente» de «Sessão expirada».
    - **Correção proposta:** Precisar respetivamente: «na ronda 2, após uma jogadora entrar antes da primeira resposta, `total` veio a 3 (em vez de 2)»; «a única mensagem de erro observada (três ocorrências em `circuito_sensors.json`)»; «tabuleiro retangular de proporção 9 por 5,2»; «procura um campo aninhado `doc.title` ou `name`»; e «quando a aplicação já tinha estado ligada a essa sala».

---

## Resumo por gravidade

- **Crítico:** 0
- **Alto:** 5 (achados 4, 8, 9, 14, 15)
- **Médio:** 9 (achados 1, 2, 5, 6, 10, 11, 16, 17, 18)
- **Baixo:** 6 (achados 3, 7, 12, 13, 19, 20)
- **Total:** 20 achados
