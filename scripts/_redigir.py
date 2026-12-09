#!/usr/bin/env python3
"""Limpeza partilhada dos registos de utilização de IA.

Tudo o que vai para `historico-ia/` passa por aqui antes de poder entrar no Git: os termos
reservados da lista local (`historico-ia/redigir.local.txt`, fora do Git) são substituídos por
«[omitido]» e os endereços de email pessoais por «[email omitido]».

É usado como módulo por `exportar_conversa.py` e como comando pelas bridges e por
`commit_equipa.sh`:

    python3 scripts/_redigir.py texto                  lê a entrada padrão e escreve o texto limpo
    python3 scripts/_redigir.py pasta <pasta>          limpa, no lugar, os ficheiros de uma pasta
    python3 scripts/_redigir.py verificar <ficheiro>…  código 1 se algum ficheiro tiver termos
                                                       reservados ou emails pessoais («-» lê a
                                                       entrada padrão)
    python3 scripts/_redigir.py arvore <árvore do Git> código 1 se a árvore tiver termos reservados
                                                       (no conteúdo, no nome de um ficheiro ou no
                                                       destino de uma ligação) ou emails pessoais
                                                       na documentação e nos registos de IA

A lista de termos é obrigatória. Sem ela nada garante que um segredo não chega ao repositório, por
isso todos os comandos falham (código 2) se o ficheiro faltar ou não tiver nenhum termo.
"""

from __future__ import annotations

import re
import subprocess
import sys
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
FICHEIRO_TERMOS = RAIZ / "historico-ia" / "redigir.local.txt"
MARCA_TERMO = "[omitido]"
MARCA_EMAIL = "[email omitido]"

# `\w` inclui letras acentuadas, para apanhar também domínios com acentos.
RE_EMAIL = re.compile(r"[\w.%+-]+@[\w-]+(?:\.[\w-]+)*\.[^\W\d_]{2,}")
# Endereços automáticos ou públicos, que identificam contas e não pessoas: podem ficar no registo.
# A comparação é por igualdade (endereço inteiro ou domínio inteiro), nunca por «termina em».
ENDERECOS_PERMITIDOS = frozenset({"noreply@anthropic.com", "noreply@github.com", "git@github.com"})
DOMINIOS_PERMITIDOS = frozenset({"users.noreply.github.com"})

COMO_CRIAR = (
    "Cria o ficheiro com os termos que nunca podem entrar no repositório, um por linha e em texto "
    "exato (no mínimo, o código de criação de salas do anexo do enunciado, nas formas em que pode "
    "aparecer escrito). Linhas vazias ou começadas por # não contam. Ver CLAUDE.md, secção 6."
)


class ListaEmFalta(Exception):
    """A lista local de termos reservados não existe, não se consegue ler ou está vazia."""


def carregar_termos(ficheiro: Path = FICHEIRO_TERMOS) -> list[str]:
    """Lê os termos reservados, um por linha, dos mais compridos para os mais curtos."""
    try:
        linhas = ficheiro.read_text(encoding="utf-8").splitlines()
    except (OSError, UnicodeDecodeError) as falha:
        raise ListaEmFalta(f"não foi possível ler a lista de termos reservados ({ficheiro}): {falha}") from falha
    termos = {linha for linha in linhas if linha.strip() and not linha.lstrip().startswith("#")}
    if not termos:
        raise ListaEmFalta(f"a lista de termos reservados não tem nenhum termo ({ficheiro})")
    # Os mais compridos primeiro, para um termo não ficar meio substituído por outro mais curto.
    return sorted(termos, key=lambda termo: (-len(termo), termo))


def email_permitido(email: str) -> bool:
    """Diz se um endereço é automático ou público (e por isso pode ficar no registo)."""
    minusculas = email.lower()
    return minusculas in ENDERECOS_PERMITIDOS or minusculas.rsplit("@", 1)[-1] in DOMINIOS_PERMITIDOS


def limpar_texto(texto: str, termos: list[str]) -> str:
    """Substitui os termos reservados e os emails pessoais de um texto."""
    for termo in termos:
        texto = texto.replace(termo, MARCA_TERMO)
    return RE_EMAIL.sub(lambda achado: achado.group(0) if email_permitido(achado.group(0)) else MARCA_EMAIL, texto)


def contar_emails(texto: str) -> int:
    """Número de emails pessoais num texto."""
    return sum(1 for achado in RE_EMAIL.finditer(texto) if not email_permitido(achado.group(0)))


def achados(texto: str, termos: list[str]) -> list[str]:
    """Descreve o que um texto tem de reservado, sem o reproduzir. Lista vazia = está limpo."""
    resultado = []
    n_termos = sum(texto.count(termo) for termo in termos)
    if n_termos:
        resultado.append(f"{n_termos} ocorrência(s) de termos reservados")
    n_emails = contar_emails(texto)
    if n_emails:
        resultado.append(f"{n_emails} email(s) pessoal(is)")
    return resultado


