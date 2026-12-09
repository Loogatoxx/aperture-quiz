#!/usr/bin/env python3
"""Captura do protocolo real do Quiz Arena.

Joga sessões de teste contra o servidor do docente, com jogadores simulados, e grava tudo o que passa
na rede: cada pedido HTTP e cada mensagem WebSocket, nos dois sentidos, com o instante em que
aconteceu. As capturas servem para escrever `docs/protocolo.md` e para os testes unitários da
aplicação: os modelos de dados são verificados contra mensagens reais, não contra os exemplos do
enunciado.

Uso:
    python3 scripts/capturar_protocolo.py niveis
    QUIZ_ARENA_CODIGO=... python3 scripts/capturar_protocolo.py partida    --nivel <id>
    QUIZ_ARENA_CODIGO=... python3 scripts/capturar_protocolo.py reentradas --nivel <id>
    QUIZ_ARENA_CODIGO=... python3 scripts/capturar_protocolo.py circuito   --nivel <id> [--plano ...]
    QUIZ_ARENA_CODIGO=... python3 scripts/capturar_protocolo.py sondas     --nivel <id> --sondas <lista>
    python3 scripts/capturar_protocolo.py recondensar --de <captura completa>

Cenários:
    niveis       Só lê a lista de níveis publicados (GET /api/levels).
    partida      Partida completa com dois jogadores (A cria a sala e arranca o jogo, B entra pelo
                 código): escolha múltipla respondida pelos dois, circuito concluído pelos dois.
    reentradas   O que acontece a um cliente normal quando as coisas correm mal: sair no lobby e
                 voltar, ficar sem rede a meio de uma ronda e reentrar com o mesmo nome, entrar com
                 o jogo a decorrer, tentar entrar numa sala já terminada.
    circuito     Como o servidor pontua o Circuito de Energia. Em cada ronda de circuito, A e B
                 seguem as estratégias indicadas em --plano (ver ESTRATEGIAS).
    sondas       Pedidos deliberadamente inválidos, escolhidos um a um em --sondas (ver SONDAS),
                 com uma pausa entre cada dois. O servidor não é da equipa: este cenário, e as
                 estratégias de ESTRATEGIAS_DE_SONDA, só se correm com autorização expressa da
                 equipa.
    recondensar  Não contacta o servidor: volta a escrever a captura condensada a partir de uma
                 captura completa já gravada.

O código de criação de salas nunca fica escrito: lê-se da variável de ambiente QUIZ_ARENA_CODIGO, é
substituído por «[omitido]» em tudo o que é gravado ou mostrado, e o script recusa-se a arrancar se
ele aparecer num argumento (iria parar ao nome de um ficheiro).

O servidor é do docente e é partilhado pela turma. Cada execução cria uma única sala de teste, os
jogadores simulados enviam `progress` ao ritmo de um cliente normal (12,5 Hz, nunca mais de 15) e
deixam de enviar quando a ronda acaba. Nenhum pedido que altere o estado de uma sala é feito a salas
que não tenham sido criadas pela própria execução. Não é um teste de carga nem uma ferramenta para
procurar falhas no servidor, e não deve ser usado como tal.

Ficheiros escritos:
    docs/capturas/<cenário>_<nível>.json            captura condensada, para o repositório;
    rascunhos/capturas-brutas/<data>_<cenário>_<nível>.json   captura completa (fora do Git).

Na captura condensada, as sequências longas de `progress` e de `circuit_state` em que só mudam as
coordenadas ficam reduzidas às primeiras e à última mensagem, com uma linha a dizer quantas foram
omitidas. Nada mais é alterado. A captura completa é sempre escrita, mesmo que o cenário falhe ou
seja interrompido.

Só usa a biblioteca padrão do Python (o cliente WebSocket está neste ficheiro), para correr em
qualquer máquina sem instalar nada.
"""

from __future__ import annotations

import argparse
import asyncio
import base64
import hashlib
import json
import math
import os
import struct
import sys
import time
from collections.abc import Callable, Coroutine
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
SERVIDOR = "quiz-arena.pmonteiro.ovh"
PORTA = 80
VARIAVEL_CODIGO = "QUIZ_ARENA_CODIGO"
MARCA = "[omitido]"
# Identificação genérica do script nos pedidos (sem nomes de pessoas nem do projeto).
AGENTE = "script-de-captura-de-protocolo/1.0"

PRAZO_REDE = 15.0  # segundos, para abrir uma ligação WebSocket
PRAZO_TOTAL_HTTP = 30.0  # segundos, para um pedido HTTP completo (ligação, envio e resposta)
PAUSA_ENTRE_SONDAS = 2.0  # segundos entre dois pedidos inválidos: nunca vão em série
LIMITE_MENSAGEM = 4 * 1024 * 1024  # bytes; o que passar disto é cortado (HTTP) ou é um erro (WebSocket)
GUID_WEBSOCKET = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"  # constante da norma RFC 6455
RITMO_PROGRESS_HZ = 12.5  # dentro do intervalo de 10 a 15 Hz pedido pelo enunciado
INTERVALO_MINIMO = 1 / 14.5  # segundos entre dois `progress`, mesmo depois de um atraso: nunca passa de 15 Hz
MARGEM_FINAL = 0.25  # segundos antes do fim da ronda em que o jogador simulado deixa de enviar
VELOCIDADE = 0.5  # unidades normalizadas por segundo: atravessa a arena em dois segundos
DURACAO_MAXIMA = 8 * 60.0  # segundos; um cenário que passe disto é interrompido
# Multiplica as pausas dos cenários (tempo que um jogador demora a responder, tempo a observar o
# que chega). Vale 1 contra o servidor real; os testes automáticos baixam-na para correrem depressa.
ESCALA_DAS_ESPERAS = 1.0

NOMES = {"A": "Ana Teste", "B": "Zé Teste", "C": "Caio Teste", "L": "Lia Teste", "F": "Fim Teste"}
SALA_INEXISTENTE = "ZZZZ9"
# Tipos de ronda com opções. O enunciado só descreve multiple_choice; a primeira captura mostrou que
# o nível «basics» também tem uma ronda true_false, com a mesma forma.
TIPOS_COM_OPCOES = ("multiple_choice", "true_false")


class Interrompido(Exception):
    """O cenário não pode continuar (o servidor não respondeu como era preciso)."""


def numero(valor: object, omissao: float) -> float:
    """Um número vindo do servidor, ou o valor por omissão se não for um número utilizável."""
    if isinstance(valor, bool) or not isinstance(valor, (int, float)):
        return omissao
    try:
        decimal = float(valor)
    except OverflowError:  # um inteiro demasiado grande para caber num decimal
        return omissao
    return decimal if math.isfinite(decimal) and decimal > 0 else omissao


# --------------------------------------------------------------------------------------------
# Gravação
# --------------------------------------------------------------------------------------------


class Gravador:
    """Guarda, por ordem, tudo o que acontece numa execução.

    Cada evento tem o instante em milissegundos desde o início (`ms`), quem o originou (`quem`: um
    jogador simulado, ou «http» para os pedidos feitos fora do WebSocket) e o tipo.
    """

    def __init__(self, segredos: list[str]) -> None:
        self._inicio = time.monotonic()
        self.inicio_utc = datetime.now(timezone.utc)
        self.eventos: list[dict] = []
        self._segredos = [s for s in segredos if s]

    def ms(self) -> int:
        return round((time.monotonic() - self._inicio) * 1000)

    def limpar(self, valor: object, numeros: bool = False) -> object:
        """Substitui o código de criação em qualquer texto, a qualquer profundidade.

        Com `numeros`, olha também para os números: um código só com algarismos, devolvido pelo
        servidor num corpo JSON, seria lido como número e escaparia a uma procura feita só em texto.
        Usa-se no que vem do servidor (corpos e mensagens); os números que o próprio script produz
        (instantes, estados HTTP, códigos de fecho) nunca são tocados.
        """
        if isinstance(valor, str):
            for segredo in self._segredos:
                valor = valor.replace(segredo, MARCA)
            return valor
        if valor is None or isinstance(valor, bool):
            return valor
        if isinstance(valor, (int, float)):
            if not numeros:
                return valor
            formas = {repr(valor)}
            if isinstance(valor, float) and valor.is_integer():
                formas.add(repr(int(valor)))
            return MARCA if any(segredo in formas for segredo in self._segredos) else valor
        if isinstance(valor, dict):
            return {self.limpar(chave, numeros): self.limpar(v, numeros) for chave, v in valor.items()}
        if isinstance(valor, (list, tuple)):
            return [self.limpar(v, numeros) for v in valor]
        return self.limpar(str(valor))

    def texto(self, valor: object) -> str:
        """Qualquer valor como texto já limpo, para mostrar no terminal."""
        return str(self.limpar(str(valor)))

    def regista(self, quem: str, tipo: str, **dados: object) -> dict:
        evento: dict = {"ms": self.ms(), "quem": quem, "tipo": tipo}
        limpos = self.limpar(dados)
        assert isinstance(limpos, dict)
        evento.update(limpos)
        self.eventos.append(evento)
        return evento

    def nota(self, texto: str) -> None:
        """Anotação de quem escreveu o cenário, para a captura se ler como uma história."""
        self.regista("-", "nota", texto=texto)
        print(f"[{self.ms():>6} ms] {self.texto(texto)}")


# --------------------------------------------------------------------------------------------
# HTTP
# --------------------------------------------------------------------------------------------


async def _ler_ate_ao_fim(leitor: asyncio.StreamReader) -> bytes:
    """O corpo de uma resposta sem tamanho anunciado: tudo até o servidor fechar (ou até ao limite)."""
    dados = bytearray()
    while len(dados) <= LIMITE_MENSAGEM:
        bloco = await leitor.read(65536)
        if not bloco:
            break
        dados += bloco
    return bytes(dados)


