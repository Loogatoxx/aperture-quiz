# Direção artística

Ponto de partida para o aspeto e o som da aplicação. Este documento fixa o que a equipa já decidiu e propõe o resto; as propostas (assinaladas como tal) fecham-se na etapa E6, com imagens de teste à frente dos olhos.

## A referência

O nível «Aperture», criado por chunlv1 no Geometry Dash, é sobre astronomia e fotografia. O que se aproveita dele é o **ambiente**, não os elementos:

- cartas celestes com órbitas e círculos concêntricos em traço fino;
- astros luminosos ligados por linhas, como constelações;
- cantos de visor de câmara a enquadrar um ponto de interesse;
- letra serifada em versaletes e pequenas marcas de bússola e de escala;
- alternância entre secções claras, cor de papel, e secções de céu noturno.

Em `referencias/aperture/` (pasta local, fora do Git) estão 26 imagens tiradas do vídeo do nível e um mosaico. Servem para ver o ambiente. **Nada delas é copiado**: nem o cubo do jogador, nem o ecrã de fim de nível, nem ilustrações, personagens ou música.

## Como a referência se traduz no jogo

| Ideia da referência | Na aplicação |
|---|---|
| Carta celeste com órbitas | A arena do Circuito de Energia |
| Astros ligados em constelação | Os nós de energia, ligados pela ordem em que têm de ser ativados |
| Pequeno planeta | A esfera que o jogador controla com a inclinação |
| Cantos de visor a enquadrar um astro | O alvo atual; o visor «foca» enquanto a esfera aguenta o tempo de permanência |
| Abertura de um diafragma | A meta final |
| Versaletes serifadas, marcas de bússola | Títulos, código da sala, número da ronda, cronómetro |

A metáfora tem de explicar o jogo sem texto: quem olha para a arena percebe qual é o próximo nó, quais já estão acesos e onde é a meta.

## Decisões fechadas

1. **Estrutura funcional.** A hierarquia de cada ecrã é a de uma aplicação utilitária: uma ação principal evidente, texto legível, alvos de toque grandes. A estética veste essa estrutura, não a substitui.
2. **Dois temas, um sistema.** As formas, os espaçamentos e a letra são iguais nos dois; só mudam as cores e as texturas.
   - **Tema claro, «carta celeste»:** fundo cor de papel, traços a tinta, órbitas pontilhadas.
   - **Tema escuro, «céu noturno»:** azul muito escuro, linhas claras e finas, astros com luz própria.
3. **Gráficos gerados.** Fundos, esfera, nós, meta, molduras, ícones e ilustrações são imagens geradas pelas bridges. O código coloca-as nas coordenadas que o servidor envia e anima-as (mover, rodar, revelar, desvanecer). A arena é um `Canvas` do Compose que desenha essas imagens: o enunciado avalia a tradução das coordenadas para o `Canvas`, e isso não muda.
4. **Som e música gerados de raiz**, com botão de som no ecrã inicial e respeito pelo modo silencioso do telemóvel.
5. **Tudo original.**

## O que evitar

É o que faz uma aplicação parecer feita por uma IA sem direção:

- gradientes roxos e néon, brilhos e reflexos em tudo;
- emojis na interface;
- cartões todos iguais, todos com o mesmo peso visual;
- ilustrações com pormenores sem função ou texto dentro da imagem;
- mais de uma cor de destaque por ecrã;
- textos genéricos («Bem-vindo!», «Vamos começar!») em vez de dizer ao jogador o que fazer.

## Propostas a fechar na etapa E6

**Paleta (proposta).** Poucas cores, com função fixa:

| Função | Tema claro (papel) | Tema escuro (céu) |
|---|---|---|
| Fundo | papel quente, quase branco | azul-noite profundo, não roxo |
| Traço e texto | tinta escura, ligeiramente azulada | branco suave |
| Linhas secundárias | sépia claro | azul-acinzentado |
| Destaque único (alvo atual, ação principal) | âmbar escuro | âmbar luminoso |
| Estado «ativado» | verde-água escuro | verde-água claro |
| Erro | vermelho-tijolo | vermelho suave |

