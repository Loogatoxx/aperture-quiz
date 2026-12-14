#!/usr/bin/env python3
"""Testes de exportar_conversa.py com uma sessão fictícia.

Os dados são inventados e tudo corre numa pasta temporária, com uma lista de termos reservados de
ensaio: o repositório verdadeiro e as sessões reais não são tocados.

Uso: python3 scripts/testes/testar_exportador.py
Termina com o código 0 se todos os casos passarem.
"""

import atexit
import json
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ORIGEM = Path(__file__).resolve().parent.parent.parent
T = Path(tempfile.mkdtemp())
atexit.register(shutil.rmtree, T, ignore_errors=True)
(T / "scripts").mkdir(parents=True)
(T / "historico-ia" / "conversas").mkdir(parents=True)
for nome in ("_redigir.py", "exportar_conversa.py"):
    shutil.copy(ORIGEM / "scripts" / nome, T / "scripts" / nome)
(T / "historico-ia" / "redigir.local.txt").write_text("# teste\nSEGREDO-123\n", encoding="utf-8")

passou = falhou = 0


def verifica(descricao: str, condicao: bool) -> None:
    global passou, falhou
    if condicao:
        passou += 1
        print(f"  ok    {descricao}")
    else:
        falhou += 1
        print(f"  FALHA {descricao}")


def u(n: int) -> str:
    return f"00000000-0000-0000-0000-{n:012d}"


HUMANO = {"kind": "human"}
linhas = []


def reg(tipo: str, conteudo, n: int, **extra) -> None:
    registo = {"type": tipo, "uuid": u(n), "timestamp": f"2026-12-09T10:{n:02d}:00.000Z", "message": {"content": conteudo}, **extra}
    if tipo == "assistant":
        registo["message"]["model"] = "modelo-de-teste"
    linhas.append(json.dumps(registo, ensure_ascii=False).encode("utf-8"))


reg("user", "Olá, o que significa <command-name> neste registo?", 1, origin=HUMANO)
linhas.append(linhas[-1])  # registo repetido (mesmo uuid)
reg("user", "<task-notification> é o quê, ao certo?", 2, origin=HUMANO)
reg("user", "Aviso automático sem proveniência", 3)
reg("assistant", [{"type": "tool_use", "id": "X1", "name": "Bash", "input": {"description": "Listar ficheiros", "command": "ls"}}], 4)
reg("user", [{"type": "tool_result", "tool_use_id": "X1", "content": "resultado secreto do comando"}, {"type": "text", "text": "texto humano junto de um resultado"}], 5, origin=HUMANO)
reg("assistant", [{"type": "tool_use", "id": "P1", "name": "ExitPlanMode", "input": {"plan": "Plano de teste em três passos"}}], 6)
reg("user", [{"type": "tool_result", "tool_use_id": "P1", "is_error": True, "content": "erro interno da aplicação"}], 7)
reg("assistant", [{"type": "tool_use", "id": "Q1", "name": "AskUserQuestion", "input": {"questions": [{"question": "Qual preferes?", "options": [{"label": "A", "description": "primeira"}, {"label": "B"}]}]}}], 8)
reg("user", [{"type": "tool_result", "tool_use_id": "Q1", "content": "A equipa escolheu a opção A"}], 9)
reg("user", [{"type": "tool_result", "tool_use_id": "Q1", "content": "segredo do resumo"}, {"type": "text", "text": "This session is being continued... conteúdo interno do resumo"}], 10, isCompactSummary=True)
reg("user", "Contexto interno muito privado", 11, isMeta=True)
reg("assistant", [{"type": "tool_use", "id": "S1", "name": "Skill", "input": {"skill": "minha-skill"}}], 12)
reg("user", [{"type": "text", "text": "Base directory for this skill: /Users/x/plugins/skills/minha-skill\nTexto da skill de teste"}], 13, isMeta=True, sourceToolUseID="S1")
reg("assistant", [{"type": "thinking", "thinking": ""}, {"type": "thinking", "thinking": "Resumo visível do raciocínio"}, {"type": "text", "text": "## Título\n\nResposta com SEGREDO-123, fulano@exemplo.pt e maria@açúcar.pt."}], 14)
widget = '<div hidden>escondido</div><p>visível</p><input type="button" value="Carregar"><span style="display: none">invisível</span><script>var x = "javascript";</script><svg><title>Descrição do desenho</title></svg>'
reg("assistant", [{"type": "tool_use", "id": "W1", "name": "mcp__visualize__show_widget", "input": {"title": "widget_de_teste", "widget_code": widget}}], 15)
reg("user", [{"type": "image", "source": {"type": "base64", "data": "AAAA"}}], 16, origin=HUMANO)
reg("assistant", "Resposta em texto simples", 17)
reg("user", "[Request interrupted by user]", 18)
reg("user", "<command-name>/autocompact</command-name>\n<command-args>1000</command-args>", 19)
reg("user", "tarefa de fundo", 20, origin={"kind": "task-notification"})
linhas.append(json.dumps({"type": "attachment", "uuid": u(21), "timestamp": "2026-12-09T10:21:00.000Z", "attachment": {"type": "queued_command", "prompt": "mensagem enviada a meio do trabalho", "source_uuid": u(22), "origin": HUMANO, "timestamp": "2026-12-09T10:21:00.000Z"}}, ensure_ascii=False).encode("utf-8"))
reg("user", "mensagem enviada a meio do trabalho", 22, origin=HUMANO)  # a mesma mensagem, registada outra vez
reg("user", "Another Claude session sent a message:\n<cross-session-message>corpo bruto</cross-session-message>", 25, isMeta=True,
    origin={"kind": "peer", "from": "local_x", "name": "Sessão vizinha", "body": "Pedido transmitido com SEGREDO-123"})
