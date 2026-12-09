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
verifica("nota final sobre linhas ilegíveis e linha incompleta", "3 linha(s) do registo local" in md and "incompleta" in md)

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
