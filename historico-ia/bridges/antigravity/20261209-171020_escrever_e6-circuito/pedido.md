MODO SUBCONTRATAÇÃO (Antigravity, chamado pelo Claude através de scripts/agy_bridge.sh).
Escreve APENAS nesta pasta (rascunhos/). Lê primeiro ../AGENTS.md e depois só os ficheiros indicados no pedido.
Não alteres nada fora de rascunhos/, não faças commits e não escrevas segredos em ficheiro nenhum.
Responde em português de Portugal. Termina com a lista dos ficheiros criados e o que falta ligar à mão.

# Imagens do Circuito de Energia (etapa E6)

Gera as seis imagens abaixo, todas no mesmo estilo e com o mesmo peso de traço, para parecerem da mesma família. Guarda-as nesta pasta, em `e6/`, com os nomes indicados.

## Estilo comum a todas as imagens (ler antes de gerar)

Aplicação Android de um jogo de perguntas, com um ambiente de astronomia e fotografia antigas: cartas celestes do século XIX, órbitas em traço fino, marcas de bússola, cantos de visor de câmara, o diafragma de uma objetiva.

- **Técnica:** gravura a traço fino, como numa carta astronómica impressa: linhas limpas, sombras feitas com tramas de linhas paralelas ou pontilhado. Nada de pintura digital, 3D, brilhos, reflexos, néon, gradientes roxos ou efeitos de «ficção científica».
- **Cor:** UMA só cor, preto puro (#000000), sobre fundo **totalmente transparente**. A aplicação colore cada imagem com a cor do tema, por isso a imagem tem de funcionar como uma silhueta a traço: sem cinzentos de fundo, sem papel, sem moldura, sem sombra projetada.
- **Composição:** objeto centrado, visto de frente, a ocupar cerca de 85 % do quadro, com uma margem transparente igual a toda a volta. Tem de se perceber com 48 píxeis de lado: poucos pormenores, traço com espessura constante.
- **Proibido:** texto, letras, algarismos, marca de água, assinatura, personagens, logótipos ou elementos de jogos existentes.
- **Formato:** PNG quadrado de 512 × 512 píxeis, com canal alfa.

Regra importante: usa a tua ferramenta de geração de imagens. Se não a tiveres, NÃO desenhes com código (Python, SVG, etc.): responde só «SEM GERADOR DE IMAGENS».

No fim responde com uma tabela: nome do ficheiro, tamanho em píxeis, se o fundo ficou transparente (confirma no canal alfa) e uma frase a descrever o que a imagem mostra.


## As imagens

1. `no_apagado.png` — um astro por descobrir: um círculo de contorno fino com um pequeno ponto no centro e quatro pequenas marcas de bússola (em cima, em baixo, à esquerda, à direita) do lado de fora. Vazio por dentro, para se poder escrever um número por cima.
2. `no_aceso.png` — o mesmo astro, agora aceso: o mesmo círculo, cheio (sólido), com oito raios curtos e finos à volta, como uma estrela numa carta celeste.
3. `visor.png` — quatro cantos de visor de câmara fotográfica (quatro «L» virados para fora, um em cada canto de um quadrado imaginário), sem mais nada: o centro fica vazio e transparente. Serve para enquadrar o astro que o jogador tem de alcançar.
4. `meta_fechada.png` — o diafragma de uma objetiva fotográfica, fechado: um anel exterior e seis lâminas que se encontram no centro, deixando só um ponto aberto.
5. `meta_aberta.png` — o mesmo diafragma, aberto: o mesmo anel exterior e as mesmas seis lâminas recolhidas, deixando um hexágono largo e vazio (transparente) no centro.
6. `anel.png` — um anel fino graduado, como a escala de um instrumento: uma circunferência com 60 pequenas marcas iguais e uma marca mais comprida de 5 em 5. O centro fica vazio e transparente. A aplicação vai revelá-lo aos poucos, como um ponteiro a dar a volta.
