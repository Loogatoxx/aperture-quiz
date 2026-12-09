#!/usr/bin/env bash
# Testes das bridges (codex_bridge.sh, agy_bridge.sh, _registo_bridge.sh) e de commit_equipa.sh.
#
# Não chamam nenhuma IA nem gastam quota: o Codex e o Antigravity são substituídos por dois programas
# falsos, e tudo corre num repositório de ensaio criado numa pasta temporária, com uma lista de
# termos reservados inventada. O repositório verdadeiro não é tocado.
#
# Uso: ./scripts/testes/testar_bridges_e_commit.sh
# Termina com o código 0 se todos os casos passarem.
set -uo pipefail

ORIGEM="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
AQUI="$(mktemp -d)"
trap 'rm -rf "$AQUI"' EXIT
T="$AQUI/repo"
mkdir -p "$T/scripts" "$T/historico-ia" "$T/rascunhos/pedidos" "$T/docs"
cp "$ORIGEM"/scripts/*.sh "$ORIGEM"/scripts/*.py "$T/scripts/"
cp "$ORIGEM/.gitignore" "$T/.gitignore"
printf 'Regras de teste.\n' >"$T/AGENTS.md"
printf '# lista de teste\n\nSEGREDO-123\n"OUTRO"\n' >"$T/historico-ia/redigir.local.txt"
printf 'ficheiro seguido\n' >"$T/ficheiro-seguido.txt"
printf 'Pedido de teste.\n' >"$T/rascunhos/pedidos/pedido-teste.md"
cd "$T" && git init -q -b main . && git add -A && git -c user.name=t -c user.email=t@users.noreply.github.com commit -q -m "base"

# ---------- ferramentas falsas ----------
cat >"$AQUI/codex_falso" <<'EOF'
#!/usr/bin/env bash
if [ "${1:-}" = "debug" ]; then echo '{"models":[{"slug":"modelo-teste"}]}'; exit 0; fi
saida=""
while [ "$#" -gt 0 ]; do
  case "$1" in -o) saida="$2"; shift 2 ;; *) shift ;; esac
done
case "${STUB:-ok}" in
  ok) printf 'Resposta do stub.\n' >"$saida"; printf 'a trabalhar\ntokens used\n1 234\n'; exit 0 ;;
  falha) echo "erro simulado" >&2; exit 7 ;;
  sem-resposta) exit 0 ;;
  lento) sleep 20; printf 'tarde\n' >"$saida"; exit 0 ;;
  segredo) printf 'O modelo citou SEGREDO-123, "OUTRO", fulano@exemplo.pt e maria@açúcar.pt aqui.\n' >"$saida"; printf 'log com SEGREDO-123\n'; exit 0 ;;
  tres) echo "saio com 3" >&2; exit 3 ;;
  apaga-lista) mv "$STUB_RAIZ/historico-ia/redigir.local.txt" "$STUB_RAIZ/historico-ia/guardada.txt"; printf 'Resposta com SEGREDO-123.\n' >"$saida"; exit 0 ;;
esac
EOF
cat >"$AQUI/agy_falso" <<'EOF'
#!/usr/bin/env bash
if [ "${1:-}" = "models" ]; then printf 'modelo-agy\tdescrição\noutro-modelo\tx\n'; exit 0; fi
case "${STUB:-ok}" in
  ok) echo "Resposta do agy."; exit 0 ;;
  altera) echo "x" >>"$STUB_RAIZ/AGENTS.md"; echo "Alterei um ficheiro."; exit 0 ;;
  permissoes) chmod +x "$STUB_RAIZ/AGENTS.md"; echo "Mudei permissões."; exit 0 ;;
  novo) echo "novo" >"$STUB_RAIZ/novo-ficheiro.txt"; echo "Criei um ficheiro."; exit 0 ;;
  falha-e-altera) echo "y" >>"$STUB_RAIZ/AGENTS.md"; exit 9 ;;
  vazio) exit 0 ;;
esac
EOF
chmod +x "$AQUI/codex_falso" "$AQUI/agy_falso"
export CODEX_BIN="$AQUI/codex_falso" AGY_BIN="$AQUI/agy_falso" STUB_RAIZ="$T"

PASSOU=0
FALHOU=0
ok() { PASSOU=$((PASSOU + 1)); echo "  ok    $1"; }
nok() { FALHOU=$((FALHOU + 1)); echo "  FALHA $1"; }
verifica() { # <descrição> <comando de teste...>
  local d="$1"; shift
  if "$@" >/dev/null 2>&1; then ok "$d"; else nok "$d"; fi
}
codigo_e() { # <esperado> <obtido> <descrição>
  if [ "$1" = "$2" ]; then ok "$3 (código $2)"; else nok "$3 (esperado $1, obtido $2)"; fi
}
INDICE="$T/historico-ia/bridges/INDICE.md"
linhas_indice() { grep -c '^| 20' "$INDICE" 2>/dev/null || echo 0; }
ultima() { tail -n 1 "$INDICE"; }
P="rascunhos/pedidos/pedido-teste.md"

echo "== codex_bridge"
STUB=ok ./scripts/codex_bridge.sh rever modelo-teste high "$P" >/dev/null 2>&1; codigo_e 0 $? "chamada normal"
D="$(ls -d historico-ia/bridges/codex/*_rever_pedido-teste | tail -1)"
verifica "pasta final com pedido, resposta e saída" test -s "$D/pedido.md" -a -s "$D/resposta.md" -a -f "$D/execucao.log"
verifica "pasta de trabalho vazia no fim" test -z "$(ls -A historico-ia/bridges/.em-curso)"
verifica "índice: concluído com tokens 1234" bash -c "tail -n 1 '$INDICE' | grep -q '| 1234 | concluído |'"
verifica "execucao.log e .em-curso ignorados pelo Git" bash -c "git status --short --ignored | grep -q 'execucao.log' && ! git status --short | grep -q 'execucao.log'"

STUB=falha ./scripts/codex_bridge.sh rever modelo-teste high "$P" >/dev/null 2>&1; codigo_e 7 $? "ferramenta devolve erro"
verifica "índice: falhou (código 7)" bash -c "tail -n 1 '$INDICE' | grep -q 'falhou (código 7)'"

STUB=sem-resposta ./scripts/codex_bridge.sh rever modelo-teste high "$P" >/dev/null 2>&1; codigo_e 5 $? "código 0 sem resposta"
verifica "índice: sem resposta" bash -c "tail -n 1 '$INDICE' | grep -q 'falhou (sem resposta)'"

CODEX_TIMEOUT=2 STUB=lento ./scripts/codex_bridge.sh rever modelo-teste high "$P" >/dev/null 2>&1; codigo_e 142 $? "prazo esgotado"
verifica "índice: prazo esgotado" bash -c "tail -n 1 '$INDICE' | grep -q 'prazo esgotado'"

STUB=segredo ./scripts/codex_bridge.sh rever modelo-teste high "$P" >/dev/null 2>&1; codigo_e 0 $? "resposta com termos reservados"
D="$(ls -d historico-ia/bridges/codex/*_rever_pedido-teste* | tail -1)"
verifica "resposta limpa (termos e email)" bash -c "! grep -q -e 'SEGREDO-123' -e '\"OUTRO\"' -e 'fulano@' '$D/resposta.md' && grep -q '\[omitido\]' '$D/resposta.md' && grep -q '\[email omitido\]' '$D/resposta.md'"
verifica "saída completa também limpa" bash -c "! grep -q 'SEGREDO-123' '$D/execucao.log'"

ANTES="$(linhas_indice)"
STUB=ok ./scripts/codex_bridge.sh rever modelo-teste high "$P" >/dev/null 2>&1 &
STUB=ok ./scripts/codex_bridge.sh rever modelo-teste high "$P" >/dev/null 2>&1 &
STUB=ok ./scripts/codex_bridge.sh rever modelo-teste high "$P" >/dev/null 2>&1 &
wait
DEPOIS="$(linhas_indice)"
codigo_e 3 $((DEPOIS - ANTES)) "três chamadas iguais em paralelo: três linhas no índice"
verifica "três pastas distintas, nenhuma vazia" bash -c "for d in historico-ia/bridges/codex/*_rever_pedido-teste*; do test -s \"\$d/resposta.md\" || test -s \"\$d/pedido.md\" || exit 1; done"
verifica "cabeçalho do índice aparece uma só vez" bash -c "[ \"\$(grep -c '^# Índice' '$INDICE')\" = 1 ]"
verifica "cadeado do índice removido" test ! -e "$INDICE.cadeado"

ANTES="$(linhas_indice)"
STUB=lento ./scripts/codex_bridge.sh rever modelo-teste high "$P" >/dev/null 2>&1 &
PID=$!
sleep 2
kill -TERM "$PID"
wait "$PID"; codigo_e 143 $? "bridge interrompida com TERM"
verifica "índice: interrompido" bash -c "tail -n 1 '$INDICE' | grep -q '| interrompido |'"
codigo_e 1 $(($(linhas_indice) - ANTES)) "a chamada interrompida tem a sua linha"
verifica "pasta de trabalho vazia depois da interrupção" test -z "$(ls -A historico-ia/bridges/.em-curso)"

mv historico-ia/redigir.local.txt historico-ia/guardada.txt
ANTES="$(linhas_indice)"
STUB=ok ./scripts/codex_bridge.sh rever modelo-teste high "$P" >/dev/null 2>&1; codigo_e 2 $? "sem lista de termos a chamada não arranca"
codigo_e 0 $(($(linhas_indice) - ANTES)) "nada foi registado nem enviado"
mv historico-ia/guardada.txt historico-ia/redigir.local.txt

cp "$P" "rascunhos/pedidos/com espaços SEGREDO-123 e fulano@exemplo.pt.md"
STUB=ok ./scripts/codex_bridge.sh rever modelo-teste high "rascunhos/pedidos/com espaços SEGREDO-123 e fulano@exemplo.pt.md" >/dev/null 2>&1; codigo_e 0 $? "nome de pedido com espaços, termo e email"
verifica "nome da pasta e índice sem termo nem email" bash -c "! ls historico-ia/bridges/codex | grep -q -e 'SEGREDO' -e 'fulano' && ! grep -q -e 'SEGREDO-123' -e 'fulano@' '$INDICE'"

./scripts/codex_bridge.sh rever modelo-inexistente high "$P" >/dev/null 2>&1; codigo_e 2 $? "modelo desconhecido"
./scripts/codex_bridge.sh rever modelo-teste enorme "$P" >/dev/null 2>&1; codigo_e 2 $? "esforço inválido"
(RAIZ="$T"; source scripts/_registo_bridge.sh; com_prazo 5 /caminho/que/nao/existe >/dev/null 2>&1); codigo_e 127 $? "comando que não arranca devolve 127"

CODEX_TIMEOUT=0 ./scripts/codex_bridge.sh rever modelo-teste high "$P" >/dev/null 2>&1; codigo_e 2 $? "prazo 0 recusado"
CODEX_TIMEOUT=08 ./scripts/codex_bridge.sh rever modelo-teste high "$P" >/dev/null 2>&1; codigo_e 2 $? "prazo com zero à esquerda recusado"
verifica "a resposta limpa não tem o email com domínio acentuado" bash -c "! grep -r -q 'maria@' historico-ia/bridges/codex/*/resposta.md"

