#!/usr/bin/env python3
"""Servidor de ensaio do Quiz Arena, para testes nesta máquina.

NÃO é o servidor do jogo. É uma imitação, escrita pela equipa a partir do enunciado e das capturas
do servidor real (docs/protocolo.md), que serve para duas coisas:

  1. testar o script de captura (scripts/capturar_protocolo.py) sem gastar salas no servidor do
     docente;
  2. testar a aplicação em situações que não se podem, ou não se devem, provocar no servidor real:
     sala cheia, sala inexistente, sessão terminada ou expirada, código de criação errado, tipos de
     ronda e de mensagem desconhecidos, texto com HTML, mensagens de outra ronda.

As pontuações e as validações seguem o que foi observado, sem garantia de serem iguais às do
servidor real. Onde o comportamento real não foi observado, a escolha feita aqui está assinalada
com «(suposição)».

Uso:
    python3 scripts/servidor_de_ensaio.py [--porta 8080] [--codigo-de-criacao TEXTO]
                                          [--lotacao 40] [--pausa 8] [--validade 7200]

Com um telemóvel ligado por USB, `adb reverse tcp:8080 tcp:8080` faz com que o endereço
http://127.0.0.1:8080 do telemóvel chegue a este servidor. Só escuta em 127.0.0.1: não fica
acessível a outras máquinas da rede.

Só usa a biblioteca padrão do Python.
"""

from __future__ import annotations

import argparse
import asyncio
import base64
import hashlib
import json
import math
import random
import struct
import sys
import time
from collections.abc import Callable
from dataclasses import dataclass, field
from urllib.parse import parse_qs, urlsplit

GUID_WEBSOCKET = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"  # constante da norma RFC 6455
LIMITE = 1024 * 1024  # bytes; pedidos e mensagens maiores são recusados
INTERVALO_PING = 20.0  # o servidor real envia um ping de protocolo a cada 20 s
INTERVALO_CIRCUIT_STATE = 0.17  # o servidor real difunde circuit_state a cada 170 ms, em média
PRAZO_DE_ENVIO = 2.0  # segundos; um destinatário mais lento do que isto não atrasa os outros
ENDERECO = "127.0.0.1"  # só esta máquina: o servidor de ensaio nunca fica visível na rede
LETRAS_DO_CODIGO = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"

OP_CONTINUACAO, OP_TEXTO, OP_BINARIO, OP_FECHO, OP_PING, OP_PONG = 0x0, 0x1, 0x2, 0x8, 0x9, 0xA


# --------------------------------------------------------------------------------------------
# Níveis de ensaio (conteúdo da equipa; a forma é a das mensagens reais)
# --------------------------------------------------------------------------------------------


def escolha(ident: str, pergunta: str, opcoes: list[tuple[str, str]], certa: str, tempo: int = 20, tipo: str = "multiple_choice") -> dict:
    return {
        "id": ident,
        "type": tipo,
        "prompt": pergunta,
        "media": None,
        "time_s": tempo,
        "options": [{"id": i, "text": t} for i, t in opcoes],
        "params": {},
        "fallback": None,
        "description": None,
        "_certa": certa,
    }


def circuito(ident: str, pontos: list[tuple[str, float, float, float]], meta: tuple[float, float, float], tempo: int = 60, permanencia: int = 1000, descricao: str | None = None) -> dict:
    return {
        "id": ident,
        "type": "energy_circuit",
        "prompt": "Circuito de energia",
        "media": None,
        "time_s": tempo,
        "options": [],
        "params": {
            "energy_points": [{"id": i, "x": x, "y": y, "radius": r} for i, x, y, r in pontos],
            "goal": {"x": meta[0], "y": meta[1], "radius": meta[2]},
            "hold_ms": permanencia,
        },
        "fallback": None,
        "description": descricao,
        "_certa": None,
    }


VERDADEIRO_FALSO = [("true", "Verdadeiro"), ("false", "Falso")]

