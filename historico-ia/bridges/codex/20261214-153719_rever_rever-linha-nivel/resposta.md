A correção resolve o problema da linha «Nível». A revisão foi estática, sem ensaio num telemóvel com letra ampliada ou TalkBack.

| Gravidade | Ponto | Ficheiro e linha | Correção |
|---|---|---|---|
| — | `width(IntrinsicSize.Max)` fixa a largura de «Nível» antes de o `fillMaxWidth()` interno ser aplicado. Assim, o cabeçalho preenche apenas a largura da palavra. | [EcraInicial.kt:284](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/ui/ecras/EcraInicial.kt:284), [Molduras.kt:325](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/ui/componentes/Molduras.kt:325) | Nenhuma necessária. |
| — | Com letra grande, a `Row` mede primeiro «Nível». Depois dos 12 dp de intervalo, o aviso recebe a largura restante por `weight(1f)` e pode ocupar várias linhas. `TextAlign.End` apenas alinha o texto. | [EcraInicial.kt:283](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/ui/ecras/EcraInicial.kt:283) | Nenhuma necessária. |
| — | «Nível» mantém a semântica de título (`heading()`), e o aviso continua acessível ao leitor de ecrã como texto separado. | [Molduras.kt:325](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/ui/componentes/Molduras.kt:325), [EcraInicial.kt:285](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/ui/ecras/EcraInicial.kt:285) | Nenhuma necessária. |

Nos dois ficheiros indicados, não encontrei outra ocorrência confirmada de um filho com `fillMaxWidth()` a retirar espaço a outro elemento da mesma `Row`.

**Resumo por gravidade** — Crítico 0 · Alto 0 · Médio 0 · Baixo 0.