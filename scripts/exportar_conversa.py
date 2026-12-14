#!/usr/bin/env python3
"""Exporta uma sessão do Claude Code para Markdown: o registo integral da conversa.

O enunciado exige o registo integral dos prompts e das conversas com IA. O Claude Code guarda cada
sessão num ficheiro JSONL local; este script lê esse ficheiro e escreve um Markdown legível com:

  - todos os prompts escritos pela equipa, tal como foram escritos (mais a tradução, se existir);
  - todas as respostas do Claude, por inteiro, e os resumos de raciocínio que a aplicação mostrou;
  - uma linha por cada ação executada (comando, leitura de ficheiro, chamada a outra ferramenta),
    com o texto integral dos pedidos enviados a outras IA e o texto dos widgets mostrados;
  - as respostas da equipa a perguntas feitas pelo Claude através da aplicação, e as mensagens que
    a equipa envia enquanto o Claude está a trabalhar;
  - o texto das skills que a aplicação inseriu na conversa;
  - o pedido de abertura, quando a sessão foi aberta por outra sessão do Claude (ver mais abaixo).

Fica de fora, de propósito: o conteúdo devolvido pelas ferramentas (pode conter dados de fora deste
projeto), as instruções internas do sistema e outros textos automáticos da aplicação, os resumos que
ela gera para si própria quando compacta a conversa, endereços de email pessoais e os termos
reservados listados em historico-ia/redigir.local.txt (ficheiro local e obrigatório, fora do Git;
ver scripts/_redigir.py). Cada omissão de um texto automático fica assinalada na transcrição.

Uso:
    python3 scripts/exportar_conversa.py historico-ia/conversas/<ficha>.json
    python3 scripts/exportar_conversa.py --listar

A ficha (.json) indica a sessão a exportar e guarda o que o ficheiro da sessão não sabe: quem
escreveu cada prompt e a tradução dos prompts que não estão em português. Exemplo:

    {
      "sessao": "84795473-2988-42ee-9e17-63aec526437d",
      "titulo": "Sessão 01 — Preparação",
      "autor_por_omissao": "Carlos",
      "autores": {"7": "Afonso"},
      "traducoes": {"1": "Tradução do primeiro prompt..."},
      "resumos_injetados": {"1": "Resumo do texto inserido por uma skill..."}
    }

Dois campos opcionais servem as sessões abertas por outra sessão (ver mais abaixo): "aberta_por"
(identificador da sessão de origem), que só é preciso se a aplicação não a tiver registado, e
"pedido_de_abertura" (identificador `uuid` do registo que contém o pedido), para o caso de o
reconhecimento automático falhar.

O Markdown é escrito ao lado da ficha, com o mesmo nome e extensão .md. Pode ser gerado as vezes que
for preciso: o resultado é sempre reconstruído a partir do ficheiro da sessão.

Como se decide o que é um prompt da equipa: a aplicação marca cada mensagem do utilizador com a sua
proveniência (campo `origin`). Uma mensagem com proveniência humana é sempre um prompt, diga o que
disser. As mensagens sem essa marca são textos da própria aplicação (interrupções, comandos locais,
avisos) e nunca são atribuídas à equipa. Só em sessões de versões antigas, em que nenhuma mensagem
tem o campo, é que o texto sem marca conta como prompt.

Sessões abertas por outra sessão: quando o Claude abre uma sessão nova a pedido da equipa, o primeiro
texto dessa sessão é o pedido que ele próprio redigiu, e a aplicação regista de que sessão veio (registo
`derived-from`). Esse texto entra na transcrição como prompt 1, assinalado como pedido de abertura; o
autor indica-se na ficha, no campo "autores" (por omissão, «Claude (sessão que abriu esta)»), e não é
contado como prompt da equipa. O pedido de abertura reconhece-se pela estrutura: é a mensagem que
inicia a conversa (não responde a nenhuma outra), em texto, sem proveniência humana. Nestas sessões,
nenhum outro texto sem proveniência humana é atribuído à equipa.
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from datetime import datetime
from html.parser import HTMLParser
from pathlib import Path
from zoneinfo import ZoneInfo

sys.path.insert(0, str(Path(__file__).resolve().parent))
import _redigir  # noqa: E402  (limpeza partilhada com as bridges)

FUSO = ZoneInfo("Europe/Lisbon")
PASTA_SESSOES = Path.home() / ".claude" / "projects"
RAIZ = Path(__file__).resolve().parent.parent

RE_LEMBRETE = re.compile(r"<system-reminder>.*?</system-reminder>\s*", re.DOTALL)
RE_PASTA_SKILL = re.compile(r"^Base directory for this skill: .*?/skills/([^/\n]+)\s*$", re.MULTILINE)
RE_COMANDO_LOCAL = re.compile(r"<command-name>(.*?)</command-name>", re.DOTALL)
RE_ARGUMENTOS_LOCAIS = re.compile(r"<command-args>(.*?)</command-args>", re.DOTALL)

# Linha que a aplicação acrescenta ao pedido de abertura de uma sessão aberta por outra: indica uma
# pasta de notas no computador de quem a usa. Não foi escrita por ninguém da equipa nem pelo modelo.
RE_PASTA_DE_NOTAS = re.compile(r"\n*^Shared notes folder for this group of sessions[^\n]*$", re.MULTILINE)
NOTA_PASTA_DE_NOTAS = (
    "\n\n[A aplicação acrescentou aqui a indicação de uma pasta de notas partilhada entre sessões, no "
    "computador de quem a usa; não é reproduzida.]"
)

# Ações internas da aplicação que não acrescentam informação ao leitor.
ACOES_IGNORADAS = {"mcp__visualize__read_me"}
# Ferramentas em que o resultado devolvido é uma resposta da equipa: faz parte do registo.
ACOES_COM_RESPOSTA_DA_EQUIPA = {"AskUserQuestion", "ExitPlanMode"}
# Inícios de textos que a aplicação escreve sozinha (só se usam em mensagens sem proveniência humana).
# O texto de uma mensagem de outra sessão, dentro do invólucro que a aplicação lhe põe.
RE_MENSAGEM_DE_SESSAO = re.compile(r"<cross-session-message[^>]*>(.*?)</cross-session-message>", re.S)
# Caracteres com significado no Markdown, escapados num nome que vai para dentro de uma linha.
RE_MARCACAO = re.compile(r"[\\`*_#\[\]<>|]")

MARCAS_AUTOMATICAS = (
    "<task-notification>",
    "[SYSTEM NOTIFICATION",
    "<side-sessions-event>",
    "<ci-monitor-event>",
    "<local-command-",
    "Caveat: The messages below were generated by the user while running local commands",
    "This session is being continued from a previous conversation",
)

NOTA_COMPACTACAO = (
    "*Neste ponto a aplicação resumiu automaticamente a conversa anterior, por ter atingido o limite de "
    "memória de trabalho do modelo. Esse resumo é escrito pela aplicação para uso do próprio modelo, não "
    "pela equipa, por isso não é reproduzido aqui; o que foi dito antes e depois está nesta transcrição.*"
)
NOTA_INTERRUPCAO = "*O utilizador interrompeu a resposta do Claude neste ponto.*"
AUTOR_DA_ABERTURA = "Claude (sessão que abriu esta)"
NOTA_ABERTURA = (
    "*Pedido de abertura: esta sessão foi aberta pela sessão `{sessao}`, e este texto foi redigido pelo Claude "
    "dessa sessão a pedido da equipa (está também na transcrição dessa sessão, no bloco «Sessão nova aberta»). "
    "Os rótulos em inglês que o enquadram («Background…», «Task:») são acrescentados pela aplicação, tal como "
    "uma linha no fim com uma pasta de notas no computador de quem a usa, que não é reproduzida.*"
)


def limpar(texto: str, termos: list[str]) -> str:
    """Remove instruções internas, emails pessoais e termos reservados de um texto."""
    return _redigir.limpar_texto(RE_LEMBRETE.sub("", texto), termos).strip()


def hora_local(carimbo: str | None) -> datetime | None:
    """Converte o carimbo temporal da sessão (UTC) para a hora de Lisboa."""
    if not carimbo:
        return None
    try:
        return datetime.fromisoformat(carimbo.replace("Z", "+00:00")).astimezone(FUSO)
    except ValueError:
        return None


def citar(texto: str) -> str:
    """Devolve o texto como citação Markdown, linha a linha."""
    return "\n".join(f"> {linha}" if linha else ">" for linha in texto.split("\n"))


def recolhido(titulo: str, corpo: str) -> str:
    """Bloco que o leitor abre com um clique (para textos longos)."""
    return f"<details><summary>{titulo}</summary>\n\n{corpo}\n\n</details>"


def rebaixar_titulos(texto: str) -> str:
    """Desce dois níveis os títulos de uma resposta, para não colidirem com os do documento.

    Só mexe na formatação: o texto fica igual. Blocos de código não são tocados.
    """
    saida, em_codigo = [], False
    for linha in texto.split("\n"):
        if linha.lstrip().startswith("```"):
            em_codigo = not em_codigo
        elif not em_codigo:
            achado = re.match(r"^(#{1,6})(\s.*)$", linha)
            if achado:
                nivel = min(6, len(achado.group(1)) + 2)
                linha = "#" * nivel + achado.group(2)
        saida.append(linha)
    return "\n".join(saida)


def caminho_curto(caminho: str) -> str:
    """Mostra um caminho relativo ao projeto; fora do projeto mostra só o nome do ficheiro."""
    try:
        return str(Path(caminho).resolve().relative_to(RAIZ))
    except ValueError:
        return Path(caminho).name


class _TextoDoWidget(HTMLParser):
    """Recolhe o texto de um pedaço de HTML ou SVG: o que se lê no ecrã, as legendas dos controlos e
    as descrições de acessibilidade. Scripts, estilos e elementos escondidos ficam de fora."""

    SEM_FECHO = {"area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "source", "track", "wbr"}

    def __init__(self) -> None:
        super().__init__(convert_charrefs=True)
        self.partes: list[str] = []
        self._abertos: list[tuple[str, bool]] = []  # (elemento, está escondido?)

    def _escondido(self) -> bool:
        return any(escondido for _, escondido in self._abertos)

    def _juntar(self, texto: str | None) -> None:
        if texto and texto.strip() and not self._escondido():
            self.partes.append(" ".join(texto.split()))

    def handle_starttag(self, tag: str, attrs: list) -> None:
        atributos = {nome: (valor or "") for nome, valor in attrs}
        escondido = (
            tag in ("script", "style", "template")
            or "hidden" in atributos
            or re.search(r"display\s*:\s*none", atributos.get("style", "")) is not None
        )
        if tag in self.SEM_FECHO:
            if not escondido and tag == "input" and atributos.get("type", "text") != "hidden":
                self._juntar(atributos.get("value") or atributos.get("placeholder") or atributos.get("aria-label"))
            elif not escondido and tag == "img":
                self._juntar(atributos.get("alt"))
            return
        self._abertos.append((tag, escondido))

    def handle_endtag(self, tag: str) -> None:
        # Fecha até ao elemento correspondente; um fecho sem abertura é ignorado.
        for indice in range(len(self._abertos) - 1, -1, -1):
            if self._abertos[indice][0] == tag:
                del self._abertos[indice:]
                return

    def handle_data(self, data: str) -> None:
        self._juntar(data)


def texto_do_widget(codigo: str) -> str:
    """Texto de um widget (HTML ou SVG), uma linha por elemento."""
    leitor = _TextoDoWidget()
    try:
        leitor.feed(codigo)
        leitor.close()
    except Exception:  # HTML malformado: fica só o título do widget
        return ""
    return "\n".join(leitor.partes)


def texto_de_resultado(conteudo: object) -> str:
    """Texto de um resultado de ferramenta (cadeia de texto ou lista de blocos)."""
    if isinstance(conteudo, str):
        return conteudo
    if isinstance(conteudo, list):
        return "\n".join(b.get("text", "") for b in conteudo if isinstance(b, dict) and b.get("type") == "text")
    return ""


def cadeias(objeto: object):
    """Todas as chaves e cadeias de texto de um valor JSON, já descodificadas."""
    if isinstance(objeto, str):
        yield objeto
    elif isinstance(objeto, dict):
        for chave, valor in objeto.items():
            yield str(chave)
            yield from cadeias(valor)
    elif isinstance(objeto, list):
        for valor in objeto:
            yield from cadeias(valor)


def descrever_acao(nome: str, dados: dict, termos: list[str]) -> str | None:
    """Resume numa linha (ou num bloco recolhido) uma ação executada pelo Claude."""
    if nome in ACOES_IGNORADAS:
        return None

    if nome == "mcp__ccd_turn__update_plan":
        itens = dados.get("items")
        if not itens:
            return None  # avanço de um passo do plano: sem informação nova
        passos = "; ".join(str(i.get("content", "")) for i in itens if isinstance(i, dict))
        intro = limpar(str(dados.get("intro") or ""), termos)
        return f"> *Plano apresentado — {intro + ' ' if intro else ''}Passos: {limpar(passos, termos)}.*"

    if nome == "mcp__ccd_turn__wrap_up":
        partes = [f"resumo: {dados.get('recap', '')}"]
        if dados.get("ask"):
            partes.append(f"pergunta: {dados['ask']}")
        return f"> *Caixa de seguimento — {limpar(' | '.join(partes), termos)}*"

    if nome == "mcp__visualize__show_widget":
        linha = f"> *Widget interativo mostrado na conversa: `{dados.get('title', '')}`*"
        visivel = limpar(texto_do_widget(str(dados.get("widget_code", ""))), termos)
        if visivel:
            linha += "\n\n" + recolhido("Texto do widget (o que se lê no ecrã e as descrições de acessibilidade)", citar(visivel))
        return linha

    if nome == "AskUserQuestion":
        linhas = ["> *Pergunta feita à equipa através da aplicação:*"]
        for pergunta in dados.get("questions") or []:
            if not isinstance(pergunta, dict):
                continue
            linhas.append(f"> - **{limpar(str(pergunta.get('question', '')), termos)}**")
            for opcao in pergunta.get("options") or []:
                if isinstance(opcao, dict):
                    detalhe = f": {opcao['description']}" if opcao.get("description") else ""
                    linhas.append(f">   - {limpar(str(opcao.get('label', '')) + detalhe, termos)}")
        return "\n".join(linhas)

    if nome == "ExitPlanMode":
        linha = "> *Plano proposto à equipa para aprovação.*"
        if isinstance(dados.get("plan"), str) and dados["plan"].strip():
            linha += "\n\n" + recolhido("Plano proposto", limpar(dados["plan"], termos))
        return linha

    if nome in ("Agent", "mcp__ccd_session__start_session"):
        rotulo = "Subagente lançado" if nome == "Agent" else "Sessão nova aberta"
        titulo = dados.get("description") or dados.get("title") or ""
        corpo = []
        if dados.get("background"):
            corpo.append("Contexto dado:\n\n" + limpar(str(dados["background"]), termos))
        if dados.get("prompt"):
            corpo.append("Pedido enviado:\n\n" + limpar(str(dados["prompt"]), termos))
        linha = f"> *{rotulo}: {limpar(str(titulo), termos)}*"
        if corpo:
            linha += "\n\n" + recolhido("Texto integral enviado", "\n\n".join(corpo))
        return linha

    if nome in ("Read", "Write", "Edit", "NotebookEdit"):
        verbo = {"Read": "Leitura", "Write": "Escrita", "Edit": "Edição", "NotebookEdit": "Edição"}[nome]
        caminho = str(dados.get("file_path") or dados.get("notebook_path") or "")
        return f"> *{verbo} de ficheiro: `{caminho_curto(caminho)}`*"

    if nome == "SendUserFile":
        nomes = ", ".join(f"`{caminho_curto(str(f))}`" for f in dados.get("files") or [])
        legenda = f" — {limpar(str(dados['caption']), termos)}" if dados.get("caption") else ""
        return f"> *Ficheiro enviado à equipa: {nomes}{legenda}*"

    if nome == "Skill":
        return f"> *Skill carregada: `{dados.get('skill', '')}`*"

    if nome == "ToolSearch":
        return "> *Carregamento de ferramentas adicionais da aplicação.*"

    descricao = dados.get("description") or dados.get("title") or dados.get("action_summary") or ""
    nome_legivel = nome.split("__")[-1] if nome.startswith("mcp__") else nome
    linha = f"> *Ação ({nome_legivel}): {limpar(str(descricao), termos)}*" if descricao else f"> *Ação: {nome_legivel}*"
    # Pedidos em texto livre enviados a outras ferramentas de IA (geração de som, imagem, etc.)
    # fazem parte do registo integral: ficam por inteiro, num bloco recolhido.
    if isinstance(dados.get("prompt"), str) and dados["prompt"].strip():
        linha += "\n\n" + recolhido("Pedido enviado", limpar(dados["prompt"], termos))
    return linha


def ler_registos(ficheiro: Path) -> tuple[list[dict], list[int], bool]:
    """Lê o JSONL e devolve os registos válidos, os números das linhas que não se conseguiram ler
    e se a última linha estava incompleta (acontece quando se exporta a sessão em curso)."""
    dados = ficheiro.read_bytes()
    linhas = dados.split(b"\n")
    registos, ilegiveis = [], []
    for numero, linha in enumerate(linhas, 1):
        if not linha.strip():
            continue
        try:
            registo = json.loads(linha.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError):
            ilegiveis.append(numero)
            continue
        if isinstance(registo, dict):
            registos.append(registo)
        else:
            ilegiveis.append(numero)
    incompleta = bool(ilegiveis) and not dados.endswith(b"\n") and ilegiveis[-1] == len(linhas)
    return registos, ilegiveis, incompleta


def sessao_de_origem(registos: list[dict]) -> str | None:
    """Identificador da sessão que abriu esta, quando foi aberta por outra sessão do Claude.

    A aplicação guarda-o num registo `derived-from`. Nessas sessões o primeiro texto não é escrito pela
    equipa: é o pedido redigido pelo Claude da sessão de origem.
    """
    for registo in registos:
        if registo.get("type") != "derived-from":
            continue
        for origem in registo.get("sessions") or []:
            if isinstance(origem, dict) and origem.get("via") == "launch" and origem.get("id"):
                return str(origem["id"])
    return None


class FichaInvalida(Exception):
    """A ficha da sessão diz algo que o registo da sessão não confirma, ou falta-lhe uma indicação."""


def e_pedido_de_abertura(registo: dict) -> bool:
    """Diz se um registo tem a estrutura de um pedido de abertura: uma mensagem do «utilizador» que
    inicia a conversa (não responde a nenhuma outra), em texto, sem proveniência e sem ser um texto
    interno da aplicação."""
    conteudo = (registo.get("message") or {}).get("content")
    return (
        registo.get("type") == "user"
        and not registo.get("isSidechain")
        and not registo.get("isMeta")
        and not registo.get("isCompactSummary")
        and registo.get("parentUuid") is None
        and not isinstance(registo.get("origin"), dict)
        and isinstance(conteudo, str)
        and bool(conteudo.strip())
    )


def ler_sessao(ficheiro: Path, termos: list[str], aberta_por: str | None = None, pedido_de_abertura: str | None = None) -> tuple[list[dict], dict]:
    """Lê o JSONL da sessão e devolve a lista ordenada de blocos e alguns dados gerais.

    `aberta_por` (vindo da ficha) indica a sessão de origem quando a aplicação não a registou;
    `pedido_de_abertura` (também da ficha) indica o `uuid` do registo que contém o pedido, para
    quando o reconhecimento pela estrutura não chegar.
    """
    registos, ilegiveis, incompleta = ler_registos(ficheiro)
    blocos: list[dict] = []
    gerais = {"modelos": set(), "inicio": None, "fim": None, "subagentes": 0, "ilegiveis": ilegiveis, "incompleta": incompleta}
    # O que a aplicação registou manda sobre o que a ficha diz.
    gerais["aberta_por"] = sessao_de_origem(registos) or aberta_por
    # Numa sessão aberta por outra há, no máximo, um pedido de abertura: o registo indicado na ficha
    # ou, na falta dele, o primeiro com a estrutura certa.
    abertura: str | None = None
    if gerais["aberta_por"]:
        # Candidatos: registos com a estrutura de um pedido de abertura, antes do primeiro prompt
        # humano (o pedido de abertura é o que inicia a sessão).
        candidatos: list[str] = []
        for registo in registos:
            if registo.get("type") == "user" and (registo.get("origin") or {}).get("kind") == "human":
                break
            if e_pedido_de_abertura(registo) and registo.get("uuid") and registo["uuid"] not in candidatos:
                candidatos.append(registo["uuid"])
        if pedido_de_abertura:
            # O registo indicado na ficha tem de ser um desses candidatos: nunca um prompt humano.
            if pedido_de_abertura not in candidatos:
                raise FichaInvalida("o registo indicado em «pedido_de_abertura» não existe, ou não é um texto sem proveniência humana do início da sessão")
            abertura = pedido_de_abertura
        elif len(candidatos) > 1:
            raise FichaInvalida(
                "há mais de um texto que pode ser o pedido de abertura. Indica o certo na ficha, no campo «pedido_de_abertura»: "
                + ", ".join(candidatos)
            )
        elif candidatos:
            abertura = candidatos[0]
    acoes: dict[str, tuple[str, dict]] = {}  # identificador da ação -> (ferramenta, dados enviados)
    vistos: set[str] = set()
    # Versões recentes da aplicação marcam a proveniência de cada mensagem do utilizador. As sessões
    # abertas por outra sessão só existem nessas versões, mesmo que ainda ninguém tenha escrito nelas.
    usa_origem = bool(gerais["aberta_por"]) or any(isinstance(r.get("origin"), dict) for r in registos if r.get("type") == "user")

    def juntar(tipo: str, texto: str, quando: datetime | None, **extra: object) -> None:
        blocos.append({"tipo": tipo, "texto": texto, "quando": quando, **extra})

    for registo in registos:
        tipo = registo.get("type")
        if tipo == "attachment" and not registo.get("isSidechain"):
            # Uma mensagem escrita pela equipa enquanto o Claude trabalhava não fica guardada como
            # as outras: a aplicação junta-a à conversa como «comando em fila».
            anexo = registo.get("attachment") or {}
            humano = (anexo.get("origin") or {}).get("kind") == "human"
            if isinstance(anexo, dict) and anexo.get("type") == "queued_command" and humano:
                identificadores = {registo.get("uuid"), anexo.get("source_uuid")} - {None}
                if not identificadores & vistos:
                    vistos.update(identificadores)
                    escrito = limpar(texto_de_resultado(anexo.get("prompt")), termos)
                    if escrito:
                        juntar("prompt", escrito, hora_local(anexo.get("timestamp") or registo.get("timestamp")), a_meio=True)
            continue
        if tipo not in ("user", "assistant"):
            continue
        if registo.get("isSidechain"):
            gerais["subagentes"] += 1
            continue
        # O mesmo registo pode aparecer duas vezes (sessão retomada): conta só a primeira.
        identificador = registo.get("uuid")
        if identificador:
            if identificador in vistos:
                continue
            vistos.add(identificador)

        mensagem = registo.get("message") or {}
        conteudo = mensagem.get("content")
        quando = hora_local(registo.get("timestamp"))
        if quando:
            gerais["inicio"] = min(gerais["inicio"] or quando, quando)
            gerais["fim"] = max(gerais["fim"] or quando, quando)

        if tipo == "assistant":
            modelo = mensagem.get("model")
            if modelo and not str(modelo).startswith("<"):
                gerais["modelos"].add(modelo)
            if isinstance(conteudo, str):
                conteudo = [{"type": "text", "text": conteudo}]
            for bloco in conteudo or []:
                if not isinstance(bloco, dict):
                    continue
                if bloco.get("type") == "text" and str(bloco.get("text", "")).strip():
                    juntar("resposta", limpar(str(bloco["text"]), termos), quando)
                elif bloco.get("type") == "thinking" and str(bloco.get("thinking", "")).strip():
                    # O raciocínio interno não é guardado; a aplicação guarda só o resumo que mostra.
                    juntar("raciocinio", limpar(str(bloco["thinking"]), termos), quando)
                elif bloco.get("type") == "tool_use":
                    nome, dados = str(bloco.get("name", "")), bloco.get("input") or {}
                    if not isinstance(dados, dict):
                        dados = {}
                    if bloco.get("id"):
                        acoes[bloco["id"]] = (nome, dados)
                    acao = descrever_acao(nome, dados, termos)
                    if acao:
                        juntar("acao", acao, quando)
            continue

        # tipo == "user": um prompt da equipa, um resultado de ferramenta ou um texto da aplicação.
        if registo.get("isCompactSummary"):
            juntar("nota", NOTA_COMPACTACAO, quando)
            continue

        if abertura is not None and identificador == abertura:
            # O pedido de abertura é reconhecido pelo registo, não pelo que o texto diz: pode citar
            # marcas da aplicação (por exemplo «<command-name>») sem deixar de ser o pedido.
            bruto = conteudo if isinstance(conteudo, str) else texto_de_resultado(conteudo)
            escrito = limpar(RE_PASTA_DE_NOTAS.sub(NOTA_PASTA_DE_NOTAS, bruto), termos)
            if escrito:
                juntar("prompt", escrito, quando, abertura=True)
            continue

        lista = [b for b in conteudo if isinstance(b, dict)] if isinstance(conteudo, list) else []
        if isinstance(conteudo, str):
            bruto = conteudo
        else:
            bruto = "\n".join(b.get("text", "") for b in lista if b.get("type") == "text")

        # Respostas da equipa recolhidas pela aplicação (pergunta com opções, aprovação de um plano).
        tem_resultado = False
        for bloco in lista:
            if bloco.get("type") != "tool_result":
                continue
            tem_resultado = True
            ferramenta = acoes.get(bloco.get("tool_use_id") or "", ("", {}))[0]
            if ferramenta in ACOES_COM_RESPOSTA_DA_EQUIPA and not bloco.get("is_error"):
                resposta = limpar(texto_de_resultado(bloco.get("content")), termos)
                if resposta:
                    juntar("decisao", resposta, quando)

        if registo.get("isVisibleInTranscriptOnly"):
            continue

        texto = limpar(bruto, termos)
        origem = registo.get("origin")
        humano = isinstance(origem, dict) and origem.get("kind") == "human"

        if not humano:
            if isinstance(origem, dict) and origem.get("kind") == "peer":
                # Mensagem de outra sessão do Claude ligada a esta (por exemplo, a que a abriu). Não foi
                # escrita pela equipa: fica registada à parte e não conta como prompt.
                corpo = limpar(str(origem.get("body") or ""), termos).strip()
                if not corpo:
                    # Sem corpo à parte: vale o texto de dentro do invólucro, nunca o invólucro em si.
                    interior = RE_MENSAGEM_DE_SESSAO.search(bruto)
                    corpo = limpar(interior.group(1), termos).strip() if interior else ""
                nome = limpar(" ".join(str(origem.get("name") or "").split()), termos)
                nome = RE_MARCACAO.sub(r"\\\g<0>", nome) or "sem nome"
                if corpo:
                    juntar("sessao", corpo, quando, de=nome)
                else:
                    juntar("nota", f"*Chegou aqui uma mensagem sem texto da sessão do Claude «{nome}».*", quando)
                continue
            if registo.get("isMeta"):
                if not texto or texto.startswith(MARCAS_AUTOMATICAS):
                    continue
                origem_acao = acoes.get(registo.get("sourceToolUseID") or "")
                if origem_acao and origem_acao[0] == "Skill":
                    juntar("injetado", texto, quando, skill=origem_acao[1].get("skill") or "?")
                else:
                    # Texto automático que não vem de uma skill: assinala-se, mas não se reproduz.
                    juntar("nota", f"*A aplicação inseriu aqui um texto automático de contexto ({len(texto)} caracteres), que não é reproduzido por não ter sido escrito pela equipa nem pelo modelo.*", quando)
                continue
            if isinstance(origem, dict) and origem.get("kind"):
                continue  # proveniência conhecida e não humana: mensagem automática
            if texto.startswith("[Request interrupted by user"):
                juntar("nota", NOTA_INTERRUPCAO, quando)
                continue
            comando = RE_COMANDO_LOCAL.search(bruto)
            if comando:
                argumentos = RE_ARGUMENTOS_LOCAIS.search(bruto)
                escrito = " ".join(p for p in (comando.group(1).strip(), argumentos.group(1).strip() if argumentos else "") if p)
                juntar("nota", f"*O utilizador executou um comando local da aplicação: `{limpar(escrito, termos)}`. Não é um pedido ao modelo.*", quando)
                continue
            if not texto or tem_resultado or texto.startswith(MARCAS_AUTOMATICAS):
                continue
            if usa_origem:
                juntar("nota", f"*A aplicação registou aqui uma mensagem automática sem proveniência identificada ({len(texto)} caracteres), que não é reproduzida.*", quando)
                continue
            # Sessão de uma versão antiga, sem o campo «origin»: o texto é da equipa.

        anexos = []
        for bloco in lista:
            if bloco.get("type") == "image":
                anexos.append("[imagem anexada pela equipa; não reproduzida neste registo]")
            elif bloco.get("type") == "document":
                anexos.append("[documento anexado pela equipa; não reproduzido neste registo]")
        escrito = "\n".join(parte for parte in [texto, *anexos] if parte)
        if escrito:
            juntar("prompt", escrito, quando)

    return blocos, gerais


def compor(ficha: dict, blocos: list[dict], gerais: dict, nome_ficha: str) -> str:
    """Monta o Markdown final a partir dos blocos lidos."""
    autor_omissao = ficha.get("autor_por_omissao", "Equipa")
    autores = {str(k): v for k, v in (ficha.get("autores") or {}).items()}
    traducoes = {str(k): v for k, v in (ficha.get("traducoes") or {}).items()}
    resumos = {str(k): v for k, v in (ficha.get("resumos_injetados") or {}).items()}

    total_prompts = sum(1 for b in blocos if b["tipo"] == "prompt")
    aberturas = sum(1 for b in blocos if b["tipo"] == "prompt" and b.get("abertura"))
    contagem = str(total_prompts - aberturas)
    if aberturas:
        numero = next(i for i, b in enumerate((b for b in blocos if b["tipo"] == "prompt"), 1) if b.get("abertura"))
        contagem += f", mais o pedido de abertura (prompt {numero}), redigido pelo Claude da sessão que abriu esta"
    inicio, fim = gerais["inicio"], gerais["fim"]
    periodo = ""
    if inicio and fim:
        periodo = f"{inicio:%Y-%m-%d %H:%M} a {fim:%H:%M}" if inicio.date() == fim.date() else f"{inicio:%Y-%m-%d %H:%M} a {fim:%Y-%m-%d %H:%M}"

    linhas = [
        f"# {ficha.get('titulo', nome_ficha)}",
        "",
        f"- **Período (hora de Lisboa):** {periodo or 'desconhecido'}",
        f"- **Ferramenta:** {ficha.get('ferramenta', 'Claude Code (aplicação de secretária)')}",
        f"- **Modelo:** {', '.join(sorted(gerais['modelos'])) or 'desconhecido'}",
        f"- **Identificador da sessão:** `{ficha['sessao']}`",
        *([f"- **Sessão aberta por:** sessão `{gerais['aberta_por']}`"] if gerais.get("aberta_por") else []),
        f"- **Prompts da equipa:** {contagem}",
        "",
        "Este ficheiro é gerado por `scripts/exportar_conversa.py` a partir do registo local da sessão; não é",
        "editado à mão. Os prompts estão tal como foram escritos e as respostas do Claude estão completas.",
        "Do registo ficam de fora o conteúdo devolvido pelas ferramentas, as instruções internas do sistema,",
        "endereços de email pessoais e o código de criação de salas dado pelo docente (ver `historico-ia/README.md`).",
        "Dentro das respostas, os títulos foram descidos dois níveis para caberem na estrutura deste documento.",
        "",
    ]

    n_prompt = 0
    n_injetado = 0
    em_resposta = False
    for bloco in blocos:
        hora = f"{bloco['quando']:%H:%M}" if bloco["quando"] else "--:--"
        if bloco["tipo"] == "prompt":
            n_prompt += 1
            chave = str(n_prompt)
            # O pedido de abertura nunca é atribuído, por omissão, a um elemento da equipa.
            autor = autores.get(chave, AUTOR_DA_ABERTURA if bloco.get("abertura") else autor_omissao)
            linhas += ["---", "", f"## Prompt {n_prompt} — {autor} — {hora}", "", citar(bloco["texto"]), ""]
            if chave in traducoes:
                linhas += ["**Tradução (PT):**", "", citar(traducoes[chave]), ""]
            if bloco.get("abertura"):
                linhas += [NOTA_ABERTURA.format(sessao=gerais.get("aberta_por") or "desconhecida"), ""]
            if bloco.get("a_meio"):
                linhas += ["*Mensagem enviada enquanto o Claude estava a trabalhar; ele responde-lhe sem interromper a tarefa.*", ""]
            em_resposta = False
        elif bloco["tipo"] == "injetado":
            n_injetado += 1
            chave = str(n_injetado)
            texto = RE_PASTA_SKILL.sub(lambda m: f"(skill: {m.group(1)})", bloco["texto"])
            linhas += [f"### Texto da skill `{bloco['skill']}`, inserido pela aplicação ({n_injetado}) — {hora}", ""]
            if chave in resumos:
                linhas += [f"**Resumo (PT):** {resumos[chave]}", ""]
            linhas += [recolhido("Texto integral", citar(texto)), ""]
            em_resposta = False
        elif bloco["tipo"] == "sessao":
            linhas += [
                "---",
                "",
                f"## Mensagem de outra sessão do Claude — {hora}",
                "",
                f"*Mensagem enviada pela sessão do Claude «{bloco['de']}», ligada a esta. Pode transmitir um pedido da equipa, "
                "mas não foi escrita por ela e não conta como prompt desta sessão.*",
                "",
                citar(bloco["texto"]),
                "",
            ]
            em_resposta = False
        elif bloco["tipo"] == "nota":
            linhas += [bloco["texto"], ""]
            em_resposta = False
        else:
            if not em_resposta:
                linhas += [f"### Resposta do Claude — {hora}", ""]
                em_resposta = True
            if bloco["tipo"] == "acao":
                linhas += [bloco["texto"], ""]
            elif bloco["tipo"] == "decisao":
                linhas += ["> **Resposta da equipa (registada pela aplicação):**", ">", citar(bloco["texto"]), ""]
            elif bloco["tipo"] == "raciocinio":
                linhas += ["> *Resumo do raciocínio do Claude, mostrado pela aplicação:*", ">", citar(bloco["texto"]), ""]
            else:
                linhas += [rebaixar_titulos(bloco["texto"]), ""]

    notas = []
    if gerais["subagentes"]:
        notas.append(f"esta sessão lançou subagentes ({gerais['subagentes']} registos internos); os pedidos que lhes foram enviados estão acima, nos blocos «Subagente lançado»")
    if gerais["ilegiveis"]:
        numeros = ", ".join(str(n) for n in gerais["ilegiveis"][:20])
        nota = f"{len(gerais['ilegiveis'])} linha(s) do registo local não se conseguiram ler e não foram exportadas (linhas {numeros})"
        if gerais["incompleta"]:
            nota += "; a última estava incompleta, o que acontece quando a sessão ainda está a ser escrita"
        notas.append(nota)
    if notas:
        linhas += ["---", "", f"*Nota: {'; '.join(notas)}.*", ""]
    return "\n".join(linhas).rstrip() + "\n"


def localizar_sessao(identificador: str) -> Path:
    """Procura o ficheiro JSONL de uma sessão pelo identificador."""
    achados = sorted(PASTA_SESSOES.glob(f"*/{identificador}.jsonl"))
    if not achados:
        sys.exit(f"exportar_conversa: sessão {identificador} não encontrada em {PASTA_SESSOES}")
    return achados[0]


def listar(termos: list[str]) -> None:
    """Lista as sessões guardadas para a pasta deste projeto (para escolher a que exportar)."""
    pasta = PASTA_SESSOES / re.sub(r"[^A-Za-z0-9]", "-", str(RAIZ))
    ficheiros = sorted(pasta.glob("*.jsonl"), key=lambda f: f.stat().st_mtime)
    if not ficheiros:
        print(f"Sem sessões em {pasta}")
        return
    for ficheiro in ficheiros:
        primeiro = ""
        registos = ler_registos(ficheiro)[0]
        origem = sessao_de_origem(registos)
        for registo in registos:
            conteudo = (registo.get("message") or {}).get("content")
            humano = (registo.get("origin") or {}).get("kind") == "human"
            if registo.get("type") == "user" and isinstance(conteudo, str) and humano and not registo.get("isMeta"):
                primeiro = limpar(" ".join(conteudo.split()), termos)[:80]
                break
        modificado = datetime.fromtimestamp(ficheiro.stat().st_mtime, FUSO)
        aberta = f"[aberta pela sessão {origem}] " if origem else ""
        print(f"{ficheiro.stem}  {modificado:%Y-%m-%d %H:%M}  {aberta}{primeiro}")


def main() -> None:
    analisador = argparse.ArgumentParser(description="Exporta uma sessão do Claude Code para Markdown.")
    analisador.add_argument("ficha", nargs="?", help="ficha .json em historico-ia/conversas/")
    analisador.add_argument("--listar", action="store_true", help="lista as sessões deste projeto")
    analisador.add_argument("--origem", help="caminho do ficheiro .jsonl (por omissão procura pelo identificador)")
    argumentos = analisador.parse_args()

    try:
        termos = _redigir.carregar_termos()
    except _redigir.ListaEmFalta as falha:
        sys.exit(f"exportar_conversa: {falha}\n{_redigir.COMO_CRIAR}")

    if argumentos.listar:
        listar(termos)
        return
    if not argumentos.ficha:
        analisador.error("indica a ficha .json a exportar (ou usa --listar)")

    caminho_ficha = Path(argumentos.ficha)
    texto_ficha = caminho_ficha.read_text(encoding="utf-8")
    ficha = json.loads(texto_ficha)
    if not isinstance(ficha, dict) or "sessao" not in ficha:
        sys.exit("exportar_conversa: a ficha não tem o campo «sessao»")
    # A ficha vai para o Git tal como está escrita: tem de estar limpa à partida, tanto no texto do
    # ficheiro como nos valores depois de descodificados (um «@» também é um «@»).
    problemas = _redigir.achados(texto_ficha + "\n" + "\n".join(cadeias(ficha)), termos)
    if problemas:
        sys.exit(f"exportar_conversa: a ficha {caminho_ficha} tem {', '.join(problemas)}. Corrige-a antes de exportar.")

    ficheiro = Path(argumentos.origem) if argumentos.origem else localizar_sessao(ficha["sessao"])
    opcionais = {}
    for campo in ("aberta_por", "pedido_de_abertura"):
        valor = ficha.get(campo)
        if valor is not None and not (isinstance(valor, str) and valor.strip()):
            sys.exit(f"exportar_conversa: o campo «{campo}» da ficha tem de ser um identificador (texto)")
        opcionais[campo] = valor
    try:
        blocos, gerais = ler_sessao(ficheiro, termos, opcionais["aberta_por"], opcionais["pedido_de_abertura"])
    except FichaInvalida as falha:
        sys.exit(f"exportar_conversa: {falha}")
    if opcionais["aberta_por"] and gerais["aberta_por"] != opcionais["aberta_por"]:
        sys.exit(
            f"exportar_conversa: a ficha diz que a sessão foi aberta por {opcionais['aberta_por']}, mas o registo da "
            f"aplicação diz {gerais['aberta_por']}. Corrige a ficha."
        )
    if opcionais["pedido_de_abertura"] and not gerais["aberta_por"]:
        sys.exit("exportar_conversa: a ficha indica um «pedido_de_abertura», mas nada diz que a sessão foi aberta por outra (falta «aberta_por»)")
    # Última passagem pelo documento inteiro: apanha os campos que não passaram por `limpar`
    # (títulos, nomes de ficheiros, traduções e resumos vindos da ficha).
    documento = _redigir.limpar_texto(compor(ficha, blocos, gerais, caminho_ficha.stem), termos)
    destino = caminho_ficha.with_suffix(".md")
    destino.write_text(documento, encoding="utf-8")

    prompts = sum(1 for b in blocos if b["tipo"] == "prompt" and not b.get("abertura"))
    respostas = sum(1 for b in blocos if b["tipo"] == "resposta")
    omitidos = documento.count(_redigir.MARCA_TERMO) + documento.count(_redigir.MARCA_EMAIL)
    print(f"exportar_conversa: {destino} ({prompts} prompts, {respostas} blocos de resposta, {omitidos} omissões)")
    if gerais["ilegiveis"]:
        print(f"exportar_conversa: AVISO, {len(gerais['ilegiveis'])} linha(s) do registo da sessão não se conseguiram ler (ver a nota no fim do ficheiro)", file=sys.stderr)


if __name__ == "__main__":
    main()
