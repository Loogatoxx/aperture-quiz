

### Prompt 23 — 14 de dezembro de 2026

**Prompt:**

> tambem o coiso da temperatura diz que nao é compativel é normal ?

**Resposta (resumo):** É normal. A pergunta da temperatura («A água ferve a 100 °C ao nível do mar.») é a terceira ronda do nível «Fundamentos» e é do tipo `true_false` (verdadeiro ou falso), que o enunciado não descreve. Ele manda mostrar «Tipo não suportado nesta versão» nos tipos desconhecidos, e a equipa decidiu a 9 de dezembro seguir essa regra (decisão n.º 29). O servidor ainda só tem os níveis «Fundamentos» e «Sensores» (confirmado com um `GET /api/levels`). Suportar o verdadeiro ou falso seria pouco trabalho, porque tem a forma de uma escolha múltipla: ficou como pergunta à equipa.

**Modificações:** só o registo em `historico-ia/`.

**Objetivo:** Confirmar que a mensagem «Tipo não suportado» nesta ronda é o comportamento pedido e não um erro.
