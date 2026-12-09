#!/usr/bin/env python3
"""Gera os sons da aplicação: sete efeitos curtos e a música de fundo.

Os sons são sintetizados de raiz, por contas: somas de ondas simples com um volume que sobe depressa
e desce devagar, como um sino pequeno ou um copo tocado ao de leve. Não há gravações, amostras nem
modelos de IA: o que este ficheiro diz é tudo o que os sons têm. Só usa o Python: correr o script
outra vez, nesta ou noutra máquina, dá exatamente os mesmos ficheiros.

    python3 scripts/gerar_sons.py                   escreve os .wav em app/src/main/res/raw/
    python3 scripts/gerar_sons.py --pasta <pasta>   escreve-os noutra pasta (para ouvir ou medir)

Os ficheiros são WAV sem compressão (um canal, 16 bits, 22 050 amostras por segundo): todos os
Android os tocam sem precisarem de os descodificar, e os oito juntos ocupam cerca de 1,4 MB. A
aplicação não precisa deste script para compilar: os .wav estão no repositório.

O tom é o da direção artística (docs/direcao-artistica.md): observatório calmo, nunca estridente.
Todos os sons usam as mesmas cinco notas (dó, ré, mi, sol, lá), para soarem bem uns com os outros
e por cima da música, toquem pela ordem que tocarem.
"""

from __future__ import annotations

import argparse
import math
import random
import struct
import sys
import wave
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
DESTINO = RAIZ / "app" / "src" / "main" / "res" / "raw"
# Amostras por segundo. O som mais agudo que se usa aqui anda pelos 8 500 Hz, e esta taxa guarda
# tudo até aos 11 025 Hz: chega, e os ficheiros ficam com metade do tamanho.
TAXA = 22_050

# As notas (em hertz). O número é a oitava: LA4 é o lá de 440 Hz.
MI3, SOL3, LA3 = 164.81, 196.00, 220.00
DO4, RE4, MI4, SOL4, LA4 = 261.63, 293.66, 329.63, 392.00, 440.00
DO5, RE5, MI5, SOL5, LA5 = 523.25, 587.33, 659.25, 783.99, 880.00
DO6, MI6, SOL6 = 1046.50, 1318.51, 1567.98

# O timbre de «sino de vidro»: a nota e alguns sons mais agudos por cima dela (parciais), cada um
# mais fraco e a apagar-se mais depressa do que o anterior. (múltiplo da frequência, volume)
SINO = [(1.0, 1.0), (2.0, 0.42), (3.0, 0.2), (4.2, 0.1), (5.4, 0.05)]
# Um timbre mais redondo e abafado, para o que não é boa notícia.
ABAFADO = [(1.0, 1.0), (2.0, 0.18), (3.0, 0.05)]


def silencio(duracao: float) -> list[float]:
    return [0.0] * int(duracao * TAXA)


def nota(freq: float, duracao: float, parciais=SINO, ataque: float = 0.006, meia_vida: float = 0.16) -> list[float]:
    """Uma nota que sobe depressa (`ataque`) e se apaga, perdendo metade do volume a cada `meia_vida`."""
    n = int(duracao * TAXA)
    saida = [0.0] * n
    for multiplo, volume in parciais:
        passo = 2 * math.pi * freq * multiplo / TAXA
        # Os parciais mais agudos apagam-se mais depressa: é o que faz o som parecer um sino.
        queda = math.log(2) / (meia_vida / multiplo ** 0.7 * TAXA)
        for i in range(n):
            saida[i] += volume * math.sin(passo * i) * math.exp(-queda * i)
    amostras_de_ataque = max(1, int(ataque * TAXA))
    amostras_de_saida = max(1, int(0.012 * TAXA))
    for i in range(min(amostras_de_ataque, n)):
        saida[i] *= i / amostras_de_ataque
    for i in range(min(amostras_de_saida, n)):  # o fim nunca corta a onda a meio: desce até zero
        saida[n - 1 - i] *= i / amostras_de_saida
    return saida