Os valores exatos escolhem-se com contraste medido (texto normal com razão mínima de 4,5 para 1), nos dois temas.

**Tipografia (proposta).** Uma letra serifada com carácter para títulos, código da sala e números grandes; uma letra sem serifa muito legível para o resto. Só tipos com licença livre (por exemplo, SIL Open Font License), incluídos na aplicação.

**Lista de assets (proposta).** Cada um nos dois temas, salvo indicação:

- fundo da arena e fundo dos restantes ecrãs;
- esfera do jogador;
- nó de energia em três estados: por ativar, alvo atual, ativado;
- meta em dois estados: fechada (enquanto faltam nós) e aberta;
- cantos de visor e anel de progresso do tempo de permanência;
- linha de ligação entre nós;
- ícones: som ligado e desligado, sair, anfitrião, jogador, certo, errado;
- ilustrações: ecrã de entrada, espera, pódio;
- ícone da aplicação (primeiro plano e fundo, para o ícone adaptativo do Android).

**Som (proposta).** Ambiente calmo de observatório, nunca estridente:

- faixa de fundo curta, em ciclo, com volume baixo;
- efeitos: tocar numa opção, resposta enviada, nó ativado, tempo de permanência a decorrer, meta concluída, fim de ronda (certo e errado), pódio.

Formato `.ogg`, volume normalizado entre ficheiros. Gerados localmente com o Audio Studio (modelo Stable Audio); a licença do modelo tem de ser confirmada e citada no README antes da entrega. *(Esta era a proposta. O que se fez, e porquê foi diferente, está mais abaixo, em «O que ficou na etapa E7».)*

## Como se produz um asset

1. O Claude escreve o pedido num ficheiro em `rascunhos/pedidos/`, com o tema, o estado, o tamanho e o que evitar.
2. A bridge (`scripts/agy_bridge.sh` ou `scripts/codex_bridge.sh`) gera a imagem em `rascunhos/` e regista o pedido e a resposta em `historico-ia/bridges/`.
3. O Claude confirma formato, tamanho, transparência e coerência com os restantes assets. Em caso de dúvida pede uma segunda opinião à outra bridge: no Codex a imagem vai como anexo do pedido; no Antigravity escreve-se no pedido o caminho da imagem em `rascunhos/`.
4. Só o que passa é copiado para os recursos da aplicação e entra no Git.

## O que ficou na etapa E6

As propostas acima fecharam-se assim (9 de dezembro de 2026):

- **Paletas.** Os valores estão em `app/src/main/java/pt/ipt/aperturequiz/ui/tema/Cores.kt`: papel `#F4EEDF` e tinta `#1C2633` no tema claro; céu `#0E1726` e luz suave `#ECE7DA` no escuro; destaque âmbar (`#8C5A00` e `#F2B84B`), verde-água para o que está ativado ou certo (`#1F6B63` e `#7FD1C3`), vermelho-tijolo para erros. O contraste de cada par usado nos ecrãs é medido por um teste (`CoresTest`).
- **Traço dos fundos.** O padrão de órbitas e a carta da arena têm cores próprias em cada tema (dourado pálido e sépia claro no papel, azul-acinzentado no céu), com dois limites: o padrão dos ecrãs é ténue ao ponto de o texto manter 4,5 para 1 mesmo em cima de uma linha; a carta da arena, onde não há texto solto, pode ver-se mais, desde que as peças mantenham 3 para 1 em cima das linhas dela (decisão n.º 47).
- **Tipografia.** Letra serifada do Android nos títulos, códigos e números; letra sem serifa do telemóvel no resto. A exceção é o código da sala no lobby, em letra de largura fixa, para se ditar sem enganos. Nenhum ficheiro de letra incluído. *(Mudou na segunda passagem: ver mais abaixo.)*
- **Formas.** Cantos pouco arredondados (2 a 12 dp): molduras de carta, não bolhas.
- **Imagens a uma só cor.** As peças são geradas em preto sobre fundo transparente e a aplicação pinta-as com a cor do tema. Uma imagem serve os dois temas e as cores são exatamente as da paleta (decisão n.º 44). As exceções, desde 14 de dezembro, são os sóis das escolhas e dos nós e a meta do circuito, a cores (ver a terceira passagem).

