MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão: pódio animado e planeta a rolar

Revê, sem alterar ficheiros, as alterações por commitar neste repositório (`git diff` e o ficheiro novo `app/src/main/java/pt/ipt/aperturequiz/ui/componentes/PodioAnimado.kt`). Aplicação Android em Kotlin + Jetpack Compose; regras do projeto em `CLAUDE.md`.

O que mudou:
1. **Planeta sem disco por baixo e a rolar** (`ui/componentes/Molduras.kt`: `planetaARolar`, `grausARolar`, `foraDoPlaneta`; usado em `ui/componentes/Controlos.kt`, no interruptor do som, e em `ui/componentes/Temporizador.kt`, na escala do tempo). Antes, um disco da cor do fundo escondia a linha por trás do planeta e via-se como uma mancha clara sobre o fundo em camadas. Agora as linhas são cortadas à volta do planeta (`clipPath` com `ClipOp.Difference`) e o planeta roda conforme a distância percorrida. O temporizador passou a atualizar a 30 Hz em vez de 10 Hz.
2. **Pódio animado** (`PodioAnimado.kt`, usado em `ui/ecras/EcrasDeSala.kt` no lugar da ilustração fixa `ilustracao_podio.png`, apagada): cinco imagens geradas (pedestais, disco e raios do sol, lua, planeta) e a estrela já existente. Os pedestais sobem, os astros aparecem a crescer, depois os raios rodam, a lua e o planeta flutuam e as estrelas cintilam. Com «Remover animações» (`LocalAnimacoesReduzidas`) fica tudo parado.

Procura sobretudo:
- erros de Compose: recomposições a cada quadro (os valores animados devem ser lidos só dentro do desenho), animações infinitas que continuam com a aplicação em segundo plano ou com o ecrã fora de vista, `remember` sem as chaves certas, o caso «Remover animações» ligado/desligado a meio;
- desempenho: o `clipPath` a cada quadro, o temporizador a 30 Hz durante uma ronda (custo de bateria; o resto do ecrã não deve refazer-se), imagens carregadas várias vezes;
- geometria: o sentido e a velocidade da rotação (rolar sem escorregar), o corte à volta do planeta, as posições relativas no pódio (nada sai do `Canvas`, os astros não tocam nos pedestais com a flutuação);
- acessibilidade: o pódio é decorativo (sem descrição), o comportamento com «Remover animações»;
- conformidade com `CLAUDE.md` (secção 7: gráficos são imagens geradas, o código só posiciona e anima; nada de brilhos, néon, gradientes).

Responde em português de Portugal com uma tabela: gravidade (crítico, alto, médio, baixo), ponto, ficheiro e linha, e a correção proposta. Termina com o resumo por gravidade.
