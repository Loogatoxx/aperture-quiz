MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão: ecrãs sem deslocar, fundo em camadas, animações e sóis a cores

Lê o diff ainda por commitar (`git diff` e `git status --short`; ficheiros novos: `app/src/main/java/pt/ipt/aperturequiz/ui/componentes/Animacoes.kt`, `scripts/recortar_fundo_verde.py`, `app/src/main/res/drawable-nodpi/sol_aceso.png` e `sol_apagado.png`; saíram `no_aceso.png` e `no_apagado.png`). Lê também `CLAUDE.md` (secções 5 e 7).

O que mudou e porquê (pedido da equipa):
1. **Sem deslocar.** `ColunaDoEcra` (`ui/componentes/Base.kt`) passa a ter altura mínima igual à do ecrã dentro de uma coluna que se desloca, para os `weight` repartirem o espaço que sobra (com a altura máxima infinita, o Compose reparte até à altura mínima). As ilustrações passaram a `IlustracaoFlexivel`, que encolhe ou desaparece quando falta espaço. O interruptor de som foi para o lado do nome da aplicação, sem a explicação visível (fica para o leitor de ecrã).
2. **Camadas.** `FundoDaAplicacao` desenha a cor de base, o padrão de órbitas e uma grande rosa dos ventos, ambos na cor `tracoDoFundo`; a cada mudança de ecrã (`cena`) o padrão desliza e a rosa roda (paralaxe). Em `AppJogo.kt` os ecrãs mudam com `AnimatedContent` (chave por ecrã e por ronda), com uma película que bloqueia toques no ecrã que está de saída.
3. **Animações** (`Animacoes.kt`): entrada das opções e das linhas das listas, ressalto dos ícones de certo/errado e dos louros; respeitam «Remover animações» do Android (`ANIMATOR_DURATION_SCALE == 0`).
4. **Sóis a cores** gerados pelo Codex (fundo verde recortado por `scripts/recortar_fundo_verde.py`): `Astro` (opções e níveis) e os nós do circuito (`EcraCircuito.kt`, `solDoNo` e `Acendimentos`), com animação ao acender.

O que pedimos (lista curta, com ficheiro e linha, por gravidade):
1. Erros de Compose: o truque da altura mínima com `weight` funciona como descrito? `AnimatedContent` com `contentKey` atualiza o ecrã no sítio quando a chave não muda? O ecrã de saída pode ainda enviar eventos (sensor, toques, `LaunchedEffect`) que causem problemas no jogo?
2. Regras do `CLAUDE.md` que estas mudanças possam partir: contraste e cores do tema, «correção só em `round_end`», botões bloqueados após responder, nada de toques de direção no circuito, desempenho do circuito (o desenho corre a cada quadro).
3. `Acendimentos` e `solDoNo`: casos limite (ronda nova, nós já acesos ao entrar, animações desligadas).
4. Acessibilidade: o que se perdeu ao esconder a explicação do som e ao trocar a forma do astro aceso/apagado por uma diferença só de cor.

Responde em português de Portugal. Não alteres ficheiros.