printf 'png falso' >rascunhos/captura-1.png
STUB=ok ./scripts/codex_bridge.sh rever modelo-teste high "$P" rascunhos/captura-1.png >/dev/null 2>&1; codigo_e 0 $? "chamada com imagem anexada"
D="$(ls -dt historico-ia/bridges/codex/*_rever_pedido-teste* | head -1)"
verifica "os anexos ficam registados" grep -q 'captura-1.png' "$D/anexos.md"

STUB=tres ./scripts/codex_bridge.sh rever modelo-teste high "$P" >/dev/null 2>&1; codigo_e 3 $? "Codex devolve 3"
verifica "o código 3 do Codex não é descrito como alteração de ficheiros" bash -c "tail -n 1 '$INDICE' | grep -q 'falhou (código 3)'"

cp "$P" "rascunhos/pedidos/SEGREDO 123.md"
STUB=ok ./scripts/codex_bridge.sh rever modelo-teste high "rascunhos/pedidos/SEGREDO 123.md" >/dev/null 2>&1; codigo_e 0 $? "nome que só forma um termo depois da conversão"
verifica "nem a pasta nem o índice ficam com o termo formado" bash -c "! ls historico-ia/bridges/codex | grep -q 'SEGREDO-123' && ! grep -q 'SEGREDO-123' '$INDICE'"

