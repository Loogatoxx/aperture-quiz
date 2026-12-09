#!/usr/bin/env bash
# Funções partilhadas pelas duas bridges (Codex e Antigravity) para registar cada chamada.
# Não se executa sozinho: é carregado com `source` por codex_bridge.sh e agy_bridge.sh, que definem
# RAIZ antes.
#
# Ciclo de uma chamada:
#   1. registo_abrir     cria uma pasta de trabalho em historico-ia/bridges/.em-curso/ (fora do Git);
#                        é aí que a bridge escreve o pedido, a resposta e a saída da ferramenta;
#   2. registo_executar  chama a ferramenta com um prazo e reage de imediato a sinais;
#   3. registo_fechar    limpa os ficheiros (termos reservados e emails pessoais, scripts/_redigir.py),
#                        publica a pasta em historico-ia/bridges/<ferramenta>/ e acrescenta uma linha
#                        a historico-ia/bridges/INDICE.md.
#
# Assim, o que o Git consegue ver em historico-ia/bridges/ já está sempre limpo e completo. Se a
# bridge for interrompida a meio (erro, Ctrl+C, kill), registo_ao_sair fecha o registo na mesma, com
# o resultado «interrompido». Se a limpeza ou a publicação falharem, o registo fica retido em
# .em-curso/ e o índice di-lo.
#
# O registo abre-se imediatamente antes de o pedido ser enviado. Os erros anteriores (argumentos
# errados, ferramenta por instalar, modelo desconhecido) não chegam a nenhuma IA e por isso não
# geram registo.
#
# Ficheiros de cada chamada:
#   pedido.md     texto exato enviado ao modelo (preâmbulo + pedido)
#   anexos.md     nomes das imagens anexadas, quando as há
#   resposta.md   resposta final do modelo
#   execucao.log  saída completa da ferramenta; fica só nesta máquina (o .gitignore exclui-a)
#                 porque inclui o conteúdo dos ficheiros que o modelo leu

REGISTO_BASE="$RAIZ/historico-ia/bridges"
REGISTO_INDICE="$REGISTO_BASE/INDICE.md"
REGISTO_REDIGIR="$RAIZ/scripts/_redigir.py"
REGISTO_ABERTO=0 # 0 = fechado, 1 = aberto, 2 = a fechar
REGISTO_FILHO=""
REGISTO_TEMPORARIA=""
REGISTO_CAUSA="" # descrição do resultado, quando a bridge sabe mais do que o código de saída diz

# O perl serve de temporizador portátil (o macOS não traz `timeout`): arma um alarme e dá lugar ao
# comando. Se o comando não arrancar, sai com 127 em vez de fingir que correu bem.
REGISTO_TEMPORIZADOR='alarm shift; exec { $ARGV[0] } @ARGV; print STDERR "não foi possível iniciar $ARGV[0]: $!\n"; exit 127'

# Corre um comando com um prazo em segundos e espera por ele.
# Devolve o código do comando; 142 = prazo esgotado; 127 = não arrancou.
# Argumentos: <segundos> <comando> [argumentos...]
com_prazo() {
  perl -e "$REGISTO_TEMPORIZADOR" "$@"
}

# Diz se um valor serve de prazo: inteiro decimal positivo, sem zeros à esquerda (o Bash leria «08»
# como número octal inválido e «0» desligaria o alarme).
prazo_valido() {
  case "$1" in '' | 0* | *[!0-9]*) return 1 ;; esac
}

# Confirma que a lista local de termos reservados existe e tem conteúdo. Sem ela não há limpeza
# possível, por isso nenhuma chamada arranca.
registo_exigir_lista() {
  python3 "$REGISTO_REDIGIR" texto </dev/null >/dev/null
}

# Transforma um texto num nome seguro para uma pasta e para o índice: limpo como qualquer outro
# texto e reduzido a letras, algarismos, ponto, hífen e sublinhado. Limpa-se uma segunda vez depois
# da conversão, porque trocar um espaço por um hífen pode, por azar, formar um termo reservado.
registo_nome_seguro() {
  local nome
  nome="$(printf '%s' "$1" | python3 "$REGISTO_REDIGIR" texto | LC_ALL=C tr -c 'A-Za-z0-9._-' '-')" || return 1
  nome="$(printf '%s' "$nome" | python3 "$REGISTO_REDIGIR" texto | LC_ALL=C tr -c 'A-Za-z0-9._-' '-' | cut -c1-60)" || return 1
  printf '%s' "${nome:-pedido}"
}

