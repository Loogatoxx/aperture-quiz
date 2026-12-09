A preparar a pasta `rascunhos/e6/` e a gerar a primeira imagem de referência (`no_apagado.png`) com a ferramenta de geração de imagens.
A imagem-base (`no_apagado`) ficou gerada com traço limpo e geométrico. Estou agora a gerar `no_aceso`, `visor`, `meta_fechada` e `anel` usando-a como referência de estilo; logo de seguida gero `meta_aberta` a partir de `meta_fechada`.
Recebi `anel` (com exatamente 60 marcas — 12 principais e 48 secundárias — e peso de traço alinhado com a imagem-base). A aguardar as restantes três gerações em curso.
Recebi `no_aceso` (círculo sólido na mesma escala da imagem-base, com oito raios finos simétricos). A aguardar `visor` e `meta_fechada`.
Recebi `visor` (quatro cantos em «L» simétricos, centro vazio, mesmo peso de traço). A aguardar `meta_fechada`.
Recebi `meta_fechada` (diafragma de seis lâminas fechado, com ponto central aberto e mesmo peso de traço). A gerar `meta_aberta` a partir de `meta_fechada` para manter exatamente o mesmo anel exterior e estilo.
Foram geradas 5 das 6 imagens pedidas através da ferramenta de geração de imagens (`image-generator`), todas com a mesma referência de traço, convertidas para PNG 8-bit RGBA de `512 × 512` em preto puro (`#000000`) com fundo totalmente transparente (confirmado no canal alfa).

A 6.ª imagem (`meta_aberta.png`) **não foi criada** porque a ferramenta de geração de imagens atingiu o limite de quota (`ResourceExhausted HTTP 429`, com reposição indicada em ~10m33s). Em cumprimento das regras, não foi desenhada com código.

| Ficheiro | Tamanho (px) | Fundo transparente (canal alfa) | Descrição |
| :--- | :--- | :--- | :--- |
| [no_apagado.png](file:///Users/carlos/Projets/aperture-quiz/rascunhos/e6/no_apagado.png) | 512 × 512 | Sim (RGBA, cantos alfa = 0, interior vazio salvo ponto central) | Círculo de contorno fino centrado com um pequeno ponto sólido no centro e quatro marcas exteriores de bússola nos pontos cardeais. |
| [no_aceso.png](file:///Users/carlos/Projets/aperture-quiz/rascunhos/e6/no_aceso.png) | 512 × 512 | Sim (RGBA, cantos alfa = 0, 68,9 % de píxeis transparentes) | Mesmo círculo agora preenchido a preto sólido, rodeado por oito raios curtos e finos espaçados de 45 em 45 graus. |
| [visor.png](file:///Users/carlos/Projets/aperture-quiz/rascunhos/e6/visor.png) | 512 × 512 | Sim (RGBA, cantos e centro com alfa = 0) | Quatro cantos simétricos em «L» de visor de câmara fotográfica a enquadrar um quadrado imaginário com o centro vazio. |
| [meta_fechada.png](file:///Users/carlos/Projets/aperture-quiz/rascunhos/e6/meta_fechada.png) | 512 × 512 | Sim (RGBA, cantos e abertura central com alfa = 0) | Diafragma de objetiva fechado com anel exterior fino e seis lâminas que convergem deixando apenas um pequeno ponto aberto no centro. |
| `meta_aberta.png` | — | Não gerada (quota HTTP 429) | Por gerar após reposição da quota (~10 min), usando `meta_fechada.png` como referência de anel e peso de traço. |
| [anel.png](file:///Users/carlos/Projets/aperture-quiz/rascunhos/e6/anel.png) | 512 × 512 | Sim (RGBA, cantos e interior com alfa = 0) | Circunferência fina graduada com exatamente 60 marcas exteriores (12 principais mais compridas de 5 em 5 e 48 secundárias iguais) e centro vazio. |

### Ficheiros criados
- [no_apagado.png](file:///Users/carlos/Projets/aperture-quiz/rascunhos/e6/no_apagado.png)
- [no_aceso.png](file:///Users/carlos/Projets/aperture-quiz/rascunhos/e6/no_aceso.png)
- [visor.png](file:///Users/carlos/Projets/aperture-quiz/rascunhos/e6/visor.png)
- [meta_fechada.png](file:///Users/carlos/Projets/aperture-quiz/rascunhos/e6/meta_fechada.png)
- [anel.png](file:///Users/carlos/Projets/aperture-quiz/rascunhos/e6/anel.png)

### O que falta ligar à mão
1. Repetir o pedido apenas para `rascunhos/e6/meta_aberta.png` após a reposição da quota da ferramenta de geração de imagens (~10 minutos), usando [meta_fechada.png](file:///Users/carlos/Projets/aperture-quiz/rascunhos/e6/meta_fechada.png) como referência direta.
2. Depois de validados os 6 PNGs, copiá-los para os recursos `res/drawable-nodpi/` (ou densidade adequada) da aplicação Android e aplicar a cor do tema em tempo de execução (ex.: `ColorFilter.tint(...)` no Compose).
