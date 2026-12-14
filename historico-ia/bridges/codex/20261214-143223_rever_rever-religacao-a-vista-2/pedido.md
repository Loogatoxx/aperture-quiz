MODO REVISÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Não alteras NADA. Lê primeiro AGENTS.md e depois só os ficheiros indicados no pedido.
Classifica cada achado por gravidade (Crítico, Alto, Médio, Baixo) com ficheiro:linha, um cenário concreto
de falha e a correção proposta. Só assinalas o que verificaste no código. Responde em português de Portugal.

# Segunda revisão: correções à religação que espera pela aplicação à vista

Na primeira revisão (historico-ia/bridges/codex/20261214-142653_rever_rever-religacao-a-vista/resposta.md) apontaste três problemas. Lê o diff ainda por commitar com `git diff -- app/src/main app/src/test`. O que foi feito:

1. (Médio) `MotorJogo.tratar` volta a confirmar a visibilidade: se chegar um `HoraDeReligar` com a aplicação fora de vista, não passa ao redutor; fica à espera de `aVista`, com a mesma tentativa por gastar. Teste novo: «uma tentativa que chega à fila com a aplicação já fora de vista volta a esperar».
2. (Baixo) `encerrar()` com a espera suspensa: não foi alterado. `encerrar` só é chamado em `JogoViewModel.onCleared`, e logo a seguir o `viewModelScope` é cancelado, o que cancela a espera. Mesmo que a espera acabasse, `tratar` começa com `if (encerrado) return`. Diz se concordas.
3. (Baixo) O primeiro teste conta os pedidos antes de `Falhou`. Teste novo: «sair da sala com uma tentativa à espera da aplicação não deixa nada pendurado».

Confirma se as correções resolvem os problemas sem criar outros (em especial a corrida entre `tratar` e a corrotina `religacao`, e se `religacao?.cancel()` dentro de `tratar` pode cancelar algo que não devia). Responde em português de Portugal, numa lista curta. Não alteres ficheiros.