# Arma o fecho de emergência. Chama-se uma vez, antes de registo_abrir.
registo_armar() {
  trap registo_ao_sair EXIT
  trap 'exit 130' INT
  trap 'exit 143' TERM
  trap 'exit 129' HUP
}

# Corre sempre que a bridge termina. Se a ferramenta ainda estiver a correr, pára-a e espera que
# deixe de escrever; se o registo ainda estiver aberto, fecha-o para que a chamada não fique sem
# linha no índice. Nada aqui dentro pode impedir a saída com o código original.
registo_ao_sair() {
  local codigo=$? espera=0
  set +e
  trap - EXIT
  trap '' INT TERM HUP
  if [ -n "$REGISTO_FILHO" ]; then
    kill "$REGISTO_FILHO" 2>/dev/null
    while kill -0 "$REGISTO_FILHO" 2>/dev/null && [ "$espera" -lt 50 ]; do
      sleep 0.1
      espera=$((espera + 1))
    done
    kill -KILL "$REGISTO_FILHO" 2>/dev/null
    wait "$REGISTO_FILHO" 2>/dev/null
    REGISTO_FILHO=""
  fi
  [ -z "$REGISTO_TEMPORARIA" ] || rm -rf "$REGISTO_TEMPORARIA"
  if [ "$REGISTO_ABERTO" -eq 1 ]; then
    [ "$codigo" -ne 0 ] || codigo=1
    registo_fechar "$codigo" "?"
  fi
  exit "$codigo"
}

# Abre o registo de uma chamada. Define REGISTO_PASTA (pasta de trabalho, fora do Git).
# Argumentos: <ferramenta> <modo> <ficheiro do pedido> <modelo> <esforço>
registo_abrir() {
  REGISTO_FERRAMENTA="$1"
  REGISTO_MODO="$2"
  REGISTO_MODELO="$4"
  REGISTO_ESFORCO="$5"
  REGISTO_INICIO="$(date +%s)"
  REGISTO_DATA="$(date '+%Y-%m-%d %H:%M')"
  REGISTO_CARIMBO="$(date +%Y%m%d-%H%M%S)"
  REGISTO_NOME="$(registo_nome_seguro "$(basename "$3" .md)")"
  mkdir -p "$REGISTO_BASE/.em-curso"
  REGISTO_PASTA="$(mktemp -d "$REGISTO_BASE/.em-curso/${REGISTO_CARIMBO}_${REGISTO_MODO}_${REGISTO_NOME}.XXXXXX")"
  REGISTO_ABERTO=1
}

# Corre a ferramenta de IA numa pasta, com prazo. A entrada e as saídas são as de quem chama.
# A ferramenta corre em segundo plano e o script espera com `wait`, que (ao contrário de um comando
# em primeiro plano) é interrompido logo que chega um sinal.
# Argumentos: <pasta> <segundos> <comando> [argumentos...]
registo_executar() {
  local pasta="$1" prazo="$2" codigo=0
  shift 2
  (
    cd "$pasta" || exit 126
    exec perl -e "$REGISTO_TEMPORIZADOR" "$prazo" "$@"
  ) &
  REGISTO_FILHO=$!
  wait "$REGISTO_FILHO" || codigo=$?
  REGISTO_FILHO=""
  return "$codigo"
}

# Acrescenta uma linha ao índice, com exclusão mútua. O cadeado é uma pasta (`mkdir` só tem êxito
# para um processo de cada vez) com o número do processo que a criou. Só quem cria o cadeado o
# remove; um cadeado deixado por um processo que já morreu é libertado.
# Argumentos: <linha>. Devolve 1 se a linha não ficou escrita.
registo_indice() {
  local cadeado="$REGISTO_INDICE.cadeado" tentativas=0 dono estado=0
  mkdir -p "$REGISTO_BASE" || return 1
  until mkdir "$cadeado" 2>/dev/null; do
    dono="$(cat "$cadeado/pid" 2>/dev/null || true)"
    if [ -n "$dono" ] && ! kill -0 "$dono" 2>/dev/null; then
      rm -rf "$cadeado" # o dono morreu sem o remover
      continue
    fi
    if [ -z "$dono" ] && [ -n "$(find "$cadeado" -maxdepth 0 -mmin +1 2>/dev/null)" ]; then
      rm -rf "$cadeado" # cadeado sem dono há mais de um minuto
      continue
    fi
    tentativas=$((tentativas + 1))
    if [ "$tentativas" -ge 300 ]; then
      echo "registo: o índice está bloqueado por outro processo há 30 s; a linha não foi escrita." >&2
      return 1
    fi
    sleep 0.1
  done
  echo "$$" >"$cadeado/pid"
  {
    if [ ! -s "$REGISTO_INDICE" ]; then
      echo "# Índice das chamadas às bridges"
      echo
      echo "Gerado automaticamente por \`scripts/codex_bridge.sh\` e \`scripts/agy_bridge.sh\`. Uma linha por chamada."
      echo
      echo "| Data | Ferramenta | Modo | Modelo | Esforço | Pedido | Duração | Tokens | Resultado | Registo |"
      echo "|---|---|---|---|---|---|---|---|---|---|"
    fi
    printf '%s\n' "$1"
  } >>"$REGISTO_INDICE" || estado=1
  rm -rf "$cadeado"
  return "$estado"
}