NIVEIS: dict[str, dict] = {
    "ensaio-escolha": {
        "title": "Ensaio: escolha múltipla",
        "rounds": [
            escolha("esc-1", "Quantos lados tem um hexágono?", [("a", "5"), ("b", "6"), ("c", "8")], "b"),
            escolha("esc-2", "Qual é o maior planeta do Sistema Solar?", [("a", "Marte"), ("b", "Júpiter"), ("c", "Vénus"), ("d", "Saturno")], "b"),
            escolha("esc-3", "A Lua tem luz própria.", VERDADEIRO_FALSO, "false", tempo=15, tipo="true_false"),
        ],
    },
    "ensaio-circuito": {
        "title": "Ensaio: circuito e pergunta",
        "rounds": [
            circuito("cir-1", [("e1", 0.15, 0.2, 0.06), ("e2", 0.5, 0.55, 0.06), ("e3", 0.28, 0.82, 0.06)], (0.85, 0.8, 0.12), descricao="Mundo de ensaio 1"),
            escolha("esc-4", "Que sensor mede a inclinação do telemóvel?", [("A", "Acelerómetro"), ("B", "Microfone"), ("C", "Câmara"), ("D", "Altifalante")], "A", tempo=30),
            circuito("cir-2", [("e1", 0.25, 0.1, 0.04), ("e2", 0.5, 0.1, 0.06), ("e3", 0.28, 0.92, 0.06)], (0.75, 0.8, 0.1), descricao="Mundo de ensaio 2"),
        ],
    },
    # Tempos curtos, para os testes automáticos (scripts/testes/testar_captura.py).
    "ensaio-rapido": {
        "title": "Ensaio rápido",
        "rounds": [
            escolha("rap-1", "Dois mais dois?", [("a", "3"), ("b", "4"), ("c", "5")], "b", tempo=3),
            circuito("rap-2", [("e1", 0.3, 0.3, 0.06), ("e2", 0.7, 0.4, 0.06), ("e3", 0.4, 0.7, 0.05)], (0.8, 0.85, 0.1), tempo=9, permanencia=200, descricao="Circuito curto"),
            escolha("rap-3", "A água é molhada.", VERDADEIRO_FALSO, "true", tempo=2, tipo="true_false"),
        ],
    },
    "ensaio-escolha-rapida": {
        "title": "Ensaio rápido: só perguntas",
        "rounds": [
            escolha("er-1", "Dois mais dois?", [("a", "3"), ("b", "4"), ("c", "5")], "b", tempo=3),
            escolha("er-2", "Três vezes três?", [("a", "6"), ("b", "9"), ("c", "12")], "b", tempo=4),
            escolha("er-3", "A água é molhada.", VERDADEIRO_FALSO, "true", tempo=3, tipo="true_false"),
        ],
    },
    "ensaio-pergunta-longa": {
        "title": "Ensaio rápido: uma pergunta com tempo",
        "rounds": [
            escolha("pl-1", "Dois mais dois?", [("a", "3"), ("b", "4"), ("c", "5")], "b", tempo=8),
        ],
    },
    "ensaio-so-circuito": {
        "title": "Ensaio rápido: só circuito",
        "rounds": [
            circuito("sc-1", [("e1", 0.3, 0.3, 0.06), ("e2", 0.7, 0.4, 0.06), ("e3", 0.4, 0.7, 0.05)], (0.8, 0.85, 0.1), tempo=9, permanencia=200),
        ],
    },
}


def coordenada_valida(valor: object) -> bool:
    """Número finito e de tamanho razoável (um inteiro gigante rebentaria ao passar a decimal)."""
    if isinstance(valor, bool) or not isinstance(valor, (int, float)):
        return False
    if isinstance(valor, int):
        return -1_000_000 <= valor <= 1_000_000
    return math.isfinite(valor) and -1_000_000.0 <= valor <= 1_000_000.0


def desafio_publico(desafio: dict) -> dict:
    """O desafio tal como vai para os jogadores (sem a resposta certa)."""
    return {chave: valor for chave, valor in desafio.items() if not chave.startswith("_")}


# --------------------------------------------------------------------------------------------
# Estado
# --------------------------------------------------------------------------------------------


@dataclass
class Jogador:
    nome: str
    pontos: int = 0
    certas: int = 0
    ligacao: "Ligacao | None" = None
    # Estado na ronda em curso
    respondeu: bool = False
    resposta: str | None = None
    x: float = 0.5
    y: float = 0.5
    ativos: list[str] = field(default_factory=list)
    feito: bool = False
    chegada: dict | None = None

    def nova_ronda(self) -> None:
        self.respondeu, self.resposta = False, None
        self.x, self.y, self.ativos, self.feito, self.chegada = 0.5, 0.5, [], False, None


@dataclass
class Sala:
    codigo: str
    nivel: str
    lotacao: int
    criada: int
    expira: int
    estado: str = "lobby"  # lobby -> active -> finished
    jogadores: dict[str, Jogador] = field(default_factory=dict)
    ronda: int = 0
    ronda_aberta: bool = False
    iniciada: int | None = None
    terminada: int | None = None
    tarefa: asyncio.Task | None = None
    chegadas: int = 0
    ultimo_circuit_state: float = 0.0
    ligacoes: set = field(default_factory=set)  # todas as ligações abertas à sala, com ou sem join

    def ligados(self) -> list[Jogador]:
        return [j for j in self.jogadores.values() if j.ligacao is not None]

    def classificacao(self) -> list[dict]:
        """Lista de jogadores para lobby, state e game_over, pela ordem interna da sala. No servidor
        real só `round_end` vem ordenado por pontos; quem reentra passa para o fim da ordem."""
        return [{"name": j.nome, "score": j.pontos, "correct": j.certas} for j in self.jogadores.values()]

    def sessao(self, estado: str | None = None) -> dict:
        """Objeto devolvido ao criar e ao arrancar a sala."""
        return {
            "code": self.codigo,
            "level_id": self.nivel,
            "mode": "test",
            "status": estado or self.estado,
            "owner_id": None,
            "max_players": self.lotacao,
            "created_at": self.criada,
            "started_at": self.iniciada,
            "ended_at": self.terminada,
            "expires_at": self.expira,
        }

    def fotografia(self) -> dict:
        """Dados da mensagem state."""
        return {
            "code": self.codigo,
            "level_id": self.nivel,
            "mode": "test",
            "status": self.estado,
            "player_count": len(self.ligados()),
            "max_players": self.lotacao,
            "current_round": self.ronda,
            "host": "",
            "players": self.classificacao(),
        }


