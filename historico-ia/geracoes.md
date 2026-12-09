# Gerações de som e imagem fora das bridges

Pedidos feitos a ferramentas de geração que não passam por `scripts/codex_bridge.sh` nem por `scripts/agy_bridge.sh` (por exemplo, o gerador de áudio local). As gerações feitas pelas bridges estão em [`bridges/`](bridges/).

Cada entrada indica a data, a ferramenta e o modelo, o pedido exato, o ficheiro obtido e se foi aproveitado.

---

## 9 de dezembro de 2026 — os sons da aplicação

- **Ferramenta:** `scripts/gerar_sons.py`, um script do próprio projeto, escrito pelo Claude a pedido do Carlos (sessão 02, prompt 5). Não usa nenhum modelo de IA para gerar áudio, nem gravações ou amostras: cada som é calculado (somas de ondas simples com um volume que sobe depressa e desce devagar, e uma reverberação feita por contas). O script só usa o Python, sem outros programas.
- **Porquê assim, e não com o Audio Studio (Stable Audio), como estava previsto:** o modelo do Audio Studio ocupa 5,9 GB e ainda não estava descarregado; o Mac tinha 5,2 GB livres. Os sons calculados não precisam de descargas, saem sempre iguais e são originais por construção. Se a equipa preferir mais tarde os do Stable Audio, basta trocar os ficheiros: o código da aplicação não muda.
- **Pedido exato:** `python3 scripts/gerar_sons.py` (a «receita» de cada som está no próprio script, comentada).
- **Ficheiros obtidos**, em `app/src/main/res/raw/`: `som_toque.wav` (tocar numa opção), `som_enviado.wav` (resposta recebida pelo servidor), `som_no.wav` (nó ativado), `som_meta.wav` (circuito concluído), `som_certo.wav` e `som_errado.wav` (fim de ronda), `som_podio.wav` (pódio) e `musica_fundo.wav` (24 segundos, para repetir). São WAV sem compressão; ao todo, 1,4 MB. Uma primeira versão, em OGG com Opus (332 KB, convertida com o `ffmpeg`), foi posta de parte no mesmo dia: a revisão do Antigravity apontou que esse formato pode falhar em telemóveis com Android 8 e 9.
- **Aproveitados:** todos, como primeira versão. O Carlos recebeu uma amostra com todos os sons de seguida (`rascunhos/e7/amostra_dos_sons.m4a`, fora do Git). **Ainda ninguém os ouviu num telemóvel**: o volume e o gosto ficam por confirmar pelo Carlos e pelo Afonso.
