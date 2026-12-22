# Evolution 2

Notas de diseño, 2026-12-22. `DISENO.txt` describe `evolution` y la versión de `v1/`, no esta.

## Idea

Un mundo cerrado, un solo antepasado con 13 genes que sobre todo come
del pasto más extendido de su mundo y ninguna meta. Todo lo demás son genes que se copian, se pierden y se
acumulan, y se tienen que poder ver.

## Materia

Todo es la misma materia, en unidades enteras: suelo, plantas, bacterias y carne. Cada regla la
mueve de un sitio a otro y ninguna la crea ni la destruye, así que el total es siempre el mismo.

- La planta crece tomando suelo. Comida entera, muere: solo vuelve si la siembra una vecina o despierta una semilla.
- Vivir y moverse gasta reserva, que vuelve al suelo. Lo que no se digiere también.
- Un muerto deja su cuerpo y su reserva como carne, que se pudre y vuelve al suelo.

## Suelo y zonas

- 400 x 400 celdas en un toro, repartidas entre tres pastos. Todo crece poco a poco y desde lo que hay vivo.
- La hierba crece según su masa, la fertilidad de su celda (fija e irregular) y el suelo, y se frena cuanta
  más hierba haya alrededor: con 600 por celda de media ya no crece. Por eso el borde de un prado, con
  sitio libre, avanza más deprisa que su centro.
- La hierba con 200 o más siembra a una o dos celdas. La semilla prende en suelo pelado, o donde el pasto
  ajeno está arrasado (40 o menos), si el suyo es el que más hierba viva tiene en las 20 x 20 celdas de
  alrededor. Así las zonas avanzan como frentes y la que tiene demasiadas bacterias encima pierde terreno.
- La carne es abono. La semilla que cae sobre ella se la come y arranca ya crecida (hasta 160 más), así que
  puede sembrar enseguida: sobre una mortandad, el frente corre. La hierba con carne encima crece hasta
  cuatro veces más deprisa.
- En el suelo pelado duermen semillas de su zona. Despierta una de cada 600 veces que se mira la celda (una
  mirada cada 25 ticks), y una de cada 100 de ellas es de otro pasto, traída por el viento.

## Genoma: cadenas de genes

Once cadenas de longitud libre (0 a 30): una de órdenes por estímulo, una del cuerpo y una de letras de dieta.

| Cadena | Se activa cuando... |
|---|---|
| `yellow` `green` `blue` `meat` | huele esa comida cerca |
| `mate` | ve a otra de su tipo |
| `alone` | no ve a ninguna de su tipo |
| `prey` | es carnívora y ve un herbívoro |
| `hunter` | es herbívora y ve un carnívoro |
| `nothing` | no hay ninguna otra orden que cumplir |
| `body` | nunca: no son órdenes, sus genes de defensa actúan por estar |

- Órdenes: comer, atacar, dividirse, girar hacia, girar en contra, izquierda, derecha y avanzar. Cada
  una cuesta materia cada vez que se cumple, así que una cadena larga sale cara.
- Cada 12 ticks mira a su alrededor y pone en fila las cadenas activas. Las órdenes se reparten entre
  esos 12 ticks. El gen manda de golpe y el cuerpo gira y frena con suavidad.
- La dieta (`YYGMM`) dice qué digiere. Con la mitad o más de `M` es carnívora: no digiere plantas ni las siente.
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
- Hay escasez: se aprovecha la mitad de la planta y tres cuartos de la carne, y comer cuesta 24, así que
  rebuscar donde casi no queda nada sale a pérdidas.
- Se huele la hierba desde el 3 % de lo que cabe, y lo que no se huele no se come. Por eso pueden arrasar una zona:
  con el umbral en el 15 % siempre quedaba un resto repartido por igual, y las poblaciones no oscilaban.
- Una carnívora gasta en reposo 4 por tick y una herbívora 10: entre presa y presa pasa mucho tiempo.
- Un ataque arranca reserva: dos tercios los traga quien ataca y el resto cae al suelo como carne, para
  quien llegue antes. Solo atacan las carnívoras, y solo a herbívoras.
- Cada gen de defensa reduce a la mitad las heridas y le quita 40 a quien muerde, que puede morir de ello. A
  cambio vivir cuesta 3 más por tick (sobre 10) y cada avance 5 más (sobre 14).
- Envejecer encarece vivir.

## Lo que se ve en el cuerpo

- Flagelo: solo con 6 o más genes de avance en cadenas que pueda sentir, y más largo cuantos más tenga. La
  antepasada tiene 4 y nace sin él. Es solo dibujo: la velocidad la dan las órdenes de avanzar.
- Pinchos en el borde: genes de defensa, más largos cuantos más tenga.
- Cabeza ancha y rojo: carnívora.

## Azar y selección

`Headless <semilla> <ticks> neutral` corre un mundo donde los genes se heredan y mutan pero no hacen
nada. Es la vara de medir: lo que pase igual en él no es selección. `measure.ps1` compara los dos.
Tras 8000 ticks los mundos con selección tienen de 22 a 26 genes por bacteria y los neutros unos 17. La defensa
sigue a la caza: 1,6 por herbívoro donde ya hay cazadores y 0,1 donde aún no (0,6 a 0,9 en los neutros). La fecha
en que aparecen los cazadores varía mucho: hay mundos con apenas ninguno a los 8000 ticks.

## Ficheros

- Motor, sin JavaFX: `Dice`, `Food`, `World`, `Action`, `Stimulus`, `Genome`, `Organism`,
  `Simulation`, `Painter`, `Headless`.
- Ventana: `Evolution`, `WorldView`, `Dashboard`, `Inspector`, `History`, `Theme`.
- La misma semilla da siempre la misma historia, con uno o con varios núcleos.