async def _ler_em_pedacos(leitor: asyncio.StreamReader) -> bytes:
    """O corpo de uma resposta enviada em pedaços (`Transfer-Encoding: chunked`)."""
    dados = bytearray()
    while len(dados) <= LIMITE_MENSAGEM:
        tamanho = int((await leitor.readline()).split(b";", 1)[0].strip() or b"0", 16)
        if tamanho == 0:
            break
        dados += await leitor.readexactly(tamanho)
        await leitor.readexactly(2)  # o fim de linha que fecha cada pedaço
    return bytes(dados)


async def _pedido_http(metodo: str, caminho: str, corpo: bytes | None) -> tuple[int, str, str, bytes, bool]:
    """Faz um pedido HTTP numa ligação própria. Devolve estado, razão, tipo de conteúdo, corpo e se
    o corpo foi cortado por passar do limite.

    Usa a rede assíncrona do Python, sem threads: se quem espera for cancelado ou o prazo acabar, a
    ligação é fechada nesse instante e nada fica a correr por trás.
    """
    leitor, escritor = await asyncio.open_connection(SERVIDOR, PORTA)
    try:
        if metodo == "POST" and corpo is None:
            corpo = b""
        # O enunciado pede Content-Type em todos os pedidos, incluindo os GET e os POST sem corpo.
        linhas = [
            f"{metodo} {caminho} HTTP/1.1",
            f"Host: {SERVIDOR if PORTA == 80 else f'{SERVIDOR}:{PORTA}'}",
            "Content-Type: application/json",
            "Accept: application/json",
            f"User-Agent: {AGENTE}",
            "Connection: close",
        ]
        if corpo is not None:
            linhas.append(f"Content-Length: {len(corpo)}")
        escritor.write(("\r\n".join(linhas) + "\r\n\r\n").encode("ascii") + (corpo or b""))
        await escritor.drain()
        cabecalho = (await leitor.readuntil(b"\r\n\r\n")).decode("latin-1").split("\r\n")
        partes = cabecalho[0].split(" ", 2)
        estado, razao = int(partes[1]), partes[2] if len(partes) > 2 else ""
        campos = {}
        for linha in cabecalho[1:]:
            nome, separador, valor = linha.partition(":")
            if separador:
                campos[nome.strip().lower()] = valor.strip()
        if "chunked" in campos.get("transfer-encoding", "").lower():
            dados = await _ler_em_pedacos(leitor)
        elif campos.get("content-length", "").isdigit():
            dados = await leitor.readexactly(min(int(campos["content-length"]), LIMITE_MENSAGEM + 1))
        else:
            dados = await _ler_ate_ao_fim(leitor)
        return estado, razao, campos.get("content-type", ""), dados[:LIMITE_MENSAGEM], len(dados) > LIMITE_MENSAGEM
    finally:
        escritor.close()