# --------------------------------------------------------------------------------------------
# WebSocket do lado do servidor
# --------------------------------------------------------------------------------------------


def trama(codigo_op: int, dados: bytes) -> bytes:
    cabecalho = bytearray([0x80 | codigo_op])
    if len(dados) < 126:
        cabecalho.append(len(dados))
    elif len(dados) < 65536:
        cabecalho.append(126)
        cabecalho += struct.pack("!H", len(dados))
    else:
        cabecalho.append(127)
        cabecalho += struct.pack("!Q", len(dados))
    return bytes(cabecalho) + dados


class Ligacao:
    """Uma ligação WebSocket já aceite."""

    def __init__(self, leitor: asyncio.StreamReader, escritor: asyncio.StreamWriter) -> None:
        self.leitor = leitor
        self.escritor = escritor
        self.fechada = False
        self.nome: str | None = None  # nome do jogador que entrou por esta ligação

    async def _escrever(self, dados: bytes) -> None:
        if self.fechada or self.escritor.is_closing():
            return
        try:
            self.escritor.write(dados)
            await self.escritor.drain()
        except OSError:
            self.fechada = True

    async def enviar(self, tipo: str, dados: dict | None = None) -> None:
        mensagem: dict = {"t": tipo} if dados is None else {"t": tipo, "d": dados}
        await self._escrever(trama(OP_TEXTO, json.dumps(mensagem, ensure_ascii=False).encode("utf-8")))

    async def enviar_texto(self, texto: str) -> None:
        await self._escrever(trama(OP_TEXTO, texto.encode("utf-8")))

    async def ping(self) -> None:
        await self._escrever(trama(OP_PING, b"ping"))

    async def fechar(self, codigo: int, motivo: str = "") -> None:
        if not self.fechada:
            await self._escrever(trama(OP_FECHO, struct.pack("!H", codigo) + motivo.encode("utf-8")))
            self.fechada = True
        self.escritor.close()

    async def receber(self) -> tuple[str, object]:
        """Próxima mensagem: ("texto", str), ou ("fecho", código) quando o cliente fecha ou cai."""
        parcial = bytearray()
        while True:
            try:
                primeiro, segundo = await self.leitor.readexactly(2)
                tamanho = segundo & 0x7F
                if tamanho == 126:
                    (tamanho,) = struct.unpack("!H", await self.leitor.readexactly(2))
                elif tamanho == 127:
                    (tamanho,) = struct.unpack("!Q", await self.leitor.readexactly(8))
                if tamanho > LIMITE or not segundo & 0x80:  # as tramas do cliente vêm sempre mascaradas
                    return "fecho", 1002
                mascara = await self.leitor.readexactly(4)
                dados = bytes(octeto ^ mascara[i % 4] for i, octeto in enumerate(await self.leitor.readexactly(tamanho)))
            except (asyncio.IncompleteReadError, ConnectionError, OSError):
                return "fecho", 1006
            codigo_op = primeiro & 0x0F
            if codigo_op == OP_FECHO:
                codigo = struct.unpack("!H", dados[:2])[0] if len(dados) >= 2 else 1005
                if not self.fechada:
                    await self._escrever(trama(OP_FECHO, dados[:2]))
                    self.fechada = True
                return "fecho", codigo
            if codigo_op == OP_PING:
                await self._escrever(trama(OP_PONG, dados))
                continue
            if codigo_op == OP_PONG:
                continue
            if codigo_op in (OP_TEXTO, OP_BINARIO):
                parcial = bytearray(dados)
            else:
                parcial += dados
            if len(parcial) > LIMITE:
                return "fecho", 1009
            if primeiro & 0x80:
                return "texto", bytes(parcial).decode("utf-8", errors="replace")


# --------------------------------------------------------------------------------------------
# Servidor
# --------------------------------------------------------------------------------------------