### Imagens da aplicação e de onde vieram

Todas estão em `app/src/main/res/drawable-nodpi/`. O pedido exato e a resposta de cada geração estão em `historico-ia/bridges/` (a pasta indicada na última coluna).

| Ficheiro | O que é | Onde aparece | Gerada por | Registo |
|---|---|---|---|---|
| `visor.png`, `anel.png`, `meta_fechada.png` | Cantos de visor, anel graduado da permanência, diafragma fechado (este, substituído a 14 de dezembro pela versão a cores) | Arena do circuito | Antigravity (os nós desta geração, `no_apagado.png` e `no_aceso.png`, foram substituídos pelos sóis a 14 de dezembro) | `antigravity/20261209-171020_escrever_e6-circuito` |
| `meta_aberta.png` | Diafragma aberto (a meta depois de concluída; substituído a 14 de dezembro pela versão a cores) | Arena do circuito | Codex, com a meta fechada em anexo como referência | `codex/20261209-172800_escrever_e6-meta-aberta` |
| `esfera.png` | Pequeno planeta com anel: a peça que o jogador move | Arena do circuito | Antigravity | `antigravity/20261209-171649_escrever_e6-icones` |
| `icone_certo.png`, `icone_errado.png`, `icone_jogador.png`, `icone_criador.png`, `icone_sair.png` | Ícones | Resultado da ronda, lista de jogadores, aviso de quem criou a sala, botões de sair | Antigravity (reduzidos de 512 para 192 píxeis) | o mesmo |
| `ilustracao_entrada.png`, `ilustracao_espera.png`, `ilustracao_podio.png`, `icone_app.png` | Observatório, esfera armilar, pódio de astros, ícone da aplicação | Ecrã inicial, ecrãs de espera e lobby, pódio (substituída a 14 de dezembro pelas peças do pódio animado), ícone | Antigravity | `antigravity/20261209-172822_escrever_e6-ilustracoes` |
| `fundo_orbitas.png`, `arena_carta.png` | Padrão de órbitas e estrelas; carta celeste com círculos, raios e escala | Fundo de todos os ecrãs; chão da arena | Antigravity (versões em papel, `fundo_papel.png` e `arena_papel.png`); a aplicação usa só o traço, tirado dessas imagens | `antigravity/20261209-173244_escrever_e6-fundos` |

As imagens entram na aplicação no tamanho a que são desenhadas: as peças do circuito foram reduzidas (os nós a 256 píxeis, as metas e o anel a 384, a esfera a 128) e o ícone da aplicação foi centrado numa imagem de 432 píxeis, já com a margem que os ícones do Android pedem à volta do símbolo. As originais, a 512 píxeis, ficam em `rascunhos/e6/`.

Duas notas sobre os fundos. O pedido previa quatro imagens a cores (papel e céu, para os ecrãs e para a arena), mas o gerador de imagens do Antigravity esgotou a quota depois das duas de papel. Em vez de esperar pelas duas de céu, o traço das de papel foi separado do papel (tudo o que é mais escuro do que o tom do papel passa a traço com transparência) e a aplicação pinta-o, com a cor de traço de cada tema, por cima da cor de fundo. Fica uma imagem para os dois temas, como as restantes, e tanto a cor de base como a do traço são da paleta, com o contraste medido. As imagens originais ficam em `rascunhos/e6/`, fora do Git.

Do mesmo lote de ícones vieram `icone_som.png` e `icone_sem_som.png`, que entraram na aplicação com o interruptor de som da etapa E7.

