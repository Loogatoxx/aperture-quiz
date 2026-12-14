MODO SUBCONTRATAÇÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Escreve APENAS nesta pasta (rascunhos/). Lê primeiro ../AGENTS.md e depois só os ficheiros indicados no pedido.
Não alteres nada fora de rascunhos/, não faças commits e não escrevas segredos em ficheiro nenhum.
Responde em português de Portugal. Termina com a lista dos ficheiros criados e o que falta ligar à mão.

# A meta a cores (fechada e aberta) e uma estrela cadente

Gera TRÊS imagens e guarda-as nesta pasta, em `meta/`.

## Contexto

Numa aplicação Android de quiz com o tema «carta celeste antiga» (papel marfim `#F4EEDF`, tinta azul-escura `#1C2633`, destaque âmbar), há um minijogo: o jogador inclina o telemóvel para levar uma esfera por vários nós e, no fim, até à **meta**. Os nós são os dois sóis em anexo (`referencia_sol_apagado.png` e `referencia_sol_aceso.png`): apagado em estanho, aceso em ouro. A meta é o diafragma de uma objetiva (as lâminas de uma câmara fotográfica), hoje só a traço preto (`referencia_meta_fechada.png`, `referencia_meta_aberta.png`, em anexo). Queremos a meta **no mesmo estilo e com as mesmas cores dos sóis**, para fazer conjunto com eles.

## 1 e 2 — A meta

- `meta_fechada.png` — um diafragma de objetiva visto de frente, **fechado** (as lâminas quase se tocam ao centro, deixando só um pequeno buraco hexagonal), dentro de um anel redondo de latão gravado com pequenas marcas de graduação à volta. Cores **frias de estanho**, como o sol apagado: lâminas em cinzento-azulado (`#8E99A6` a `#6F7B89`), anel um pouco mais escuro. Contorno a tinta azul-escura `#1C2633`, traço fino e regular de gravura, leve tracejado de sombra nas lâminas.
- `meta_aberta.png` — **o mesmo desenho, com o mesmo anel, no mesmo sítio e do mesmo tamanho**, mas com o diafragma **aberto** (lâminas recolhidas junto ao anel, grande abertura hexagonal ao centro) e **em ouro**, como o sol aceso: lâminas e anel em ouro quente (`#F2B84B` a `#C98A1B`), o interior da abertura em ouro muito claro (`#FBE3A0`), como luz a passar. Gera esta depois da primeira e usa-a como referência.
- Nas duas: o anel exterior é um círculo perfeito, centrado, com **cerca de 90 % do lado** da imagem. Nada sai do anel. Sem texto, letras, algarismos, rosto, assinatura. Nada de néon, gradientes roxos ou brilhos difusos.
- Aparece pequena (40 a 80 dp) sobre papel claro e sobre céu noturno `#0E1726`: formas claras, sem pormenores minúsculos.
- PNG quadrado de 1024 × 1024 píxeis, com fundo **verde puro `#00FF00`**, liso em toda a volta (é recortado depois; não uses verde no desenho).

## 3 — A estrela cadente

- `estrela_cadente.png` — uma estrela cadente em gravura a traço: uma pequena estrela de quatro pontas (como a estrela em anexo `referencia_estrela.png`) no **canto inferior esquerdo**, com uma cauda de traços finos e paralelos, cada vez mais curtos e espaçados, que se estende na **diagonal até ao canto superior direito** (a 45 graus). A cabeça ocupa cerca de 12 % do lado; a cauda vai quase até ao canto oposto.
- **Tinta preta pura sobre fundo branco puro**, sem cinzentos de fundo, sem moldura, sem sombra: a aplicação transforma o branco em transparência e pinta o traço com a cor do tema.
- PNG quadrado de 1024 × 1024 píxeis. Sem texto.

Regra importante: usa a tua ferramenta de geração de imagens. Se não a tiveres, NÃO desenhes com código (Python, SVG, etc.): responde só «SEM GERADOR DE IMAGENS».

No fim responde com os nomes dos ficheiros, o tamanho em píxeis e uma frase a descrever cada imagem.
