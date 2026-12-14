MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão, segunda ronda: acender da meta

Na primeira ronda (`historico-ia/bridges/codex/*rever-meta-acender/resposta.md`) apontaste dois médios e um baixo em `app/src/main/java/pt/ipt/aperturequiz/ui/ecras/EcraCircuito.kt`. Correções por commitar (`git diff`): a arena recebe `recusado` e, com ele, a meta não acende (nem no desenho provisório); o relógio do acender corre enquanto `Acendimentos.aAcender(...)` disser que a meta está a meio (ou ainda por desenhar), com um limite de 3 s, em vez de uma duração fixa desde o arranque; quem entra com a meta já concluída não anima e o relógio para logo. Verifica, sem alterar ficheiros, se as correções estão certas e se criaram problemas novos. Responde em português de Portugal com uma tabela curta (gravidade, ponto, ficheiro e linha, correção) e o resumo por gravidade.
