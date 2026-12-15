

### Prompt 29 — 14 de dezembro de 2026

**Prompt:**

> le dernier cercle a pas eu de animation et c'est allumer trop tot

**Tradução (PT):**

> O último círculo não teve animação e acende-se cedo demais.

**Resposta (resumo):** Duas causas. (1) A meta abria-se, em ouro, logo que passava a ser o alvo: agora fica fechada, em estanho, até o circuito estar concluído. (2) A animação não corria: depois da conclusão o simulador deixa de publicar quadros e a arena só se redesenhava a cada quadro, por isso ficava parada no primeiro instante. Agora um relógio redesenha a arena enquanto a meta se acende. A animação dos sóis foi generalizada para a meta (roda um sexto de volta, porque o diafragma tem seis lâminas, dura 950 ms e solta dois anéis). Revisão do Codex em duas rondas: uma conclusão recusada pelo servidor já não acende a meta; o relógio acompanha o desenho e tem um limite; sem imagens ou sem animações, não corre. Versão 0.2.2 publicada. Não verificado no telemóvel por Claude: exige jogar um circuito, inclinando o telemóvel.

**Modificações:** `ui/ecras/EcraCircuito.kt`, `app/build.gradle.kts` (0.2.2, código 5); `docs/decisoes.md` (n.º 63), `docs/direcao-artistica.md`; release `v0.2.2`; registos em `historico-ia/`.

**Objetivo:** A meta só se acende como recompensa do fim do circuito, com a mesma festa dos sóis.

### Prompt 30 — 15 de dezembro de 2026

**Prompt:**

> podes dizer onde no enunciado esta escrito de fazer a pergunta da agua nao suport

**Resposta (resumo):** A pergunta da água é uma ronda `true_false` (nível «Fundamentos»). O enunciado manda mostrar «Tipo não suportado nesta versão» perante tipos desconhecidos, na secção 8 («Sugestão de Ecrãs»), no ponto «Ecrã de Ronda». As secções 1 (objetivos) e 6 («Detalhe dos Tipos de Ronda a Implementar») só pedem `multiple_choice` e `energy_circuit`; `true_false` não aparece em lado nenhum. A decisão da equipa é a n.º 29 de `docs/decisoes.md`.

**Modificações:** Nenhuma no código; só este registo e a ficha da sessão.

**Objetivo:** Saber em que parte do enunciado se apoia a mensagem «Tipo não suportado», para a poder justificar.
