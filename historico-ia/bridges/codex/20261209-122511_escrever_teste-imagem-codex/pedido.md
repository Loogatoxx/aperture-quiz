MODO SUBCONTRATAÇÃO (Codex, chamado pelo Claude através de scripts/codex_bridge.sh).
Escreve APENAS nesta pasta (rascunhos/). Lê primeiro ../AGENTS.md e depois só os ficheiros indicados no pedido.
Não alteres nada fora de rascunhos/, não faças commits e não escrevas segredos em ficheiro nenhum.
Responde em português de Portugal. Termina com a lista dos ficheiros criados e o que falta ligar à mão.

# Teste de geração de imagem (verificação da bridge, não é um asset final)

Objetivo: confirmar que consegues gerar uma imagem com uma ferramenta de geração de imagens e guardá-la em ficheiro.

1. Gera UMA imagem PNG quadrada (512x512 píxeis, fundo transparente se a ferramenta o permitir):
   um pequeno planeta com um anel, visto de frente, em ilustração de traço fino no estilo de uma
   carta astronómica antiga. Sem texto, sem marca de água.
2. Guarda-a nesta pasta com o nome `teste-codex.png`.
3. Responde com: a ferramenta que usaste, o tamanho real do ficheiro e se o fundo ficou transparente.

Regra importante: se NÃO tiveres uma ferramenta de geração de imagens, não desenhes a imagem com código
(Python, SVG, etc.). Nesse caso responde apenas «SEM GERADOR DE IMAGENS» e diz que ferramentas tens.
