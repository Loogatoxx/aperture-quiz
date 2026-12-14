"""Recorta o fundo verde de imagens geradas e grava-as prontas para a aplicação.

Uso:  python3 scripts/recortar_fundo_verde.py <lado> <entrada.png> <saida.png> [<entrada> <saida> ...]

As imagens a cores (os sóis, por exemplo) pedem-se ao gerador sobre um fundo verde puro (#00FF00),
porque os geradores de imagens raramente dão uma transparência fiável. Este script:

1. torna transparente o verde ligado à borda da imagem (como um balde de tinta a partir dos cantos):
   o verde que estiver dentro do desenho, se houver, fica;
2. tira o reflexo verde que sobra na orla do desenho («despill»: o verde desce ao nível do vermelho
   e do azul), só junto ao fundo;
3. recorta à volta do desenho, centra-o num quadrado e reduz para `lado` × `lado` píxeis.

Todas as imagens de uma chamada levam o MESMO recorte (o da união dos desenhos): duas imagens que
coincidem no gerador (o sol apagado e o aceso) continuam a coincidir depois de recortadas.

Precisa da biblioteca Pillow (`pip install pillow`) e do NumPy.
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter


def mascara_do_fundo(rgb: np.ndarray) -> np.ndarray:
    """Devolve a transparência (0 = fundo, 1 = desenho) de uma imagem sobre verde puro."""
    r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]
    verdeur = g - np.maximum(r, b)  # quanto o píxel é «mais verde» do que o resto
    alfa = np.clip(1 - (verdeur - 40) / 90, 0, 1)
    verde = verdeur > 100
    # Só o verde ligado à borda é fundo: alarga-se a partir da borda sem sair do verde.
    fundo = np.zeros_like(verde)
    fundo[0, :] = fundo[-1, :] = fundo[:, 0] = fundo[:, -1] = True
    fundo &= verde
    while True:
        maior = fundo.copy()
        maior[1:] |= fundo[:-1]
        maior[:-1] |= fundo[1:]
        maior[:, 1:] |= fundo[:, :-1]
        maior[:, :-1] |= fundo[:, 1:]
        maior &= verde
        if (maior == fundo).all():
            break
        fundo = maior
    junto_ao_fundo = np.asarray(Image.fromarray((fundo * 255).astype(np.uint8)).filter(ImageFilter.MaxFilter(5))) > 0
    return np.where(junto_ao_fundo, alfa, 1.0)


def recortar(pares: list[tuple[Path, Path]], lado: int) -> None:
    imagens = []
    for entrada, saida in pares:
        rgb = np.asarray(Image.open(entrada).convert("RGB")).astype(np.float32)
        alfa = mascara_do_fundo(rgb)
        r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]
        # Despill só na orla (a menos de 6 píxeis do fundo): o interior guarda as cores.
        interior = np.asarray(Image.fromarray((alfa * 255).astype(np.uint8)).filter(ImageFilter.MinFilter(13))) > 250
        g = np.where((g > np.maximum(r, b)) & ~interior, np.maximum(r, b), g)
        rgba = np.dstack([r, g, b, alfa * 255]).clip(0, 255).astype(np.uint8)
        imagens.append((Image.fromarray(rgba, "RGBA"), saida))
    # O mesmo recorte para todas: a união das caixas dos desenhos, alargada a um quadrado centrado.
    caixas = [im.getbbox() for im, _ in imagens]
    x0, y0 = min(c[0] for c in caixas), min(c[1] for c in caixas)
    x1, y1 = max(c[2] for c in caixas), max(c[3] for c in caixas)
    meio_x, meio_y = (x0 + x1) / 2, (y0 + y1) / 2
    meio_lado = max(x1 - x0, y1 - y0) / 2 + 2
    caixa = tuple(round(v) for v in (meio_x - meio_lado, meio_y - meio_lado, meio_x + meio_lado, meio_y + meio_lado))
    for im, saida in imagens:
        final = im.crop(caixa).resize((lado, lado), Image.LANCZOS)
        final.save(saida, optimize=True)
        print(f"{saida} ({lado} x {lado}, {saida.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    argumentos = sys.argv[1:]
    if len(argumentos) < 3 or len(argumentos) % 2 == 0:
        sys.exit(__doc__)
    lado = int(argumentos[0])
    ficheiros = [Path(a) for a in argumentos[1:]]
    recortar(list(zip(ficheiros[0::2], ficheiros[1::2])), lado)