def juntar(duracao: float, pistas: list[tuple[float, list[float], float]]) -> list[float]:
    """Mistura várias pistas numa só: (instante em que começa, amostras, volume)."""
    saida = silencio(duracao)
    for inicio, amostras, volume in pistas:
        base = int(inicio * TAXA)
        for i, valor in enumerate(amostras):
            if base + i >= len(saida):
                break
            saida[base + i] += valor * volume
    return saida


def reverberar(seco: list[float], mistura: float = 0.22, voltas: int = 1) -> list[float]:
    """Dá espaço ao som, como numa sala grande e vazia (uma cúpula de observatório).

    É a receita clássica de Schroeder: quatro ecos curtos que se realimentam, seguidos de dois
    filtros que espalham o resultado. Com `voltas` = 2 o som dá duas voltas e só a segunda conta:
    serve para a música, que se repete, para a cauda do fim já estar a soar no princípio.
    """
    ecos = [(int(TAXA * t), g) for t, g in ((0.0297, 0.773), (0.0371, 0.802), (0.0411, 0.753), (0.0437, 0.733))]
    espalhar = [(int(TAXA * t), 0.7) for t in (0.005, 0.0017)]
    memoria_dos_ecos = [[0.0] * atraso for atraso, _ in ecos]
    memoria_de_espalhar = [[0.0] * atraso for atraso, _ in espalhar]
    posicao_dos_ecos = [0] * len(ecos)
    posicao_de_espalhar = [0] * len(espalhar)
    saida = [0.0] * len(seco)
    for volta in range(voltas):
        for i, entrada in enumerate(seco):
            molhado = 0.0
            for k, (atraso, ganho) in enumerate(ecos):
                memoria, p = memoria_dos_ecos[k], posicao_dos_ecos[k]
                atrasado = memoria[p]
                memoria[p] = entrada + atrasado * ganho
                posicao_dos_ecos[k] = (p + 1) % atraso
                molhado += atrasado
            molhado *= 0.25
            for k, (atraso, ganho) in enumerate(espalhar):
                memoria, p = memoria_de_espalhar[k], posicao_de_espalhar[k]
                atrasado = memoria[p]
                entrada_do_filtro = molhado + atrasado * ganho
                memoria[p] = entrada_do_filtro
                posicao_de_espalhar[k] = (p + 1) % atraso
                molhado = atrasado - entrada_do_filtro * ganho
            if volta == voltas - 1:
                saida[i] = entrada * (1 - mistura) + molhado * mistura
    return saida


def normalizar(amostras: list[float], pico_db: float) -> list[float]:
    """Põe o ponto mais alto do som a `pico_db` decibéis abaixo do máximo possível."""
    pico = max(abs(v) for v in amostras) or 1.0
    fator = 10 ** (pico_db / 20) / pico
    return [v * fator for v in amostras]


def acabar_em_silencio(amostras: list[float], duracao: float = 0.03) -> list[float]:
    """Desce os últimos milésimos de segundo até zero, para o som não acabar com um estalo."""
    n = min(len(amostras), int(duracao * TAXA))
    for i in range(n):
        amostras[len(amostras) - 1 - i] *= i / n
    return amostras


# ---------------------------------------------------------------------------------------------
# Os efeitos
# ---------------------------------------------------------------------------------------------

def som_toque() -> list[float]:
    """Tocar numa opção: um toque seco e curto, quase só um «tic»."""
    return normalizar(nota(LA5, 0.09, parciais=[(1.0, 1.0), (2.0, 0.2)], ataque=0.002, meia_vida=0.012), -14)


def som_enviado() -> list[float]:
    """O servidor recebeu a resposta: duas notas rápidas a subir, baixinho."""
    pistas = [(0.0, nota(MI5, 0.25, meia_vida=0.05), 0.8), (0.07, nota(LA5, 0.3, meia_vida=0.06), 1.0)]
    return normalizar(reverberar(juntar(0.5, pistas), 0.15), -12)


def som_no() -> list[float]:
    """Um nó do circuito ativado: uma nota de sino. A aplicação toca-a mais aguda de nó para nó."""
    pistas = [(0.0, nota(DO5, 0.7, meia_vida=0.13), 1.0), (0.0, nota(SOL5, 0.5, meia_vida=0.08), 0.25)]
    return normalizar(reverberar(juntar(0.8, pistas), 0.2), -8)