linhas.append(json.dumps({"type": "attachment", "uuid": u(23), "attachment": {"type": "queued_command", "prompt": "aviso automático em fila", "origin": {"kind": "task-notification"}}}).encode("utf-8"))
linhas.append(json.dumps({"type": "attachment", "uuid": u(24), "attachment": {"type": "file", "content": "conteúdo de um ficheiro anexado"}}, ensure_ascii=False).encode("utf-8"))
linhas.append(b'{"type": "user", "uuid": "invalido", "message": {"content": "\xff\xfe bytes inv\xe1lidos"}}')
linhas.append(b"[1, 2, 3]")
dados = b"\n".join(linhas) + b"\n" + b'{"type": "user", "mess'
(T / "sessao.jsonl").write_bytes(dados)

ficha = T / "historico-ia" / "conversas" / "teste.json"
ficha.write_text(json.dumps({"sessao": "teste", "titulo": "Sessão de teste", "autor_por_omissao": "Carlos", "autores": {"2": "Afonso"}, "traducoes": {"1": "Tradução de teste"}}, ensure_ascii=False), encoding="utf-8")
exportar = [sys.executable, str(T / "scripts" / "exportar_conversa.py")]
r = subprocess.run([*exportar, str(ficha), "--origem", str(T / "sessao.jsonl")], capture_output=True, text=True)
verifica("exportação termina sem erro", r.returncode == 0)
verifica("avisa das linhas ilegíveis", "3 linha(s)" in r.stderr)
md = ficha.with_suffix(".md").read_text(encoding="utf-8") if ficha.with_suffix(".md").exists() else ""

