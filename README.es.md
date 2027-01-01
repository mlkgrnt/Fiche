# Fiche

[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)
[![Icon license: CC BY-SA 4.0](https://img.shields.io/badge/icon_license-CC_BY--SA_4.0-orange.svg)](docs/icon/LICENSE)
[![](https://img.shields.io/badge/powered_by-dsh-4D6BFE?style=flat-square&logo=deepseek&logoColor=white)](https://github.com/deepseek-ai/deepseek-harness)
[![CI](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml/badge.svg)](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml)

[简体中文](README.md) | [English](README.en.md) | **Español** | [Français](README.fr.md)

<img src="docs/icon/icon.svg" width="96" align="right" alt="Icono de Fiche" />

Fiche es una aplicación independiente de tarjetas de estudio nativa para Android (Kotlin + Jetpack Compose + Material3) que lleva los mazos de Anki (`.apkg`) a una interfaz nativa y limpia: **importación local, maquetación según el rol de cada campo y programación de las revisiones con FSRS-6**, además de **respuestas a preguntas de opción múltiple, copias de seguridad migrables en `.apkg` con el progreso de estudio, y estadísticas y biblioteca de tarjetas por paquete**.

- Versión actual: **v1.1.1** (Android 13+ / API 33+; código GPL-3.0, icono CC BY-SA 4.0)
- Sin conexión de forma predeterminada: no requiere iniciar sesión, no contiene anuncios y no renderiza plantillas / CSS / JS de Anki; los datos solo se guardan en el dispositivo
- El nombre proviene del francés *fiche* (ficha)

## Funciones

### Estudio y repaso

- **Programación FSRS-6**: alineada con py-fsrs (incluye pruebas unitarias de la secuencia dorada); calificación con cuatro teclas (Otra vez / Difícil / Bien / Fácil) con vista previa del intervalo; permite activar intervalos de calificación personalizados (minutos / horas / días); al deslizar un mazo hacia la izquierda aparecen «↻ Reiniciar / ✓ Dominado».
- **Cinco formatos nativos**: `Vocabulario`, `Pregunta y respuesta`, `Huecos`, `Opción múltiple`, `Campos` (lista de todos los campos como respaldo).
- **Opción múltiple**: reconoce automáticamente las estructuras habituales y se responde con la interacción nativa de Compose: seleccionar (con soporte de selección múltiple) → «Comprobar respuesta» corrige al instante → se muestra la explicación → y después se califica con las cuatro teclas de FSRS; el detalle de la biblioteca de tarjetas muestra también la opción correcta. Si no se reconoce la estructura, se vuelve automáticamente al formato normal. Más información en el [análisis de muestras de opción múltiple](docs/mcq-analysis.md).
- **Estadísticas**: nuevas aprendidas hoy / repasadas hoy / días de racha, número de calificaciones de hoy, repasos pendientes ahora y tarjetas nuevas por aprender, total aprendido / total de calificaciones; gráfico de barras de previsión de repasos para 7 / 14 / 30 días y curva diaria de aprendizaje / repasos. Todo se agrega a partir de `revlogs` y `cards.due / last_review` locales, sin crear tablas adicionales ni conectarse a la red.
- **Filtro por paquete**: cuando hay varios paquetes, las páginas de Estadísticas y de la Biblioteca de tarjetas muestran arriba una barra de filtro con «Todos los paquetes + cada paquete»; las estadísticas, la búsqueda de la biblioteca y la exploración de mazos solo muestran el paquete seleccionado; la selección se guarda en el dispositivo y se mantiene tras reiniciar.

### Paquetes y contenido

- **Paquete → volumen → mazo**: la primera subcarpeta bajo el nombre del paquete en la ruta del mazo es el volumen (por ejemplo, `西语速通 ELE A1A2::A1`, `::A2`); en la página de inicio, los paquetes y los volúmenes se pueden plegar de forma independiente y su estado se conserva; cuando solo hay mazos de un nivel, no se muestran niveles innecesarios. Al arrancar en frío se expande automáticamente el mazo ya estudiado con el «vencimiento más reciente» y se marca con una insignia.
- **Renombrar paquete**: solo guarda un alias visible; no modifica la ruta del mazo, el progreso, la configuración del paquete ni la deduplicación al importar; se puede restaurar el nombre original en cualquier momento.
- **Modelo de campos y asignación uno a uno**: 13 categorías integradas: 6 roles fijos (Entrada / Definición / Traducción / Ejemplo / Pronunciación / Imagen) y 7 categorías adicionales (Categoría gramatical / Sinónimo / Antónimo / Colocación / Forma de la palabra / Etimología / Nota). Al importar se puntúan los alias para asignarlos automáticamente; cada campo original sin coincidencia se crea como un campo personalizado independiente con el mismo nombre, y cada campo se asigna a un único destino. En Ajustes del paquete → «Campos del anverso y de la respuesta», un toque alterna la visibilidad y una pulsación larga permite modificar la asignación, editar el campo personalizado, eliminar la asignación o restaurar un campo eliminado; al aplicar la asignación se reescribe el contenido según el campo original, sin cambiar las tarjetas ni el progreso de repaso.
- **Ajustes del paquete**: orden de estudio (En orden / Barajado), dirección de estudio (Palabra → significado / Significado → palabra), campos del anverso y de la respuesta, exportación individual del paquete a `.apkg` y eliminación del paquete (tras una segunda confirmación se borran todos los volúmenes, mazos, tarjetas, registros de repaso, asignaciones, ajustes y el estado de plegado de ese paquete; los medios se conservan).
- **Biblioteca de tarjetas (solo lectura)**: búsqueda por entrada / definición / traducción / ejemplo / campos adicionales / etiquetas; exploración plegable por paquete y mazo; toca una nota para ver el detalle de la tarjeta (anverso, reverso y estado de estudio según los ajustes actuales del paquete). Para modificar contenido, vuelve a editarlo en Anki u otra herramienta y reimpórtalo; el progreso de estudio se conserva.
- **Asistente de importación**: admite exportaciones oficiales modernas (`collection.anki21b`, schema 18), exportaciones oficiales antiguas (`collection.anki21`) y exportaciones de terceros (genanki, etc., `collection.anki2`). La vista previa de importación muestra el formato del paquete, los mazos, los tipos de nota y el resultado de la asignación de campos; si se reimporta el mismo paquete y los campos no han cambiado, se reutiliza la asignación guardada.

### Apariencia e idioma

- **Tema**: Seguir al sistema / Claro / Oscuro; los modos claro y oscuro permiten elegir por separado el color de acento (Índigo / Turquesa / Verde / Ámbar / Rosa / Violeta / Celeste), del que se deriva toda la paleta de Material 3.
- **Fuente personalizada**: admite `.ttf` / `.ttc` / `.otf` (máximo 32 MB) y permite controlar por separado si se aplica a la interfaz de la aplicación y al contenido de las tarjetas; si está dañada o no se puede analizar, se vuelve automáticamente a la fuente del sistema con un aviso.
- **Idioma de la interfaz**: 简体中文 / English / Français / Русский / Español; puede seguir al sistema o cambiarse manualmente.

### Copia de seguridad y migración (solo `.apkg`)

Fiche usa el **`.apkg` compatible con Anki** como único formato de copia de seguridad y migración; ya no se usa una copia `.zip` independiente:

- **Exportación**: Ajustes → Copia y migración → «Exportar .apkg (con progreso)» abre un selector de paquetes que permite exportar **todos los paquetes** o **cualquier paquete individual**; Ajustes del paquete → Copia de seguridad también ofrece la exportación individual de ese paquete. El paquete exportado escribe el contenedor estándar heredado de Anki (meta=2, `collection.anki21`, schema 11), junto con `models / decks / notes / cards / revlog` y los archivos de medios; incluye el estado de programación, ease, reps/lapses, el estado de suspensión y el registro de repasos, y escribe en `cards.data` el estado de memoria FSRS de Anki (`s`/`d`).
- **Reimportación exacta en Fiche**: los `.apkg` exportados por Fiche incluyen además `fiche_progress.json` (Anki ignora esa entrada); al importarlos de nuevo en Fiche se restauran el estado FSRS exacto, `suspended`, el registro de repasos, la asignación de campos (incluida la estructura de opción múltiple), la configuración del paquete y el alias; tras cambiar de dispositivo o reinstalar, basta con importarlo para recuperarlo todo.
- **Importación de paquetes externos de Anki**: lee `crt` y las columnas de programación: las tarjetas de repaso restauran su vencimiento según «día de creación + días de due», las tarjetas en aprendizaje / reaprendizaje restauran su vencimiento y se analiza el revlog para reconstruir el historial de estadísticas; si `cards.data` incluye FSRS `s`/`d`, se usan directamente; las tarjetas nuevas permanecen sin estudiar.
- **Fusión de progreso**: al reimportar tarjetas existentes se prioriza el progreso local y solo se actualiza el contenido; el registro de repasos se deduplica por (tarjeta, hora, calificación).
- **Interoperabilidad bidireccional con Anki**: los `.apkg` exportados se pueden importar directamente en Anki de escritorio / AnkiDroid (marca «Incluir información de programación / Include scheduling information» al importar); el script de verificación con el backend oficial de Python `anki` está en [tools/validate_export_with_anki.py](tools/validate_export_with_anki.py).
- **Accesos para importar**: el botón «Importar .apkg» en la esquina inferior derecha de la página de inicio y Ajustes → Copia y migración → «Importar .apkg».
- **Límites**: no incluye sincronización con AnkiWeb / AnkiHub; no se garantiza la compatibilidad con `.colpkg`. En el futuro podría añadirse copia de seguridad por WebDAV.

## Inicio rápido

1. Descarga el último `fiche-x.y.z.apk` desde [Releases](https://github.com/mlkgrnt/Fiche/releases).
2. En el teléfono, permite al navegador / gestor de archivos «Instalar aplicaciones desconocidas» y toca el APK para instalarlo.
3. La primera vez que la abras, toca «Elegir archivo .apkg»; si ya tienes mazos, toca «Importar .apkg» en la esquina inferior derecha.
4. Para actualizar, instala directamente el nuevo APK o abre en la aplicación Ajustes → Acerca de y actualizaciones → Descargas y actualizaciones; **los mazos y el progreso de repaso se conservan**.

> La versión estable se firma con una clave de publicación fija; las compilaciones debug tienen una firma distinta y no se pueden instalar unas encima de otras. Desinstalar la aplicación borra todos los datos del dispositivo; exporta antes un `.apkg`.

## Capturas de pantalla

<p>
  <img src="docs/screenshots/home.png" width="200" alt="Inicio: paquete → volumen → mazo" />
  <img src="docs/screenshots/stats.png" width="200" alt="Estadísticas: nuevas aprendidas hoy / repasos y previsión de repasos futuros" />
  <img src="docs/screenshots/stats-history.png" width="200" alt="Estadísticas: curva de aprendizaje de los últimos 30 días" />
  <img src="docs/screenshots/card-custom-fields.png" width="200" alt="Tarjeta de estudio" />
  <img src="docs/screenshots/note-detail.png" width="200" alt="Biblioteca de tarjetas: detalle de tarjeta de solo lectura" />
  <img src="docs/screenshots/settings-star.png" width="200" alt="Ajustes: Acerca de y actualizaciones" />
</p>

## Alcance de compatibilidad con `.apkg`

| Formato | Criterio de identificación | Compatibilidad |
| --- | --- | --- |
| Exportación oficial moderna (meta=3) | `collection.anki21b` (zstd) + tablas de schema 18 | Tipos de nota / plantillas / CSS, mazos, notas, tarjetas, manifiesto de medios (protobuf) + coincidencia de entradas comprimidas por SHA-1 |
| Exportación oficial antigua (meta=2) | `collection.anki21` (o `anki2`) + JSON `col.models/decks` | Igual que arriba; los medios usan un mapa JSON |
| Exportación de terceros (genanki, etc.) | `collection.anki2`, sin `meta` | Igual que arriba |

Puntos clave de implementación:

- Decodificador protobuf wire mínimo escrito a mano (`ProtoReader`); no se introduce código generado de `.proto` con licencia AGPL.
- La descompresión zstd usa `com.qyntrax:unzstd` (Java puro, `VarHandle`, requiere API 33+ → minSdk 33).
- El `COLLATE unicase` personalizado de Anki del schema 18 se reescribe en una copia temporal; el separador `\x1f` de los nombres de mazo se normaliza a `::`.
- El análisis, la exportación y la validación de copias de seguridad se completan localmente; la escritura SQLite de la exportación se realiza en una sola transacción.

## Límites funcionales

### Renderizado y plantillas

- No ejecuta HTML/CSS/JS de plantillas de Anki, plantillas condicionales (`{{#Field}}`), filtros (salvo `{{cloze:...}}`) ni scripts personalizados; Fiche maqueta las tarjetas de forma nativa según la asignación de campos y el formato, y no es una réplica píxel a píxel de las tarjetas de Anki.
- Varias plantillas de un tipo de nota se combinan en un solo formato; `ord` solo se usa en las tarjetas de huecos para seleccionar el número de hueco.
- Del HTML solo se conserva un subconjunto semántico: párrafos, títulos, negrita / cursiva, listas, citas, código, imágenes y saltos de línea; `[sound:]` se extrae como zona de audio; LaTeX se muestra en texto monoespaciado; los estilos y scripts se descartan.
- La oclusión de imágenes (Image Occlusion) no tiene soporte específico; `.colpkg` (copia de seguridad de la colección de Anki) no está garantizado; los paquetes muy grandes se analizan en memoria, sin optimización de streaming para cientos de MB.
- Las preguntas de opción múltiple no ejecutan JS de las plantillas, no aleatorizan el orden de las opciones, muestran las opciones como texto plano y no implementan puntuación parcial; si no se reconocen, se vuelve al formato normal. Las muestras y la explicación de la estructura están en [docs/mcq-analysis.md](docs/mcq-analysis.md).

### Programación e interoperabilidad

- Tras importar, Fiche programa con su **FSRS-6** integrado. Se restauran las fechas de vencimiento de repaso y aprendizaje, `reps/lapses`, el estado de suspensión, el FSRS `s`/`d` de `cards.data` y el revlog de Anki; si no hay estado FSRS, la estabilidad / dificultad se aproximan a partir de `ivl` y ease. Después, los vencimientos no tienen por qué coincidir con los de Anki.
- Solo admite exportar `.apkg` compatible con Anki e importarlo en Anki / AnkiDroid; no escribe directamente en una colección de Anki existente en el dispositivo ni implementa la sincronización de cuentas con AnkiWeb / AnkiHub.
- No lee las opciones de mazo de Anki, como los límites diarios de tarjetas nuevas / repasos, los pasos de aprendizaje o el bonus de facilidad; los mazos filtrados / dinámicos se importan como mazos normales, sin recalcular los criterios del filtro.
- No se pueden crear ni fusionar mazos dentro de la aplicación; la estructura de mazos procede del `.apkg` importado. La biblioteca de tarjetas es de solo lectura: no se pueden modificar notas ni reiniciar el progreso de una tarjeta individual.

### Datos y privacidad

- Completamente sin conexión de forma predeterminada: no realiza solicitudes de red salvo al comprobar actualizaciones o descargar el APK manualmente; los enlaces externos de la página de Ajustes, como GitHub / Dar una Star, solo se entregan al navegador del sistema para abrirlos. No hay cuentas, rastreo, subida de estadísticas ni anuncios.
- Para comprobar actualizaciones se accede a `api.github.com/repos/mlkgrnt/Fiche/releases/latest` y para descargar se accede al adjunto de Release; si falla la conexión directa con GitHub, se prueban en orden los espejos `gh-proxy.org`, `gh-proxy.com` y `ghfile.geekertao.top`, y la interfaz indica el origen. Los espejos solo reciben solicitudes públicas de Release y no llevan cuentas ni datos del usuario.
- No comprueba actualizaciones automáticamente ni descarga en segundo plano; solo reconoce el primer adjunto `.apk` de la Release, y para instalar hay que permitir «Instalar aplicaciones desconocidas».
- Borrar todos los datos elimina los mazos, notas, tarjetas, registros de repaso y medios; se conservan el tema, la fuente, los intervalos de calificación y los ajustes de los paquetes.
- El archivo de fuente tiene un límite de 32 MB; si no se puede analizar, se vuelve a la fuente del sistema; los Emoji, iconos o glifos que falten en la fuente se muestran mediante la fuente de reserva del sistema.

## Datos y almacenamiento

- SQLite local (`FicheDb`, schema **v6**): `decks` / `notes` (con `raw_fields`, `choice`) / `note_types` (con `roles`, `custom_fields`, `disabled`, `choice_spec`) / `cards` / `revlogs` / `meta`.
- `meta` guarda: tema, nombre de la fuente personalizada y su alcance (`font_use_ui` / `font_use_cards`), intervalos de calificación, configuración de paquetes (`package_config:<nombre del paquete>`), estado de plegado de la página de inicio (`home_expanded` / `home_expanded_volumes`), alias del paquete (`package_alias:<nombre del paquete>`), paquete seleccionado en Estadísticas / Biblioteca de tarjetas (`stats_package` / `browse_package`; vacío = todos).
- Las actualizaciones de la base de datos se ejecutan automáticamente: v4 → v5 migra las asignaciones antiguas a un modelo estrictamente uno a uno; v5 → v6 añade `note_types.choice_spec` y `notes.choice` (comprobación idempotente de columnas, realizada antes de la migración de asignaciones) y conserva las tarjetas y el progreso de repaso existentes.
- Los `.apkg` exportados incluyen además `fiche_progress.json` (FSRS exacto, registros, asignaciones, estructura de opción múltiple, configuración del paquete y alias), que se usa para la reimportación exacta en Fiche; Anki ignora esa entrada.
- Se almacena en el directorio privado de la aplicación, sin solicitar permisos de almacenamiento; la importación y la exportación leen y escriben la ubicación indicada por el usuario mediante el selector de archivos del sistema.

## Estructura del proyecto

```
app/     Aplicación Android (Compose + Material3)
  data/    FicheDb / FicheMigration / AndroidSqlDriver / FicheStore / Domain / PackageImporter / StudyStats
           AnkiTransfer (mapeo de programación de Anki, códec de extensión Fiche, PackageExporter)
  ui/      FicheApp / FicheController / cada Screen / Blocks / FieldMappingDialogs / Accents
  ui/theme/Theme, ThemePalette, CustomFont
  update/  Updater (comprobación de GitHub Releases, descarga de APK y espejos alternativos)
  i18n/    Textos de interfaz en cinco idiomas
apkg/    Módulo JVM puro de análisis y exportación de .apkg (ProtoReader, medios zstd, exportación al schema 11 antiguo de Anki)
srs/     Programador FSRS-6 en JVM puro (alineado con py-fsrs)
render/  Análisis de HTML reducido en JVM puro, asignación de campos y modelo uno a uno, cinco formatos (incl. ChoiceParser de opción múltiple)
docs/    Capturas de pantalla, análisis de opción múltiple (mcq-analysis.md), notas de versión (release-notes/)
samples/ Scripts de mazos de prueba y muestras de la comunidad (samples/community/mcq incluye ATTRIBUTION.md)
tools/   validate_export_with_anki.py (valida el paquete exportado con el backend oficial de Anki)
.github/workflows/  Flujos de trabajo de CI y del APK de Release
```

## Compilación y pruebas

Entorno: JDK 17, Android SDK (`local.properties` apunta al SDK, con `platforms;android-37.0` y `build-tools;37.0.0`), wrapper de Gradle 8.13.

```bash
./gradlew :apkg:test :srs:test :render:test :app:testDebugUnitTest   # 84 pruebas unitarias
./gradlew :app:assembleDebug                                        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease                                      # requiere keystore.properties, ver abajo
```

Distribución de las pruebas unitarias (84 en total, todas en verde):

| Módulo | Cantidad | Cobertura |
| --- | --- | --- |
| `:apkg` | 7 | Análisis de `.apkg` moderno / antiguo / de terceros, manifiesto de medios zstd y protobuf, `ProtoReader`, ida y vuelta de exportación compatible con Anki (programación / revlog / medios) |
| `:srs` | 6 | Alineación de FSRS-6 con la secuencia dorada de py-fsrs, calificación con cuatro teclas, transiciones de estado |
| `:render` | 26 | HTML reducido, coincidencia automática de campos y asignación uno a uno, anverso personalizado / inverso / huecos; `ChoiceTest` (5: marca de estrella, texto de respuesta, respuesta por letra, máscara de bits multiselección y reserva ante opciones inválidas) |
| `:app` | 45 | `UpdaterTest` (12), `HomeGroupingTest` (5), `FieldMappingStoreTest` (7), `StudyStatsTest` (6), `StringsTest` (6), `ThemePaletteTest` (3), `AnkiTransferTest` (6: mapeo de estado / registro de Anki, convenciones de programación de exportación, códec de extensión y almacenamiento de la estructura de opción múltiple) |

Firma de publicación: crea `keystore.properties` en la raíz del repositorio (ya está en `.gitignore`, **no lo subas al repositorio**):

```properties
storeFile=E:/path/to/fiche-release.keystore
storePassword=******
keyAlias=fiche
keyPassword=******
```

Si el archivo existe, `assembleRelease` lo usa automáticamente para firmar (las rutas relativas de `storeFile` se resuelven desde la raíz del repositorio); si no existe, genera un APK sin firmar.

Nota local (cuando la ruta contiene caracteres chinos):

```bash
cd /x/better-anki && GRADLE_USER_HOME='E:\fiche-tools\gradle-home' ./gradlew :app:assembleDebug
```

`gradle.properties` ya tiene `android.overridePathCheck=true`; `GRADLE_USER_HOME` no puede apuntar a un directorio con caracteres chinos. Las versiones de dependencias están fijadas en AGP 8.13.2 / Kotlin 2.2.21 / Gradle 8.13, Compose BOM 2025.06.01, core-ktx 1.16.0, activity-compose 1.10.1, lifecycle 2.9.1 y kotlinx-serialization-json 1.9.0; compileSdk 37 / targetSdk 36 / minSdk 33.

## CI/CD

- **CI** ([.github/workflows/ci.yml](.github/workflows/ci.yml)): al hacer push a `main`, en PR o al ejecutarlo manualmente, usa el Android SDK incluido en el runner e instala `platform-tools`, `platforms;android-37.0` y `build-tools;37.0.0`; ejecuta todas las pruebas unitarias de JVM y después compila y sube `fiche-debug-apk` y los informes de pruebas.
- **Release** ([.github/workflows/release.yml](.github/workflows/release.yml)): al empujar una etiqueta `v*` o al ejecutarlo manualmente, ejecuta primero todas las pruebas unitarias y luego compila el APK de Release firmado con el keystore de Secrets y lo publica como `fiche-X.Y.Z.apk`.
- **Convenciones de Release**: el título siempre es `Fiche vX.Y.Z`; la descripción breve se lee de `docs/release-notes/vX.Y.Z.md` (si no existe, se genera una descripción predeterminada mínima) y no se usa la lista automática de commits. Ejemplo en las [notas de versión de v1.1.1](docs/release-notes/v1.1.1.md).
- Configura los siguientes Secrets en **Settings → Secrets and variables → Actions** del repositorio de GitHub:

  | Secret | Contenido |
  | --- | --- |
  | `ANDROID_KEYSTORE_BASE64` | base64 del archivo keystore de publicación (`base64 -w0 fiche-release.keystore`) |
  | `KEYSTORE_PASSWORD` | Contraseña del keystore |
  | `KEY_ALIAS` | Alias de la clave (p. ej. `fiche`) |
  | `KEY_PASSWORD` | Contraseña de la clave |

## Historial de versiones

- **v1.1.1** — Copia y migración simplificadas: se eliminan la sección de ajustes de AnkiWeb / AnkiHub y toda la importación y exportación de copias `.zip`, y se unifica el uso de `.apkg`; al exportar `.apkg` desde Ajustes se puede elegir entre todos los paquetes o uno solo; se normalizan la estructura y el contenido del README; los títulos de Release se unifican como `Fiche vX.Y.Z` y se usan notas de versión breves; 84 pruebas unitarias.
- **v1.1.0** — Filtro por paquete en Estadísticas / Biblioteca de tarjetas; importación y exportación de `.apkg` con progreso compatible con Anki y reimportación exacta en Fiche; formato nativo de opción múltiple y respuestas; README multilingüe, insignias y CI/CD con GitHub Actions; schema v6.
- **v1.0.0** — Interfaz en cinco idiomas (chino / inglés / francés / ruso / español); textos de interfaz unificados con «mazo»; color de tema independiente para claro y oscuro; se añaden `StringsTest` y `ThemePaletteTest`.
- **v0.10.0** — Página «Estadísticas» en la navegación inferior: nuevas aprendidas hoy / repasos, días de racha, gráfico de barras de previsión de repasos futuros y curva de aprendizaje de los últimos 7 / 14 / 30 días; Ajustes añade «Dar una Star a Fiche».
- **v0.9.0** — La biblioteca de tarjetas pasa a búsqueda y exploración de solo lectura y añade «Detalle de la tarjeta»; el botón de importar de la página de inicio se oculta automáticamente al desplazarse; «Vencimiento más reciente» solo contabiliza tarjetas ya estudiadas.
- **v0.8.0** — El modelo de campos pasa a una asignación estricta uno a uno; los campos sin coincidencia se convierten en campos personalizados; Ajustes del paquete permite mantener pulsado para cambiar la asignación, añadir / restaurar campos y eliminar un paquete individual; la fuente personalizada tiene interruptores independientes para la interfaz / las tarjetas; schema v5.
- **v0.7.0** — Estructura de tres niveles paquete → volumen → mazo; cambio de nombre de paquetes; localización del vencimiento más reciente al arrancar en frío; espejos alternativos para actualizaciones.
- **v0.6.0** — Campos personalizados y fuentes; página de comprobación de actualizaciones y descarga del APK; schema v4.
- **v0.5.0** — Deslizar un mazo hacia la izquierda para Reiniciar / Dominado; intervalos de calificación personalizados; schema v3.
- **v0.4.0** — Plegado de paquetes y navegación inferior; reestructuración de Ajustes del paquete y la biblioteca de tarjetas.
- **v0.3.0 / M3** — Búsqueda en la biblioteca de tarjetas, temas, exportación de copias de seguridad y borrado de datos.
- **v0.2.0 / M2** — Integración de `:srs` / `:render`, extracción de medios y cuatro formatos.
- **v0.1.0 / M1** — Análisis de `.apkg`, FSRS-6, renderizado reducido, capa de datos SQLite, asistente de importación y página de estudio.

## Hoja de ruta

- Se está considerando añadir copia de seguridad / restauración por WebDAV
- Eliminar mazos individuales; suspender / archivar tarjetas
- Más muestras reales de `.apkg` y de mazos de opción múltiple para pruebas de regresión

## Licencia

- **Código y aplicación**: [GPL-3.0](LICENSE).
- **Icono de Fiche** (`docs/icon/icon.svg` y sus derivados vectoriales para Android; consulta [docs/icon/README.md](docs/icon/README.md)): [CC BY-SA 4.0](docs/icon/LICENSE), atribuido a **mlkgrnt (Fiche)**. CC BY-SA 4.0 es compatible en un solo sentido con GPLv3, por lo que el icono puede distribuirse junto con la aplicación GPL-3.0; al reutilizar o adaptar el icono por separado, respeta los requisitos de atribución y de compartir bajo la misma licencia. La licencia no otorga derechos de marca ni implica respaldo.

Fiche es un proyecto independiente, sin afiliación con Anki, AnkiDroid, AnkiWeb ni AnkiHub; Anki es una marca comercial de Damien Elmes. Otras versiones del idioma: [English](README.en.md) / [Español](README.es.md) / [Français](README.fr.md).
