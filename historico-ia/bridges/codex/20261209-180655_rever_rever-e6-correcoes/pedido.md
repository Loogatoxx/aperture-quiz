MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Segunda verificação — correções da etapa E6

## Contexto

A tua revisão anterior da etapa E6 está em `historico-ia/bridges/codex/20261209-173757_rever_rever-e6-direcao-artistica/resposta.md` (1 achado alto, 5 médios, 5 baixos). Foram todos tratados. Esta verificação é sobre as correções: estão certas, estão completas e não estragaram nada? **Não alteres ficheiros.**

O que mudou desde essa revisão (pasta de trabalho, ainda sem commit):

| Achado | Correção | Onde |
|---|---|---|
| Alto: a arena não dizia a direção a quem usa leitor de ecrã | Dica por palavras («Nó 2: inclina para a frente e para a direita.», «Estás no nó 2: mantém a esfera aí.»), com folga de 10 graus e intervalos mínimos | `jogo/circuito/Dica.kt` (contas), `ui/ecras/EcraCircuito.kt` (`dicaDoCircuito`, `textoDaDica`, semântica do `Canvas`), `res/values/strings.xml`, `DicaTest.kt` |
| Médio: número do nó solto e visor cortado junto às paredes | Geometria nova do visor e do anel, margem de 6 %, etiqueta num canto escolhido e presa ao visor | `ui/ecras/GeometriaDoCircuito.kt`, `ui/ecras/EcraCircuito.kt` (`Arena`, `alvo`), `GeometriaDoCircuitoTest.kt` |
| Médio: contraste em cima das linhas dos fundos | Cores de traço próprias por tema, medidas em teste; base opaca por trás dos números | `ui/tema/Cores.kt` (`CoresDeDecoracao`), `ui/tema/Tema.kt`, `ui/componentes/Base.kt` (`FundoDaAplicacao`, `Mosaico`), `CoresTest.kt` |
| Médio: botão «Fechar» do aviso com 4,39:1 | Usa `onErrorContainer` | `ui/ecras/EcraInicial.kt` (`CartaoDeAviso`) |
| Médio: Snackbar tapada pelo teclado | `contentWindowInsets = WindowInsets.safeDrawing` no `Scaffold`, sem `imePadding()` | `ui/AppJogo.kt` |
| Médio: oito imagens abertas ao entrar na ronda | Abertas em segundo plano ao arrancar; peças reduzidas ao tamanho de desenho | `ui/componentes/PecasDoCircuito.kt`, `ui/AppJogo.kt`, `ui/ecras/EcrasDeRonda.kt`, `res/drawable-nodpi/` |
| Baixo: margem fixa no ícone | Margem dentro da imagem (432 px, símbolo a 50 %) | `res/drawable/ic_launcher_foreground.xml`, `res/drawable-nodpi/icone_app.png` |
| Baixo: ícone de criador em nomes repetidos | «Criaste esta sala.» uma vez, junto ao código | `ui/ecras/EcrasDeSala.kt` |
| Baixo: medição dos números e anel a 359,64° | `medidor` nas chaves; anel inteiro com `fracao >= 1` | `ui/ecras/EcraCircuito.kt` |
| Baixo: decisão 44 | Reescrita; decisões novas 47 a 50 | `docs/decisoes.md` |

Em anexo: seis imagens dos ecrãs depois das correções (pré-visualizações, sem telemóvel).

## Três tarefas distintas

**1. Erros no código novo.** Lê com atenção, linha a linha:
- `Dica.kt`: os oito rumos e os sinais (no ecrã o y cresce para baixo; «frente» é a borda de cima); a folga na passagem dos 180 graus; valores não finitos; o caso `nos` vazio.
- `dicaDoCircuito` em `EcraCircuito.kt`: `runningFold` + `distinctUntilChanged` + `collectLatest` com `delay`: há alguma sequência de quadros em que a dica fica presa num valor antigo, ou em que nunca chega a ser dita? As chaves de `remember` e de `LaunchedEffect` estão certas quando muda a ronda ou o desafio? Algum custo desnecessário a 60 quadros por segundo?
- A semântica do `Canvas` (`contentDescription` que muda + `liveRegion`): o TalkBack vai mesmo dizer cada mudança? Há forma melhor em Compose, sem API obsoleta?
- `GeometriaDoCircuito.kt`: a função de custo tem algum caso em que escolhe um canto pior do que outro disponível (experimenta dois ou três circuitos teus)? As constantes do visor e do anel batem com as medidas das imagens (`visor.png`: cantos a 0,824 de metade do lado; `anel.png`: círculo principal a 0,60 e marcas compridas até 0,793)?
- `Arena` e `alvo`: o cálculo de `espaco` e do visor aberto junto às paredes; a ordem de desenho; a etiqueta do alvo a acompanhar o visor; alocações por quadro.
- `PecasDoCircuito.kt` e `AppJogo.kt`: abrir recursos fora da thread principal é seguro? O que acontece se a ronda começar antes de as imagens chegarem? E numa mudança de tema com a aplicação aberta?
- `Mosaico` em `Base.kt`: o `ShaderBrush` com matriz local está certo? Problemas de igualdade ou de recomposição?
- `AppJogo.kt`: com `safeDrawing` nas margens do `Scaffold`, alguma margem fica contada duas vezes ou nenhuma?

**2. Conformidade com o enunciado** (`CLAUDE.md`, secção 5). A dica não pode ser um comando nem enviar nada ao servidor; o controlo continua a ser só o acelerómetro; a arena continua em `Canvas` com as coordenadas do servidor à escala; nenhuma permissão nova; textos em português de Portugal (confere os textos novos de `strings.xml`: naturais? claros para quem não vê o ecrã?).

**3. Coerência entre documentos e código.** `docs/decisoes.md` (n.os 44 a 50), `docs/direcao-artistica.md` (secção «O que ficou na etapa E6»), `docs/plano.md` (linha da E6) e `README.md` dizem o que o código faz? Algum número, nome de ficheiro ou de função que não bata certo? Algum comentário no código que tenha ficado desatualizado?

No fim, diz para cada um dos 11 achados da primeira revisão se o dás por resolvido.

## Formato da resposta

Cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, um cenário concreto e a correção proposta. Só o que verificaste. Termina com o resumo por gravidade.
