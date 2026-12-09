#!/usr/bin/env bash
# Ponte Claude -> Antigravity (modelos Gemini), através de `agy --print` em modo não interativo.
#
# Uso:
#   ./scripts/agy_bridge.sh escrever <modelo> <pedido.md>
#   ./scripts/agy_bridge.sh rever    <modelo> <pedido.md>
#
# - escrever: o Antigravity trabalha dentro de `rascunhos/` (é aí que guarda imagens e ficheiros).
#             Pode ler `referencias/` para ver as imagens de inspiração. O Claude verifica o resultado
#             e só depois o passa para o projeto.
# - rever:    o Antigravity lê o repositório (incluindo `rascunhos/`) e responde com a sua análise,
#             sem alterar nada. Como o `agy` não tem um modo só de leitura garantido, o script tira
#             uma impressão digital dos ficheiros que o Git vê, antes e depois, e falha (código 3) se
#             algum tiver mudado. Por isso, enquanto uma revisão corre, ninguém deve mexer nos
#             ficheiros do repositório: a mudança seria atribuída ao Antigravity. A pasta `rascunhos/`
#             fica fora da impressão digital, porque é a zona de trabalho das chamadas de escrita,
#             que podem correr em paralelo.
#
# Imagens: o `agy` não recebe anexos pela linha de comandos. Para lhe mostrar uma imagem, escreve o
# caminho dela (por exemplo, em rascunhos/) no texto do pedido.
#
# O nível de esforço faz parte do nome do modelo (ex.: gemini-4-neon-xhigh). Lista: `agy models`.
#
# Porquê um script em vez da ferramenta MCP `agy-bridge`: aqui CADA chamada fica registada em
# `historico-ia/bridges/antigravity/` sem depender de ninguém se lembrar, e o enunciado exige o
# registo integral das interações com IA. Os argumentos passados ao `agy` são os mesmos que a
# `agy-bridge` usa (sandbox ligada, sem saltar pedidos de permissão). O registo (pedido, resposta e
# linha no índice) é feito por scripts/_registo_bridge.sh.
#
# Códigos de saída: 0 = concluído; 2 = erro de utilização (nada foi enviado); 3 = alterou ficheiros
# numa revisão; 4 = terminou mas o registo não foi publicado; 5 = terminou sem resposta; 127 = o agy
# não arrancou; 142 = prazo esgotado; outros = código devolvido pelo agy.
#
# Variáveis de ambiente: AGY_BIN (binário a usar), AGY_TIMEOUT (segundos; por omissão 900).
set -euo pipefail

RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# shellcheck source=scripts/_registo_bridge.sh
source "$RAIZ/scripts/_registo_bridge.sh"

AGY_BIN="${AGY_BIN:-$(command -v agy || true)}"
[ -n "$AGY_BIN" ] || AGY_BIN="$HOME/.local/bin/agy"
PRAZO="${AGY_TIMEOUT:-900}"

MODO="${1:-}"
MODELO="${2:-}"
PEDIDO="${3:-}"

erro() {
  echo "agy_bridge: $*" >&2
  exit 2
}

[ -x "$AGY_BIN" ] || erro "binário do Antigravity não encontrado: $AGY_BIN"
case "$MODO" in escrever | rever) ;; *) erro "modo esperado: escrever | rever" ;; esac
[ -n "$MODELO" ] || erro "modelo obrigatório (ex.: gemini-4-neon-xhigh); nunca um modelo implícito"
[ -f "$PEDIDO" ] || erro "ficheiro de pedido não encontrado: $PEDIDO"
prazo_valido "$PRAZO" || erro "AGY_TIMEOUT tem de ser um número inteiro positivo de segundos (sem zeros à esquerda)"

# Sem a lista local de termos reservados não há como limpar o registo: nenhuma IA é chamada.
registo_exigir_lista || erro "a chamada não arrancou porque falta a lista de termos reservados"

# O modelo tem de existir na lista desta máquina (evita um erro de escrita silencioso). A consulta
# tem prazo próprio; `grep -c` lê a lista até ao fim, ao contrário de `grep -q`, que fecharia o tubo
# cedo e faria o `pipefail` ver uma falha onde não há nenhuma.
MODELOS="$(com_prazo 60 "$AGY_BIN" models 2>/dev/null </dev/null)" ||
  erro "não foi possível obter a lista de modelos (\"$AGY_BIN\" models)"
printf '%s\n' "$MODELOS" | cut -f1 | grep -c -x -F -- "$MODELO" >/dev/null ||
  erro "modelo desconhecido: $MODELO (lista: \"$AGY_BIN\" models)"

# Impressão digital de todos os ficheiros do repositório que o Git não ignora (seguidos ou novos):
# muda se algum for criado, alterado, apagado ou mudar de permissões. A pasta dos registos das
# bridges fica de fora, porque é o próprio script que escreve lá.
estado_repositorio() {
  git -C "$RAIZ" ls-files -co --exclude-standard -z -- . ':!historico-ia/bridges' |
    python3 -c '
import hashlib, os, stat, sys

raiz = os.fsencode(sys.argv[1])
total = hashlib.sha1()
for nome in sorted(set(sys.stdin.buffer.read().split(b"\0"))):
    if not nome:
        continue
    caminho = os.path.join(raiz, nome)
    try:
        info = os.lstat(caminho)
        if stat.S_ISLNK(info.st_mode):
            marca = b"ligacao:" + os.readlink(caminho)
        elif stat.S_ISREG(info.st_mode):
            with open(caminho, "rb") as ficheiro:
                marca = oct(info.st_mode & 0o777).encode() + b":" + hashlib.sha1(ficheiro.read()).digest()
        else:
            marca = b"outro"
    except FileNotFoundError:
        marca = b"ausente"
    except OSError:
        marca = b"ilegivel"
    total.update(nome + b"\0" + marca + b"\0")
print(total.hexdigest())
' "$RAIZ"
}

