# Evolution 2

Notas de diseño, 2026-12-22. `DISENO.txt` describe `evolution` y la versión de `v1/`, no esta.

## Idea

Un mundo cerrado, un solo antepasado con 19 genes que sobre todo come
del pasto más extendido de su mundo y ninguna meta. Todo lo demás son genes que se copian, se pierden y se
acumulan, y se tienen que poder ver.

## Materia

Todo es la misma materia, en unidades enteras: suelo, semillas, plantas, bacterias y carne. Cada regla la
mueve de un sitio a otro y ninguna la crea ni la destruye, así que el total es siempre el mismo.

- La planta crece tomando suelo, y se lo devuelve al secarse. Las semillas también son materia.
- Vivir y moverse gasta reserva, que vuelve al suelo. Lo que no se digiere también.
- Un muerto deja su cuerpo y su reserva como carne, que se pudre, se vuelve abono y al final suelo.

## Suelo, semillas y plantas

400 x 400 celdas en un toro. Cada una guarda suelo, carne, como mucho una planta y hasta 3 semillas de cualquier
pasto. No hay zonas: el color del suelo es el de las semillas que tiene. Al empezar se siembran 3 por celda, en
manchas de unas 40 celdas: hay que ir de una a otra. Cada celda se visita una vez cada 25 ticks.

- **Semilla**: vale 10 de materia. En cada visita se pudre el 5 %. Si no hay planta, brota una de cada 12 visitas,
  pero solo si su pasto es el que más hierba viva tiene alrededor (12 x 12 celdas) o si no queda ninguna. Así los
  pastos no se mezclan, el arrasado lo invade el vecino, y con tan pocas semillas lo pelado queda pelado un tiempo.
- **Joven** (hasta 150, el 15 %): brota con 50 y crece según su masa, la fertilidad de la celda, el suelo y la
  hierba de alrededor. No siembra: comida entera antes de madurar, no deja nada.
- **Madura**: sigue creciendo y, una de cada tres visitas, deja una semilla alrededor: la mayoría a menos de
  cinco celdas y alguna hasta diez. De esa distancia depende lo deprisa que un pasto invade a otro.
- **Vieja**: pasados entre 1300 y 2700 ticks deja de sembrar y crecer, se vuelve pajiza y pierde el 12 % por
  visita, que vuelve al suelo, hasta morir.
- **Abono**: la carne no ayuda a nadie mientras es carne. En cada visita un 3 % se vuelve abono, y con él la hierba
  crece hasta cuatro veces más deprisa, brota cuatro veces antes y nace más grande. Cada visita se pierde un 2 % del
  abono en el suelo. Se ve como tierra parda.
- **Viento**: a una celda sin planta ni semillas le trae una de cualquier pasto cada 30000 visitas, para que
  ninguno se pierda del todo. De ahí salen islas que crecen poco a poco.

## Genoma: cadenas de genes

Once cadenas de longitud libre (0 a 30): una de órdenes por estímulo, una del cuerpo y una de letras de dieta.

| Cadena | Se activa cuando... |
|---|---|
| `yellow` `green` `blue` `meat` | huele esa comida cerca |
| `mate` | ve a otra de su tipo |
| `alone` | no ve a ninguna de su tipo |
| `prey` | es carnívora y ve un herbívoro |
| `hunter` | es herbívora y ve un carnívoro |
| `nothing` | no huele nada de lo que puede vivir, ni ve presa: es la de irse a otra parte |
| `body` | nunca: no son órdenes, sus genes de defensa y olfato actúan por estar |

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
  rebuscar donde casi no queda nada sale a pérdidas. Donde no hay nada que morder no se muerde ni se paga. Aprovechar menos de la planta no trae más muertes
  sino menos bacterias, más hierba y ningún cazador: con 0,42 ya hay mundos que casi se apagan.
- Lo que no se huele no se come. Sin genes de olfato se huele la hierba desde el 8 % de lo que cabe, y cada gen
  baja ese límite a la mitad: con dos o más apuran una zona. A cambio, cada uno quita un 10 % del bocado a los
  tallos crecidos (600 o más; por debajo de 200, nada). Además cada gen huele 7 celdas más lejos, hasta 28: es lo que lleva de una isla a otra.
  Con dos o más encuentran también las semillas y se las comen: donde pasan no rebrota nada.
- Una carnívora gasta en reposo 5 por tick y una herbívora 12: entre presa y presa pasa mucho tiempo.
- Un ataque arranca reserva: dos tercios los traga quien ataca y el resto cae al suelo como carne, para
  quien llegue antes. Solo atacan las carnívoras, y solo a herbívoras.
- Cada gen de defensa reduce a la mitad las heridas y le quita 40 a quien muerde, que puede morir de ello. A
  cambio vivir cuesta 3 más por tick (sobre 12) y cada avance 5 más (sobre 14).
- Envejecer encarece vivir.

## Lo que se ve en el cuerpo

- Flagelo: solo con 6 o más genes de avance en cadenas que pueda sentir, y más largo cuantos más tenga. La
  antepasada tiene 4 y nace sin él. Es solo dibujo: la velocidad la dan las órdenes de avanzar.
- Pinchos en el borde: genes de defensa, más largos cuantos más tenga.
- Dos antenas: herbívora con genes de olfato, más largas cuantos más tenga. En una carnívora están mudos.
- Cabeza ancha y rojo: carnívora.

## Azar y selección

`Headless <semilla> <ticks> neutral` corre un mundo donde los genes se heredan y mutan pero no hacen
nada. Es la vara de medir: lo que pase igual en él no es selección. `measure.ps1` compara los dos.
Tras 8000 ticks los mundos con selección tienen de 31 a 38 genes por bacteria y los neutros unos 22, y las dietas son
casi puras (0,98 contra 0,56). De olfato, de 1,3 a 2,2 por herbívoro contra 0,3 a 0,4. La defensa solo cuaja donde
lleva tiempo habiendo cazadores.

## Ficheros

- Motor, sin JavaFX: `Dice`, `Food`, `World`, `Action`, `Stimulus`, `Genome`, `Organism`,
  `Simulation`, `Painter`, `Headless`.
- Ventana: `Evolution`, `WorldView`, `Dashboard`, `Inspector`, `History`, `Theme`.
- La misma semilla da siempre la misma historia, con uno o con varios núcleos.
