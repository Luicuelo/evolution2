# Evolution, vuelta a empezar

Este proyecto es el motor de `evolution` tal cual, con otra ventana y solo siete cambios de mecanismo. Cómo funciona el
motor está en `DISENO.txt` y en los comentarios del código. El intento anterior está entero en la rama `intento-2`.

La finalidad es dejar que las cosas sucedan y ver qué emerge. **No se ajusta ningún número ni se cambia ningún
mecanismo sin acordarlo antes.** Si hace falta, se toca un parámetro y se vuelve a mirar.

## Qué cambia respecto a `evolution`

1. **El giro.** Al empezar el turno se recorren todos sus genes de girar, en orden y desde la celda donde está la
   bacteria, y queda una sola dirección. El primer gen de giro que se ejecuta la pone ya en ella; los demás no la mueven,
   pero cuestan lo mismo que antes. Girar hacia algo olvida los giros anteriores, no los de después.
2. **La defensa.** Un cromosoma más, `BODY`, que admite los genes `DF` y `SM`. No son órdenes: actúan por estar.
   - Cada gen reduce a la mitad la herida de un ataque y quita 2,4 de energía a quien ataca.
   - Cada gen cuesta 0,6 de energía por turno y 0,7 más por avance.
   - Vale para todas, también para las carnívoras.
   - Ninguna bacteria inicial la tiene. Aparece como cualquier gen en un cromosoma vacío: un 1 % por nacimiento, y la mitad de las veces es `SM`.
   - Las cifras son las de `intento-2` en la misma proporción con el ataque (120), el turno (2) y el avance (2).
3. **Herbívora es relativo.** Para una carnívora, otra con 1 gen de ataque menos, o aún menos, es una herbívora: la siente en
   `HERBIVORE`, se gira hacia ella, la ataca y no la toma por pareja. La hieren solo los genes que pasan de ese 1: con 6 contra
   5, ninguno; con 7 contra 5, uno. Para las herbívoras no cambia nada.
   Todo ataque cuesta 10 si hay a su alcance (2 celdas) alguien a quien pueda herir, haga efecto o no.
4. **Olisqueadoras.** Solo quien tiene 2 genes `SM` o más come plantas jóvenes, que son las que tienen vida de 190 o más
   (`YOUNG_LIFE`). Se reproducen desde 200, como en `evolution`, así que dejan hijas antes de que las demás puedan comerlas. Le dan la vida que ya han gastado
   (255 menos la que les queda): de una recién nacida, nada. Cada gen desperdicia un 10 % de las crecidas. En una carnívora no hace nada. No huelen más lejos.
5. **La hierba y las carnívoras.** La afinidad con una planta es su parte de genes × (1 − 1,5 × carnívoro), y no × (1 − carnívoro):
   con la mitad de genes `C` aprovecha un cuarto, y desde dos tercios, nada. Vale también para las herbívoras con algún gen `C`.
   Los colores se siguen mezclando como en `evolution`.
6. **Menos comida.** Todo lo que se come da un 15 % menos de energía que en `evolution`: las plantas, crecidas o jóvenes, 0,8925 por
   unidad de vida (era 1,05) y la carne 1,02 (era 1,2). Es para que quepan menos bacterias a la vez.
7. **Plantas más lentas.** Hay una generación de plantas cada 28 ticks (eran 25): un 10,7 % menos deprisa. Nacen, envejecen y
   salen islas nuevas a ese ritmo, y la carne, que va con el mismo reloj, tarda lo mismo de más en desaparecer.

Antes de los cambios 3 a 7, con el giro antiguo y sin `BODY`, el motor daba las mismas cifras que `evolution` con la misma semilla.

## La ventana

Es la de `intento-2`: zoom, arrastre, seguir a una bacteria y ver sus genes en marcha, velocidades y meteorito. Los colores
del suelo y de las bacterias son los de `evolution`. El dibujo gira poco a poco; la bacteria, de golpe.

- Simulación, sin JavaFX: `World`, `Simulation`, `CellGrid`, `Organism`, `Genome`, `Chromosome`, `Palette`, `Headless`.
- Ventana: `Evolution`, `WorldView`, `Painter`, `Dashboard`, `Inspector`, `History`, `Trait`, `Theme`.

`build.cmd` compila, `run.cmd [semilla]` abre la ventana y `check.cmd` pasa las comprobaciones.
`Headless <semilla> <ticks>` escribe un CSV, como en `evolution`, de un mundo de 400 x 400.