PASTAS=()
if [ "$MODO" = "escrever" ]; then
  mkdir -p "$RAIZ/rascunhos"
  PASTA_TRABALHO="$RAIZ/rascunhos"
  PASTAS+=(--add-dir "$RAIZ/rascunhos")
  [ -d "$RAIZ/referencias" ] && PASTAS+=(--add-dir "$RAIZ/referencias")
  PREAMBULO="MODO SUBCONTRATAÇÃO (Antigravity, chamado pelo Claude através de scripts/agy_bridge.sh).
Escreve APENAS nesta pasta (rascunhos/). Lê primeiro ../AGENTS.md e depois só os ficheiros indicados no pedido.
Não alteres nada fora de rascunhos/, não faças commits e não escrevas segredos em ficheiro nenhum.
Responde em português de Portugal. Termina com a lista dos ficheiros criados e o que falta ligar à mão."
else
  PASTA_TRABALHO="$RAIZ"
  PASTAS+=(--add-dir "$RAIZ")
  PREAMBULO="MODO REVISÃO (Antigravity, chamado pelo Claude através de scripts/agy_bridge.sh).
Não alteras NADA: não cries, não edites e não apagues ficheiros. Lê primeiro AGENTS.md e depois só os ficheiros
indicados no pedido. Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um
cenário concreto de falha e a correção proposta. Só assinalas o que verificaste. Responde em português de Portugal."
fi

PROMPT="$PREAMBULO

$(cat "$PEDIDO")"

# O pedido segue como argumento da linha de comandos, que tem um tamanho máximo no sistema.
[ "${#PROMPT}" -le 300000 ] || erro "pedido demasiado grande (${#PROMPT} caracteres; máximo 300 000). Divide-o em vários."

ANTES=""
if [ "$MODO" = "rever" ]; then
  ANTES="$(estado_repositorio)" || erro "não foi possível ler o estado do repositório antes da revisão"
fi

registo_armar
registo_abrir "antigravity" "$MODO" "$PEDIDO" "$MODELO" "(no modelo)"
printf '%s\n' "$PROMPT" >"$REGISTO_PASTA/pedido.md"

echo "agy_bridge: $MODO | $MODELO | pasta $PASTA_TRABALHO"
echo "agy_bridge: em curso em $REGISTO_PASTA"

# O registo interno do `agy` (--log-file) tem dados da conta, por isso fica numa pasta temporária,
# que o fecho de emergência apaga sempre; para o repositório vai só o que o modelo respondeu.
REGISTO_TEMPORARIA="$(mktemp -d)"

# O `agy` tem o seu próprio prazo (--print-timeout), um pouco mais curto do que o do temporizador,
# para terminar de forma limpa.
CODIGO=0
registo_executar "$PASTA_TRABALHO" "$((PRAZO + 30))" "$AGY_BIN" \
  --sandbox \
  "${PASTAS[@]}" \
  --log-file "$REGISTO_TEMPORARIA/agy.log" \
  --model "$MODELO" \
  --print-timeout "${PRAZO}s" \
  -p "$PROMPT" \
  </dev/null >"$REGISTO_PASTA/resposta.md" 2>"$REGISTO_PASTA/execucao.log" || CODIGO=$?

# Um código 0 sem resposta escrita não é um sucesso.
if [ "$CODIGO" -eq 0 ] && ! grep -q '[^[:space:]]' "$REGISTO_PASTA/resposta.md" 2>/dev/null; then
  CODIGO=5
fi

# Numa revisão, nenhum ficheiro pode ter mudado, quer o `agy` tenha terminado bem quer não.
if [ "$MODO" = "rever" ]; then
  DEPOIS="$(estado_repositorio)" || DEPOIS="ilegível"
  if [ "$ANTES" != "$DEPOIS" ]; then
    echo "agy_bridge: ATENÇÃO, o repositório mudou durante uma revisão (código do agy: $CODIGO). Vê \`git status\` e desfaz o que não devia ter sido alterado." >&2
    CODIGO=3
    REGISTO_CAUSA="falhou (ficheiros alterados durante uma revisão)"
  fi
fi

PUBLICADO=0
registo_fechar "$CODIGO" "?" || PUBLICADO=1

if [ "$PUBLICADO" -ne 0 ]; then
  # A pasta retida pode não estar limpa: não se mostra nada do que lá está.
  echo "agy_bridge: o registo desta chamada não foi publicado (código da ferramenta: $CODIGO). Resolve isso antes de fazer commit." >&2
  [ "$CODIGO" -ne 0 ] || CODIGO=4
  exit "$CODIGO"
fi
if [ "$CODIGO" -ne 0 ]; then
  echo "agy_bridge: FALHOU (código $CODIGO; 142 = prazo esgotado; 3 = ficheiros alterados numa revisão; 5 = sem resposta; 127 = não arrancou). Fim da saída:" >&2
  tail -n 15 "$REGISTO_PASTA/execucao.log" >&2 || true
  tail -n 15 "$REGISTO_PASTA/resposta.md" >&2 || true
  exit "$CODIGO"
fi

echo "agy_bridge: terminado. Resposta final: $REGISTO_PASTA/resposta.md"
