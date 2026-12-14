MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão: a meta acende-se só ao concluir, com animação

Revê, sem alterar ficheiros, a alteração por commitar em `app/src/main/java/pt/ipt/aperturequiz/ui/ecras/EcraCircuito.kt` (`git diff`). Contexto do simulador: `app/src/main/java/pt/ipt/aperturequiz/jogo/circuito/SimuladorDoCircuito.kt`.

Queixa do Carlos, vista no telemóvel: a meta (diafragma) «não teve animação» e «acendia-se cedo demais». Antes, a meta passava a aberta (ouro) logo que se tornava o alvo; e ao concluir não havia animação, porque o simulador para de publicar quadros quando o percurso fica concluído e a arena só se redesenhava a cada quadro.

Mudanças:
1. A meta fica fechada (estanho) até `percurso.concluido`, mesmo sendo o alvo; só então acende, com a mesma animação dos sóis generalizada em `acender(...)` e `ComoAcende` (a meta roda 60°, dura 950 ms e solta dois anéis). `Acendimentos` tem agora um lugar a mais, o último, para a meta.
2. Um `derivedStateOf` deteta a conclusão; um `LaunchedEffect` corre `withFrameMillis` durante o acender e escreve `relogioDoAcender`, que é lido dentro do desenho para o repetir.

Verifica: a animação corre mesmo sem quadros novos; o `derivedStateOf` com as chaves certas (ronda e desafio); nada se recompõe a cada imagem fora do desenho; o caso «Remover animações»; o caso de quem entra com o circuito já concluído (não deve animar); a fase `CircuitoConcluido` recusada pelo servidor; e se a semântica do enunciado/`CLAUDE.md` sobre o circuito se mantém (nada muda no que se envia). Responde em português de Portugal com uma tabela curta (gravidade, ponto, ficheiro e linha, correção) e o resumo por gravidade.
