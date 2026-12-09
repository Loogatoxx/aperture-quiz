MODO REVISÃO (Antigravity, chamado pelo Claude através de scripts/agy_bridge.sh).
Não alteras NADA: não cries, não edites e não apagues ficheiros. Lê primeiro AGENTS.md e depois só os ficheiros
indicados no pedido. Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um
cenário concreto de falha e a correção proposta. Só assinalas o que verificaste. Responde em português de Portugal.

# Revisão dos documentos da preparação face ao enunciado

Lê primeiro o enunciado do docente: `docs/enunciado/enunciado_v1.1.txt`.

Depois lê e compara com ele estes documentos, escritos pelo Claude:

- `README.md`
- `CLAUDE.md` (sobretudo a secção 5, «Requisitos do enunciado que não podem falhar»)
- `AGENTS.md`
- `docs/decisoes.md`
- `docs/plano.md`
- `docs/direcao-artistica.md`
- `docs/ferramentas-ia.md`
- `historico-ia/README.md`

Procura apenas problemas reais, por esta ordem de importância:

1. Requisitos do enunciado mal resumidos, contraditos ou em falta nos documentos (incluindo os elementos de entrega da secção 9.1 e os critérios da secção 9.2). Indica a secção do enunciado.
2. Incoerências entre documentos (uma decisão descrita de duas maneiras, um caminho ou nome de ficheiro que não existe).
3. Frases que dão como feito algo que ainda não está feito, ou que prometem algo que o enunciado não permite.
4. Erros de português de Portugal: gralhas, brasileirismos, frases pouco claras.
5. Qualquer segredo ou dado pessoal em ficheiros seguidos pelo Git.

Não proponhas funcionalidades novas nem alterações de estilo. Não reproduzas na resposta o código de criação de salas do anexo do enunciado (secção 10): refere-o apenas como «o código de criação».
