MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão, segunda ronda: pódio animado e planeta a rolar

Na primeira ronda (`historico-ia/bridges/codex/*rever-podio-planeta/resposta.md`) apontaste três problemas médios e dois baixos. Foram corrigidos nas alterações por commitar (`git diff`, e o ficheiro novo `app/src/main/java/pt/ipt/aperturequiz/ui/componentes/PodioAnimado.kt`):
- lua, planeta e sol afastados dos pedestais (sol mais pequeno e mais alto);
- `clipToBounds()` no `Canvas` do pódio;
- o temporizador lê `LocalAnimacoesReduzidas`: sem rotação e a 10 Hz nesse modo;
- as animações infinitas do pódio só existem com movimento;
- o `Path` do corte é guardado com `remember` e refeito a cada quadro.
Mudou também `grausARolar` (`Molduras.kt`): o percurso inteiro dá agora um número inteiro de voltas, para o planeta parar direito nas pontas.

Verifica, sem alterar ficheiros, se cada correção está certa e completa e se introduziu problemas novos (Compose, geometria com o ressalto da entrada a cerca de 1,15 vezes, troca de «Remover animações» a meio, sentido da rotação). Responde em português de Portugal com uma tabela curta (gravidade, ponto, ficheiro e linha, correção) e o resumo por gravidade.