def som_meta() -> list[float]:
    """Circuito concluído: as notas sobem uma a uma e ficam a soar juntas."""
    notas = [DO5, MI5, SOL5, DO6]
    pistas = [(0.085 * i, nota(f, 1.3 - 0.085 * i, meia_vida=0.22), 0.8) for i, f in enumerate(notas)]
    pistas.append((0.34, nota(MI6, 0.9, meia_vida=0.15), 0.3))
    return normalizar(reverberar(juntar(1.5, pistas), 0.25), -7)


def som_certo() -> list[float]:
    """Fim de ronda com a resposta certa: duas notas claras, a segunda mais aguda."""
    pistas = [(0.0, nota(DO5, 0.6, meia_vida=0.14), 0.9), (0.13, nota(SOL5, 0.75, meia_vida=0.2), 1.0), (0.13, nota(MI6, 0.5, meia_vida=0.1), 0.18)]
    return normalizar(reverberar(juntar(1.0, pistas), 0.22), -8)


def som_errado() -> list[float]:
    """Fim de ronda sem acertar: duas notas a descer, graves e abafadas. Não ralha com ninguém."""
    pistas = [(0.0, nota(SOL4, 0.45, parciais=ABAFADO, ataque=0.012, meia_vida=0.12), 1.0), (0.16, nota(MI4, 0.6, parciais=ABAFADO, ataque=0.012, meia_vida=0.17), 0.95)]
    return normalizar(reverberar(juntar(0.9, pistas), 0.2), -10)


def som_podio() -> list[float]:
    """O pódio: uma subida mais comprida, que acaba num acorde aberto."""
    subida = [DO5, MI5, SOL5, DO6, MI6]
    pistas = [(0.11 * i, nota(f, 2.0 - 0.11 * i, meia_vida=0.3), 0.7) for i, f in enumerate(subida)]
    for f, volume in ((DO5, 0.5), (SOL5, 0.5), (DO6, 0.45), (SOL6, 0.2)):  # o acorde final
        pistas.append((0.62, nota(f, 1.6, meia_vida=0.4), volume))
    return normalizar(reverberar(juntar(2.4, pistas), 0.3), -7)


# ---------------------------------------------------------------------------------------------
# A música de fundo
# ---------------------------------------------------------------------------------------------

DURACAO_DA_MUSICA = 24.0  # segundos; quatro acordes de seis segundos
ENTRADA_DA_MUSICA = 1.5   # segundos a subir do silêncio, no princípio
SAIDA_DA_MUSICA = 2.5     # segundos a descer até ao silêncio, no fim


def som_longo(freq: float, duracao: float, entrada: float, saida: float) -> list[float]:
    """Uma nota longa e suave, que entra e sai devagar: duas ondas quase iguais, a ondular entre si."""
    n = int(duracao * TAXA)
    amostras = [0.0] * n
    for desvio, volume in ((-0.0015, 0.5), (0.0015, 0.5), (1.0, 0.12)):  # as duas quase iguais e uma oitava acima
        f = freq * (2.0 if desvio == 1.0 else 1.0 + desvio)
        passo = 2 * math.pi * f / TAXA
        for i in range(n):
            amostras[i] += volume * math.sin(passo * i)
    n_entrada, n_saida = int(entrada * TAXA), int(saida * TAXA)
    for i in range(n):
        if i < n_entrada:
            amostras[i] *= 0.5 - 0.5 * math.cos(math.pi * i / n_entrada)
        elif i >= n - n_saida:
            amostras[i] *= 0.5 - 0.5 * math.cos(math.pi * (n - 1 - i) / n_saida)
    return amostras


