# Evolution 2

Notas de diseño, 2026-12-22. `DISENO.txt` describe `evolution` y la versión de `v1/`, no esta.

## Idea

Un mundo cerrado, un solo antepasado con 23 genes que sobre todo come
del pasto más extendido de su mundo y ninguna meta. Lo que se busca es que pasen cosas: islas que estallan,
colonias que arrasan y se hunden, y carnívoros que llegan detrás. Todo lo demás son genes que se copian, se pierden y se
acumulan, y se tienen que poder ver.

## Materia

Todo es la misma materia, en unidades enteras: suelo, semillas, plantas, bacterias y carne. Cada regla la
mueve de un sitio a otro y ninguna la crea ni la destruye, así que el total es siempre el mismo.

- La planta crece tomando suelo, y se lo devuelve al secarse. Las semillas también son materia.
- Vivir y moverse gasta reserva, que vuelve al suelo. Lo que no se digiere también.
- Una herbívora muerta deja su cuerpo y su reserva como carne, que se vuelve abono y al final suelo. Una carnívora
  deja abono directamente: no pueden vivir de sus propios muertos.

## Suelo, semillas y plantas

800 x 800 celdas en un toro, casi todas vacías. Cada una guarda suelo, carne, abono, como mucho una planta y hasta 3
semillas. Al empezar solo hay plantas donde uno de tres mapas suaves pasa de 0,8. El vacío es lo importante: con hierba
en todas partes (así era antes) nadie estallaba ni se hundía. Cada celda se visita una vez cada 25 ticks.

- **Semilla**: vale 10 de materia. En cada visita se pudre el 5 %. Si no hay planta brota una de cada 3 visitas,
  pero solo si alrededor (12 x 12 celdas) hay bastante de los suyos (4500) y nada que le gane, o si tiene debajo mucho
  abono (120). Así una isla crece por la orilla y lo arrasado queda vacío: sus semillas esperan a que vuelva la
  orilla o a que alguien muera encima.
- **Joven** (hasta 150, el 15 %): brota con 50 y crece según su masa, la fertilidad de la celda, el suelo y la
  hierba de alrededor. No siembra: comida entera antes de madurar, no deja nada.
- **Madura**: sigue creciendo y, una de cada tres visitas, deja una semilla alrededor: la mayoría a menos de
  cinco celdas y alguna hasta diez. De esa distancia depende lo deprisa que un pasto invade a otro.
- **Vieja**: pasados entre 1300 y 2700 ticks deja de sembrar y crecer, se vuelve parda y pierde el 12 % por
  visita, que vuelve al suelo, hasta morir.
- **Abono**: la carne no ayuda a nadie mientras es carne. En cada visita un 1,2 % se vuelve abono, y con él la hierba
  crece hasta cuatro veces más deprisa, brota enseguida y nace más grande. Cada visita se pierde un 2 % del
  abono en el suelo. Se ve como tierra parda.
- **Viento**: cada 16 ticks planta una isla de 5 x 5 en cualquier sitio, con el suelo que encuentra. Cada 700 trae además
  una bacteria como la antepasada: así un mundo que se hunde del todo vuelve a empezar.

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

- Todo va deprisa: un bocado limpia 5 x 5 celdas y con dos o tres hay para un hijo, que sale en cualquier dirección. De
  ahí los estallidos radiales. Viven unos 150 ticks de media.
- Cada planta al alcance se muerde con una probabilidad igual a lo que se digiere de ella, y de eso también depende el
  tamaño del bocado (como en `evolution`). Con poca afinidad se come algo, pero las islas de ese color casi no se
  tocan y crecen hasta que aparece un linaje que las aprovecha. Con una barrera fija el mundo oscilaba menos (43 %
  de media en seis semillas, contra 65 %) y las dietas eran más mezcladas (pureza 0,63 contra 0,79).
- Para dividirse hacen falta 2600 de reserva. Con pareja que pueda pagar la mitad, el hijo es de las dos
  y pagan a medias; si no, es una copia con mutaciones. Sin ese reparto el sexo se perdía.
- Hay escasez: se aprovecha la mitad de la planta y tres cuartos de la carne, y comer cuesta 24, así que
  rebuscar donde casi no queda nada sale a pérdidas. Donde no hay nada que morder no se muerde ni se paga. Aprovechar menos de la planta no trae más muertes
  sino menos bacterias, más hierba y ningún cazador: con 0,42 ya hay mundos que casi se apagan.
