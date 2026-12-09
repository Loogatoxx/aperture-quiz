MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Segunda passagem — etapa E1 depois das correções

## Contexto

Na primeira passagem, o Codex reviu os scripts da etapa E1 (`historico-ia/bridges/codex/20261209-142854_rever_rever-e1-scripts/resposta.md`, 28 achados) e o Antigravity reviu `docs/protocolo.md` contra as capturas (`historico-ia/bridges/antigravity/20261209-142856_rever_rever-e1-protocolo/resposta.md`, 20 achados). O Claude corrigiu os dois conjuntos. Entretanto fez mais uma captura no servidor real (`docs/capturas/circuito_sensors_queda.json`), que mostrou um facto novo: quem perde a ligação e reentra com o mesmo nome volta com 0 pontos. Esse facto entrou no documento, nas regras e no servidor de ensaio.

Preciso de uma segunda passagem, independente, antes de fechar a etapa.

## Parte 1 — Scripts

Ficheiros: `scripts/capturar_protocolo.py`, `scripts/servidor_de_ensaio.py`, `scripts/exportar_conversa.py` (só a diferença face ao último commit: `git diff HEAD -- scripts/exportar_conversa.py`), `scripts/testes/testar_captura.py`, `scripts/testes/testar_exportador.py`.

1. Para cada um dos 28 achados da primeira passagem, diz se ficou resolvido, parcialmente resolvido ou por resolver, com `ficheiro:linha`. Não precisas de repetir o achado: basta o número de ordem em que aparece na resposta anterior e uma frase.
2. Procura regressões e problemas novos introduzidos pelas correções. Em especial:
   - o novo passo «cair» do circuito (`Passo.cair`, estratégia `queda`): ligações esquecidas, envios depois do fim da ronda, ciclos sem saída;
   - a finalização de `executar` (captura completa sempre escrita; cancelamento com Ctrl+C);
   - `pedir`: o fecho do transporte quando o pedido é cancelado ou passa do prazo;
   - o cenário `sondas`: algum pedido que altere estado numa sala não criada por esta execução;
   - `Gravador.limpar` com números;
   - no servidor de ensaio: a remoção do jogador ao sair, a expiração das salas e a difusão em paralelo;
   - no exportador: o reconhecimento do pedido de abertura pela estrutura do registo.
3. Os testes novos testam mesmo o que dizem? Há algum que possa falhar por tempos numa máquina lenta?

## Parte 2 — Documentos

Ficheiros: `docs/protocolo.md` (reescrito), as seis capturas em `docs/capturas/`, e `README.md`, `CLAUDE.md` (secções 4 e 5), `AGENTS.md`, `docs/plano.md`, `docs/decisoes.md`.

4. Confirma nas capturas as afirmações novas de `docs/protocolo.md`:
   - secção 2.2, linha «Perder a ligação», e secção 7: o jogador «Zé Teste» tinha 180 pontos, saiu, reentrou e aparece com 0 no `lobby` e no `state`; no fim da ronda tem 180 e não 360 (`circuito_sensors_queda.json`);
   - secção 2.1, linha 18, e secção 5.3.1: um `lobby` a meio da ronda já traz os pontos de quem acertou (`reentradas_basics.json`);
   - secção 5.3.6: `circuit_state` colado ao `round_start` de um segundo circuito e em duplicado depois de `circuit_result`;
   - secção 8: o primeiro `progress` depois de reentrar leva os dois nós já ativados e o `circuit_state` seguinte mostra-os aceites.
5. Para cada um dos 20 achados do Antigravity, diz se ficou resolvido. Basta o número e uma frase.
6. Procura contradições novas entre `docs/protocolo.md` e os outros documentos, e afirmações que as capturas não sustentem.

## Formato da resposta

Primeiro as duas tabelas de verificação dos achados anteriores (número, estado, uma frase). Depois os achados novos, cada um com gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, cenário concreto de falha e correção proposta. Só o que verificaste. Termina com o resumo por gravidade.
