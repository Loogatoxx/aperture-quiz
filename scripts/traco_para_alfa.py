"""Converte desenhos gerados a tinta preta sobre branco em imagens de traço com transparência.

Uso:  python3 scripts/traco_para_alfa.py <largura> <entrada.png> <saida.png> [<entrada> <saida> ...]

As imagens a uma só cor da aplicação são pintadas pela própria aplicação com a cor do tema (decisão
n.º 44): só interessa a forma do traço. Este script:

1. faz de cada píxel um píxel preto cuja opacidade é o quão escuro ele era (branco = transparente,
   preto = opaco, os cinzentos da orla ficam meio transparentes e o traço fica suave);
2. recorta à volta do desenho;
3. reduz para `largura` píxeis de largura, mantendo a proporção.

Precisa da biblioteca Pillow (`pip install pillow`).
"""
import sys
from pathlib import Path

from PIL import Image, ImageOps


def converter(entrada: Path, saida: Path, largura: int) -> None:
    cinzento = Image.open(entrada).convert("L")
    opacidade = ImageOps.invert(cinzento)  # preto (0) passa a opaco (255)
    caixa = opacidade.point(lambda v: 255 if v > 40 else 0).getbbox()
    opacidade = opacidade.crop(caixa)
    altura = max(1, round(opacidade.height * largura / opacidade.width))
    opacidade = opacidade.resize((largura, altura), Image.LANCZOS)
    final = Image.new("RGBA", opacidade.size, (0, 0, 0, 0))
    final.putalpha(opacidade)
    final.save(saida, optimize=True)
    print(f"{saida} ({largura} x {altura}, {saida.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    argumentos = sys.argv[1:]
    if len(argumentos) < 3 or len(argumentos) % 2 == 0:
        sys.exit(__doc__)
    largura = int(argumentos[0])
    ficheiros = [Path(a) for a in argumentos[1:]]
    for entrada, saida in zip(ficheiros[0::2], ficheiros[1::2]):
        converter(entrada, saida, largura)
