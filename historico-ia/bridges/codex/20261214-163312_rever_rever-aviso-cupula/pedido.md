MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão curta: aviso dos toques dentro da aplicação

Revê, sem alterar ficheiros, a alteração por commitar em `app/src/main/java/pt/ipt/aperturequiz/ui/ecras/CupulaDoObservatorio.kt` (`git diff`).

Visto no telemóvel (Honor, MagicOS): o `Toast` «Falta 1 toque» ficava à vista por cima do cartão da cúpula, mesmo com `cancel()`. Troquei o `Toast` por um aviso desenhado pela aplicação (`AvisoDosToques`, uma `Moldura` em baixo, com região de anúncio para o TalkBack), que desaparece 1,5 s depois do último toque (`LaunchedEffect(toqueDoAviso)`) e no instante em que a cúpula abre. As estrelas cadentes ficaram maiores e são 18 em vez de 14.

Verifica: o `LaunchedEffect` com a chave `toqueDoAviso` (reinicia a cada toque? o aviso some se o jogador parar?), o aviso a bloquear toques no que está por baixo (o observatório e o botão «Entrar na sala»), o estado ao sair e voltar ao ecrã inicial, rotação, e acessibilidade. Responde em português de Portugal com uma tabela curta (gravidade, ponto, ficheiro e linha, correção) e o resumo por gravidade.