async def pedir(gravador: Gravador, metodo: str, caminho: str, corpo: dict | None = None, porque: str = "") -> tuple[int, object]:
    """Pedido HTTP gravado. Devolve o estado e o corpo (JSON descodificado, ou texto); o estado é 0
    se o pedido não chegou a ter resposta."""
    enviado = None if corpo is None else json.dumps(corpo, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    # O campo do código de criação nunca é gravado, seja qual for o valor que leve.
    gravado = {**corpo, "code": MARCA} if isinstance(corpo, dict) and "code" in corpo else corpo
    antes = gravador.ms()
    try:
        estado, razao, tipo, dados, cortado = await asyncio.wait_for(_pedido_http(metodo, caminho, enviado), PRAZO_TOTAL_HTTP)
    except (OSError, UnicodeError, ValueError, IndexError, asyncio.TimeoutError, asyncio.IncompleteReadError, asyncio.LimitOverrunError) as falha:
        gravador.regista("http", "http_falhou", metodo=metodo, caminho=caminho, corpo=gravado, erro=f"{type(falha).__name__}: {falha}")
        print(f"[{gravador.ms():>6} ms] HTTP {metodo} {gravador.texto(caminho)} -> sem resposta")
        return 0, None
    texto = dados.decode("utf-8", errors="replace")
    try:
        recebido: object = json.loads(texto)
    except ValueError:
        recebido = texto
    # O corpo vem do servidor: limpa-se também nos números (ver Gravador.limpar).
    resposta = {"estado": estado, "razao": razao, "tipo_de_conteudo": tipo, "corpo": gravador.limpar(recebido, numeros=True)}
    if cortado:
        resposta["cortado_aos_bytes"] = LIMITE_MENSAGEM
    evento = {
        "pedido": {"metodo": metodo, "caminho": caminho, "cabecalhos": {"Content-Type": "application/json"}, "corpo": gravado},
        "resposta": resposta,
        "duracao_ms": gravador.ms() - antes,
    }
    if porque:
        evento["porque"] = porque
    gravador.regista("http", "http", **evento)
    print(f"[{gravador.ms():>6} ms] HTTP {metodo} {gravador.texto(caminho)} -> {estado}")
    return estado, recebido


# --------------------------------------------------------------------------------------------
# WebSocket (cliente mínimo, RFC 6455, só texto e sem cifra)
# --------------------------------------------------------------------------------------------

OP_CONTINUACAO, OP_TEXTO, OP_BINARIO, OP_FECHO, OP_PING, OP_PONG = 0x0, 0x1, 0x2, 0x8, 0x9, 0xA
OPS_CONHECIDOS = (OP_CONTINUACAO, OP_TEXTO, OP_BINARIO, OP_FECHO, OP_PING, OP_PONG)
SEM_CODIGO = 1005  # código convencional para «o fecho chegou sem código»
CORTE = 1006  # código convencional para «a ligação caiu sem trama de fecho»


class ErroDeProtocolo(Exception):
    """O servidor enviou algo que a norma do WebSocket não permite."""

    def __init__(self, codigo: int, motivo: str) -> None:
        super().__init__(motivo)
        self.codigo = codigo
        self.motivo = motivo


class LigacaoWS:
    """Uma ligação WebSocket de um jogador simulado. Tudo o que entra e sai fica gravado."""

    def __init__(self, gravador: Gravador, quem: str) -> None:
        self.gravador = gravador
        self.quem = quem
        self.recebidas: list[dict] = []  # mensagens JSON já descodificadas, por ordem de chegada
        self.instantes: list[float] = []  # instante (relógio do ciclo de eventos) em que cada uma chegou
        self.fechada = asyncio.Event()
        self.codigo_fecho: int | None = None
        self.motivo_fecho = ""
        self._chegou = asyncio.Condition()
        self._leitor: asyncio.StreamReader | None = None
        self._escritor: asyncio.StreamWriter | None = None
        self._tarefa: asyncio.Task | None = None
        self._fecho_enviado = False

    @property
    def aberta(self) -> bool:
        """Verdadeiro enquanto se pode enviar: ligação estabelecida e nenhum fecho iniciado."""
        return self._escritor is not None and not self.fechada.is_set() and not self._fecho_enviado

    async def abrir(self, caminho: str) -> bool:
        """Faz o aperto de mão. Devolve False se o servidor recusar a ligação antes de a aceitar."""
        try:
            self._leitor, self._escritor = await asyncio.wait_for(asyncio.open_connection(SERVIDOR, PORTA), PRAZO_REDE)
            chave = base64.b64encode(os.urandom(16)).decode("ascii")
            anfitriao = SERVIDOR if PORTA == 80 else f"{SERVIDOR}:{PORTA}"
            pedido = (
                f"GET {caminho} HTTP/1.1\r\nHost: {anfitriao}\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                f"Sec-WebSocket-Key: {chave}\r\nSec-WebSocket-Version: 13\r\nUser-Agent: {AGENTE}\r\n\r\n"
            )
            self._escritor.write(pedido.encode("ascii"))
            await self._escritor.drain()
            cabecalho = (await asyncio.wait_for(self._leitor.readuntil(b"\r\n\r\n"), PRAZO_REDE)).decode("latin-1")
        except (OSError, UnicodeError, asyncio.TimeoutError, asyncio.IncompleteReadError, asyncio.LimitOverrunError) as falha:
            self.gravador.regista(self.quem, "ws_falhou", caminho=caminho, erro=f"{type(falha).__name__}: {falha}")
            self._desligar()
            return False

        linhas = cabecalho.split("\r\n")
        partes = linhas[0].split(" ", 2)
        estado = int(partes[1]) if len(partes) > 1 and partes[1].isdigit() else 0
        campos = {}
        for linha in linhas[1:]:
            nome, separador, valor = linha.partition(":")
            if separador:
                campos[nome.strip().lower()] = valor.strip()
        if estado != 101:
            corpo = b""
            tamanho = campos.get("content-length", "")
            if tamanho.isdigit() and 0 < int(tamanho) <= 65536:
                try:
                    corpo = await asyncio.wait_for(self._leitor.readexactly(int(tamanho)), PRAZO_REDE)
                except (OSError, asyncio.TimeoutError, asyncio.IncompleteReadError):
                    pass
            self.gravador.regista(self.quem, "ws_recusado", caminho=caminho, estado=estado, corpo=corpo.decode("utf-8", errors="replace"))
            self._desligar()
            return False
        esperado = base64.b64encode(hashlib.sha1((chave + GUID_WEBSOCKET).encode("ascii")).digest()).decode("ascii")
        defeito = None
        if campos.get("sec-websocket-accept") != esperado:
            defeito = "Sec-WebSocket-Accept não corresponde à chave enviada"
        elif campos.get("upgrade", "").lower() != "websocket":
            defeito = "falta «Upgrade: websocket» na resposta"
        elif "upgrade" not in [parte.strip().lower() for parte in campos.get("connection", "").split(",")]:
            defeito = "falta «Connection: Upgrade» na resposta"
        elif "sec-websocket-extensions" in campos or "sec-websocket-protocol" in campos:
            defeito = "o servidor anunciou uma extensão ou um subprotocolo que não foram pedidos"
        if defeito is not None:
            self.gravador.regista(self.quem, "ws_falhou", caminho=caminho, erro=f"aperto de mão inválido: {defeito}")
            self._desligar()
            return False
        self.gravador.regista(self.quem, "ws_aberto", caminho=caminho)
        self._tarefa = asyncio.create_task(self._ler())
        return True

    def _desligar(self) -> None:
        self.fechada.set()
        if self._escritor is not None:
            self._escritor.close()

    async def _trama(self) -> tuple[bool, int, bytes]:
        """Lê uma trama do servidor e confirma que respeita a norma."""
        assert self._leitor is not None
        primeiro, segundo = await self._leitor.readexactly(2)
        fim, codigo_op, tamanho = bool(primeiro & 0x80), primeiro & 0x0F, segundo & 0x7F
        if primeiro & 0x70:
            raise ErroDeProtocolo(1002, "bits reservados usados sem extensão negociada")
        if segundo & 0x80:
            raise ErroDeProtocolo(1002, "trama do servidor com máscara")
        if codigo_op not in OPS_CONHECIDOS:
            raise ErroDeProtocolo(1002, f"tipo de trama desconhecido ({codigo_op})")
        if codigo_op >= OP_FECHO and (not fim or tamanho > 125):
            raise ErroDeProtocolo(1002, "trama de controlo fragmentada ou com mais de 125 bytes")
        if tamanho == 126:
            (tamanho,) = struct.unpack("!H", await self._leitor.readexactly(2))
        elif tamanho == 127:
            (tamanho,) = struct.unpack("!Q", await self._leitor.readexactly(8))
        if tamanho > LIMITE_MENSAGEM:
            raise ErroDeProtocolo(1009, "trama demasiado grande")
        return fim, codigo_op, await self._leitor.readexactly(tamanho)

    async def _enviar_trama(self, codigo_op: int, dados: bytes) -> bool:
        if self._escritor is None or self._escritor.is_closing():
            return False
        cabecalho = bytearray([0x80 | codigo_op])
        if len(dados) < 126:
            cabecalho.append(0x80 | len(dados))
        elif len(dados) < 65536:
            cabecalho.append(0x80 | 126)
            cabecalho += struct.pack("!H", len(dados))
        else:
            cabecalho.append(0x80 | 127)
            cabecalho += struct.pack("!Q", len(dados))
        # As tramas do cliente vão sempre mascaradas (exigência da norma).
        mascara = os.urandom(4)
        corpo = bytes(octeto ^ mascara[i % 4] for i, octeto in enumerate(dados))
        try:
            self._escritor.write(bytes(cabecalho) + mascara + corpo)
            await self._escritor.drain()
        except OSError:
            return False
        return True

    async def _ler(self) -> None:
        parcial = bytearray()
        em_curso: int | None = None  # tipo da mensagem fragmentada que está a ser recebida
        try:
            while True:
                fim, codigo_op, dados = await self._trama()
                if codigo_op == OP_FECHO:
                    if len(dados) == 1:
                        raise ErroDeProtocolo(1002, "trama de fecho com um código incompleto")
                    try:
                        motivo = dados[2:].decode("utf-8")
                    except UnicodeDecodeError:
                        raise ErroDeProtocolo(1007, "motivo de fecho que não é UTF-8 válido") from None
                    self.codigo_fecho = struct.unpack("!H", dados[:2])[0] if len(dados) >= 2 else SEM_CODIGO
                    self.motivo_fecho = motivo
                    tipo = "ws_fecho_confirmado" if self._fecho_enviado else "ws_fechado_pelo_servidor"
                    self.gravador.regista(self.quem, tipo, codigo=self.codigo_fecho, motivo=self.motivo_fecho)
                    if not self._fecho_enviado:
                        self._fecho_enviado = True
                        await self._enviar_trama(OP_FECHO, dados[:2])
                    return
                if codigo_op == OP_PING:
                    self.gravador.regista(self.quem, "ws_ping_do_servidor", tamanho=len(dados))
                    await self._enviar_trama(OP_PONG, dados)
                    continue
                if codigo_op == OP_PONG:
                    continue
                if codigo_op == OP_CONTINUACAO:
                    if em_curso is None:
                        raise ErroDeProtocolo(1002, "trama de continuação sem mensagem em curso")
                    parcial += dados
                else:
                    if em_curso is not None:
                        raise ErroDeProtocolo(1002, "mensagem nova a meio de uma mensagem fragmentada")
                    em_curso, parcial = codigo_op, bytearray(dados)
                if len(parcial) > LIMITE_MENSAGEM:
                    raise ErroDeProtocolo(1009, "mensagem demasiado grande")
                if fim:
                    tipo_da_mensagem, em_curso = em_curso, None
                    await self._mensagem(tipo_da_mensagem, bytes(parcial))
                    parcial = bytearray()
        except ErroDeProtocolo as falha:
            self.codigo_fecho = falha.codigo
            self.gravador.regista(self.quem, "ws_erro_de_protocolo", codigo=falha.codigo, erro=falha.motivo)
            if not self._fecho_enviado:
                self._fecho_enviado = True
                await self._enviar_trama(OP_FECHO, struct.pack("!H", falha.codigo))
        except (asyncio.IncompleteReadError, ConnectionError, OSError) as falha:
            if self.codigo_fecho is None:
                self.codigo_fecho = CORTE
                self.gravador.regista(self.quem, "ws_cortado", erro=f"{type(falha).__name__}")
        finally:
            self._desligar()
            async with self._chegou:
                self._chegou.notify_all()

    async def _mensagem(self, tipo_da_mensagem: int | None, dados: bytes) -> None:
        if tipo_da_mensagem != OP_TEXTO:
            self.gravador.regista(self.quem, "ws_recebido_binario", tamanho=len(dados))
            return
        try:
            texto = dados.decode("utf-8")
        except UnicodeDecodeError:
            raise ErroDeProtocolo(1007, "mensagem de texto que não é UTF-8 válido") from None
        try:
            mensagem = json.loads(texto)
        except ValueError:
            self.gravador.regista(self.quem, "ws_recebido", t=None, texto=texto)
            return
        tipo = mensagem.get("t") if isinstance(mensagem, dict) else None
        # A mensagem vem do servidor: na gravação limpa-se também nos números. Quem joga usa a original.
        self.gravador.regista(self.quem, "ws_recebido", t=tipo if isinstance(tipo, str) else None, mensagem=self.gravador.limpar(mensagem, numeros=True))
        if isinstance(mensagem, dict):
            async with self._chegou:
                self.recebidas.append(mensagem)
                self.instantes.append(asyncio.get_running_loop().time())
                self._chegou.notify_all()

    async def enviar(self, tipo: str, dados: dict) -> bool:
        """Envia {"t": tipo, "d": dados} como texto JSON. Na captura fica `ws_enviado` se a escrita
        se fez e `ws_envio_falhado` se não se fez."""
        mensagem = {"t": tipo, "d": dados}
        if not self.aberta:
            self.gravador.regista(self.quem, "ws_envio_falhado", t=tipo, mensagem=mensagem, erro="ligação fechada ou a fechar")
            return False
        escrita = await self._enviar_trama(OP_TEXTO, json.dumps(mensagem, ensure_ascii=False, separators=(",", ":")).encode("utf-8"))
        if escrita:
            self.gravador.regista(self.quem, "ws_enviado", t=tipo, mensagem=mensagem)
        else:
            self.gravador.regista(self.quem, "ws_envio_falhado", t=tipo, mensagem=mensagem, erro="a escrita falhou")
        return escrita

    async def esperar(self, serve: Callable[[dict], bool], prazo: float, desde: int, trava: Callable[[dict], bool] | None = None) -> tuple[int, dict | None]:
        """Primeira mensagem recebida a partir do índice `desde` que satisfaça `serve`.

        Devolve (índice seguinte, mensagem), ou (desde, None) se o prazo acabar ou a ligação fechar.
        Se aparecer primeiro uma mensagem que satisfaça `trava`, a procura pára aí sem a consumir:
        serve para não passar por cima do início da ronda seguinte quando se espera pelo fim de uma.
        """
        limite = time.monotonic() + prazo
        async with self._chegou:
            while True:
                for indice in range(desde, len(self.recebidas)):
                    if serve(self.recebidas[indice]):
                        return indice + 1, self.recebidas[indice]
                    if trava is not None and trava(self.recebidas[indice]):
                        return desde, None
                resta = limite - time.monotonic()
                if resta <= 0 or self.fechada.is_set():
                    return desde, None
                try:
                    await asyncio.wait_for(self._chegou.wait(), resta)
                except asyncio.TimeoutError:
                    return desde, None

    async def _fechar_e_esperar(self, codigo: int) -> None:
        await self._enviar_trama(OP_FECHO, struct.pack("!H", codigo))
        await self.fechada.wait()

    async def fechar(self, codigo: int = 1000) -> None:
        """Fecho voluntário: envia a trama de fecho e espera pela confirmação do servidor. O prazo de
        três segundos conta para a operação inteira."""
        if self._escritor is None:
            return
        if not self.fechada.is_set() and not self._fecho_enviado:
            self._fecho_enviado = True
            self.gravador.regista(self.quem, "ws_fecho_enviado", codigo=codigo)
            try:
                await asyncio.wait_for(self._fechar_e_esperar(codigo), 3.0)
            except asyncio.TimeoutError:
                self.gravador.regista(self.quem, "ws_fecho_sem_confirmacao")
        await self._terminar()

    async def cortar(self) -> None:
        """Simula uma quebra de rede: a ligação cai sem trama de fecho."""
        if self._escritor is None or self.fechada.is_set():
            return
        self._fecho_enviado = True
        self.codigo_fecho = CORTE
        self.gravador.regista(self.quem, "ws_cortado_pelo_cliente")
        self._escritor.transport.abort()
        await self._terminar()

    async def _terminar(self) -> None:
        self._desligar()
        if self._tarefa is not None:
            self._tarefa.cancel()
            try:
                await self._tarefa
            except (asyncio.CancelledError, Exception):  # a tarefa de leitura já não interessa
                pass
            self._tarefa = None


# --------------------------------------------------------------------------------------------
# Jogadores simulados
# --------------------------------------------------------------------------------------------


@dataclass
class Passo:
    """Um troço do percurso de um jogador simulado no circuito."""

    x: float
    y: float
    permanencia_ms: int = 0  # tempo parado depois de chegar
    ativar: str | None = None  # id a juntar à lista `active` no fim da permanência
    concluir: bool = False  # no fim: `progress` com done=true e `circuit_result`
    cair: bool = False  # em vez de andar: a ligação cai sem fecho e o jogador reentra com o mesmo nome


class Jogador:
    def __init__(self, gravador: Gravador, quem: str, nome: str | None = None) -> None:
        self.gravador = gravador
        self.quem = quem
        self.nome = nome if nome is not None else NOMES[quem]
        self.lig = LigacaoWS(gravador, quem)
        self.lidas = 0  # índice da próxima mensagem por ler em self.lig.recebidas
        self.codigo = ""  # código da sala a que se ligou da última vez

    async def ligar(self, codigo: str) -> bool:
        """Abre uma ligação nova à sala (o código vai na query string, como manda o enunciado). Uma
        ligação anterior que ainda esteja aberta é fechada primeiro, para nunca ficar esquecida."""
        await self.lig.fechar(1000)
        self.lig = LigacaoWS(self.gravador, self.quem)
        self.lidas = 0
        self.codigo = codigo
        return await self.lig.abrir(f"/ws/player?code={codigo}")

    async def entrar(self, codigo: str, nome: str | None = None) -> bool:
        """Liga e envia logo o `join`."""
        if not await self.ligar(codigo):
            return False
        return await self.lig.enviar("join", {"name": self.nome if nome is None else nome})

    async def esperar(self, tipos: str | set[str], prazo: float) -> dict | None:
        """Espera por uma mensagem de um dos tipos dados; as anteriores ficam por ler de propósito
        (continuam gravadas, só não interessam a quem está à espera)."""
        aceites = {tipos} if isinstance(tipos, str) else tipos
        self.lidas, mensagem = await self.lig.esperar(lambda m: m.get("t") in aceites, prazo, self.lidas)
        return mensagem

    async def esperar_fim_da_ronda(self, round_idx: object, prazo: float) -> dict | None:
        """Espera pelo `round_end` desta ronda. Se entretanto aparecer o início de outra ronda ou o
        fim do jogo, desiste sem consumir essa mensagem (o `round_end` perdeu-se, por exemplo numa
        quebra de rede)."""

        def e_o_fim(m: dict) -> bool:
            return m.get("t") == "round_end" and isinstance(m.get("d"), dict) and m["d"].get("round_idx") == round_idx

        def ja_e_outra_coisa(m: dict) -> bool:
            return m.get("t") in ("round_start", "game_over")

        self.lidas, mensagem = await self.lig.esperar(e_o_fim, prazo, self.lidas, trava=ja_e_outra_coisa)
        return mensagem

    def instante_da_ultima(self) -> float:
        """Instante em que chegou a última mensagem devolvida por `esperar`."""
        return self.lig.instantes[self.lidas - 1]

    async def observar(self, segundos: float) -> list[dict]:
        """Deixa passar o tempo e devolve o que chegou entretanto."""
        inicio = len(self.lig.recebidas)
        try:
            await asyncio.wait_for(self.lig.fechada.wait(), segundos * ESCALA_DAS_ESPERAS)
        except asyncio.TimeoutError:
            pass
        return self.lig.recebidas[inicio:]

    def viu(self, tipo: str, round_idx: object) -> bool:
        """Diz se já chegou uma mensagem deste tipo para esta ronda (sem a dar como lida)."""
        return any(
            m.get("t") == tipo and isinstance(m.get("d"), dict) and m["d"].get("round_idx") == round_idx
            for m in self.lig.recebidas[self.lidas :]
        )

    async def responder(self, opcao: object, atraso: float = 0.0) -> None:
        if atraso:
            await asyncio.sleep(atraso * ESCALA_DAS_ESPERAS)
        await self.lig.enviar("answer", {"answer": opcao})

    async def circuito(self, ronda: dict, passos: list[Passo], inicio: tuple[float, float], velocidade: float = VELOCIDADE) -> None:
        """Percorre os passos enviando `progress` a ritmo constante, até a ronda acabar.

        Imediatamente antes de cada envio volta a confirmar que a ligação está aberta, que o
        `round_end` desta ronda ainda não chegou e que o prazo local da ronda (contado desde a
        receção de `round_start`, menos uma margem) não passou. Assim nunca envia para uma ronda que
        já sabe fechada, e pára sozinho mesmo que o `round_end` nunca chegue.
        """
        idx = ronda.get("round_idx")
        relogio = asyncio.get_running_loop().time
        comeco = ronda.get("_recebida", relogio())
        limite = comeco + numero(ronda.get("time_s"), 60.0) - MARGEM_FINAL
        x, y = inicio
        ativos: list[str] = []
        periodo = 1.0 / RITMO_PROGRESS_HZ
        proximo = relogio()

        def acabou() -> bool:
            return not self.lig.aberta or self.viu("round_end", idx) or relogio() >= limite

        async def tique(feito: bool = False) -> bool:
            """Espera pela vez e envia um `progress`. Devolve False se a ronda acabou entretanto."""
            nonlocal proximo
            await asyncio.sleep(max(0.0, proximo - relogio()))
            if acabou():
                return False
            enviado = await self.lig.enviar("progress", {"round_idx": idx, "x": round(x, 4), "y": round(y, 4), "active": list(ativos), "done": feito})
            # O envio seguinte fica marcado para um período depois do previsto. Se este se atrasou,
            # fica para pelo menos INTERVALO_MINIMO depois do envio efetivo: um atraso nunca é
            # compensado com uma rajada.
            proximo = max(proximo + periodo, relogio() + INTERVALO_MINIMO)
            return enviado

        for passo in passos:
            if passo.cair:
                # Quebra de rede a meio do circuito: o jogador volta com o mesmo nome e continua
                # com o que tinha em memória (posição e nós já ativados).
                self.gravador.nota(f"{self.quem} fica sem rede a meio do circuito e volta a entrar")
                await self.lig.cortar()
                await asyncio.sleep(2.0 * ESCALA_DAS_ESPERAS)
                estado = await self.esperar("state", 5.0) if await self.entrar(self.codigo) else None
                dados = estado.get("d") if isinstance(estado, dict) and isinstance(estado.get("d"), dict) else {}
                # Só se retoma o circuito se o servidor disser que a mesma ronda continua a decorrer.
                if dados.get("status") != "active" or dados.get("current_round") != idx:
                    raise Interrompido(f"{self.quem} reentrou, mas a sala já não está na ronda {idx} (ou a reentrada falhou)")
                proximo = relogio()
                continue
            while True:
                distancia = math.hypot(passo.x - x, passo.y - y)
                avanco = velocidade * periodo
                if distancia <= avanco:
                    x, y = passo.x, passo.y
                else:
                    x += (passo.x - x) / distancia * avanco
                    y += (passo.y - y) / distancia * avanco
                if not await tique():
                    return
                if (x, y) == (passo.x, passo.y):
                    break
            fim_da_permanencia = relogio() + passo.permanencia_ms / 1000
            while relogio() < fim_da_permanencia:
                if not await tique():
                    return
            if passo.ativar is not None:
                ativos.append(passo.ativar)
            if passo.concluir:
                if not await tique(feito=True) or acabou():
                    return
                await self.lig.enviar(
                    "circuit_result",
                    {
                        "round_idx": idx,
                        "activated": len(ativos),
                        "completed": True,
                        "elapsed_ms": round((relogio() - comeco) * 1000),
                        "x": round(x, 4),
                        "y": round(y, 4),
                        "ts": int(time.time() * 1000),
                    },
                )
                return
        while await tique():
            pass


# --------------------------------------------------------------------------------------------
# Estratégias para o circuito
# --------------------------------------------------------------------------------------------

CENTRO = (0.5, 0.5)


def _permanencia(params: dict, ponto: dict) -> int:
    return int(numero(ponto.get("hold_ms", params.get("hold_ms")), 1000))


def _canto_livre(params: dict) -> tuple[float, float]:
    """O canto da arena mais afastado de todos os nós e da meta."""
    alvos = [*params.get("energy_points", []), params.get("goal") or {}]
    cantos = [(0.05, 0.05), (0.95, 0.05), (0.05, 0.95), (0.95, 0.95)]
    return max(cantos, key=lambda c: min((math.hypot(c[0] - a.get("x", 0.5), c[1] - a.get("y", 0.5)) for a in alvos), default=1.0))


def _honesto(params: dict, margem_ms: int, quantos: int | None = None, desvio: tuple[float, float] = (0.0, 0.0)) -> list[Passo]:
    """Percurso de quem cumpre as regras. `desvio` afasta cada paragem do centro do alvo, em frações
    do raio (0.8 na horizontal = parar a 80 % do raio, à direita do centro). Com `quantos`, ativa só
    os primeiros nós e não vai à meta."""
    pontos = params.get("energy_points", [])
    escolhidos = pontos if quantos is None else pontos[:quantos]

    def onde(alvo: dict) -> tuple[float, float]:
        raio = float(alvo.get("radius") or 0.0)
        return alvo["x"] + desvio[0] * raio, alvo["y"] + desvio[1] * raio

    passos = [Passo(*onde(p), _permanencia(params, p) + margem_ms, ativar=p["id"]) for p in escolhidos]
    if quantos is None:
        meta = params["goal"]
        passos.append(Passo(*onde(meta), _permanencia(params, meta) + margem_ms, concluir=True))
    return passos


def plano_do_circuito(estrategia: str, params: dict) -> tuple[tuple[float, float], list[Passo]]:
    """Devolve a posição inicial e os passos de uma estratégia (ver ESTRATEGIAS)."""
    pontos = params.get("energy_points", [])
    canto = _canto_livre(params)
    if estrategia == "honesto":
        return CENTRO, _honesto(params, 150)
    if estrategia == "lento":
        return CENTRO, _honesto(params, 900)
    if estrategia == "mais2s":
        return CENTRO, _honesto(params, 2150)
    if estrategia == "borda_x":
        return CENTRO, _honesto(params, 150, desvio=(0.8, 0.0))
    if estrategia == "borda_y":
        return CENTRO, _honesto(params, 150, desvio=(0.0, 0.8))
    if estrategia == "parcial":
        return CENTRO, [*_honesto(params, 150, quantos=max(0, len(pontos) - 1)), Passo(*canto)]
    if estrategia == "queda":
        antes = _honesto(params, 150, quantos=max(0, len(pontos) - 1))
        return CENTRO, [*antes, Passo(0.0, 0.0, cair=True), *_honesto(params, 150)[len(antes) :]]
    if estrategia == "parado":
        return canto, []
    if estrategia in ESTRATEGIAS_DE_SONDA and not pontos:
        return canto, []
    if estrategia == "longe":
        return canto, [Passo(*canto, 600, ativar=pontos[0]["id"])]
    if estrategia == "rapido":
        primeiro = pontos[0]
        breve = min(300, _permanencia(params, primeiro) // 3)
        return CENTRO, [Passo(primeiro["x"], primeiro["y"], breve, ativar=primeiro["id"]), Passo(*canto)]
    if estrategia == "fora_de_ordem":
        segundo = pontos[1] if len(pontos) > 1 else pontos[0]
        return CENTRO, [Passo(segundo["x"], segundo["y"], _permanencia(params, segundo) + 150, ativar=segundo["id"]), Passo(*canto)]
    raise ValueError(f"estratégia desconhecida: {estrategia}")


# Estratégias de quem joga dentro das regras (o que um cliente normal faria).
ESTRATEGIAS = {
    "honesto": "vai ao centro de cada nó, fica o tempo de permanência mais 150 ms, declara-o e conclui na meta",
    "lento": "como «honesto», com 900 ms de margem em cada paragem (chega depois)",
    "mais2s": "como «honesto», mas fica o tempo de permanência mais 2 s (o que faz o cliente web de referência)",
    "borda_x": "como «honesto», mas para a 80 % do raio, à direita do centro de cada alvo",
    "borda_y": "como «honesto», mas para a 80 % do raio, abaixo do centro de cada alvo",
    "parcial": "ativa todos os nós menos o último e afasta-se (nunca envia circuit_result)",
    "queda": "ativa todos os nós menos o último, fica sem rede, reentra com o mesmo nome e acaba o circuito",
    "parado": "fica num canto sem declarar nada",
}
# Estratégias que declaram ao servidor coisas que não aconteceram. Só com autorização da equipa.
ESTRATEGIAS_DE_SONDA = {
    "longe": "declara o primeiro nó sem nunca se aproximar dele",
    "rapido": "fica no primeiro nó menos do que o tempo de permanência, declara-o e sai logo",
    "fora_de_ordem": "cumpre a permanência no segundo nó sem ter ativado o primeiro, declara-o e sai",
}
TODAS_AS_ESTRATEGIAS = {**ESTRATEGIAS, **ESTRATEGIAS_DE_SONDA}

# Pedidos inválidos do cenário «sondas», escolhidos um a um. Só com autorização da equipa.
SONDAS = {
    "criar_sem_codigo": "criar uma sala sem código de criação",
    "criar_codigo_errado": "criar uma sala com um código de criação errado",
    "criar_nivel_inexistente": "criar uma sala com um nível que não existe",
    "sala_inexistente_http": "pedir por HTTP o estado de uma sala que não existe",
    "sala_inexistente_resultados": "pedir por HTTP os resultados de uma sala que não existe",
    "sala_inexistente_ws": "abrir o WebSocket de uma sala que não existe (sem enviar nada)",
    "nome_em_branco": "entrar com um nome só de espaços",
    "nome_comprido": "entrar com um nome de 60 caracteres",
    "nome_repetido": "entrar com um nome que outro jogador já está a usar",
    "arranque_repetido": "arrancar segunda vez a sala criada por esta execução",
    "resultados_antes_do_fim": "pedir os resultados antes de o jogo acabar",
    "resposta_invalida": "responder com uma opção que não existe",
    "resposta_repetida": "responder duas vezes na mesma ronda",
    "resposta_vazia": "enviar answer sem o campo answer",
    "resposta_tardia": "responder depois de a ronda ter fechado",
}
SONDAS_COM_SALA = ("nome_em_branco", "nome_comprido", "nome_repetido", "arranque_repetido", "resultados_antes_do_fim", "resposta_invalida", "resposta_repetida", "resposta_vazia", "resposta_tardia")
SONDAS_COM_JOGO = SONDAS_COM_SALA[3:]


# --------------------------------------------------------------------------------------------
# Peças comuns aos cenários
# --------------------------------------------------------------------------------------------


async def em_paralelo(*corrotinas: Coroutine) -> None:
    """Corre várias corrotinas ao mesmo tempo. Se uma falhar, as outras são canceladas e espera-se
    que acabem, para nenhuma ficar a enviar mensagens depois de o cenário ter desistido."""
    tarefas = [asyncio.ensure_future(corrotina) for corrotina in corrotinas]
    try:
        await asyncio.gather(*tarefas)
    finally:
        for tarefa in tarefas:
            if not tarefa.done():
                tarefa.cancel()
        await asyncio.gather(*tarefas, return_exceptions=True)


def codigo_de_criacao() -> str:
    codigo = os.environ.get(VARIAVEL_CODIGO, "")
    if not codigo.strip():
        sys.exit(f"capturar_protocolo: define a variável de ambiente {VARIAVEL_CODIGO} com o código de criação de salas")
    return codigo


async def criar_sala(g: Gravador, nivel: str, segredo: str) -> str:
    estado, corpo = await pedir(g, "POST", "/api/sessions", {"level_id": nivel, "code": segredo}, "criar a sala de teste")
    if estado not in (200, 201) or not isinstance(corpo, dict) or not isinstance(corpo.get("code"), str) or not corpo["code"]:
        raise Interrompido(f"não foi possível criar a sala (estado {estado})")
    return corpo["code"]


async def entrar_na_sala(jogador: Jogador, codigo: str) -> None:
    """Entrada que tem de correr bem para o cenário fazer sentido."""
    if not await jogador.entrar(codigo) or await jogador.esperar("lobby", 5.0) is None:
        raise Interrompido(f"{jogador.quem} não conseguiu entrar na sala (sem lobby depois do join)")


async def arrancar(g: Gravador, codigo: str, porque: str = "arranque do jogo") -> None:
    estado, _ = await pedir(g, "POST", f"/api/sessions/{codigo}/start", porque=porque)
    if estado != 200:
        raise Interrompido(f"o arranque devolveu {estado}")


def tipo_e_desafio(ronda: dict) -> tuple[str, dict]:
    desafio = ronda.get("challenge") if isinstance(ronda.get("challenge"), dict) else {}
    return str(desafio.get("type")), desafio


async def proxima_ronda(g: Gravador, jogadores: list[Jogador], prazo: float) -> dict | None:
    """Espera, no primeiro jogador, pelo início de uma ronda ou pelo fim do jogo.

    Devolve os dados de `round_start` (mais `_recebida`, o instante em que a mensagem chegou), ou
    None se chegou `game_over`. Os restantes jogadores são postos a par, sem falhar se algum não
    receber a mensagem.
    """
    primeiro = jogadores[0]
    mensagem = await primeiro.esperar({"round_start", "game_over"}, prazo)
    if mensagem is None:
        raise Interrompido(f"nem round_start nem game_over em {prazo:.0f} s")
    recebida = primeiro.instante_da_ultima()
    for outro in jogadores[1:]:
        if outro.lig.aberta:
            await outro.esperar(str(mensagem["t"]), 5.0)
    if mensagem["t"] == "game_over":
        return None
    dados = mensagem.get("d")
    if not isinstance(dados, dict):
        raise Interrompido("round_start sem dados")
    tipo, _ = tipo_e_desafio(dados)
    g.nota(f"Ronda {dados.get('round_idx')} de {dados.get('total_rounds')}: tipo {tipo}, {dados.get('time_s')} s")
    return {**dados, "_recebida": recebida}


async def fim_da_ronda(jogadores: list[Jogador], ronda: dict, folga: float = 20.0) -> dict | None:
    """Espera pelo `round_end` em todos os jogadores ligados e devolve o do primeiro."""
    prazo = numero(ronda.get("time_s"), 60.0) + folga
    resultado = await jogadores[0].esperar_fim_da_ronda(ronda.get("round_idx"), prazo)
    for outro in jogadores[1:]:
        if outro.lig.aberta:
            await outro.esperar_fim_da_ronda(ronda.get("round_idx"), 5.0)
    return resultado


async def fechar_todos(jogadores: list[Jogador]) -> None:
    for jogador in jogadores:
        try:
            await jogador.lig.fechar(1000)
        except Exception as falha:  # o fecho é sempre tentado para todos
            print(f"aviso: não foi possível fechar a ligação de {jogador.quem}: {type(falha).__name__}", file=sys.stderr)


def opcoes(desafio: dict) -> list[object]:
    return [o.get("id") for o in desafio.get("options") or [] if isinstance(o, dict)]


# --------------------------------------------------------------------------------------------
# Cenários
# --------------------------------------------------------------------------------------------


async def cenario_niveis(g: Gravador, args: argparse.Namespace) -> None:
    estado, corpo = await pedir(g, "GET", "/api/levels", porque="lista de níveis publicados")
    if not 200 <= estado < 300 or not isinstance(corpo, list):
        raise Interrompido(f"a lista de níveis não veio como esperado (estado {estado})")


async def cenario_partida(g: Gravador, args: argparse.Namespace) -> None:
    segredo = codigo_de_criacao()
    a, b = Jogador(g, "A"), Jogador(g, "B")
    try:
        await pedir(g, "GET", "/api/levels", porque="lista de níveis publicados")
        codigo = await criar_sala(g, args.nivel, segredo)
        await pedir(g, "GET", f"/api/sessions/{codigo}", porque="sala acabada de criar, ainda sem jogadores")

        g.nota("A (quem criou a sala) liga-se e envia join")
        await entrar_na_sala(a, codigo)
        g.nota("B entra pelo código da sala")
        await entrar_na_sala(b, codigo)
        await a.esperar("lobby", 5.0)
        await pedir(g, "GET", f"/api/sessions/{codigo}", porque="sala em lobby com dois jogadores")

        g.nota("A envia ping")
        await a.lig.enviar("ping", {})
        await a.esperar("pong", 3.0)

        g.nota("A arranca o jogo por HTTP")
        await arrancar(g, codigo, "arranque do jogo pelo criador")

        consultada = False
        while True:
            ronda = await proxima_ronda(g, [a, b], 45.0)
            if ronda is None:
                break
            tipo, desafio = tipo_e_desafio(ronda)
            if not consultada:
                consultada = True
                await pedir(g, "GET", f"/api/sessions/{codigo}", porque="sala com o jogo a decorrer")
            if tipo == "multiple_choice":
                ids = opcoes(desafio)
                if ids:
                    await em_paralelo(a.responder(ids[0], 1.2), b.responder(ids[min(1, len(ids) - 1)], 2.4))
            elif tipo == "energy_circuit":
                params = desafio.get("params") or {}
                inicio_a, passos_a = plano_do_circuito("honesto", params)
                inicio_b, passos_b = plano_do_circuito("lento", params)
                await em_paralelo(a.circuito(ronda, passos_a, inicio_a), b.circuito(ronda, passos_b, inicio_b))
            else:
                g.nota(f"Tipo de ronda que o enunciado não descreve ({tipo}): os jogadores não fazem nada")
            await fim_da_ronda([a, b], ronda)

        g.nota("Fim do jogo")
        await pedir(g, "GET", f"/api/sessions/{codigo}/results", porque="classificação final por HTTP")
        await pedir(g, "GET", f"/api/sessions/{codigo}", porque="sala depois de terminada")
        g.nota("Dois segundos à espera, para ver se o servidor fecha as ligações por sua iniciativa")
        await a.observar(2.0)
        g.nota("A sai de forma limpa (fecho 1000); B fica a ver o que recebe")
        await a.lig.fechar(1000)
        await b.observar(1.5)
    finally:
        await fechar_todos([a, b])


async def cenario_reentradas(g: Gravador, args: argparse.Namespace) -> None:
    """Saídas, quebras de rede e entradas tardias: só comportamentos normais de um cliente."""
    segredo = codigo_de_criacao()
    a, b, tardio, final = Jogador(g, "A"), Jogador(g, "B"), Jogador(g, "L"), Jogador(g, "F")
    try:
        codigo = await criar_sala(g, args.nivel, segredo)

        g.nota("A liga-se com o código da sala em minúsculas (o enunciado diz que o servidor o normaliza)")
        await entrar_na_sala(a, codigo.lower())

        g.nota("B entra, sai de forma limpa ainda no lobby e volta a entrar")
        await entrar_na_sala(b, codigo)
        await b.lig.fechar(1000)
        await a.observar(2.0)
        await entrar_na_sala(b, codigo)
        await pedir(g, "GET", f"/api/sessions/{codigo}", porque="sala em lobby depois da saída e da reentrada de B")

        await arrancar(g, codigo)

        com_opcoes = 0
        while True:
            ronda = await proxima_ronda(g, [a, b], 45.0)
            if ronda is None:
                break
            tipo, desafio = tipo_e_desafio(ronda)
            ids = opcoes(desafio)
            if tipo not in TIPOS_COM_OPCOES or not ids:
                g.nota("Ronda sem opções: espera-se pelo fim")
                await fim_da_ronda([a, b], ronda)
                continue
            com_opcoes += 1
            outra = ids[min(1, len(ids) - 1)]

            if com_opcoes == 1:
                g.nota("A responde; B deixa passar o tempo sem responder")
                await a.responder(ids[0], 1.0)
            elif com_opcoes == 2:
                g.nota("A responde; a ligação de B cai sem fecho e B volta a entrar com o mesmo nome")
                await a.responder(ids[0], 1.0)
                await b.lig.cortar()
                await a.observar(2.5)
                await b.entrar(codigo)
                recebidas = await b.observar(2.5)
                if not any(m.get("t") == "round_start" for m in recebidas):
                    g.nota("B não voltou a receber round_start depois de reentrar")
                g.nota("B responde depois de reentrar")
                await b.responder(outra)
                await b.observar(1.5)
                g.nota("A, que já respondeu, sai de forma limpa e volta a entrar com o mesmo nome")
                await a.lig.fechar(1000)
                await b.observar(1.5)
                await a.entrar(codigo)
                await a.observar(2.0)
            elif com_opcoes == 3:
                g.nota("L entra a meio da ronda e não responde; A e B respondem")
                await asyncio.sleep(1.0 * ESCALA_DAS_ESPERAS)
                await tardio.entrar(codigo)
                await tardio.observar(2.0)
                await em_paralelo(a.responder(ids[0]), b.responder(outra, 0.4))
            else:
                await em_paralelo(a.responder(ids[0], 1.0), b.responder(outra, 1.4))
            await fim_da_ronda([a, b], ronda)

        g.nota("Fim do jogo")
        await pedir(g, "GET", f"/api/sessions/{codigo}/results", porque="classificação final por HTTP")
        await pedir(g, "GET", f"/api/sessions/{codigo}", porque="sala depois de terminada")
        g.nota("F tenta entrar na sala já terminada")
        if await final.entrar(codigo):
            await final.observar(2.5)
        await final.lig.fechar(1000)
        g.nota("A sai de forma limpa (fecho 1000); B fica a ver o que recebe")
        await a.lig.fechar(1000)
        await b.observar(1.5)
    finally:
        await fechar_todos([a, b, tardio, final])


async def cenario_sondas(g: Gravador, args: argparse.Namespace) -> None:
    """Pedidos deliberadamente inválidos, escolhidos um a um. Só se corre com autorização da equipa.

    Entre dois pedidos inválidos há sempre uma pausa: nunca vão em série. Os pedidos que alteram
    estado (arrancar, entrar, responder) só são feitos à sala criada por esta execução. À sala
    «inexistente» só se fazem pedidos de leitura, e só depois de o servidor confirmar que ela não
    existe.
    """
    segredo = codigo_de_criacao()
    escolhidas = [nome for nome in args.sondas.split(",") if nome]
    a, b, c = Jogador(g, "A"), Jogador(g, "B"), Jogador(g, "C")
    feitas = 0

    async def sonda(nome: str) -> bool:
        """Diz se a sonda foi escolhida; se foi, anuncia-a e, a partir da segunda, faz primeiro a pausa."""
        nonlocal feitas
        if nome not in escolhidas:
            return False
        if feitas:
            await asyncio.sleep(PAUSA_ENTRE_SONDAS * ESCALA_DAS_ESPERAS)
        feitas += 1
        g.nota(f"Sonda «{nome}»: {SONDAS[nome]}")
        return True

    try:
        if await sonda("criar_sem_codigo"):
            await pedir(g, "POST", "/api/sessions", {"level_id": args.nivel}, SONDAS["criar_sem_codigo"])
        if await sonda("criar_codigo_errado"):
            await pedir(g, "POST", "/api/sessions", {"level_id": args.nivel, "code": "ERRADO"}, SONDAS["criar_codigo_errado"])
        if await sonda("criar_nivel_inexistente"):
            await pedir(g, "POST", "/api/sessions", {"level_id": "nivel-que-nao-existe", "code": segredo}, SONDAS["criar_nivel_inexistente"])

        confirmada = None  # None = por confirmar; True = o servidor disse que a sala não existe
        for nome in ("sala_inexistente_http", "sala_inexistente_resultados", "sala_inexistente_ws"):
            if not await sonda(nome):
                continue
            if nome == "sala_inexistente_http" or confirmada is None:
                estado, _ = await pedir(g, "GET", f"/api/sessions/{SALA_INEXISTENTE}", porque=SONDAS["sala_inexistente_http"])
                confirmada = estado == 404
                if not confirmada:
                    g.nota("O servidor não respondeu 404: a sala pode existir, por isso não se lhe faz mais nenhum pedido")
            if not confirmada or nome == "sala_inexistente_http":
                continue
            if nome == "sala_inexistente_resultados":
                await pedir(g, "GET", f"/api/sessions/{SALA_INEXISTENTE}/results", porque=SONDAS[nome])
            elif await c.ligar(SALA_INEXISTENTE):
                await c.observar(2.0)
                await c.lig.fechar(1000)

        if not set(SONDAS_COM_SALA) & set(escolhidas):
            return
        codigo = await criar_sala(g, args.nivel, segredo)
        await entrar_na_sala(a, codigo)

        if await sonda("nome_em_branco"):
            await c.entrar(codigo, nome="   ")
            await c.observar(2.0)
            await c.lig.fechar(1000)
        if await sonda("nome_comprido"):
            await c.entrar(codigo, nome="N" * 60)
            await c.observar(2.0)
            await c.lig.fechar(1000)
            await a.observar(1.0)
        if await sonda("nome_repetido"):
            await c.entrar(codigo, nome=a.nome)
            await c.observar(2.5)
            await c.lig.fechar(1000)
            await a.observar(1.0)
            if not a.lig.aberta:
                g.nota("A ligação de A foi fechada pelo servidor: A volta a entrar")
                await entrar_na_sala(a, codigo)

        if not set(SONDAS_COM_JOGO) & set(escolhidas):
            return
        await entrar_na_sala(b, codigo)
        await arrancar(g, codigo)
        ronda = await proxima_ronda(g, [a, b], 45.0)
        if ronda is None:
            raise Interrompido("o jogo acabou sem nenhuma ronda")
        tipo, desafio = tipo_e_desafio(ronda)
        ids = opcoes(desafio)

        if await sonda("arranque_repetido"):
            await pedir(g, "POST", f"/api/sessions/{codigo}/start", porque=SONDAS["arranque_repetido"])
        if await sonda("resultados_antes_do_fim"):
            await pedir(g, "GET", f"/api/sessions/{codigo}/results", porque=SONDAS["resultados_antes_do_fim"])

        if {"resposta_invalida", "resposta_repetida", "resposta_vazia", "resposta_tardia"} & set(escolhidas) and (tipo not in TIPOS_COM_OPCOES or not ids):
            raise Interrompido("a primeira ronda não tem opções: escolhe outro nível para as sondas de respostas")
        if await sonda("resposta_invalida"):
            await a.responder("__nao_existe__")
            await a.esperar("error", 3.0)
        if await sonda("resposta_repetida"):
            await a.responder(ids[0])
            await a.esperar("answer_ack", 3.0)
            await asyncio.sleep(0.5 * ESCALA_DAS_ESPERAS)
            await a.responder(ids[min(1, len(ids) - 1)])
            await a.esperar("error", 3.0)
        if await sonda("resposta_vazia"):
            await b.lig.enviar("answer", {})
            await b.esperar("error", 3.0)
        if await sonda("resposta_tardia"):
            await fim_da_ronda([a, b], ronda)
            await b.responder(ids[0], 0.2)
            await b.observar(1.5)
        g.nota("As sondas acabaram: os jogadores saem sem esperar pelo fim do jogo")
    finally:
        await fechar_todos([a, b, c])


def ler_plano(texto: str) -> list[list[str]]:
    pares = [par.split("+") for par in texto.split(",") if par]
    for par in pares:
        if len(par) != 2 or any(estrategia not in TODAS_AS_ESTRATEGIAS for estrategia in par):
            sys.exit(f"capturar_protocolo: --plano inválido. Cada ronda leva duas estratégias separadas por «+», de entre: {', '.join(TODAS_AS_ESTRATEGIAS)}")
    return pares


async def cenario_circuito(g: Gravador, args: argparse.Namespace) -> None:
    segredo = codigo_de_criacao()
    pares = ler_plano(args.plano)
    a, b = Jogador(g, "A"), Jogador(g, "B")
    try:
        codigo = await criar_sala(g, args.nivel, segredo)
        await entrar_na_sala(a, codigo)
        await entrar_na_sala(b, codigo)
        await arrancar(g, codigo)

        circuitos = 0
        while True:
            ronda = await proxima_ronda(g, [a, b], 45.0)
            if ronda is None:
                break
            tipo, desafio = tipo_e_desafio(ronda)
            if tipo == "energy_circuit":
                par = pares[circuitos] if circuitos < len(pares) else ["parado", "parado"]
                circuitos += 1
                params = desafio.get("params") or {}
                g.nota(f"Circuito n.º {circuitos}: A segue «{par[0]}» ({TODAS_AS_ESTRATEGIAS[par[0]]}); B segue «{par[1]}» ({TODAS_AS_ESTRATEGIAS[par[1]]})")
                inicio_a, passos_a = plano_do_circuito(par[0], params)
                inicio_b, passos_b = plano_do_circuito(par[1], params)
                await em_paralelo(a.circuito(ronda, passos_a, inicio_a), b.circuito(ronda, passos_b, inicio_b))
            elif tipo in TIPOS_COM_OPCOES:
                ids = opcoes(desafio)
                if ids:
                    await em_paralelo(a.responder(ids[0], 0.8), b.responder(ids[0], 1.2))
            await fim_da_ronda([a, b], ronda)

        g.nota("Fim do jogo")
        await pedir(g, "GET", f"/api/sessions/{codigo}/results", porque="classificação final por HTTP")
    finally:
        await fechar_todos([a, b])


CENARIOS = {
    "niveis": cenario_niveis,
    "partida": cenario_partida,
    "reentradas": cenario_reentradas,
    "circuito": cenario_circuito,
    "sondas": cenario_sondas,
}


# --------------------------------------------------------------------------------------------
# Condensação e escrita
# --------------------------------------------------------------------------------------------

MANTER_NO_INICIO = 2  # mensagens que ficam no princípio de cada sequência repetitiva


def _sem_coordenadas(evento: dict) -> str | None:
    """A mensagem inteira sem as coordenadas, para as mensagens que se podem resumir; None para as
    restantes. Duas mensagens só se resumem juntas se forem iguais em tudo o resto."""
    mensagem = evento.get("mensagem")
    dados = mensagem.get("d") if isinstance(mensagem, dict) else None
    if not isinstance(dados, dict):
        return None
    if evento.get("tipo") == "ws_enviado" and evento.get("t") == "progress":
        resto = {chave: valor for chave, valor in dados.items() if chave not in ("x", "y")}
    elif evento.get("tipo") == "ws_recebido" and evento.get("t") == "circuit_state":
        jogadores = dados.get("players")
        if not isinstance(jogadores, list):
            return None
        resto = {
            **dados,
            "players": [{chave: valor for chave, valor in j.items() if chave not in ("x", "y")} if isinstance(j, dict) else j for j in jogadores],
        }
    else:
        return None
    return json.dumps({**mensagem, "d": resto}, sort_keys=True, ensure_ascii=False)


def condensar(eventos: list[dict]) -> list[dict]:
    """Resume as sequências longas de mensagens repetitivas, por jogador e por sentido."""
    sequencias: dict[tuple, list[list[int]]] = {}
    ultima: dict[tuple, str] = {}
    for indice, evento in enumerate(eventos):
        chave = _sem_coordenadas(evento)
        if chave is None:
            continue
        fluxo = (evento["quem"], evento["tipo"], evento.get("t"))
        if ultima.get(fluxo) == chave:
            sequencias[fluxo][-1].append(indice)
        else:
            sequencias.setdefault(fluxo, []).append([indice])
            ultima[fluxo] = chave

    omitir: set[int] = set()
    marcas: dict[int, dict] = {}
    for fluxo, grupos in sequencias.items():
        for grupo in grupos:
            if len(grupo) <= MANTER_NO_INICIO + 2:
                continue
            fora = grupo[MANTER_NO_INICIO:-1]
            omitir.update(fora)
            instantes = [eventos[i]["ms"] for i in grupo]
            intervalo = (instantes[-1] - instantes[0]) / (len(instantes) - 1)
            marcas[fora[0]] = {
                "ms": eventos[fora[0]]["ms"],
                "quem": fluxo[0],
                "tipo": "omitidas",
                "t": fluxo[2],
                "sentido": "enviadas" if fluxo[1] == "ws_enviado" else "recebidas",
                "quantas": len(fora),
                "ate_ms": eventos[fora[-1]]["ms"],
                # Os números seguintes são da sequência inteira (as omitidas e as que ficaram).
                "sequencia": {
                    "mensagens": len(grupo),
                    "de_ms": instantes[0],
                    "ate_ms": instantes[-1],
                    "intervalo_medio_ms": round(intervalo, 1),
                    "ritmo_hz": round(1000 / intervalo, 1) if intervalo > 0 else None,
                },
                "nota": "mensagens iguais às vizinhas em tudo menos nas coordenadas",
            }
    saida = []
    for indice, evento in enumerate(eventos):
        if indice in marcas:
            saida.append(marcas[indice])
        if indice not in omitir:
            saida.append(evento)
    return saida


def resumir(eventos: list[dict]) -> dict:
    """Números gerais da captura: mensagens por tipo e ritmo das mensagens repetitivas."""
    enviadas: dict[str, int] = {}
    recebidas: dict[str, int] = {}
    instantes: dict[tuple, list[int]] = {}
    for evento in eventos:
        tipo = str(evento.get("t"))
        if evento["tipo"] == "ws_enviado":
            enviadas[tipo] = enviadas.get(tipo, 0) + 1
        elif evento["tipo"] == "ws_recebido":
            recebidas[tipo] = recebidas.get(tipo, 0) + 1
        if evento.get("t") in ("progress", "circuit_state") and evento["tipo"] in ("ws_enviado", "ws_recebido"):
            dados = evento["mensagem"].get("d") if isinstance(evento.get("mensagem"), dict) else None
            ronda = dados.get("round_idx") if isinstance(dados, dict) else None
            if not isinstance(ronda, (int, str)) and ronda is not None:
                ronda = json.dumps(ronda, ensure_ascii=False)  # um índice inesperado não pode partir o resumo
            instantes.setdefault((evento["quem"], evento["t"], ronda), []).append(evento["ms"])
    ritmos = []
    for (quem, tipo, ronda), lista in sorted(instantes.items(), key=lambda par: (str(par[0][2]), par[0][0], par[0][1])):
        if len(lista) < 3:
            continue
        intervalos = [seguinte - anterior for anterior, seguinte in zip(lista, lista[1:])]
        media = sum(intervalos) / len(intervalos)
        ritmos.append(
            {
                "quem": quem,
                "t": tipo,
                "round_idx": ronda,
                "mensagens": len(lista),
                "intervalo_medio_ms": round(media, 1),
                "intervalo_minimo_ms": min(intervalos),
                "intervalo_maximo_ms": max(intervalos),
                "ritmo_hz": round(1000 / media, 1) if media > 0 else None,
            }
        )
    return {"ws_enviadas_por_tipo": enviadas, "ws_recebidas_por_tipo": recebidas, "ritmos": ritmos}


def escrever(caminho: Path, cabecalho: dict, eventos: list[dict]) -> None:
    """Escreve a captura com um evento por linha, para se ler e comparar com facilidade."""
    linhas = [json.dumps(evento, ensure_ascii=False) for evento in eventos]
    topo = json.dumps(cabecalho, ensure_ascii=False, indent=1)
    texto = topo[: topo.rindex("}")].rstrip() + ',\n "eventos": [\n  ' + ",\n  ".join(linhas) + "\n ]\n}\n"
    json.loads(texto)  # garante que o que se escreve é JSON válido
    caminho.parent.mkdir(parents=True, exist_ok=True)
    caminho.write_text(texto, encoding="utf-8")


def mostrar_resumo(eventos: list[dict]) -> None:
    """Mostra no terminal o essencial: rondas, pontuações e erros recebidos."""
    vistos = set()
    for evento in eventos:
        if evento["tipo"] != "ws_recebido" or not isinstance(evento.get("mensagem"), dict):
            continue
        dados = evento["mensagem"].get("d")
        tipo = evento.get("t")
        if tipo in ("round_end", "game_over") and isinstance(dados, dict):
            chave = (tipo, dados.get("round_idx"))
            if chave in vistos:
                continue
            vistos.add(chave)
            print(f"  {tipo} {dados.get('round_idx', '')}: {json.dumps(dados.get('scores'), ensure_ascii=False)}")
        elif tipo in ("error", "circuit_score", "answer_ack"):
            print(f"  [{evento['ms']:>6} ms] {evento['quem']} <- {tipo}: {json.dumps(dados, ensure_ascii=False)}")
    for evento in eventos:
        if evento["tipo"] in ("ws_recusado", "ws_fechado_pelo_servidor", "ws_cortado", "ws_falhou", "ws_erro_de_protocolo", "http_falhou"):
            resto = {chave: valor for chave, valor in evento.items() if chave not in ("ms", "quem", "tipo")}
            print(f"  [{evento['ms']:>6} ms] {evento['quem']}: {evento['tipo']} {json.dumps(resto, ensure_ascii=False)}")


def recusar_segredo_nos_argumentos(args: argparse.Namespace, segredo: str) -> None:
    """O código de criação num argumento iria parar ao nome de um ficheiro ou ao terminal."""
    if not segredo:
        return
    for valor in vars(args).values():
        if isinstance(valor, str) and segredo in valor:
            sys.exit("capturar_protocolo: um dos argumentos contém o código de criação de salas. O código só se passa pela variável de ambiente.")


async def executar(args: argparse.Namespace) -> int:
    segredo = os.environ.get(VARIAVEL_CODIGO, "")
    recusar_segredo_nos_argumentos(args, segredo)
    if args.cenario == "circuito":
        ler_plano(args.plano)  # um plano inválido é recusado antes de se criar a sala
    gravador = Gravador([segredo])
    codigo_de_saida = 0
    cancelado = False
    try:
        await asyncio.wait_for(CENARIOS[args.cenario](gravador, args), DURACAO_MAXIMA)
    except Interrompido as falha:
        gravador.nota(f"Cenário interrompido: {falha}")
        codigo_de_saida = 1
    except asyncio.TimeoutError:
        gravador.nota(f"Cenário interrompido: passou dos {DURACAO_MAXIMA:.0f} s")
        codigo_de_saida = 1
    except asyncio.CancelledError:
        gravador.nota("Cenário cancelado a meio (Ctrl+C)")
        codigo_de_saida, cancelado = 130, True
    except Exception as falha:  # erro que ninguém previu: guarda-se na mesma o que já foi recolhido
        gravador.nota(f"Cenário interrompido por um erro inesperado: {type(falha).__name__}: {falha}")
        codigo_de_saida = 1

    nome = f"{args.cenario}_{args.nivel}" if args.cenario != "niveis" else "niveis"
    if args.sufixo:
        nome += f"_{args.sufixo}"
    cabecalho: dict = {
        "captura": {
            "cenario": args.cenario,
            "nivel": None if args.cenario == "niveis" else gravador.limpar(args.nivel),
            "plano": args.plano if args.cenario == "circuito" else None,
            "sondas": args.sondas if args.cenario == "sondas" else None,
            "inicio_utc": gravador.inicio_utc.strftime("%Y-%m-%dT%H:%M:%SZ"),
            "servidor": f"http://{SERVIDOR}" if PORTA == 80 else f"http://{SERVIDOR}:{PORTA}",
            "script": "scripts/capturar_protocolo.py",
            "jogadores": NOMES,
            "completa": codigo_de_saida == 0,
        },
    }
    # A captura completa é escrita primeiro e sem depender de mais nada: é o que permite perceber um
    # cenário que falhou. O resumo vem depois; se não se conseguir calcular, a captura fica na mesma.
    bruto = Path(args.bruto) / f"{gravador.inicio_utc:%Y-%m-%d_%H%M%S}_{nome}.json"
    escrever(bruto, {**cabecalho, "condensada": False}, gravador.eventos)
    try:
        cabecalho["resumo"] = resumir(gravador.eventos)
        escrever(bruto, {**cabecalho, "condensada": False}, gravador.eventos)
    except Exception as falha:  # mensagens com uma forma que ninguém previu
        cabecalho["resumo"] = {"erro": f"não foi possível resumir a captura: {type(falha).__name__}"}
        cabecalho["captura"]["completa"] = False
        codigo_de_saida = codigo_de_saida or 1
        print(f"capturar_protocolo: {cabecalho['resumo']['erro']}", file=sys.stderr)
    destino = Path(args.saida) / f"{nome}.json"
    if codigo_de_saida == 0 or args.guardar_incompleta:
        escrever(destino, {**cabecalho, "condensada": True}, condensar(gravador.eventos))
        print(f"capturar_protocolo: {destino} ({len(gravador.eventos)} eventos; completa em {bruto})")
    else:
        print(f"capturar_protocolo: cenário incompleto; ficou só a captura completa em {bruto}")
    mostrar_resumo(gravador.eventos)
    if cancelado:
        raise asyncio.CancelledError
    return codigo_de_saida


def recondensar(args: argparse.Namespace) -> int:
    """Volta a escrever uma captura condensada a partir de uma captura completa, sem rede."""
    origem = Path(args.de)
    try:
        completa = json.loads(origem.read_text(encoding="utf-8"))
        eventos = completa["eventos"]
        cabecalho = {"captura": completa["captura"], "resumo": resumir(eventos), "condensada": True}
    except (OSError, ValueError, KeyError, TypeError) as falha:
        print(f"capturar_protocolo: não foi possível ler a captura completa {origem}: {type(falha).__name__}", file=sys.stderr)
        return 2
    # As capturas completas chamam-se <data>_<hora>_<nome>.json; a condensada fica só com o nome.
    partes = origem.stem.split("_", 2)
    nome = partes[2] if len(partes) == 3 else origem.stem
    destino = Path(args.saida) / f"{nome}.json"
    escrever(destino, cabecalho, condensar(eventos))
    print(f"capturar_protocolo: {destino} ({len(eventos)} eventos na captura completa)")
    return 0


def main() -> None:
    analisador = argparse.ArgumentParser(description="Grava o protocolo real do Quiz Arena jogando sessões de teste.")
    analisador.add_argument("cenario", choices=[*sorted(CENARIOS), "recondensar"], help="o que executar")
    analisador.add_argument("--nivel", default="", help="id do nível (ver o cenário «niveis»)")
    analisador.add_argument("--plano", default="borda_x+parcial,borda_y+parado", help="cenário «circuito»: estratégias de A+B em cada ronda de circuito, separadas por vírgulas")
    analisador.add_argument("--sondas", default="", help=f"cenário «sondas»: pedidos inválidos a fazer, separados por vírgulas ({', '.join(SONDAS)})")
    analisador.add_argument("--de", default="", help="cenário «recondensar»: a captura completa de onde partir")
    analisador.add_argument("--sufixo", default="", help="acrescenta um sufixo ao nome do ficheiro de captura")
    analisador.add_argument("--saida", default=str(RAIZ / "docs" / "capturas"), help="pasta das capturas condensadas")
    analisador.add_argument("--bruto", default=str(RAIZ / "rascunhos" / "capturas-brutas"), help="pasta das capturas completas (fora do Git)")
    analisador.add_argument("--guardar-incompleta", action="store_true", help="escreve a captura condensada mesmo que o cenário tenha sido interrompido")
    # Antes de tudo, incluindo as mensagens de erro do próprio analisador de argumentos.
    segredo = os.environ.get(VARIAVEL_CODIGO, "")
    if segredo and any(segredo in argumento for argumento in sys.argv[1:]):
        sys.exit("capturar_protocolo: um dos argumentos contém o código de criação de salas. O código só se passa pela variável de ambiente.")
    args = analisador.parse_args()
    if args.cenario == "recondensar":
        if not args.de:
            analisador.error("o cenário «recondensar» precisa de --de <captura completa>")
        sys.exit(recondensar(args))
    if args.cenario != "niveis" and not args.nivel:
        analisador.error("este cenário precisa de --nivel")
    if args.cenario == "sondas":
        escolhidas = [nome for nome in args.sondas.split(",") if nome]
        if not escolhidas or any(nome not in SONDAS for nome in escolhidas):
            analisador.error(f"o cenário «sondas» precisa de --sondas com uma ou mais destas: {', '.join(SONDAS)}")
    try:
        sys.exit(asyncio.run(executar(args)))
    except KeyboardInterrupt:
        sys.exit(130)


if __name__ == "__main__":
    main()
