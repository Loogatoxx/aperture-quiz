MODO SUBCONTRATAÇÃO (Antigravity, chamado pelo Claude através de scripts/agy_bridge.sh).
Escreve APENAS nesta pasta (rascunhos/). Lê primeiro ../AGENTS.md e depois só os ficheiros indicados no pedido.
Não alteres nada fora de rascunhos/, não faças commits e não escrevas segredos em ficheiro nenhum.
Responde em português de Portugal. Termina com a lista dos ficheiros criados e o que falta ligar à mão.

# Ornamentos dos componentes de interface (direção artística, segunda passagem)

Gera as nove imagens abaixo, todas no mesmo estilo e com o mesmo peso de traço. Guarda-as nesta pasta, em `e6b/`, com os nomes indicados.

Servem para vestir os componentes da aplicação (campos de texto, botões, interruptor, molduras de avisos e de diálogos, títulos). Têm de condizer com as imagens que a aplicação já usa, que podes ver em `e6/` (por exemplo `e6/icone_certo.png`, `e6/esfera.png`, `e6/visor.png` e `e6/anel.png`): o mesmo traço, a mesma simplicidade.

## Estilo comum a todas as imagens (ler antes de gerar)

Aplicação Android de um jogo de perguntas, com um ambiente de astronomia e fotografia antigas: cartas celestes do século XIX, órbitas em traço fino, marcas de bússola e de escala, cantos de visor de câmara, o diafragma de uma objetiva.

- **Técnica:** gravura a traço fino, como numa carta astronómica impressa: linhas limpas e nítidas. Nada de pintura digital, 3D, brilhos, reflexos, néon, gradientes ou efeitos de «ficção científica».
- **Cor:** UMA só cor, preto puro (#000000), sobre fundo **totalmente transparente**. A aplicação colore cada imagem com a cor do tema, por isso a imagem tem de funcionar como uma silhueta: sem cinzentos, sem papel, sem moldura à volta, sem sombra projetada.
- **Proibido:** texto, letras, algarismos, marca de água, assinatura, personagens, logótipos ou elementos de jogos existentes.
- **Formato:** PNG quadrado de 512 × 512 píxeis, com canal alfa.

Regra importante: usa a tua ferramenta de geração de imagens. Se não a tiveres, NÃO desenhes com código (Python, SVG, etc.): responde só «SEM GERADOR DE IMAGENS».

No fim responde com uma tabela: nome do ficheiro, tamanho em píxeis, se o fundo ficou transparente (confirma no canal alfa) e uma frase a descrever o que a imagem mostra.

## As imagens

Os símbolos pequenos (3 a 6) têm de se ler com 20 píxeis de lado: formas muito simples, cheias ou de traço grosso, sem pormenores finos. Cada um centrado, a ocupar cerca de 85 % do quadro, com margem transparente igual a toda a volta.

1. `ornato_canto.png` — ornamento para o canto de uma moldura, desenhado para o **canto superior esquerdo**: um quadrante de astrolábio (um quarto de círculo) com o vértice encostado ao canto superior esquerdo da imagem. Dois arcos concêntricos finos, o de fora graduado com pequenos traços de escala, três ou quatro raios finos a sair do vértice e uma pequena estrela de quatro pontas junto ao vértice. O desenho ocupa a zona do canto superior esquerdo e vai rareando; a metade inferior direita da imagem fica vazia (transparente). Sem linhas retas ao longo das margens da imagem.
2. `ornato_divisor.png` — filete ornamental horizontal para pôr por baixo de um título: uma linha fina horizontal a atravessar a imagem a meio da altura (de cerca de 6 % a 94 % da largura), com uma pequena rosa dos ventos de oito pontas ao centro, um losango pequeno de cada lado dela e a linha a acabar em ponta fina nos dois extremos. Tudo o resto transparente. Simétrico em relação ao centro.
3. `estrela.png` — uma estrela de quatro pontas (como o brilho de um astro numa carta celeste), **cheia**, com os lados côncavos e as pontas afiadas; as pontas vertical e horizontal do mesmo tamanho.
4. `sol.png` — um sol pequeno: um disco **cheio** ao centro e doze raios curtos e direitos à volta, separados do disco.
5. `lua.png` — uma lua em quarto crescente, **cheia** (silhueta sólida), com as pontas viradas para a direita.
6. `visto.png` — um visto (✓) sozinho, sem círculo à volta, de traço grosso com as pontas arredondadas, como feito à pena.
7. `louros.png` — uma coroa de louros aberta em cima: dois ramos de folhas simples que partem de baixo, ao centro, e sobem em curva pelos dois lados, deixando o centro vazio (é para emoldurar um número). Simétrica.
8. `icone_aviso.png` — sinal de aviso: um triângulo de cantos arredondados em traço grosso, com um traço vertical curto e um ponto por baixo dele, ao centro. Tem de se ler com 24 píxeis de lado.
9. `rosa_dos_ventos.png` — uma rosa dos ventos de oito pontas, como nas cartas antigas: quatro pontas grandes e quatro mais pequenas entre elas, cada ponta dividida ao meio com uma metade cheia e outra só em contorno, e um círculo fino à volta. Sem letras nos pontos cardeais.
