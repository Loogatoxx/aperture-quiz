

### Prompt 26 — 14 de dezembro de 2026

**Prompt:**

> la le les soleil son vraiment bien tu peu faire le dernier cercle qui va avec generer ? met un easter egg dans l appli genre un truc original qui se vois pas mais genre faut appuyer genre un nombre de fois sur un bouton contiuellement un peu comme les option de devlopper sur tel

**Tradução (PT):**

> Agora os sóis estão mesmo bons. Podes gerar o último círculo a condizer? Põe um easter egg (um segredo escondido) na aplicação, uma coisa original que não se vê, mas em que é preciso carregar um certo número de vezes seguidas num botão, um pouco como as opções de programador no telemóvel.

**Resposta (resumo):**

- **Meta a cores.** O «último círculo» é a meta do circuito (o diafragma de uma objetiva). O Codex gerou-a no estilo dos sóis, com os sóis e as metas antigas em anexo: fechada em estanho, aberta em ouro, recortada do fundo verde. O círculo que conta para o jogo não mudou, só o desenho (decisão n.º 63).
- **Segredo do observatório.** Sete toques seguidos no observatório do ecrã inicial abrem a cúpula, como as opções de programador do Android: a partir do terceiro, um aviso diz quantos faltam; ao sétimo, cai uma chuva de estrelas cadentes (imagem gerada pelo Codex) durante cerca de 5 s, com um cartão com os nomes da equipa. O toque não é anunciado ao TalkBack como botão; o cartão é. Com «Remover animações», só o cartão.
- **Revisão do Codex:** sem críticos, altos nem médios; três baixos. Corrigidos: o aviso «falta 1 toque» já não fica por cima da chuva nem acompanha o jogador para a sala; a chuva dura sempre o mesmo, seja qual for a velocidade das animações do Android. Aceite: um toque noutro sítio pelo meio não reinicia a contagem (o Android faz igual).
- Um teste da aplicação apanhou um `%d` sem número de posição num texto novo; corrigido para `%1$d`. 296 testes a passar, lint sem erros.

**Modificações:** `ui/ecras/CupulaDoObservatorio.kt` (novo), `ui/ecras/EcraInicial.kt`, `ui/componentes/Base.kt`, `ui/ecras/EcraCircuito.kt`, `ui/componentes/PecasDoCircuito.kt`, `res/values/strings.xml`; imagens `meta_fechada.png` e `meta_aberta.png` (substituídas), `estrela_cadente.png` (nova); `docs/decisoes.md`, `docs/direcao-artistica.md`, `README.md`; registos em `historico-ia/`.

**Objetivo:** Completar o conjunto dos sóis com a meta e dar à aplicação um pormenor escondido, sem tocar no jogo nem no que o enunciado avalia.
