MODO SUBCONTRATAÇÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Escreve APENAS nesta pasta (rascunhos/). Lê primeiro ../AGENTS.md e depois só os ficheiros indicados no pedido.
Não alteres nada fora de rascunhos/, não faças commits e não escrevas segredos em ficheiro nenhum.
Responde em português de Portugal. Termina com a lista dos ficheiros criados e o que falta ligar à mão.

# Peças do pódio, em separado, para animar

Em anexo vai `ilustracao_podio.png`: o pódio da aplicação (três pedestais, um sol radiante por cima do do meio e dois pequenos astros por cima dos laterais), em gravura a traço. A aplicação vai passar a animar estas partes em separado (os pedestais sobem, os astros flutuam, os raios do sol rodam devagar). Gera **cinco imagens**, no mesmo estilo de gravura da anexa, e guarda-as nesta pasta, em `podio/`:

1. `podio_base.png` — só os três pedestais, como na anexa (o do meio mais alto), com a linha do chão. Sem sol, sem astros, sem estrelas. Os pedestais a ocupar a largura quase toda, encostados ao fundo da imagem.
2. `podio_sol_disco.png` — só o disco do sol, uma esfera gravada com tracejado, centrada, a ocupar cerca de 45 % do lado. Sem raios.
3. `podio_sol_raios.png` — só a coroa de raios finos do sol, à volta de um centro vazio (o disco entra por cima, noutra imagem), centrada, a ocupar cerca de 95 % do lado. Raios finos e regulares, de comprimentos alternados, a toda a volta.
4. `podio_lua.png` — um pequeno astro esférico com crateras, gravado com tracejado (como o da esquerda na anexa), centrado, a ocupar cerca de 85 % do lado.
5. `podio_planeta.png` — um pequeno planeta com um anel fino inclinado, gravado com tracejado, centrado, a ocupar cerca de 90 % do lado. Diferente do anterior.

## Estilo (igual em todas)

- Gravura a traço fino e regular, com tracejado de sombra, como na imagem anexa.
- **Tinta preta pura (#000000) sobre fundo branco puro (#FFFFFF)**, sem cinzentos de fundo, sem papel, sem moldura, sem sombra projetada. A aplicação transforma o branco em transparência e pinta o traço com a cor do tema.
- Proibido: texto, letras, algarismos, assinatura, marca de água.
- PNG quadrado de 1024 × 1024 píxeis.

Regra importante: usa a tua ferramenta de geração de imagens. Se não a tiveres, NÃO desenhes com código (Python, SVG, etc.): responde só «SEM GERADOR DE IMAGENS».

No fim responde com os nomes dos ficheiros, o tamanho em píxeis e uma frase a descrever cada imagem.
