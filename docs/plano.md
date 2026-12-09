# Plano de trabalho

Etapas do projeto, pela ordem em que devem ser feitas. Cada etapa só fica marcada como feita depois de verificada (no telemóvel, quando houver algo para ver); a marcação entra no próprio commit que fecha a etapa. Quem pegar no projeto a meio começa por aqui: a primeira etapa por fazer é a próxima.

Datas de referência: partida completa a funcionar a **18 de dezembro de 2026**; entrega **antes do Natal**.

| Etapa | O que é | Feito quando | Estado |
|---|---|---|---|
| E0 | **Preparação.** Repositório, regras, bridges, registos de IA, decisões. | O repositório privado existe, as duas bridges geraram uma imagem de teste e a sessão de preparação está registada. | Feito (2026-12-09) |
| E1 | **Protocolo real.** Um script joga uma sessão de teste em cada nível publicado e grava todas as mensagens HTTP e WebSocket. | `docs/protocolo.md` descreve cada mensagem com um exemplo real e lista as diferenças face ao enunciado. | Feito (2026-12-09), com dois pontos à espera da equipa (ver as notas) |
| E2 | **Esqueleto Android.** Projeto Gradle na raiz, Kotlin + Compose, `minSdk` 26, ecrã na vertical, permissão de Internet, tráfego sem cifra só para o servidor. | A aplicação vazia compila num clone limpo e abre no Honor. | Feito (2026-12-09): compila num clone limpo do GitHub e abre no Honor; revisto pelo Antigravity |
| E3 | **Rede e modelos.** Modelos de dados tolerantes, cliente HTTP (níveis, criação e estado da sala, arranque, resultados finais), cliente WebSocket com Flows, tratamento de erros. | Testes unitários passam com as mensagens reais gravadas na E1. | Feito (2026-12-09): 69 testes unitários a passar; revisto pelo Antigravity (15 achados, todos tratados) |
| E4 | **Fluxo do jogo com escolha múltipla.** Máquina de estados e ecrãs simples: entrada, lobby, ronda, espera, resultado, pódio. Um tipo de ronda desconhecido mostra «Tipo não suportado nesta versão». | Uma partida só de escolha múltipla joga-se do início ao fim no telemóvel. | Feito (2026-12-09): partida jogada no Honor contra o servidor real e contra o servidor de ensaio (com quebras de rede provocadas); 172 testes unitários a passar; revisto pelo Antigravity (17 achados, todos tratados) |
| E5 | **Circuito de Energia.** Acelerómetro, movimento da esfera, nós por ordem, `hold_ms`, `progress` a 10–15 Hz, `circuit_result` único. | Uma partida com os dois tipos de ronda alternados joga-se do início ao fim; a pontuação coincide com a do servidor. | Feito no que não depende de mãos (2026-12-09): o circuito jogou-se no Honor contra o servidor de ensaio (três nós, meta, `circuit_result` único, 200 pontos) e o `progress` saiu a 12,3 por segundo; 209 testes unitários; revisto pelo Antigravity (15 achados, todos tratados). **Falta a equipa**: jogar o nível «Sensores» no servidor real, para conferir a pontuação, e dizer se a esfera está fácil de controlar (a sensibilidade afina-se em `jogo/circuito/Fisica.kt`) |
| E6 | **Direção artística.** Guia de estilo fechado, geração dos assets pelas bridges, dois temas, tipografia, textos da interface. | Todos os ecrãs têm o aspeto final nos temas claro e escuro, nos dois telemóveis. | Feito no que não depende do telemóvel (2026-12-09): as duas paletas com o contraste medido, tipografia e formas; as peças do circuito, os ícones, as ilustrações, os fundos e o ícone da aplicação são imagens geradas pelas bridges (lista em `docs/direcao-artistica.md`), pintadas com a cor do tema; todos os ecrãs têm pré-visualização nos dois temas (`Previsoes.kt`). Revista duas vezes pelo Codex (11 achados na primeira, 9 na verificação das correções; todos tratados: decisões n.os 45 e 47 a 50). Visto em imagens desenhadas a partir das pré-visualizações, não num telemóvel. **Falta, com um telemóvel ligado**: ver os dois temas, o ícone da aplicação e a abertura sem clarão no Honor e no Pocophone (o Honor deixou de estar ligado ao Mac a meio da etapa); ouvir as dicas do circuito com o TalkBack; confirmar que um aviso aparece por cima do teclado. Os dois ícones de som entram na E7 |
| E7 | **Som e música.** Efeitos e faixa de fundo gerados, botão de som, respeito pelo modo silencioso. | Os sons tocam nos momentos certos e calam-se quando devem. | Por fazer |
| E8 | **Robustez.** Sala inexistente, sala cheia, sessão terminada ou expirada, código de criação inválido, quebra de rede (com recuperação da classificação final por HTTP), mensagens `error`, texto do servidor com HTML mostrado como texto simples, saída limpa. Revisão cruzada do código e teste de esforço da interface. | Nenhum dos casos de erro bloqueia a aplicação; os achados das revisões estão corrigidos. | Por fazer |
| E9 | **Entrega.** README final, verificação dos cinco critérios de avaliação, clone limpo, registo de IA completo, procura de segredos em todos os ficheiros e em todo o histórico do Git, decisão sobre a visibilidade do repositório. | Lista de verificação da entrega toda cumprida. | Por fazer |

