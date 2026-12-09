#!/usr/bin/env bash
# Ponte Claude -> Codex (ChatGPT), através de `codex exec` em modo não interativo.
#
# Uso:
#   ./scripts/codex_bridge.sh escrever <modelo> <esforço> <pedido.md> [imagem ...]
#   ./scripts/codex_bridge.sh rever    <modelo> <esforço> <pedido.md> [imagem ...]
#
# - escrever: o Codex trabalha APENAS dentro de `rascunhos/` (sandbox workspace-write com a raiz em
#             rascunhos/, sem rede). O Claude verifica o resultado e só depois o passa para o projeto.
# - rever:    o Codex lê o repositório inteiro mas não pode alterar nada (sandbox read-only).
# - imagens:  capturas de ecrã ou referências anexadas ao pedido (opcional).
#
# Porquê um script: uma única porta de entrada garante que as proteções (pasta, sandbox, modelo e
# esforço explícitos) são sempre aplicadas e que CADA chamada fica registada em
# `historico-ia/bridges/codex/`, porque o enunciado exige o registo integral das interações com IA.
# O registo (pedido, resposta e linha no índice) é feito por scripts/_registo_bridge.sh.
#
# Códigos de saída: 0 = concluído; 2 = erro de utilização (nada foi enviado); 4 = terminou mas o
# registo não foi publicado; 5 = terminou sem resposta; 127 = o Codex não arrancou; 142 = prazo
# esgotado; outros = código devolvido pelo Codex.
#
# Variáveis de ambiente: CODEX_BIN (binário a usar), CODEX_TIMEOUT (segundos; por omissão 1500).
set -euo pipefail

RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# shellcheck source=scripts/_registo_bridge.sh
source "$RAIZ/scripts/_registo_bridge.sh"

CODEX_BIN="${CODEX_BIN:-$(command -v codex || true)}"
[ -n "$CODEX_BIN" ] || CODEX_BIN="/Applications/ChatGPT.app/Contents/Resources/codex-cli/bin/codex"
PRAZO="${CODEX_TIMEOUT:-1500}"

MODO="${1:-}"
MODELO="${2:-}"
ESFORCO="${3:-}"
PEDIDO="${4:-}"
if [ "$#" -ge 4 ]; then shift 4; else shift "$#"; fi
IMAGENS=("$@")

erro() {
  echo "codex_bridge: $*" >&2
  exit 2
}

[ -x "$CODEX_BIN" ] || erro "binário do Codex não encontrado: $CODEX_BIN (a aplicação ChatGPT está instalada?)"
case "$MODO" in escrever | rever) ;; *) erro "modo esperado: escrever | rever" ;; esac
[ -n "$MODELO" ] || erro "modelo obrigatório (ex.: gpt-6.2-astra); nunca um modelo implícito"
case "$ESFORCO" in low | medium | high | xhigh | max | ultra) ;; *) erro "esforço esperado: low|medium|high|xhigh|max|ultra" ;; esac
[ -f "$PEDIDO" ] || erro "ficheiro de pedido não encontrado: $PEDIDO"
prazo_valido "$PRAZO" || erro "CODEX_TIMEOUT tem de ser um número inteiro positivo de segundos (sem zeros à esquerda)"
for imagem in "${IMAGENS[@]+"${IMAGENS[@]}"}"; do
  [ -f "$imagem" ] || erro "imagem não encontrada: $imagem"
done

# Sem a lista local de termos reservados não há como limpar o registo: nenhuma IA é chamada.
registo_exigir_lista || erro "a chamada não arrancou porque falta a lista de termos reservados"

# O modelo tem de existir no catálogo do Codex desta máquina (evita um erro de escrita silencioso).
# A consulta tem prazo próprio e o resultado é guardado numa variável: comparar dentro de um tubo
# com `grep -q` fecharia o tubo cedo e o `pipefail` veria aí uma falha.
CATALOGO="$(com_prazo 60 "$CODEX_BIN" debug models 2>/dev/null </dev/null)" ||
  erro "não foi possível obter a lista de modelos (\"$CODEX_BIN\" debug models)"
