

### Prompt 25 — 14 de dezembro de 2026

**Prompt:**

> le criar sala reste encore bug c'est normal ?

**Tradução (PT):**

> O «Criar sala» continua com um erro, é normal?

**Resposta (resumo):** Não era normal: era um erro introduzido nessa tarde (commit `81cd9e7`). Ao pôr o aviso «As salas criadas aqui são de teste.» na mesma linha que «Nível», o cabeçalho esticava-se à largura toda e deixava o aviso com zero de largura: uma letra por linha, e o ecrã a deslocar muito. Corrigido (o cabeçalho ocupa só a largura da palavra, o aviso fica com o resto) e verificado no telemóvel: o modo «Criar sala» cabe agora num só ecrã. A revisão estática do Codex e a estimativa de alturas não o tinham apanhado; só a captura do telemóvel o mostrou. O Codex reviu a correção sem achados e não há outro sítio com o mesmo padrão.

**Modificações:** `ui/ecras/EcraInicial.kt`; registos em `historico-ia/`.

**Objetivo:** Repor o ecrã de criar sala, que ficara ilegível.