# Fecha o registo: limpa, publica e acrescenta a linha ao índice. Atualiza REGISTO_PASTA para a
# pasta final. Devolve 1 se o registo não ficou publicado por inteiro (pasta retida em .em-curso/
# ou linha do índice por escrever).
# Argumentos: <código de saída da chamada> <tokens ou ?>
registo_fechar() {
  [ "$REGISTO_ABERTO" -eq 1 ] || return 0
  REGISTO_ABERTO=2
  # O fecho não pode ficar a meio: a partir daqui os sinais esperam.
  trap '' INT TERM HUP
  local codigo="$1" tokens="${2:-?}" resultado ligacao base destino linha n=1 falhou=0
  local duracao=$(($(date +%s) - REGISTO_INICIO))
  case "$codigo" in
    0) resultado="concluído" ;;
    5) resultado="falhou (sem resposta)" ;;
    127) resultado="falhou (a ferramenta não arrancou)" ;;
    129 | 130 | 143) resultado="interrompido" ;;
    142) resultado="falhou (prazo esgotado)" ;;
    *) resultado="falhou (código $codigo)" ;;
  esac
  [ -z "$REGISTO_CAUSA" ] || resultado="$REGISTO_CAUSA"

  # Publicação: a pasta de trabalho, já limpa, passa a ser a pasta final numa só operação. Primeiro
  # reserva-se o nome com `mkdir` (falha se já existir: duas chamadas iguais no mesmo segundo ficam
  # com pastas diferentes, a segunda com o sufixo -2); depois o `rename` troca a pasta vazia pela
  # pasta de trabalho.
  base="$REGISTO_BASE/$REGISTO_FERRAMENTA/${REGISTO_CARIMBO}_${REGISTO_MODO}_${REGISTO_NOME}"
  destino="$base"
  if python3 "$REGISTO_REDIGIR" pasta "$REGISTO_PASTA" && mkdir -p "$REGISTO_BASE/$REGISTO_FERRAMENTA"; then
    while ! mkdir "$destino" 2>/dev/null; do
      n=$((n + 1))
      if [ "$n" -gt 99 ]; then
        falhou=1
        break
      fi
      destino="$base-$n"
    done
    if [ "$falhou" -eq 0 ]; then
      if perl -e 'rename($ARGV[0], $ARGV[1]) or exit 1' "$REGISTO_PASTA" "$destino"; then
        REGISTO_PASTA="$destino"
      else
        rmdir "$destino" 2>/dev/null || true
        falhou=1
      fi
    fi
  else
    falhou=1
  fi

  if [ "$falhou" -eq 0 ]; then
    ligacao="${REGISTO_PASTA#"$REGISTO_BASE/"}"
    ligacao="[$ligacao]($ligacao/)"
  else
    echo "registo: o registo desta chamada NÃO foi publicado; fica em bruto em $REGISTO_PASTA (fora do Git)." >&2
    resultado="$resultado; registo retido"
    ligacao="retido em \`.em-curso/\` (não publicado)"
  fi

  # A linha do índice também é limpa antes de ser escrita (o nome do modelo e o do pedido vêm de fora).
  linha="| $REGISTO_DATA | $REGISTO_FERRAMENTA | $REGISTO_MODO | \`$REGISTO_MODELO\` | $REGISTO_ESFORCO | $REGISTO_NOME | ${duracao} s | $tokens | $resultado | $ligacao |"
  if ! linha="$(printf '%s' "$linha" | python3 "$REGISTO_REDIGIR" texto)"; then
    # Sem limpeza possível, a linha leva só campos que não vêm de fora.
    linha="| $REGISTO_DATA | $REGISTO_FERRAMENTA | $REGISTO_MODO | ? | ? | ? | ${duracao} s | ? | registo retido (limpeza impossível) | ? |"
    falhou=1
  fi
  registo_indice "$linha" || falhou=1
  REGISTO_ABERTO=0
  return "$falhou"
}
