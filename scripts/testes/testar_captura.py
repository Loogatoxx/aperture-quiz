#!/usr/bin/env python3
"""Testes de capturar_protocolo.py e de servidor_de_ensaio.py.

O script de captura corre contra o servidor de ensaio, lançado nesta máquina numa porta livre: o
servidor do docente nunca é contactado. As capturas vão para uma pasta temporária.

Uso: python3 scripts/testes/testar_captura.py
Termina com o código 0 se todos os casos passarem.
"""

from __future__ import annotations

import argparse
import asyncio
import contextlib
import io
import json
import os
import re
import shutil
import struct
import sys
import tempfile
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import capturar_protocolo as cp  # noqa: E402
import servidor_de_ensaio as se  # noqa: E402

SEGREDO = "SEGREDO-123"
T = Path(tempfile.mkdtemp())
passou = falhou = 0


def verifica(descricao: str, condicao: bool) -> None:
    global passou, falhou
    # Escreve sempre no terminal verdadeiro: muitos casos correm com a saída do script desviada.
    if condicao:
        passou += 1
        print(f"  ok    {descricao}", file=sys.__stdout__)
    else:
        falhou += 1
        print(f"  FALHA {descricao}", file=sys.__stdout__)


def argumentos(cenario: str, nivel: str = "", plano: str = "", sufixo: str = "", incompleta: bool = False, sondas: str = "", de: str = "") -> argparse.Namespace:
    return argparse.Namespace(cenario=cenario, nivel=nivel, plano=plano, sufixo=sufixo, sondas=sondas, de=de, saida=str(T / "capturas"), bruto=str(T / "brutas"), guardar_incompleta=incompleta)


async def correr(cenario: str, nivel: str = "", **outros: object) -> int:
    return await cp.executar(argumentos(cenario, nivel, **outros))


def ler(nome: str) -> dict:
    return json.loads((T / "capturas" / f"{nome}.json").read_text(encoding="utf-8"))


def bruta(nome: str) -> dict:
    ficheiros = sorted((T / "brutas").glob(f"*_{nome}.json"))
    return json.loads(ficheiros[-1].read_text(encoding="utf-8")) if ficheiros else {"eventos": []}


def enviados(eventos: list[dict], quem: str, tipo: str) -> list[dict]:
    return [e["mensagem"]["d"] for e in eventos if e["tipo"] == "ws_enviado" and e["quem"] == quem and e.get("t") == tipo]


def recebidos(eventos: list[dict], quem: str, tipo: str) -> list[dict]:
    return [e["mensagem"].get("d", {}) for e in eventos if e["tipo"] == "ws_recebido" and e["quem"] == quem and e.get("t") == tipo]


def pedidos(eventos: list[dict]) -> list[tuple[str, str, int]]:
    return [(e["pedido"]["metodo"], e["pedido"]["caminho"], e["resposta"]["estado"]) for e in eventos if e["tipo"] == "http"]


def sai_com_erro(funcao, *args: object) -> bool:
    """Diz se a função termina o programa com um código de erro."""
    try:
        with contextlib.redirect_stderr(io.StringIO()):
            funcao(*args)
    except SystemExit as saida:
        return saida.code not in (0, None)
    return False


