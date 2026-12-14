# Histórico de prompts — Afonso Trindade (28292)

Um registo por cada pedido escrito pelo Afonso: o prompt tal como foi escrito, o resumo da resposta do Claude, o que foi modificado e o objetivo. As respostas completas estão na transcrição da sessão, em [`../conversas/`](../conversas/).

---

Sem entradas até 9 de dezembro de 2026. Nas duas sessões desse dia (preparação e desenvolvimento) todos os prompts foram escritos pelo Carlos. A primeira entrada é acrescentada quando o Afonso escrever o seu primeiro prompt.

## Sessão 02 — 10 de dezembro de 2026

Os prompts do Afonso nesta sessão são o 11.º e o 12.º da transcrição (`historico-ia/conversas/2026-12-09_sessao-02_desenvolvimento.md`).

### Prompt 11 — 00:02

**Prompt:**

> Afonso - Agora para melhorar o design tudo o que interface tipo input field , check box , button etc vais gerar os assets originais no tema para ser mais imersivo por enquanto so parece uma applicacao de base com imagens para percer mesmo completo nao pode percer uma applicacao onde addicionamos so imagens o texto cada detalhe é importante temos mostrar e valorizar o trabalho mostrar o que é possível nível design de fazer porque o design e a imersão de uma app onde objetivo é de ficar o mais tempo e nao fechar logo é o mais importante até podes modificar a font da letra com uma font personalizada a unica regra é que tudo tem que estar coerente ao design que decidimos ao inicio boa sorte para alterar e adicionar esses detalhes todos

**Resposta (resumo):** O Claude releu o guia de direção artística e perguntou que letras usar, com três propostas; a equipa escolheu Cinzel para os títulos e Spectral para o texto, o que autorizou a descarga de quatro ficheiros de letra e duas licenças do repositório oficial do Google Fonts (0,95 MB). Pediu ao Antigravity nove ornamentos a uma só cor; vieram oito, e a lua foi pedida ao Codex, porque a quota de imagens do Antigravity se esgotou. Escreveu os componentes próprios (campo de texto com os cantos de visor em foco, botão em placa gravada, opção com astro que acende, seletor, interruptor com um planeta entre a lua e o sol, caixa de visto, molduras de carta, título com filete, roda de espera, diálogo, temporizador em escala graduada) e aplicou-os a todos os ecrãs, vendo o resultado no telemóvel nos dois temas. O trabalho foi interrompido pelo limite de utilização antes dos testes, da revisão e do commit.

**Modificações:** As do Prompt 12, que concluiu este pedido.

**Objetivo:** Tornar a interface imersiva e coerente com a direção artística: componentes e letra próprios, em vez dos do Material sem alterações.

### Prompt 12 — 00:50 (o trabalho recomeçou à 01:11, quando o limite de utilização voltou)

**Prompt:**

> Sim, continua

(Resposta à pergunta do Claude «Continuo o novo design quando o limite voltar?».)

**Resposta (resumo):** O Claude retomou o trabalho. Deu uso às duas imagens que faltava usar: os louros passaram a emoldurar o lugar do jogador no pódio e a rosa dos ventos ficou no centro da roda de espera. Ao ver uma partida no telemóvel deu com um defeito da letra dos títulos: na Cinzel o 1 é igual à letra I e o 0 igual à letra O («10» lia-se «IO»), em qualquer das variantes que a letra traz; por isso os algarismos passaram todos para a Spectral, também dentro dos textos em versaletes. Percorreu todos os ecrãs nos dois temas e com a letra do sistema a dobrar, passou a interface pela skill de revisão de acessibilidade (alvos de toque, papéis e estados lidos no próprio telemóvel) e pediu a revisão ao Codex, com onze capturas em anexo: nada crítico nem alto, três achados médios e cinco baixos, todos seguidos. Os principais: a coroa e o destaque «és tu» só aparecem quando se sabe ao certo quem é o jogador; as opções de resposta voltaram a anunciar-se como botões; o interruptor de som passou a ter nas pontas os ícones de altifalante, em vez de um sol e uma lua, que diziam «tema» e não «som»; o temporizador deixou de trabalhar em segundo plano. A verificação das correções pelo Codex deu os oito achados por resolvidos e trouxe mais três (um médio e dois baixos), também seguidos: as listas pedidas por HTTP depois de o jogo acabar mostram-se sem lugares nem estrela, porque lhes podem faltar jogadores. No fim: 291 testes a passar, lint sem erros, tudo visto no telemóvel nos dois temas.

**Modificações:** `app/src/main/res/font/` (cinco ficheiros de letra), `docs/licencas/` (três licenças), `app/src/main/res/drawable-nodpi/` (nove ornamentos novos), `ui/tema/Tipografia.kt`, `ui/componentes/` (`Molduras.kt` e `Controlos.kt` novos; `Base.kt`, `Classificacao.kt` e `Temporizador.kt` alterados), `ui/ecras/` (`EcraInicial.kt`, `EcrasDeSala.kt`, `EcrasDeRonda.kt`, `EcraCircuito.kt`), `ui/AppJogo.kt`, `modelo/Modelos.kt` (`lugarDe`), `res/values/strings.xml`; testes `TipografiaTest.kt` (novo), `ModelosTest.kt` e `CoresTest.kt`; `docs/decisoes.md` (n.º 58), `docs/direcao-artistica.md`, `docs/plano.md`, `README.md`.

