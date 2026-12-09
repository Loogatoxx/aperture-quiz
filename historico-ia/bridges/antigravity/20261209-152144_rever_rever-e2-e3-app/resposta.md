Revisão independente das etapas **E2** e **E3** (sem qualquer alteração a ficheiros). O código está globalmente muito limpo, bem estruturado para leitura por estudantes e muito alinhado com `CLAUDE.md` (secção 5) e `docs/protocolo.md`. Seguem os achados verificados por área.

---

### A. Conformidade com o enunciado e o protocolo real

No essencial está conforme: 100 % Kotlin + Jetpack Compose sem `WebView`, atividade bloqueada na vertical, tráfego sem cifra apenas para `quiz-arena.pmonteiro.ovh`, `Content-Type: application/json` exato em `GET` e `POST` (incluindo sem corpo), qualquer 2xx aceite, código na query string (`?code=`), fecho voluntário `1000`, `4004` e recusas HTTP distinguíveis, `ignoreUnknownKeys = true`, envelope sem `d`, `time_s` decimal, `true_false` não suportado, mensagens de cliente (`join`, `answer`, `progress`, `circuit_result`, `ping`) com os campos exatos do enunciado e rede assíncrona sem repetições automáticas.

Existem, porém, quatro desvios ou fragilidades de conformidade (detalhados abaixo nas respetivas áreas): o `ApiQuiz.sala` aceita `{}` sem `code` (**B10**), `classificacaoFinal` faz um segundo pedido mesmo em `SemLigacao` (**B11**), `cancel()` pode fechar o socket na thread principal (**B6**), e no manifesto fundido entra uma permissão interna do AndroidX (**C13**).

---

### B. Erros e fragilidades

