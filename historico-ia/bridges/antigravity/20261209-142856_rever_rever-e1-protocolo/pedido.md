MODO REVISÃO (Antigravity, chamado pelo Claude através de scripts/agy_bridge.sh).
Não alteras NADA: não cries, não edites e não apagues ficheiros. Lê primeiro AGENTS.md e depois só os ficheiros
indicados no pedido. Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um
cenário concreto de falha e a correção proposta. Só assinalas o que verificaste. Responde em português de Portugal.

# Revisão de coerência — `docs/protocolo.md` contra as capturas, o enunciado e os outros documentos

## Contexto

A etapa E1 do plano mediu o comportamento real do servidor do docente. O Claude gravou cinco capturas (`docs/capturas/*.json`) e escreveu a partir delas `docs/protocolo.md`, que passa a ser a referência para a rede e os modelos de dados da aplicação. Atualizou também `CLAUDE.md` (secção 5), `AGENTS.md`, `README.md`, `docs/plano.md` e `docs/decisoes.md`. Quem escreveu não pode ser quem revê: preciso que confirmes, de forma independente, que o documento diz exatamente o que as capturas mostram.

## Ficheiros

- `docs/protocolo.md` (o documento a rever)
- `docs/capturas/niveis.json`, `partida_basics.json`, `partida_sensors.json`, `reentradas_basics.json`, `circuito_sensors.json` (a fonte de verdade; cada evento tem `ms`, `quem`, `tipo` e, nas mensagens, `mensagem`)
- `docs/enunciado/enunciado_v1.1.txt` (o enunciado do docente; ficheiro local)
- `CLAUDE.md` secção 5, `AGENTS.md`, `README.md`, `docs/plano.md`, `docs/decisoes.md`

Nas capturas, as linhas com `"tipo": "omitidas"` resumem sequências de `progress` e `circuit_state` em que só mudavam as coordenadas; não são mensagens do servidor.

## Tarefas

1. **Exemplos e números.** Cada exemplo JSON de `docs/protocolo.md` (secções 4 e 5) tem de existir numa captura, igual. Cada número (tempos da secção 6, pontuações da secção 8, intervalos, contagens como «quatro partidas» e «doze rondas») tem de se confirmar nas capturas. Lista, com a linha do documento, tudo o que não conseguires confirmar ou que esteja diferente.

2. **Tabela de diferenças (secção 2).** Lê as secções 4 a 8 do enunciado. Para cada afirmação do enunciado sobre o protocolo que as capturas contradigam, confirma que está na tabela. Aponta as que faltam. Aponta também as linhas da tabela que digam que há uma diferença onde não há, ou que descrevam mal o enunciado ou o servidor.

3. **O que se afirma sem prova.** Procura em todo o documento frases apresentadas como observadas que as capturas não sustentam (por exemplo, generalizações a partir de um só caso). A secção 10 é assumidamente não observada; aí procura só contradições com o enunciado.

4. **Regras para a aplicação (secções 7, 8 e 11).** Alguma regra contradiz o enunciado sem que as capturas o justifiquem? Falta alguma regra que as capturas tornem necessária?

5. **Coerência entre documentos.** `CLAUDE.md` (secção 5), `AGENTS.md`, `README.md`, `docs/plano.md` e `docs/decisoes.md` dizem o mesmo que `docs/protocolo.md`? Confere os números que se repetem (22 diferenças, 200 e 180 pontos, 8 segundos, 12,5 Hz, 40 jogadores) e as decisões (arena quadrada, permanência sem acréscimos, recurso quando `results` falha, `true_false` por decidir).

6. **Língua.** Português de Portugal; frases ambíguas ou difíceis de seguir por quem não esteve na sessão.

## Formato da resposta

Cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, o que está errado, como o verificaste (que captura, que evento) e a correção proposta. Só o que verificaste. Se uma tarefa não tiver achados, diz isso numa linha. Termina com o resumo por gravidade.
