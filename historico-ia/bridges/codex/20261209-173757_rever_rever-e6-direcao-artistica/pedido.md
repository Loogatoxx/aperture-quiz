MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão — etapa E6 (direção artística)

## Contexto

Aplicação Android nativa (Kotlin + Jetpack Compose), cliente de jogador do Quiz Arena. As etapas anteriores (rede, máquina de estados, ecrãs simples, Circuito de Energia) já foram revistas e publicadas. A etapa E6 dá o aspeto final: `docs/direcao-artistica.md` descreve a intenção (carta celeste em papel no tema claro, céu noturno no escuro; um só sistema com duas paletas; nada de aspeto «feito por IA») e `docs/decisoes.md` (n.os 44 e 45) explica como as imagens entram.

O que mudou (está tudo na pasta de trabalho, ainda sem commit):

- **Tema:** `ui/tema/Cores.kt` (duas paletas), `Tipografia.kt`, `Tema.kt`; `app/src/test/.../ui/tema/CoresTest.kt` mede o contraste.
- **Imagens geradas** em `app/src/main/res/drawable-nodpi/`: todas a uma só cor (preto com transparência), pintadas pela aplicação com `ColorFilter.tint`. Peças do circuito (`no_apagado`, `no_aceso`, `visor`, `anel`, `meta_fechada`, `meta_aberta`, `esfera`), ícones (`icone_*`), ilustrações (`ilustracao_*`), ícone da aplicação (`icone_app`) e dois padrões de fundo só com o traço (`fundo_orbitas`, `arena_carta`).
- **Arena:** `ui/ecras/EcraCircuito.kt` desenha as imagens no `Canvas`, à escala do raio que o servidor envia.
- **Componentes:** `ui/componentes/Base.kt` (`Icone`, `Ilustracao`, `BotaoDeSair`, `FundoDaAplicacao`), `Temporizador.kt`.
- **Ecrãs:** `ui/ecras/EcraInicial.kt` (deixou de receber o ViewModel: recebe `FormularioDeEntrada` e ações), `EcrasDeSala.kt`, `EcrasDeRonda.kt`, `ui/AppJogo.kt`, `ui/JogoViewModel.kt`.
- **Recursos:** `res/values/colors.xml`, `themes.xml` (e `values-night`), `res/drawable/ic_launcher_foreground.xml`, `res/mipmap-anydpi/ic_launcher.xml`.
- **Pré-visualizações:** `app/src/debug/java/pt/ipt/aperturequiz/ui/Previsoes.kt` (todos os ecrãs nos dois temas).

Em anexo vão seis imagens dos ecrãs, desenhadas a partir dessas pré-visualizações (sem telemóvel): ecrã inicial e circuito no tema claro, lobby, pergunta respondida e fim de ronda no tema escuro, pódio no tema claro. **Não alteres ficheiros.**

## O que procurar, por ordem de importância

**A. Regressões nas regras do enunciado** (`CLAUDE.md`, secção 5). A etapa só devia mudar o aspeto. Confirma que continua a ser verdade: arena em `Canvas` com as coordenadas normalizadas multiplicadas pelo lado; o círculo de cada nó desenhado com o raio que o servidor envia (confere as constantes `CIRCULO_DO_NO`, `ANEL_DA_META` e `DISCO_DA_ESFERA` e a função `peca`); nenhum gesto de toque na arena; texto do servidor sempre como texto simples; botão «Começar Jogo» só para quem criou a sala; nenhuma permissão nova; nenhuma WebView.

**B. Erros de código.** Em especial:
- `FundoDaAplicacao` e `AppJogo`: o `Scaffold` transparente, a cor do conteúdo (`LocalContentColor`), as margens das barras do sistema e do teclado; o mosaico (`ImageShader`) é criado uma vez ou em cada recomposição?
- `EcraCircuito.kt`: alocações dentro do desenho (60 vezes por segundo); `ImageBitmap.imageResource` de oito imagens de 512 px (memória; são recarregadas em cada recomposição?); o recorte em setor do anel (`clipPath` com `arcTo`) nos extremos (fração 0 e 1); linhas entre nós quando os círculos se sobrepõem; números dos nós junto às bordas.
- `Icone` e `Ilustracao`: `painterResource` com PNG grandes mostrados pequenos; cor por omissão; o que o leitor de ecrã lê.
- `ic_launcher_foreground.xml` (um `inset` com `bitmap` e `tint`) e o ícone adaptativo com camada monocromática: funciona da API 26 à 37? O `tint` num `bitmap` dentro de `inset` é respeitado em todas?
- `themes.xml` com `windowBackground`: algum problema com `enableEdgeToEdge()` ou com as barras do sistema (ícones claros sobre fundo claro, por exemplo)?
- `FormularioDeEntrada` e a nova assinatura de `EcraInicial`: algum estado que deixou de ser observado?
- `Previsoes.kt` em `src/debug`: pode partir a compilação da variante final (`release`)?

**C. Design** (com as imagens anexas e `docs/direcao-artistica.md`): hierarquia de cada ecrã (uma ação principal evidente?), legibilidade do texto sobre os fundos com padrão, coerência entre os dois temas, uso do destaque âmbar e do verde-água, alvos de toque, o que parece genérico ou «feito por IA», e o que falta para o ecrã explicar o jogo sem texto. Diz o que mudarias primeiro.

**D. Acessibilidade.** Contraste (o teste `CoresTest` cobre os pares certos? falta algum par que os ecrãs usam de facto, como texto sobre o padrão de fundo ou o número dos nós sobre a carta da arena?), dependência da cor (certo/errado, nó ativo/por ativar), tamanho da letra, leitor de ecrã.

**E. Qualidade.** Código morto ou duplicado depois desta etapa, comentários que já não correspondem ao código, recursos por usar, e português que não seja de Portugal.

## Formato da resposta

Cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha` (ou o nome da imagem), um cenário concreto e a correção proposta. Só o que verificaste. Termina com o resumo dos achados por gravidade.
