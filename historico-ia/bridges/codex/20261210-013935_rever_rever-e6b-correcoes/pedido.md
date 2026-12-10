MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Verificação — correções à tua revisão dos componentes e da letra (direção artística, segunda passagem)

## Contexto

A tua revisão está em `historico-ia/bridges/codex/20261210-012838_rever_rever-e6b-componentes/resposta.md` (3 achados médios, 5 baixos). Foram todos seguidos. **As alterações continuam na pasta de trabalho, sem commit: `git status` e `git diff` mostram tudo.**

| Achado | O que se fez | Onde |
|---|---|---|
| Médio — o pódio recuperado podia dar um lugar errado | A coroa de louros e o destaque da linha do jogador só aparecem quando a origem do pódio é `FIM_DO_JOGO` | `ui/ecras/EcrasDeSala.kt` (`EcraPodio`) |
| Médio — dois jogadores anunciados como «tu» | `List<String>.inequivoco(nome)`: o nome só conta se aparecer uma única vez. Usa-se na classificação, na lista de jogadores do lobby e da espera, e em `lugarDe` | `modelo/Modelos.kt`, `ui/componentes/Classificacao.kt`, `ui/ecras/EcrasDeSala.kt` (`Jogadores`), `ModelosTest.kt` |
| Médio — as opções perderam o papel de botão | `semantics { role = Role.Button; stateDescription ... }` na `Surface` | `ui/componentes/Controlos.kt` (`OpcaoDeResposta`) |
| Baixo — o temporizador acordava em segundo plano | O ciclo corre dentro de `repeatOnLifecycle(STARTED)`; os segundos são um `derivedStateOf`; a escala lê a hora na fase de desenho (`fracao: () -> Float`) | `ui/componentes/Temporizador.kt` |
| Baixo — diálogo: as duas respostas iguais | A resposta que não estraga nada é um `BotaoSecundario` (com contorno); a outra continua só texto | `ui/componentes/Molduras.kt` (`DialogoDeConfirmacao`) |
| Baixo — a lua e o sol sugeriam «tema», não «som» | `Interruptor(ligado, imagemDesligado, imagemLigado)`: nas pontas ficam os ícones de altifalante calado e a soar; `sol.png` e `lua.png` saíram dos recursos; o ícone solto à esquerda da linha «Som» saiu | `ui/componentes/Controlos.kt`, `ui/ecras/EcraInicial.kt` (`InterruptorDeSom`) |
| Baixo — zero com ponto na JetBrains Mono | `fontFeatureSettings = "zero"` (constante `ZERO_CORTADO`) no campo do código e no lobby | `ui/tema/Tipografia.kt`, `ui/ecras/EcraInicial.kt`, `ui/ecras/EcrasDeSala.kt` |
| Baixo — dimensões das imagens | Tabela com as dimensões reais; nota sobre as duas imagens geradas e não usadas | `docs/direcao-artistica.md`, `docs/decisoes.md` (n.º 58) |

Além disso: cada `Moldura` só abre a imagem do ornamento que usa.

Verificado pelo Claude: 291 testes a passar, lint sem erros. No telemóvel: o temporizador marcava 16 s, a aplicação esteve 9 s em segundo plano e ao voltar marcava 7 s; o diálogo, o interruptor e o zero cortado vistos em captura; o pódio de um jogo acabado anuncia «Ficaste em 1.º lugar.».

## Três tarefas distintas

**1. Erros nas correções.** Lê o que mudou desde a tua revisão.
- `Temporizador.kt`: `produceState` com `repeatOnLifecycle(Lifecycle.State.STARTED)` lá dentro está certo? O que acontece quando o prazo passa com a aplicação em segundo plano e ela volta depois? O `derivedStateOf` dentro de `remember(prazoMs, duracaoMs)` lê `agora` (um `State` criado fora): atualiza-se como deve? Ler `agora.value` dentro de `drawBehind` redesenha a escala a cada atualização?
- `inequivoco` e `lugarDe`: algum caso em que digam «és tu» sem se saber, ou em que deixem de o dizer quando se sabe? O que muda no fim de ronda (`EcraFimDeRonda` passa `estado.sala.sessao.nome` à classificação)?
- `OpcaoDeResposta`: o bloco `semantics` não apaga o que a `Surface` clicável já define (ação de clicar, estado inativo)?
- `Interruptor`: algum problema por receber identificadores de imagens como parâmetros (`ImageBitmap.imageResource` dentro do componente)?
- `Moldura`: as imagens condicionais (`if (ornamento == ...) imageResource(...) else null`) respeitam as regras do Compose para chamadas condicionais?
- `DialogoDeConfirmacao`: com `BotaoSecundario` e `TextButton` num `FlowRow`, a ordem de leitura e de foco é a esperada?

**2. Conformidade com o enunciado** (`CLAUDE.md`, secção 5): alguma regra afetada pelas correções?

**3. Coerência entre documentos e código:** `docs/decisoes.md` (n.º 58), `docs/direcao-artistica.md` (secção «Segunda passagem») e `README.md` dizem o que o código faz agora? Ficou alguma referência ao sol, à lua ou ao comportamento antigo dos nomes repetidos?

No fim, diz para cada um dos teus oito achados se o dás por resolvido.

## Formato da resposta

Cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, um cenário concreto e a correção proposta. Só o que verificaste no código. Termina com o resumo por gravidade.
