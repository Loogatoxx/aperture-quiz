# AGENTS.md — regras para o Codex e o Antigravity no Aperture Quiz

Este ficheiro é lido pelo **Codex** e pelo **Antigravity** quando o Claude os chama através de `scripts/codex_bridge.sh` e `scripts/agy_bridge.sh`. O Claude dirige o projeto; vocês produzem ou reveem aquilo que o pedido indicar.

## O projeto em poucas linhas

Aplicação Android nativa (Kotlin + Jetpack Compose) que serve de cliente de jogador do Quiz Arena, um jogo de perguntas multijogador para a sala de aula. Tem dois tipos de ronda, que cada nível combina por qualquer ordem e em qualquer número: escolha múltipla e Circuito de Energia (uma esfera guiada pelo acelerómetro que ativa nós por ordem e para numa meta). O servidor é do docente e decide tudo; a aplicação envia o que o jogador faz e mostra o que o servidor devolve. Trabalho de grupo do TeSP TPSI (IPT), com entrega antes do Natal de 2026.

Documentos de referência: `docs/decisoes.md`, `docs/direcao-artistica.md`, a secção 5 de `CLAUDE.md` (requisitos do enunciado) e `docs/protocolo.md` (o que o servidor real faz, medido; quando não coincide com o enunciado, manda o servidor). As mensagens reais gravadas estão em `docs/capturas/`. O enunciado do docente está em `docs/enunciado/enunciado_v1.1.txt`, um ficheiro local que pode não existir no teu ambiente.

## Regras para todos os pedidos

1. **Português de Portugal** em respostas, comentários de código e textos visíveis.
2. **Modo `escrever`:** escreves apenas em `rascunhos/`. O Claude verifica e só depois passa o resultado para o projeto. Não fazes commits.
3. **Modo `rever`:** não alteras nada. Cada achado traz gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, um cenário concreto de falha e a correção proposta. Só assinalas o que verificaste; se não encontraste problemas, diz isso mesmo.
4. **Sem segredos:** nunca escrevas códigos de acesso, tokens ou palavras-passe em ficheiro nenhum.
5. **Resposta curta e direta**, a terminar com a lista dos ficheiros criados (modo `escrever`) ou com o resumo dos achados por gravidade (modo `rever`).
6. Cada chamada fica registada em `historico-ia/bridges/` e é entregue ao docente: escreve como quem sabe que vai ser lido.

## Regras para imagens e outros assets

- Tudo **original**. As imagens em `referencias/` mostram o ambiente pretendido (astronomia, cartas celestes, visor de câmara); não se copia nenhum elemento delas, nem personagens, ícones ou interfaces de jogos existentes.
- Segue `docs/direcao-artistica.md`: dois temas (carta celeste em papel e céu noturno), traço fino, paleta curta.
- Evita o aspeto típico de imagem gerada: gradientes roxos e néon, brilhos exagerados, texto dentro da imagem, detalhes sem função.
- Formato: PNG com transparência quando o elemento se sobrepõe a um fundo; sem texto nem marca de água; nome do ficheiro em minúsculas com `_` (ex.: `no_energia_ativo.png`). Indica sempre o tamanho real em píxeis.
- Não desenhes com código aquilo que foi pedido como imagem gerada; se a ferramenta de geração não estiver disponível, diz isso em vez de improvisar.

## Regras para revisão de código

A lista completa do que o enunciado exige está na secção 5 de `CLAUDE.md`. Verifica em particular o que é avaliado:

- só Kotlin e Jetpack Compose, sem WebView; ecrã bloqueado na vertical; rede fora da thread principal (corrotinas e Flows);
- JSON tolerante a campos desconhecidos e às formas reais de `docs/protocolo.md` (envelope sem `d`, `time_s` decimal, `correct_option` com cadeias vazias); tipos de mensagem desconhecidos ignorados; tipo de ronda desconhecido mostra «Tipo não suportado nesta versão»;
- código da sala na query string (`?code=`), nunca no caminho; `join` logo após abrir o socket; fecho voluntário com o código 1000; fecho 4004 tratado como sala inexistente;
- `answer` com o `id` da opção (o campo chama-se `answer`; nunca `option_id`, índice ou texto), enviado uma única vez, com os botões bloqueados de imediato;
- Circuito de Energia controlado só pelo acelerómetro (sem setas, joysticks ou toques de direção); leituras do sensor nunca enviadas;
- coordenadas e raios normalizados (de 0.0 a 1.0, origem no canto superior esquerdo) convertidos proporcionalmente para o tamanho real do `Canvas`;
- nós por ordem e `hold_ms` contínuo, contado no telemóvel; `progress` entre 10 e 15 Hz; `circuit_result` enviado uma única vez, só ao concluir a meta, com `activated` inteiro (nunca uma lista);
- eventos com `round_idx` de outra ronda descartados; pontuações nunca recalculadas localmente (só ordenadas por pontos para mostrar);
- texto vindo do servidor mostrado sempre como texto simples;
- mensagens `error` do servidor mostradas sem fechar o socket nem bloquear a interface (exceto as que chegam antes de `state`, como a de sala cheia, em que a entrada falhou e se volta ao início); erros com mensagens em português, caminho de volta ao início e sem retentativas infinitas;
- o WebSocket nunca é fechado por iniciativa da aplicação a meio de um jogo (quem reentra volta com 0 pontos); nenhuma pontuação vinda de `lobby` ou de `state` é mostrada durante uma ronda; `lobby` e `player_left` são ignorados depois de `game_over`;
- nenhuma permissão intrusiva e nenhum segredo no repositório.