O que é desenhado pela aplicação, e não por imagens: as linhas pontilhadas entre os nós, os números de ordem dos nós (cada um sobre um pequeno disco da cor do fundo, para se ler sem as linhas da carta por trás), o disco da cor do fundo que separa a esfera do que lhe fica por baixo, a barra do tempo e as quatro paredes da arena.

## Segunda passagem: componentes e letra (10 de dezembro de 2026)

A primeira passagem deu à aplicação imagens próprias, mas os controlos continuavam a ser os do Material 3. Nesta, cada controlo passou a ser uma peça do mesmo observatório (decisão n.º 58).

**Letra.** Três letras, todas com licença livre (SIL Open Font License; os textos estão em `docs/licencas/`), incluídas em `app/src/main/res/font/`:

| Letra | Onde se usa | De onde veio |
|---|---|---|
| Cinzel (um ficheiro com todos os pesos) | Títulos, botões e rótulos, em versaletes. As maiúsculas floreadas só no nome da aplicação | Repositório do Google Fonts, 2026-12-10 |
| Spectral (normal, médio e semicarregado) | Todo o texto que se lê e todos os algarismos | Repositório do Google Fonts, 2026-12-10 |
| JetBrains Mono (negro) | O código da sala, no lobby e enquanto se escreve: largura fixa e zero cortado por um traço (a variante `zero` da letra; por omissão leva um ponto) | Vinha com o Android Studio instalado neste Mac |

A Cinzel nunca leva algarismos: nela o 1 é igual à letra I e o 0 quase igual à letra O. Nos textos em versaletes, os algarismos passam para a Spectral.

**Componentes** (`ui/componentes/Controlos.kt` e `Molduras.kt`). O que cada um reaproveita do jogo é o que os liga ao resto:

| Componente | Como é | Imagens que usa |
|---|---|---|
| Campo de texto | Rótulo em versaletes por cima da caixa; em foco, os quatro cantos de um visor fecham-se sobre ela, como no alvo do circuito | `visor.png` |
| Botão principal | Placa de cantos cortados, cheia com o destaque, com um filete por dentro e uma estrela de cada lado; inativo, sem cor e com o filete a tracejado | `estrela.png` |
| Opção de resposta, nível a escolher | Etiqueta de papel com um sol apagado; a escolhida acende-o (sol a cores, ver a terceira passagem) | `sol_apagado.png`, `sol_aceso.png` |
| Interruptor de som | Uma órbita com o altifalante calado numa ponta e o altifalante a soar na outra; o planeta desliza de uma para a outra | `icone_sem_som.png`, `icone_som.png`, `esfera.png` |
| Caixa de visto | Um pequeno quadro com um visto feito à pena | `visto.png` |
| Moldura (avisos, lobby, classificação, diálogo) | Filete duplo, com estrelas ou quadrantes de astrolábio nos cantos. No diálogo, a resposta que não estraga nada («Ficar na sala») tem contorno e a outra é só texto | `estrela.png`, `ornato_canto.png`, `icone_aviso.png` |
| Título | Versaletes, sem enfeite por baixo (o filete com rosa dos ventos que lá estava saiu a pedido da equipa: desalinhado com o texto e a mais) | — |
| Roda de espera | O anel graduado do circuito a rodar à volta de uma rosa dos ventos | `anel.png`, `rosa_dos_ventos.png` |
| Temporizador | Escala de vinte divisões; o planeta marca o instante e deixa para trás o tempo gasto | `esfera.png` |
| Lugar no pódio | O lugar do jogador dentro de uma coroa de louros. Só no fim de um jogo que ele acabou ligado, e só se o nome dele aparecer uma única vez na lista | `louros.png` |

**Imagens novas**, todas em `app/src/main/res/drawable-nodpi/`, a uma só cor e pintadas pela aplicação com a cor do tema:

