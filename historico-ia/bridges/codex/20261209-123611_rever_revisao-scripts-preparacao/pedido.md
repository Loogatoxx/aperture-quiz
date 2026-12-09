MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão dos scripts da preparação

Ficheiros a rever (lê-os por inteiro):

- `scripts/codex_bridge.sh`
- `scripts/agy_bridge.sh`
- `scripts/_registo_bridge.sh`
- `scripts/commit_equipa.sh`
- `scripts/exportar_conversa.py`
- `.gitignore`

Contexto: estes scripts são a base do método de trabalho. As duas bridges chamam outra IA e registam cada chamada em `historico-ia/bridges/`; `commit_equipa.sh` faz os commits com a autoria da equipa e bloqueia segredos; `exportar_conversa.py` transforma o ficheiro JSONL de uma sessão do Claude Code numa transcrição em Markdown. O registo de utilização de IA é um elemento de avaliação e o enunciado proíbe segredos no repositório. Os scripts correm em macOS (bash do sistema pode ser o 3.2; grep, sed e xargs são os da BSD).

Procura apenas problemas reais, por esta ordem de importância:

1. Formas de um segredo ou de um dado pessoal chegar a um ficheiro seguido pelo Git (incluindo falhas do `.gitignore` e do bloqueio no `commit_equipa.sh`).
2. Casos em que uma chamada a uma bridge falha, é interrompida ou esgota o prazo e o registo fica em falta, incompleto ou enganador.
3. Erros de bash: aspas, `set -euo pipefail`, arrays vazios em bash 3.2, códigos de saída engolidos, `trap` sobrepostos, diferenças entre ferramentas GNU e BSD.
4. Em `exportar_conversa.py`: casos em que um prompt ou uma resposta se perde, aparece fora de ordem ou em duplicado, ou em que entra conteúdo que devia ficar de fora (resultados de ferramentas, instruções internas, emails).
5. Comentários ou mensagens que digam uma coisa e o código faça outra.

Não proponhas funcionalidades novas nem alterações de estilo. Não reproduzas na resposta o conteúdo de `historico-ia/redigir.local.txt` nem o código de criação de salas que aparece no enunciado.