mkdir "$INDICE.cadeado" && echo 999999 >"$INDICE.cadeado/pid"
STUB=ok ./scripts/codex_bridge.sh rever modelo-teste high "$P" >/dev/null 2>&1; codigo_e 0 $? "cadeado deixado por um processo morto é libertado"
verifica "o cadeado não fica para trás" test ! -e "$INDICE.cadeado"
mkdir "$INDICE.cadeado" && touch -t 202001010000 "$INDICE.cadeado"
STUB=ok ./scripts/codex_bridge.sh rever modelo-teste high "$P" >/dev/null 2>&1; codigo_e 0 $? "cadeado antigo sem dono é libertado"

ANTES="$(linhas_indice)"
SAIDA="$(STUB=apaga-lista ./scripts/codex_bridge.sh rever modelo-teste high "$P" 2>&1)"; codigo_e 4 $? "limpeza impossível: registo retido"
mv historico-ia/guardada.txt historico-ia/redigir.local.txt
verifica "a pasta em bruto fica em .em-curso e não é publicada" bash -c "[ -n \"\$(ls -A historico-ia/bridges/.em-curso)\" ]"
verifica "o índice regista a retenção" bash -c "tail -n 1 '$INDICE' | grep -q 'registo retido'"
verifica "nada do conteúdo em bruto é mostrado" bash -c "! printf '%s' \"\$1\" | grep -q 'SEGREDO-123'" _ "$SAIDA"
rm -rf historico-ia/bridges/.em-curso/*

echo "== agy_bridge"
STUB=ok ./scripts/agy_bridge.sh rever modelo-agy "$P" >/dev/null 2>&1; codigo_e 0 $? "revisão normal"
STUB=ok ./scripts/agy_bridge.sh escrever modelo-agy "$P" >/dev/null 2>&1; codigo_e 0 $? "escrita normal"
STUB=altera ./scripts/agy_bridge.sh rever modelo-agy "$P" >/dev/null 2>&1; codigo_e 3 $? "revisão que altera um ficheiro"
verifica "índice: ficheiros alterados durante uma revisão" bash -c "tail -n 1 '$INDICE' | grep -q 'ficheiros alterados durante uma revisão'"
git checkout -q AGENTS.md
STUB=permissoes ./scripts/agy_bridge.sh rever modelo-agy "$P" >/dev/null 2>&1; codigo_e 3 $? "revisão que só muda permissões"
chmod -x AGENTS.md
STUB=novo ./scripts/agy_bridge.sh rever modelo-agy "$P" >/dev/null 2>&1; codigo_e 3 $? "revisão que cria um ficheiro novo"
rm -f novo-ficheiro.txt
STUB=falha-e-altera ./scripts/agy_bridge.sh rever modelo-agy "$P" >/dev/null 2>&1; codigo_e 3 $? "revisão que falha e altera"
git checkout -q AGENTS.md
STUB=vazio ./scripts/agy_bridge.sh rever modelo-agy "$P" >/dev/null 2>&1; codigo_e 5 $? "resposta vazia"
rm ficheiro-seguido.txt
STUB=ok ./scripts/agy_bridge.sh rever modelo-agy "$P" >/dev/null 2>&1; codigo_e 0 $? "ficheiro seguido já apagado na pasta não faz falhar"
git checkout -q ficheiro-seguido.txt
./scripts/agy_bridge.sh rever modelo-que-nao-existe "$P" >/dev/null 2>&1; codigo_e 2 $? "modelo desconhecido"
verifica "nenhuma pasta temporária esquecida em .em-curso" test -z "$(ls -A historico-ia/bridges/.em-curso)"

echo "== commit_equipa"
git add -A >/dev/null 2>&1 && git -c user.name=t -c user.email=t@users.noreply.github.com commit -q -m "registos de teste" >/dev/null 2>&1
./scripts/commit_equipa.sh carlos "docs: nada" >/dev/null 2>&1; codigo_e 2 $? "nada preparado"
mkdir -p app
for f in app/local.properties build.apk notas.local.md sessao.jsonl .mcp.json; do echo x >"$f"; git add -f "$f"; done
SAIDA="$(./scripts/commit_equipa.sh carlos "chore: proibidos" 2>&1)"; codigo_e 2 $? "ficheiros proibidos preparados"
verifica "a mensagem lista os cinco ficheiros" bash -c "[ \"\$(printf '%s\n' \"\$1\" | grep -c -e local.properties -e build.apk -e notas.local.md -e sessao.jsonl -e .mcp.json)\" = 5 ]" _ "$SAIDA"
git reset -q && rm -rf app build.apk notas.local.md sessao.jsonl .mcp.json

printf 'linha normal\n+SEGREDO-123 numa linha que começa por mais\n' >docs/nota.md; git add docs/nota.md
./scripts/commit_equipa.sh carlos "docs: nota" >/dev/null 2>&1; codigo_e 2 $? "termo numa linha começada por +"
git reset -q && rm -f docs/nota.md

printf 'abc\0def SEGREDO-123 \0\1\2' >dados.bin; git add dados.bin
./scripts/commit_equipa.sh carlos "chore: binário" >/dev/null 2>&1; codigo_e 2 $? "termo dentro de um ficheiro binário"
git reset -q && rm -f dados.bin

echo "texto limpo" >docs/limpo.md; git add docs/limpo.md
./scripts/commit_equipa.sh carlos "docs: fala de SEGREDO-123" >/dev/null 2>&1; codigo_e 2 $? "termo no título do commit"
./scripts/commit_equipa.sh carlos "docs: limpo" "corpo com \"OUTRO\" dentro" >/dev/null 2>&1; codigo_e 2 $? "termo no corpo do commit"

echo "contacto: fulano.tal@exemplo.pt" >docs/contacto.md; git add docs/contacto.md
./scripts/commit_equipa.sh carlos "docs: contacto" >/dev/null 2>&1; codigo_e 2 $? "email pessoal na documentação"
git reset -q docs/contacto.md && rm -f docs/contacto.md
mkdir -p app && echo "Copyright (c) Autora <autora@fundicao.org>" >app/LICENCA-fonte.txt && git add app/LICENCA-fonte.txt

mv historico-ia/redigir.local.txt historico-ia/guardada.txt
./scripts/commit_equipa.sh carlos "docs: sem lista" >/dev/null 2>&1; codigo_e 2 $? "sem lista de termos não há commit"
mv historico-ia/guardada.txt historico-ia/redigir.local.txt

git config user.name "Nome Local" && git config user.email "pessoal@maquina.local"
./scripts/commit_equipa.sh afonso "docs: commit limpo" "Corpo de teste." >/dev/null 2>&1; codigo_e 0 $? "commit limpo (com licença de terceiros com email)"
verifica "autor = Afonso com endereço noreply" bash -c "git log -1 --format='%an <%ae>' | grep -q -x 'Afonso Trindade <279673620+Afonso4538@users.noreply.github.com>'"
verifica "committer = mesma identidade (não a da máquina)" bash -c "git log -1 --format='%cn <%ce>' | grep -q -x 'Afonso Trindade <279673620+Afonso4538@users.noreply.github.com>'"
verifica "coautor Carlos e coautor IA no rodapé" bash -c "git log -1 --format=%B | grep -q '^Co-authored-by: Carlos Gameiro <279675221+Loogatoxx@users.noreply.github.com>' && git log -1 --format=%B | grep -q '^Co-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>'"
verifica "título e corpo preservados" bash -c "git log -1 --format=%s | grep -q -x 'docs: commit limpo' && git log -1 --format=%b | grep -q '^Corpo de teste.'"

echo x >velho.local.md && git add -f velho.local.md && git commit -q -m "à força" >/dev/null 2>&1
git rm -q velho.local.md
./scripts/commit_equipa.sh carlos "chore: retira ficheiro local" >/dev/null 2>&1; codigo_e 0 $? "retirar do Git um ficheiro proibido é permitido"
COAUTOR_IA="" ./scripts/commit_equipa.sh carlos "x" >/dev/null 2>&1; codigo_e 2 $? "nada preparado depois do commit"
./scripts/commit_equipa.sh joana "docs: x" >/dev/null 2>&1; codigo_e 2 $? "pessoa desconhecida"

echo "== commit_equipa (casos novos)"
echo ok >"notas SEGREDO-123.txt"; git add "notas SEGREDO-123.txt"
./scripts/commit_equipa.sh carlos "chore: nome" >/dev/null 2>&1; codigo_e 2 $? "termo no nome de um ficheiro"
git reset -q && rm -f "notas SEGREDO-123.txt"

ln -s "/tmp/SEGREDO-123/alvo" atalho; git add atalho
./scripts/commit_equipa.sh carlos "chore: ligação" >/dev/null 2>&1; codigo_e 2 $? "termo no destino de uma ligação simbólica"
git reset -q && rm -f atalho

echo limpo >docs/outro.md; git add docs/outro.md
COAUTOR_IA="Modelo SEGREDO-123 <noreply@anthropic.com>" ./scripts/commit_equipa.sh carlos "docs: outro" >/dev/null 2>&1; codigo_e 2 $? "termo na linha de coautoria da IA"

mkdir -p app/src/rascunhos && echo x >app/src/rascunhos/y.txt && echo x >classes.dex && git add -f app/src/rascunhos/y.txt classes.dex
SAIDA="$(./scripts/commit_equipa.sh carlos "chore: forçados" 2>&1)"; codigo_e 2 $? "ficheiros ignorados adicionados à força"
verifica "a mensagem lista os dois" bash -c "printf '%s' \"\$1\" | grep -q 'classes.dex' && printf '%s' \"\$1\" | grep -q 'app/src/rascunhos/y.txt'" _ "$SAIDA"
git reset -q && rm -rf app/src classes.dex

printf '# lista com CRLF\r\nSEGREDO-123\r\n"OUTRO"\r\n' >historico-ia/redigir.local.txt
mkdir -p app && echo "valor = SEGREDO-123" >app/config.txt && git add app/config.txt
./scripts/commit_equipa.sh carlos "chore: config" >/dev/null 2>&1; codigo_e 2 $? "lista de termos com fins de linha CRLF"
git reset -q && rm -f app/config.txt
printf '# lista de teste\n\nSEGREDO-123\n"OUTRO"\n' >historico-ia/redigir.local.txt

# Corrida: um gancho que mexe na área de preparação a meio do commit.
echo limpo >docs/corrida.md; git add docs/corrida.md
mkdir -p .git/hooks && printf '#!/bin/sh\necho intruso >intruso.txt\ngit add intruso.txt\n' >.git/hooks/pre-commit && chmod +x .git/hooks/pre-commit
CABECA="$(git rev-parse HEAD)"
./scripts/commit_equipa.sh carlos "docs: corrida" >/dev/null 2>&1; codigo_e 2 $? "área de preparação alterada a meio"
verifica "o commit foi desfeito" bash -c "[ \"\$(git rev-parse HEAD)\" = '$CABECA' ]"
rm -f .git/hooks/pre-commit; git reset -q; rm -f intruso.txt docs/corrida.md docs/outro.md

# Primeiro commit de um repositório novo.
NOVO="$AQUI/repo-novo"; rm -rf "$NOVO"; mkdir -p "$NOVO/scripts" "$NOVO/historico-ia"
cp "$T"/scripts/* "$NOVO/scripts/"; cp "$T/.gitignore" "$NOVO/"; cp "$T/historico-ia/redigir.local.txt" "$NOVO/historico-ia/"
(cd "$NOVO" && git init -q -b main . && echo "# Projeto" >README.md && git add -A && ./scripts/commit_equipa.sh carlos "docs: primeiro commit" >/dev/null 2>&1); codigo_e 0 $? "primeiro commit de um repositório vazio"
verifica "a lista de termos não entrou no primeiro commit" bash -c "cd '$NOVO' && ! git ls-files | grep -q 'redigir.local.txt' && [ \"\$(git rev-list --count HEAD)\" = 1 ]"
cd "$T"

echo
echo "RESULTADO: $PASSOU passaram, $FALHOU falharam"
[ "$FALHOU" -eq 0 ]
