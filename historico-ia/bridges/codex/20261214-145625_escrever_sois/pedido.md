MODO SUBCONTRATAÇÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Escreve APENAS nesta pasta (rascunhos/). Lê primeiro ../AGENTS.md e depois só os ficheiros indicados no pedido.
Não alteres nada fora de rascunhos/, não faças commits e não escrevas segredos em ficheiro nenhum.
Responde em português de Portugal. Termina com a lista dos ficheiros criados e o que falta ligar à mão.

# Dois sóis a cores: aceso e apagado

Gera DUAS imagens e guarda-as nesta pasta, em `sois/`: `sol_aceso.png` e `sol_apagado.png`.

## Para que servem

Numa aplicação Android de quiz com o tema «carta celeste antiga» (papel cor de marfim `#F4EEDF`, tinta azul-escura `#1C2633`, destaque âmbar `#8C5A00` / `#F2B84B`), o sol marca:
- a opção escolhida numa pergunta (o sol acende-se quando o jogador toca na opção);
- um nó concluído num minijogo (o sol acende-se quando o jogador o completa).

Aparece pequeno (28 a 60 dp) sobre papel claro e também sobre um céu noturno azul-escuro `#0E1726`. Tem de se ler bem nos dois fundos e nesse tamanho: formas claras, sem pormenores minúsculos.

## O desenho (igual nas duas imagens)

- Um sol de gravura de carta celeste antiga, visto de frente, centrado, a ocupar cerca de 80 % do quadrado.
- Disco central com dois anéis finos concêntricos e um leve tracejado de gravura no interior.
- Dezasseis raios à volta: oito raios retos em ponta, alternados com oito raios ondulados como chamas.
- Contorno a tinta azul-escura `#1C2633`, traço fino e regular, como numa gravura.
- SEM rosto, sem texto, sem letras, sem algarismos, sem assinatura, sem moldura.
- Nada de néon, de gradientes roxos ou de brilhos difusos à volta: o efeito vem das cores e do traço.

## As duas versões

1. `sol_aceso.png` — o sol aceso: disco e raios em ouro quente (do âmbar `#F2B84B` ao ocre `#C98A1B`), com o interior do disco mais claro (quase `#FBE3A0`). Parece folha de ouro numa gravura.
2. `sol_apagado.png` — **exatamente o mesmo desenho** (mesma silhueta, mesma posição, mesmo tamanho, mesmos raios), apagado: cores frias de estanho, cinzento-azulado médio (`#8E99A6` no disco, `#6F7B89` nos raios), sem ouro nenhum. Gera esta depois da primeira e usa a primeira como referência, para as duas coincidirem quando uma aparece por cima da outra.

## Formato

- PNG quadrado de 1024 × 1024 píxeis.
- Fundo: verde puro `#00FF00`, liso e uniforme em toda a volta (sem gradiente, sombra nem textura). O fundo é recortado depois; não tentes fazê-lo transparente. Não uses verde no desenho.

Regra importante: usa a tua ferramenta de geração de imagens. Se não a tiveres, NÃO desenhes com código (Python, SVG, etc.): responde só «SEM GERADOR DE IMAGENS».

No fim responde com: os nomes dos ficheiros, o tamanho em píxeis e uma frase a descrever cada imagem.
