#!/usr/bin/env python3
"""Testes de gerar_sons.py: os sons saem todos, com a duração e o volume esperados, e sempre iguais.

Os sons geram-se numa pasta temporária e comparam-se com os que estão na aplicação: os da aplicação
não são alterados.

Uso: python3 scripts/testes/testar_gerar_sons.py
Termina com o código 0 se todos os casos passarem.
"""

import atexit
import math
import shutil
import struct
import subprocess
import sys
import tempfile
import wave
from pathlib import Path

ORIGEM = Path(__file__).resolve().parent.parent.parent
GERADOR = [sys.executable, str(ORIGEM / "scripts" / "gerar_sons.py")]
T = Path(tempfile.mkdtemp())
atexit.register(shutil.rmtree, T, ignore_errors=True)

passou = falhou = 0


def verifica(descricao: str, condicao: bool) -> None:
    global passou, falhou
    if condicao:
        passou += 1
        print(f"  ok    {descricao}")
    else:
        falhou += 1
        print(f"  FALHA {descricao}")


def ler(ficheiro: Path) -> tuple[int, int, list[int]]:
    with wave.open(str(ficheiro)) as w:
        n = w.getnframes()
        return w.getnchannels(), w.getframerate(), list(struct.unpack(f"<{n}h", w.readframes(n)))


def decibeis(valor: float) -> float:
    return 20 * math.log10(max(valor, 1e-9))


r = subprocess.run([*GERADOR, "--pasta", str(T / "a")], capture_output=True, text=True)
verifica("o gerador corre sem erros", r.returncode == 0)

# Nome do som: (duração em segundos, pico em decibéis). Os efeitos tocam por cima da música: têm de
# se ouvir sem assustar ninguém, e a música fica bem abaixo deles.
ESPERADOS = {
    "som_toque": (0.09, -14),
    "som_enviado": (0.5, -12),
    "som_no": (0.8, -8),
    "som_meta": (1.5, -7),
    "som_certo": (1.0, -8),
    "som_errado": (0.9, -10),
    "som_podio": (2.4, -7),
    "musica_fundo": (24.0, -12),
}
gerados = sorted(f.stem for f in (T / "a").glob("*.wav"))
verifica("saem os oito sons, com os nomes que a aplicação usa", gerados == sorted(ESPERADOS))

for nome, (duracao, pico_db) in ESPERADOS.items():
    ficheiro = T / "a" / f"{nome}.wav"
    if not ficheiro.exists():
        verifica(f"{nome}: existe", False)
        continue
    canais, taxa, amostras = ler(ficheiro)
    verifica(f"{nome}: um canal a 22 050 amostras por segundo", canais == 1 and taxa == 22_050)
    verifica(f"{nome}: dura {duracao} s", abs(len(amostras) / taxa - duracao) < 0.01)
    pico = max(abs(v) for v in amostras) / 32767
    verifica(f"{nome}: o pico fica a {pico_db} dB (sem distorção)", abs(decibeis(pico) - pico_db) < 0.2)
    # A primeira amostra é silêncio e o som sobe a partir daí, sem saltos: um salto ouvia-se como um estalo.
    verifica(f"{nome}: começa em silêncio (sem estalo)", abs(amostras[0]) / 32767 < 0.002 and max(abs(b - a) for a, b in zip(amostras[:8], amostras[1:9])) / 32767 < 0.02)
    verifica(f"{nome}: acaba em silêncio (sem estalo)", max(abs(v) for v in amostras[-8:]) / 32767 < 0.005)
    # Um som que seja quase só silêncio não serve: a média tem de se ouvir.
    media = math.sqrt(sum(v * v for v in amostras) / len(amostras)) / 32767
    verifica(f"{nome}: ouve-se (média acima de -40 dB)", decibeis(media) > -40)

# A música fica por trás: mais baixa do que todos os sons que marcam um momento do jogo. (O toque
# numa opção e a confirmação da resposta são ainda mais discretos do que ela, de propósito.)
_, taxa, musica = ler(T / "a" / "musica_fundo.wav")
pico_da_musica = max(map(abs, musica))
for nome in ("som_no", "som_meta", "som_certo", "som_errado", "som_podio"):
    _, _, efeito = ler(T / "a" / f"{nome}.wav")
    verifica(f"a música fica mais baixa do que o {nome}", pico_da_musica < max(map(abs, efeito)))
# E respira no ponto em que se repete: um quarto de segundo de quase silêncio de cada lado.
verifica("a música quase se cala onde se repete", max(abs(v) for v in musica[: taxa // 4] + musica[-taxa // 4:]) / 32767 < 0.03)
verifica("a meio, a música está no volume normal", max(abs(v) for v in musica[10 * taxa: 14 * taxa]) / 32767 > 0.1)

# Gerar outra vez dá exatamente os mesmos ficheiros.
subprocess.run([*GERADOR, "--pasta", str(T / "b")], capture_output=True, text=True)
for nome in ESPERADOS:
    verifica(f"{nome}: duas gerações dão o mesmo ficheiro, byte a byte", (T / "a" / f"{nome}.wav").read_bytes() == (T / "b" / f"{nome}.wav").read_bytes())

# Os sons que estão na aplicação são exatamente os que este script gera, e mais nenhum: se alguém
# mudar o script sem os gerar de novo (ou mexer num ficheiro à mão), este teste dá por isso.
raw = ORIGEM / "app" / "src" / "main" / "res" / "raw"
verifica("a aplicação tem os oito sons em res/raw, e só esses", sorted(f.name for f in raw.iterdir()) == sorted(f"{nome}.wav" for nome in ESPERADOS))
for nome in ESPERADOS:
    na_aplicacao = raw / f"{nome}.wav"
    verifica(f"{nome}: o da aplicação é o que o script gera", na_aplicacao.exists() and na_aplicacao.read_bytes() == (T / "a" / f"{nome}.wav").read_bytes())

print(f"\nRESULTADO: {passou} passaram, {falhou} falharam")
sys.exit(1 if falhou else 0)
