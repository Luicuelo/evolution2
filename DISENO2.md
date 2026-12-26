# Evolution, vuelta a empezar

Este proyecto es el motor de `evolution` tal cual, con otra ventana y solo dos cambios de mecanismo. Cómo funciona el
motor está en `DISENO.txt` y en los comentarios del código. El intento anterior está entero en la rama `intento-2`.

La finalidad es dejar que las cosas sucedan y ver qué emerge. **No se ajusta ningún número ni se cambia ningún
mecanismo sin acordarlo antes.** Si hace falta, se toca un parámetro y se vuelve a mirar.

## Qué cambia respecto a `evolution`

1. **El giro.** Al empezar el turno se recorren todos sus genes de girar, en orden y desde la celda donde está la
   bacteria, y queda una sola dirección. El primer gen de giro que se ejecuta la pone ya en ella; los demás no la mueven,
   pero cuestan lo mismo que antes. Girar hacia algo olvida los giros anteriores, no los de después.
2. **La defensa.** Un cromosoma más, `BODY`, que solo admite el gen `DF`. No es una orden: actúa por estar.
   - Cada gen reduce a la mitad la herida de un ataque y quita 2,4 de energía a quien ataca.
   - Cada gen cuesta 0,6 de energía por turno y 0,7 más por avance.
   - En una carnívora no hace nada ni cuesta nada, porque nadie la ataca.
   - Ninguna bacteria inicial la tiene. Aparece como cualquier gen en un cromosoma vacío: un 1 % por nacimiento.
   - Las cifras son las de `intento-2` en la misma proporción con el ataque (120), el turno (2) y el avance (2).

Con el giro antiguo y sin `BODY`, el motor da las mismas cifras que `evolution` con la misma semilla.

## La ventana

Es la de `intento-2`: zoom, arrastre, seguir a una bacteria y ver sus genes en marcha, velocidades y meteorito. Los colores
del suelo y de las bacterias son los de `evolution`. El dibujo gira poco a poco; la bacteria, de golpe.

- Simulación, sin JavaFX: `World`, `Simulation`, `CellGrid`, `Organism`, `Genome`, `Chromosome`, `Palette`, `Headless`.
- Ventana: `Evolution`, `WorldView`, `Painter`, `Dashboard`, `Inspector`, `History`, `Trait`, `Theme`.

`build.cmd` compila, `run.cmd [semilla]` abre la ventana y `check.cmd` pasa las comprobaciones.
`Headless <semilla> <ticks>` escribe un CSV, como en `evolution`, de un mundo de 400 x 400.