def musica_fundo() -> list[float]:
    """Vinte e quatro segundos de acordes lentos com alguns sinos soltos por cima, feitos para se repetirem.

    Tudo é escrito «em círculo»: o que passa do fim continua no princípio, para a música ter a
    mesma textura do primeiro ao último segundo. No fim, a música respira: desce até ao silêncio e
    volta a subir no princípio. É de propósito. Ao repetir uma faixa, o telemóvel pode deixar um
    instante de silêncio entre o fim e o princípio; num som contínuo ouvia-se um soluço, entre dois
    silêncios não se ouve nada.
    """
    n = int(DURACAO_DA_MUSICA * TAXA)
    circulo = [0.0] * n

    def em_circulo(inicio: float, amostras: list[float], volume: float) -> None:
        base = int(inicio * TAXA)
        for i, valor in enumerate(amostras):
            circulo[(base + i) % n] += valor * volume

    # Quatro acordes calmos, feitos só com as cinco notas, cada um a entrar antes de o anterior
    # acabar de sair: lá menor, dó com um ré por cima, sol aberto, mi menor.
    acordes = [
        (LA3, MI4, LA4, DO5),
        (DO4, MI4, SOL4, RE5),
        (SOL3, RE4, SOL4, MI5),
        (MI3, SOL3, RE4, SOL4),
    ]
    for indice, acorde in enumerate(acordes):
        for voz, freq in enumerate(acorde):
            em_circulo(indice * 6.0 - 1.5, som_longo(freq, 9.0, entrada=3.0, saida=3.0), 0.22 if voz else 0.3)

    # Sinos soltos, baixinho, como estrelas a aparecer: sempre os mesmos, para o ficheiro não mudar.
    sorte = random.Random(2026)
    instante = 1.0
    while instante < DURACAO_DA_MUSICA - 0.5:
        freq = sorte.choice([DO5, RE5, MI5, SOL5, LA5, DO6])
        em_circulo(instante, nota(freq, 2.5, meia_vida=0.5), sorte.uniform(0.035, 0.07))
        instante += sorte.uniform(1.8, 3.6)

    # A reverberação dá duas voltas, para a cauda do fim já estar a soar no princípio.
    musica = reverberar(circulo, mistura=0.35, voltas=2)
    n_entrada, n_saida = int(ENTRADA_DA_MUSICA * TAXA), int(SAIDA_DA_MUSICA * TAXA)
    for i in range(n_entrada):
        musica[i] *= 0.5 - 0.5 * math.cos(math.pi * i / n_entrada)
    for i in range(n_saida):
        musica[n - 1 - i] *= 0.5 - 0.5 * math.cos(math.pi * i / n_saida)
    # O volume acerta-se no fim, já com a entrada e a saída feitas: o ponto mais alto é o que se ouve.
    return normalizar(musica, -12)


SONS = {
    "som_toque": som_toque,
    "som_enviado": som_enviado,
    "som_no": som_no,
    "som_meta": som_meta,
    "som_certo": som_certo,
    "som_errado": som_errado,
    "som_podio": som_podio,
    "musica_fundo": musica_fundo,
}


def escrever_wav(ficheiro: Path, amostras: list[float]) -> None:
    """Grava as amostras num ficheiro WAV: um canal, 16 bits."""
    dados = b"".join(struct.pack("<h", max(-32767, min(32767, int(round(v * 32767))))) for v in amostras)
    with wave.open(str(ficheiro), "wb") as saida:
        saida.setnchannels(1)
        saida.setsampwidth(2)
        saida.setframerate(TAXA)
        saida.writeframes(dados)


def gerar(pasta: Path) -> dict[str, Path]:
    """Calcula os oito sons e grava-os em `pasta`. Devolve o ficheiro de cada um."""
    pasta.mkdir(parents=True, exist_ok=True)
    ficheiros = {}
    for nome, fazer in SONS.items():
        amostras = fazer()
        if nome != "musica_fundo":  # a música já desce ao silêncio por conta própria
            amostras = acabar_em_silencio(amostras)
        ficheiros[nome] = pasta / f"{nome}.wav"
        escrever_wav(ficheiros[nome], amostras)
    return ficheiros


def main(argumentos: list[str]) -> int:
    analisador = argparse.ArgumentParser(description="Gera os sons da aplicação.")
    analisador.add_argument("--pasta", metavar="PASTA", default=str(DESTINO), help="onde escrever os .wav (por omissão, os recursos da aplicação)")
    opcoes = analisador.parse_args(argumentos)
    for ficheiro in gerar(Path(opcoes.pasta)).values():
        print(f"gerar_sons: {ficheiro} ({ficheiro.stat().st_size} bytes)")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