def testes_sem_rede() -> None:
    print("Sem rede: segredo")
    g = cp.Gravador([SEGREDO, "", "4321"])
    limpo = g.limpar({"a": f"x {SEGREDO} y", SEGREDO: [SEGREDO, {"b": SEGREDO}], "n": 5, "v": None, "t": (SEGREDO,)})
    verifica("o código de criação é substituído em chaves, valores, listas e tuplos", SEGREDO not in json.dumps(limpo) and json.dumps(limpo).count(cp.MARCA) == 5)
    verifica("um segredo vazio não estraga o texto", g.limpar("abc") == "abc")
    verifica("um código só com algarismos também é apanhado quando o servidor o devolve como número", g.limpar({"code": 4321, "x": 4321.0, "y": 43210, "z": True}, numeros=True) == {"code": cp.MARCA, "x": cp.MARCA, "y": 43210, "z": True})
    evento = g.regista("A", "teste", estado=4321, texto=f"fim {SEGREDO}", mensagem=g.limpar({"d": {"pontos": 4321}}, numeros=True))
    verifica("os números que o script produz (instantes, estados) nunca mudam de tipo", isinstance(evento["ms"], int) and evento["estado"] == 4321 and SEGREDO not in evento["texto"] and evento["mensagem"] == {"d": {"pontos": cp.MARCA}})
    for campo in ("nivel", "sufixo", "plano", "saida", "bruto", "sondas"):
        args = argumentos("partida", "n")
        setattr(args, campo, f"x{SEGREDO}y")
        verifica(f"o código de criação no argumento «{campo}» faz o script recusar-se", sai_com_erro(cp.recusar_segredo_nos_argumentos, args, SEGREDO))
    verifica("sem código definido, os argumentos não são recusados", not sai_com_erro(cp.recusar_segredo_nos_argumentos, argumentos("niveis"), ""))

    print("Sem rede: estratégias")
    params = {
        "energy_points": [{"id": "e1", "x": 0.2, "y": 0.2, "radius": 0.06}, {"id": "e2", "x": 0.5, "y": 0.5, "radius": 0.06}, {"id": "e3", "x": 0.3, "y": 0.8, "radius": 0.05, "hold_ms": 400}],
        "goal": {"x": 0.8, "y": 0.8, "radius": 0.1},
        "hold_ms": 1000,
    }
    inicio, passos = cp.plano_do_circuito("honesto", params)
    verifica("honesto: passa pelos três nós por ordem e conclui na meta", [p.ativar for p in passos] == ["e1", "e2", "e3", None] and passos[-1].concluir and (passos[-1].x, passos[-1].y) == (0.8, 0.8))
    verifica("honesto: respeita o tempo de permanência de cada nó", [p.permanencia_ms for p in passos] == [1150, 1150, 550, 1150])
    _, passos = cp.plano_do_circuito("borda_x", params)
    verifica("borda_x: para a 80 % do raio, à direita do centro", abs(passos[0].x - (0.2 + 0.8 * 0.06)) < 1e-9 and passos[0].y == 0.2)
    _, passos = cp.plano_do_circuito("parcial", params)
    verifica("parcial: ativa todos menos o último e nunca conclui", [p.ativar for p in passos] == ["e1", "e2", None] and not any(p.concluir for p in passos))
    um_no = {**params, "energy_points": params["energy_points"][:1]}
    _, passos = cp.plano_do_circuito("parcial", um_no)
    verifica("parcial com um único nó: não ativa nenhum", [p.ativar for p in passos] == [None])
    inicio, passos = cp.plano_do_circuito("longe", params)
    longe = min(((inicio[0] - a["x"]) ** 2 + (inicio[1] - a["y"]) ** 2) ** 0.5 for a in [*params["energy_points"], params["goal"]])
    verifica("longe: começa num canto afastado de todos os alvos", longe > 0.2 and passos[0].ativar == "e1")
    verifica("todas as estratégias anunciadas existem, com e sem nós", all(cp.plano_do_circuito(nome, p) for nome in cp.TODAS_AS_ESTRATEGIAS for p in (params, {**params, "energy_points": []})))
    try:
        cp.plano_do_circuito("inventada", params)
        verifica("estratégia desconhecida é recusada", False)
    except ValueError:
        verifica("estratégia desconhecida é recusada", True)
    verifica("um plano mal escrito é recusado com uma mensagem que não o repete", sai_com_erro(cp.ler_plano, "honesto+inventada") and sai_com_erro(cp.ler_plano, "honesto"))
    verifica("um plano bem escrito é aceite", cp.ler_plano("honesto+parcial,parado+lento") == [["honesto", "parcial"], ["parado", "lento"]])
    verifica("um número inválido vindo do servidor dá lugar ao valor por omissão", [cp.numero(v, 60.0) for v in (30, 20.5, "30", None, True, -1, float("nan"), 10**400)] == [30.0, 20.5, 60.0, 60.0, 60.0, 60.0, 60.0, 60.0])

    print("Sem rede: condensação")

    def progresso(ms: int, ativos: list[str], x: float = 0.1, **mais: object) -> dict:
        return {"ms": ms, "quem": "A", "tipo": "ws_enviado", "t": "progress", "mensagem": {"t": "progress", "d": {"round_idx": 0, "x": x, "y": 0.2, "active": ativos, "done": False, **mais}}}

    eventos = [progresso(i * 80, []) for i in range(10)] + [{"ms": 800, "quem": "A", "tipo": "ws_recebido", "t": "error", "mensagem": {"t": "error", "d": {"msg": "x"}}}]
    eventos += [progresso(880 + i * 80, ["e1"]) for i in range(3)] + [progresso(1200 + i * 80, ["e1", "e2"]) for i in range(6)]
    condensados = cp.condensar(eventos)
    marcas = [e for e in condensados if e["tipo"] == "omitidas"]
    verifica("resume as sequências longas e deixa as curtas", [m["quantas"] for m in marcas] == [7, 3] and len(condensados) == len(eventos) - 10 + 2)
    verifica("mantém as duas primeiras e a última de cada sequência", [e["ms"] for e in condensados if e["tipo"] == "ws_enviado"][:3] == [0, 80, 720])
    verifica("a marca diz quantas omitiu e até quando", marcas[0]["ms"] == 160 and marcas[0]["ate_ms"] == 640)
    verifica("o ritmo indicado é declaradamente o da sequência inteira", marcas[0]["sequencia"] == {"mensagens": 10, "de_ms": 0, "ate_ms": 720, "intervalo_medio_ms": 80.0, "ritmo_hz": 12.5})
    verifica("mensagens de outros tipos nunca se perdem", sum(1 for e in condensados if e.get("t") == "error") == 1)
    verifica("a mudança de `active` fica sempre visível", [e["mensagem"]["d"]["active"] for e in condensados if e["tipo"] == "ws_enviado" and e["ms"] in (880, 1200)] == [["e1"], ["e1", "e2"]])
    com_campo_novo = [progresso(i * 80, []) for i in range(4)] + [progresso(320, [], novo=1)] + [progresso(400 + i * 80, []) for i in range(4)]
    verifica("uma mudança num campo que não é coordenada nunca é resumida", any(e["tipo"] == "ws_enviado" and e["mensagem"]["d"].get("novo") == 1 for e in cp.condensar(com_campo_novo)))
    ritmos = cp.resumir(eventos)["ritmos"]
    verifica("resumir calcula o ritmo do progress", len(ritmos) == 1 and ritmos[0]["mensagens"] == 19 and 11 < ritmos[0]["ritmo_hz"] < 13)
    estranhos = [{"ms": i * 100, "quem": "A", "tipo": "ws_recebido", "t": "circuit_state", "mensagem": {"t": "circuit_state", "d": {"round_idx": [1, 2], "players": []}}} for i in range(4)]
    verifica("resumir e condensar aguentam um round_idx com uma forma inesperada", len(cp.resumir(estranhos)["ritmos"]) == 1 and len(cp.condensar(estranhos)) == 4)

    destino = T / "escrita" / "x.json"
    cp.escrever(destino, {"captura": {"cenario": "x"}, "resumo": {}}, eventos[:3])
    texto = destino.read_text(encoding="utf-8")
    verifica("escrever: JSON válido, com um evento por linha", json.loads(texto)["eventos"] == eventos[:3] and texto.count("\n  {") == 3)
    cp.escrever(destino, {"captura": {}}, [])
    verifica("escrever: uma captura sem eventos também é JSON válido", json.loads(destino.read_text(encoding="utf-8"))["eventos"] == [])


