MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Verificação — README final e documentos (etapa E9 adiantada)

## Contexto

Aplicação Android (Kotlin + Jetpack Compose), cliente de jogador do Quiz Arena. Esta verificação é só de **documentos**; o código não mudou desde a tua última verificação (commit `a265db6`). **Não alteres ficheiros.**

O que mudou (pasta de trabalho, ainda sem commit):

- `README.md`: reorganizado pela ordem do que o enunciado pede (equipa; funcionalidades; requisitos por concluir; arquitetura; `minSdk` justificado; permissões comentadas), com ligações diretas no início.
- `docs/criterios.md`: atualizado depois da etapa E6 e com uma secção nova, «6. Entrega», com as verificações já feitas (clone limpo, APK, segredos).
- `docs/plano.md`: estado das etapas E7 (parada), E8 (em parte) e E9 (adiantada).

O enunciado, na secção 9.1, pede no README: identificação completa da equipa (nome e número de estudante); descrição clara de todas as funcionalidades implementadas, das opções de arquitetura e a lista dos requisitos por concluir; a versão de `minSdk` e a justificação de compatibilidade; a lista comentada de todas as permissões do `AndroidManifest.xml` e a justificação de cada uma.

## Três tarefas distintas

**1. O README diz a verdade?** Para cada funcionalidade e cada linha da tabela de requisitos, confere no código (`app/src/main/`) e nos testes (`app/src/test/`) que existe mesmo e que está como o README diz. Procura sobretudo: coisas dadas como feitas ou verificadas que não o estão; funcionalidades que existem no código e faltam no README; números que não batem (testes, alturas, versões do Android, número de tentativas de religação); permissões do manifesto final (`app/src/main/AndroidManifest.xml` e o que as bibliotecas acrescentam) contra a secção «Permissões».

**2. Conformidade com a secção 9.1 do enunciado** (os quatro pontos acima) e com `CLAUDE.md`, secção 5, «Entrega». Falta alguma coisa que um avaliador vá procurar e não encontre depressa?

**3. Coerência entre documentos.** `README.md`, `docs/criterios.md`, `docs/plano.md`, `docs/decisoes.md` e `docs/direcao-artistica.md` contradizem-se em algum ponto? Há ligações ou âncoras partidas (confere as âncoras `#...` do README com os títulos, pelas regras do GitHub)? Algum texto que não seja português de Portugal, ou que um colega do curso não perceba à primeira?

## Formato da resposta

Cada achado com a gravidade (Crítico, Alto, Médio, Baixo), `ficheiro:linha`, o que está mal e a correção proposta. Só o que verificaste. Termina com o resumo por gravidade.
