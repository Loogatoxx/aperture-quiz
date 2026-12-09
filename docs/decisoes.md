# Decisões do projeto

Registo das decisões tomadas pela equipa, com a data e a razão. Foram quase todas tomadas na sessão de preparação de 9 de dezembro de 2026, em que o Claude fez perguntas uma a uma e o Carlos respondeu (transcrição em `historico-ia/conversas/`). Uma decisão só muda se a equipa o disser; quando mudar, acrescenta-se uma linha nova em vez de apagar a antiga.

## Objetivo

Entregar antes do Natal de 2026 o **Aperture Quiz**: uma aplicação Android nativa (Kotlin + Jetpack Compose) que funciona como cliente de jogador do Quiz Arena, num repositório GitHub partilhado pelo Carlos e pelo Afonso, com aspeto de produto acabado.

## Decisões

| N.º | Tema | Decisão | Porquê |
|---|---|---|---|
| 1 | Prazo | Entrega antes do Natal de 2026. Objetivo interno: partida completa a funcionar a 18 de dezembro. | Sobra tempo para testes nos dois telemóveis e para o acabamento. |
| 2 | Telemóveis de teste | Honor Magic8 Lite (Carlos, Android 16) e Pocophone F1 (Afonso). | São os aparelhos da equipa; um recente e um de 2018 mostram se o jogo se comporta da mesma forma nos dois. |
| 3 | `minSdk` | 26 (Android 8.0). | O Pocophone F1 saiu com Android 8.1; o nível 26 cobre-o com margem. |
| 4 | Defesa | Não há defesa oral; a entrega é o link do repositório. | O trabalho avança depressa e os diários servem de registo, não de material de estudo. |
| 5 | Método | O Claude dirige o projeto e escreve o código; a equipa responde às perguntas dele. Cada elemento tem o seu histórico de prompts e o seu diário. | Pedido do Carlos; é o método que a equipa já usa noutros trabalhos. |
| 6 | Autoria dos commits | O autor é quem escreveu o prompt da etapa; o outro entra sempre como coautor. Há ainda uma linha de coautoria da IA. | O histórico mostra os dois a contribuir e bate certo com os diários e com o registo de IA. |
| 7 | Língua | Português de Portugal em tudo (conversa, código, commits, documentos, aplicação). O Carlos escreve os prompts em francês por rapidez. | O trabalho é avaliado em português. |
| 8 | Repositório | `aperture-quiz`, privado, na conta `Loogatoxx`, com `Afonso4538` como colaborador. Se passa a público ou se o docente entra como colaborador decide-se no dia da entrega. | Enquanto se trabalha, nenhum outro grupo vê a solução. |
| 9 | Autonomia no Git | Total: commit e push de cada etapa concluída e verificada, sem pedir. | Projeto privado de que o Carlos é o responsável; o prazo é curto. |
| 10 | Nome | A aplicação chama-se «Aperture Quiz». | Escolha do Carlos, ligada à referência visual. |
| 11 | Direção visual | Estrutura funcional com estética inspirada no nível «Aperture» (Geometry Dash, de chunlv1). Dois temas: carta celeste em papel (claro) e céu noturno (escuro). | Referência escolhida pelo Carlos; a metáfora do céu explica o circuito sem texto. |
| 12 | Gráficos | São imagens geradas pelas bridges (Codex e Antigravity), não desenhos feitos em código. O código só as posiciona e anima. | O Carlos quer um acabamento visual que o desenho por código não dá; é para isso que as bridges existem. |
| 13 | Originalidade | Todos os assets são originais e apenas inspirados na referência. Nada é copiado do Geometry Dash. | Trabalho avaliado e repositório entregue ao docente. |
| 14 | Som e música | Entram, com efeitos e faixas gerados de raiz. A aplicação respeita o modo silencioso e tem um botão de som no ecrã inicial. | Pedido do Carlos; numa sala com trinta telemóveis o som tem de se poder desligar. |
| 15 | Outras IA | O Codex e o Antigravity são usados para assets, propostas de design e revisão de código, através de scripts que registam cada chamada. Podem juntar-se outras ferramentas se for preciso. | Cada modelo faz o que sabe fazer melhor, e o revisor nunca é quem produziu. |
| 16 | Registo de IA | Prompts guardados tal como foram escritos, com tradução para português quando necessário. O registo só contém este projeto e omite dados pessoais e o código de criação de salas. | O enunciado pede o registo integral; o docente tem de o conseguir ler. |
| 17 | Bibliotecas de rede | OkHttp e kotlinx.serialization. | São as que o enunciado sugere. |
| 18 | Enunciado contra servidor | Quando não coincidem, manda o servidor real. | Já se encontraram dois campos com nomes diferentes dos do enunciado (ver abaixo). |

## Fora do âmbito

- Servidor e ecrã central (são do docente).
- WebView, setas ou joysticks no ecrã, cálculo local de pontuações.
- Permissões de câmara, microfone, contactos ou armazenamento.
- Qualquer asset copiado de um jogo existente.

## Factos verificados no servidor real

Verificado a 9 de dezembro de 2026, só com pedidos de leitura:

- `GET /api/levels` devolve, para cada nível, os campos `id`, `title`, `kind`, `status`, `rounds` e `tags`. O enunciado descreve `name`, `description` e `rounds_count`. Seguir o enunciado à letra deixaria a lista de níveis sem nomes.
- Nesse dia havia dois níveis publicados, «Fundamentos» e «Sensores», com 3 rondas cada.
- O docente tem um cliente web de referência no endereço do servidor, em que a inclinação é emulada com setas. Serve para comparar comportamentos, não como modelo visual.

## Critério de sucesso

- Um clone limpo do repositório abre e compila no Android Studio sem passos manuais.
- Uma partida completa, com os dois tipos de ronda, joga-se do início ao pódio nos dois telemóveis, contra o servidor real, sem erros nem diferenças de pontuação.
- Os cinco critérios de avaliação do enunciado estão cumpridos e verificados um a um.
- O README e a pasta `historico-ia/` estão completos e o histórico do Git mostra os dois elementos a contribuir.