class EscritorFalso:
    """Faz de ligação de saída nos testes do leitor de tramas: guarda o que o cliente escreveria."""

    def __init__(self) -> None:
        self.escrito = bytearray()
        self.fechado = False
        self.transport = self

    def write(self, dados: bytes) -> None:
        self.escrito += dados

    async def drain(self) -> None:
        return None

    def close(self) -> None:
        self.fechado = True

    def is_closing(self) -> bool:
        return self.fechado

    def abort(self) -> None:
        self.fechado = True


def trama_do_servidor(primeiro: int, dados: bytes, mascarada: bool = False) -> bytes:
    cabecalho = bytes([primeiro, (0x80 if mascarada else 0) | len(dados)])
    return cabecalho + (b"\x00\x00\x00\x00" if mascarada else b"") + dados


async def ler_tramas(*tramas: bytes) -> tuple[cp.LigacaoWS, cp.Gravador, EscritorFalso]:
    """Entrega tramas em bruto ao leitor do cliente e devolve o que ele fez com elas."""
    g = cp.Gravador([])
    ligacao = cp.LigacaoWS(g, "A")
    leitor = asyncio.StreamReader()
    for trama in tramas:
        leitor.feed_data(trama)
    leitor.feed_eof()
    escritor = EscritorFalso()
    ligacao._leitor, ligacao._escritor = leitor, escritor  # type: ignore[assignment]
    await asyncio.wait_for(ligacao._ler(), 2.0)
    return ligacao, g, escritor


async def testes_do_leitor() -> None:
    print("Cliente WebSocket: tramas que a norma não permite")
    texto = json.dumps({"t": "ok", "d": {}}).encode()
    casos = [
        ("trama do servidor com máscara", [trama_do_servidor(0x81, texto, mascarada=True)], 1002),
        ("bits reservados usados", [trama_do_servidor(0xC1, texto)], 1002),
        ("tipo de trama desconhecido", [trama_do_servidor(0x83, texto)], 1002),
        ("ping fragmentado", [trama_do_servidor(0x09, b"x")], 1002),
        ("continuação sem mensagem em curso", [trama_do_servidor(0x80, texto)], 1002),
        ("mensagem nova a meio de outra", [trama_do_servidor(0x01, texto[:5]), trama_do_servidor(0x81, texto)], 1002),
        ("texto que não é UTF-8", [trama_do_servidor(0x81, b"\xff\xfe")], 1007),
        ("fecho com o código incompleto", [trama_do_servidor(0x88, b"\x03")], 1002),
        ("fecho com um motivo que não é UTF-8", [trama_do_servidor(0x88, b"\x03\xe8\xff\xfe")], 1007),
    ]
    for descricao, tramas, codigo in casos:
        ligacao, g, escritor = await ler_tramas(*tramas)
        erro = [e for e in g.eventos if e["tipo"] == "ws_erro_de_protocolo"]
        fechou_com = struct.unpack("!H", bytes(a ^ b for a, b in zip(escritor.escrito[6:8], escritor.escrito[2:4])))[0] if len(escritor.escrito) >= 8 else None
        verifica(f"{descricao}: recusada e ligação fechada com {codigo}", len(erro) == 1 and erro[0]["codigo"] == codigo and ligacao.recebidas == [] and fechou_com == codigo and ligacao.fechada.is_set())
    ligacao, g, _ = await ler_tramas(trama_do_servidor(0x01, texto[:5]), trama_do_servidor(0x89, b"p"), trama_do_servidor(0x80, texto[5:]), trama_do_servidor(0x82, b"\x00\x01"))
    verifica("mensagem fragmentada com um ping no meio é reconstruída; a binária fica só assinalada", ligacao.recebidas == [{"t": "ok", "d": {}}] and any(e["tipo"] == "ws_recebido_binario" for e in g.eventos) and not any(e["tipo"] == "ws_erro_de_protocolo" for e in g.eventos))
    verifica("o instante de chegada de cada mensagem fica guardado", len(ligacao.instantes) == 1)


