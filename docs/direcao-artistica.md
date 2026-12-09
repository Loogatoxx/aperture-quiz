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
- **Tipografia.** Letra serifada do Android nos títulos, códigos e números; letra sem serifa do telemóvel no resto. A exceção é o código da sala no lobby, em letra de largura fixa, para se ditar sem enganos. Nenhum ficheiro de letra incluído.
- **Formas.** Cantos pouco arredondados (2 a 12 dp): molduras de carta, não bolhas.
- **Imagens a uma só cor.** As peças são geradas em preto sobre fundo transparente e a aplicação pinta-as com a cor do tema. Uma imagem serve os dois temas e as cores são exatamente as da paleta (decisão n.º 44).

### Imagens da aplicação e de onde vieram

Todas estão em `app/src/main/res/drawable-nodpi/`. O pedido exato e a resposta de cada geração estão em `historico-ia/bridges/` (a pasta indicada na última coluna).

| Ficheiro | O que é | Onde aparece | Gerada por | Registo |
|---|---|---|---|---|
| `no_apagado.png`, `no_aceso.png`, `visor.png`, `anel.png`, `meta_fechada.png` | Nó por ativar e ativado, cantos de visor, anel graduado da permanência, diafragma fechado | Arena do circuito | Antigravity | `antigravity/20261209-171020_escrever_e6-circuito` |
| `meta_aberta.png` | Diafragma aberto (a meta quando passa a ser o alvo e depois de concluída) | Arena do circuito | Codex, com a meta fechada em anexo como referência | `codex/20261209-172800_escrever_e6-meta-aberta` |
| `esfera.png` | Pequeno planeta com anel: a peça que o jogador move | Arena do circuito | Antigravity | `antigravity/20261209-171649_escrever_e6-icones` |
| `icone_certo.png`, `icone_errado.png`, `icone_jogador.png`, `icone_criador.png`, `icone_sair.png` | Ícones | Resultado da ronda, lista de jogadores, aviso de quem criou a sala, botões de sair | Antigravity (reduzidos de 512 para 192 píxeis) | o mesmo |
| `ilustracao_entrada.png`, `ilustracao_espera.png`, `ilustracao_podio.png`, `icone_app.png` | Observatório, esfera armilar, pódio de astros, ícone da aplicação | Ecrã inicial, ecrãs de espera e lobby, pódio, ícone | Antigravity | `antigravity/20261209-172822_escrever_e6-ilustracoes` |
| `fundo_orbitas.png`, `arena_carta.png` | Padrão de órbitas e estrelas; carta celeste com círculos, raios e escala | Fundo de todos os ecrãs; chão da arena | Antigravity (versões em papel, `fundo_papel.png` e `arena_papel.png`); a aplicação usa só o traço, tirado dessas imagens | `antigravity/20261209-173244_escrever_e6-fundos` |

As imagens entram na aplicação no tamanho a que são desenhadas: as peças do circuito foram reduzidas (os nós a 256 píxeis, as metas e o anel a 384, a esfera a 128) e o ícone da aplicação foi centrado numa imagem de 432 píxeis, já com a margem que os ícones do Android pedem à volta do símbolo. As originais, a 512 píxeis, ficam em `rascunhos/e6/`.

Duas notas sobre os fundos. O pedido previa quatro imagens a cores (papel e céu, para os ecrãs e para a arena), mas o gerador de imagens do Antigravity esgotou a quota depois das duas de papel. Em vez de esperar pelas duas de céu, o traço das de papel foi separado do papel (tudo o que é mais escuro do que o tom do papel passa a traço com transparência) e a aplicação pinta-o, com a cor de traço de cada tema, por cima da cor de fundo. Fica uma imagem para os dois temas, como as restantes, e tanto a cor de base como a do traço são da paleta, com o contraste medido. As imagens originais ficam em `rascunhos/e6/`, fora do Git.

Do mesmo lote de ícones vieram `icone_som.png` e `icone_sem_som.png`, que entraram na aplicação com o interruptor de som da etapa E7.

O que é desenhado pela aplicação, e não por imagens: as linhas pontilhadas entre os nós, os números de ordem dos nós (cada um sobre um pequeno disco da cor do fundo, para se ler sem as linhas da carta por trás), o disco da cor do fundo que separa a esfera do que lhe fica por baixo, a barra do tempo e as quatro paredes da arena.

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

