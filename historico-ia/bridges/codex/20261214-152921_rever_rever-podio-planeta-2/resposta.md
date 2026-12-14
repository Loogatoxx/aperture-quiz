O recorte do `Canvas`, a reutilização do `Path` e a remoção das animações infinitas no modo reduzido estão corretos. Ao ativar «Remover animações» a meio da entrada, o pódio passa à pose final. A meio de uma ronda, o temporizador reinicia a atualização com intervalos de 100 ms, mantém o prazo original e fixa o ângulo em zero.

| Gravidade | Ponto | Ficheiro e linha | Correção proposta |
|---|---|---|---|
| Baixo | Se o interruptor ficar limitado a 76 dp de largura, o planeta dá uma volta completa sem sair do sítio. Abaixo de 76 dp, desloca-se para a esquerda ao ligar, mas roda no sentido dos ponteiros do relógio. | [Controlos.kt:452](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/ui/componentes/Controlos.kt:452) e [Molduras.kt:245](/Users/carlos/Projets/aperture-quiz/app/src/main/java/pt/ipt/aperturequiz/ui/componentes/Molduras.kt:245) | Limitar o percurso a zero quando faltar espaço e devolver zero graus para um percurso nulo. |

À largura prevista de 96 dp, o sentido está correto nos dois controlos, e o planeta termina direito em ambas as pontas. Na geometria do pódio, incluindo o ressalto de 1,15× e a rotação, o limite inferior da lua chega a 63,29% da largura antes do arredondamento a píxeis. O pedestal esquerdo começa a 63,6%, segundo a medição da primeira ronda. À largura mínima de 90 dp, esta margem é de apenas 0,28 dp. A revisão estática dos ficheiros indicados confirma o afastamento no código, mas não permite confirmar a separação píxel a píxel dos três astros.

**Resumo por gravidade** — 0 críticos, 0 altos, 0 médios e 1 baixo.