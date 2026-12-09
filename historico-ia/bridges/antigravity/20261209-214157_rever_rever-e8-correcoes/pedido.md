MODO REVISÃO (Antigravity, chamado pelo Claude através de scripts/agy_bridge.sh).
Não alteras NADA: não cries, não edites e não apagues ficheiros. Lê primeiro AGENTS.md e depois só os ficheiros
indicados no pedido. Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um
cenário concreto de falha e a correção proposta. Só assinalas o que verificaste. Responde em português de Portugal.

# Verificação — correções da revisão global (etapa E8)

## Contexto

A tua revisão global está em `historico-ia/bridges/antigravity/20261209-211535_rever_rever-e8-conformidade-global/resposta.md` (8 achados médios, 5 baixos). Foram todos tratados. Esta verificação é sobre as correções: estão certas, estão completas e não estragaram nada? Continua a não haver telemóvel ligado. **Não alteres ficheiros.**

O que mudou (pasta de trabalho, ainda sem commit; `git diff` mostra tudo):

| Achado | Correção | Onde |
|---|---|---|
| 1. Ecrã dividido e eixos do sensor | `resizeableActivity="false"`; as leituras passam para os eixos do ecrã conforme a rotação | `AndroidManifest.xml`, `jogo/circuito/Inclinacao.kt` (`comOsEixosDoEcra`), `AcelerometroDoTelemovel.kt`, `EixosDoEcraTest.kt` |
| 2. Religação depois de o jogo acabar | Antes de cada tentativa vê-se a sala por HTTP; terminada → classificação por HTTP, sem `join`; 404 → sessão expirada; falha → tentativa perdida. A resposta leva o número da tentativa, para pôr de parte a de uma tentativa antiga | `jogo/Redutor.kt` (`HoraDeReligar`, `SalaVerificada`, `salaVistaAoReligar`), `jogo/Eventos.kt`, `jogo/MotorJogo.kt`, testes em `RedutorTest.kt`, `PartidasReaisTest.kt` |
| 3. `error` em resposta a `circuit_result` | `CircuitoConcluido.recusada`; `round expired` recusa, `already answered` confirma; sem reenvio; o resultado e o ecrã deixam de dizer «concluído» | `jogo/Estados.kt`, `jogo/Redutor.kt` (`erroDoServidor`, `desfecho`, `porConfirmar`), `ui/ecras/EcraCircuito.kt` |
| 4. Rajada de avisos | Um aviso igual ao que está à vista não se repete; um novo toma o lugar do anterior | `ui/AppJogo.kt` |
| 5. Letra grande e nomes compridos | Código da sala com `autoSize`; «(tu)» separado do nome; botão do aviso por baixo do texto; pontos numa linha e nome em duas; metades do seletor com a mesma altura; pré-visualizações a 200 % | `ui/ecras/EcrasDeSala.kt`, `ui/ecras/EcraInicial.kt`, `ui/componentes/Classificacao.kt`, `app/src/debug/.../Previsoes.kt` |
| 6. Lobby cheio e saída do criador | «Começar Jogo» antes da lista; quem criou a sala confirma antes de sair do lobby | `ui/ecras/EcrasDeSala.kt`, `ui/AppJogo.kt`, `strings.xml` |
| 7. Morte do processo | `SavedStateHandle` guarda nome, código e «estava numa sala»; reabre com os campos preenchidos e o aviso `AplicacaoReaberta` | `ui/JogoViewModel.kt`, `MainActivity.kt`, `jogo/Estados.kt`, `ui/Textos.kt` |
| 9. Circuito a correr depois de se desistir de religar | `PararCircuito` ao desistir; `MetaConcluida` ignorada nesse estado | `jogo/Redutor.kt` |
| 10. Código de criação no campo | Limpo logo que o servidor cria a sala | `ui/JogoViewModel.kt` |
| 11. Erro sem texto | Frases sem os dois pontos pendurados | `ui/Textos.kt`, `strings.xml` |
| 12. Cliente HTTP e saída durante a religação | Sair é sempre `FecharLigacao` (1000); em `onCleared` param-se as threads e as ligações paradas do cliente | `jogo/Redutor.kt`, `ui/JogoViewModel.kt` |
| 13. Lista de níveis | Volta a carregar-se quando se regressa com `NivelIndisponivel` | `ui/JogoViewModel.kt` |
| 8. Documentos e registo | Decisões 34 (revista) e 54 a 56; `docs/criterios.md`, `docs/plano.md`, `README.md`; o exportador deixou de reproduzir a linha da pasta de notas | `docs/`, `scripts/exportar_conversa.py`, `historico-ia/` |