**Objetivo:** Acabar, verificar e publicar a segunda passagem da direção artística.

### Prompt 13 — 10 de dezembro de 2026

**Prompt** (com uma imagem: quatro capturas da aplicação, com a barra ornamental por baixo dos títulos riscada a vermelho):

> peut tu enlever cette barre u que je trouve ça ce centre pas et je le a trouve en trop

**Tradução (PT):**

> Podes tirar esta barra? Acho que não fica centrada e acho-a a mais.

**Resposta (resumo):** O Claude tirou o filete com rosa dos ventos de baixo de todos os títulos (o componente `Titulo` passou a ser só o texto em versaletes) e retirou da aplicação a imagem `ornato_divisor.png`, que deixou de ter uso. Atualizou a decisão n.º 58 e o guia de direção artística. 291 testes a passar, lint sem erros; visto no telemóvel em todos os ecrãs (ver o prompt seguinte).

**Modificações:** `ui/componentes/Molduras.kt`, `res/drawable-nodpi/ornato_divisor.png` (removido), `docs/decisoes.md`, `docs/direcao-artistica.md`.

**Objetivo:** Títulos mais limpos, sem um enfeite desalinhado.

### Prompt 14 — 10 de dezembro de 2026

**Prompt:**

> puis fais moi une planche avec tout les ecran

**Tradução (PT):**

> Depois faz-me uma prancha com todos os ecrãs.

**Resposta (resumo):** O Mac tinha reiniciado e a pasta temporária com as ferramentas de teste desaparecera; o Claude refê-las (com a verificação da janela em foco antes de cada toque) e jogou duas partidas no telemóvel contra o servidor de ensaio, uma no tema claro e outra no escuro, tirando 19 capturas: ecrã inicial, avisos (sala inexistente, sala cheia), criar sala, lobby, confirmação de saída, circuito, pergunta, resposta enviada, fins de ronda (circuito, certa, errada), tipo não suportado, sessão terminada e pódio. Montou a prancha com um pequeno programa em Swift, com as letras da própria aplicação nas legendas: `rascunhos/planche_ecras.png` (fora do Git) e uma versão mais leve.

**Modificações:** Nenhuma no repositório (a prancha fica em `rascunhos/`).

**Objetivo:** Ver de uma vez o aspeto de todos os ecrãs.

### Prompt 15 — 10 de dezembro de 2026

**Prompt:**

> Sim, foi o Afonso

(Resposta à pergunta do Claude sobre a autoria dos Prompts 13 e 14, escritos em francês.)

**Resposta (resumo):** O Claude confirmou que o registo e os commits dos dois pedidos ficam em nome do Afonso, como estavam, e não mudou mais nada.

**Modificações:** Só este registo.

**Objetivo:** Confirmar a autoria dos dois últimos pedidos.


### Prompt 16 — 10 de dezembro de 2026

**Prompt:**

> ºcomo se faz o codigo de criacao

**Resposta (resumo):** O Claude explicou que o código de criação não se gera: é dado pelo docente no anexo do enunciado (ficheiro local, fora do Git) e nunca fica no código, na documentação nem nos registos. Na aplicação, escolhe-se um nível em «Criar sala», escreve-se o código no campo «Código de criação» (escondido por omissão) e a aplicação envia-o em `POST /api/sessions` como `code`, junto com `level_id`; se o servidor responder 403, aparece «Código de criação inválido». Lembrou a diferença para o código da sala (5 caracteres), que é o servidor que gera e devolve ao criar a sala, e que o código de criação sai do campo mal a sala é criada.

**Modificações:** Só este registo.

**Objetivo:** Perceber de onde vem o código de criação e como se usa na aplicação.

### Prompt 17 — 14 de dezembro de 2026

**Prompt:**

> je crois maintenant il y a le code comment je fais maintenant sur mon app

**Tradução (PT):**

> Acho que agora já há o código. Como é que faço agora na minha aplicação?

**Resposta (resumo):** O Claude confirmou que o anexo do enunciado tem o código de criação, sem o mostrar, e que a release v0.1.0 no GitHub já tem a última versão da aplicação. O telemóvel não estava ligado por USB, por isso não deu para ver que versão está instalada. Explicou os passos: abrir o anexo do enunciado, escrever o nome, escolher «Criar sala» e o nível, escrever o código no campo «Código de criação», criar a sala, passar o código da sala (5 caracteres) aos outros jogadores e carregar em «Começar Jogo» quando todos estiverem no lobby. Explicou também o que fazer se aparecer «Código de criação inválido».

**Modificações:** Só este registo.

**Objetivo:** Criar uma sala no servidor real a partir da aplicação.