verifica("5 prompts da equipa", "**Prompts da equipa:** 5" in md)
verifica("mensagem enviada a meio do trabalho conta como prompt, uma só vez", "## Prompt 5 — Carlos" in md and md.count("mensagem enviada a meio do trabalho") == 1 and "enquanto o Claude estava a trabalhar" in md)
verifica("avisos em fila e ficheiros anexados ficam de fora", "aviso automático em fila" not in md and "conteúdo de um ficheiro anexado" not in md)
verifica("prompt humano com <command-name> continua a ser prompt", "## Prompt 1 — Carlos" in md and "o que significa <command-name>" in md)
verifica("tradução e autor da ficha aplicados", "Tradução de teste" in md and "## Prompt 2 — Afonso" in md)
verifica("prompt humano começado por <task-notification> não desaparece", "<task-notification> é o quê" in md)
verifica("registo repetido conta uma só vez", md.count("o que significa <command-name>") == 1)
verifica("mensagem sem proveniência não é atribuída à equipa", "Aviso automático sem proveniência" not in md and "sem proveniência identificada" in md)
verifica("texto humano junto de um resultado é preservado", "## Prompt 3 — Carlos" in md and "texto humano junto de um resultado" in md)
verifica("resultados de ferramentas ficam de fora", "resultado secreto do comando" not in md)
verifica("plano proposto fica registado", "Plano de teste em três passos" in md)
verifica("erro da aplicação não passa por resposta da equipa", "erro interno da aplicação" not in md)
verifica("pergunta e resposta da equipa registadas", "Qual preferes?" in md and "A equipa escolheu a opção A" in md and "Resposta da equipa" in md)
verifica("resumo de compactação omitido e assinalado", "conteúdo interno do resumo" not in md and "segredo do resumo" not in md and "resumiu automaticamente" in md)
verifica("texto automático sem skill não é reproduzido", "Contexto interno muito privado" not in md and "texto automático de contexto" in md)
verifica("texto de skill reproduzido, sem o caminho local", "Texto da skill de teste" in md and "minha-skill" in md and "/Users/x/plugins" not in md)
verifica("resumo do raciocínio visível incluído", "Resumo visível do raciocínio" in md)
verifica("termo reservado e emails omitidos", "SEGREDO-123" not in md and "fulano@" not in md and "maria@" not in md and md.count("[email omitido]") == 2 and "[omitido]" in md)
verifica("títulos das respostas descidos dois níveis", "#### Título" in md)
verifica("widget: texto visível, legenda do botão e descrição", all(x in md for x in ("visível", "Carregar", "Descrição do desenho")))
verifica("widget: escondidos e scripts de fora", all(x not in md for x in ("escondido", "invisível", "javascript")))
verifica("prompt só com imagem conta como prompt", "## Prompt 4 — Carlos" in md and "imagem anexada pela equipa" in md)
verifica("resposta em texto simples incluída", "Resposta em texto simples" in md)
verifica("interrupção e comando local assinalados", "interrompeu a resposta" in md and "`/autocompact 1000`" in md)
verifica("mensagem com proveniência não humana ignorada", "tarefa de fundo" not in md)
verifica("mensagem de outra sessão registada à parte, sem contar como prompt", "## Mensagem de outra sessão do Claude" in md and "«Sessão vizinha»" in md and "Pedido transmitido com [omitido]" in md and "corpo bruto" not in md and "SEGREDO-123" not in md)
verifica("nota final sobre linhas ilegíveis e linha incompleta", "3 linha(s) do registo local" in md and "incompleta" in md)

# Mensagens de outra sessão do Claude, entre respostas, com os casos difíceis.
linhas = []
PAR = {"kind": "peer", "from": "local_x"}
reg("user", "Primeiro pedido", 1, origin=HUMANO)
reg("assistant", [{"type": "text", "text": "Resposta um"}], 2)
reg("user", "invólucro", 3, isMeta=True, origin={**PAR, "name": "Sessão\n## Prompt 9 *vizinha*", "body": "Pedido transmitido com SEGREDO-123 e ana@exemplo.pt"})
linhas.append(linhas[-1])  # o mesmo registo duas vezes
reg("assistant", [{"type": "text", "text": "Resposta dois"}], 4)
reg("user", 'Another Claude session sent a message:\n<cross-session-message from="x" from-name="y">\nTexto interior\n</cross-session-message>', 5, isMeta=True, origin={**PAR, "body": "   "})
reg("user", "", 6, isMeta=True, origin=PAR)
reg("user", "Segundo pedido", 7, origin=HUMANO)
reg("assistant", [{"type": "text", "text": "Resposta três"}], 8)
(T / "pares.jsonl").write_bytes(b"\n".join(linhas) + b"\n")
ficha3 = T / "historico-ia" / "conversas" / "pares.json"
ficha3.write_text(json.dumps({"sessao": "pares", "autor_por_omissao": "Carlos", "autores": {"2": "Afonso"}, "traducoes": {"2": "Tradução do segundo"}}, ensure_ascii=False), encoding="utf-8")
r = subprocess.run([*exportar, str(ficha3), "--origem", str(T / "pares.jsonl")], capture_output=True, text=True)
md3 = ficha3.with_suffix(".md").read_text(encoding="utf-8") if ficha3.with_suffix(".md").exists() else ""
verifica("outra sessão: exportação sem erro e só dois prompts da equipa", r.returncode == 0 and "**Prompts da equipa:** 2" in md3)
verifica("outra sessão: o prompt seguinte mantém número, autor e tradução", "## Prompt 2 — Afonso" in md3 and "Tradução do segundo" in md3)
verifica("outra sessão: registo repetido dá um só bloco", md3.count("Pedido transmitido") == 1)
verifica("outra sessão: termos reservados e emails omitidos", "SEGREDO-123" not in md3 and "ana@" not in md3 and "Pedido transmitido com [omitido] e [email omitido]" in md3)
verifica("outra sessão: o nome não cria títulos nem marcação", "\n## Prompt 9" not in md3 and "«Sessão \\#\\# Prompt 9 \\*vizinha\\*»" in md3)
verifica("outra sessão: corpo vazio vale o texto de dentro do invólucro", "Texto interior" in md3 and "cross-session-message" not in md3 and "Another Claude session" not in md3)
verifica("outra sessão: mensagem sem texto fica assinalada", "mensagem sem texto da sessão do Claude «sem nome»" in md3)
i_msg, i_dois = md3.find("## Mensagem de outra sessão"), md3.find("Resposta dois")
verifica("outra sessão: a resposta seguinte abre com o seu título", 0 < md3.find("Resposta um") < i_msg < md3.find("### Resposta do Claude", i_msg) < i_dois)

