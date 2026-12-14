MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão (segunda ronda): correções aos achados da revisão anterior

Na ronda anterior (`historico-ia/bridges/codex/20261214-150400_rever_rever-design-sem-scroll/resposta.md`) apontaste 1 alto, 2 médios e 5 baixos. Lê o diff por commitar (`git diff`) e confere as correções:

1. **Alto (toque que acaba durante a transição).** `Evento.EscolherOpcao` leva agora `indiceDaRonda`, e o redutor ignora a escolha se não for a da ronda atual (`jogo/Redutor.kt`, `jogo/Eventos.kt`; asserção nova em `PartidasReaisTest`). Em `AppJogo.kt`, todas as ações passadas aos ecrãs só seguem se o ecrã ainda for o que está em vigor no momento da ação (`seEmVigor`, lendo `estado` nesse instante).
2. **Médio (opções invisíveis mas tocáveis).** As opções de resposta deixaram de ser animadas.
3. **Médio («Remover animações» lido uma vez).** Volta a ser lido em `ON_RESUME` (`Animacoes.kt`).
4. **Baixo (primeiro desenho sem quadro).** `Acendimentos.desenhou()` só conta com um quadro verdadeiro.
5. **Baixo (`Spacer` e `spacedBy`).** Não mudou: o custo é um intervalo de 16 dp, só quando o ecrã fica a menos de 16 dp de caber; preferiu-se a simplicidade.
6. **Baixo (explicação do som).** Dica do Material 3 (`TooltipBox`) ao ligar o som e com toque longo.
7. **Baixo (sóis só diferentes na cor).** Opção escolhida: tem também o fundo cheio e o estado lido pelo leitor de ecrã; níveis: letra mais carregada. Não mudou mais nada.
8. **Baixo (anel desenhado em código).** O anel do acender é agora a imagem `anel.png` já carregada.

Diz, para cada um, se ficou resolvido, e se as correções criaram algum problema novo (por exemplo: `seEmVigor` a bloquear uma ação legítima, como sair a meio de uma ronda, ou a dica do som a aparecer sem querer). Lista curta, com ficheiro e linha, por gravidade. Responde em português de Portugal. Não alteres ficheiros.