async def testes_com_servidor() -> None:
    numeros_de_sala = iter(range(100))
    # Códigos de sala conhecidos e com letras, para o teste do código em minúsculas valer sempre.
    servidor = se.ServidorDeEnsaio(codigo_de_criacao=SEGREDO, pausa=0.4, gerador_de_codigos=lambda: f"AB{next(numeros_de_sala):02d}C")
    cp.SERVIDOR, cp.PORTA = "127.0.0.1", await servidor.iniciar()
    cp.ESCALA_DAS_ESPERAS = 0.2
    os.environ[cp.VARIAVEL_CODIGO] = SEGREDO
    saida, erros = io.StringIO(), io.StringIO()

    async def atrasar_tudo() -> None:
        """Bloqueia o programa inteiro a meio do circuito da partida, como faria um computador
        ocupado. Espera primeiro que esse circuito esteja mesmo a decorrer."""
        for _ in range(400):
            if any(s.nivel == "ensaio-rapido" and s.ronda == 1 and s.ronda_aberta for s in servidor.salas.values()):
                break
            await asyncio.sleep(0.05)
        await asyncio.sleep(1.0)
        time.sleep(0.4)

    try:
        with contextlib.redirect_stdout(saida), contextlib.redirect_stderr(erros):
            codigos = await asyncio.gather(
                correr("niveis"),
                correr("partida", "ensaio-rapido"),
                correr("reentradas", "ensaio-escolha-rapida"),
                correr("circuito", "ensaio-so-circuito", plano="honesto+parcial"),
                correr("sondas", "ensaio-pergunta-longa", sondas=",".join(cp.SONDAS)),
                correr("partida", "nivel-que-nao-existe", sufixo="falhada"),
                correr("partida", "nivel-que-nao-existe", sufixo="guardada", incompleta=True),
                correr("sondas", "ensaio-pergunta-longa", sondas="criar_sem_codigo,criar_codigo_errado,criar_nivel_inexistente", sufixo="so-criacao"),
                correr("circuito", "ensaio-so-circuito", plano="honesto+queda", sufixo="queda"),
                atrasar_tudo(),
            )
    finally:
        texto_mostrado = saida.getvalue() + erros.getvalue()

    print("Cenário «niveis»")
    verifica("termina sem erro", codigos[0] == 0)
    verifica("grava o pedido com o cabeçalho Content-Type", ler("niveis")["eventos"][0]["pedido"]["cabecalhos"] == {"Content-Type": "application/json"} and pedidos(ler("niveis")["eventos"]) == [("GET", "/api/levels", 200)])

    print("Cenário «partida»")
    nome = "partida_ensaio-rapido"
    c, b = ler(nome), bruta(nome)
    ev, evb = c["eventos"], b["eventos"]
    verifica("termina sem erro e marca a captura como completa", codigos[1] == 0 and c["captura"]["completa"] is True and c["condensada"] is True and b["condensada"] is False)
    criacao = [e for e in evb if e["tipo"] == "http" and e["pedido"]["caminho"] == "/api/sessions"]
    verifica("o código de criação vai no pedido mas fica omitido na gravação", len(criacao) == 1 and criacao[0]["pedido"]["corpo"] == {"level_id": "ensaio-rapido", "code": cp.MARCA})
    abertos = [e["caminho"] for e in evb if e["tipo"] == "ws_aberto"]
    verifica("o código da sala vai na query string", len(abertos) == 2 and all(re.fullmatch(r"/ws/player\?code=[A-Z0-9]{5}", a) for a in abertos))
    for quem in "AB":
        do_jogador = [e for e in evb if e["quem"] == quem]
        indice = next(i for i, e in enumerate(do_jogador) if e["tipo"] == "ws_aberto")
        verifica(f"{quem}: join enviado logo a seguir a abrir, só com o nome", do_jogador[indice + 1].get("t") == "join" and do_jogador[indice + 1]["mensagem"]["d"] == {"name": cp.NOMES[quem]})
        respostas = enviados(evb, quem, "answer")
        verifica(f"{quem}: uma resposta por ronda de escolha múltipla, com o id da opção no campo answer", len(respostas) == 1 and set(respostas[0]) == {"answer"} and respostas[0]["answer"] in ("a", "b", "c"))
        resultados = enviados(evb, quem, "circuit_result")
        verifica(
            f"{quem}: um único circuit_result, com activated e elapsed_ms inteiros",
            len(resultados) == 1 and type(resultados[0]["activated"]) is int and resultados[0]["activated"] == 3 and resultados[0]["completed"] is True and type(resultados[0]["elapsed_ms"]) is int,
        )
        progressos = enviados(evb, quem, "progress")
        verifica(f"{quem}: a lista active cresce pela ordem dos nós e done só é true no fim", [p["active"] for p in progressos if p["done"]] == [["e1", "e2", "e3"]] and progressos[-1]["done"] and all(p["active"] == ["e1", "e2", "e3"][: len(p["active"])] for p in progressos))
        verifica(f"{quem}: coordenadas sempre entre 0 e 1", all(0.0 <= p["x"] <= 1.0 and 0.0 <= p["y"] <= 1.0 for p in progressos))
        fim = next(i for i, e in enumerate(do_jogador) if e["tipo"] == "ws_recebido" and e.get("t") == "round_end" and e["mensagem"]["d"]["round_idx"] == 1)
        verifica(f"{quem}: nada do circuito é enviado depois de round_end", not any(e["tipo"] == "ws_enviado" and e.get("t") in ("progress", "circuit_result") for e in do_jogador[fim:]))
    ritmos = [r for r in c["resumo"]["ritmos"] if r["t"] == "progress"]
    verifica("progress entre 10 e 15 Hz em média", len(ritmos) == 2 and all(10 <= r["ritmo_hz"] <= 15 for r in ritmos))
    verifica("depois de um bloqueio de 400 ms não há rajada: nenhum intervalo abaixo de 66 ms", all(r["intervalo_minimo_ms"] >= 66 for r in ritmos) and any(r["intervalo_maximo_ms"] >= 300 for r in ritmos))
    verifica("pontuação do circuito recebida (200 para o primeiro, 180 para o segundo)", [d["points"] for d in recebidos(evb, "A", "circuit_score")] == [200] and [d["points"] for d in recebidos(evb, "B", "circuit_score")] == [180])
    verifica("três rondas acabadas e fim do jogo recebidos pelos dois", all(len(recebidos(evb, q, "round_end")) == 3 and len(recebidos(evb, q, "game_over")) == 1 for q in "AB"))
    verifica("pong sem o campo d não parte nada", any(e["tipo"] == "ws_recebido" and e.get("t") == "pong" and "d" not in e["mensagem"] for e in evb))
    fechos = [(e["quem"], e["tipo"], e.get("codigo")) for e in evb if e["tipo"].startswith("ws_fecho")]
    verifica("os dois saem com o código 1000 e o servidor confirma", fechos.count(("A", "ws_fecho_enviado", 1000)) == 1 and fechos.count(("A", "ws_fecho_confirmado", 1000)) == 1 and fechos.count(("B", "ws_fecho_confirmado", 1000)) == 1)
    verifica("B é avisado da saída de A", recebidos(evb, "B", "player_left") == [{"name": cp.NOMES["A"], "player_count": 1}])
    repetitivos = ("progress", "circuit_state")
    verifica("a captura condensada só perde mensagens repetitivas", [e for e in ev if e.get("t") not in repetitivos and e["tipo"] != "omitidas"] == [e for e in evb if e.get("t") not in repetitivos])
    verifica("a captura condensada é bem mais pequena e diz quantas mensagens omitiu", len(ev) < len(evb) * 0.7 and sum(e["quantas"] for e in ev if e["tipo"] == "omitidas") == len(evb) - len([e for e in ev if e["tipo"] != "omitidas"]))
    verifica("os eventos ficam por ordem de tempo", all(a["ms"] <= b2["ms"] for a, b2 in zip(evb, evb[1:])))
    verifica("o servidor de ensaio anuncia o circuito com um circuit_state inicial", next(e for e in evb if e["quem"] == "A" and e["tipo"] == "ws_recebido" and e.get("t") == "circuit_state")["mensagem"]["d"]["players"][0]["x"] == 0.5)

    print("Cenário «recondensar»")
    origem = sorted((T / "brutas").glob(f"*_{nome}.json"))[-1]
    with contextlib.redirect_stdout(io.StringIO()):
        codigo = cp.recondensar(argparse.Namespace(de=str(origem), saida=str(T / "recondensadas")))
    refeita = json.loads((T / "recondensadas" / f"{nome}.json").read_text(encoding="utf-8"))
    verifica("refaz a captura condensada a partir da completa, sem rede", codigo == 0 and refeita == c)
    with contextlib.redirect_stderr(io.StringIO()):
        verifica("um ficheiro que não é uma captura é recusado", cp.recondensar(argparse.Namespace(de=str(T / "escrita" / "nao-existe.json"), saida=str(T / "recondensadas"))) == 2)

    print("Cenário «reentradas»")
    nome = "reentradas_ensaio-escolha-rapida"
    evb = bruta(nome)["eventos"]
    verifica("termina sem erro", codigos[2] == 0)
    criada = next(e["resposta"]["corpo"]["code"] for e in evb if e["tipo"] == "http" and e["pedido"]["caminho"] == "/api/sessions")
    verifica("A liga-se com o código em minúsculas e o servidor aceita", criada != criada.lower() and next(e["caminho"] for e in evb if e["tipo"] == "ws_aberto" and e["quem"] == "A") == f"/ws/player?code={criada.lower()}" and recebidos(evb, "A", "state")[0]["code"] == criada)
    verifica("a quebra de rede de B fica gravada e os outros são avisados", any(e["tipo"] == "ws_cortado_pelo_cliente" and e["quem"] == "B" for e in evb) and {"name": cp.NOMES["B"], "player_count": 1} in recebidos(evb, "A", "player_left"))
    estados_b = recebidos(evb, "B", "state")
    verifica("B reentra a meio do jogo e recebe state com a sala ativa", [d["status"] for d in estados_b] == ["lobby", "lobby", "active"] and estados_b[2]["current_round"] == 1)
    verifica("B responde depois de reentrar e a resposta é aceite nessa mesma ronda", {"accepted": True, "round": 1} in recebidos(evb, "B", "answer_ack"))
    estado_de_a = [d for d in recebidos(evb, "A", "state") if d["status"] == "active"]
    verifica("quem reentra a meio da ronda já vê os pontos de quem acertou (como no servidor real)", len(estado_de_a) == 1 and {"name": cp.NOMES["B"], "score": 10, "correct": 1} in estado_de_a[0]["players"])
    verifica("L entra com o jogo a decorrer e não recebe round_start dessa ronda", [d["status"] for d in recebidos(evb, "L", "state")] == ["active"] and recebidos(evb, "L", "round_start") == [])
    verifica("F entra na sala terminada e recebe state com finished", [d["status"] for d in recebidos(evb, "F", "state")] == ["finished"])
    verifica("nenhum pedido deliberadamente inválido neste cenário", not any(e.get("t") == "error" for e in evb) and all(estado == 200 for _, _, estado in pedidos(evb)))
    final = next(e["resposta"]["corpo"]["players"] for e in evb if e["tipo"] == "http" and e.get("porque") == "sala depois de terminada")
    verifica("GET da sala: jogadores pela ordem interna, sem o campo correct", [j["name"] for j in final] == [cp.NOMES["B"], cp.NOMES["A"], cp.NOMES["L"]] and all(set(j) == {"name", "connected", "score"} for j in final))

    print("Cenário «circuito»")
    nome = "circuito_ensaio-so-circuito"
    evb = bruta(nome)["eventos"]
    verifica("termina sem erro", codigos[3] == 0)
    verifica("quem conclui recebe a pontuação; quem fica a meio não envia circuit_result", [d["points"] for d in recebidos(evb, "A", "circuit_score")] == [200] and enviados(evb, "B", "circuit_result") == [])
    fim = recebidos(evb, "A", "round_end")[0]
    verifica("no fim da ronda, quem ficou a meio tem os pontos dos nós validados", {s["name"]: s["score"] for s in fim["scores"]} == {cp.NOMES["A"]: 200, cp.NOMES["B"]: 20})
    verifica("round_end de um circuito: correct_option com listas vazias", fim["correct_option"] == {"ids": [], "texts": [], "id": "", "text": ""})
    verifica("o plano fica escrito na captura", ler(nome)["captura"]["plano"] == "honesto+parcial")
    verifica("quem fica a meio pára de enviar antes do fim, sem provocar round expired", not any(e.get("t") == "error" for e in evb) and len(enviados(evb, "B", "progress")) > 40)

    evq = bruta("circuito_ensaio-so-circuito_queda")["eventos"]
    de_b = [e for e in evq if e["quem"] == "B"]
    queda = next(i for i, e in enumerate(de_b) if e["tipo"] == "ws_cortado_pelo_cliente")
    verifica("queda a meio do circuito: B reentra, continua com os nós que já tinha e conclui", codigos[8] == 0 and sum(1 for e in de_b if e["tipo"] == "ws_aberto") == 2 and [d["points"] for d in recebidos(evq, "B", "circuit_score")] == [180])
    verifica("queda a meio do circuito: depois de reentrar, o primeiro progress leva os nós ativados antes", next(e["mensagem"]["d"]["active"] for e in de_b[queda:] if e["tipo"] == "ws_enviado" and e.get("t") == "progress") == ["e1", "e2"])

    print("Cenário «sondas» (só contra o servidor de ensaio)")
    nome = "sondas_ensaio-pergunta-longa"
    evb = bruta(nome)["eventos"]
    verifica("termina sem erro", codigos[4] == 0)
    feitos = pedidos(evb)
    verifica("criação inválida: 403, 403 e 404; o campo do código nunca fica gravado", [estado for _, _, estado in feitos[:3]] == [403, 403, 404] and all(e["pedido"]["corpo"].get("code", cp.MARCA) == cp.MARCA for e in evb if e["tipo"] == "http" and e["pedido"]["corpo"]))
    verifica("sala inexistente: 404 por HTTP e fecho 4004 por WebSocket", feitos[3:5] == [("GET", "/api/sessions/ZZZZ9", 404), ("GET", "/api/sessions/ZZZZ9/results", 404)] and any(e["tipo"] == "ws_fechado_pelo_servidor" and e["quem"] == "C" and e["codigo"] == 4004 for e in evb))
    verifica("nunca se arranca uma sala que não foi criada por esta execução", not any(metodo == "POST" and "ZZZZ9" in caminho for metodo, caminho, _ in feitos))
    erros_recebidos = {q: [d.get("msg") for d in recebidos(evb, q, "error")] for q in "ABC"}
    verifica("nome só de espaços recusado", erros_recebidos["C"] == ["name required"])
    verifica("opção inexistente e resposta repetida recusadas", erros_recebidos["A"] == ["invalid option", "already answered"] and len(recebidos(evb, "A", "answer_ack")) == 1)
    verifica("answer sem campo e resposta fora de tempo recusadas", erros_recebidos["B"] == ["answer required", "round expired"])
    verifica("arrancar duas vezes é recusado", [estado for metodo, caminho, estado in feitos if metodo == "POST" and caminho.endswith("/start")] == [200, 409])
    verifica("entrar com um nome em uso: A é desligado e volta a entrar", sum(1 for e in evb if e["tipo"] == "ws_aberto" and e["quem"] == "A") == 2)
    so_criacao = bruta("sondas_ensaio-pergunta-longa_so-criacao")["eventos"]
    verifica("só se fazem as sondas escolhidas: três pedidos de criação e nenhuma sala", codigos[7] == 0 and [estado for _, _, estado in pedidos(so_criacao)] == [403, 403, 404] and not any(e["tipo"] == "ws_aberto" for e in so_criacao))
    invalidos = [e["ms"] for e in so_criacao if e["tipo"] == "http"]
    verifica("entre dois pedidos inválidos há sempre uma pausa", all(seguinte - anterior >= 350 for anterior, seguinte in zip(invalidos, invalidos[1:])))
    anunciadas = [e["texto"].split("»")[0].split("«")[1] for e in evb if e["tipo"] == "nota" and e["texto"].startswith("Sonda «")]
    verifica("todas as sondas pedidas foram feitas, pela ordem prevista", anunciadas == list(cp.SONDAS))

    print("Cenário interrompido")
    verifica("devolve erro e não escreve a captura condensada", codigos[5] == 1 and not (T / "capturas" / "partida_nivel-que-nao-existe_falhada.json").exists() and len(list((T / "brutas").glob("*_falhada.json"))) == 1)
    guardada = T / "capturas" / "partida_nivel-que-nao-existe_guardada.json"
    verifica("com --guardar-incompleta escreve-a, marcada como incompleta", codigos[6] == 1 and guardada.exists() and json.loads(guardada.read_text(encoding="utf-8"))["captura"]["completa"] is False)

    async def rebenta(g: cp.Gravador, args: argparse.Namespace) -> None:
        g.nota(f"antes do erro {SEGREDO}")
        raise ValueError(f"valor inesperado {SEGREDO}")

    cp.CENARIOS["rebenta"] = rebenta
    with contextlib.redirect_stdout(saida), contextlib.redirect_stderr(erros):
        codigo = await correr("rebenta", "x", sufixo="erro")
    del cp.CENARIOS["rebenta"]
    guardado = bruta("rebenta_x_erro")
    verifica("um erro inesperado não perde o que já foi recolhido", codigo == 1 and guardado["captura"]["completa"] is False and any("erro inesperado: ValueError" in e.get("texto", "") for e in guardado["eventos"]))

    print("Segredo")
    tudo = "".join(f.read_text(encoding="utf-8") for f in T.rglob("*.json")) + " ".join(str(f) for f in T.rglob("*"))
    verifica("o código de criação não aparece em capturas, nomes de ficheiros nem no terminal", SEGREDO not in tudo and SEGREDO not in saida.getvalue() + erros.getvalue() + texto_mostrado and cp.MARCA in tudo)
    del os.environ[cp.VARIAVEL_CODIGO]
    try:
        with contextlib.redirect_stderr(io.StringIO()):
            await correr("partida", "ensaio-rapido", sufixo="sem-codigo")
        verifica("sem a variável de ambiente, os cenários que criam salas recusam-se", False)
    except SystemExit as saida_do_script:
        verifica("sem a variável de ambiente, os cenários que criam salas recusam-se", saida_do_script.code not in (0, None))
    os.environ[cp.VARIAVEL_CODIGO] = SEGREDO
    salas_antes = len(servidor.salas)
    try:
        with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
            await correr("circuito", "ensaio-so-circuito", plano="honesto+inventada", sufixo="plano-mau")
        verifica("um plano com uma estratégia desconhecida é recusado antes de criar a sala", False)
    except SystemExit as saida_do_script:
        verifica("um plano com uma estratégia desconhecida é recusado antes de criar a sala", saida_do_script.code not in (0, None) and len(servidor.salas) == salas_antes)
    await servidor.parar()

    print("Servidor indisponível")
    anterior = (T / "capturas" / "niveis.json").read_text(encoding="utf-8")
    with contextlib.redirect_stdout(io.StringIO()):
        codigo = await correr("niveis")
    verifica("sem servidor, «niveis» falha e não substitui a captura anterior", codigo == 1 and (T / "capturas" / "niveis.json").read_text(encoding="utf-8") == anterior)

    print("Servidor de ensaio: opções e casos-limite")
    g = cp.Gravador([])
    agora = [1_000_000.0]
    cheio = se.ServidorDeEnsaio(lotacao=1, pausa=0.1, validade=60, recusar_no_aperto_de_mao=True, results_avariado=True, relogio=lambda: agora[0])
    cp.PORTA = await cheio.iniciar()
    with contextlib.redirect_stdout(io.StringIO()):
        estado, sala = await cp.pedir(g, "POST", "/api/sessions", {"level_id": "ensaio-rapido"})
        verifica("sem código de criação configurado, criar não exige código", estado == 200 and isinstance(sala, dict) and sala["status"] == "lobby" and sala["expires_at"] - sala["created_at"] == 60)
        assert isinstance(sala, dict)
        a, b2, c2 = cp.Jogador(g, "A"), cp.Jogador(g, "B"), cp.Jogador(g, "C")
        await a.entrar(sala["code"])
        await a.esperar("state", 2.0)
        await a.lig.enviar("join", {"name": "Outro Nome"})
        erro = await a.esperar("error", 2.0)
        verifica("uma ligação não pode entrar segunda vez com outro nome", erro is not None and erro["d"] == {"msg": "already joined"} and len(cheio.salas[sala["code"]].jogadores) == 1)
        await b2.entrar(sala["code"])
        erro = await b2.esperar("error", 2.0)
        verifica("sala cheia: o segundo jogador recebe room full", erro is not None and erro["d"] == {"msg": "room full"})
        verifica("sala inexistente com recusa no aperto de mão: 403 antes de abrir", (await c2.ligar("ZZZZ9")) is False and any(e["tipo"] == "ws_recusado" and e["estado"] == 403 for e in g.eventos))
        estado, _ = await cp.pedir(g, "GET", f"/api/sessions/{sala['code']}/results")
        verifica("results avariado responde 500", estado == 500)
        # Uma ligação aberta mas ainda sem join também tem de ser fechada quando a sala expira.
        calada = cp.LigacaoWS(g, "L")
        await calada.abrir(f"/ws/player?code={sala['code']}")
        agora[0] += 61
        await asyncio.wait_for(calada.fechada.wait(), 3.0)
        verifica("a varredura fecha sozinha as ligações de uma sala expirada, mesmo as que não fizeram join", calada.codigo_fecho == 4004 and sala["code"] not in cheio.salas)
        estado, _ = await cp.pedir(g, "GET", f"/api/sessions/{sala['code']}")
        verifica("depois do prazo de validade a sala deixa de existir", estado == 404 and sala["code"] not in cheio.salas)
        await asyncio.wait_for(a.lig.fechada.wait(), 3.0)
        verifica("quem estava na sala expirada é desligado", a.lig.codigo_fecho == 4004)
        await cp.fechar_todos([a, b2, c2])
    await cheio.parar()

    print("Servidor de ensaio: quem sai perde os pontos (como no servidor real)")
    normal = se.ServidorDeEnsaio(pausa=0.2)
    cp.PORTA = await normal.iniciar()
    with contextlib.redirect_stdout(io.StringIO()):
        _, sala = await cp.pedir(g, "POST", "/api/sessions", {"level_id": "ensaio-escolha-rapida"})
        assert isinstance(sala, dict)
        a, b2 = cp.Jogador(g, "A"), cp.Jogador(g, "B")
        await cp.entrar_na_sala(a, sala["code"])
        await cp.entrar_na_sala(b2, sala["code"])
        await cp.arrancar(g, sala["code"])
        await a.esperar("round_start", 3.0)
        await a.responder("b")
        aceite = await a.esperar("answer_ack", 2.0)
        _, antes = await cp.pedir(g, "GET", f"/api/sessions/{sala['code']}")
        verifica("antes de sair, o jogador tinha mesmo pontos", aceite is not None and isinstance(antes, dict) and {"name": cp.NOMES["A"], "connected": True, "score": 10} in antes["players"])
        await a.lig.cortar()
        saiu = await b2.esperar("player_left", 2.0)
        _, lista = await cp.pedir(g, "GET", f"/api/sessions/{sala['code']}")
        await a.entrar(sala["code"])
        estado_novo = await a.esperar("state", 2.0)
        verifica("a saída é anunciada e o jogador desaparece da sala", saiu is not None and saiu["d"] == {"name": cp.NOMES["A"], "player_count": 1} and isinstance(lista, dict) and [j["name"] for j in lista["players"]] == [cp.NOMES["B"]])
        verifica("ao reentrar com o mesmo nome volta com 0 pontos, no fim da lista", estado_novo is not None and estado_novo["d"]["players"] == [{"name": cp.NOMES["B"], "score": 0, "correct": 0}, {"name": cp.NOMES["A"], "score": 0, "correct": 0}])
        await cp.fechar_todos([a, b2])

        print("Servidor de ensaio e jogadores simulados: circuito")
        _, sala = await cp.pedir(g, "POST", "/api/sessions", {"level_id": "ensaio-so-circuito"})
        assert isinstance(sala, dict)
        a, b2 = cp.Jogador(g, "A"), cp.Jogador(g, "B")
        await cp.entrar_na_sala(a, sala["code"])
        await cp.entrar_na_sala(b2, sala["code"])
        await cp.arrancar(g, sala["code"])
        ronda = await cp.proxima_ronda(g, [a, b2], 3.0)
        assert ronda is not None
        await a.lig.enviar("progress", {"round_idx": 0, "x": 10**400, "y": 0.5, "active": [], "done": False})
        erro = await a.esperar("error", 2.0)
        verifica("uma coordenada absurda é recusada como progress inválido, sem derrubar a ligação", erro is not None and erro["d"] == {"msg": "invalid progress"} and a.lig.aberta)

        # Reentrada que falha a meio do circuito: o cenário tem de o dizer, não de seguir em frente.
        async def nao_entra(codigo: str, nome: str | None = None) -> bool:
            return False

        entrar_a_serio, b2.entrar = b2.entrar, nao_entra  # type: ignore[method-assign]
        try:
            await b2.circuito(ronda, [cp.Passo(0.0, 0.0, cair=True)], (0.5, 0.5))
            verifica("uma reentrada falhada interrompe o cenário", False)
        except cp.Interrompido:
            verifica("uma reentrada falhada interrompe o cenário", True)
        b2.entrar = entrar_a_serio  # type: ignore[method-assign]

        async def sala_ja_terminada(tipos: object, prazo: float) -> dict:
            return {"t": "state", "d": {"status": "finished", "current_round": 1}}

        await cp.entrar_na_sala(b2, sala["code"])
        esperar_a_serio, b2.esperar = b2.esperar, sala_ja_terminada  # type: ignore[method-assign]
        antes_da_queda = len(g.eventos)
        try:
            await b2.circuito(ronda, [cp.Passo(0.0, 0.0, cair=True), cp.Passo(0.9, 0.9, concluir=True)], (0.5, 0.5))
            verifica("reentrar numa sala que já não está nessa ronda interrompe o cenário", False)
        except cp.Interrompido:
            verifica("reentrar numa sala que já não está nessa ronda interrompe o cenário", not any(e["tipo"] == "ws_enviado" and e.get("t") in ("progress", "circuit_result") for e in g.eventos[antes_da_queda:]))
        b2.esperar = esperar_a_serio  # type: ignore[method-assign]

        # Se uma das corrotinas em paralelo falha, a outra é cancelada e não continua a enviar.
        async def falha_logo() -> None:
            await asyncio.sleep(0.3)
            raise cp.Interrompido("falha de ensaio")

        antes_da_falha = len(g.eventos)
        try:
            await cp.em_paralelo(falha_logo(), a.circuito(ronda, [cp.Passo(0.9, 0.9)], (0.5, 0.5)))
            verifica("em_paralelo propaga a falha", False)
        except cp.Interrompido:
            enviados_ate_falhar = sum(1 for e in g.eventos[antes_da_falha:] if e["tipo"] == "ws_enviado")
            await asyncio.sleep(0.4)
            verifica("em_paralelo cancela as outras corrotinas quando uma falha", 1 <= enviados_ate_falhar == sum(1 for e in g.eventos[antes_da_falha:] if e["tipo"] == "ws_enviado"))

        # À espera do fim de uma ronda, não se passa por cima do início da seguinte.
        a.lig.recebidas += [{"t": "round_start", "d": {"round_idx": 5}}, {"t": "round_end", "d": {"round_idx": 5}}]
        a.lig.instantes += [0.0, 0.0]
        lidas = a.lidas
        verifica("esperar pelo fim de uma ronda pára no início da seguinte, sem o consumir", await a.esperar_fim_da_ronda(4, 0.3) is None and a.lidas == lidas and (await a.esperar("round_start", 0.3)) == {"t": "round_start", "d": {"round_idx": 5}})
        verifica("e encontra o fim da ronda certa", (await a.esperar_fim_da_ronda(5, 0.3)) == {"t": "round_end", "d": {"round_idx": 5}})
        await cp.fechar_todos([a, b2])
    await normal.parar()

    print("Pedidos HTTP: respostas sem tamanho, em pedaços e lentas")

    async def servidor_em_bruto(leitor: asyncio.StreamReader, escritor: asyncio.StreamWriter) -> None:
        pedido = (await leitor.readuntil(b"\r\n\r\n")).decode()
        if "/pedacos" in pedido:
            escritor.write(b"HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nTransfer-Encoding: chunked\r\n\r\n8\r\n{\"a\": [1\r\n5;x=y\r\n, 2]}\r\n0\r\n\r\n")
        elif "/sem-tamanho" in pedido:
            escritor.write(b"HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\n\r\nol\xc3\xa1")
        elif "/lento" in pedido:
            ligacoes_lentas.append(escritor)
            try:
                await leitor.read(1)  # fica à espera até o cliente desistir e fechar
            finally:
                fechadas.set()
        await escritor.drain()
        escritor.close()

    ligacoes_lentas: list = []
    fechadas = asyncio.Event()
    bruto = await asyncio.start_server(servidor_em_bruto, "127.0.0.1", 0)
    cp.PORTA = bruto.sockets[0].getsockname()[1]
    with contextlib.redirect_stdout(io.StringIO()):
        verifica("resposta em pedaços é reconstruída", await cp.pedir(g, "GET", "/pedacos") == (200, {"a": [1, 2]}))
        verifica("resposta sem tamanho anunciado lê-se até ao fim", await cp.pedir(g, "GET", "/sem-tamanho") == (200, "olá"))
        prazo_normal, cp.PRAZO_TOTAL_HTTP = cp.PRAZO_TOTAL_HTTP, 0.3
        estado, _ = await cp.pedir(g, "GET", "/lento")
        cp.PRAZO_TOTAL_HTTP = prazo_normal
        await asyncio.wait_for(fechadas.wait(), 2.0)
        verifica("um pedido que passa do prazo é abandonado e a ligação fecha-se logo", estado == 0 and len(ligacoes_lentas) == 1 and g.eventos[-1]["tipo"] == "http_falhou")
    bruto.close()

    print("Linha de comandos")
    os.environ[cp.VARIAVEL_CODIGO] = SEGREDO
    argumentos_reais, sys.argv = sys.argv, ["capturar_protocolo.py", "cenario-que-nao-existe", f"--nivel=x{SEGREDO}"]
    mostrado = io.StringIO()
    try:
        with contextlib.redirect_stderr(mostrado), contextlib.redirect_stdout(mostrado):
            cp.main()
        verifica("o código de criação na linha de comandos é recusado antes de tudo", False)
    except SystemExit as saida_do_script:
        verifica("o código de criação na linha de comandos é recusado antes de tudo", saida_do_script.code not in (0, None) and SEGREDO not in mostrado.getvalue() + str(saida_do_script.code))
    sys.argv = argumentos_reais


def main() -> None:
    try:
        testes_sem_rede()
        asyncio.run(asyncio.wait_for(testes_do_leitor(), 30))
        asyncio.run(asyncio.wait_for(testes_com_servidor(), 180))
    finally:
        shutil.rmtree(T, ignore_errors=True)
    print(f"\nRESULTADO: {passou} passaram, {falhou} falharam")
    sys.exit(1 if falhou else 0)


if __name__ == "__main__":
    main()
