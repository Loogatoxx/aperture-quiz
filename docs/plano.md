# Plano de trabalho

Etapas do projeto, pela ordem em que devem ser feitas. Cada etapa só fica marcada como feita depois de verificada (no telemóvel, quando houver algo para ver); a marcação entra no próprio commit que fecha a etapa. Quem pegar no projeto a meio começa por aqui: a primeira etapa por fazer é a próxima.

Datas de referência: partida completa a funcionar a **18 de dezembro de 2026**; entrega **antes do Natal**.

| Etapa | O que é | Feito quando | Estado |
|---|---|---|---|
| E0 | **Preparação.** Repositório, regras, bridges, registos de IA, decisões. | O repositório privado existe, as duas bridges geraram uma imagem de teste e a sessão de preparação está registada. | Feito (2026-12-09) |
| E1 | **Protocolo real.** Um script joga uma sessão de teste em cada nível publicado e grava todas as mensagens HTTP e WebSocket. | `docs/protocolo.md` descreve cada mensagem com um exemplo real e lista as diferenças face ao enunciado. | Por fazer |
| E2 | **Esqueleto Android.** Projeto Gradle na raiz, Kotlin + Compose, `minSdk` 26, ecrã na vertical, permissão de Internet, tráfego sem cifra só para o servidor. | A aplicação vazia compila num clone limpo e abre no Honor. | Por fazer |
| E3 | **Rede e modelos.** Modelos de dados tolerantes, cliente HTTP (níveis, criação e estado da sala, arranque, resultados finais), cliente WebSocket com Flows, tratamento de erros. | Testes unitários passam com as mensagens reais gravadas na E1. | Por fazer |
| E4 | **Fluxo do jogo com escolha múltipla.** Máquina de estados e ecrãs simples: entrada, lobby, ronda, espera, resultado, pódio. Um tipo de ronda desconhecido mostra «Tipo não suportado nesta versão». | Uma partida só de escolha múltipla joga-se do início ao fim no telemóvel. | Por fazer |
| E5 | **Circuito de Energia.** Acelerómetro, movimento da esfera, nós por ordem, `hold_ms`, `progress` a 10–15 Hz, `circuit_result` único. | Uma partida com os dois tipos de ronda alternados joga-se do início ao fim; a pontuação coincide com a do servidor. | Por fazer |
| E6 | **Direção artística.** Guia de estilo fechado, geração dos assets pelas bridges, dois temas, tipografia, textos da interface. | Todos os ecrãs têm o aspeto final nos temas claro e escuro, nos dois telemóveis. | Por fazer |
| E7 | **Som e música.** Efeitos e faixa de fundo gerados, botão de som, respeito pelo modo silencioso. | Os sons tocam nos momentos certos e calam-se quando devem. | Por fazer |
| E8 | **Robustez.** Sala inexistente, sala cheia, sessão terminada ou expirada, código de criação inválido, quebra de rede (com recuperação da classificação final por HTTP), mensagens `error`, texto do servidor com HTML mostrado como texto simples, saída limpa. Revisão cruzada do código e teste de esforço da interface. | Nenhum dos casos de erro bloqueia a aplicação; os achados das revisões estão corrigidos. | Por fazer |
| E9 | **Entrega.** README final, verificação dos cinco critérios de avaliação, clone limpo, registo de IA completo, procura de segredos em todos os ficheiros e em todo o histórico do Git, decisão sobre a visibilidade do repositório. | Lista de verificação da entrega toda cumprida. | Por fazer |

## Notas

- A E1 vem antes de qualquer código da aplicação porque o servidor real já mostrou diferenças face ao enunciado; modelar os dados a partir de mensagens reais evita refazer trabalho.
- A E4 e a E5 fazem-se com ecrãs simples de propósito: primeiro o jogo funciona, depois ganha o aspeto final na E6. Assim um problema de protocolo nunca fica escondido atrás de um problema de design.
- A geração dos assets da E6 pode arrancar em paralelo com a E3–E5, porque não depende do código.
- O Pocophone F1 do Afonso tem de ser ligado por USB pelo menos uma vez antes da E8, para testar no aparelho mais antigo.