| Ficheiro | O que é | Gerada por | Registo |
|---|---|---|---|
| `estrela.png` (96 × 96 píxeis), `visto.png` (128 × 128), `icone_aviso.png` (192 × 192), `louros.png` (256 × 256), `rosa_dos_ventos.png` (384 × 384), `ornato_canto.png` (224 × 224) | Estrela de quatro pontas, visto, sinal de aviso, coroa de louros, rosa dos ventos, quadrante de astrolábio | Antigravity | `antigravity/20261210-001307_escrever_e6b-ornamentos` |

Foram reduzidas ao tamanho a que são desenhadas (o quadrante, recortado à volta do desenho). Um oitavo ornamento, o filete com rosa dos ventos (`ornato_divisor.png`), esteve por baixo dos títulos e saiu a pedido da equipa. As originais, a 512 píxeis, ficam em `rascunhos/e6b/`.

Duas imagens foram geradas e ficaram de fora: um sol (no mesmo pedido ao Antigravity) e uma lua (pedida ao Codex, `codex/20261210-001820_escrever_e6b-lua`, porque a quota de imagens do Antigravity tinha acabado). Eram para as pontas do interruptor de som, mas a revisão apontou, com razão, que um sol e uma lua dizem «tema claro e escuro», não «som»: as pontas ficaram com os dois ícones de altifalante que a aplicação já tinha.

O que a aplicação traça, além do que já traçava: os filetes retos das molduras, o contorno dos campos e das opções, as divisões da escala do tempo e o disco da cor do fundo que fica por baixo do planeta no interruptor e no temporizador (para a linha não o atravessar). Tudo o que tem desenho é imagem.

## O que ficou na etapa E7 (som)

A proposta de som acima fechou-se assim (9 de dezembro de 2026), com uma diferença: os sons não vieram do Audio Studio, mas de um script do projeto que os calcula (decisão n.º 51). Ainda ninguém os ouviu num telemóvel.

| Ficheiro (`app/src/main/res/raw/`) | Quando toca | Como soa |
|---|---|---|
| `som_toque.wav` | Ao tocar numa opção | Um toque seco e muito curto |
| `som_enviado.wav` | Quando o servidor confirma que recebeu a resposta; e ao ligar o som no ecrã inicial | Duas notas rápidas a subir, baixinho |
| `som_no.wav` | Quando um nó do circuito fica ativado | Uma nota de sino, mais aguda de nó para nó |
| `som_meta.wav` | Quando o circuito é concluído | Quatro notas a subir, que ficam a soar juntas |
| `som_certo.wav` | No fim da ronda, com a resposta certa | Duas notas claras, a segunda mais aguda |
| `som_errado.wav` | No fim da ronda, com a resposta errada ou o circuito por concluir | Duas notas a descer, graves e abafadas |
| `som_podio.wav` | Quando o jogo acaba e aparece o pódio | Uma subida mais comprida, que acaba num acorde |
| `musica_fundo.wav` | Nas esperas: lobby, entre rondas e pódio | Acordes lentos com sinos soltos por cima; 24 segundos, em ciclo |

Cada momento tem um som só: uma resposta confirmada no mesmo instante em que é dada soa uma vez, e um circuito concluído não volta a soar no fim da ronda (já soou quando a meta ficou feita).

O que a proposta previa e não entrou: um som durante o tempo de permanência num nó. O anel a encher já o mostra, e um som contínuo por cima da ronda cansava.

Todos os sons usam as mesmas cinco notas, para soarem bem uns com os outros, e a música é o mais baixo de todos. Quando há som e quando não há está na decisão n.º 52.

## Terceira passagem: sóis, camadas e movimento (14 de dezembro de 2026)

Pedido do Carlos: os sóis estavam «planos, sem pormenor» ao lado do resto; os ecrãs obrigavam a deslocar; o fundo e a interface deviam ser camadas separadas (como na aplicação de revisões de fotografia dele), com animações, sem mudar a direção artística. Decisões n.º 60 e 61.

