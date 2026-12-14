MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão curta: linha «Nível» do ecrã inicial

Revê, sem alterar ficheiros, a alteração por commitar em `app/src/main/java/pt/ipt/aperturequiz/ui/ecras/EcraInicial.kt` (`git diff`), na função `CriarSala`.

Problema que corrige (visto no telemóvel): numa `Row`, o `Cabecalho` (`ui/componentes/Molduras.kt`, faz `modifier.fillMaxWidth()`) ocupava a largura toda e o aviso «As salas criadas aqui são de teste.» ficava com zero de largura: uma letra por linha, ecrã enorme a deslocar. Correção: `Cabecalho(..., modifier = Modifier.width(IntrinsicSize.Max))` e o aviso com `Modifier.weight(1f)` e `textAlign = TextAlign.End`.

Verifica se a correção é certa em Compose (ordem dos modificadores com o `fillMaxWidth()` interno, medição intrínseca), o caso de letra do sistema muito grande (o aviso deve partir em linhas sem esmagar «Nível»), leitores de ecrã, e se há outros sítios no código com o mesmo padrão (`Cabecalho` ou outro componente com `fillMaxWidth()` dentro de uma `Row` ao lado de outro elemento). Responde em português de Portugal com uma tabela curta (gravidade, ponto, ficheiro e linha, correção) e o resumo por gravidade.
