# Registo de utilização de IA

Este trabalho é feito com assistência de inteligência artificial, de forma declarada. Esta pasta guarda o registo integral dessa utilização, como pede o enunciado: todos os prompts, interações e conversas de cada elemento do grupo, ao longo de todo o projeto.

## Como a equipa trabalha com a IA

O Claude (Claude Code) dirige o projeto: faz perguntas à equipa, toma as decisões técnicas, escreve o código e a documentação. O Carlos e o Afonso respondem às perguntas, decidem o que é de gosto ou de prioridade e validam o resultado. Para tarefas específicas o Claude chama outras duas ferramentas, o Codex e o Antigravity, através de scripts que registam cada chamada. O detalhe de quem faz o quê está em [`docs/ferramentas-ia.md`](../docs/ferramentas-ia.md).

O Carlos escreve os prompts em francês, por ser mais rápido para ele. Cada prompt fica guardado tal como foi escrito, com a tradução em português logo a seguir.

## O que há nesta pasta

| Pasta ou ficheiro | Conteúdo | Como é produzido |
|---|---|---|
| [`carlos/historico_prompts.md`](carlos/historico_prompts.md) | Cada prompt escrito pelo Carlos, com o resumo da resposta, as modificações feitas e o objetivo. | Escrito pelo Claude a seguir a cada pedido. |
| [`carlos/diario.md`](carlos/diario.md) | Diário de bordo do Carlos: o que foi feito em cada dia, decisões, problemas e próximos passos. | Escrito pelo Claude no fim de cada bloco de trabalho. |
| [`afonso/historico_prompts.md`](afonso/historico_prompts.md) e [`afonso/diario.md`](afonso/diario.md) | O mesmo, para o Afonso. | Idem. |
| [`conversas/`](conversas/) | Transcrição integral de cada sessão com o Claude: os prompts (incluindo as mensagens enviadas a meio do trabalho), as respostas completas e uma linha por cada ação executada, com o texto integral dos pedidos enviados a outras IA e o texto dos widgets mostrados. | Gerada por `scripts/exportar_conversa.py` a partir do ficheiro local da sessão. Cada transcrição (`.md`) tem ao lado uma ficha (`.json`) com o autor de cada prompt e as traduções. |
| [`bridges/`](bridges/) | Cada pedido feito ao Codex e ao Antigravity: texto exato enviado (`pedido.md`) e resposta final (`resposta.md`). O [`bridges/INDICE.md`](bridges/INDICE.md) lista todas as chamadas, com modelo, duração e resultado, incluindo as que falharam. | Gerado automaticamente por `scripts/codex_bridge.sh` e `scripts/agy_bridge.sh`. |
| [`geracoes.md`](geracoes.md) | Pedidos feitos a ferramentas de geração de som ou imagem que não passam pelas bridges. | Escrito pelo Claude a seguir a cada geração. |

## Quem escreveu cada prompt

Em cada sessão a equipa diz ao Claude quem está a escrever. Um prompt sem indicação é da mesma pessoa que o anterior. Essa informação fica na ficha da sessão e aparece no título de cada prompt da transcrição. O autor de cada commit do repositório é quem escreveu o prompt da etapa correspondente; o outro elemento entra como coautor.

## O que fica de fora, e porquê

O registo é integral quanto ao que foi dito entre a equipa e a IA. Ficam de fora apenas:

- **o conteúdo devolvido pelas ferramentas** (resultados de comandos, ficheiros lidos): pode conter dados que não são deste projeto; fica registada a ação, não o resultado. A exceção são as respostas da equipa a perguntas que o Claude faz através da aplicação, que ficam registadas;
- **as instruções internas do sistema** e outros textos automáticos da aplicação Claude, que não são escritos pela equipa nem pelo modelo; quando um desses textos é omitido, a transcrição assinala-o;
- **o raciocínio interno do modelo**, que a aplicação não guarda. Guarda apenas os resumos de raciocínio que mostra no ecrã, e esses estão na transcrição;
- **os resumos de compactação**: quando uma conversa fica muito longa, a aplicação resume-a para uso do próprio modelo. Esse resumo não é uma mensagem da equipa nem uma resposta; a transcrição assinala o ponto em que aconteceu;
- **endereços de email pessoais**, substituídos por «[email omitido]»;
- **o código de criação de salas** dado pelo docente, substituído por «[omitido]», porque o enunciado proíbe segredos no repositório;
- **notas sobre outros projetos** do Carlos, que a aplicação guarda em separado.

As duas substituições são feitas automaticamente por `scripts/_redigir.py` em tudo o que entra nesta pasta, e o script de commit recusa-se a continuar se encontrar um termo reservado.

Nas transcrições, os títulos dentro das respostas do Claude foram descidos dois níveis para caberem na estrutura do documento. Nada mais é alterado.

## Um limite da ferramenta

A transcrição só pode conter o que a aplicação guarda. Verificou-se que ela nem sempre guarda o texto exato das mensagens curtas de progresso que o Claude escreve entre duas ações: nesses casos guarda um resumo, que a transcrição apresenta com a indicação «Resumo do raciocínio do Claude, mostrado pela aplicação». As respostas propriamente ditas (explicações, perguntas, resumos de decisões) ficam guardadas por inteiro.
