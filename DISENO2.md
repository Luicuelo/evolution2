# Evolution 2

Notas de diseño, 2026-12-22. `DISENO.txt` describe `evolution` y la versión de `v1/`, no esta.

## Idea

Un mundo cerrado, un solo antepasado con 13 genes y ninguna meta. Todo lo demás son genes que se
copian, se pierden y se acumulan, y se tienen que poder ver.

## Materia

Todo es la misma materia, en unidades enteras: suelo, plantas, bacterias y carne. Cada regla la
mueve de un sitio a otro y ninguna la crea ni la destruye, así que el total es siempre el mismo.

- La planta crece tomando suelo. Pastar nunca se lleva la raíz (60 de 1000).
- Vivir y moverse gasta reserva, que vuelve al suelo. Lo que no se digiere también.
- Un muerto deja su cuerpo y su reserva como carne, que se pudre y vuelve al suelo.

## Suelo y clima

- 400 x 400 celdas en un toro. Cada pasto tiene un mapa suave de dónde se encuentra a gusto.
- Los tres mapas se deslizan en direcciones distintas, una celda cada 400 ticks: las fronteras se mueven.
- El suelo desnudo brota solo, con el pasto que mejor vive allí. Sin esto el mundo se apagaba en
  unos 60.000 ticks.

## Genoma: cadenas de genes

Diez cadenas de longitud libre (0 a 30): una de órdenes por estímulo y una de letras de dieta.

| Cadena | Se activa cuando... |
|---|---|
| `yellow` `green` `blue` `meat` | huele esa comida cerca |
| `mate` | ve a otra de su tipo |
| `alone` | no ve a ninguna de su tipo |
| `prey` | es carnívora y ve un herbívoro |
| `hunter` | es herbívora y ve un carnívoro |
| `nothing` | no hay ninguna otra orden que cumplir |

- Órdenes: comer, atacar, dividirse, girar hacia, girar en contra, izquierda, derecha y avanzar. Cada
  una cuesta materia cada vez que se cumple, así que una cadena larga sale cara.
- Cada 12 ticks mira a su alrededor y pone en fila las cadenas activas. Las órdenes se reparten entre
  esos 12 ticks. El gen manda de golpe y el cuerpo gira y frena con suavidad.
- La dieta (`YYGMM`) dice qué digiere. Con la mitad o más de `M` es carnívora y no digiere plantas.
  Las herbívoras digieren `cuota ^ 1,4` de cada planta: la especialista gana a la generalista.
- `prey` está muda en una herbívora, pero se hereda. Por eso un salto de dieta puede despertar de
  golpe a un cazador ya armado.

## Herencia

- De dos padres: el principio de cada cadena viene de uno y el final del otro, cortadas a la misma altura.
- Por gen: 1,2 % de perderse, 1,2 % de duplicarse y 1,2 % de cambiar.
- Por cadena: 1,2 % de copiar o perder un tramo. Una vacía estrena un gen el 6 % de las veces.
- Por nacimiento: 2 % de que una letra se escriba sobre varias seguidas de la dieta.

## Vida

- Para dividirse hacen falta 1900 de reserva. Con pareja que pueda pagar la mitad, el hijo es de las dos
  y pagan a medias; si no, es una copia con mutaciones. Sin ese reparto el sexo se perdía.
- Ser carnívora cuesta más: el gasto de vivir crece con la cuota de carne, hasta el doble.
- Un ataque arranca reserva: la mitad la traga quien ataca y el resto cae al suelo como carne, para
  quien llegue antes. Solo atacan las carnívoras, y solo a herbívoras.
- Envejecer encarece vivir.

## Azar y selección

`Headless <semilla> <ticks> neutral` corre un mundo donde los genes se heredan y mutan pero no hacen
nada. Es la vara de medir: lo que pase igual en él no es selección. `measure.ps1` compara los dos.
Tras 6000 ticks los mundos con selección tienen 26-30 genes por bacteria y los neutros 15.

## Ficheros

- Motor, sin JavaFX: `Dice`, `Food`, `World`, `Action`, `Stimulus`, `Genome`, `Organism`,
  `Simulation`, `Painter`, `Headless`.
- Ventana: `Evolution`, `WorldView`, `Dashboard`, `Inspector`, `History`, `Theme`.
- La misma semilla da siempre la misma historia, con uno o con varios núcleos.
