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
| `warning-panel` | `#FFF1E0` | Fondo del aviso de número repetido, con borde `orange` y texto `#2B1600` (contraste 15,5:1, AA) |
| `text` | `#2E2E2E` | Texto principal |
| `text-muted` | `#505050` | Texto secundario |
| `danger` | `#C62828` | Solo eliminar |
| `live` | `#7CD992` | Punto de "sorteo en curso" |

Tipografía: sans del sistema, números en negrita con espaciado (Public Sans en la maqueta). Radios
8 dp en tarjetas y botones, 4 dp en chips, 28 dp en la hoja inferior.

## Pantallas

1. **Listado**: cabecera con título, botón de comprobar, totales jugado/ganado y estado del sorteo
   ("Sorteo en curso · comprobado hace 2 min"). Encima de la lista, «MIS NÚMEROS · N» y, a su
   derecha, el selector de orden: texto pulsable «Premio ▾» (`blue-dark`, negrita, 13 sp, área
   táctil de 48 dp) que abre un menú con «Número», «Cantidad jugada» y «Premio»; la opción activa va
   en negrita y con ✓. Número ordena de menor a mayor; cantidad jugada y premio, de mayor a menor, y
   en premio los «Pendiente de comprobar» van al final. Los empates se ordenan por número. Por
   defecto ordena por premio y la elección se guarda en el móvil. Tarjeta por número: número, lo jugado, chip de premio
   ("¡Premio! 1.250 €", "Reintegro · 5 €", "Sin premio por ahora", "Pendiente de comprobar") y botones
   de editar y eliminar. Botón flotante "AÑADIR" y aviso de app no oficial al final de la lista.
   **Cara trasera**: un toque en la tarjeta la gira sobre su eje vertical (400 ms) y otro la devuelve;
   solo hay una girada a la vez. Detrás, en la misma caja: a la izquierda la foto en miniatura (72 dp,
   radio 6 dp) o el hueco «Sin imagen» (`panel`) con el icono de cámara, que la abre; en el centro las
   notas (13 sp, `blue-dark`, hasta 3 líneas) o «Añade una nota», que abren la hoja de edición; a la
   derecha el menú de la foto (⋮: «Hacer otra foto», «Elegir de la galería», «Quitar foto» en
   `danger`, con confirmación) y el botón de volver. **Foto a pantalla completa**: fondo negro, la foto
   ajustada sin zoom y una cruz para cerrar; también se cierra con atrás.
2. **Añadir**: el botón «AÑADIR» (y «AÑADIR MI PRIMER NÚMERO» en el estado vacío) abre la hoja
   «Añadir número» con tres opciones: «HACER FOTO DEL BOLETO», «ELEGIR FOTO DE LA GALERÍA» y
   «ESCRIBIRLO A MANO». La foto está donde se busca para añadir, no escondida en la cabecera.
   Debajo, la casilla «Usar siempre esta forma»: marcada, la opción elegida queda fijada, el botón
   dice cuál es («AÑADIR CON FOTO», «AÑADIR DE GALERÍA», «AÑADIR A MANO») y un toque va directo.
   Una pulsación larga en el botón la olvida y vuelve a mostrar las opciones. Se guarda en el móvil.
   **Añadir / editar a mano**: hoja inferior con el número (5 cifras, teclado numérico, con el foco
   puesto al añadir), la cantidad y atajos 5 €, 10 €, 20 € (décimo) y 200 € (billete). Si el número
   ya existe se suma lo jugado, y mientras se escribe un aviso lo dice sin bloquear: panel naranja
   suave (`warning-panel`) con borde `orange` y texto `#2B1600`, para que no se lea como una ayuda
   más. «Ya tienes el 44476 con 5 €: se sumarán 20 € y quedará en 25 €.» Al editar, si el nuevo
   número ya es de otro de la lista, el aviso lo dice antes de guardar. Debajo, «Notas» (texto libre de
   hasta 500 caracteres, de 2 a 5 líneas, con el contador «N/500»). Si no cabe sobre el teclado, la hoja
   se desplaza.
3. **Eliminar**: diálogo de confirmación.
4. **Vacío**: invitación a añadir el primer número.
5. **Escanear**: desde la hoja «Añadir número». Aviso «Leyendo el boleto…» y hoja «Revisa el boleto ·
   Participación» con una fila editable (número, juegas, quitar) por número, notas (donativo, total
   sin repartir), «AÑADIR OTRO NÚMERO» y «AÑADIR N». Bajo cada fila, el mismo aviso si el número ya
   está en la lista o más arriba en el mismo boleto.
6. **Sorteos anteriores**: se abre con el icono de reloj de la cabecera del listado, que solo aparece
   si hay algún año archivado. Cabecera con flecha de volver y, por cada año, del más reciente al más
   antiguo: «SORTEO DE 2026», los totales jugado y ganado y las mismas tarjetas del listado sin botones
   de editar ni eliminar, en el orden elegido en el listado. Un número que nunca se comprobó dice «Sin
   comprobar». Si la última comprobación fue antes de que terminara el sorteo, una nota avisa de que
   pueden faltar premios.
7. **Premios mayores**: se abre con el icono de trofeo de la cabecera del listado (delante del de
   sorteos anteriores), que solo aparece cuando hay un resumen de los premios mayores del sorteo en
   curso. Es un popup sobre el listado, sin aspa: se cierra con atrás o tocando fuera. Cabecera `blue`
   con «Premios mayores» y el año del sorteo. Debajo, cuatro bloques separados por una línea `border`:
   «El Gordo»; «Segundo premio» y «Tercer premio» en dos columnas; «Cuartos premios», y «Quintos
   premios» en una rejilla de cuatro columnas. Cada bloque lleva el título (`blue-dark`, negrita), los
   números en recuadros `surface` con la tipografía de los números (`blue`; el Gordo, el más grande) y
   el importe por décimo una vez («400.000 € al décimo», `text-muted`). Cuartos y quintos van de menor a
   mayor; los que no han salido, al final, como «-----» en `text-muted`. Un número que el usuario juega
   va en un recuadro `orange` con texto `on-orange`; el lector de pantalla añade «Lo juegas». Aviso de
   app no oficial al final. Si no cabe, el contenido se desplaza bajo la cabecera.
8. **Notificación**: "¡El 07834 tiene premio!" / "Por tus 20 € te tocan 1.250 €."

## Icono

Un bombo dorado de lotería, con sus soportes y su peana, y delante un décimo inclinado: viñeta de
bloques de color, cinco minibombos dorados donde iría el número, líneas doradas en lugar de textos,
código de barras esquemático y talón troquelado con un check. No lleva cifras reales, estrellas ni
emblemas.

- **Colores:** dorados `#E8B84A`, `#D9A93A` y `#C8962A` con trazo `#A6761A`; papel `#FBF6E9` con borde
  `#C9B27A`; viñeta `#2F4C7A`, `#8E3B2E` y `#E9D7A8`. Fondo del icono adaptativo: blanco `#FFFFFF`.
- **Zona segura:** el dibujo cabe en el círculo de 66 dp del icono adaptativo, así que no se corta con
  máscara circular.
- **Capa monocroma:** propia, con las siluetas del bombo y del décimo y los cinco minibombos como
  huecos, para los iconos temáticos de Android.
- **Fuente:** la geometría está en `distribution/play/tools/play_icon.py`, que genera los dos
  VectorDrawable (`ic_launcher_foreground.xml` y `ic_launcher_monochrome.xml`); `play_render.py`
  dibuja con ella el icono de 512×512 de la ficha. Los XML están marcados como generados: se edita el
  script, no los XML.
