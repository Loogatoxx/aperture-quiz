MODO REVISÃO (Antigravity, chamado pelo Claude através de scripts/agy_bridge.sh).
Não alteras NADA: não cries, não edites e não apagues ficheiros. Lê primeiro AGENTS.md e depois só os ficheiros
indicados no pedido. Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um
cenário concreto de falha e a correção proposta. Só assinalas o que verificaste. Responde em português de Portugal.

# Revisão cruzada — a aplicação inteira contra o enunciado (etapa E8)

## Contexto

Aplicação Android nativa (Kotlin + Jetpack Compose, `minSdk` 26), cliente de jogador do Quiz Arena, trabalho de grupo avaliado. Cada etapa já foi revista em separado (rede, fluxo, circuito, aspeto, som). Esta revisão é diferente: olha para a aplicação **inteira, tal como vai ser entregue** (commit atual de `main`), e confere-a requisito a requisito. **Não alteres ficheiros.**

Os requisitos estão em `CLAUDE.md`, secção 5 («Requisitos do enunciado que não podem falhar»); o que o servidor real faz, medido, está em `docs/protocolo.md` (quando o enunciado e o servidor não coincidem, manda o servidor); as decisões da equipa estão em `docs/decisoes.md`; o que a equipa diz ter verificado está em `docs/criterios.md`. O código está em `app/src/main/java/pt/ipt/aperturequiz/` (`modelo`, `rede`, `jogo`, `jogo/circuito`, `ui`) e os testes em `app/src/test/`.

## Três tarefas distintas

**1. Conformidade, requisito a requisito.** Percorre **todos** os pontos da secção 5 de `CLAUDE.md` (base técnica; sessão e HTTP; WebSocket; escolha múltipla; Circuito de Energia; resultados e erros; entrega) e, para cada um, procura no código a prova de que é cumprido. Responde com uma tabela: requisito (resumido) · cumpre / não cumpre / com dúvida · `ficheiro:linha` da prova. Uma linha por requisito, sem saltar nenhum. Depois da tabela, desenvolve **só** os que não cumprem ou deixam dúvida, com um cenário concreto. Atenção especial a:
- os nomes exatos dos campos e das mensagens enviadas (`answer`, `progress`, `circuit_result`, `join`), comparados com `docs/protocolo.md` e com as capturas reais em `docs/capturas/`;
- os casos em que a aplicação se desvia da letra do enunciado por decisão da equipa (decisões n.os 25, 29, 34, 35): estão todos assumidos em `docs/criterios.md` ou no `README.md`? Há algum desvio que não esteja escrito em lado nenhum?
- textos que vêm do servidor: há algum sítio onde sejam interpretados (HTML, Markdown, formatação) em vez de mostrados tal e qual?
- o manifesto: permissões, orientação, `usesCleartextTraffic` e a configuração de rede.

**2. O que pode correr mal à frente do avaliador.** Imagina a demonstração: dois telemóveis (um Android 16 recente e um Pocophone F1 mais antigo), o servidor real, uma sala de aula com rede fraca. Procura no código defeitos que só aparecem com a aplicação inteira a funcionar: sequências de estados que deixem o ecrã preso sem saída; corrotinas, sensores, ligações ou sons que fiquem vivos depois de sair; a aplicação morta e reaberta pelo Android a meio de um jogo; o ecrã a rodar ou o tema a mudar a meio; letra do sistema no tamanho máximo; um nome de jogador ou um texto do servidor muito comprido; dois toques rápidos no mesmo botão; o botão de voltar em cada ecrã. Para cada defeito: o caminho exato para o reproduzir.

**3. Coerência do que se entrega.** `README.md`, `docs/criterios.md` e `docs/plano.md` afirmam alguma coisa que o código não faça, ou dão como verificado algo que não pode ter sido verificado como dizem? Há ficheiros no repositório que não deviam ir na entrega, ou em falta?

## Formato da resposta

A tabela da tarefa 1, completa. Depois, cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, um cenário concreto e a correção proposta. Só o que verificaste no código. Termina com o resumo por gravidade.
