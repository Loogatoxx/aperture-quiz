**O achado do código reutilizado está parcialmente resolvido.** A entrada pelo formulário já verifica a validade da sala. A religação automática conserva o papel de criador sem repetir essa verificação.

| Gravidade | Ficheiro:linha | Cenário de falha e correção proposta |
|---|---|---|
| Médio | [Redutor.kt:636](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/jogo/Redutor.kt:636) | O telemóvel perde a ligação no lobby e fica suspenso. Quando retoma, as duas horas já passaram e o código pertence a outro lobby. A religação conserva `sessao.criador` e volta a disponibilizar «Começar Jogo». Revalidar a sala criada antes de repor esse papel no lobby. |
| Médio | [Redutor.kt:618](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/jogo/Redutor.kt:618) · [SalaCriada.kt:62](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/jogo/SalaCriada.kt:62) | Ao religar, o primeiro pedido HTTP confirma `TERMINADA`. Se o pedido seguinte, da classificação, falhar por falta de rede, o redutor volta ao início com `LigacaoPerdida`. A aplicação conserva a sala e pode mudar para «Tenho um código». Registar o fim logo na primeira confirmação e testar esta sequência. Esgotar as tentativas sem confirmação de fim deve continuar a preservar a sala. |
| Baixo | [SalaCriada.kt:28](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/jogo/SalaCriada.kt:28) · [JogoViewModel.kt:319](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/ui/JogoViewModel.kt:319) | Uma sala criada às 10h ainda é reconhecida após 2h10 reais se o relógio tiver recuado uma hora. O teste de recuo só cobre uma leitura anterior às 10h. Além disso, o prazo começa quando o coletor trata a resposta. Medir a duração com `elapsedRealtime()`, desde o pedido de criação, e invalidar a referência se mudar o arranque do aparelho. |
| Baixo | [SalaCriada.kt:39](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/jogo/SalaCriada.kt:39) | O comentário apresenta `salaCriadaDeixada` como uma sala à qual se pode voltar. Num 404, a propriedade ainda devolve o código, como o próprio teste confirma. O coletor descarta-o corretamente depois de atualizar a lembrança. Documentar que o código devolvido é um candidato que precisa dessa validação. |
| Baixo | [README.md:32](/Users/carlos/Projets/aperture-quiz/README.md:32) · [JogoViewModel.kt:330](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/ui/JogoViewModel.kt:330) | Se o WebSocket falhar após a primeira criação e o Android fechar depois a aplicação no ecrã inicial, o código é restaurado, mas o nome pode estar vazio e o aviso de reabertura não aparece. Limitar a promessa de recuperação do nome, código e aviso ao caso em que o jogador já estava dentro da sala. |

**Restantes verificações.** `codigoEmCausa` usa o estado anterior e identifica a sala mesmo quando o pódio HTTP chega sem `sala`. O pódio, o 404 e o fecho 4004 esquecem a sala certa. Sala cheia, falha de rede e `Sair` preservam-na. A criação escreve logo o código e limpa o campo de criação. A ordem no coletor impede a mudança de modo após o pódio, um 404 ou a saída de quem apenas entrou com código. No `SavedStateHandle`, atribuir `null` basta para este leitor, embora a chave possa continuar presente. O `Long` guardado é restaurável por `get<Long>`.

**Conformidade e interface.** A decisão de dispensar a comparação do nome é defensável. A secção 5 exige criação na própria aplicação e não define o nome como prova de identidade. Não identifiquei outra regra afetada. Os textos de `strings.xml` são coerentes com essa leitura. Na contagem, `maxLines = 1` resolve a quebra e a semântica vazia aplica-se só enquanto não há texto. O ajuste tem um mínimo de `10.sp`. A revisão estática não confirma a altura ao píxel em todas as escalas nem a leitura no TalkBack.

Os dez testes novos exercitam o redutor. Faltam sobretudo os dois percursos de religação classificados como médios. A reposição do `SavedStateHandle` ficou coberta pelo ensaio no Honor comunicado pelo Claude. Não repeti a execução.

| Achado anterior | Veredicto |
|---|---|
| Código reutilizado | **Parcialmente resolvido** |
| Outro jogador no mesmo telemóvel | **Encerrado** pela decisão 57, sem violação demonstrada |
| Criação seguida de falha no WebSocket | **Resolvido** |
| Reentrada apagava o código de criação | **Resolvido** |
| Contagem em duas linhas | **Resolvido** |
| README omitia «última sala criada» | **Resolvido** nas funcionalidades 2 e 5 |

**Resumo por gravidade — 0 críticos, 0 altos, 2 médios e 3 baixos.**