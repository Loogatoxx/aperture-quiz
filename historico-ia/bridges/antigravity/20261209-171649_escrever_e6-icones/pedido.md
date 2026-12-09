MODO SUBCONTRATAÇÃO (Antigravity, chamado pelo Claude através de scripts/agy_bridge.sh).
Escreve APENAS nesta pasta (rascunhos/). Lê primeiro ../AGENTS.md e depois só os ficheiros indicados no pedido.
Não alteres nada fora de rascunhos/, não faças commits e não escrevas segredos em ficheiro nenhum.
Responde em português de Portugal. Termina com a lista dos ficheiros criados e o que falta ligar à mão.

# Ícones e esfera (etapa E6)

Gera as oito imagens abaixo, todas no mesmo estilo e com o mesmo peso de traço. Guarda-as nesta pasta, em `e6/`, com os nomes indicados.

## Estilo comum a todas as imagens (ler antes de gerar)

Aplicação Android de um jogo de perguntas, com um ambiente de astronomia e fotografia antigas: cartas celestes do século XIX, órbitas em traço fino, marcas de bússola, cantos de visor de câmara, o diafragma de uma objetiva.

- **Técnica:** gravura a traço fino, como numa carta astronómica impressa: linhas limpas, sombras feitas com tramas de linhas paralelas ou pontilhado. Nada de pintura digital, 3D, brilhos, reflexos, néon, gradientes roxos ou efeitos de «ficção científica».
- **Cor:** UMA só cor, preto puro (#000000), sobre fundo **totalmente transparente**. A aplicação colore cada imagem com a cor do tema, por isso a imagem tem de funcionar como uma silhueta a traço: sem cinzentos de fundo, sem papel, sem moldura, sem sombra projetada.
- **Composição:** objeto centrado, visto de frente, a ocupar cerca de 85 % do quadro, com uma margem transparente igual a toda a volta. Tem de se perceber com 48 píxeis de lado: poucos pormenores, traço com espessura constante.
- **Proibido:** texto, letras, algarismos, marca de água, assinatura, personagens, logótipos ou elementos de jogos existentes.
- **Formato:** PNG quadrado de 512 × 512 píxeis, com canal alfa.

Regra importante: usa a tua ferramenta de geração de imagens. Se não a tiveres, NÃO desenhes com código (Python, SVG, etc.): responde só «SEM GERADOR DE IMAGENS».

No fim responde com uma tabela: nome do ficheiro, tamanho em píxeis, se o fundo ficou transparente (confirma no canal alfa) e uma frase a descrever o que a imagem mostra.


Os ícones têm de se ler com 24 píxeis de lado: formas muito simples, traço grosso e constante, sem tramas nem pormenores finos.

## As imagens

1. `esfera.png` — um pequeno planeta visto de frente: um disco **cheio** (sólido) com duas ou três faixas finas em negativo (transparentes) a atravessá-lo e um anel fino inclinado à volta. É a peça que o jogador move; tem de se distinguir bem de um círculo vazio.
2. `icone_som.png` — um altifalante simples com duas ondas de som.
3. `icone_sem_som.png` — o mesmo altifalante, com uma barra diagonal por cima e sem ondas.
4. `icone_sair.png` — uma porta aberta com uma seta a sair para a direita.
5. `icone_certo.png` — um visto (✓) dentro de um círculo.
6. `icone_errado.png` — uma cruz (✕) dentro de um círculo.
7. `icone_jogador.png` — um pequeno telescópio em tripé, de perfil.
8. `icone_criador.png` — o mesmo telescópio em tripé, com uma pequena estrela por cima.
