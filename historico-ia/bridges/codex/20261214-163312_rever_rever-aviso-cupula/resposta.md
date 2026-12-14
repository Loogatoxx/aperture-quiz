| Gravidade | Ponto | Ficheiro e linha | Correção proposta |
|---|---|---|---|
| Baixo | Após o sexto toque, se o jogador esperar 1,3 s e voltar a tocar, a contagem recomeça em 1, mas «Falta 1 toque» continua visível durante cerca de 0,2 s. Nesse momento já faltam seis. | [CupulaDoObservatorio.kt:106](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/ui/ecras/CupulaDoObservatorio.kt:106) | Acrescentar `else -> calar()` ao `when`, para limpar o aviso anterior quando começa uma nova sequência. |
| Baixo | O aviso desaparece ao fim de 1,5 s mesmo quando o jogador configurou no Android um prazo maior para ler mensagens temporárias. | [CupulaDoObservatorio.kt:219](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/ui/ecras/CupulaDoObservatorio.kt:219) | Usar `LocalAccessibilityManager.current` para obter o prazo recomendado para texto, com 1,5 s como valor base. Manter a remoção imediata ao abrir a cúpula. |

Do terceiro ao sexto toque, `toqueDoAviso` muda a cada toque e o `LaunchedEffect` reinicia o prazo. Se o jogador parar, o aviso desaparece. No sétimo toque, `faltam` passa a zero na mesma atualização que abre a cúpula.

A `Box` do aviso e os modificadores visíveis neste ficheiro não intercetam toques. A passagem dos toques até ao observatório e ao botão «Entrar na sala» depende também da implementação de `Moldura` e do modificador recebido. A região de anúncio está marcada como `Polite`. A leitura pelo TalkBack no Honor ficou por confirmar.

O estado usa `remember`. Se a composição que o guarda sair ao navegar, o regresso começa com a contagem a zero. Uma rotação que recrie a atividade também repõe o estado. O âmbito de navegação que guarda a cúpula não consta deste ficheiro.

**Resumo por gravidade** — Crítico 0 · Alto 0 · Médio 0 · Baixo 2.