#!/usr/bin/env bash
# Faz um commit com a autoria combinada da equipa.
#
# Regra (decidida a 2026-12-09): o AUTOR do commit é quem escreveu o prompt dessa etapa e o outro
# elemento entra sempre como coautor. A linha de coautoria da IA fica no fim, por coerência com o
# registo de utilização de IA que o enunciado exige.
#
# Uso:
#   git add <ficheiros>
#   ./scripts/commit_equipa.sh <carlos|afonso> "<título do commit>" ["<corpo opcional>"]
#
# O script só faz commit do que já foi preparado com `git add` (não adiciona nada sozinho) e recusa-se
# a continuar se:
#   1. houver ficheiros preparados que o .gitignore exclui (adicionados à força) ou que nunca podem
#      entrar no repositório (chaves, .env, binários compilados, ficheiros locais, registos em bruto);
#   2. alguma coisa que fica no commit — conteúdo de um ficheiro, nome de um ficheiro ou a própria
#      mensagem — tiver um dos termos reservados de historico-ia/redigir.local.txt (ficheiro local e
#      obrigatório, fora do Git);
#   3. a documentação ou os registos de IA tiverem um email pessoal.
#
# O que se verifica é a árvore exata que vai ser gravada; no fim confirma-se que o commit ficou com
# essa árvore (se outro processo mexer na área de preparação a meio, o commit é desfeito).
#
# O autor e o «committer» ficam os dois com a identidade de equipa (endereço noreply do GitHub), para
# que nenhum email configurado na máquina vá parar ao histórico.
#
# Variável de ambiente: COAUTOR_IA (por omissão "Claude Fable 5.2 <noreply@anthropic.com>";
# vazio = sem linha de coautoria da IA).
set -euo pipefail

CARLOS="Carlos Gameiro <279675221+Loogatoxx@users.noreply.github.com>"
AFONSO="Afonso Trindade <279673620+Afonso4538@users.noreply.github.com>"
COAUTOR_IA="${COAUTOR_IA-Claude Fable 5.2 <noreply@anthropic.com>}"

erro() {
  echo "commit_equipa: $*" >&2
  exit 2
}

QUEM="${1:-}"
TITULO="${2:-}"
CORPO="${3:-}"

case "$QUEM" in
  carlos)
    AUTOR="$CARLOS"
    COAUTOR="$AFONSO"
    ;;
  afonso)
    AUTOR="$AFONSO"
    COAUTOR="$CARLOS"
    ;;
  *) erro "primeiro argumento: carlos | afonso (quem escreveu o prompt desta etapa)" ;;
esac
[ -n "$TITULO" ] || erro "falta o título do commit"

RAIZ="$(git rev-parse --show-toplevel)" || erro "não estás dentro de um repositório Git"
cd "$RAIZ"
REDIGIR="$RAIZ/scripts/_redigir.py"

# `git diff --quiet` devolve 0 quando não há diferenças e 1 quando há.
ESTADO=0
git diff --cached --quiet || ESTADO=$?
case "$ESTADO" in
  0) erro "nada preparado: usa primeiro git add <ficheiros>" ;;
  1) ;;
  *) erro "não foi possível ler a área de preparação (git diff terminou com o código $ESTADO)" ;;
esac

TEMPORARIA="$(mktemp -d)"
trap 'rm -rf "$TEMPORARIA"' EXIT

# A árvore que vai ser gravada. Tudo o que se verifica a seguir é esta árvore, que já não muda.
PAI="$(git rev-parse -q --verify HEAD || true)"
ARVORE="$(git write-tree)" || erro "não foi possível ler a área de preparação"

# Ficheiros novos ou alterados neste commit. Os nomes guardam-se separados por NUL (um nome pode ter
# espaços) e as eliminações ficam de fora, para ser sempre possível retirar do Git um ficheiro
# proibido que já lá esteja.
if [ -n "$PAI" ]; then
  git diff --name-only -z --diff-filter=d "$PAI" "$ARVORE" >"$TEMPORARIA/nomes" || erro "não foi possível listar o que mudou"
else
  git ls-tree -r --name-only -z "$ARVORE" >"$TEMPORARIA/nomes" || erro "não foi possível listar o que mudou"
fi

