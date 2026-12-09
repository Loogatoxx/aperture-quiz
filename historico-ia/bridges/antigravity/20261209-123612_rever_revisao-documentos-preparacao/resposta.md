Revisão concluída em modo só de leitura sobre `AGENTS.md`, `docs/enunciado/enunciado_v1.1.txt` e os oito documentos indicados, confirmando também os caminhos existentes e o estado do Git (`git status` e `git remote -v`).

---

### Achados

#### Alto

1. **Checklist de revisão de código omite critérios avaliados pelo enunciado** — [AGENTS.md:28-38](file:///Users/carlos/Projets/aperture-quiz/AGENTS.md#L28-L38) e [AGENTS.md:9](file:///Users/carlos/Projets/aperture-quiz/AGENTS.md#L9) *(Enunciado: sec. 2.1, 3.1, 4.1, 5.2, 5.2.1, 6.2, 7, 8 e 9.2)*
   - **Problema:** Sendo `AGENTS.md` a única lista de verificação lida pelo Codex e pelo Antigravity (e não referenciando `AGENTS.md:9` o enunciado nem a secção 5 de `CLAUDE.md`), faltam nela requisitos explícitos de avaliação: controlo **exclusivo** por acelerómetro (proibição de setas, joysticks ou toques de direção) e não envio de leituras brutas do sensor (sec. 3.1); orientação bloqueada na vertical e tradução proporcional das coordenadas `[0.0, 1.0]` e `radius` para o `Canvas` (sec. 3.1, 6.2 e 9.2); renderização estrita como texto simples contra injeção de HTML/scripts (sec. 6.2, 7 e 9.2); formatação de identificadores/payloads (`?code=` na query string, `answer` com `options[].id` e nunca `option_id`, `activated` como inteiro e nunca lista, `circuit_result` enviado apenas ao concluir a meta) e ecrã `«Tipo não suportado nesta versão»` (sec. 2.1, 5.2.1, 6.2, 8 e 9.2); fecho WebSocket `1000`/`4004` e `error` apresentado sem encerrar o socket nem bloquear a interface (sec. 4.1, 5.2, 7 e 9.2).
   - **Cenário concreto de falha:** Numa revisão cruzada nas etapas E3–E8, o Codex ou o Antigravity aprovam código que deixa texto da API suscetível a interpretação HTML, envia `activated` como lista, mantém controlos táteis de depuração no circuito ou fecha o WebSocket numa mensagem `error`, falhando critérios diretos da secção 9.2.
   - **Correção proposta:** Completar a lista de [AGENTS.md:30-38](file:///Users/carlos/Projets/aperture-quiz/AGENTS.md#L30-L38) com estes pontos de forma sintética e referenciar a secção 5 de `CLAUDE.md` (e o enunciado local, quando disponível) em [AGENTS.md:9](file:///Users/carlos/Projets/aperture-quiz/AGENTS.md#L9).

2. **Secção 5 omite requisitos obrigatórios de circuito, protocolo, sessão e erros** — [CLAUDE.md:43-49](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L43-L49) *(Enunciado: sec. 2, 2.1, 3.1, 3.2, 4.1, 5.1, 5.2.1, 5.2.2, 6.2, 7, 8 e 9.2)*
   - **Problema:** Na secção «Requisitos do enunciado que não podem falhar» faltam:
     - tradução proporcional de `[0.0, 1.0]` e `radius` (origem no canto superior esquerdo) para o `Canvas` nas várias resoluções ([CLAUDE.md:45](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L45) só refere coordenadas normalizadas em `progress` — sec. 3.1, 6.2 e critério 4 de 9.2);
     - regras críticas de payload: chave `"answer"` (nunca `"option_id"`), `activated` como inteiro (nunca lista) em `circuit_result`, não envio de `circuit_result` por tempo esgotado (revisão v1.1), `name` não vazio nem apenas espaços em `join`, e `correct_option` com `id`/`text` a `null` e listas vazias no `round_end` do circuito (sec. 5.2.1, 5.2.2, 6.2 e 9.2);
     - regras de sessão e HTTP: código de 5 caracteres alfanuméricos nunca no caminho do URL, `Content-Type: application/json` em todos os pedidos HTTP, recuperação da classificação final via `GET /api/sessions/{code}/results` em caso de quebra de ligação no fecho, `mode = test` sem seleção de modo, botão de arranque (`POST /api/sessions/{code}/start`) exclusivo do criador da sala, e alternância de rondas por qualquer ordem e número (sec. 2, 2.1, 3.2, 4.1, 5.1, 8 e 9.2);
     - dois erros obrigatórios da secção 7 em [CLAUDE.md:48](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L48): **lotação esgotada (`room full`)** e **sessão finalizada**, bem como indicar que `error` não pode bloquear a interface.
   - **Cenário concreto de falha:** Ao implementar E3–E5 a partir desta checklist, o parser quebra no `round_end` de `energy_circuit` (por `id`/`text` não nulos), o botão «Começar Jogo» aparece a todos os jogadores do lobby, ou uma sala cheia/finalizada não apresenta mensagem contextualizada com regresso ao início.
   - **Correção proposta:** Integrar estes requisitos de forma concisa nos pontos de [CLAUDE.md:43-49](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L43-L49).

3. **Etapa E0 dada como «Feito» sem commit nem repositório remoto configurado** — [docs/plano.md:9](file:///Users/carlos/Projets/aperture-quiz/docs/plano.md#L9) *(em contradição com [docs/plano.md:3](file:///Users/carlos/Projets/aperture-quiz/docs/plano.md#L3))*
   - **Problema:** [docs/plano.md:3](file:///Users/carlos/Projets/aperture-quiz/docs/plano.md#L3) estabelece que «Cada etapa só fica marcada como feita depois de verificada (...) e de ter o seu commit», e o critério de fecho da E0 ([docs/plano.md:9](file:///Users/carlos/Projets/aperture-quiz/docs/plano.md#L9)) exige «O repositório privado existe». Porém, `git status` indica 0 commits e `git remote -v` está vazio (nenhum remoto GitHub ligado).
   - **Cenário concreto de falha:** Se E0 for comitada ou retomada noutra sessão sem o repositório remoto privado criado e associado, o plano dá como concluída uma etapa cujo próprio critério de aceitação não está satisfeito.
   - **Correção proposta:** Manter E0 como `Em curso` até existir e estar ligado o remoto privado no GitHub e fechar a verificação, alterando para `Feito (2026-12-09)` apenas no commit de encerramento da E0 (esclarecendo em [docs/plano.md:3](file:///Users/carlos/Projets/aperture-quiz/docs/plano.md#L3) que a marcação ocorre no próprio commit que fecha a etapa).

---

#### Médio

4. **Descrição incorreta do número de rondas do jogo** — [AGENTS.md:7](file:///Users/carlos/Projets/aperture-quiz/AGENTS.md#L7) *(Enunciado: sec. 2 e 9.2; incoerente com [README.md:20](file:///Users/carlos/Projets/aperture-quiz/README.md#L20) e [docs/decisoes.md:44](file:///Users/carlos/Projets/aperture-quiz/docs/decisoes.md#L44))*
   - **Problema:** O texto afirma «Tem duas rondas: escolha múltipla e Circuito de Energia», quando o jogo tem **dois tipos de ronda**, combináveis por qualquer ordem e número de rondas.
   - **Cenário concreto de falha:** Um agente que produza ou reveja ecrãs/modelos apenas com base em `AGENTS.md` pode assumir partidas fixas de duas rondas em vez de respeitar `total_rounds` dinâmico.
   - **Correção proposta:** Alterar para «Tem dois tipos de ronda (em qualquer ordem e número): escolha múltipla e Circuito de Energia».

5. **Plano de etapas omite recuperação HTTP de resultados e casos obrigatórios de robustez** — [docs/plano.md:12-17](file:///Users/carlos/Projets/aperture-quiz/docs/plano.md#L12-L17) *(Enunciado: sec. 5.1, 7, 8 e 9.2)*
   - **Problema:** As etapas E3, E4 e E8 não mencionam a recuperação da classificação final por `GET /api/sessions/{code}/results` (sec. 5.1), o tratamento de tipo de ronda desconhecido (`«Tipo não suportado nesta versão»`, sec. 8), os erros «Sessão expirada» e «Código de criação inválido» (sec. 5.1), nem o teste de proteção contra injeção de HTML/scripts (sec. 7 e 9.2).
   - **Cenário concreto de falha:** Em caso de quebra de ligação antes de `game_over`, o cliente não recupera os resultados finais porque o endpoint nunca foi planeado nem verificado em E3/E8.
   - **Correção proposta:** Referir explicitamente `GET /api/sessions/{code}/results` em E3/E8 e acrescentar a E8 os testes de sessão expirada, código de criação inválido, tipo de ronda desconhecido e texto simples sem interpretação HTML.

6. **Afirmação de que `commit_equipa.sh` «recusa segredos e binários» sem distinção** — [CLAUDE.md:17](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L17) *(incoerente com [docs/direcao-artistica.md:66](file:///Users/carlos/Projets/aperture-quiz/docs/direcao-artistica.md#L66), [docs/direcao-artistica.md:85](file:///Users/carlos/Projets/aperture-quiz/docs/direcao-artistica.md#L85), [docs/direcao-artistica.md:92](file:///Users/carlos/Projets/aperture-quiz/docs/direcao-artistica.md#L92), [AGENTS.md:25](file:///Users/carlos/Projets/aperture-quiz/AGENTS.md#L25) e [CLAUDE.md:40](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L40))*
   - **Problema:** [CLAUDE.md:17](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L17) indica genericamente que o script «recusa segredos e binários», mas o projeto prevê versionar no Git assets `.png`, áudio `.ogg`, tipos de letra e o projeto Gradle completo na raiz (tipicamente com `gradle-wrapper.jar`, necessário para compilar num clone limpo segundo a sec. 9.1).
   - **Cenário concreto de falha:** Contradição operacional ao integrar os recursos da aplicação em E2, E6 e E7 (ou bloqueio indevido caso o script rejeite todos os binários).
   - **Correção proposta:** Especificar em [CLAUDE.md:17](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L17) que são recusados **binários de compilação/artefactos proibidos** (`*.apk`, `*.aab`, etc., como em [CLAUDE.md:58](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L58)), distinguindo-os dos recursos da aplicação.

7. **Incoerência sobre anexar imagens na revisão pela bridge do Antigravity** — [docs/direcao-artistica.md:91](file:///Users/carlos/Projets/aperture-quiz/docs/direcao-artistica.md#L91) *(vs [docs/ferramentas-ia.md:19-20](file:///Users/carlos/Projets/aperture-quiz/docs/ferramentas-ia.md#L19-L20) e [docs/ferramentas-ia.md:32-37](file:///Users/carlos/Projets/aperture-quiz/docs/ferramentas-ia.md#L32-L37))*
   - **Problema:** [docs/direcao-artistica.md:91](file:///Users/carlos/Projets/aperture-quiz/docs/direcao-artistica.md#L91) prevê pedir uma segunda opinião à outra bridge «com a imagem anexada», mas segundo [docs/ferramentas-ia.md:32-33](file:///Users/carlos/Projets/aperture-quiz/docs/ferramentas-ia.md#L32-L33) apenas `codex_bridge.sh` aceita o argumento `[imagem ...]`; `agy_bridge.sh` só recebe `<modelo> <pedido.md>`, e [docs/ferramentas-ia.md:37](file:///Users/carlos/Projets/aperture-quiz/docs/ferramentas-ia.md#L37) não esclarece se o modo `rever` lê ficheiros em `rascunhos/`.
   - **Cenário concreto de falha:** Ao passar uma imagem como argumento extra a `agy_bridge.sh`, a chamada falha ou ignora a imagem durante a validação de assets na E6.
   - **Correção proposta:** Alinhar os dois documentos, indicando que no Codex a imagem é passada como argumento e no Antigravity o respetivo caminho em `rascunhos/` é referido dentro de `<pedido.md>` (explicitando em [docs/ferramentas-ia.md:37](file:///Users/carlos/Projets/aperture-quiz/docs/ferramentas-ia.md#L37) o acesso de leitura a `rascunhos/` no modo `rever`).

8. **Regra de verificação pré-commit contradiz parcialmente a independência do revisor** — [CLAUDE.md:33](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L33) *(vs [CLAUDE.md:34](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L34) e [docs/ferramentas-ia.md:14](file:///Users/carlos/Projets/aperture-quiz/docs/ferramentas-ia.md#L14))*
   - **Problema:** [CLAUDE.md:33](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L33) permite usar «1 a 3 subagentes em paralelo, **ou** uma revisão pelas bridges», mas a linha seguinte e [docs/ferramentas-ia.md:14](file:///Users/carlos/Projets/aperture-quiz/docs/ferramentas-ia.md#L14) impõem que «o revisor nunca é o produtor» (código/trabalho do Claude revisto por Codex ou Antigravity). Subagentes do Claude pertencem ao mesmo produtor.
   - **Cenário concreto de falha:** Uma sessão futura valida código escrito pelo Claude recorrendo apenas a subagentes do próprio Claude, quebrando a regra de revisão cruzada entre ferramentas.
   - **Correção proposta:** Reformular [CLAUDE.md:33](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L33) para clarificar que os subagentes servem para verificações internas paralelas e não substituem a revisão pelas bridges no trabalho produzido pelo Claude.

9. **Frases que dão como já produzidos os assets e o trabalho** — [README.md:82](file:///Users/carlos/Projets/aperture-quiz/README.md#L82) e [historico-ia/README.md:3](file:///Users/carlos/Projets/aperture-quiz/historico-ia/README.md#L3) *(incoerente com [README.md:5](file:///Users/carlos/Projets/aperture-quiz/README.md#L5) e [README.md:78](file:///Users/carlos/Projets/aperture-quiz/README.md#L78))*
   - **Problema:** [README.md:82](file:///Users/carlos/Projets/aperture-quiz/README.md#L82) escreve «Todas as imagens, sons e músicas da aplicação **são** originais e gerados para este projeto; nada **foi** copiado», quando ainda não existem assets nem áudio na aplicação (apenas preparação). [historico-ia/README.md:3](file:///Users/carlos/Projets/aperture-quiz/historico-ia/README.md#L3) usa o passado («Este trabalho **foi feito**»), ao contrário de [README.md:78](file:///Users/carlos/Projets/aperture-quiz/README.md#L78) («Este trabalho **é feito**»).
   - **Cenário concreto de falha:** Um leitor externo (ou o docente ao consultar o histórico do repositório) fica com a ideia de que os recursos gráficos/sonoros e a aplicação já existem nesta fase.
   - **Correção proposta:** Usar futuro ou presente em curso em [README.md:82](file:///Users/carlos/Projets/aperture-quiz/README.md#L82) («serão originais e gerados para este projeto; nada será copiado») e em [historico-ia/README.md:3](file:///Users/carlos/Projets/aperture-quiz/historico-ia/README.md#L3) («Este trabalho está a ser feito» / «é feito», passando ao pretérito apenas em E9).

---

#### Baixo

10. **Rótulos em francês na linha de encerramento exigida «em português»** — [CLAUDE.md:70](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L70) *(vs [CLAUDE.md:9](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L9) e [docs/decisoes.md:19](file:///Users/carlos/Projets/aperture-quiz/docs/decisoes.md#L19))*
    - **Problema:** Apesar da regra «português de Portugal em tudo» e da indicação «em português» na própria frase, a linha impõe os níveis em francês `[Faible|Moyen|Élevé|Extra|Max|Hypercode]`.
    - **Cenário concreto de falha:** Todas as respostas do Claude exportadas para `historico-ia/conversas/` passam a terminar com palavras em francês misturadas no português entregue ao docente.
    - **Correção proposta:** Traduzir os níveis para português (`[Baixa|Média|Elevada|Extra|Máxima|...]`) ou, se a skill externa exigir literais em francês, documentar explicitamente essa exceção em [CLAUDE.md:70](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L70).

11. **Lista «Ficam fora do Git» omite ficheiros locais sensíveis referidos noutros pontos** — [CLAUDE.md:58](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L58) *(vs [CLAUDE.md:5](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L5), [CLAUDE.md:57](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L57) e [docs/ferramentas-ia.md:50](file:///Users/carlos/Projets/aperture-quiz/docs/ferramentas-ia.md#L50))*
    - **Problema:** A enumeração de ficheiros excluídos do Git omite `AMBIENTE.local.md`, `historico-ia/redigir.local.txt` (que contém precisamente os termos sensíveis a bloquear, incluindo o código de criação) e `execucao.log`.
    - **Cenário concreto de falha:** Uma futura revisão do `.gitignore` orientada pela secção 6 de `CLAUDE.md` pode deixar de excluir um destes ficheiros locais e expor termos sensíveis ou excertos do enunciado no repositório.
    - **Correção proposta:** Incluir `*.local.*` (ou `AMBIENTE.local.md` e `historico-ia/redigir.local.txt`) e `execucao.log` em [CLAUDE.md:58](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L58).

12. **Regra de verificação em telemóvel real sem ressalva no README** — [README.md:5](file:///Users/carlos/Projets/aperture-quiz/README.md#L5) *(vs [docs/plano.md:3](file:///Users/carlos/Projets/aperture-quiz/docs/plano.md#L3))*
    - **Problema:** [README.md:5](file:///Users/carlos/Projets/aperture-quiz/README.md#L5) afirma que «só dá como feito o que foi verificado num telemóvel real», sem a ressalva presente em [docs/plano.md:3](file:///Users/carlos/Projets/aperture-quiz/docs/plano.md#L3) («no telemóvel, quando houver algo para ver»), embora várias etapas (E0, E1, E3, E9) não tenham validação em telemóvel.
    - **Cenário concreto de falha:** Contradição aparente quando etapas não visuais ou o registo de IA passarem a concluídos.
    - **Correção proposta:** Alinhar [README.md:5](file:///Users/carlos/Projets/aperture-quiz/README.md#L5) com [docs/plano.md:3](file:///Users/carlos/Projets/aperture-quiz/docs/plano.md#L3) («verificado — num telemóvel real sempre que houver comportamento da aplicação para testar»).

13. **Desvios pontuais de português de Portugal e ortografia AO90** — [CLAUDE.md:11](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L11), [docs/direcao-artistica.md:66](file:///Users/carlos/Projets/aperture-quiz/docs/direcao-artistica.md#L66) e [docs/decisoes.md:14](file:///Users/carlos/Projets/aperture-quiz/docs/decisoes.md#L14)
    - **Problema:**
      - [CLAUDE.md:11](file:///Users/carlos/Projets/aperture-quiz/CLAUDE.md#L11): «define **em uma linha**» (em português de Portugal usa-se a contração «**numa linha**», como no resto dos documentos; a forma sem contração soa a brasileirismo).
      - [docs/direcao-artistica.md:66](file:///Users/carlos/Projets/aperture-quiz/docs/direcao-artistica.md#L66): «com **carácter**» (grafia anterior ao AO90; sendo todo o projeto escrito em AO90, no singular grafa-se «**caráter**»).
      - [docs/decisoes.md:14](file:///Users/carlos/Projets/aperture-quiz/docs/decisoes.md#L14): «se comporta **igual** nos dois» (uso adverbial coloquial mais próximo do português do Brasil; em português europeu padrão prefere-se «**da mesma forma**»).
    - **Cenário concreto de falha:** Inconsistência linguística e ortográfica em documentação entregue e avaliada em português de Portugal.
    - **Correção proposta:** Substituir respetivamente por «numa linha», «caráter» e «da mesma forma».

---

### Segredos e dados pessoais (ponto 5)

- Nos oito documentos revistos **não foi encontrado** o código de criação, qualquer segredo/token/palavra-passe nem dado pessoal indevido (constam apenas nomes e números de estudante exigidos na secção 9.1, contas públicas de GitHub e modelos de telemóveis de teste).
- Todos os caminhos de ficheiros e pastas referenciados nos oito documentos existem no repositório (excetuando `docs/protocolo.md`, corretamente assinalado como «quando existir»).
- **Nota de âmbito:** ainda não existem ficheiros comitados no Git (`0 commits`) e, conforme pedido, não foram lidos os scripts nem os restantes ficheiros de `historico-ia/`.

---

### Resumo dos achados por gravidade

- **Crítico:** 0
- **Alto:** 3
- **Médio:** 6
- **Baixo:** 4