**Sóis a cores.** Os nós do circuito e o astro das escolhas são agora dois sóis de gravura, gerados pelo Codex: o apagado em estanho (cinzento-azulado) e o aceso em ouro, com contorno a tinta `#1C2633`, disco com dois anéis e dezasseis raios (oito retos, oito em chama). São a exceção à regra das imagens a uma só cor: as cores fazem parte do desenho e leem-se no papel e no céu noturno. Geraram-se sobre verde puro; `scripts/recortar_fundo_verde.py` tira o verde e aplica o mesmo recorte às duas, que ficam a 256 × 256 píxeis.

| Ficheiro | O que é | Gerada por | Registo |
|---|---|---|---|
| `sol_apagado.png`, `sol_aceso.png` | Sol apagado e aceso, com o mesmo desenho | Codex | `codex/20261214-145625_escrever_sois` |

**Camadas.** De trás para a frente: a cor do tema; o padrão de órbitas; uma grande rosa dos ventos meio fora do ecrã, no canto de cima (a mesma imagem da roda de espera); a interface. Padrão e rosa usam a mesma cor de traço do fundo, já medida para o texto manter 4,5 para 1 em cima de uma linha; onde se cruzam não ficam mais escuros. O fundo não muda com o ecrã: a cada mudança, o padrão desliza um pouco e a rosa roda 22,5 graus, devagar, enquanto o ecrã novo aparece por cima. É essa diferença de movimento que dá a profundidade.

**Movimento.** Curto e com função: o ecrã novo sobe um pouco ao aparecer; as linhas das listas chegam uma a uma; o sinal de certo ou errado e a coroa do pódio aparecem a crescer; um sol acende-se com um ressalto e um oitavo de volta e, no circuito, solta o anel graduado. As opções de resposta não são animadas: com o tempo a contar, aparecem logo inteiras. Com «Remover animações» ligado no Android, tudo aparece logo no sítio final.

**Sem deslocar.** As ilustrações ocupam o espaço que sobra, encolhem quando falta e desaparecem abaixo de 72 dp; o botão de sair desce para o fundo do ecrã. O interruptor do som está ao lado do nome da aplicação.

**Pódio animado e planeta a rolar.** O pódio passou a ser montado pela aplicação a partir de peças geradas em separado, em gravura a traço e pintadas com a cor do tema (o sol e as estrelas com o destaque): os pedestais sobem do chão, os astros aparecem a crescer, e depois o desenho fica vivo, com os raios do sol a rodar devagar, a lua e o planeta a flutuar sobre os pedestais dos lados e as estrelas a cintilar. O planeta do interruptor do som e da escala do tempo rola sobre si próprio, sem disco por baixo: as linhas param à volta dele (decisão n.º 62).

| Ficheiro | O que é | Gerada por | Registo |
|---|---|---|---|
| `podio_base.png`, `podio_sol_disco.png`, `podio_sol_raios.png`, `podio_lua.png`, `podio_planeta.png` | Pedestais, disco e coroa de raios do sol, lua com crateras, planeta com anel | Codex | `codex/20261214-152029_escrever_podio-pecas` |

As peças passaram de tinta sobre branco a traço com transparência com `scripts/traco_para_alfa.py`.

**Meta a cores e estrelas cadentes.** A meta acompanha os sóis: o diafragma fechado em estanho e aberto em ouro, com o mesmo contorno a tinta. Só se abre ao concluir o circuito, com a mesma animação dos sóis. As estrelas cadentes só aparecem no segredo do ecrã inicial (decisão n.º 63).

| Ficheiro | O que é | Gerada por | Registo |
|---|---|---|---|
| `meta_fechada.png`, `meta_aberta.png` | Diafragma da meta, fechado (estanho) e aberto (ouro); substituem as versões a traço | Codex | `codex/20261214-161025_escrever_meta-e-cadente` |
| `estrela_cadente.png` | Estrela de quatro pontas com cauda em diagonal, a traço | Codex | `codex/20261214-161025_escrever_meta-e-cadente` |