class ServidorDeEnsaio:
    def __init__(
        self,
        codigo_de_criacao: str | None = None,
        lotacao: int = 40,
        pausa: float = 8.0,
        validade: int = 7200,
        niveis: dict[str, dict] | None = None,
        recusar_no_aperto_de_mao: bool = False,
        results_avariado: bool = False,
        relogio: Callable[[], float] = time.time,
        gerador_de_codigos: Callable[[], str] | None = None,
    ) -> None:
        self.relogio = relogio  # os testes trocam-no para fazer passar o tempo sem esperar
        self.gerador_de_codigos = gerador_de_codigos  # idem, para saberem que códigos de sala vão sair
        self.codigo_de_criacao = codigo_de_criacao
        self.lotacao = lotacao
        self.pausa = pausa  # segundos entre o fim de uma ronda e o início da seguinte (8 no servidor real)
        self.validade = validade  # segundos de vida de uma sala (2 horas no servidor real)
        self.niveis = NIVEIS if niveis is None else niveis
        # O enunciado diz que uma sala inexistente fecha o WebSocket com o código 4004. Não se sabe
        # se o servidor real aceita a ligação primeiro; esta opção imita a outra possibilidade.
        self.recusar_no_aperto_de_mao = recusar_no_aperto_de_mao
        # O servidor real respondia 500 a /results em dezembro de 2026; esta opção imita-o.
        self.results_avariado = results_avariado
        self.salas: dict[str, Sala] = {}
        self._servidor: asyncio.base_events.Server | None = None
        self._tarefas: set[asyncio.Task] = set()
        self._varredura: asyncio.Task | None = None

    async def iniciar(self, porta: int = 0) -> int:
        """Começa a escutar, sempre e só em 127.0.0.1. Devolve a porta (útil quando se pede a 0)."""
        self._servidor = await asyncio.start_server(self._atender, ENDERECO, porta, limit=LIMITE)
        self._varredura = asyncio.get_running_loop().create_task(self._varrer())
        return self._servidor.sockets[0].getsockname()[1]

    async def parar(self) -> None:
        if self._varredura is not None:
            self._varredura.cancel()
        for sala in self.salas.values():
            if sala.tarefa is not None:
                sala.tarefa.cancel()
        for tarefa in list(self._tarefas):
            tarefa.cancel()
        if self._servidor is not None:
            self._servidor.close()
            try:
                await asyncio.wait_for(self._servidor.wait_closed(), 2.0)
            except asyncio.TimeoutError:
                pass

    def sala(self, codigo: str) -> Sala | None:
        """A sala com este código (maiúsculas ou minúsculas), se existir e não tiver expirado."""
        sala = self.salas.get(codigo.upper())
        if sala is not None and self.relogio() >= sala.expira:
            self._expirar(sala)
            return None
        return sala

    def _expirar(self, sala: Sala) -> None:
        """Acaba com uma sala cujo prazo passou: pára o jogo, desliga quem lá está e esquece-a.
        (Suposição: o servidor real fecha as ligações com o mesmo código de «sala inexistente».)"""
        self.salas.pop(sala.codigo, None)
        if sala.tarefa is not None:
            sala.tarefa.cancel()
        for jogador in sala.jogadores.values():
            jogador.ligacao = None
        for ligacao in list(sala.ligacoes):
            self._em_segundo_plano(ligacao.fechar(4004, "session expired"))
        sala.ligacoes.clear()

    async def _varrer(self) -> None:
        """De segundo a segundo, expira as salas cujo prazo passou, mesmo que ninguém as consulte."""
        while True:
            await asyncio.sleep(1.0)
            for sala in [s for s in self.salas.values() if self.relogio() >= s.expira]:
                self._expirar(sala)

    def _em_segundo_plano(self, corrotina) -> None:
        tarefa = asyncio.get_running_loop().create_task(corrotina)
        self._tarefas.add(tarefa)
        tarefa.add_done_callback(self._tarefas.discard)

    # ---------------------------------------------------------------- HTTP

    async def _atender(self, leitor: asyncio.StreamReader, escritor: asyncio.StreamWriter) -> None:
        tarefa = asyncio.current_task()
        if tarefa is not None:
            self._tarefas.add(tarefa)
        try:
            cabecalho = (await asyncio.wait_for(leitor.readuntil(b"\r\n\r\n"), 15.0)).decode("latin-1")
            linhas = cabecalho.split("\r\n")
            partes = linhas[0].split(" ")
            if len(partes) < 2:
                return
            metodo, alvo = partes[0].upper(), partes[1]
            campos = {}
            for linha in linhas[1:]:
                nome, separador, valor = linha.partition(":")
                if separador:
                    campos[nome.strip().lower()] = valor.strip()
            if campos.get("upgrade", "").lower() == "websocket":
                await self._websocket(alvo, campos, leitor, escritor)
                return
            tamanho = int(campos.get("content-length") or 0)
            corpo = await asyncio.wait_for(leitor.readexactly(tamanho), 15.0) if 0 < tamanho <= LIMITE else b""
            estado, resposta = self._http(metodo, urlsplit(alvo).path, corpo)
            if isinstance(resposta, str):
                dados, tipo = resposta.encode("utf-8"), "text/plain; charset=utf-8"
            else:
                dados, tipo = json.dumps(resposta, ensure_ascii=False).encode("utf-8"), "application/json"
            razoes = {200: "OK", 403: "Forbidden", 404: "Not Found", 405: "Method Not Allowed", 409: "Conflict", 422: "Unprocessable Entity", 500: "Internal Server Error"}
            escritor.write(
                f"HTTP/1.1 {estado} {razoes.get(estado, 'Erro')}\r\nContent-Type: {tipo}\r\nContent-Length: {len(dados)}\r\nConnection: close\r\n\r\n".encode("latin-1")
                + dados
            )
            await escritor.drain()
        except (asyncio.IncompleteReadError, asyncio.LimitOverrunError, asyncio.TimeoutError, ConnectionError, OSError, ValueError):
            pass
        finally:
            if tarefa is not None:
                self._tarefas.discard(tarefa)
            escritor.close()

    def _http(self, metodo: str, caminho: str, corpo: bytes) -> tuple[int, object]:
        partes = [p for p in caminho.split("/") if p]
        if partes[:1] != ["api"]:
            return 404, {"detail": "Not Found"}
        if partes == ["api", "levels"] and metodo == "GET":
            return 200, [
                {"id": ident, "title": nivel["title"], "kind": "normal", "status": "published", "rounds": len(nivel["rounds"]), "tags": []}
                for ident, nivel in self.niveis.items()
            ]
        if partes == ["api", "sessions"] and metodo == "POST":
            try:
                pedido = json.loads(corpo.decode("utf-8") or "{}")
            except ValueError:
                pedido = None
            if not isinstance(pedido, dict) or not isinstance(pedido.get("level_id"), str):
                return 422, {"detail": "level_id required"}  # (suposição)
            if self.codigo_de_criacao is not None and pedido.get("code") != self.codigo_de_criacao:
                return 403, {"detail": "invalid creation code"}  # o estado 403 vem do enunciado; o texto é suposição
            if pedido["level_id"] not in self.niveis:
                return 404, {"detail": "level not found"}  # (suposição)
            sala = self._criar_sala(pedido["level_id"])
            return 200, sala.sessao()
        if len(partes) >= 3 and partes[:2] == ["api", "sessions"]:
            sala = self.sala(partes[2])
            if sala is None:
                return 404, {"detail": "session not found"}  # (suposição)
            if len(partes) == 3 and metodo == "GET":
                return 200, {
                    "code": sala.codigo,
                    "level_id": sala.nivel,
                    "mode": "test",
                    "status": sala.estado,
                    # Observado: sem ordem por pontos e sem o campo «correct».
                    "players": [{"name": j.nome, "connected": j.ligacao is not None, "score": j.pontos} for j in sala.jogadores.values()],
                    "max_players": sala.lotacao,
                }
            if len(partes) == 4 and partes[3] == "start" and metodo == "POST":
                if sala.estado != "lobby":
                    return 409, {"detail": "session already started"}  # (suposição)
                sala.estado = "active"
                sala.iniciada = int(self.relogio())
                sala.tarefa = asyncio.get_running_loop().create_task(self._jogo(sala))
                return 200, sala.sessao("running")  # o servidor real responde «running» aqui e «active» no resto
            if len(partes) == 4 and partes[3] == "results" and metodo == "GET":
                if self.results_avariado:
                    return 500, "Internal Server Error"
                # Forma descrita no enunciado (o servidor real respondia 500 em dezembro de 2026).
                tabela = sorted(sala.jogadores.values(), key=lambda j: (-j.pontos, j.nome))
                return 200, {"code": sala.codigo, "status": sala.estado, "scores": [{"name": j.nome, "score": j.pontos} for j in tabela]}
        return 404, {"detail": "Not Found"}

    def _criar_sala(self, nivel: str) -> Sala:
        while True:
            codigo = self.gerador_de_codigos() if self.gerador_de_codigos else "".join(random.choice(LETRAS_DO_CODIGO) for _ in range(5))
            if codigo not in self.salas:
                break
        agora = int(self.relogio())
        sala = Sala(codigo, nivel, self.lotacao, agora, agora + self.validade)
        self.salas[codigo] = sala
        return sala

    # ---------------------------------------------------------------- WebSocket

    async def _websocket(self, alvo: str, campos: dict, leitor: asyncio.StreamReader, escritor: asyncio.StreamWriter) -> None:
        url = urlsplit(alvo)
        codigo = (parse_qs(url.query).get("code") or [""])[0]
        sala = self.sala(codigo) if url.path == "/ws/player" else None
        chave = campos.get("sec-websocket-key", "")
        if not chave or (sala is None and self.recusar_no_aperto_de_mao):
            escritor.write(b"HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
            await escritor.drain()
            return
        aceite = base64.b64encode(hashlib.sha1((chave + GUID_WEBSOCKET).encode("ascii")).digest()).decode("ascii")
        escritor.write(f"HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: {aceite}\r\n\r\n".encode("ascii"))
        await escritor.drain()
        ligacao = Ligacao(leitor, escritor)
        if sala is None:
            await ligacao.fechar(4004, "room not found")
            return
        pings = asyncio.get_running_loop().create_task(self._pings(ligacao))
        sala.ligacoes.add(ligacao)
        jogador: Jogador | None = None
        try:
            while True:
                tipo, conteudo = await ligacao.receber()
                if tipo == "fecho":
                    break
                assert isinstance(conteudo, str)
                try:
                    mensagem = json.loads(conteudo)
                except ValueError:
                    mensagem = None
                if not isinstance(mensagem, dict) or not isinstance(mensagem.get("t"), str):
                    await ligacao.enviar("error", {"msg": "invalid message"})
                    continue
                dados = mensagem.get("d") if isinstance(mensagem.get("d"), dict) else {}
                if mensagem["t"] == "join":
                    if self.salas.get(sala.codigo) is not sala or self.relogio() >= sala.expira:
                        await ligacao.fechar(4004, "session expired")  # a sala expirou entre o abrir e o join
                        break
                    jogador = await self._entrar(sala, ligacao, dados) or jogador
                elif mensagem["t"] == "ping":
                    await ligacao.enviar("pong")  # o servidor real responde sem o campo «d»
                elif jogador is None:
                    await ligacao.enviar("error", {"msg": "join required"})  # (suposição)
                elif mensagem["t"] == "answer":
                    await self._resposta(sala, jogador, dados)
                elif mensagem["t"] == "progress":
                    await self._progresso(sala, jogador, dados)
                elif mensagem["t"] == "circuit_result":
                    await self._resultado_do_circuito(sala, jogador, dados)
                else:
                    await ligacao.enviar("error", {"msg": "unknown message type"})  # (suposição)
        finally:
            pings.cancel()
            sala.ligacoes.discard(ligacao)
            if jogador is not None and jogador.ligacao is ligacao:
                # Observado no servidor real: quem perde a ligação deixa de existir na sala. Se
                # voltar a entrar com o mesmo nome, é um jogador novo, com 0 pontos.
                jogador.ligacao = None
                if sala.jogadores.get(jogador.nome) is jogador:
                    del sala.jogadores[jogador.nome]
                await self._difundir(sala, "player_left", {"name": jogador.nome, "player_count": len(sala.ligados())})
            escritor.close()

    async def _pings(self, ligacao: Ligacao) -> None:
        while not ligacao.fechada:
            await asyncio.sleep(INTERVALO_PING)
            await ligacao.ping()

    async def _enviar(self, ligacao: Ligacao | None, tipo: str, dados: dict | None = None) -> None:
        """Envia a uma ligação sem deixar que a lentidão ou a falha dela afete mais ninguém."""
        if ligacao is None:
            return
        try:
            await asyncio.wait_for(ligacao.enviar(tipo, dados), PRAZO_DE_ENVIO)
        except (asyncio.TimeoutError, OSError):
            pass

    async def _difundir(self, sala: Sala, tipo: str, dados: dict) -> None:
        ligacoes = [jogador.ligacao for jogador in sala.ligados()]  # fotografia: a lista pode mudar durante o envio
        await asyncio.gather(*(self._enviar(ligacao, tipo, dados) for ligacao in ligacoes))

    async def _entrar(self, sala: Sala, ligacao: Ligacao, dados: dict) -> Jogador | None:
        nome = dados.get("name")
        if not isinstance(nome, str) or not nome.strip():
            await ligacao.enviar("error", {"msg": "name required"})  # (suposição quanto ao texto)
            return None
        nome = nome.strip()
        if ligacao.nome is not None and ligacao.nome != nome:
            await ligacao.enviar("error", {"msg": "already joined"})  # (suposição) uma ligação, um jogador
            return None
        anterior = sala.jogadores.get(nome)
        if anterior is not None and anterior.ligacao is ligacao:
            jogador = anterior  # o mesmo join repetido na mesma ligação: nada muda
        else:
            if anterior is None and len(sala.jogadores) >= sala.lotacao:
                await ligacao.enviar("error", {"msg": "room full"})  # texto do enunciado
                return None
            antiga = None
            if anterior is not None:
                # Nome já em uso por outra ligação. (Suposição: a ligação antiga é fechada e quem
                # entra fica com o lugar; o comportamento real não foi observado.)
                del sala.jogadores[nome]
                antiga, anterior.ligacao = anterior.ligacao, None
            # Um jogador novo, sempre com 0 pontos: o servidor real não guarda a pontuação de quem saiu.
            jogador = Jogador(nome)
            # O lugar fica ocupado já, antes de qualquer espera: assim ninguém entra pelo meio e a
            # lotação nunca é ultrapassada.
            jogador.ligacao = ligacao
            ligacao.nome = nome
            sala.jogadores[nome] = jogador
            if antiga is not None:
                await antiga.fechar(1000, "replaced")
        # Observado: lobby para todos e só depois state para quem entrou.
        await self._difundir(sala, "lobby", {"players": sala.classificacao(), "host": ""})
        await ligacao.enviar("state", sala.fotografia())
        return jogador

    def _desafio(self, sala: Sala) -> dict | None:
        rondas = self.niveis[sala.nivel]["rounds"]
        return rondas[sala.ronda] if sala.estado == "active" and sala.ronda < len(rondas) else None

    async def _resposta(self, sala: Sala, jogador: Jogador, dados: dict) -> None:
        ligacao = jogador.ligacao
        desafio = self._desafio(sala)
        if desafio is None or not sala.ronda_aberta:
            await self._enviar(ligacao, "error", {"msg": "round expired"})
            return
        if "answer" not in dados or dados["answer"] in (None, ""):
            await self._enviar(ligacao, "error", {"msg": "answer required"})
            return
        if jogador.respondeu:
            await self._enviar(ligacao, "error", {"msg": "already answered"})
            return
        if str(dados["answer"]) not in [opcao["id"] for opcao in desafio["options"]]:
            await self._enviar(ligacao, "error", {"msg": "invalid option"})
            return
        jogador.respondeu, jogador.resposta = True, str(dados["answer"])
        # Observado: os pontos são atribuídos logo que a resposta é aceite. Um lobby ou um state
        # enviados a meio da ronda já os mostram, antes de round_end revelar a resposta certa.
        if jogador.resposta == desafio["_certa"]:
            jogador.pontos += 10
            jogador.certas += 1
        await self._enviar(ligacao, "answer_ack", {"accepted": True, "round": sala.ronda})
        await self._difundir(sala, "answer_count", {"answered": sum(1 for j in sala.ligados() if j.respondeu), "total": len(sala.ligados())})

    def _estado_do_circuito(self, sala: Sala, desafio: dict) -> dict:
        return {
            "round_idx": sala.ronda,
            "total_points": len(desafio["params"]["energy_points"]),
            "goal": desafio["params"]["goal"],
            "players": [
                {"name": j.nome, "x": j.x, "y": j.y, "active": len(j.ativos), "active_ids": list(j.ativos), "done": j.feito, "arrival_pos": j.chegada}
                for j in sala.ligados()
            ],
        }

    async def _progresso(self, sala: Sala, jogador: Jogador, dados: dict) -> None:
        ligacao = jogador.ligacao
        desafio = self._desafio(sala)
        if desafio is None or not sala.ronda_aberta or desafio["type"] != "energy_circuit" or dados.get("round_idx") != sala.ronda:
            await self._enviar(ligacao, "error", {"msg": "round expired"})  # observado quando a ronda já fechou
            return
        if jogador.feito:
            return
        x, y, ativos = dados.get("x"), dados.get("y"), dados.get("active")
        if not coordenada_valida(x) or not coordenada_valida(y) or not isinstance(ativos, list):
            await self._enviar(ligacao, "error", {"msg": "invalid progress"})  # (suposição)
            return
        jogador.x, jogador.y = min(1.0, max(0.0, float(x))), min(1.0, max(0.0, float(y)))
        # Só conta a parte da lista que respeita a ordem dos nós. (Suposição: o servidor real valida
        # a sequência, como diz o enunciado; não se sabe se valida mais alguma coisa.)
        ordem = [ponto["id"] for ponto in desafio["params"]["energy_points"]]
        validos = []
        for esperado, declarado in zip(ordem, ativos):
            if declarado != esperado:
                break
            validos.append(esperado)
        if len(validos) > len(jogador.ativos):
            jogador.ativos = validos
        agora = time.monotonic()
        if agora - sala.ultimo_circuit_state >= INTERVALO_CIRCUIT_STATE:
            sala.ultimo_circuit_state = agora
            await self._difundir(sala, "circuit_state", self._estado_do_circuito(sala, desafio))

    async def _resultado_do_circuito(self, sala: Sala, jogador: Jogador, dados: dict) -> None:
        ligacao = jogador.ligacao
        desafio = self._desafio(sala)
        if desafio is None or not sala.ronda_aberta or desafio["type"] != "energy_circuit" or dados.get("round_idx") != sala.ronda:
            await self._enviar(ligacao, "error", {"msg": "round expired"})
            return
        if jogador.feito:
            await self._enviar(ligacao, "error", {"msg": "already answered"})  # (suposição)
            return
        if not isinstance(dados.get("activated"), int) or isinstance(dados.get("activated"), bool) or not isinstance(dados.get("completed"), bool):
            await self._enviar(ligacao, "error", {"msg": "invalid circuit_result"})  # (suposição)
            return
        total = len(desafio["params"]["energy_points"])
        completo = dados["completed"] and len(jogador.ativos) == total
        jogador.feito = True
        jogador.respondeu = True
        if completo:
            sala.chegadas += 1
            jogador.chegada = {"order": sala.chegadas, "ts": int(self.relogio() * 1000), "x": jogador.x, "y": jogador.y}
        # Valores observados no servidor real com três nós: 200 para o primeiro a concluir, 180 para
        # os seguintes, 10 por nó para quem não conclui. A fórmula exata não é conhecida.
        pontos = 10 * len(jogador.ativos)
        if completo:
            pontos += 150 + (20 if sala.chegadas == 1 else 0)
            jogador.certas += 1
        jogador.pontos += pontos
        jogador.resposta = "pontuado"
        await self._enviar(ligacao, "circuit_score", {"round_idx": sala.ronda, "points": pontos})
        await self._enviar(ligacao, "answer_ack", {"accepted": True, "round": sala.ronda})
        await self._difundir(sala, "circuit_state", self._estado_do_circuito(sala, desafio))

    # ---------------------------------------------------------------- Jogo

    async def _jogo(self, sala: Sala) -> None:
        rondas = self.niveis[sala.nivel]["rounds"]
        for indice, desafio in enumerate(rondas):
            sala.ronda = indice
            sala.chegadas = 0
            for jogador in sala.jogadores.values():
                jogador.nova_ronda()
            sala.ronda_aberta = True
            fim_da_ronda = asyncio.get_running_loop().time() + desafio["time_s"]
            await self._difundir(
                sala,
                "round_start",
                {"round_idx": indice, "total_rounds": len(rondas), "time_s": float(desafio["time_s"]), "challenge": desafio_publico(desafio)},
            )
            if desafio["type"] == "energy_circuit":
                # Observado no servidor real (numa segunda ronda de circuito): logo a seguir a
                # round_start chega um circuit_state com todos os jogadores no centro (0.5, 0.5).
                sala.ultimo_circuit_state = time.monotonic()
                await self._difundir(sala, "circuit_state", self._estado_do_circuito(sala, desafio))
            # Observado: a ronda dura sempre o tempo todo, mesmo que todos já tenham respondido. O
            # tempo conta desde antes da difusão, para um destinatário lento não o alterar.
            await asyncio.sleep(max(0.0, fim_da_ronda - asyncio.get_running_loop().time()))
            sala.ronda_aberta = False
            if desafio["type"] == "energy_circuit":
                for jogador in sala.jogadores.values():
                    if jogador.resposta != "pontuado":  # não enviou circuit_result: pontos dos nós validados
                        jogador.pontos += 10 * len(jogador.ativos)
                correta = {"ids": [], "texts": [], "id": "", "text": ""}  # observado: cadeias vazias, não null
            else:
                # As respostas certas já foram pontuadas quando foram aceites (ver _resposta).
                certa = desafio["_certa"]
                texto = next((opcao["text"] for opcao in desafio["options"] if opcao["id"] == certa), "")
                correta = {"ids": [certa], "texts": [texto], "id": certa, "text": texto}
            # Observado: em round_end a tabela vem por pontos (e por nome nos empates).
            tabela = sorted(sala.jogadores.values(), key=lambda j: (-j.pontos, j.nome))
            await self._difundir(
                sala,
                "round_end",
                {"round_idx": indice, "correct_option": correta, "scores": [{"name": j.nome, "score": j.pontos, "correct": j.certas} for j in tabela]},
            )
            await asyncio.sleep(self.pausa)
        sala.estado = "finished"
        sala.ronda = len(rondas)
        sala.terminada = int(self.relogio())
        # Observado: em game_over a tabela NÃO vem ordenada por pontos (vem pela ordem interna).
        await self._difundir(sala, "game_over", {"scores": sala.classificacao()})


async def _principal(args: argparse.Namespace) -> None:
    servidor = ServidorDeEnsaio(args.codigo_de_criacao, args.lotacao, args.pausa, args.validade, None, args.recusar_no_aperto_de_mao, args.results_avariado)
    porta = await servidor.iniciar(args.porta)
    print(f"servidor_de_ensaio: à escuta em http://127.0.0.1:{porta} (níveis: {', '.join(servidor.niveis)}). Ctrl+C para parar.")
    try:
        await asyncio.Event().wait()
    finally:
        await servidor.parar()


def main() -> None:
    analisador = argparse.ArgumentParser(description="Servidor de ensaio do Quiz Arena (não é o servidor do jogo).")
    analisador.add_argument("--porta", type=int, default=8080)
    analisador.add_argument("--codigo-de-criacao", default=None, help="se for dado, criar salas exige este código (403 se faltar ou estiver errado)")
    analisador.add_argument("--lotacao", type=int, default=40, help="número máximo de jogadores por sala")
    analisador.add_argument("--pausa", type=float, default=8.0, help="segundos entre o fim de uma ronda e o início da seguinte")
    analisador.add_argument("--validade", type=int, default=7200, help="segundos de vida de uma sala")
    analisador.add_argument("--recusar-no-aperto-de-mao", action="store_true", help="sala inexistente: recusa a ligação com HTTP 403 em vez de a fechar com 4004")
    analisador.add_argument("--results-avariado", action="store_true", help="GET .../results responde 500, como o servidor real em dezembro de 2026")
    args = analisador.parse_args()
    try:
        asyncio.run(_principal(args))
    except KeyboardInterrupt:
        sys.exit(0)


if __name__ == "__main__":
    main()
