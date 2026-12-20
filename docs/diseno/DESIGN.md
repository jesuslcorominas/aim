# Diseño

Maqueta interactiva: canvas «¿Ya soy millonario? — Diseño» (listado, formulario de alta/edición con
confirmación de borrado, estado vacío con notificación).

## Tono

Inspirado en la web de Loterías y Apuestas del Estado, sin usar su logo, su marca ni sus imágenes:
paneles blancos sobre gris azulado, azul institucional en la cabecera y los números, naranja para las
acciones y lo que tiene premio, etiquetas en mayúsculas y esquinas poco redondeadas. Como se parece a
la web oficial, el listado y el estado vacío llevan siempre el aviso «App no oficial, sin relación con
Loterías y Apuestas del Estado».

## Tokens

| Token | Valor | Uso |
|---|---|---|
| `background` | `#F1F4F6` | Fondo |
| `surface` | `#FFFFFF` | Tarjetas, total jugado, hoja inferior |
| `blue` | `#007AC0` | Cabecera, números, chip de importe seleccionado |
| `blue-dark` | `#005A8F` | Títulos y cifras sobre blanco |
| `on-blue-muted` | `#D6E8F5` | Texto secundario sobre la cabecera |
| `orange` | `#FC8606` | Botones principales, total ganado, chip de premio (texto `#2B1600`) |
| `panel` | `#EDF2F6` | Chip sin premio / pendiente |
| `border` | `#CDDEEE` | Borde de tarjetas |
| `text` | `#2E2E2E` | Texto principal |
| `text-muted` | `#505050` | Texto secundario |
| `danger` | `#C62828` | Solo eliminar |
| `live` | `#7CD992` | Punto de "sorteo en curso" |

Tipografía: sans del sistema, números en negrita con espaciado (Public Sans en la maqueta). Radios
8 dp en tarjetas y botones, 4 dp en chips, 28 dp en la hoja inferior.

## Pantallas

1. **Listado**: cabecera con título, botón de comprobar, totales jugado/ganado y estado del sorteo
   ("Sorteo en curso · comprobado hace 2 min"). Tarjeta por número: número, lo jugado, chip de premio
   ("¡Premio! 1.250 €", "Reintegro · 5 €", "Sin premio por ahora", "Pendiente de comprobar") y botones
   de editar y eliminar. Botón flotante "AÑADIR" y aviso de app no oficial al final de la lista.
2. **Añadir / editar**: hoja inferior con el número (5 cifras, teclado numérico), la cantidad y
   atajos 5 €, 10 €, 20 € (décimo) y 200 € (billete). Si el número ya existe, se suma lo jugado.
3. **Eliminar**: diálogo de confirmación.
4. **Vacío**: invitación a añadir el primer número.
5. **Escanear**: icono de cámara en la cabecera y botón «ESCANEAR BOLETO» en el estado vacío. Diálogo
   «Hacer foto» / «Elegir de la galería», aviso «Leyendo el boleto…» y hoja «Revisa el boleto ·
   Participación» con una fila editable (número, juegas, quitar) por número, notas (donativo, total
   sin repartir), «AÑADIR OTRO NÚMERO» y «AÑADIR N».
6. **Notificación**: "¡El 07834 tiene premio!" / "Por tus 20 € te tocan 1.250 €."