1. **[Alto] [LigacaoJogo.kt:75-79](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/LigacaoJogo.kt#L75-L79) — `onClosing` reenvia o `code` do servidor em `webSocket.close(code, null)` e falha com códigos reservados (`1005`)**
   - **Cenário de falha:** Se o servidor ou um proxy intermédio fechar o WebSocket com uma trama de fecho sem código de estado (válida na RFC 6455), o OkHttp chama `onClosing` com `code = 1005`. Passar `1005` a `webSocket.close(code, null)` lança `IllegalArgumentException` em `WebSocketProtocol.validateCloseCode` antes de `terminar(...)`, transformando um fecho limpo num `EventoLigacao.Falhou(null)` em vez de `Fechada(1005, "")`.
   - **Correção:** Responder sempre com `FECHO_NORMAL` (`webSocket.close(FECHO_NORMAL, null)`), ou só ecoar `code` quando for um código transmissível (`code in 1000..4999 && code !in setOf(1004, 1005, 1006, 1015)`), usando `FECHO_NORMAL` nos restantes casos.

2. **[Alto] [LigacaoJogo.kt:67-97](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/LigacaoJogo.kt#L67-L97) — Condição de corrida permite eventos no canal depois de `Falhou`**
   - **Cenário de falha:** `onOpen` (linha 68) e `onMessage` (linha 72) chamam `canal.trySend(...)` na thread leitora sem sincronização com `terminar()` (linhas 92–97), onde `onFailure` pode correr concorrentemente na thread escritora (ex.: timeout de ping ou falha ao escrever um `progress`). Se `onFailure` inserir `Falhou(null)` na linha 94 e sofrer preempção antes de `canal.close()` na linha 95, `onMessage` ainda consegue inserir `Recebida(...)` no canal aberto, entregando eventos depois de `Falhou` e violando o contrato de último evento.
   - **Correção:** Manter `lerMensagem(text)` fora do bloqueio, mas proteger os `trySend` e o bloco de `terminar()` com um pequeno `synchronized(tranca)`: só enviar `Aberta`/`Recebida` se `!terminou`, e em `terminar` marcar `terminou = true`, fazer `canal.trySend(evento)` e `canal.close()` atomicamente.

3. **[Médio] [Servidor.kt:33](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/Servidor.kt#L33) — `pingInterval(5, TimeUnit.SECONDS)` demasiado agressivo para uma ligação cuja queda apaga os pontos**
   - **Cenário de falha:** Os prazos `callTimeout` e `readTimeout` estão corretos (no OkHttp 4.12.0 o `RealWebSocket` chama `timeoutEarlyExit()` e põe `soTimeout = 0` após o upgrade 101, não cortando sockets abertos). Contudo, com `pingInterval(5, SECONDS)`, um único atraso de 5 s na resposta a um ping (congestão ou *roaming* no Wi-Fi da sala de aula) leva o OkHttp a matar o WebSocket por iniciativa do cliente (`SocketTimeoutException`). Como o servidor elimina quem perde a ligação (`docs/protocolo.md`, secção 2.2.a), o jogador perde todos os pontos mesmo que a rede recuperasse no segundo seguinte — sendo que o próprio servidor já envia pings de 20 em 20 s.
   - **Correção:** Subir `pingInterval` para 15 ou 20 segundos, mantendo a deteção de ligações mortas sem penalizar micro-quebras do Wi-Fi.

4. **[Médio] [Dto.kt:195](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/Dto.kt#L195) e [Dto.kt:212-214](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/Dto.kt#L212-L214) — `lerCircuito`/`lerAlvo` sem limites para `hold_ms` extremos ou fracionários (`< 1`) e `radius` gigantes**
   - **Cenário de falha:** (a) `"hold_ms": 0.5` passa `it > 0` mas `.toLong()` trunca para `0L`, causando divisão por zero (`NaN`/`Infinity`) ao calcular progresso de permanência no `Canvas`; (b) `"hold_ms": 1e30` satura em `Long.MAX_VALUE`, causando *overflow* para negativo se E4/E5 somar `permanenciaMs` ao relógio monotónico; (c) `"radius": 50` (píxeis por engano) ou `1e300` entra sem limite, gerando `Float.POSITIVE_INFINITY` no `Canvas` ou um alvo que cobre toda a arena. (`NaN` e `Infinity` já são bem bloqueados por `comoNumero()`.)
   - **Correção:** Em `hold_ms`, arredondar e exigir/limitar a um intervalo seguro (ex.: `1L..300_000L`, ou devolver `null` fora de limites); em `radius`, rejeitar com `null` valores `> 1.0` (fiel ao comentário de não jogar um circuito diferente do esperado).

5. **[Médio] [Dto.kt:261](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/Dto.kt#L261) — `FimRondaDto.correctOption` tipado como `OpcaoCertaDto?` descarta o `round_end` inteiro perante tipo inesperado**
   - **Cenário de falha:** Ao contrário dos restantes campos opcionais (que usam `JsonElement?`), se o servidor enviar num circuito ou tipo futuro `"correct_option": ""` ou `"correct_option": []`, a desserialização de `FimRondaDto` lança `SerializationException` e `lerMensagem` devolve `Ilegivel`, perdendo o fim da ronda e a classificação.
   - **Correção:** Tipar `correctOption` como `JsonElement? = null` e, em [Mensagens.kt:106](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/Mensagens.kt#L106), descodificar `OpcaoCertaDto` apenas quando for `JsonObject`, usando `OpcaoCerta(emptyList(), emptyList())` caso contrário.

6. **[Médio] [ApiQuiz.kt:136](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/ApiQuiz.kt#L136) e [LigacaoJogo.kt:112](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/LigacaoJogo.kt#L112) — `cancel()` pode fechar o socket sincronamente na thread principal**
   - **Cenário de falha:** Em `ApiQuiz.aguardar()`, o corpo é sempre fechado (`response.use` + `peekBody().string()`), a leitura corre na thread do OkHttp e não há retoma dupla. Porém, `continuacao.invokeOnCancellation { cancel() }` corre na thread que cancela a corrotina (`Dispatchers.Main` num `viewModelScope`), e o mesmo acontece se `LigacaoJogo.cancelar()` for chamado da UI. No OkHttp, `call.cancel()` fecha o socket sincronamente, podendo disparar `NetworkOnMainThreadException` / violação de `StrictMode` em Android.
   - **Correção:** Executar o cancelamento fora da thread principal (ex.: `runCatching { cliente.dispatcher.executorService.execute { cancel() } }` ou despachar em `Dispatchers.IO`).

7. **[Médio] [LigacaoJogo.kt:55-61](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/LigacaoJogo.kt#L55-L61) — Socket aberto no construtor com `Channel.UNLIMITED` e `receiveAsFlow()` pode vazar ligação e memória**
   - **Cenário de falha:** Se ninguém recolher `eventos` ou se a corrotina de recolha for cancelada sem chamar `fechar()`/`cancelar()`, o WebSocket mantém-se aberto no OkHttp e o canal ilimitado acumula todas as mensagens indefinidamente — incluindo `EstadoCircuito` (~6 Hz durante circuitos, apesar de ser sempre descartado segundo `docs/protocolo.md`, secção 11). Além disso, `receiveAsFlow()` não impede um segundo coletor acidental, que dividiria os eventos entre ambos.
   - **Correção:** Descartar `MensagemServidor.EstadoCircuito` logo em `onMessage` antes de `trySend` (ou não o acumular no canal ilimitado), e documentar explicitamente o contrato de coletor único e fecho obrigatório em `finally` (ou ligar o ciclo de vida do socket ao coletor / escopo).

8. **[Médio] [JsonQuiz.kt:74-77](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/JsonQuiz.kt#L74-L77) — `TextoTolerante` aceita cadeias vazias ou só com espaços**
   - **Cenário de falha:** `TextoTolerante` (e os demais serializadores tolerantes) funciona bem tanto em árvore como em texto, e `lerMensagem` não escapa exceções conhecidas. Mas, ao contrário de `comoTexto()`, `TextoTolerante` aceita `""` e `"   "`. Como é usado em `OpcaoDto.id` ([Dto.kt:157](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/Dto.kt#L157)) e `NivelDto.id` ([Dto.kt:59](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/Dto.kt#L59)), uma opção com `{"id": "", "text": "Sim"}` entra em `DesafioEscolha` e leva o cliente a enviar `{"t":"answer","d":{"answer":""}}` (bloqueando os botões e falhando no servidor); um nível com `id: ""` permite `POST /api/sessions` com `level_id: ""`.
   - **Correção:** Em `TextoTolerante.deserialize`, exigir `takeIf { it.isNotBlank() } ?: throw SerializationException("esperava texto não vazio")`.

9. **[Médio] [Modelos.kt:114-121](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/modelo/Modelos.kt#L114-L121) — `Double.comoPontos()` gera notação científica a partir de `10_000_000.5` e satura não-finitos/enormes**
   - **Cenário de falha:** `arredondado.toString()` usa notação científica em Java/Kotlin a partir de `1e7`, pelo que `10_000_000.5.comoPontos()` devolve `"1,00000005E7"`. Valores enormes (`1e20`) ou `Double.POSITIVE_INFINITY` saturam `Math.round(this * 10.0)` em `Long.MAX_VALUE` e devolvem `"922337203685477580"`. (Nota: `porPontos()` e `lugares()` estão corretos para listas vazias e empates com valores finitos; só `Double.NaN` ficaria em 1.º lugar por `Double.compareTo`.)
   - **Correção:** Tratar `!isFinite()` devolvendo `"0"` e formatar em inteiros de décimos (`val decimos = Math.round(this * 10.0)`, separando sinal, `abs(decimos) / 10` e `abs(decimos) % 10`) no intervalo seguro de `Long`.

10. **[Baixo] [ApiQuiz.kt:75-77](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/ApiQuiz.kt#L75-L77) — `ApiQuiz.sala(codigo)` aceita `{}` como sucesso sem exigir `code`**
    - **Cenário de falha:** `docs/protocolo.md` (secção 2.1, n.º 5) define que em `GET /api/sessions/{code}` «todos os campos menos `code` são opcionais». Como `SalaDto` tem todos os campos opcionais e `sala()` não verifica `codigo != null`, um `200 {}` devolve `Resultado.Sucesso` com `codigo = null` e `fase = DESCONHECIDA` em vez de `RespostaIlegivel`.
    - **Correção:** Devolver `.paraInfoSala().takeIf { it.codigo != null }`.

11. **[Baixo] [ApiQuiz.kt:91-96](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/ApiQuiz.kt#L91-L96) — `classificacaoFinal` faz um segundo pedido mesmo após `SemLigacao`**
    - **Cenário de falha:** Sem rede ou com o servidor inatingível, o pedido a `/results` aguarda até ao timeout (10–20 s) e devolve `SemLigacao`, mas a linha 95 avança imediatamente para `sala(codigo)`, duplicando o tempo de espera até 20–40 s.
    - **Correção:** Devolver logo `direta` quando for `Resultado.Falha(FalhaHttp.SemLigacao)`, recorrendo a `sala(codigo)` apenas em `Recusado` ou `RespostaIlegivel`.

12. **[Baixo] [Mensagens.kt:90](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/Mensagens.kt#L90) — `tempoS` ignora `challenge.time_s` se `d.time_s` vier `<= 0`**
    - **Cenário de falha:** Em `(ronda.timeS.comoNumero() ?: ronda.challenge.timeS.comoNumero())?.takeIf { it > 0 }`, se o servidor enviar `"time_s": 0` no topo e `"challenge": {"time_s": 20, ...}`, `ronda.timeS.comoNumero()` devolve `0.0` (não-nulo), salta `challenge.timeS` e o `.takeIf { it > 0 }` devolve `null`.
    - **Correção:** Aplicar `.takeIf { it > 0 }` a cada ramo: `ronda.timeS.comoNumero()?.takeIf { it > 0 } ?: ronda.challenge.timeS.comoNumero()?.takeIf { it > 0 }`.

---

### C. Projeto Gradle e manifesto

O projeto abre e compila num clone limpo sem passos manuais (`gradlew`, `gradlew.bat`, `gradle-wrapper.jar`, `gradle-wrapper.properties` e `libs.versions.toml` estão versionados; `lint` tem 0 erros). Nada nos recursos (`themes.xml`, `mipmap-anydpi/ic_launcher.xml`, `data_extraction_rules.xml`, `enableEdgeToEdge()`) falha no Android 8.0 (API 26) — o elemento `<monochrome>` em [ic_launcher.xml:5](file:///Users/carlos/Projets/aperture-quiz/app/src/main/res/mipmap-anydpi/ic_launcher.xml#L5) é ignorado em API 26–32. A [network_security_config.xml](file:///Users/carlos/Projets/aperture-quiz/app/src/main/res/xml/network_security_config.xml) faz exatamente o que o comentário diz (e impõe `cleartextTrafficPermitted="false"` também em API 26–27). Nota lateral: com `targetSdk = 37` ([app/build.gradle.kts:17](file:///Users/carlos/Projets/aperture-quiz/app/build.gradle.kts#L17)), em tablets/dobráveis (`sw >= 600dp`) o Android 16/17 ignora `screenOrientation="portrait"`, mas em telemóveis normais bloqueia corretamente na vertical.

13. **[Baixo] [AndroidManifest.xml:5](file:///Users/carlos/Projets/aperture-quiz/app/src/main/AndroidManifest.xml#L5) — Permissão interna do AndroidX entra no manifesto fundido**
    - **Cenário de falha:** O manifesto fundido (`app/build/intermediates/merged_manifests/debug/processDebugManifest/AndroidManifest.xml:19-23`) inclui, além de `INTERNET`, a permissão `pt.ipt.aperturequiz.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (`protectionLevel="signature"`), injetada pela `androidx.core`. Não é intrusiva, mas contradiz literalmente o comentário «A única permissão da aplicação» caso o docente inspecione o APK com `aapt2 dump permissions`.
    - **Correção:** Manter (é padrão e privada à app), mas documentar a sua origem (`androidx.core`) no README final e ajustar o comentário se quiserem rigor total.

---

### D. Testes

Os testes contra as capturas reais ([MensagensReaisTest.kt](file:///Users/carlos/Projets/aperture-quiz/app/src/test/java/pt/ipt/aperturequiz/rede/MensagensReaisTest.kt)) são sólidos e não há testes dependentes de temporizações frágeis (os `withTimeout(10_000)` contra `MockWebServer` local têm folga ampla). Há, porém, dois desvios entre nome e asserções e lacunas importantes:

14. **[Baixo] [ApiQuizTest.kt:110-121](file:///Users/carlos/Projets/aperture-quiz/app/src/test/java/pt/ipt/aperturequiz/rede/ApiQuizTest.kt#L110-L121) e [ApiQuizTest.kt:200-204](file:///Users/carlos/Projets/aperture-quiz/app/src/test/java/pt/ipt/aperturequiz/rede/ApiQuizTest.kt#L200-L204) — Dois testes verificam menos do que o nome indica, e faltam cenários críticos**
    - **Cenário de falha:** (a) `sala le a resposta real em cada fase` só testa o índice 1 (`LOBBY`) e o índice 3 (`TERMINADA`) de `partida_basics.json`, omitindo o índice 2 (`active` -> `A_JOGAR`); (b) `sem servidor a falha e de ligacao, sem repeticoes e sem excecoes` desliga o `MockWebServer` e nunca verifica o número de tentativas, pelo que passaria mesmo com `retryOnConnectionFailure(true)`; (c) `ApiQuizTest.arrumar()` não encerra o `OkHttpClient` criado em `@Before` (ao contrário de [LigacaoJogoTest.kt:34](file:///Users/carlos/Projets/aperture-quiz/app/src/test/java/pt/ipt/aperturequiz/rede/LigacaoJogoTest.kt#L34)); (d) ficaram sem teste: cancelamento de pedido HTTP em curso, `LigacaoJogo.cancelar()`, fecho do servidor com código `1005`, `ListaTolerante` via `decodeFromString` (usado em `ApiQuiz.sala`), `round_end` com `correct_option` não-objeto, extremos de `hold_ms`/`radius` e `comoPontos()` para valores `>= 1e7`/não-finitos.
    - **Correção:** Testar o índice 2 (`A_JOGAR`) em `ApiQuizTest.kt:110`, provar 0 repetições com `SocketPolicy.DISCONNECT_AT_START` + `assertEquals(1, servidor.requestCount)` (e `assertFalse(cliente.retryOnConnectionFailure)`), encerrar o cliente em `@After` e adicionar os casos em falta.

---

### E. Qualidade

O português de Portugal está irrepreensível em todos os ficheiros (comentários, nomes e `strings.xml`), e a clareza geral é excelente para dois estudantes.

15. **[Baixo] [JsonQuiz.kt:45-54](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/JsonQuiz.kt#L45-L54), [Dto.kt:131-132](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/Dto.kt#L131-L132) e [JsonQuiz.kt:24](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/JsonQuiz.kt#L24) — Código morto, comentário inexato e pequena redundância**
    - **Cenário de falha:** `NumeroTolerante` ([JsonQuiz.kt:45-54](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/JsonQuiz.kt#L45-L54)) e `ErroHttpDto` ([Dto.kt:131-132](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/Dto.kt#L131-L132)) nunca são usados nem testados (e `ErroHttpDto` gera um serializador desnecessário). O comentário de `explicitNulls = false` ([JsonQuiz.kt:24](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/JsonQuiz.kt#L24)) diz «um campo opcional em falta é lido como `null`», mas todos os campos anuláveis já têm `= null` (o efeito principal de `explicitNulls = false` é omitir `null` ao serializar). Por fim, `catch (SerializationException)` seguido de `catch (IllegalArgumentException)` ([JsonQuiz.kt:96-100](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/JsonQuiz.kt#L96-L100), [Mensagens.kt:121-125](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/Mensagens.kt#L121-L125), [ApiQuiz.kt:122-126](file:///Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/rede/ApiQuiz.kt#L122-L126)) é redundante porque `SerializationException` já herda de `IllegalArgumentException`, e `InteiroTolerante` duplica a lógica de `comoInteiro()`.
    - **Correção:** Remover `NumeroTolerante` e `ErroHttpDto` (ou usar `ErroHttpDto` em `detalheDoErro`), corrigir ou remover `explicitNulls = false`, e simplificar os `catch` redundantes.

---

### Resumo dos achados por gravidade

- **Crítico:** 0
- **Alto:** 2
- **Médio:** 7
- **Baixo:** 6
