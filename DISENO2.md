# Evolution 2

Notas de diseño, 2026-12-22. `DISENO.txt` describe `evolution` y la versión de `v1/`, no esta.

## Idea

Un mundo cerrado, un solo antepasado y ninguna meta. Lo que haya de especies, pastores y cazadores
tiene que salir de ahí.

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

## Genoma: 24 genes de 0 a 1

| Genes | Qué dicen |
|---|---|
| 4 de dieta | Reparto del cuerpo entre amarilla, verde, azul y carne. Suma 1. |
| 14 instintos | Cuánto atrae o repele cada cosa, con hambre y sin ella: las 4 comidas, parientes, presas y amenazas. |
| 3 ritmos | Velocidad al pastar, al explorar y en alarma. |
| 3 de carácter | Agresividad, reserva a la que se divide y cuánto da al hijo. |

- Se digiere `cuota ^ 1,4` de cada planta: el especialista gana al generalista. La carne es `cuota`.
- Mutación: 12 % por gen de un paso pequeño, 0,2 % de sortearlo entero y, por nacimiento, 0,4 % de
  intercambiar dos genes de dieta. Sin ese intercambio casi nunca aparecían carnívoros.

## Vida

- Cada 6 ticks mira en 5 direcciones, suma lo que quiere de cada cosa y va hacia la mejor.
- Moverse cuesta el cuadrado de la velocidad. Envejecer encarece vivir.
- Un ataque convierte reserva de la víctima en carne en el suelo, para quien llegue antes. El daño
  y la probabilidad dependen de la cuota de carne. Nunca se ataca a un pariente.
- Pariente es quien está a menos de 0,22 de distancia genética. Con uno a la vista el hijo es de los
  dos; sin él, es una copia con mutaciones.
- Un recién nacido a más de 0,30 de quien fundó su especie pasa a la más cercana o funda otra.

## Azar y selección

`Headless <semilla> <ticks> neutral` corre un mundo donde los genes se heredan y mutan pero no hacen
nada. Es la vara de medir: lo que pase igual en él no es selección. `measure.ps1` compara los dos.

## Ficheros

- Motor, sin JavaFX: `Dice`, `Food`, `World`, `Genome`, `Species`, `Organism`, `Simulation`,
  `History`, `Painter`, `Headless`.
- Ventana: `Evolution`, `WorldView`, `Dashboard`, `Inspector`, `Theme`.
- La misma semilla da siempre la misma historia, con uno o con varios núcleos.
