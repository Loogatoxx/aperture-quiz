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

Formato `.ogg`, volume normalizado entre ficheiros. Gerados localmente com o Audio Studio (modelo Stable Audio); a licença do modelo tem de ser confirmada e citada no README antes da entrega.

## Como se produz um asset

1. O Claude escreve o pedido num ficheiro em `rascunhos/pedidos/`, com o tema, o estado, o tamanho e o que evitar.
2. A bridge (`scripts/agy_bridge.sh` ou `scripts/codex_bridge.sh`) gera a imagem em `rascunhos/` e regista o pedido e a resposta em `historico-ia/bridges/`.
3. O Claude confirma formato, tamanho, transparência e coerência com os restantes assets. Em caso de dúvida pede uma segunda opinião à outra bridge: no Codex a imagem vai como anexo do pedido; no Antigravity escreve-se no pedido o caminho da imagem em `rascunhos/`.
4. Só o que passa é copiado para os recursos da aplicação e entra no Git.