case "$CATALOGO" in
  *"\"slug\":\"$MODELO\""* | *"\"slug\": \"$MODELO\""*) ;;
  *) erro "modelo desconhecido: $MODELO (lista: \"$CODEX_BIN\" debug models)" ;;
esac

if [ "$MODO" = "escrever" ]; then
  mkdir -p "$RAIZ/rascunhos"
  PASTA_TRABALHO="$RAIZ/rascunhos"
  SANDBOX="workspace-write"
  PREAMBULO="MODO SUBCONTRATAÇÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Escreve APENAS nesta pasta (rascunhos/). Lê primeiro ../AGENTS.md e depois só os ficheiros indicados no pedido.
Não alteres nada fora de rascunhos/, não faças commits e não escrevas segredos em ficheiro nenhum.
Responde em português de Portugal. Termina com a lista dos ficheiros criados e o que falta ligar à mão."
else
  PASTA_TRABALHO="$RAIZ"
  SANDBOX="read-only"
  PREAMBULO="MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal."
fi

PROMPT="$PREAMBULO

$(cat "$PEDIDO")"

# O pedido segue como argumento da linha de comandos, que tem um tamanho máximo no sistema.
[ "${#PROMPT}" -le 300000 ] || erro "pedido demasiado grande (${#PROMPT} caracteres; máximo 300 000). Divide-o em vários."

registo_armar
registo_abrir "codex" "$MODO" "$PEDIDO" "$MODELO" "$ESFORCO"
printf '%s\n' "$PROMPT" >"$REGISTO_PASTA/pedido.md"
if [ "${#IMAGENS[@]}" -gt 0 ]; then
  {
    echo "# Imagens anexadas a este pedido"
    echo
    for imagem in "${IMAGENS[@]}"; do
      echo "- \`$(basename "$imagem")\`"
    done
  } >"$REGISTO_PASTA/anexos.md"
fi

echo "codex_bridge: $MODO | $MODELO | esforço $ESFORCO | sandbox $SANDBOX | pasta $PASTA_TRABALHO"
echo "codex_bridge: em curso em $REGISTO_PASTA"

ARGS=(exec)
for imagem in "${IMAGENS[@]+"${IMAGENS[@]}"}"; do
  ARGS+=(-i "$imagem")
done
ARGS+=(
  -m "$MODELO"
  -c "model_reasoning_effort=\"$ESFORCO\""
  -s "$SANDBOX"
  -C "$PASTA_TRABALHO"
  --ephemeral
  --color never
  -o "$REGISTO_PASTA/resposta.md"
  "$PROMPT"
)

# O `</dev/null` é indispensável: sem ele o `codex exec` fica à espera de texto na entrada padrão.
CODIGO=0
registo_executar "$RAIZ" "$PRAZO" "$CODEX_BIN" "${ARGS[@]}" \
  </dev/null >"$REGISTO_PASTA/execucao.log" 2>&1 || CODIGO=$?

# Um código 0 sem resposta escrita não é um sucesso.
if [ "$CODIGO" -eq 0 ] && ! grep -q '[^[:space:]]' "$REGISTO_PASTA/resposta.md" 2>/dev/null; then
  CODIGO=5
fi

TOKENS="$(grep -E -A1 '^tokens used' "$REGISTO_PASTA/execucao.log" | tail -n 1 | tr -cd '0-9' || true)"
PUBLICADO=0
registo_fechar "$CODIGO" "${TOKENS:-?}" || PUBLICADO=1

if [ "$PUBLICADO" -ne 0 ]; then
  # A pasta retida pode não estar limpa: não se mostra nada do que lá está.
  echo "codex_bridge: o registo desta chamada não foi publicado (código da ferramenta: $CODIGO). Resolve isso antes de fazer commit." >&2
  [ "$CODIGO" -ne 0 ] || CODIGO=4
  exit "$CODIGO"
fi
if [ "$CODIGO" -ne 0 ]; then
  echo "codex_bridge: FALHOU (código $CODIGO; 142 = prazo esgotado; 5 = sem resposta; 127 = não arrancou). Fim da saída:" >&2
  tail -n 15 "$REGISTO_PASTA/execucao.log" >&2 || true
  exit "$CODIGO"
fi

echo "codex_bridge: terminado. Resposta final: $REGISTO_PASTA/resposta.md"
