# Diário de bordo — Afonso Trindade (28292)

Uma entrada por dia de trabalho: contexto, o que se fez, decisões, problemas encontrados, ferramentas de IA usadas e o que fica por fazer. É escrito pelo Claude no fim de cada bloco de trabalho, a partir do que aconteceu na sessão. Os prompts de cada dia estão em [`historico_prompts.md`](historico_prompts.md).

---

Sem entradas até 9 de dezembro de 2026. As duas sessões desse dia (a de preparação e a de desenvolvimento, etapas E1 a E7) foram conduzidas pelo Carlos; o resumo está no [diário dele](../carlos/diario.md). A primeira entrada é acrescentada no primeiro dia em que o Afonso trabalhar no projeto.

---

## 10 de dezembro de 2026

### Direção artística, segunda passagem: componentes e letra próprios — 00:03 às 02:00

**Contexto**

O Afonso pediu que a interface deixasse de parecer «uma aplicação de base com imagens»: controlos e letra próprios, coerentes com a direção decidida no início (carta celeste em papel, céu noturno). O trabalho foi feito na sessão de desenvolvimento (sessão 02), a seguir aos testes no telemóvel da noite anterior, e esteve parado cerca de 40 minutos por causa do limite de utilização.

**Feito**

- Três letras de licença livre incluídas na aplicação: Cinzel (títulos, botões, rótulos), Spectral (texto e algarismos) e JetBrains Mono (código da sala). A equipa escolheu-as entre três propostas.
- Sete ornamentos novos, gerados pelas bridges a uma só cor (estrela, visto, sinal de aviso, louros, rosa dos ventos, quadrante de astrolábio, filete).
- Componentes da aplicação no lugar dos do Material: campo de texto (com os cantos de visor em foco), botão em placa, opção com astro, seletor, interruptor com o planeta, caixa de visto, molduras, título com filete, roda de espera, diálogo, temporizador em escala, lugar no pódio com louros.
- Tudo visto no Honor, nos dois temas e com a letra do sistema a dobrar. 291 testes a passar, lint sem erros.
- Revisão do Codex (código, onze capturas e documentos): nada crítico nem alto; três achados médios e cinco baixos, todos seguidos. Verificação das correções: os oito resolvidos, mais um médio e dois baixos, também seguidos.

**Decisões** (`docs/decisoes.md`, n.º 58)

- A Cinzel nunca leva algarismos: nela «10» lê-se «IO». Nos textos em versaletes, os algarismos passam para a Spectral.
- Só se diz «este és tu» (marca no lobby, linha destacada, coroa do pódio) quando o nome aparece uma única vez na lista, e nunca num pódio recuperado por HTTP.
- O interruptor de som tem nas pontas os ícones de altifalante, e não um sol e uma lua (que diziam «tema», não «som»).

**Problemas encontrados**

- A quota de imagens do Antigravity acabou ao oitavo ornamento; a lua foi pedida ao Codex, e acabou por não ser usada.
- A primeira variante de algarismos da Cinzel que se experimentou trazia maiúsculas floreadas em todos os títulos; a segunda trocava o 0 por um círculo igual ao O. A solução foi tirar os algarismos da Cinzel.
- Um guião de limpeza tirou importações que afinal eram precisas (as dos delegados `by`); a compilação deu por isso e foram repostas.

**Ferramentas de IA**

- Claude Code (sessão 02): desenho, código, testes, documentos.
- Antigravity (`agy_bridge.sh`): os ornamentos. Codex (`codex_bridge.sh`): a lua, a revisão do código, das capturas e dos documentos, e a verificação das correções.

**Por fazer**

- Ver o aspeto novo no Pocophone; ouvir a aplicação com o TalkBack.
- A partida completa contra o servidor real com a versão final.

### Títulos sem filete e prancha dos ecrãs — 10 de dezembro

- O filete com rosa dos ventos saiu de baixo dos títulos: não ficava centrado e estava a mais.
- Prancha com as 19 capturas de todos os ecrãs, nos dois temas: `rascunhos/planche_ecras.png` (fora do Git).
- O Mac reiniciou entretanto: as ferramentas de teste, que viviam numa pasta temporária, tiveram de ser refeitas.