def limpar_pasta(pasta: Path, termos: list[str]) -> int:
    """Limpa, no lugar, todos os ficheiros de uma pasta. Devolve quantos foram alterados."""
    alterados = 0
    for ficheiro in sorted(pasta.rglob("*")):
        if ficheiro.is_symlink() or not ficheiro.is_file():
            continue
        original = ficheiro.read_bytes().decode("utf-8", errors="replace")
        limpo = limpar_texto(original, termos)
        if limpo != original:
            ficheiro.write_text(limpo, encoding="utf-8")
            alterados += 1
    return alterados


def e_documentacao(nome: str) -> bool:
    """Ficheiros escritos pela equipa e pelas IA, onde um email pessoal nunca é legítimo.

    (Ficheiros de terceiros, como licenças de tipos de letra, podem ter endereços dos autores.)
    """
    return nome.startswith(("historico-ia/", "docs/")) or nome.endswith(".md")


def verificar_arvore(arvore: str, termos: list[str]) -> int:
    """Procura termos reservados e emails pessoais numa árvore do Git (o conteúdo de um commit).

    Verifica o nome de cada ficheiro e o conteúdo de cada objeto, incluindo binários e o destino
    das ligações simbólicas. Devolve 0 (limpa), 1 (tem problemas) ou 2 (não foi possível ler).
    """
    try:
        listagem = subprocess.run(
            ["git", "ls-tree", "-r", "-z", "--full-tree", arvore], capture_output=True, check=True
        ).stdout
        entradas = []
        for registo in listagem.split(b"\0"):
            if registo:
                meta, _, caminho = registo.partition(b"\t")
                _modo, tipo, identificador = meta.split()
                entradas.append((tipo, identificador, caminho.decode("utf-8", errors="replace")))
        pedido = b"".join(identificador + b"\n" for tipo, identificador, _ in entradas if tipo == b"blob")
        lote = subprocess.run(["git", "cat-file", "--batch"], input=pedido, capture_output=True, check=True).stdout
    except (OSError, subprocess.CalledProcessError, ValueError) as falha:
        print(f"_redigir: não foi possível ler a árvore {arvore}: {falha}", file=sys.stderr)
        return 2

    codigo, posicao = 0, 0
    for tipo, _identificador, nome in entradas:
        encontrados = []
        if any(termo in nome for termo in termos):
            encontrados.append("termo reservado no nome do ficheiro")
        if tipo == b"blob":
            try:
                fim_cabecalho = lote.index(b"\n", posicao)
                tamanho = int(lote[posicao:fim_cabecalho].split()[2])
            except (ValueError, IndexError):
                print(f"_redigir: resposta inesperada do Git ao ler {nome}", file=sys.stderr)
                return 2
            texto = lote[fim_cabecalho + 1 : fim_cabecalho + 1 + tamanho].decode("utf-8", errors="replace")
            posicao = fim_cabecalho + 1 + tamanho + 1
            n_termos = sum(texto.count(termo) for termo in termos)
            if n_termos:
                encontrados.append(f"{n_termos} ocorrência(s) de termos reservados")
            if e_documentacao(nome):
                n_emails = contar_emails(texto)
                if n_emails:
                    encontrados.append(f"{n_emails} email(s) pessoal(is)")
        if encontrados:
            # O nome só é mostrado depois de limpo, para o aviso não repetir o que quer esconder.
            print(f"  {limpar_texto(nome, termos)}: {'; '.join(encontrados)}", file=sys.stderr)
            codigo = 1
    return codigo


def main(argumentos: list[str]) -> int:
    if not argumentos or argumentos[0] not in ("texto", "pasta", "verificar", "arvore"):
        print(__doc__, file=sys.stderr)
        return 2
    try:
        termos = carregar_termos()
    except ListaEmFalta as falha:
        print(f"_redigir: {falha}\n{COMO_CRIAR}", file=sys.stderr)
        return 2

    comando, resto = argumentos[0], argumentos[1:]
    if comando == "texto":
        sys.stdout.buffer.write(limpar_texto(sys.stdin.buffer.read().decode("utf-8", errors="replace"), termos).encode("utf-8"))
        return 0

    if comando == "pasta":
        if len(resto) != 1 or not Path(resto[0]).is_dir():
            print("_redigir: uso: _redigir.py pasta <pasta existente>", file=sys.stderr)
            return 2
        try:
            limpar_pasta(Path(resto[0]), termos)
        except OSError as falha:
            print(f"_redigir: não foi possível limpar {resto[0]}: {falha}", file=sys.stderr)
            return 2
        return 0

    if comando == "arvore":
        if len(resto) != 1:
            print("_redigir: uso: _redigir.py arvore <árvore do Git>", file=sys.stderr)
            return 2
        return verificar_arvore(resto[0], termos)

    # comando == "verificar"
    if not resto:
        print("_redigir: uso: _redigir.py verificar <ficheiro>… (ou - para a entrada padrão)", file=sys.stderr)
        return 2
    codigo = 0
    for nome in resto:
        try:
            dados = sys.stdin.buffer.read() if nome == "-" else Path(nome).read_bytes()
        except OSError as falha:
            print(f"_redigir: não foi possível ler {nome}: {falha.strerror}", file=sys.stderr)
            return 2
        encontrados = achados(dados.decode("utf-8", errors="replace"), termos)
        if encontrados:
            print(f"_redigir: {nome}: {', '.join(encontrados)}", file=sys.stderr)
            codigo = 1
    return codigo


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
