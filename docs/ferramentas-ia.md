# Ferramentas de IA do projeto

Quem faz o quê, como se chama cada ferramenta e onde fica o registo. Estado verificado a 9 de dezembro de 2026 no Mac do Carlos.

## Papéis

| Ferramenta | Papel no projeto | Como se chama | Onde fica o registo |
|---|---|---|---|
| **Claude Code** (Claude Fable 5.2) | Dirige o projeto: decisões técnicas, código, integração, testes no telemóvel, documentação. | Sessões na aplicação Claude, abertas na pasta do projeto. | `historico-ia/conversas/` (transcrição integral) e históricos de prompts de cada elemento. |
| **Codex** (ChatGPT) | Revisão cruzada do código escrito pelo Claude; segunda opinião sobre capturas de ecrã; geração de imagens. | `./scripts/codex_bridge.sh` | `historico-ia/bridges/codex/` |
| **Antigravity** (modelos Gemini) | Geração de imagens; propostas de interface; revisão adversarial. | `./scripts/agy_bridge.sh` | `historico-ia/bridges/antigravity/` |
| **Audio Studio** (modelo Stable Audio, local) | Música de fundo e efeitos sonoros, gerados no próprio Mac. | Servidor MCP `audio-studio`, declarado no `.mcp.json` local. | `historico-ia/geracoes.md` |

Regra comum: **o revisor nunca é o produtor.** O que o Claude escreve é revisto pelo Codex ou pelo Antigravity; o que uma bridge produz é verificado pelo Claude, e em caso de dúvida pela outra bridge.

## Bridge do Codex

```
./scripts/codex_bridge.sh escrever <modelo> <esforço> <pedido.md> [imagem ...]
./scripts/codex_bridge.sh rever    <modelo> <esforço> <pedido.md> [imagem ...]
```

- `escrever`: o Codex só pode escrever em `rascunhos/` (a sandbox recusa o resto) e não tem rede.
- `rever`: sandbox só de leitura; a resposta fica no registo da chamada.
- As imagens opcionais são anexadas ao pedido (capturas de ecrã, referências).
- Modelo e esforço são obrigatórios. Modelos disponíveis: `codex debug models`. Uso previsto: `gpt-6.2-astra` com esforço `high` ou `xhigh` para revisão de código; `gpt-6.1-terra` para olhar para capturas; `gpt-6.2-sol` para tarefas correntes e imagens.
- Teste de 2026-12-09: imagem PNG de 512 × 512 com transparência gerada em 56 s com a ferramenta `image_gen` do Codex.

## Bridge do Antigravity

```
./scripts/agy_bridge.sh escrever <modelo> <pedido.md>
./scripts/agy_bridge.sh rever    <modelo> <pedido.md>
```

- `escrever`: trabalha em `rascunhos/` e pode ler `referencias/`.
- `rever`: lê o repositório, incluindo `rascunhos/`. O `agy` não tem um modo só de leitura garantido, por isso o script tira uma impressão digital dos ficheiros antes e depois e falha se alguma coisa tiver mudado. Enquanto uma revisão corre, não se mexe nos ficheiros do repositório.
- O `agy` não recebe anexos pela linha de comandos: para lhe mostrar uma imagem, escreve-se no pedido o caminho dela (por exemplo, em `rascunhos/`).
- O esforço faz parte do nome do modelo. Modelos disponíveis: `agy models`. Uso previsto: `gemini-4-neon-xhigh` para revisão e propostas de interface; `gemini-4-neon-high` ou `medium` para imagens.
- A quota vê-se com `agy usage`.
- Teste de 2026-12-09: imagem PNG de 512 × 512 com transparência gerada em cerca de um minuto pelo gerador de imagens do Antigravity.

O projeto de onde as bridges foram adaptadas usava o servidor MCP `agy-bridge` para o Antigravity. Aqui usa-se um script com os mesmos argumentos porque assim cada chamada fica registada sem depender de memória humana ou da IA, e o registo é um elemento de avaliação.

## O que cada chamada deixa registado

Enquanto a chamada corre, os ficheiros ficam numa pasta de trabalho que o Git ignora (`historico-ia/bridges/.em-curso/`). Quando termina, o script limpa-os — os termos reservados passam a «[omitido]» e os emails pessoais a «[email omitido]» — e só então os move para a pasta final:

```
historico-ia/bridges/<ferramenta>/<data-hora>_<modo>_<nome do pedido>/
├── pedido.md      texto exato enviado (preâmbulo de regras + pedido)
├── anexos.md      nomes das imagens anexadas, quando as há
├── resposta.md    resposta final do modelo
└── execucao.log   saída completa da ferramenta (só nesta máquina, fora do Git)
```

Cada chamada ganha também uma linha em `historico-ia/bridges/INDICE.md`, com o modelo, a duração e o resultado. Isto vale para as chamadas que falham, que esgotam o prazo ou que são interrompidas: nenhuma fica sem registo.

A saída completa não vai para o repositório porque inclui o conteúdo dos ficheiros que o modelo leu, e alguns desses ficheiros não são da equipa (o enunciado, por exemplo). É a mesma regra da transcrição das conversas: regista-se o que foi pedido e o que foi respondido, não o que as ferramentas devolveram pelo caminho.

A limpeza é feita por `scripts/_redigir.py`, que também serve a exportação das conversas e o script de commit. Precisa da lista local de termos reservados (`historico-ia/redigir.local.txt`, fora do Git); sem essa lista, as bridges não arrancam.

## Testes dos scripts

Os scripts têm testes automáticos, que não chamam nenhuma IA (usam ferramentas falsas e um repositório de ensaio numa pasta temporária):

```
./scripts/testes/testar_bridges_e_commit.sh
python3 scripts/testes/testar_exportador.py
python3 scripts/testes/testar_captura.py
python3 scripts/testes/testar_gerar_sons.py
```

Correm-se sempre que se mexe num script de `scripts/`. O terceiro testa o script de captura do protocolo contra o servidor de ensaio, lançado nessa altura numa porta livre desta máquina; o servidor do docente nunca é contactado pelos testes. Os scripts foram revistos pelo Codex; os registos dessas revisões estão em `historico-ia/bridges/codex/`.

## Audio Studio

Corre no Mac, sem conta nem custos. Ocupa vários gigabytes de memória enquanto os modelos estão carregados, por isso descarregam-se no fim de cada sessão de geração. **Até 9 de dezembro de 2026 não foi usado:** o modelo (5,9 GB) ainda não estava no disco e não havia espaço para o descarregar. Os sons da aplicação são, por agora, calculados por `scripts/gerar_sons.py` (ver `historico-ia/geracoes.md`). O servidor está declarado no `.mcp.json` da pasta do projeto, que é local e não vai para o Git; a aplicação Claude pede para o aprovar na primeira sessão.

## Outras ferramentas possíveis

- **ForgeGUI** (servidor MCP ligado à conta do Carlos): gera elementos de interface de jogo com um estilo coerente. Tem créditos limitados; só se usa com autorização expressa do Carlos.
- **Skills do Claude** úteis aqui: `design:design-critique`, `design:accessibility-review`, `design:ux-copy` e `design:design-system` para o design; `chaos-qa-engineer` para testes de esforço da interface; `code-review` para revisão de alterações.

## Limites

- As bridges nunca recebem segredos nem dados pessoais nos pedidos.
- O que as bridges produzem fica em `rascunhos/` (fora do Git) até ser verificado.
- Gerar uma imagem ou um som gasta quota das contas do Carlos: os pedidos devem ser precisos, e um asset só se repete quando há uma razão concreta.