## Três tarefas distintas

**1. Erros nas correções do jogo** (`jogo/Redutor.kt`, `jogo/Eventos.kt`, `jogo/MotorJogo.kt`, `jogo/Estados.kt`). Lê `salaVistaAoReligar` e tudo o que mudou na religação:
- Percorre as sequências: quebra → `HoraDeReligar` → verificação (sucesso / terminada / 404 / falha / sem resposta até ao prazo) → ligação nova (abre / falha / sem resposta) → `state`. Em alguma delas a aplicação fica presa (sem prazo a correr e sem tentativa agendada), gasta uma tentativa a mais, abre duas ligações, ou envia `join` a uma sala terminada?
- O prazo de entrada: o motor numera-o pela ligação em uso quando é agendado (`MotorJogo.kt`, `AgendarPrazoDeEntrada`). O prazo do passo HTTP dispara mesmo? E o da ligação nova? Há algum caso em que um prazo antigo dá por falhada a tentativa seguinte?
- Uma resposta HTTP atrasada (chega depois do prazo, ou depois de a ligação já ter aberto por outra via): é mesmo posta de parte em todos os casos?
- No lobby: o que acontece se a sala foi iniciada ou terminou enquanto a ligação estava caída?
- `Sair` a meio da religação com `FecharLigacao`: algum problema quando não há ligação, ou quando a ligação nova ainda está a abrir?
- O resultado do circuito recusado: algum caminho em que `recusada` e `confirmada` fiquem as duas verdadeiras, em que os pontos de `circuit_score` cheguem depois de uma recusa, ou em que o som/ecrã digam coisas contraditórias?
- Os testes novos verificam o que dizem? Falta algum caso importante?

**2. Erros nas correções da interface e do ViewModel.**
- `SavedStateHandle`: é escrito na thread principal? O que se guarda é mesmo restaurado só depois de o sistema matar o processo (e não quando o jogador fecha a aplicação)? O aviso `AplicacaoReaberta` pode aparecer indevidamente (por exemplo, depois de uma mudança de configuração, ou ao abrir a aplicação a partir dos recentes depois de a ter fechado)? O código de criação pode acabar guardado por algum caminho?
- `createSavedStateHandle()` dentro de `viewModelFactory { initializer { ... } }` na `MainActivity`: está certo?
- `comOsEixosDoEcra` e `Display.rotation`: os sinais estão certos para as quatro rotações (compara com a documentação do Android sobre o sistema de coordenadas dos sensores)? Ler `rotation` a cada leitura do sensor, noutra thread, é seguro e barato? O ecrã obtido do contexto da aplicação é o certo?
- Os avisos em `AppJogo.kt` (um `Job` por Snackbar dentro de `repeatOnLifecycle`): algum aviso que se perca, fique preso, ou apareça duas vezes?
- A confirmação de saída no lobby de quem criou a sala: o botão de voltar, o botão «Sair da sala» e o diálogo comportam-se bem se, com o diálogo aberto, o jogo começar ou a ligação cair?
- `Text(autoSize = ...)` no código da sala e as outras mudanças de layout: algum efeito indesejado com a letra normal?
- `cliente.dispatcher.executorService.shutdown()` e `connectionPool.evictAll()` em `onCleared`: impedem o fecho 1000 da ligação pedido imediatamente antes por `motor.encerrar()`?

**3. Coerência entre documentos e código.** `docs/decisoes.md` (n.os 34 e 54 a 56), `docs/criterios.md`, `docs/plano.md` e `README.md` dizem o que o código faz agora? Algum sítio que ainda descreva o comportamento antigo da religação (reentrar e só depois ver se o jogo acabou)?

No fim, diz para cada um dos 13 achados da revisão global se o dás por resolvido.

## Formato da resposta

Cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, um cenário concreto e a correção proposta. Só o que verificaste no código. Termina com o resumo por gravidade.
