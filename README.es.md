# Fiche

[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)
[![](https://img.shields.io/badge/powered_by-dsh-4D6BFE?style=flat-square&logo=deepseek&logoColor=white)](https://github.com/deepseek-ai/deepseek-harness)
[![CI](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml/badge.svg)](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml)

[简体中文](README.md) | [English](README.en.md) | **Español** | [Français](README.fr.md)

<img src="docs/icon.svg" width="96" align="right" alt="Icono de Fiche" />

Guarda tus mazos de Anki (`.apkg`) en una ficha limpia.

Fiche es una aplicación independiente de tarjetas de estudio (flashcards) nativa para Android (Kotlin + Jetpack Compose + Material3): **importa localmente archivos `.apkg`, reorganiza la maquetación según el rol de cada campo y programa las revisiones con FSRS-6**, y admite **respuestas a preguntas de opción múltiple, migración compatible con Anki que conserva el progreso de estudio, copias de seguridad restaurables y estadísticas / biblioteca de tarjetas por paquete**. El nombre proviene de la palabra francesa *fiche* (ficha). Por defecto no se conecta a internet ni guarda credenciales de AnkiWeb / AnkiHub; solo abre la red o el navegador cuando el usuario pulsa activamente los botones de actualización / descarga, Star o enlaces externos.

Versión actual: **v1.1.0** (Android 13+, GPL-3.0)

<p>
  <img src="docs/screenshots/home.png" width="200" alt="Inicio: paquetes → volúmenes → mazos (tres accesos en la parte inferior)" />
  <img src="docs/screenshots/stats.png" width="200" alt="Estadísticas: aprendidas hoy / revisiones y previsión de revisiones futuras" />
  <img src="docs/screenshots/stats-history.png" width="200" alt="Estadísticas: curva de aprendizaje de los últimos 30 días" />
  <img src="docs/screenshots/settings-star.png" width="200" alt="Ajustes: Acerca de y actualizaciones (incluye Dar una estrella a Fiche) por encima de las operaciones peligrosas" />
  <img src="docs/screenshots/note-detail.png" width="200" alt="Biblioteca de tarjetas: detalle de tarjeta de solo lectura" />
  <img src="docs/screenshots/custom-fields.png" width="200" alt="Ajustes del paquete: campos integrados y campos personalizados agrupados" />
  <img src="docs/screenshots/card-custom-fields.png" width="200" alt="Tarjeta de estudio" />
  <img src="docs/screenshots/font.png" width="200" alt="Interruptores de fuente personalizada para la interfaz / las tarjetas" />
</p>

## Qué es y qué no es

La interfaz de tarjetas de AnkiDroid depende de WebView para renderizar el HTML/CSS/JS de las plantillas del usuario. Fiche no es un motor de plantillas: **al importar, divide cada nota en roles de campo y la vuelve a maquetar con componentes nativos de Compose**. Por eso es más limpio y controlable, pero también implica que **hay pérdida de información**.

- **Es**: una herramienta de lectura sin conexión y de repaso con tarjetas para `.apkg`; tras importar, asigna automáticamente los campos integrados y los campos originales sin coincidencia se convierten cada uno en un campo personalizado (mapeo uno a uno); admite fuentes y temas personalizados, estadísticas de estudio locales; incluye comprobación de actualizaciones y descarga del APK.
- **No es**: un sustituto completo de Anki ni un cliente de sincronización automática; no renderiza plantillas / CSS / JS de Anki; no incluye sincronización con cuentas de AnkiWeb / AnkiHub, ni IA, suscripciones o anuncios.

## Funciones

- **Estadísticas y biblioteca de tarjetas con filtro por paquete** (v1.1.0): cuando hay varios paquetes, en la parte superior de Estadísticas y de la Biblioteca de tarjetas aparece una barra de filtro con «Todos los paquetes + cada paquete»; los datos de hoy, la previsión futura y la curva de aprendizaje de Estadísticas, así como la lista de mazos, las notas desplegadas y los resultados de búsqueda de la Biblioteca de tarjetas, solo cuentan o muestran el paquete seleccionado; la selección se guarda en el dispositivo y se mantiene tras reiniciar; si se elimina el paquete, se vuelve automáticamente a Todos.
- **Migración compatible con Anki que conserva el progreso** (v1.1.0):
  - **Exportación**: Ajustes → Copia de seguridad → «Exportar paquete compatible con Anki .apkg», o Ajustes del paquete → Copia de seguridad → «Exportar el .apkg de este paquete (con progreso de estudio)». Escribe el contenedor oficial heredado de Anki (meta=2, `collection.anki21`, schema 11) con `models/decks/cards/revlog` estándar, incluidos fecha de vencimiento, intervalo, ease, reps/lapses, estado de suspensión y registro de revisiones, y escribe el estado de memoria FSRS de Anki (`s`/`d`) en `cards.data`; los medios se incluyen también.
  - **Verificación con Anki oficial**: al importar el paquete con el backend oficial de Python `anki` y activar `with_scheduling=True`, se conservan type / queue / due / ivl / factor / reps / lapses de las tarjetas de revisión y el revlog. El script de reproducción está en `tools/validate_export_with_anki.py`.
  - **Importación**: lee `crt` y las columnas de programación de Anki: las tarjetas de revisión restauran su fecha de vencimiento según el «día de creación + días de due» de Anki, las tarjetas en aprendizaje / reaprendizaje restauran su vencimiento, y se analiza el revlog de Anki para reconstruir el historial de estadísticas; si `cards.data` tiene FSRS `s`/`d`, se usan directamente; las tarjetas nuevas se importan como no aprendidas.
  - **Reimportación exacta de paquetes exportados por Fiche**: los `.apkg` exportados por Fiche incluyen además `fiche_progress.json` (Anki ignora esa entrada); al importarlos de nuevo en Fiche se restauran el estado FSRS exacto, `suspended`, el registro de revisiones, el mapeo de campos ajustado, la configuración del paquete y el alias; al reimportar tarjetas existentes se sigue priorizando el progreso local, y el registro se deduplica por tarjeta / hora / calificación.
  - La vista previa de importación y la pantalla de finalización muestran «Incluye progreso de estudio y mapeo de campos de Fiche», la cantidad de tarjetas con progreso de estudio importado y el número de registros de revisión.
- **Copia de seguridad y restauración** (v1.1.0): Ajustes → Copia de seguridad permite exportar un `.zip` restaurable (`fiche.db` + `media/` + manifiesto `fiche-backup.json`); «Restaurar desde copia de seguridad .zip» comprueba primero el archivo, la integridad de la base de datos y la versión de la copia, y muestra el número de paquetes / tarjetas / registros de revisión; tras la confirmación del usuario sustituye por completo la base de datos y los medios, guarda antes una copia de reversión automática y, si falla cualquier paso, revierte y vuelve a abrir los datos originales. Las copias de esquemas antiguos (p. ej. v5) se migran automáticamente a v6 al restaurarse.
- **Vía de migración AnkiWeb / AnkiHub** (v1.1.0): la sincronización de AnkiWeb y la suscripción de AnkiHub usan sus propios protocolos no públicos; Fiche **no guarda contraseñas de cuentas ni se hace pasar por cliente de sincronización**. En Ajustes hay una tarjeta «AnkiWeb / AnkiHub»: permite importar un `.apkg` compatible procedente de AnkiWeb / AnkiHub para restaurar el progreso, y ofrece el flujo puente de exportar en un clic un `.apkg` con progreso → importar en Anki / AnkiDroid (marcando incluir información de programación) → sincronizar con AnkiWeb, además del acceso a los sitios oficiales. Más información en [docs/ankiweb-ankihub.md](docs/ankiweb-ankihub.md).
- **Preguntas de opción múltiple** (v1.1.0): se añade el formato `Opción múltiple`, que reconoce automáticamente estructuras habituales de mazos: un único campo `Options` (separado por saltos de línea / `<br>`, con la opción correcta marcada con `*` / `✓` / `[x]`, etc.), `Options` + `Correct Answer` / `Answers` (letra, texto completo de la opción o máscara de bits `0/1`), o campos de opciones independientes `A..J` / `Option 1..N` + campo de respuesta. En la página de estudio se selecciona primero (con soporte de selección múltiple) → «Enviar respuesta» corrige al instante y muestra la opción correcta y la explicación → después se califica con las cuatro teclas de FSRS-6; el detalle en la biblioteca de tarjetas muestra la opción correcta. Si el reconocimiento falla, se vuelve automáticamente al formato normal. Las muestras del estudio y el análisis están en [docs/mcq-analysis.md](docs/mcq-analysis.md).
- **README multilingüe, insignias y CI/CD** (v1.1.0): al inicio del README se añaden la insignia de licencia GPL-3.0, la insignia oficial `powered by dsh` y la insignia de estado de CI; se ofrecen tres traducciones completas: [English](README.en.md) / [Español](README.es.md) / [Français](README.fr.md); GitHub Actions ejecuta automáticamente todas las pruebas unitarias, compila el APK debug y, al empujar etiquetas `v*`, firma con Secrets y publica el APK de Release.
- **Importación de `.apkg`**: admite exportaciones oficiales modernas (`collection.anki21b`, schema 18), exportaciones oficiales heredadas (`collection.anki21`) y exportaciones de terceros (genanki, etc., `collection.anki2`). La vista previa de importación muestra el formato del paquete, los mazos, los tipos de nota y el resultado de la coincidencia automática de campos (los campos sin coincidencia se crean automáticamente como campos personalizados); si es el mismo paquete y los campos originales no han cambiado, al reimportar **se reutiliza el mapeo de campos guardado**. Deduplicación por `guid`: al reimportar solo se actualiza el cuerpo y **se conserva el progreso de revisión existente**; la descompresión de medios incluye protección contra directory traversal.
- **Paquete → volumen → mazo** (v0.7.0)
  - En la ruta del mazo, la primera subcarpeta bajo el nombre del paquete es el **volumen** (p. ej. `西语速通 ELE A1A2::A1`, `::A2`); la página de inicio muestra tres niveles, y tanto paquetes como volúmenes se pueden plegar de forma independiente, con el estado de plegado persistente para que se mantenga al volver a abrir.
  - Los paquetes con solo mazos directos de un nivel no muestran niveles innecesarios; dentro de un volumen los mazos se muestran sangrados con la ruta interna del volumen y conservan el nombre de hoja.
  - **Renombrar paquete**: fila del paquete en Inicio → Ajustes → «Renombrar». Solo cambia el nombre visible en Fiche, no la ruta del mazo, y no afecta al progreso de estudio, la configuración del paquete ni la deduplicación de importación; en Ajustes del paquete se indica el «Nombre original»; dejarlo vacío o pulsar «Restaurar nombre original» lo restaura; al reimportar el mismo `.apkg` se sigue asignando a este paquete.
  - **Localización automática del vencimiento más reciente**: al arrancar en frío, entre las tarjetas vencidas **ya revisadas** encuentra la de vencimiento más reciente, despliega automáticamente su paquete y su volumen y se desplaza al mazo correspondiente, que muestra la insignia «Vencimiento más reciente»; los mazos nunca estudiados (todas tarjetas nuevas) no muestran esta marca. Al volver a Inicio desde la página de estudio, los ajustes del paquete o la biblioteca de tarjetas se mantiene la posición de desplazamiento anterior.
- **Modelo de campos y mapeo uno a uno** (v0.8.0)
  - 13 categorías integradas: 6 roles fijos (`Entrada / Definición / Traducción / Ejemplo / Pronunciación / Imagen`) + 7 categorías adicionales (`Categoría gramatical / Sinónimo / Antónimo / Colocación / Forma / Etimología / Nota`); la clase «Adicional» de v0.6 se ha eliminado.
  - **Coincidencia automática al importar, mapeo uno a uno**: cada campo original se asigna exactamente a un destino: una categoría integrada, un campo personalizado o «No usado». Ni las categorías integradas ni los campos personalizados pueden ser compartidos por dos campos originales.
  - Al importar se puntúan los alias para asignar automáticamente las categorías integradas: los campos que coinciden se conservan; **todos los campos restantes sin coincidencia se crean automáticamente como campos personalizados con el mismo nombre** (p. ej. «Traducción del ejemplo», «Forma base», «Cambio irregular», «Fuente» forman cada uno su propio bloque); si ningún campo coincide con Entrada, el primer campo no usado se establece como Entrada.
  - **Ajuste directo en Ajustes del paquete**: bajo «Campos de anverso y reverso» hay dos bloques, «Mostrar en anverso» y «Mostrar en reverso», cada uno con los grupos «Campos integrados» y «Campos personalizados»; **pulsar** un campo alterna si se muestra en esa cara, y **mantener pulsado** abre la edición del mapeo de ese campo: cambiarlo a otra categoría integrada, convertirlo en campo personalizado (con nombre visible opcional) o eliminar el mapeo. Al cambiar a una categoría integrada ocupada, ambas se intercambian (cuando el campo actual también es integrado) o el campo ocupado pasa a «No usado».
  - «＋ Añadir campo personalizado» permite elegir directamente cualquier campo original para crear un campo personalizado; los campos originales cuyo mapeo se eliminó se guardan en la sección «Campos eliminados» y se restauran con un toque. Eliminar un mapeo no borra los datos del campo original importado.
  - Se pueden cambiar varios tipos de nota en la parte superior de Ajustes del paquete; tras aplicar el mapeo se reescribe el cuerpo de ese tipo de nota según `notes.raw_fields`, **sin cambiar las tarjetas ni el progreso de revisión**.
- **Formatos**: `Tarjeta de vocabulario` / `Tarjeta de preguntas y respuestas` / `Tarjeta de completar huecos` / `Opción múltiple` / `Tarjeta de campos` (lista completa de campos como respaldo).
- **Ajustes del paquete** («Ajustes» a la derecha de la fila del paquete en Inicio): orden de estudio (secuencial / aleatorio), dirección de estudio (ver palabra → recordar significado / ver significado → recordar palabra), campos de anverso y reverso (interruptores de visualización personalizados, cambio de formato, edición de mapeo con pulsación larga, añadir campo personalizado), copia de seguridad (exportar `.apkg` con progreso de un solo paquete), operaciones peligrosas → eliminar paquete.
- **Revisión**: programación FSRS-6 (alineada con py-fsrs, con pruebas unitarias de secuencia dorada); calificación con cuatro teclas (Otra vez / Difícil / Bien / Fácil) con previsualización del intervalo; intervalos de calificación personalizados (minutos / horas / días); deslizar un mazo hacia la izquierda: «↻ Reiniciar / ✓ Aprendido».
- **Estadísticas** (v0.10.0, «Estadísticas» en la navegación inferior):
  - **Hoy**: aprendidas hoy (tarjetas cuya primera revisión ocurre hoy), revisadas hoy (tarjetas ya estudiadas antes y revisadas de nuevo hoy), días de racha; debajo se listan las calificaciones de hoy, las pendientes de revisar ahora, las tarjetas nuevas por aprender y el total aprendido / total de calificaciones.
  - **Previsión de revisiones futuras**: según el próximo vencimiento de las tarjetas aprendidas, suma cuántas tarjetas hay que revisar cada día en los próximos 7 / 14 / 30 días (gráfico de barras; las vencidas se suman a hoy); las tarjetas nuevas por aprender (nunca revisadas) se cuentan aparte y no se mezclan en la previsión: entran en la programación cuando se empieza a estudiarlas.
  - **Curva de aprendizaje**: gráfico de doble línea «aprendidas / revisadas» de los últimos 7 / 14 / 30 días (dibujado con Canvas, con colores según el tema claro / oscuro); una misma tarjeta el mismo día solo cuenta una vez, y las calificaciones se cuentan por separado.
  - Todo se calcula en el dispositivo con la función pura `StudyStatsCalculator` a partir de `revlogs` y `cards.due / last_review`, sin escribir bases de datos adicionales ni conectarse a la red.
- **Interfaz multilingüe** (v1.0.0): incluye cinco juegos de textos de interfaz: chino simplificado / English / Français / Русский / Español; en «Ajustes → Idioma» se puede cambiar o elegir «Seguir el sistema» (coincide con el idioma del sistema; los idiomas desconocidos usan inglés); los títulos de campos integrados de las tarjetas, los botones de calificación, la previsualización de intervalos y los errores de comprobación de actualizaciones y descarga también cambian con el idioma; los textos de la interfaz usan de forma uniforme «mazo».
- **Colores de tema independientes para claro / oscuro** (v1.0.0): en «Ajustes → Apariencia» se puede elegir por separado el color del tema en modo claro y oscuro (índigo / verde azulado / esmeralda / ámbar / frambuesa / violeta / azul cielo); `ThemePalette` deriva toda la paleta Material 3 a partir del color semilla (primary / container / surface / outline, etc.); con «Seguir el sistema» se usa automáticamente el color correspondiente según el modo claro u oscuro.
- **Eliminar paquete** (v0.8.0): Ajustes del paquete → Operaciones peligrosas → «Eliminar este paquete»; tras una segunda confirmación se eliminan permanentemente todos los volúmenes, mazos, notas, tarjetas y registros de revisión del paquete, así como su nombre renombrado, mapeo de campos, configuración de visualización y estado de plegado; los demás paquetes y la configuración global no se ven afectados y los archivos multimedia no se limpian automáticamente.
- **Biblioteca de tarjetas (solo lectura, v0.9.0)**: búsqueda (entrada / definición / traducción / ejemplo / campos adicionales / etiquetas); navegación plegable paquete → mazo para explorar mazos y notas; al tocar una nota se abre el **«Detalle de tarjeta» de solo lectura**: renderiza el anverso y el reverso de cada tarjeta según la configuración actual del paquete y muestra su estado de estudio. No permite editar notas, eliminarlas ni reiniciar el progreso de una tarjeta: para modificar el contenido, vuelve a editarlo en Anki u otra herramienta y reimporta (se conserva el progreso aprendido).
- **Botón de importación que se oculta automáticamente** (v0.9.0): el botón «Importar .apkg» de la esquina inferior derecha de Inicio se repliega al desplazar la lista hacia abajo y reaparece al desplazar hacia arriba o volver al principio; en el estado vacío solo queda el botón centrado «Elegir archivo .apkg».
- **Apariencia**: seguir el sistema / claro / oscuro; **fuente personalizada** (`.ttf` / `.otf`) que se puede aplicar **por separado a la interfaz de la aplicación o al contenido de las tarjetas** (dos interruptores independientes, ambos activados por defecto; si ambos están desactivados, se conserva la fuente pero se muestra con la predeterminada del sistema); si la fuente está dañada o no se puede analizar, se vuelve automáticamente a la fuente del sistema con un aviso.
- **Datos locales**: exportar / restaurar copia de seguridad `.zip`, borrar todos los datos (conservando tema, fuente, intervalos de calificación y configuración de paquetes).
- **Descarga y actualizaciones**: Ajustes → Acerca de y actualizaciones (situado encima de «Operaciones peligrosas») → «Descargar y actualizar». Comprueba manualmente la última versión de GitHub Releases, descarga el `.apk` dentro de la aplicación y guía la instalación; incluye la dirección del repositorio y el acceso a la página de versiones. **Si la conexión directa a GitHub falla o hay límite de peticiones, se usan automáticamente espejos alternativos** (`gh-proxy.org` / `gh-proxy.com` / `ghfile.geekertao.top`): tanto la comprobación de actualizaciones como la descarga del APK recurren automáticamente a ellos, y la interfaz indica «Información de actualización obtenida mediante un espejo alternativo» / «· Espejo alternativo». En la misma tarjeta hay un botón «Dar una estrella a Fiche» (abre el repositorio de GitHub en el navegador del sistema), con el texto «¡Dale una estrellita, gracias, miau!».

## Alcance y limitaciones

Esta sección explica lo que Fiche **no hace** o **no garantiza** explícitamente, para evitar malentendidos.

### Importación y renderizado

| Elemento | Descripción |
| --- | --- |
| Plantillas / CSS / JS | **No se usan en absoluto**. Las plantillas de nota de Anki (Front/Back Template) y las hojas de estilo se ignoran al importar; Fiche vuelve a maquetar las tarjetas según el mapeo de campos y el formato, no es una réplica píxel a píxel de las tarjetas de Anki. |
| Lógica de plantillas | No ejecuta plantillas condicionales de Anki (`{{#Field}}`), filtros (aparte de `{{cloze:...}}`) ni scripts personalizados. |
| Varias plantillas por tipo de nota | Se fusionan en un mismo formato; `ord` solo se usa en las tarjetas de completar huecos para elegir el índice del hueco. |
| Tipos de nota | Solo se guardan los tipos de nota usados por **notas importadas**; los mazos / tipos de nota / plantillas no importados no aparecen en Fiche. |
| Reducción de HTML | Solo se conserva un subconjunto semántico: párrafos, encabezados, negrita / cursiva, listas, citas, código, imágenes y saltos de línea; `[sound:]` se extrae a una zona de audio; LaTeX se muestra como texto monoespaciado; las etiquetas desconocidas, scripts y estilos en línea se descartan. |
| Medios | Se extraen y muestran imágenes y audio; otros tipos de medios solo se guardan y no se muestran. |
| Oclusión de imágenes (Image Occlusion) | Sin soporte específico; se tratan como campos / imágenes normales. |
| Opción múltiple | Soporta respuesta nativa y corrección instantánea con las convenciones de campos habituales; no ejecuta JS de plantillas, no aleatoriza el orden de las opciones, muestra las opciones como texto plano y no implementa puntuación parcial; si una convención privada no se reconoce, se vuelve automáticamente al formato normal (véase [docs/mcq-analysis.md](docs/mcq-analysis.md)). |
| `.colpkg` (copia de la colección de Anki) | **Sin soporte garantizado**; usa los paquetes de mazos `.apkg` exportados. |
| Paquetes enormes | El análisis se realiza en la memoria del teléfono; no hay optimización en streaming para paquetes de cientos de MB. |

### Programación y revisión

| Elemento | Descripción |
| --- | --- |
| Algoritmo de programación | Tras importar, Fiche programa todas las tarjetas con su **FSRS-6** integrado. Se restauran las fechas de vencimiento de revisión de Anki (día de `crt` + `due`), los vencimientos de aprendizaje, `reps/lapses` y el estado de suspensión; si `cards.data` tiene FSRS `s`/`d`, se usan directamente; si no, se aproximan la estabilidad / dificultad a partir de `ivl` y ease. Después de importar, Fiche sigue programando con su propio FSRS-6 y **no se garantiza que los vencimientos coincidan con los de Anki** en adelante. |
| Escritura de vuelta | Admite exportar un **`.apkg` compatible con Anki** (con columnas de programación, estado de memoria FSRS `cards.data`, revlog y medios), que se puede importar en Anki / AnkiDroid y sincronizar con AnkiWeb; no hace sincronización automática con AnkiWeb, no inicia sesión en AnkiHub ni escribe directamente en la colección de Anki existente en el dispositivo. |
| Opciones de mazo | No lee las opciones de mazo de Anki como límite diario de tarjetas nuevas, límite de revisiones, pasos de aprendizaje o bonus de facilidad; Fiche usa sus propios parámetros FSRS-6 por defecto y sus intervalos fijos de calificación opcionales. |
| Mazos filtrados / dinámicos | Se importan solo como mazos normales; no se recalculan las condiciones del filtro. |
| Edición de notas | La biblioteca de tarjetas es de solo lectura: permite buscar y navegar tarjetas, pero no modificar el cuerpo de las notas, las etiquetas ni reiniciar el progreso de una tarjeta dentro de la aplicación; si necesitas cambios, edítalos en Anki u otra herramienta y reimporta (se conserva el progreso aprendido). |
| Gestión de tipos de nota / mazos | No admite crear mazos, mover tarjetas ni fusionar mazos dentro de la aplicación; la estructura de mazos proviene del `.apkg` importado. |
| Restauración de copias | Admite exportar y restaurar `.zip` (base de datos + medios + manifiesto); la restauración sustituye por completo todos los paquetes, el progreso, los medios y la configuración del dispositivo, requiere segunda confirmación y revierte si falla. La copia **no incluye los archivos de fuente personalizados** ni el APK descargado; no implementa copias automáticas en la nube. |
| AnkiWeb / AnkiHub | No implementa inicio de sesión, sincronización automática ni suscripción a mazos compartidos (ninguno de los dos tiene una interfaz pública estable para copias de terceros); ofrece importación y exportación bidireccional de `.apkg` con progreso + flujo puente con Anki / AnkiDroid oficial, véase [docs/ankiweb-ankihub.md](docs/ankiweb-ankihub.md). |

Criterios de las estadísticas (v1.1.0):

- «Aprendidas hoy» = número de tarjetas cuya primera revisión ocurre hoy (varias calificaciones el mismo día solo cuentan una vez); «Revisadas hoy» = número de tarjetas calificadas al menos una vez hoy y cuya primera revisión es anterior a hoy; «Calificaciones de hoy» = número de filas de `revlogs` de hoy. La curva histórica se agrega día a día con el mismo criterio.
- La previsión solo cuenta tarjetas ya revisadas (`last_review` no vacío) y no suspendidas, contando según el día natural local en que cae `due`; las vencidas antes de hoy se suman todas a hoy; las que caen fuera de la ventana no se muestran. Las tarjetas nuevas nunca revisadas no entran en la previsión; solo se muestra su cantidad como «Tarjetas nuevas por aprender».
- «Racha» = número de días consecutivos con registros de revisión hacia atrás desde hoy (o desde ayer si hoy aún no se ha revisado); no haber revisado hoy no rompe la racha de inmediato.
- Al seleccionar un paquete concreto, todas las estadísticas anteriores solo agregan las tarjetas y registros de los mazos de ese paquete (`nombre del paquete` y `nombre del paquete::…`); con «Todos los paquetes» se agrega globalmente.

### Mapeo de campos y campos personalizados

- La suposición por alias es solo una comodidad: los alias en inglés solo permiten coincidencia por subcadena con longitud ≥ 4, y los alias en chino con longitud ≥ 3; si la suposición falla, basta con mantener pulsado el campo en Ajustes del paquete para cambiar el mapeo manualmente (la vista previa de importación solo muestra el resultado de la coincidencia automática y ya no permite editarlo allí).
- **Estrictamente uno a uno**: cada campo original corresponde solo a un destino (categoría integrada, campo personalizado o no usado); cada categoría integrada y cada campo personalizado puede ser usado por como máximo un campo original. Al cambiar un campo a una categoría integrada ya ocupada: si él mismo era una categoría integrada, ambos se intercambian; si no, el campo ocupado pasa a «No usado».
- El cuerpo de los campos personalizados se guarda en `notes.extras` con la clave de categoría `key` (id del campo personalizado); las categorías adicionales integradas también llevan `key` (nombre del rol). Tras eliminar un mapeo, el campo deja de aparecer en la tarjeta, pero el valor del campo original sigue guardado en `notes.raw_fields`; al restaurar el mapeo o cambiarlo a otro destino, el cuerpo se regenera automáticamente.
- Modificar el mapeo reescribe inmediatamente los campos y `extras` de todas las notas de ese tipo de nota (según el `raw_fields` guardado), **sin cambiar las filas de tarjetas ni el progreso de revisión**.
- **Migración de schema v5 → v6**: se añade `choice_spec` a `note_types` y `choice` a `notes`; al actualizar una base de datos antigua se añaden primero las columnas (comprobación idempotente) y luego se ejecuta la migración de mapeo v4→v5, sin cambiar las tarjetas ni el progreso existentes.
- **Migración de schema v4 → v5** (se ejecuta automáticamente en la primera apertura tras actualizar desde una versión antigua): los antiguos campos «Adicional» (`EXTRA`) y todos los campos personalizados no deshabilitados / no eliminados pasan a ser campos personalizados independientes; las categorías integradas deshabilitadas, los campos personalizados eliminados y `EXTRA` deshabilitado pasan a «No usado»; los campos duplicados en una misma categoría integrada (salvo el primero) pasan a campos personalizados; las claves de anverso/reverso de `package_config` se reescriben a los nuevos ids de campos personalizados, y los `extras` de notas antiguas se reescriben según el nuevo mapeo. Se conserva el nombre visible de los campos personalizados de v4 (p. ej. `Conjugacion`).
- **Eliminar paquete** borra todos los mazos, tarjetas, registros de revisión, notas huérfanas, `note_types`, configuración del paquete y alias de renombrado de ese paquete, y limpia el estado de plegado de Inicio; los archivos multimedia extraídos y la configuración global (tema, fuente, intervalos de calificación) se conservan.

### Fuentes y apariencia

- El archivo de fuente tiene un límite de 32 MB y solo se admiten contenedores `.ttf` / `.ttc` / `.otf`; las fuentes variables y de color no están verificadas específicamente.
- Si una fuente no se puede analizar, **se vuelve automáticamente a la fuente predeterminada del sistema** con un aviso, sin provocar el cierre de la aplicación.
- El alcance de la fuente personalizada se divide en dos interruptores independientes: **interfaz de la aplicación** (títulos, botones, listas, etc.) y **contenido de las tarjetas** (cuerpo del anverso y reverso de las tarjetas de estudio). La página de ajustes muestra la fuente actual y «Aplicada a: interfaz de la aplicación y contenido de las tarjetas / solo interfaz de la aplicación / solo contenido de las tarjetas / aún no aplicada».
- Algunos textos (como Emoji, glifos de iconos o glifos CJK que falten en la fuente personalizada) se siguen mostrando con la fuente de reserva del sistema.

### Red, privacidad y actualizaciones

- **Completamente sin conexión por defecto**: salvo la página «Descargar y actualizar», la aplicación no realiza ninguna solicitud de red (el Manifest declara el permiso `INTERNET`, usado solo para comprobar actualizaciones y descargar el APK).
- La comprobación de actualizaciones accede por defecto a `api.github.com/repos/mlkgrnt/Fiche/releases/latest`; la descarga accede por defecto a la dirección del adjunto de Release; los botones «Dar una estrella a Fiche» en Ajustes y los de repositorio / página de versiones en la página de actualización solo se entregan al navegador del sistema para abrirlos, y la aplicación en sí no solicita esas direcciones.
- **Respaldo con espejos alternativos**: si falla la conexión directa a GitHub (HTTP no 2xx, límite 403, tiempo de conexión agotado, fallo de DNS, contenido no analizable), se pasa en orden a los tres proxies inversos de terceros `https://gh-proxy.org/`, `https://gh-proxy.com/`, `https://ghfile.geekertao.top/` (anteponiendo el prefijo del espejo a la dirección original de GitHub tal cual) y se devuelve el primero que tenga éxito. La comprobación de actualizaciones y la descarga del APK revierten de forma independiente; si todos fallan, se muestra «GitHub y los espejos alternativos no están disponibles». Los espejos son operados por terceros; Fiche solo envía solicitudes públicas de Release sin cuentas, información del dispositivo ni datos del usuario, pero la solicitud en sí pasa por el servidor del espejo. Que el repositorio aún no haya publicado ninguna Release (HTTP 404) es una conclusión definitiva y no se revierte a los espejos.
- **No comprueba actualizaciones automáticamente** ni descarga en segundo plano; no hay estadísticas de red, telemetría, cuentas ni anuncios (la página «Estadísticas» solo lee los registros de revisión locales, sin red ni subida de datos).
- La actualización solo reconoce el **primer adjunto `.apk`** de la Release y no admite actualizaciones incrementales; la instalación requiere que el usuario permita a Fiche «Instalar aplicaciones desconocidas».
- La versión estable se firma con una clave de publicación fija; **las compilaciones debug tienen una firma distinta a la estable y no se pueden instalar una encima de otra**. Desinstalar la aplicación elimina también todos los datos locales (mazos, progreso, fuentes).
- La comparación de versiones solo compara los segmentos numéricos separados por puntos e ignora sufijos preliminares como `-rc` / `-beta` (`v0.6.0` y `0.6.0-rc.1` se consideran la misma versión).

### Paquetes, volúmenes y renombrado

- **Volumen** es solo una agrupación visual que hace Fiche de la ruta del mazo: el primer segmento después del nombre del paquete es el volumen (`paquete::volumen::…mazo`). No renombra, mueve ni fusiona mazos importados, ni cambia ninguna estructura de Anki; si un paquete solo tiene mazos directos, sin subcarpetas, no se crea ningún volumen de la nada.
- **Renombrar** solo guarda un alias visible (tabla `meta`, `package_alias:<nombre original del paquete>`); `decks.name` y la ruta completa del mazo se mantienen tal cual; por eso las copias exportadas, el progreso de estudio, la configuración del paquete, el mapeo de campos y la deduplicación al reimportar se basan en el nombre original del paquete. El alias se puede cambiar de nuevo al nombre original o borrar en cualquier momento.
- El «Vencimiento más reciente» del arranque en frío solo cuenta tarjetas vencidas no suspendidas **ya revisadas** (`last_review` no vacío), y toma el mazo de la tarjeta con el vencimiento más reciente ordenando `due` de forma descendente; las tarjetas nuevas y las recién reiniciadas no cuentan (su `due` es solo la hora de importación / reinicio), así que los mazos nunca estudiados no muestran «Vencimiento más reciente»; si no hay tarjetas que cumplan, se queda arriba de la lista sin desplazarse. El estado de plegado y los alias solo existen en el dispositivo.
- Mantener la posición de desplazamiento al volver de la página de estudio depende de que la instancia de la lista de Inicio siga viva durante este ciclo de vida del proceso; si el sistema elimina la aplicación y se vuelve a iniciar, se aplica la lógica de arranque en frío (ir al mazo con el vencimiento más reciente).
- **Eliminar un paquete es irreversible**: el diálogo de confirmación muestra el número de mazos y tarjetas del paquete; tras eliminar, el nombre original del paquete queda libre y al reimportar el mismo `.apkg` se obtienen mazos nuevos con progreso de tarjetas nuevas. La eliminación no limpia los archivos multimedia ya extraídos ni afecta a otros paquetes.

### Plataforma

- Solo Android 13 (API 33) o superior; no hay versión iOS, de escritorio ni web.
- La interfaz incluye cinco idiomas: chino simplificado / English / Français / Русский / Español (por defecto sigue al sistema y se puede cambiar en cualquier momento); el idioma del contenido de estudio depende del mazo importado.

## Descarga e instalación

1. Ve a [Releases](https://github.com/mlkgrnt/Fiche/releases) y descarga el último `fiche-x.y.z.apk`.
2. En el teléfono, permite al navegador / gestor de archivos «Instalar aplicaciones desconocidas» y toca el APK para instalarlo.
3. Tras abrir la aplicación por primera vez, pulsa «Elegir archivo .apkg» en Inicio; si ya tienes mazos, pulsa «Importar .apkg» en la esquina inferior derecha (el botón se repliega al desplazar la lista hacia abajo y reaparece al desplazar hacia arriba o volver al principio); elige el paquete en el selector de archivos del sistema.

Actualización: si ya tienes una versión anterior instalada, abre en ella «Ajustes → Acerca de y actualizaciones → Descargar y actualizar», o instala directamente el APK nuevo encima; **los mazos y el progreso de revisión se conservan**.

## Alcance de compatibilidad con `.apkg`

| Formato | Criterio de identificación | Compatibilidad |
| --- | --- | --- |
| Exportación oficial moderna (meta=3) | `collection.anki21b` (zstd) + tablas de schema 18 | Tipos de nota / plantillas / CSS, mazos, notas, tarjetas, manifiesto de medios (protobuf) + coincidencia de entradas comprimidas por SHA-1 |
| Exportación oficial heredada (meta=2) | `collection.anki21` (o `anki2`) + JSON `col.models/decks` | Igual que arriba; los medios usan un mapa JSON |
| Exportación de terceros (genanki, etc.) | `collection.anki2`, sin `meta` | Igual que arriba |

Puntos clave de implementación:

- Decodificador wire de protobuf mínimo escrito a mano (`ProtoReader`); no se introduce código generado desde `.proto` con licencia AGPL.
- La descompresión zstd usa `com.qyntrax:unzstd` (Java puro, `VarHandle`, requiere API 33+ → por eso minSdk 33).
- SQLite solo usa `sqlite-jdbc` durante las pruebas; en la aplicación se usa el SQLite del framework (`AndroidSqlDriver`).
- Las tablas del schema 18 llevan el `COLLATE unicase` personalizado de Anki: antes de analizar, se reescribe `sqlite_master` en una copia temporal para eliminar esa intercalación.
- El separador jerárquico `\x1f` en los nombres de mazo se normaliza a `::`.

## Modelo de campos

| Categoría | Constante | Almacenamiento | Descripción |
| --- | --- | --- | --- |
| Entrada | `WORD` | Columna fija | Palabra objetivo que se muestra en el anverso (en la tarjeta de vocabulario aparece como título grande) |
| Definición | `DEFINITION` | Columna fija | Explica la palabra en el idioma objetivo |
| Traducción | `TRANSLATION` | Columna fija | Traducción a la lengua materna |
| Ejemplo | `EXAMPLE` | Columna fija | Oración de ejemplo / uso |
| Pronunciación | `PRONUNCIATION` | Columna fija | Transcripción fonética o pronunciación (si incluye etiqueta de audio, se conserva el audio) |
| Imagen | `IMAGE` | Columna fija | Campo de imagen (nombre de archivo / URL / `<img>`) |
| Categoría gramatical | `PART_OF_SPEECH` | Adicional | `n. / v. / adj.`, se muestra como una línea atenuada en el anverso |
| Sinónimo | `SYNONYM` | Adicional | Sinónimos / palabras afines |
| Antónimo | `ANTONYM` | Adicional | Antónimos |
| Colocación | `COLLOCATION` | Adicional | Colocaciones / locuciones / frases hechas |
| Forma | `FORM` | Adicional | Flexión / conjugación / plural / tiempo (los alias incluyen `conjugation`, `变位形式`, etc.) |
| Etimología | `ETYMOLOGY` | Adicional | Raíces y afijos / etimología |
| Nota | `NOTE` | Adicional | Notas / trucos mnemotécnicos / apuntes |
| (Personalizado) | `CustomField(id, label)` | Adicional (con `key`) | Los campos originales que no coinciden con una categoría integrada al importar se crean automáticamente, o el usuario los añade manualmente; el nombre toma por defecto el del campo original y se puede cambiar; cada campo personalizado forma su propio bloque y se puede activar o desactivar por separado |

Notas adicionales:

- El destino `FieldTarget` de un campo original tiene tres formas: `BuiltIn(role)` (categoría integrada), `Custom(id)` (campo personalizado) y `Unused` (sin mapear / eliminado). No existe el concepto de «deshabilitado»: eliminar el mapeo equivale a `Unused`, y se puede restaurar o cambiar el mapeo a otra categoría integrada / campo personalizado en cualquier momento.
- Formato por defecto (cuando no se activan campos de visualización personalizados): en la tarjeta de vocabulario «ver palabra → recordar significado», el anverso = Entrada + Pronunciación + Categoría gramatical, y el reverso = Definición / Traducción / Ejemplo / Colocación / Sinónimo / Antónimo / Forma / Etimología / Nota + todos los campos personalizados, con la imagen siempre al final; los demás formatos colocan los campos en posiciones fijas según el rol o los listan en orden de campo.
- La columna `note_types.roles` de la base de datos guarda el mapeo como un array de tokens: las categorías integradas guardan el nombre del rol, los campos personalizados guardan `custom:<id>` y los no usados guardan la cadena vacía `""`; `note_types.custom_fields` guarda las definiciones `[{"id","label"}]`; la columna `note_types.disabled` se conserva pero siempre es `{}` (solo para compatibilidad con bases de datos antiguas).
- El id de un campo personalizado se genera a partir del nombre del campo original (`cf_` + nombre del campo saneado; en caso de conflicto se añade `_2`, `_3`…); cambiar el nombre después no cambia el id, por lo que la `key` de `extras` en las notas y las casillas de visualización de la configuración del paquete no dejan de funcionar.
- El renderizador (`CardRenderer`) ya no tiene una sección «Adicional» separada: la sección de campos personalizados usa el nombre visible del campo como subtítulo; las categorías adicionales integradas se maquetan en el orden de los roles.

## Estructura del proyecto

```
app/     Aplicación Android (Compose + Material3)
  data/    FicheDb / FicheMigration (migración v4→v5) / AndroidSqlDriver / FicheStore / Domain / PackageImporter / StudyStats (cálculo puro de estadísticas)
           AnkiTransfer (mapeo de programación de Anki, códec de extensión Fiche, PackageExporter) / BackupArchive / BackupManager
  ui/      FicheApp (navegación + tema) / FicheController (máquina de estados) / cada Screen (incl. StatsScreen) / Blocks / FieldMappingDialogs
  ui/theme/Theme (MaterialTheme + LocalCardTypography para maquetación de tarjetas), CustomFont (carga de fuentes, reserva y FontScope)
  update/  Updater (comprobación, análisis y descarga de APK de GitHub Releases con reserva de espejos alternativos)
  src/test/ UpdaterTest, HomeGroupingTest, FieldMappingStoreTest, StudyStatsTest, StringsTest,
            ThemePaletteTest, AnkiTransferTest (mapeo de progreso / códec de extensión), BackupArchiveTest (validación de copias / path traversal)
apkg/    Módulo de análisis + exportación de .apkg en JVM puro (ProtoReader, medios zstd, exportación al schema 11 heredado de Anki, sin dependencias de Android)
srs/     Programador FSRS-6 en JVM puro (alineado con py-fsrs, pruebas unitarias de secuencia dorada)
render/  Análisis de HTML reducido en JVM puro + suposición de mapeo de campos / modelo de mapeo uno a uno + cinco formatos (incl. ChoiceParser para opción múltiple, jsoup)
docs/    Archivos fuente del icono, capturas de pantalla, explicación de límites de AnkiWeb / AnkiHub (ankiweb-ankihub.md), análisis de muestras de opción múltiple (mcq-analysis.md)
samples/ Scripts de mazos de prueba generados y muestras reales de la comunidad (samples/community/mcq son muestras de opción múltiple CC-BY-4.0, con ATTRIBUTION.md)
tools/   validate_export_with_anki.py (valida el paquete exportado con el backend oficial de Anki)
.github/workflows/ CI (pruebas unitarias + APK Debug) y Release APK (publicación firmada con etiquetas v*)
research/ Investigación temprana de soluciones de código abierto y competidores (no participa en la compilación)
gradle/libs.versions.toml Catálogo de versiones
```

## Datos y almacenamiento

- SQLite local (`FicheDb`, schema **v6**): `decks` / `notes` (con `raw_fields`, `choice`) / `note_types` (con `roles`, `custom_fields`, `disabled`, `choice_spec`) / `cards` / `revlogs` / `meta`.
- En `meta` se guardan: tema, nombre de fuente personalizada y alcance de la fuente (`font_use_ui` / `font_use_cards`, `"0"` desactivado, activado por defecto), intervalos de calificación, configuración del paquete (`package_config:<nombre del paquete>`), estado de plegado de Inicio (`home_expanded` paquetes, `home_expanded_volumes` volúmenes), alias visible del paquete (`package_alias:<nombre del paquete>`), paquete seleccionado en Estadísticas / Biblioteca de tarjetas (`stats_package` / `browse_package`, cadena vacía = todos), etc.
- Los `.apkg` exportados por Fiche añaden, además de las entradas zip estándar, `fiche_progress.json`, que registra el estado FSRS exacto, el registro de revisiones, el mapeo de campos (incluida la estructura de opción múltiple), la configuración del paquete y el alias; Anki ignora esa entrada. La copia `.zip` contiene `fiche.db`, `media/<nombre de archivo>` y el manifiesto `fiche-backup.json`.
- Al actualizar de v4 a v5, `FicheMigration.v4ToV5` migra automáticamente: los `EXTRA` / antiguos mapeos personalizados / categorías deshabilitadas de `note_types` se convierten en un mapeo uno a uno «integrado + personalizado + no usado» y se reescriben `roles`, `custom_fields`, `disabled="{}"`; se reescriben el cuerpo de las notas y las claves de `extras` según `raw_fields`; se reescriben sincronizadamente las claves antiguas de `package_config`. Se conservan los datos existentes y el progreso de revisión.
- Al actualizar de v3 a v4 se ejecuta automáticamente `ALTER TABLE note_types` para añadir las columnas `custom_fields` y `disabled`.
- La página «Estadísticas» no añade ninguna tabla: agrega directamente `revlogs` (agrupados por día natural en la zona horaria local, aprendidas / revisadas / calificaciones) y `cards.due / last_review` (próximo vencimiento de tarjetas aprendidas no suspendidas, cantidad de tarjetas nuevas por aprender).
- Se almacena en el directorio privado de la aplicación, sin solicitar permiso de almacenamiento; la exportación de copias escribe en la ubicación elegida por el usuario mediante el selector de archivos del sistema.

## Compilación y pruebas

Entorno: JDK 17, Android SDK (`local.properties` apunta a la ruta del SDK), Gradle 8.13 (wrapper).

```bash
./gradlew :apkg:test :srs:test :render:test :app:testDebugUnitTest   # 87 pruebas unitarias
./gradlew :app:assembleDebug                                        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease                                      # requiere keystore.properties, ver abajo
```

Distribución de las pruebas unitarias (87 en total, todas en verde):

| Módulo | Cantidad | Cobertura |
| --- | --- | --- |
| `:apkg` | 7 | Análisis de `.apkg` moderno / heredado / de terceros, manifiesto de medios zstd y protobuf, `ProtoReader`, ida y vuelta de exportación compatible con Anki (programación / revlog / medios) |
| `:srs` | 6 | Alineación de FSRS-6 con la secuencia dorada de py-fsrs, calificación con cuatro teclas, transiciones de estado |
| `:render` | 26 | HTML reducido, coincidencia automática de campos y mapeo uno a uno, cambio de mapeo con pulsación larga / intercambio / no usado / restauración, anverso personalizado, inverso, completar huecos, y `ChoiceTest` (5: marca de estrella / texto de respuesta / respuesta por letra / máscara de bits multiselección, reserva ante opciones inválidas) |
| `:app` | 48 | los 39 existentes: `UpdaterTest` (12: comparación de versiones, User-Agent, constantes del repositorio, construcción de direcciones de espejo, reversión de comprobación de actualizaciones y descarga / éxito en conexión directa / 404 sin reversión / fallo total); `HomeGroupingTest` (5: división de rutas, agrupación de volúmenes, coexistencia de mazos directos y volúmenes, paquete con un solo mazo, ordenación); `FieldMappingStoreTest` (7: códec de mapeo y reparación de destinos colgantes, compatibilidad de extras con el antiguo `EXTRA`, migración v4→v5 de mapeos / deshabilitados / roles duplicados, migración de `package_config`); `StudyStatsTest` (6: distinción entre aprendidas hoy / revisadas / número de calificaciones, buckets de previsión y consolidación de vencidas, truncado del rango, días de racha, relleno con ceros de la ventana histórica, conteo de varias revisiones el mismo día); `StringsTest` (6: registro e integridad de los cinco idiomas, formato de intervalos por idioma, coincidencia y reserva de «Seguir el sistema», unificación del texto «mazo»); `ThemePaletteTest` (3: relación de tonos claro/oscuro, colores de tema distintos, contraste on-color); nuevos `AnkiTransferTest` (6: mapeo de vencimiento / estado de aprendizaje / revlog de Anki, convenciones de programación de exportación, códec de extensión, códec de almacenamiento de la estructura de selección) y `BackupArchiveTest` (3: validación de manifiesto y base de datos, rechazo de copias corruptas / de versión más reciente / con schema incompleto, protección contra path traversal en medios) |

Firma de publicación: crea `keystore.properties` en la raíz del repositorio (ya está en `.gitignore`, **no lo subas al repositorio**):

```properties
storeFile=E:/path/to/fiche-release.keystore
storePassword=******
keyAlias=fiche
keyPassword=******
```

Si el archivo existe, `assembleRelease` lo usa automáticamente para firmar; si no existe, genera un APK sin firmar.

Nota local (cuando la ruta contiene caracteres chinos):

```bash
cd /x/better-anki && GRADLE_USER_HOME='E:\fiche-tools\gradle-home' ./gradlew :app:assembleDebug
```

`gradle.properties` ya tiene `android.overridePathCheck=true`; `GRADLE_USER_HOME` no puede apuntar a un directorio con caracteres chinos.

Nota sobre el bloqueo de versiones: las últimas versiones de AndroidX, como Compose BOM `2026.12.00`, requieren AGP 9.1+; actualmente se usa AGP 8.13.2 + Gradle 8.13, por lo que se fijan Compose BOM `2025.06.01`, core-ktx `1.16.0`, activity-compose `1.10.1`, lifecycle `2.9.1`; kotlinx-serialization-json fijado en `1.9.0`; compileSdk 37 / targetSdk 36 / minSdk 33.

## CI/CD

- **CI ([.github/workflows/ci.yml](.github/workflows/ci.yml))**: al empujar a `main`, en PR y en ejecución manual, en Ubuntu + JDK 17 + Android SDK ejecuta `:apkg:test`, `:srs:test`, `:render:test`, `:app:testDebugUnitTest`, después `:app:assembleDebug` y sube `fiche-debug-apk` y los informes de pruebas.
- **CD ([.github/workflows/release.yml](.github/workflows/release.yml))**: al empujar una etiqueta `v*` (p. ej. `v1.1.0`) ejecuta primero todas las pruebas unitarias, luego decodifica la clave de firma, genera `keystore.properties`, compila `:app:assembleRelease` firmado, publica `fiche-1.1.0.apk` como adjunto de Release y genera las Release Notes.
- Configura estos 4 Secrets en **Settings → Secrets and variables → Actions** del repositorio de GitHub (no subas el archivo de clave al repositorio):

  | Secret | Contenido |
  | --- | --- |
  | `ANDROID_KEYSTORE_BASE64` | base64 del archivo keystore de publicación (`base64 -w0 fiche-release.keystore`) |
  | `KEYSTORE_PASSWORD` | Contraseña del keystore |
  | `KEY_ALIAS` | Alias de la clave (p. ej. `fiche`) |
  | `KEY_PASSWORD` | Contraseña de la clave |

- Si falta cualquiera de los Secrets de firma, la tarea de Release falla de forma explícita y no sube un paquete sin firmar. Antes de publicar se recomienda ejecutar localmente `./gradlew :apkg:test :srs:test :render:test :app:testDebugUnitTest :app:assembleDebug`.

## Historial de versiones

- **v1.1.0** — Estadísticas / Biblioteca de tarjetas admiten cambio entre varios paquetes (todos + paquete único, selección persistente); exportación `.apkg` compatible con Anki con progreso de estudio (columnas de programación estándar, estado FSRS en `cards.data`, revlog, medios, verificado con el backend oficial de Anki) e importación desde Anki con restauración de progreso (vencimiento / estado de aprendizaje / registro / estado FSRS); las exportaciones de Fiche incluyen `fiche_progress.json` para una reimportación exacta (estado, registro, mapeo, configuración, alias); la restauración de copias `.zip` admite validación, segunda confirmación y reversión ante fallo; nuevo formato nativo de opción múltiple y analizador (estrella / texto de respuesta / letra / máscara de bits, soporte de selección múltiple); se añade en Ajustes la vía de migración AnkiWeb / AnkiHub y la explicación de límites; el README incorpora insignias GPL-3.0, powered by dsh y CI, y traducciones al inglés / español / francés; nuevos CI de GitHub Actions y CD de Release por etiqueta; schema v6; 87 pruebas unitarias.
- **v1.0.0** — Textos de interfaz unificados con «mazo»; nueva interfaz multilingüe (chino simplificado / English / Français / Русский / Español, cambio en Ajustes o seguir el sistema, textos ausentes con reserva en inglés); nuevos colores de tema independientes para modo claro y oscuro (7 preajustes, toda la paleta Material 3 derivada del color semilla, cambio automático según claro/oscuro al seguir el sistema); nuevos `StringsTest` y `ThemePaletteTest` (72 pruebas unitarias en total).
- **v0.10.0** — Nueva página «Estadísticas» en la navegación inferior: aprendidas hoy / revisadas hoy / días de racha, gráfico de barras de previsión de revisiones a 7 / 14 / 30 días (según el vencimiento FSRS-6 de las tarjetas aprendidas, vencidas sumadas a hoy, tarjetas nuevas por aprender aparte), curvas diarias de aprendidas y revisadas de los últimos 7 / 14 / 30 días (adaptadas a tema oscuro / claro), todo calculado por `StudyStatsCalculator` a partir de `revlogs` y vencimientos locales; en Ajustes se mueve «Acerca de y actualizaciones» encima de «Operaciones peligrosas» y se añade el botón «Dar una estrella a Fiche» (abre el repositorio de GitHub en el navegador del sistema), con el texto «¡Dale una estrellita, gracias, miau!».
- **v0.9.0** — La biblioteca de tarjetas se reduce a **búsqueda y navegación de solo lectura**: se eliminan la edición, eliminación y reinicio de progreso de una tarjeta (se elimina `EditNoteScreen` y los métodos correspondientes de la capa de datos); al tocar una nota se abre el «Detalle de tarjeta» de solo lectura, que renderiza anverso y reverso de cada tarjeta según la configuración actual del paquete y muestra el estado de estudio; el botón flotante «Importar .apkg» de Inicio se oculta automáticamente al desplazar la lista (se repliega al bajar y reaparece al subir o volver arriba), y el estado vacío solo conserva «Elegir archivo .apkg»; se corrige que «Vencimiento más reciente» incluyera mazos nunca estudiados (ahora solo cuenta tarjetas vencidas con registro de revisión).
- **v0.8.0** — Reestructuración del modelo de campos: se elimina la clase integrada «Adicional» y se pasa a un **mapeo estrictamente uno a uno** (al importar se asignan automáticamente las categorías integradas y todos los campos sin coincidencia se crean como campos personalizados del mismo nombre); la edición de «Mapeo de campos» se retira de la página de importación y del diálogo larguísimo, y pasa a mostrarse en Ajustes del paquete → «Campos de anverso y reverso» separada en campos integrados / personalizados, **pulsar alterna la visibilidad y mantener pulsado edita o elimina el mapeo de un campo**, con soporte para añadir campos personalizados y restaurar desde «Campos eliminados»; al reimportar el mismo paquete se reutiliza el mapeo guardado; nueva **eliminación de un paquete** (segunda confirmación, limpia mazos / notas / tarjetas / registros de revisión / mapeos y ajustes); **la fuente personalizada se puede aplicar por separado a la interfaz o al contenido de las tarjetas**; schema v5 (migración automática v4→v5, conserva nombres visibles y progreso); se corrige que la búsqueda de rol de campo devolviera -1 cuando no encontraba coincidencia.
- **v0.7.0** — Jerarquía de tres niveles paquete → volumen → mazo (volumen = primera subcarpeta bajo el paquete, plegable de forma independiente y con estado recordado); renombrado de paquetes (solo alias visible, no cambia ruta ni progreso); al volver de la página de estudio a Inicio se mantiene la posición de desplazamiento; al arrancar en frío se despliega automáticamente y se va al mazo de la tarjeta con vencimiento más reciente, marcado como «Vencimiento más reciente»; la comprobación de actualizaciones y descarga del APK añade respaldo con espejos alternativos (gh-proxy, etc.).
- **v0.6.0** — Reestructuración del modelo de campos: 14 categorías integradas deshabilitables pero no eliminables + campos personalizados (nombrar, renombrar, eliminar, crear, bloque independiente, interruptor separado para anverso/reverso); campos en español como «Conjugacion» se reconocen automáticamente como Forma; editor de mapeo rehecho (menú desplegable + interruptores de categorías integradas + gestión de campos personalizados); schema v4; fuente personalizada (interfaz + tarjetas, con reserva ante errores); nuevos iconos e icono de lanzador; página «Descargar y actualizar» (comprobar actualizaciones, descargar APK en la aplicación, guía de instalación, acceso al repositorio de GitHub).
- **v0.5.0** — Deslizar mazo a la izquierda «↻ Reiniciar / ✓ Aprendido»; estilo unificado de las cuatro teclas y etiqueta «minutos»; intervalos de calificación personalizados; el mapeo de campos pasa a menú desplegable y 14 roles de campo; schema v3.
- **v0.4.0** — Plegado de paquetes y navegación inferior; Ajustes del paquete (orden de estudio / dirección / anverso y reverso personalizados / ajuste de mapeo que recalcula el cuerpo); la biblioteca de tarjetas pasa a plegable paquete → mazo; se eliminan los eslóganes de poca información.
- **v0.3.0 / M3** — Búsqueda en la biblioteca de tarjetas, edición / reinicio / eliminación de notas, temas, exportación de copias, borrado de datos.
- **v0.2.0 / M2** — `:srs` / `:render` integrados en la aplicación, extracción de medios, cuatro formatos, la reimportación conserva la programación.
- **v0.1.0 / M1** — Análisis de `.apkg`, FSRS-6, renderizado reducido, capa de datos SQLite, asistente de importación, página de estudio.

Hoja de ruta (opcional a partir de ahora): eliminar mazos individualmente; suspender / archivar tarjetas; más muestras reales de regresión `.apkg`; considerar la sincronización automática con AnkiWeb / AnkiHub cuando los oficiales ofrezcan una interfaz pública estable.

## Licencia

[GPL-3.0](LICENSE). Fiche es un proyecto independiente, sin afiliación con Anki, AnkiDroid, AnkiWeb ni AnkiHub; Anki es una marca registrada de Damien Elmes. El README está disponible en [English](README.en.md) / [Español](README.es.md) / [Français](README.fr.md).
