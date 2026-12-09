MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão de código — etapa E1 (captura do protocolo real)

## Contexto

A etapa E1 do plano (`docs/plano.md`) mede o comportamento real do servidor do docente antes de se escrever a aplicação Android. O Claude escreveu um script que joga sessões de teste com jogadores simulados e grava todas as mensagens, um servidor de ensaio local para testar esse script (e, mais tarde, a aplicação) e os testes dos dois. Alterou ainda o exportador das conversas, para registar corretamente uma sessão do Claude que foi aberta por outra sessão. Nada disto foi ainda revisto por outra ferramenta.

## Ficheiros a rever

1. `scripts/capturar_protocolo.py` (novo)
2. `scripts/servidor_de_ensaio.py` (novo)
3. `scripts/testes/testar_captura.py` (novo)
4. `scripts/exportar_conversa.py` e `scripts/testes/testar_exportador.py`: só a alteração desta etapa. Vê-a com `git diff HEAD -- scripts/exportar_conversa.py scripts/testes/testar_exportador.py`.

Documentos de apoio, só para consulta: `docs/protocolo.md` (o que o servidor real faz), `docs/capturas/*.json` (o que o script gravou), `CLAUDE.md` secções 3, 4 e 6, `historico-ia/README.md`.

Não revejas as bridges nem `commit_equipa.sh` e `_redigir.py`: já foram revistos.

## O que procurar, por ordem de importância

**A. Segredos.** O código de criação de salas chega ao script pela variável de ambiente `QUIZ_ARENA_CODIGO` e nunca pode ficar escrito. Procura qualquer caminho por onde possa ir parar a uma captura (condensada ou completa), ao terminal, a uma mensagem de erro ou exceção, ou ao nome de um ficheiro. Vê em particular `Gravador.limpar`, `pedir`, os `print` e o que acontece quando um pedido falha.

**B. Comportamento perante o servidor do docente.** O servidor é partilhado pela turma. Procura qualquer situação em que o script possa enviar rajadas, repetir pedidos sem limite, ficar preso num ciclo a enviar mensagens, ou deixar ligações abertas (incluindo quando um cenário é interrompido por exceção, por prazo ou por Ctrl+C). Confirma que o ritmo de `progress` fica sempre entre 10 e 15 Hz, mesmo quando o computador se atrasa.

**C. Cliente WebSocket** (`LigacaoWS`). Conformidade com a RFC 6455 no que o script usa: aperto de mão e validação de `Sec-WebSocket-Accept`, máscara nas tramas enviadas, comprimentos de 7, 16 e 64 bits, mensagens fragmentadas com tramas de controlo no meio, resposta a ping, fecho iniciado por qualquer dos lados, ligação cortada sem trama de fecho. Procura corridas entre a tarefa de leitura e quem envia, tarefas que fiquem por cancelar e exceções que possam escapar.

**D. Condensação e resumo** (`condensar`, `resumir`, `escrever`). A captura condensada não pode perder nenhuma mensagem que não seja repetitiva, e as linhas «omitidas» têm de dizer a verdade (quantas, até quando, a que ritmo). Procura casos-limite: sequências de dois jogadores intercaladas, sequências curtas, `progress` com `active` a mudar, capturas vazias.

**E. Servidor de ensaio.** Erros de lógica nas rondas e nas pontuações; estado partilhado entre salas; ligações ou tarefas que fiquem penduradas; entradas malformadas que o façam rebentar; diferenças face ao que `docs/protocolo.md` descreve do servidor real (onde o comportamento real não foi observado, o código diz «(suposição)» e isso é aceitável). Confirma que só escuta em 127.0.0.1.

**F. Exportador das conversas.** A alteração faz com que, numa sessão aberta por outra sessão, o primeiro texto sem proveniência humana seja exportado como «pedido de abertura» (prompt 1), com o autor indicado na ficha, sem contar como prompt da equipa. Procura: textos automáticos que possam passar por pedido de abertura; um pedido de abertura que possa ficar de fora; efeitos nas sessões normais; a contagem de prompts.

**G. Testes.** Testam mesmo o que o nome diz? Há verificações que passam sempre, ou que dependem de tempos e podem falhar numa máquina lenta? Que comportamentos importantes ficaram sem teste?

**H. Qualidade geral.** Código morto, nomes enganadores, comentários que não correspondem ao código, e português que não seja de Portugal.

## Formato da resposta

Cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, um cenário concreto de falha e a correção proposta. Só o que verificaste no código. Se uma destas áreas estiver bem, diz isso numa linha. Termina com o resumo dos achados por gravidade.
