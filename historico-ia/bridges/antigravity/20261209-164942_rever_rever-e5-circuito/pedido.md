MODO REVISÃO (Antigravity, chamado pelo Claude através de scripts/agy_bridge.sh).
Não alteras NADA: não cries, não edites e não apagues ficheiros. Lê primeiro AGENTS.md e depois só os ficheiros
indicados no pedido. Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um
cenário concreto de falha e a correção proposta. Só assinalas o que verificaste. Responde em português de Portugal.

# Revisão de código — etapa E5 (Circuito de Energia)

## Contexto

Aplicação Android nativa (Kotlin + Jetpack Compose), cliente de jogador do Quiz Arena. `docs/protocolo.md` descreve o servidor real (secção 8: o circuito; secção 11: regras para a aplicação), `CLAUDE.md` (secção 5, «Circuito de Energia») lista os requisitos do enunciado e `docs/decisoes.md` tem as decisões da equipa (as n.os 40 a 42 são desta etapa).

As etapas anteriores (rede, máquina de estados, ecrãs) já foram revistas e publicadas. A etapa E5 acrescenta o Circuito de Energia:

- **`jogo/circuito/Fisica.kt`** — movimento da esfera (contas puras): aceleração pela inclinação, atrito, zona morta, paredes.
- **`jogo/circuito/Percurso.kt`** — regras (contas puras): nós pela ordem, permanência contínua, meta.
- **`jogo/circuito/Inclinacao.kt`** — eixos do sensor para eixos do ecrã, suavização, leituras velhas.
- **`jogo/circuito/SimuladorDoCircuito.kt`** — o ciclo da simulação (cerca de 60 passos por segundo) e os eventos que entrega ao jogo: `Progresso` a 12,5 por segundo, `NosAtivados`, `MetaConcluida`.
- **`jogo/circuito/AcelerometroDoTelemovel.kt`** — o sensor verdadeiro (`SensorManager`).
- **`jogo/Redutor.kt`** — o evento `Progresso` (envio de `progress` com limite de ritmo e margem final); `Estados.kt` e `Eventos.kt` com os campos novos.
- **`ui/ecras/EcraCircuito.kt`** — a arena desenhada num `Canvas`; ligações em `ui/JogoViewModel.kt`, `ui/AppJogo.kt`, `ui/ecras/EcrasDeRonda.kt`, `MainActivity.kt`; textos em `res/values/strings.xml`.
- **Testes** em `app/src/test/java/pt/ipt/aperturequiz/jogo/circuito/` e em `jogo/RedutorTest.kt` (os dois testes de `progress`).

O circuito já foi jogado num telemóvel real contra o servidor de ensaio (três nós, meta, `circuit_result` único, 200 pontos) e o ritmo do `progress` foi medido no aparelho (12,3 por segundo; no máximo 13 em qualquer janela de um segundo). **Não alteres ficheiros.**

## O que procurar, por ordem de importância

**A. Regras do enunciado** (`CLAUDE.md`, secção 5). Para cada uma, diz se o código a cumpre e onde:

- controlo **só** por acelerómetro: nenhuma seta, joystick, toque ou gesto que mova a esfera;
- as leituras brutas do sensor nunca saem do telemóvel (confere tudo o que é enviado);
- coordenadas e raios normalizados (0.0 a 1.0, origem no canto superior esquerdo) convertidos proporcionalmente para o tamanho real do `Canvas`; arena quadrada; um nó conta quando o **centro** da esfera está dentro do círculo;
- nós pela ordem de `energy_points`; `hold_ms` contado no telemóvel e **contínuo** (sair do nó reinicia); depois do último nó, a meta também exige permanência;
- `progress` a 10–15 Hz com `round_idx`, `x`, `y`, `active` (lista ordenada dos `id` ativados) e `done`;
- `circuit_result` uma única vez, só ao concluir a meta, com `activated` inteiro, `completed = true` e `elapsed_ms`; se o tempo acabar antes, não se envia nada;
- `round_end` de circuito com `correct_option` vazio (as duas formas);
- `progress` deixa de ser enviado depois de `circuit_result`, depois de `round_end` e nos últimos 250 ms do tempo local.

**B. Erros na física e nas regras.** Em especial:

- `Fisica.kt`: a fórmula exata de `eixo` está certa (aceleração constante com atrito linear)? Há valores de entrada (NaN, infinito, `dt` enorme ou negativo) que deixem a esfera com coordenadas inválidas ou fora de 0..1? As paredes: a esfera pode ficar presa numa parede ou atravessá-la?
- `Percurso.kt`: há alguma sequência de posições que ative um nó fora de ordem, conclua a meta sem todos os nós, ative o mesmo nó duas vezes ou conte permanência não contínua? O que acontece com nós com `id` repetido, nós sobrepostos, meta sobreposta ao último nó, `permanenciaMs` muito pequeno (1 ms) ou circuito sem nós?
- `Inclinacao.kt`: os sinais dos eixos estão certos para um telemóvel em modo retrato (`values[0]` positivo quando o lado esquerdo desce; `values[1]` positivo quando o fundo desce)? A suavização e a regra das leituras velhas (300 ms) têm algum caso em que a esfera continue a acelerar sozinha?
- `SimuladorDoCircuito.kt`: concorrência entre `iniciar`/`parar` (chamados pela corrotina do motor) e o ciclo `simular`; o sensor pode ficar ligado depois de a ronda acabar ou de a aplicação fechar? Dois ciclos podem correr ao mesmo tempo? O ritmo do `Progresso` pode passar de 15 por segundo? A espera antes de `MetaConcluida` pode fazer perder a conclusão?
- `Redutor.kt` (`Evento.Progresso`, `MetaConcluida`): um `progress` pode sair depois de `circuit_result`, depois de `round_end`, de outra ronda, ou a meio de uma religação? `elapsed_ms` e `activated` estão sempre certos?

**C. Android.** `AcelerometroDoTelemovel`: registo e remoção do `SensorEventListener` (fugas, bateria, thread em que as leituras chegam), telemóvel sem acelerómetro, aplicação em segundo plano a meio de um circuito, recriação da atividade. O `Canvas`: recomposições a mais (o estado muda 60 vezes por segundo), alocações dentro do desenho, o que o leitor de ecrã lê, texto cortado com letra grande, a arena em ecrãs pequenos ou muito altos.

**D. Testes.** Que regras da área A não têm teste? O «piloto» de `SimuladorDoCircuitoTest` testa mesmo a simulação ou pode passar com uma simulação errada? Há testes frágeis (dependentes de constantes de afinação que a equipa vai mudar)?

**E. Qualidade.** Código morto, comentários que não correspondem ao código, complexidade a mais para dois estudantes lerem, e português que não seja de Portugal.

## Formato da resposta

Cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, um cenário concreto de falha e a correção proposta. Só o que verificaste no código. Para a área A, uma linha por regra: cumpre ou não cumpre, e onde. Termina com o resumo dos achados por gravidade.
