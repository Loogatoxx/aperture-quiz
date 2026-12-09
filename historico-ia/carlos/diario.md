# Diário de bordo — Carlos Gameiro (28504)

Uma entrada por dia de trabalho: contexto, o que se fez, decisões, problemas encontrados, ferramentas de IA usadas e o que fica por fazer. É escrito pelo Claude no fim de cada bloco de trabalho, a partir do que aconteceu na sessão. Os prompts de cada dia estão em [`historico_prompts.md`](historico_prompts.md).

---

## Quarta-feira, 9 de dezembro de 2026 — Preparação

**Contexto.** O docente publicou o enunciado do cliente Android do Quiz Arena (versão 1.1, de 8 de dezembro). O Carlos entregou-o ao Claude e pediu-lhe que dirigisse o projeto, com o método habitual da equipa: histórico de prompts e diário de bordo por pessoa. O Afonso não participou nesta sessão.

**O que se fez**

- Lido o enunciado completo. O Claude explicou o projeto ao Carlos e, a pedido dele, mostrou o Circuito de Energia numa simulação em que o rato faz de inclinação do telemóvel.
- Feitas oito perguntas, uma de cada vez, antes de criar o que quer que fosse; o resumo final foi validado pelo Carlos.
- Verificado o ambiente: conta GitHub, Android Studio, Codex, Antigravity e gerador de áudio local. Confirmado o telemóvel do Carlos ligado por USB (Honor, Android 16, com acelerómetro).
- Criada a pasta do projeto e o repositório Git.
- Adaptadas as bridges do Codex e do Antigravity que a equipa já usava noutro projeto, agora com registo automático de cada chamada. Testadas com um pedido de imagem a cada uma: as duas geraram um PNG de 512 × 512 com fundo transparente.
- Escritos o README, as regras para as três IA (`CLAUDE.md` e `AGENTS.md`), as decisões, o plano por etapas, a direção artística e a descrição das ferramentas.
- Criados os registos de IA: históricos, diários e transcrição integral da sessão.
- Antes do primeiro commit, pedidas duas revisões independentes (ver «Verificação»), corrigido o que encontraram e escritos testes automáticos para os scripts.
- Criado o repositório privado `aperture-quiz` no GitHub, convidado o Afonso e aberta uma sessão nova para a fase de código.

**Decisões**

- Prazo: antes do Natal; partida completa a funcionar a 18 de dezembro.
- Telemóveis de teste: Honor Magic8 Lite (Carlos) e Pocophone F1 (Afonso); `minSdk` 26.
- Não há defesa oral: o Claude avança depressa e os diários servem de registo.
- Autor de cada commit: quem escreveu o prompt; o outro é sempre coautor.
- Estética inspirada no nível «Aperture» do Geometry Dash, com dois temas (papel e céu noturno), sobre uma estrutura funcional.
- Os gráficos são imagens geradas pelo Codex e pelo Antigravity. O Claude tinha proposto desenhá-los em código; o Carlos corrigiu-o.
- Som e música entram, gerados de raiz.
- Repositório privado com o nome Aperture Quiz; autonomia total do Claude no Git, por ser um projeto privado de que o Carlos é o responsável.

A lista completa, com o porquê de cada decisão, está em [`docs/decisoes.md`](../../docs/decisoes.md).

**Verificação**

- **Documentos, pelo Antigravity** (`gemini-4-neon-xhigh`): 13 achados. O mais importante: a lista de requisitos do enunciado em `CLAUDE.md` e a lista de verificação em `AGENTS.md` estavam incompletas (faltavam, por exemplo, o campo `answer` em vez de `option_id`, `activated` como número inteiro, a recuperação da classificação final por HTTP e os erros de sala cheia e sessão terminada). Corrigidos 12; o décimo terceiro propunha trocar «carácter» por «caráter», mas a primeira forma é a habitual em Portugal e ficou.
- **Scripts, pelo Codex** (`gpt-6.2-astra`), em duas rondas. A primeira encontrou 15 problemas: formas de um termo reservado escapar ao bloqueio do commit (linha começada por `+`, ficheiro binário), chamadas a uma bridge interrompidas sem registo, registos em bruto visíveis para o Git antes de limpos. Os scripts foram reescritos. A segunda ronda confirmou 4 achados resolvidos e apontou casos-limite nos restantes (nomes de ficheiros, corridas entre processos, cadeado do índice, proveniência dos prompts); seguiu-se uma última ronda de correções.
- **Testes automáticos**: 115 casos (83 para as bridges e o commit, 32 para a exportação das conversas), com ferramentas falsas, sem gastar quota. Estão em `scripts/testes/`. A última ronda de correções foi verificada por estes testes e não por uma terceira revisão.
- **Transcrição**: ao relê-la, o Claude encontrou no histórico de prompts um pormenor que não constava da conversa (tinha sido escrito de memória) e corrigiu-o. A regra passou a estar em `CLAUDE.md`: os resumos escrevem-se a partir do que foi realmente dito.

**Problemas encontrados**

- O servidor real não coincide com o enunciado: a lista de níveis usa `title` e `rounds` onde o enunciado diz `name` e `rounds_count`. Ficou decidido que manda o servidor e que a primeira etapa de código é gravar as mensagens reais.
- O disco do Mac tem 11 GB livres. Não se instala emulador; os testes fazem-se nos telemóveis.
- O código de criação de salas dado pelo docente não pode ir para o repositório. Na aplicação será um campo a preencher; os scripts bloqueiam-no nos commits e omitem-no das transcrições.
- O registo interno do Antigravity contém dados da conta; a bridge guarda só a resposta do modelo.
- A aplicação Claude não guarda o texto exato de algumas mensagens curtas de progresso: guarda um resumo. A transcrição apresenta esses resumos como tal.
- A preparação demorou bastante mais do que o previsto, por causa das duas rondas de revisão dos scripts.

**Limitações aceites nos scripts** (assinaladas pelo Codex e deixadas assim de propósito)

- Um erro anterior ao envio do pedido (ferramenta por instalar, modelo desconhecido) não gera linha no índice das bridges, porque nenhuma IA chega a ser chamada.
- Numa revisão do Antigravity, a pasta `rascunhos/` fica fora da verificação «nada foi alterado», para que as chamadas de escrita possam correr em paralelo.
- Se uma revisão for interrompida à força, essa verificação não chega a correr; a chamada fica registada como interrompida.

**Conceitos explicados ao Carlos**

- Acelerómetro: sensor que mede a inclinação do telemóvel (o mesmo que roda o ecrã).
- HTTP e WebSocket: pedidos pontuais contra uma ligação que fica aberta para o servidor avisar todos ao mesmo tempo.
- `minSdk`: versão mínima de Android que a aplicação aceita; escolhe-se pelo aparelho mais antigo a suportar.

**Ferramentas de IA.** Claude Code (Claude Fable 5.2) conduziu a sessão e escreveu todos os ficheiros. O Codex (`gpt-6.2-sol`) e o Antigravity (`gemini-4-neon-medium`) geraram uma imagem de teste cada um; o Codex (`gpt-6.2-astra`) reviu os scripts duas vezes e o Antigravity (`gemini-4-neon-xhigh`) reviu os documentos. O Carlos respondeu às perguntas e validou. Todas as chamadas estão em [`../bridges/INDICE.md`](../bridges/INDICE.md).

**Por fazer**

- Etapa E1 do plano: gravar o protocolo real do servidor.
- Ligar o Pocophone F1 do Afonso por USB quando houver um ecrã para ver.
- O Afonso tem de aceitar o convite do GitHub para o repositório.
