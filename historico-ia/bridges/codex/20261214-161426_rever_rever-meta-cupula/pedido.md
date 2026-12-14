MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão: meta a cores e segredo do observatório

Revê, sem alterar ficheiros, as alterações por commitar (`git diff` e o ficheiro novo `app/src/main/java/pt/ipt/aperturequiz/ui/ecras/CupulaDoObservatorio.kt`). Aplicação Android Kotlin + Jetpack Compose; regras em `CLAUDE.md`.

1. **Meta a cores** (`ui/ecras/EcraCircuito.kt`, `ui/componentes/PecasDoCircuito.kt`): as imagens `meta_fechada.png` e `meta_aberta.png` passaram a ser a cores (estanho e ouro, como os sóis dos nós), desenhadas sem tinta. O anel vai agora até à borda da imagem: `ANEL_DA_META` passou de 0,839 a 0,99 para o círculo que conta para o jogo coincidir com a borda de fora do anel. Confirma que a geometria do jogo (onde a meta conta) não mudou, só o desenho.
2. **Segredo do observatório** (`CupulaDoObservatorio.kt`, `ui/ecras/EcraInicial.kt`, `IlustracaoFlexivel` em `ui/componentes/Base.kt`): sete toques seguidos (no máximo 1,2 s entre eles) na ilustração do observatório do ecrã inicial; a partir do terceiro, um `Toast` diz quantos faltam; ao sétimo, uma chuva de estrelas cadentes (imagem gerada `estrela_cadente.png`) cai por cima do ecrã durante cerca de 5 s, com um cartão de créditos em baixo. Com «Remover animações», só o cartão.

Procura: erros de Compose (estado, `remember` e chaves, `rememberUpdatedState`, `pointerInput(Unit)` com o lambda a mudar, recomposições a cada quadro), o cartão ou a chuva a bloquear toques no ecrã por baixo, o que acontece se o jogador sair do ecrã inicial (entrar numa sala) a meio da chuva, os `Toast` a acumular, rotação/recriação, acessibilidade (o toque escondido não deve aparecer ao TalkBack como botão; o cartão é anunciado), e conformidade com o `CLAUDE.md` (só permissão INTERNET, gráficos gerados, nada de brilhos ou néon, nada que mexa no jogo ou no servidor). Responde em português de Portugal com uma tabela (gravidade, ponto, ficheiro e linha, correção) e o resumo por gravidade.
