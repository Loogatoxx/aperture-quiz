MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Revisão: a religação espera que a aplicação esteja à vista

Projeto: cliente Android (Kotlin + Jetpack Compose) do jogo Quiz Arena. Lê o diff ainda por commitar com `git diff -- app/src/main app/src/test` (ficheiros `jogo/MotorJogo.kt`, `ui/JogoViewModel.kt`, `ui/AppJogo.kt` e o teste `jogo/MotorJogoTest.kt`).

## Contexto (medido hoje no telemóvel real, Honor com Android 16)

- Numa partida contra o servidor real, a aplicação foi para segundo plano. Seis segundos depois, o registo do Android mostra «Destroyed live tcp sockets for uids={<uid da aplicação>}»: o sistema corta a rede às aplicações em segundo plano. O servidor tirou o jogador da sala.
- A aplicação tem uma religação automática no redutor (`jogo/Redutor.kt`, `tentativaFalhada`): no máximo 5 tentativas, com esperas de 1, 2, 4, 8 e 8 s. Em segundo plano todas falham sem rede. Quando o jogador volta (45 s depois, no ensaio), encontra «A ligação à sala caiu e não foi possível voltar a entrar.», com o jogo ainda a decorrer.
- O enunciado só autoriza a permissão INTERNET: um serviço em primeiro plano não é opção.
- Regra do servidor: quem reentra com o mesmo nome é um jogador novo, com 0 pontos. A aplicação já avisa disso (`reentrou`).

## A alteração

- `MotorJogo` passa a ter `definirAVista(Boolean)`. O efeito `AgendarReligacao` espera a demora (`delay`) e depois espera que `aVista` seja `true` antes de pôr `HoraDeReligar` na fila. O redutor fica igual.
- `JogoViewModel.aplicacaoForaDeVista/aplicacaoAVista` (chamados em ON_STOP/ON_START, exceto em mudanças de configuração) avisam o motor.
- Dois testes novos no `MotorJogoTest`.

## O que pedimos

1. Erros de concorrência ou de ciclo de vida. Por exemplo: `CancelarPendentes` ou um novo `AgendarReligacao` com a corrotina suspensa em `first`; `encerrar` com uma religação à espera; o valor inicial `true` quando o processo é recriado em segundo plano; ON_START não chamado. Também: `aVista` lido fora da corrotina do motor.
2. Casos em que esta alteração piora o comportamento anterior. Por exemplo: o prazo de entrada (`AgendarPrazoDeEntrada`) de uma tentativa já começada que acaba em segundo plano; o lobby; o fim do jogo; uma ligação que cai já com a aplicação à vista.
3. Conformidade com estas regras do enunciado: «sem retentativas infinitas e sempre com um caminho de volta ao início»; a aplicação nunca fecha o WebSocket por iniciativa própria a meio de um jogo.
4. Se os testes novos testam mesmo o que dizem e se falta algum caso importante.

Responde em português de Portugal, com uma lista numerada de problemas concretos (ficheiro e linha, gravidade, correção proposta). Se não encontrares problemas num ponto, diz isso explicitamente. Não alteres ficheiros.