# 1a) Nada do que o .gitignore exclui entra, nem adicionado à força.
ESTADO=0
git check-ignore --no-index --stdin -z <"$TEMPORARIA/nomes" >"$TEMPORARIA/ignorados" || ESTADO=$?
case "$ESTADO" in
  0) erro "ficheiros que o .gitignore exclui (retira-os com git restore --staged):
$(tr '\0' '\n' <"$TEMPORARIA/ignorados" | sed 's/^/  /')" ;;
  1) ;; # nenhum
  *) erro "não foi possível comparar com o .gitignore (git check-ignore terminou com o código $ESTADO)" ;;
esac

# 1b) Segunda rede, que não depende do .gitignore: o que nunca pode entrar, em nenhuma pasta.
PROIBIDOS=""
while IFS= read -r -d '' nome; do
  case "$nome" in
    local.properties | */local.properties | keystore.properties | */keystore.properties | \
      .env | */.env | .env.* | */.env.* | \
      *.jks | *.keystore | *.p12 | *.apk | *.aab | *.dex | \
      .mcp.json | */.mcp.json | *.local.* | *.jsonl | \
      docs/enunciado/* | referencias/* | rascunhos/* | */rascunhos/* | \
      .em-curso/* | */.em-curso/* | execucao.log | */execucao.log)
      PROIBIDOS="$PROIBIDOS
  $nome"
      ;;
  esac
done <"$TEMPORARIA/nomes"
[ -z "$PROIBIDOS" ] || erro "ficheiros que não podem entrar no repositório (retira-os com git restore --staged):$PROIBIDOS"

# 2) e 3) Termos reservados em tudo o que fica no commit, e emails pessoais na documentação e nos
#    registos de IA. Sem a lista local de termos, não há commit.
ESTADO=0
python3 "$REDIGIR" arvore "$ARVORE" 2>"$TEMPORARIA/problemas" || ESTADO=$?
case "$ESTADO" in
  0) ;;
  1) erro "há termos reservados ou emails pessoais no que ia entrar no commit:
$(cat "$TEMPORARIA/problemas")" ;;
  *) erro "não foi possível verificar o conteúdo do commit:
$(cat "$TEMPORARIA/problemas")" ;;
esac

# A mensagem verifica-se já completa, com as linhas de coautoria.
RODAPE="Co-authored-by: $COAUTOR"
[ -z "$COAUTOR_IA" ] || RODAPE="$RODAPE
Co-Authored-By: $COAUTOR_IA"
if [ -n "$CORPO" ]; then
  printf '%s\n\n%s\n\n%s\n' "$TITULO" "$CORPO" "$RODAPE" >"$TEMPORARIA/mensagem"
else
  printf '%s\n\n%s\n' "$TITULO" "$RODAPE" >"$TEMPORARIA/mensagem"
fi
python3 "$REDIGIR" verificar "$TEMPORARIA/mensagem" 2>/dev/null ||
  erro "a mensagem do commit tem um termo reservado ou um email pessoal"

# Autor e «committer» com a mesma identidade de equipa.
NOME_AUTOR="${AUTOR%% <*}"
EMAIL_AUTOR="${AUTOR##*<}"
EMAIL_AUTOR="${EMAIL_AUTOR%>}"
export GIT_AUTHOR_NAME="$NOME_AUTOR" GIT_AUTHOR_EMAIL="$EMAIL_AUTOR"
export GIT_COMMITTER_NAME="$NOME_AUTOR" GIT_COMMITTER_EMAIL="$EMAIL_AUTOR"

git commit --quiet --cleanup=verbatim -F "$TEMPORARIA/mensagem"

# O commit tem de conter exatamente a árvore verificada. Se a área de preparação mudou entretanto,
# entrou conteúdo que ninguém verificou: desfaz-se o commit (o conteúdo continua preparado).
if [ "$(git rev-parse 'HEAD^{tree}')" != "$ARVORE" ]; then
  if [ -n "$PAI" ]; then git reset -q --soft "$PAI"; else git update-ref -d HEAD; fi
  erro "a área de preparação mudou durante a verificação; o commit foi desfeito. Repete o comando."
fi

git log -1 --format='commit_equipa: %h | autor: %an | %s'