# Sessão de uma versão antiga: nenhuma mensagem tem o campo «origin».
linhas = []
reg("user", "Prompt antigo sem campo de origem", 1)
reg("assistant", [{"type": "text", "text": "Resposta antiga"}], 2)
(T / "antiga.jsonl").write_bytes(b"\n".join(linhas) + b"\n")
ficha2 = T / "historico-ia" / "conversas" / "antiga.json"
ficha2.write_text(json.dumps({"sessao": "antiga"}), encoding="utf-8")
r = subprocess.run([*exportar, str(ficha2), "--origem", str(T / "antiga.jsonl")], capture_output=True, text=True)
md2 = ficha2.with_suffix(".md").read_text(encoding="utf-8") if ficha2.with_suffix(".md").exists() else ""
verifica("sessão antiga: texto sem origem conta como prompt", r.returncode == 0 and "## Prompt 1 — Equipa" in md2 and "Prompt antigo sem campo de origem" in md2)

# Sessão aberta por outra sessão: o texto que inicia a conversa é o pedido de abertura, não um prompt
# da equipa. Como nos registos reais, só a primeira mensagem não tem «parentUuid».
ORIGEM_DA_SESSAO = json.dumps({"type": "derived-from", "v": 1, "sessions": [{"type": "claude_code_session", "id": "sessao-de-origem", "via": "launch", "started": "aberta"}]}).encode("utf-8")


def exportar_sessao(nome: str, ficha_da_sessao: dict) -> tuple[subprocess.CompletedProcess, str]:
    """Escreve a sessão acumulada em `linhas`, exporta-a e devolve o resultado e o Markdown."""
    (T / f"{nome}.jsonl").write_bytes(b"\n".join(linhas) + b"\n")
    caminho = T / "historico-ia" / "conversas" / f"{nome}.json"
    caminho.write_text(json.dumps({"sessao": nome, **ficha_da_sessao}, ensure_ascii=False), encoding="utf-8")
    resultado = subprocess.run([*exportar, str(caminho), "--origem", str(T / f"{nome}.jsonl")], capture_output=True, text=True)
    markdown = caminho.with_suffix(".md").read_text(encoding="utf-8") if caminho.with_suffix(".md").exists() else ""
    return resultado, markdown


linhas = [ORIGEM_DA_SESSAO]
reg("user", "Background (from the session that started this one):\nContexto\n\nTask:\nPedido redigido pela sessão anterior\n\nShared notes folder for this group of sessions (outside the repo): /Users/alguem/Library/notas/local_123", 1)
reg("assistant", [{"type": "tool_use", "id": "B1", "name": "Bash", "input": {"description": "Primeira ação", "command": "ls"}}], 2)
reg("user", [{"type": "tool_result", "tool_use_id": "B1", "content": "resultado"}], 3, parentUuid=u(2))
reg("user", "Primeiro prompt escrito pela equipa", 4, origin=HUMANO, parentUuid=u(3))
reg("user", "Texto automático posterior", 5, parentUuid=u(4))
sessao_aberta = list(linhas)
r, md5 = exportar_sessao("aberta", {"autor_por_omissao": "Carlos", "autores": {"1": "Claude (sessão anterior)"}})
verifica("sessão aberta por outra: o pedido de abertura é o prompt 1, com o autor da ficha", r.returncode == 0 and "## Prompt 1 — Claude (sessão anterior)" in md5 and "Pedido redigido pela sessão anterior" in md5)
verifica("sessão aberta por outra: a pasta de notas que a aplicação acrescenta ao pedido não é reproduzida", "Shared notes folder" not in md5 and "/Users/alguem" not in md5 and "local_123" not in md5 and "pasta de notas partilhada entre sessões" in md5 and "Pedido redigido pela sessão anterior" in md5)
verifica("sessão aberta por outra: pedido assinalado e sessão de origem indicada", "Pedido de abertura: esta sessão foi aberta pela sessão `sessao-de-origem`" in md5 and "**Sessão aberta por:** sessão `sessao-de-origem`" in md5)
verifica("sessão aberta por outra: o pedido de abertura não conta como prompt da equipa", "**Prompts da equipa:** 1, mais o pedido de abertura (prompt 1)" in md5 and "(1 prompts," in r.stdout)
verifica("sessão aberta por outra: o prompt da equipa é o 2", "## Prompt 2 — Carlos" in md5 and "Primeiro prompt escrito pela equipa" in md5)
verifica("sessão aberta por outra: só o texto que inicia a conversa é o pedido de abertura", "Texto automático posterior" not in md5 and "sem proveniência identificada" in md5 and md5.count("Pedido de abertura:") == 1)

