MODO REVISÃO (Antigravity, chamado pelo Claude através de scripts/agy_bridge.sh).
Não alteras NADA: não cries, não edites e não apagues ficheiros. Lê primeiro AGENTS.md e depois só os ficheiros
indicados no pedido. Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um
cenário concreto de falha e a correção proposta. Só assinalas o que verificaste. Responde em português de Portugal.

# Revisão de código — etapas E2 (esqueleto Android) e E3 (rede e modelos)

## Contexto

Aplicação Android nativa (Kotlin + Jetpack Compose), cliente de jogador do Quiz Arena. A etapa E1 mediu o servidor real: `docs/protocolo.md` é a referência (manda sobre o enunciado) e `docs/capturas/*.json` têm as mensagens reais. As regras do projeto estão em `CLAUDE.md` (secção 5: requisitos do enunciado).

A etapa E2 criou o projeto Gradle e um ecrã provisório (já publicado). A etapa E3 acrescenta os modelos de dados, a leitura tolerante do JSON, o cliente HTTP e a ligação WebSocket, com testes unitários sobre as mensagens reais. Ainda não há máquina de estados nem ecrãs do jogo: isso é a etapa seguinte. Preciso de uma revisão independente antes de fechar as duas etapas.

## Ficheiros a rever

Etapa E2:
- `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `app/build.gradle.kts`
- `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/network_security_config.xml`, `app/src/main/res/xml/data_extraction_rules.xml`, `app/src/main/res/values*/`, `app/src/main/res/mipmap-anydpi/`, `app/src/main/res/drawable/`
- `app/src/main/java/pt/ipt/aperturequiz/MainActivity.kt`, `app/src/main/java/pt/ipt/aperturequiz/ui/tema/Tema.kt`

Etapa E3:
- `app/src/main/java/pt/ipt/aperturequiz/modelo/Modelos.kt`
- `app/src/main/java/pt/ipt/aperturequiz/rede/JsonQuiz.kt`, `Dto.kt`, `Mensagens.kt`, `Servidor.kt`, `ApiQuiz.kt`, `LigacaoJogo.kt`
- `app/src/test/java/pt/ipt/aperturequiz/Capturas.kt`, `rede/*Test.kt`, `modelo/ModelosTest.kt`

## O que procurar, por ordem de importância

**A. Conformidade com o enunciado e com o protocolo real.** Confere, contra `CLAUDE.md` (secção 5) e `docs/protocolo.md` (secções 2 e 11):
- só Kotlin e Compose, sem WebView; atividade bloqueada na vertical; só a permissão INTERNET; tráfego sem cifra só para o domínio do servidor;
- todos os pedidos HTTP com `Content-Type: application/json` exato (incluindo GET e POST sem corpo); `POST /api/sessions` com `level_id` e, se houver, `code`; qualquer 2xx aceite;
- código da sala na query string do WebSocket; fecho voluntário com 1000; 4004 e recusa da ligação distinguíveis por quem usa a classe;
- `ignoreUnknownKeys = true`; envelope sem `d`; `time_s` decimal; `correct_option` com `null` ou `""`; tipos de mensagem desconhecidos ignorados; tipo de ronda desconhecido (incluindo `true_false`, por omissão) como não suportado;
- mensagens enviadas com exatamente os campos do enunciado: `answer` com o `id` da opção; `progress` com `round_idx`, `x`, `y`, `active`, `done`; `circuit_result` com `activated` inteiro;
- toda a rede fora da thread principal (corrotinas e Flows); nenhuma repetição automática de pedidos.

**B. Erros e fragilidades.** Em especial:
- `JsonQuiz.kt`: os serializadores tolerantes (`NumeroTolerante`, `InteiroTolerante`, `TextoTolerante`, `ListaTolerante`) funcionam com o descodificador em árvore e com o de texto? Há entradas que façam `lerMensagem` lançar uma exceção em vez de devolver `Ilegivel`?
- `Dto.kt`: `lerCircuito` e `paraDesafio`: algum JSON plausível do servidor que dê um circuito errado em vez de «não suportado»? Valores extremos (raio enorme, coordenadas NaN, `hold_ms` gigante)?
- `ApiQuiz.kt`: a corrotina pode ser retomada duas vezes? O corpo é sempre fechado? O que acontece se a corrotina for cancelada a meio? A leitura do corpo fica mesmo fora da thread principal?
- `LigacaoJogo.kt`: ordem e unicidade do último evento (`Fechada` ou `Falhou`); corridas entre `onClosing`, `onClosed` e `onFailure`; fugas se ninguém recolher o `Flow`; comportamento de `enviar` depois de fechada; o canal sem limite é um risco real?
- `Servidor.kt`: os prazos e o `pingInterval` de 5 s são adequados para um WebSocket que pode ficar um minuto sem tráfego da aplicação? O `callTimeout` ou o `readTimeout` podem cortar um WebSocket aberto?
- `Modelos.kt`: `porPontos`, `lugares`, `comoPontos` com listas vazias, empates e valores estranhos.

**C. Projeto Gradle e manifesto.** O projeto abre e compila num clone limpo no Android Studio, sem passos manuais? Alguma coisa no manifesto ou nos recursos falha no Android 8.0 (API 26)? Há permissões que entrem pelo manifesto final sem a equipa saber? A configuração de segurança de rede faz o que o comentário diz?

**D. Testes.** Testam mesmo o que o nome diz? Que comportamentos importantes ficaram sem teste? Há testes que possam falhar por tempos numa máquina lenta?

**E. Qualidade.** Código morto, nomes enganadores, comentários que não correspondem ao código, e português que não seja de Portugal. O código é para ser lido por dois estudantes: aponta o que estiver mais complicado do que precisa.

## Formato da resposta

Cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, um cenário concreto de falha e a correção proposta. Só o que verificaste no código. Se uma destas áreas estiver bem, diz isso numa linha. Termina com o resumo dos achados por gravidade.
