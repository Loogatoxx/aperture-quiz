MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão: o exportador passa a registar mensagens de outra sessão do Claude

Lê o diff ainda por commitar de `scripts/exportar_conversa.py` e `scripts/testes/testar_exportador.py` (`git diff -- scripts/`).

Contexto: hoje uma sessão do Claude (a sessão 01, que abriu esta) enviou a esta sessão uma mensagem que transmitia um pedido do Carlos. No registo bruto da sessão, essa mensagem é um registo `type: "user"`, `isMeta: true`, com `origin: {"kind": "peer", "from": ..., "name": ..., "body": ...}`; o `message.content` traz o mesmo texto embrulhado em «Another Claude session sent a message: <cross-session-message ...>». Até agora o exportador punha-a de parte, e a resposta do Claude aparecia na transcrição como se respondesse ao prompt anterior da equipa.

Alteração: um registo com `origin.kind == "peer"` passa a dar um bloco «Mensagem de outra sessão do Claude», com o nome da sessão e o corpo (`origin.body`, ou o texto se faltar), limpo dos termos reservados e dos emails. Não conta como prompt da equipa (a numeração dos prompts e as chaves `autores`/`traducoes` da ficha não mudam).

O que pedimos:
1. Erros: o corpo ou o nome podem deixar passar algo que devia ser limpo? O bloco pode partir a numeração, a contagem «Prompts da equipa» ou o bloco de resposta seguinte («### Resposta do Claude»)?
2. O teste novo cobre o essencial? Falta algum caso (corpo vazio, nome em falta, registo repetido)?
3. A frase que o bloco escreve é correta e clara para quem avalia o registo?

Responde em português de Portugal, numa lista curta com ficheiro e linha. Não alteres ficheiros.
