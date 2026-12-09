MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Verificação — correções à tua revisão das alterações saídas dos testes no telemóvel (etapa E8)

## Contexto

A tua revisão está em `historico-ia/bridges/codex/20261209-232420_rever_rever-e8-telemovel/resposta.md` (3 achados médios, 3 baixos). **As alterações continuam na pasta de trabalho, sem commit: `git diff` e `git status` mostram tudo** (há dois ficheiros novos: `jogo/SalaCriada.kt` e `SalaCriadaTest.kt`).

O que foi feito com cada achado:

| Achado | O que se fez | Onde |
|---|---|---|
| Médio — código reutilizado | A lembrança passou a ser `SalaCriada(codigo, criadaEmMs)`: vale duas horas (`VALIDADE_DA_SALA_CRIADA_MS`, a validade de uma sala no servidor) e apaga-se quando o servidor dá essa sala por terminada (pódio), inexistente ou expirada (`depoisDe`) | `jogo/SalaCriada.kt`, `ui/JogoViewModel.kt` |
| Médio — outro jogador no mesmo telemóvel | **Não seguido, de propósito** (decisão n.º 57): quem cria a sala é a aplicação, não o nome; comparar nomes tirava o botão a quem corrigisse o seu ao reentrar. Diz se vês nisto uma violação do enunciado, e não só uma leitura mais estrita | `docs/decisoes.md` |
| Médio — criação seguida de falha no WebSocket | O código da sala fica escrito no campo e guardado logo que o servidor a cria (`Passagem.salaAcabadaDeCriar`); ao deixar a sala criada sem o jogo ter acabado, o ecrã inicial passa para «Tenho um código» (`Passagem.salaCriadaDeixada`) | `jogo/SalaCriada.kt`, `ui/JogoViewModel.kt` |
| Baixo — a reentrada apagava o código de criação | O campo só se limpa em `salaAcabadaDeCriar` | `ui/JogoViewModel.kt` |
| Baixo — contagem em duas linhas | A linha tem `maxLines = 1` e `autoSize` (encolhe até caber), e existe desde o início da ronda | `ui/ecras/EcrasDeRonda.kt` |
| Baixo — README sem «última sala criada» | Acrescentado | `README.md`, `docs/decisoes.md` (n.º 57 reescrita) |
| Testes | `SalaCriadaTest.kt` (10 testes que seguem o jogo mudança a mudança, com o redutor verdadeiro). Um teste com `SavedStateHandle` restaurado num ViewModel novo não se fez: o ViewModel depende de classes do Android e o projeto não tem testes instrumentados; a ligação ao `SavedStateHandle` são as três linhas de `salaCriada` e foi verificada no telemóvel (`am kill`) | `app/src/test/.../jogo/SalaCriadaTest.kt` |

Verificado pelo Claude: 287 testes a passar, lint sem erros, 10 mutações de `SalaCriada.kt` apanhadas. No telemóvel (Honor): sala criada com o WebSocket recusado → ecrã inicial em «Tenho um código» com o código → entrar → «Começar Jogo»; sair do lobby e reentrar → «Começar Jogo»; processo morto no lobby → reabrir → reentrar → «Começar Jogo»; botão de sair na mesma posição com e sem contagem.

## Três tarefas distintas

**1. Erros nas correções.** Lê `jogo/SalaCriada.kt` e o que mudou em `ui/JogoViewModel.kt` e `ui/ecras/EcrasDeRonda.kt`.
- `depoisDe`: percorre as transições reais do redutor (`jogo/Redutor.kt`). Há algum caminho em que a sala lembrada devia ser esquecida e não é, ou é esquecida sem dever (por exemplo: sala cheia, falha de rede, `Sair`, religação esgotada, pódio recuperado por HTTP)? `codigoEmCausa` está certo em todos os estados?
- `salaAcabadaDeCriar` e `salaCriadaDeixada`: dão o código certo em todos os casos, e só neles? A mudança para «Tenho um código» pode acontecer quando não devia (depois do pódio, a quem só entrou com um código, quando a sala acabou de ser esquecida)?
- No coletor de `motor.passagens`, a ordem das três coisas (limpar o código de criação e escrever o código da sala; atualizar a lembrança; mudar o modo) está certa? `guardado[chave] = null` é a forma certa de apagar no `SavedStateHandle`? Ler `guardado.get<Long>` devolve o valor guardado depois de o processo ser recriado?
- `eEsta`: a validade por relógio do telemóvel (`System.currentTimeMillis()`) tem algum problema que valha a pena tratar?
- `Text` com `autoSize` e `maxLines = 1` na contagem: algum problema com o texto vazio, com a altura da linha ou com o leitor de ecrã?
- Os testes novos verificam o que dizem? Falta algum caso importante?

**2. Conformidade com o enunciado** (`CLAUDE.md`, secção 5): o comportamento final respeita «o botão "Começar Jogo" só aparece a quem criou a sala na própria aplicação»? A decisão de não comparar o nome é defensável à luz do enunciado? Alguma outra regra da secção 5 afetada?

**3. Coerência entre documentos e código**: `docs/decisoes.md` n.º 57, `README.md` (funcionalidades 2 e 5), os comentários de `jogo/SalaCriada.kt` e os textos de `strings.xml` dizem o que o código faz?

No fim, diz para cada um dos teus seis achados se o dás por resolvido.

## Formato da resposta

Cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, um cenário concreto e a correção proposta. Só o que verificaste no código. Termina com o resumo por gravidade.