## Notas

- A E1 vem antes de qualquer código da aplicação porque o servidor real já mostrou diferenças face ao enunciado; modelar os dados a partir de mensagens reais evita refazer trabalho.
- A E4 e a E5 fazem-se com ecrãs simples de propósito: primeiro o jogo funciona, depois ganha o aspeto final na E6. Assim um problema de protocolo nunca fica escondido atrás de um problema de design.
- A geração dos assets da E6 pode arrancar em paralelo com a E3–E5, porque não depende do código.
- O Pocophone F1 do Afonso tem de ser ligado por USB pelo menos uma vez antes da E8, para testar no aparelho mais antigo.

## Pontos da E1 que estiveram à espera da equipa

Decididos pelo Carlos a 9 de dezembro de 2026 («faz o que recomendas por enquanto»): não se fazem pedidos inválidos ao servidor do docente e as rondas `true_false` ficam como tipo não suportado. As duas decisões podem ser revistas (`docs/decisoes.md`, n.os 28 e 29).

1. **Pedidos inválidos ao servidor do docente.** A E1 só gravou o comportamento de um cliente normal. Os casos de erro (código de criação errado, sala inexistente, nome repetido, resposta repetida) não foram provocados no servidor real; o cenário `sondas` do script de captura fá-lo, com um pedido de cada, mas só se corre com autorização expressa da equipa. Sem ela, a aplicação segue o enunciado nesses casos e é testada contra o servidor de ensaio (`docs/protocolo.md`, secção 10).
2. **Rondas `true_false`.** O nível «Fundamentos» tem uma. O enunciado não a descreve e manda mostrar «Tipo não suportado nesta versão» perante tipos desconhecidos; o servidor aceita respostas a essa ronda como a uma escolha múltipla. A equipa decide se a aplicação a trata como desconhecida (à letra do enunciado, e é o que faz por omissão) ou como escolha múltipla de duas opções.

## O que a E1 mudou nas etapas seguintes

- **E3:** os testes unitários usam as mensagens de `docs/capturas/`. Os modelos têm de aceitar o envelope sem `d`, `time_s` decimal e `correct_option` com cadeias vazias.
- **E3 e E8:** a classificação final pede-se a `.../results` e, se falhar (o servidor real respondia 500), a `GET /api/sessions/{code}`.
- **E4:** a ronda dura sempre `time_s`; `lobby` chega a meio do jogo e depois de ele acabar, já com os pontos de quem acertou; quem reentra não volta a receber `round_start` e regressa com 0 pontos; o pódio é ordenado na aplicação.
- **E5:** arena quadrada, com a esfera a começar no centro; permanência de `hold_ms` sem acréscimos; `progress` a 12,5 Hz, parado logo que chega `round_end` e um quarto de segundo antes de o tempo local acabar.
- **E8:** os casos de erro testam-se com `scripts/servidor_de_ensaio.py` (por `adb reverse`), não no servidor do docente. A ligação nunca se fecha por iniciativa da aplicação a meio de um jogo; se cair, religa-se um número limitado de vezes e mostra-se a pontuação que o servidor indicar.