r, md = exportar_sessao("aberta-sem-autor", {"autor_por_omissao": "Carlos"})
verifica("sem autor na ficha, o pedido de abertura é atribuído ao Claude e nunca à equipa", r.returncode == 0 and "## Prompt 1 — Claude (sessão que abriu esta)" in md and "## Prompt 1 — Carlos" not in md)

# Um aviso automático gravado antes do pedido de abertura não lhe tira o lugar.
linhas = [ORIGEM_DA_SESSAO]
reg("user", "Aviso automático gravado antes do pedido", 1, parentUuid=u(90))
reg("user", "Pedido verdadeiro de abertura", 2)
reg("user", "Prompt da equipa", 3, origin=HUMANO, parentUuid=u(2))
r, md = exportar_sessao("aberta-com-aviso", {"autor_por_omissao": "Carlos"})
verifica("um aviso automático anterior não passa por pedido de abertura", r.returncode == 0 and "Pedido verdadeiro de abertura" in md and "Aviso automático gravado antes do pedido" not in md and md.index("Pedido verdadeiro de abertura") < md.index("Prompt da equipa") and "## Prompt 2 — Carlos" in md)

# O pedido de abertura pode citar marcas da aplicação sem deixar de ser o pedido.
linhas = [ORIGEM_DA_SESSAO]
reg("user", "Pedido que explica o que é <command-name>/exemplo</command-name> e [Request interrupted by user]", 1)
r, md = exportar_sessao("aberta-com-marcas", {})
verifica("um pedido de abertura que cita marcas da aplicação não é descartado", r.returncode == 0 and "Pedido que explica o que é <command-name>" in md and "Pedido de abertura:" in md and "comando local" not in md)

# Sessão aberta por outra em que ainda ninguém escreveu: nada é atribuído à equipa.
linhas = [ORIGEM_DA_SESSAO]
reg("user", "Pedido de abertura sem ninguém a escrever depois", 1)
reg("user", "Aviso automático sem proveniência", 2, parentUuid=u(1))
r, md = exportar_sessao("aberta-sem-equipa", {})
verifica("sem prompts humanos, um aviso posterior não conta como prompt da equipa", r.returncode == 0 and "**Prompts da equipa:** 0, mais o pedido de abertura" in md and "Aviso automático sem proveniência" not in md and "## Prompt 2" not in md)

# Dois textos que podem ser o pedido de abertura: o script não adivinha, pede a indicação na ficha.
linhas = [ORIGEM_DA_SESSAO]
reg("user", "Primeiro texto com a estrutura de um pedido", 1)
reg("user", "Segundo texto, o verdadeiro pedido", 2)
reg("user", "Prompt humano depois dos dois", 3, origin=HUMANO, parentUuid=u(2))
r, md = exportar_sessao("aberta-ambigua", {})
verifica("dois candidatos a pedido de abertura: recusa e diz quais são", r.returncode != 0 and md == "" and u(1) in r.stderr and u(2) in r.stderr)
r, md = exportar_sessao("aberta-indicada", {"pedido_de_abertura": u(2)})
verifica("o registo indicado na ficha é o pedido de abertura", r.returncode == 0 and "Segundo texto, o verdadeiro pedido" in md and "Primeiro texto com a estrutura de um pedido" not in md and "## Prompt 2 — Equipa" in md)
r, md = exportar_sessao("aberta-indicada-mal", {"pedido_de_abertura": u(77)})
verifica("um registo de abertura que não existe é recusado", r.returncode != 0 and md == "")
r, md = exportar_sessao("aberta-indicada-humano", {"pedido_de_abertura": u(3)})
verifica("um prompt humano nunca pode ser dado como pedido de abertura", r.returncode != 0 and md == "")
linhas = linhas[1:]
r, md = exportar_sessao("abertura-sem-origem", {"pedido_de_abertura": u(1)})
verifica("indicar um pedido de abertura sem sessão de origem é recusado", r.returncode != 0 and md == "")