- Lo que no se huele no se come. Sin genes de olfato se huele la hierba desde el 8 % de lo que cabe, y cada gen
  baja ese límite a la mitad: con dos o más apuran una zona. A cambio, cada uno desperdicia un 15 % de lo
  que se come de las plantas crecidas (600 o más; por debajo de 200, nada): lo pierde, no lo deja para luego. Con un 15 %
  tienen dos o más genes de olfato un 15 % de las herbívoras (de 3 a 32 en ocho semillas); con un 20 %, un 11 %, que es
  lo que da el azar. Además cada gen huele 7 celdas más lejos, hasta 28: es lo que lleva de una isla a otra.
  Con dos o más encuentran también las semillas y se las comen: donde pasan no rebrota nada.
- Una carnívora gasta en reposo 4 por tick y una herbívora 10: entre presa y presa pasa mucho tiempo.
- Un ataque arranca reserva: dos tercios los traga quien ataca y el resto cae al suelo como carne, para
  quien llegue antes. Solo atacan las carnívoras, y solo a herbívoras.
- Cada gen de defensa reduce a la mitad las heridas y le quita 40 a quien muerde, que puede morir de ello. A
  cambio vivir cuesta 3 más por tick (sobre 10) y cada avance 5 más (sobre 14).
- Envejecer encarece vivir.

## Lo que se ve en el suelo

- Planta crecida (600 o más): color entero. Corta (200 o menos): pálida. Entre medias, mezcla. Vieja: oscura y parda.
- Semillas sin planta: un tinte muy tenue de su color. Sin planta ni semillas: negro.
- Encima se ven el abono, pardo muy oscuro, y la carne, morada.

## Lo que se ve en el cuerpo

- Flagelo: solo con 12 o más genes de avance en cadenas que pueda sentir, y más largo cuantos más tenga. La antepasada
  tiene 6. Con él vivir y avanzar cuestan un 20 % menos y se aprovecha un 20 % menos de cada comida: sirve para cruzar
  el vacío, no para quedarse a pastar. En cuatro semillas lo lleva de un 42 a un 80 % de las herbívoras, y sin selección
  un 1 % como mucho; con el umbral en 7 lo tenían casi todas sin que les costase nada.
- Pinchos y antenas: con un solo gen casi no se ven, porque uno suelto sale por azar tanto como por selección (30-55 % de
  las herbívoras en mundos neutros). Con dos (5-16 % por azar) empiezan a verse y se cuentan en el panel, y crecen hasta
  los cinco o seis genes.
- Pinchos en el borde: genes de defensa, más largos cuantos más tenga. Mudos en una carnívora: nadie la muerde.
- Dos antenas: herbívora con genes de olfato, más largas cuantos más tenga. En una carnívora están mudos.
- Color de una herbívora: el de su planta. Si come de dos, uno intermedio: lima (amarillo y verde), cian (verde y azul)
  o malva (amarillo y azul). Blanco solo si come de las tres casi por igual.
- Cabeza ancha: carnívora. Marrón sin genes de ataque (carroñera) y más roja con cada uno, poco con el primero y del
  todo con el cuarto, que es cuando se la cuenta como cazadora. La cabeza también se ensancha.

## Los contadores

El panel cuenta seis modos de vida (`Trait`), por lo que se ve en el cuerpo: herbívoras, carroñeras (carnívoras con menos de
cuatro genes de ataque), cazadoras (cuatro o más), flageladas, defendidas y olfateadoras. Las tres primeras se reparten
a todas; las otras se solapan con ellas. Un clic pone o quita la curva de cada una, todas en la misma escala. El genoma
promedio es el de las que están en alguna casilla encendida. Con el ratón encima de una, es solo el de las suyas, y en
el mundo solo brillan ellas.

## Azar y selección

`Headless <semilla> <ticks> neutral` corre un mundo donde los genes se heredan y mutan pero no hacen
nada. Es la vara de medir: lo que pase igual en él no es selección. `measure.ps1` compara los dos.
Con tres semillas, a los 8000 ticks los mundos con selección tenían de 28 a 37 genes por bacteria y los neutros de 24 a
25,5. Las dietas acaban menos puras que cuando había hierba en todas partes (0,8): sale a cuenta comer de varias.

En diez semillas, de 10000 a 20000 ticks, la población osciló entre un 57 y un 107 % de su media (antes, un 30 %). Uno de
los mundos se vació y volvió a empezar con el viento.

## Ficheros

- Motor, sin JavaFX: `Dice`, `Food`, `World`, `Action`, `Stimulus`, `Genome`, `Organism`,
  `Simulation`, `Trait`, `Painter`, `Headless`.
- Ventana: `Evolution`, `WorldView`, `Dashboard`, `Inspector`, `History`, `Theme`.
- La misma semilla da siempre la misma historia, con uno o con varios núcleos.
