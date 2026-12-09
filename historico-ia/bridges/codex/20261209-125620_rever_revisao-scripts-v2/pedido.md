MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Segunda revisão dos scripts (depois das correções)

Ficheiros a rever (lê-os por inteiro):

- `scripts/_redigir.py` (novo)
- `scripts/_registo_bridge.sh`
- `scripts/codex_bridge.sh`
- `scripts/agy_bridge.sh`
- `scripts/commit_equipa.sh`
- `scripts/exportar_conversa.py`
- `.gitignore`

Contexto: a tua primeira revisão está em `historico-ia/bridges/codex/20261209-123611_rever_revisao-scripts-preparacao/resposta.md` e encontrou 15 problemas. Os scripts foram reescritos para os corrigir. Em resumo:

- a limpeza de termos reservados e de emails pessoais passou para um módulo único (`_redigir.py`), usado pelas bridges, pelo commit e pela exportação; a lista local de termos passou a ser obrigatória nos três;
- cada chamada a uma bridge escreve numa pasta de trabalho ignorada pelo Git (`historico-ia/bridges/.em-curso/`) e só é publicada depois de limpa; há fecho de emergência por `trap`, cadeado no índice, pastas finais exclusivas, prazo na consulta dos modelos, código 127 quando a ferramenta não arranca e código 5 quando não há resposta;
- a verificação «a revisão não alterou nada» do Antigravity passou a ser uma impressão digital que trata ficheiros ausentes e permissões;
- o commit procura os termos em todo o índice (binários incluídos) e na mensagem, bloqueia mais caminhos, lê nomes separados por NUL, ignora eliminações e fixa também a identidade do «committer»;
- a exportação ignora os resumos de compactação, elimina registos repetidos, avisa de linhas ilegíveis, aceita respostas em texto simples, regista anexos, respostas da equipa a perguntas da aplicação, comandos locais, interrupções e o texto visível dos widgets, e faz uma passagem final de limpeza ao documento inteiro.

Os scripts foram testados com ferramentas falsas (57 casos: sucesso, erro, sem resposta, prazo, interrupção com TERM, três chamadas iguais em paralelo, termos na resposta e no nome do pedido, revisão que altera ficheiros ou permissões, ficheiros proibidos, termo em linha começada por `+`, termo em binário, termo na mensagem, email na documentação, identidade do commit). Correm em macOS (o `bash` do sistema é o 3.2; `grep`, `sed`, `tr` e `mktemp` são os da BSD).

Pede-se, por esta ordem:

1. Para cada um dos 15 achados da primeira revisão, uma linha a dizer se ficou resolvido, parcialmente resolvido ou por resolver.
2. Problemas novos introduzidos pela reescrita, pela mesma ordem de importância da primeira revisão: segredos e dados pessoais; registo em falta, incompleto ou enganador; erros de bash; fidelidade da transcrição; comentários que dizem uma coisa e o código faz outra.
3. Em particular, confirma:
   - em `_registo_bridge.sh`, se algum caminho (erro com `set -e`, sinal durante o `wait`, falha da limpeza) deixa o registo aberto, o fecha duas vezes ou perde o código de saída;
   - em `commit_equipa.sh`, se ainda há alguma forma de um termo reservado ou de um ficheiro proibido entrar num commit feito pelo script;
   - em `exportar_conversa.py`, se as regras que decidem o que é um prompt da equipa (campos `origin`, `isMeta`, `isCompactSummary`, marcas automáticas, resultados de ferramentas) podem esconder um prompt verdadeiro ou publicar como prompt um texto automático.

Não proponhas funcionalidades novas nem alterações de estilo. Não reproduzas na resposta o conteúdo de `historico-ia/redigir.local.txt` nem o código de criação de salas que aparece no enunciado.