# A mesma sessão sem o registo da aplicação: a ficha indica a sessão de origem.
linhas = sessao_aberta[1:]
r, md6 = exportar_sessao("aberta2", {"aberta_por": "sessao-da-ficha", "autores": {"1": "Claude (sessão anterior)"}})
verifica("sessão de origem indicada na ficha: pedido de abertura reconhecido", r.returncode == 0 and "## Prompt 1 — Claude (sessão anterior)" in md6 and "aberta pela sessão `sessao-da-ficha`" in md6)
r, md = exportar_sessao("aberta3", {"aberta_por": 7})
verifica("campo «aberta_por» inválido na ficha é recusado", r.returncode != 0 and md == "")
linhas = sessao_aberta
r, md = exportar_sessao("aberta-divergente", {"aberta_por": "outra-sessao"})
verifica("uma ficha que contradiz o registo da aplicação é recusada", r.returncode != 0 and md == "" and "Corrige a ficha" in r.stderr)

# Sem esse registo e sem indicação na ficha, o primeiro texto não é atribuído a ninguém.
linhas = sessao_aberta[1:]
r, md8 = exportar_sessao("aberta4", {})
verifica("sem sessão de origem conhecida, o primeiro texto sem proveniência fica de fora", r.returncode == 0 and "Pedido redigido pela sessão anterior" not in md8 and "## Prompt 1 — Equipa" in md8 and "Primeiro prompt escrito pela equipa" in md8)

# Um prompt humano antes de qualquer texto sem proveniência: já não há pedido de abertura a procurar.
linhas = [ORIGEM_DA_SESSAO]
reg("user", "Prompt humano logo no início", 1, origin=HUMANO)
reg("user", "Texto automático depois do prompt humano", 2)
r, md9 = exportar_sessao("aberta5", {})
verifica("texto automático depois de um prompt humano não passa por pedido de abertura", r.returncode == 0 and "Texto automático depois do prompt humano" not in md9 and "Pedido de abertura:" not in md9 and "**Prompts da equipa:** 1\n" in md9)

# O plano sem introdução não deixa dois espaços seguidos.
linhas = []
reg("user", "Pedido", 1, origin=HUMANO)
reg("assistant", [{"type": "tool_use", "id": "U1", "name": "mcp__ccd_turn__update_plan", "input": {"items": [{"content": "Passo um"}, {"content": "Passo dois"}]}}], 2)
r, md = exportar_sessao("plano", {})
verifica("plano sem introdução fica bem formatado", r.returncode == 0 and "Plano apresentado — Passos: Passo um; Passo dois." in md)

# Fichas que não podem ser aceites.
ficha3 = T / "historico-ia" / "conversas" / "suja.json"
ficha3.write_text('{"sessao": "teste", "traducoes": {"1": "contacto fulano\\u0040exemplo.pt"}}', encoding="utf-8")
r = subprocess.run([*exportar, str(ficha3), "--origem", str(T / "sessao.jsonl")], capture_output=True, text=True)
verifica("ficha com email escondido num escape JSON é recusada", r.returncode != 0 and not ficha3.with_suffix(".md").exists())
ficha4 = T / "historico-ia" / "conversas" / "suja2.json"
ficha4.write_text('{"sessao": "teste", "titulo": "Fala de SEGREDO-123"}', encoding="utf-8")
r = subprocess.run([*exportar, str(ficha4), "--origem", str(T / "sessao.jsonl")], capture_output=True, text=True)
verifica("ficha com termo reservado é recusada", r.returncode != 0 and not ficha4.with_suffix(".md").exists())

# Sem lista de termos não há exportação.
(T / "historico-ia" / "redigir.local.txt").unlink()
r = subprocess.run([*exportar, str(ficha), "--origem", str(T / "sessao.jsonl")], capture_output=True, text=True)
verifica("sem lista de termos a exportação recusa-se", r.returncode != 0)

print(f"\nRESULTADO: {passou} passaram, {falhou} falharam")
sys.exit(1 if falhou else 0)
