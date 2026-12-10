MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão — componentes e letra próprios (direção artística, segunda passagem)

## Contexto

Aperture Quiz: cliente Android (Kotlin + Jetpack Compose) do jogo Quiz Arena. As regras do projeto estão em `CLAUDE.md` (secção 5: requisitos do enunciado; secção 7: direção artística) e o guia visual em `docs/direcao-artistica.md`.

O Afonso pediu que a interface deixasse de parecer «uma aplicação de base com imagens»: componentes e letra próprios, coerentes com a direção artística decidida no início. O Claude fez essa passagem. **As alterações estão na pasta de trabalho, ainda sem commit: `git status` e `git diff` mostram tudo.**

O que mudou (decisão n.º 58 em `docs/decisoes.md`; secção «Segunda passagem» em `docs/direcao-artistica.md`):

- **Letra:** `ui/tema/Tipografia.kt` (Cinzel, Spectral, JetBrains Mono, em `res/font/`; licenças em `docs/licencas/`). Na Cinzel os algarismos confundem-se com letras, por isso `comAlgarismosLegiveis()` passa-os para a Spectral.
- **Componentes novos:** `ui/componentes/Controlos.kt` (`CampoDeTexto`, `BotaoPrincipal`, `BotaoSecundario`, `OpcaoDeResposta`, `Astro`, `Seletor`, `InterruptorCeleste`, `CaixaDeVisto`) e `ui/componentes/Molduras.kt` (`Moldura`, `Titulo`, `Filete`, `RodaDeEspera`, `Cabecalho`, `DialogoDeConfirmacao`, e as funções de desenho `cantos`, `imagem`, `quadrante`).
- **Componentes alterados:** `ui/componentes/Base.kt` (`FaixaDeLigacao`), `Classificacao.kt`, `Temporizador.kt`.
- **Ecrãs:** `ui/ecras/EcraInicial.kt`, `EcrasDeSala.kt` (inclui `LugarDoJogador`, com `List<Pontuacao>.lugarDe` em `modelo/Modelos.kt`), `EcrasDeRonda.kt`, `EcraCircuito.kt` (só o título), `ui/AppJogo.kt` (diálogo de saída e avisos discretos).
- **Imagens novas:** nove ornamentos em `res/drawable-nodpi/` (`estrela`, `sol`, `lua`, `visto`, `louros`, `icone_aviso`, `rosa_dos_ventos`, `ornato_canto`, `ornato_divisor`).
- **Testes:** `CoresTest` (pares de cores dos componentes novos), `TipografiaTest`, `ModelosTest` (`lugarDe`).

Em anexo vão onze capturas tiradas num telemóvel real (Honor, 1200 × 2640), com a versão final: ecrã inicial, campo em foco, criar sala, lobby, diálogo de saída, circuito, resposta enviada, fim de ronda e pódio (tema claro); aviso de sala inexistente (tema escuro); lobby com a letra do sistema a dobrar.

Já verificado pelo Claude: 290 testes unitários a passar, lint sem erros, três mutações das funções novas apanhadas; todos os ecrãs vistos no telemóvel nos dois temas e com a letra a dobrar.

## Quatro tarefas distintas

**1. Erros no código dos componentes.** Lê `Controlos.kt`, `Molduras.kt`, `Temporizador.kt`, `Classificacao.kt` e o que mudou nos ecrãs.

- `CampoDeTexto` (com `BasicTextField` e `BasicSecureTextField` e um `TextFieldDecorator`): o rótulo e a ajuda chegam ao leitor de ecrã como chegavam com o `OutlinedTextField` do Material? O campo de segredo continua a esconder o texto ao leitor de ecrã e a não deixar copiar? Algum problema com o foco, o cursor, o teclado ou a transformação de entrada (`SoCodigoDeSala`)?
- `OpcaoDeResposta`: a regra do enunciado é «enviar uma única vez, com os botões bloqueados de imediato». O `Surface(onClick, enabled = ativa && !escolhida)` mantém isso? A opção escolhida continua a ser anunciada como «a tua resposta»?
- `Seletor`, `InterruptorCeleste`, `CaixaDeVisto`, `Astro`: os papéis e estados que o leitor de ecrã ouve (`Role.RadioButton`, `Role.Switch`, `Role.Checkbox`, selecionado/marcado) continuam certos? Algum alvo de toque abaixo de 48 dp?
- `Moldura` e as funções `cantos`/`imagem`/`quadrante`: o espelhamento dos quatro cantos está certo? Desenhar fora dos limites (as estrelas e os cantos do visor) pode ser cortado por algum contentor? Algum custo de desempenho que valha a pena tratar (por exemplo, `ColorFilter.tint` criado a cada desenho durante uma animação, `ImageBitmap.imageResource` em cada campo)?
- `DialogoDeConfirmacao` com `BasicAlertDialog`: fecha ao tocar fora e com o botão de voltar, como o `AlertDialog` que substituiu? O leitor de ecrã anuncia-o como diálogo? O texto com `weight(1f, fill = false).verticalScroll` dentro da coluna da moldura está certo?
- `Temporizador` (`EscalaDoTempo`) e `RodaDeEspera`: algum problema com as animações (recomposições a mais, animação infinita com a aplicação em segundo plano)?
- `LugarDoJogador` e `lugarDe`: o lugar mostrado pode enganar em algum caso (empates, nomes repetidos, pódio recuperado por HTTP sem o próprio jogador)? Respeita «pontuações: mostrar apenas o que o servidor envia; nunca recalcular»?
- `Tipografia.kt`: `Font(R.font.cinzel, weight, variationSettings = FontVariation.Settings(FontVariation.weight(...)))` funciona a partir da API 26 (o `minSdk`)? `comAlgarismosLegiveis` tem algum caso em que estrague o texto?

**2. Conformidade com o enunciado** (`CLAUDE.md`, secção 5). Alguma regra afetada por esta passagem? Em particular: texto do servidor sempre como texto simples; a correção só no fim da ronda; ecrã bloqueado na vertical; nenhuma WebView; só a permissão `INTERNET`; o controlo do circuito só por acelerómetro.

**3. Crítica do aspeto**, a partir das capturas em anexo e de `docs/direcao-artistica.md` (incluindo «O que evitar»). O conjunto é coerente com a direção decidida (carta celeste em papel, céu noturno, traço fino, um só destaque)? Há algum componente que destoe, que pese demais, que se leia mal ou que pareça decoração sem função? A hierarquia de cada ecrã continua clara (uma ação principal evidente)? Aponta só o que mudarias, com o ecrã e o motivo.

**4. Coerência entre documentos e código.** `docs/decisoes.md` (n.º 58 e a nota na n.º 45), `docs/direcao-artistica.md` (secção «Segunda passagem»), `README.md` («Direção visual e créditos» e a estrutura do repositório) e `docs/licencas/` dizem o que o código faz? As três letras e as nove imagens estão todas creditadas, e nenhuma fica por usar?

## Formato da resposta

Cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha` (ou o nome da captura), um cenário concreto e a correção proposta. Só o que verificaste no código ou nas imagens. Termina com o resumo por gravidade.
