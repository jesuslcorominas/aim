# Diseño

Maqueta interactiva: canvas «¿Ya soy millonario? — Diseño» (listado, formulario de alta/edición con
confirmación de borrado, estado vacío con notificación).

## Tono

Un décimo impreso: papel crema, tinta verde oscura y oro para lo que tiene premio. Los números van en
serif grande con espaciado, como en el billete.

## Tokens

| Token | Valor | Uso |
|---|---|---|
| `paper` | `#FBF7EE` | Fondo |
| `ink` | `#0E3B2E` | Cabecera, botones principales, números |
| `gold` | `#E9C46A` | Total ganado, chip de premio (texto `#2A2005`) |
| `text` | `#1C1B18` | Texto principal |
| `text-muted` | `#5C574B` | Texto secundario (4.5:1 sobre blanco y papel) |
| `border` | `#E8E1D1` | Borde de tarjetas |
| `chip-neutral` | `#EFEBE1` | Chip sin premio / pendiente |
| `danger` | `#B3261E` | Solo eliminar |
| `live` | `#7BD389` | Punto de "sorteo en curso" |

Tipografía: serif del sistema para números y títulos (Fraunces en la maqueta), sans del sistema para
el resto. Radios 14–16 dp en tarjetas y botones, 28 dp en la hoja inferior.

## Pantallas

1. **Listado**: cabecera con título, botón de comprobar, totales jugado/ganado y estado del sorteo
   ("Sorteo en curso · comprobado hace 2 min"). Tarjeta por número: número, lo jugado, chip de premio
   ("¡Premio! 1.250 €", "Reintegro · 5 €", "Sin premio por ahora", "Pendiente de comprobar") y botones
   de editar y eliminar. Botón flotante "Añadir".
2. **Añadir / editar**: hoja inferior con el número (5 cifras, teclado numérico), la cantidad y
   atajos 5 €, 10 €, 20 € (décimo) y 200 € (billete). Si el número ya existe, se suma lo jugado.
3. **Eliminar**: diálogo de confirmación.
4. **Vacío**: invitación a añadir el primer número.
5. **Notificación**: "¡El 07834 tiene premio!" / "Por tus 20 € te tocan 1.250 €."
