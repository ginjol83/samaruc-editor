# Changelog

## Sin publicar

### Cambiado
- **Configuración reorganizada** en siete pestañas: *General*, *Apariencia*, *Editor*, *Compilador*, *Emuladores*, *Integraciones* (GitHub y asistente IA) y *Extensiones* (plugins e idiomas).
- **Configuración**: un solo grupo de botones, *Aceptar*, *Cancelar* y *Aplicar*, guarda lo cambiado en todas las pestañas, en lugar de un botón por pestaña. Si un valor no es válido, se abre su pestaña y se ve el error.
- **Configuración**: al cerrar con cambios sin guardar (*Cancelar*, la X o `Escape`) pregunta si guardarlos, descartarlos o seguir editando, y dice en qué pestañas están. Antes se perdían sin avisar.
- **Configuración**: `Intro` acepta y `Escape` cancela.
- **Configuración**: Z88DK tiene una sola subpestaña, con un selector de plataforma y una única ruta para todas. Quien tuviera rutas distintas las conserva mientras no cambie esa ruta.
- **Configuración**: abrir la subpestaña de otro compilador ya no cambia el compilador activo; se elige solo en el selector.
- **Configuración**: el umbral de confianza de la detección de perfil es un selector de 0 a 100 en lugar de un campo de texto libre.

### Quitado
- **Asistente IA**: el ajuste *Modo de ejecución* (`SERVE`/`RUN`) de Configuración. Elegir `RUN` no tenía efecto: el asistente siempre usa el servidor de opencode. Si estaba guardado, se ignora.

### Corregido
- **Las rutas de Z88DK de Master System, Game Gear y MSX no se guardaban** en la configuración general: solo en la del proyecto abierto, si lo había.
- **Asistente IA**: un directorio de trabajo con caracteres no válidos daba un error interno al guardar; ahora se avisa en el diálogo.
- **Configuración**: las rutas de Z88DK de Master System, Game Gear y MSX, y los textos iniciales de los marketplaces de plugins e idiomas, salían en español con la interfaz en otro idioma. En italiano, «Usar -create-app» también.
- **Configuración**: las etiquetas de rutas ya no van en MAYÚSCULAS, y se han corregido traducciones alemanas y francesas de esas rutas.
- **Configuración**: el selector de compilador se llamaba «Ruta del compilador C», la casilla de `CRT_ORG_CODE` perdía un guion bajo y los idiomas del README salían como «Espa?ol» e «Ingl?s».
- **Textos en español**: añadidas las tildes que faltaban (compilación, optimización, configuración, línea, número…) y el «¿» de la pregunta al detectar la plataforma de un proyecto.

## 1.3.12 - 2026-12-21

### Añadido
- **Varias selecciones a la vez en el editor**:
  - **Ocurrencias**: `Alt+J` añade la siguiente aparición del texto seleccionado (la primera vez selecciona la palabra del cursor) y `Ctrl+Shift+L` las selecciona todas.
  - **En columna**: `Alt`+arrastrar con el ratón o `Ctrl+Alt+Shift`+flechas seleccionan un rectángulo, una selección por línea.
  - Lo primero que se escribe, borra o pega cambia todas las selecciones a la vez, y se deshace con un solo `Ctrl+Z`; después quedan como cursores del multicursor. Copiar junta los textos con saltos de línea, y si el portapapeles tiene una línea por selección, pegar pone cada una en la suya.
- **Ir atrás y adelante** (`Alt+←` / `Alt+→`) por los sitios del código visitados: se guarda la posición antes de cada salto de más de 10 líneas (ir a la definición, a una línea, a un error…) y al cambiar de pestaña, también en la vista dividida; al volver se reutiliza la pestaña donde ya está abierto el archivo.
- **Ir a la siguiente o anterior aparición de la palabra** del cursor (o del texto seleccionado) con `Ctrl+F3` / `Ctrl+Shift+F3`, sin abrir el buscador.
- **Ir a símbolo del archivo** con `Ctrl+F12`: lista las funciones, etiquetas, macros y estructuras del archivo; se escribe para filtrar y se salta a la elegida (el salto queda en el historial de *Ir atrás*).
- **Ir al corchete pareja** con `Ctrl+Shift+M`; si el cursor no toca ningún corchete, va a la apertura del bloque que lo contiene.
- **Marcadores de línea**: `Ctrl+F2` pone o quita uno, y `Alt+F2` / `Alt+Shift+F2` van al siguiente y al anterior. Se ven en el margen, siguen a su línea al editar y se recuerdan al cerrar y volver a abrir el archivo o Samaruc.
- **Cambiar el fin de línea o la codificación** desde la barra de estado: al hacer clic en el formato se elige LF o CRLF y UTF-8, windows-1252 o ISO-8859-1. Se aplica al guardar, y la pestaña queda marcada como modificada hasta entonces.
- **Transformar texto** (menú *Editar → Transformar*): pasar a mayúsculas (`Ctrl+Shift+U`) o minúsculas (`Ctrl+U`) la selección o la palabra del cursor, ordenar líneas (ascendente o descendente), unir líneas (`Ctrl+J`) y quitar los espacios del final de las líneas. Cada una se deshace con un solo `Ctrl+Z`.
- **Ampliar y reducir la selección** por bloques con `Alt+Shift+→` / `Alt+Shift+←`: palabra, contenido de una cadena, la cadena con sus comillas, lo que hay entre paréntesis, corchetes o llaves, el bloque con ellos, la línea…
- **Guías de sangría**: líneas verticales finas en cada nivel de sangría (activadas por defecto).
- **Regla de columna** opcional: una línea vertical en la columna que se elija, por ejemplo 80, o 32 para el ancho de pantalla del Spectrum.
- **Envolver la selección**: con texto seleccionado, escribir `(`, `[`, `{` o unas comillas lo rodea en vez de sustituirlo, y la selección se mantiene.
- **Retroceso entre una pareja vacía**, como `(|)` o `"|"`, borra las dos mitades, la que añadió el autocierre incluida.
- **Mostrar espacios en blanco** (opcional): un punto por espacio y una flecha por tabulador.
- **Resaltar las apariciones** de la palabra del cursor (solo palabras completas) o del texto seleccionado en la parte visible del editor. Activado por defecto; se quita en *Configuración → Apariencia* o en el menú *Ver*.
- **Limpieza opcional al guardar**: quitar los espacios del final de las líneas y terminar el archivo con un salto de línea. Están desactivadas por defecto; se hace en el propio editor, sin mover el cursor y en un solo paso de deshacer.
- Las acciones nuevas están en el menú *Editar*, en la paleta de comandos y en la tabla de atajos del manual.
- Las guías, la regla, los espacios, el resaltado de apariciones y la limpieza se configuran en *Configuración → Apariencia*; las guías, los espacios y el resaltado también se activan desde el menú *Ver*.

### Corregido
- **Autocierre de llaves y corchetes en teclados españoles**: `{` y `[` se escriben con AltGr y no se cerraban solos (el autocierre solo veía teclas sin Ctrl ni Alt). Ahora el autocierre usa el carácter escrito, así que funciona igual con cualquier distribución de teclado.
- **Con varios cursores, los caracteres que se escriben con AltGr** (`{ } [ ] # @ \ |` en el teclado español) solo llegaban al cursor principal. Ahora se escriben en todos.
- **Comentar/descomentar líneas no tenía atajo usable en teclados españoles**: `Ctrl+/` no se puede pulsar porque la `/` es `Shift+7`. Ahora también funcionan `Ctrl+Shift+7` y `Ctrl+/` del teclado numérico, y la acción tiene entrada en el menú *Editar* y en la paleta de comandos.
- **Con varios cursores, escribir un paréntesis, corchete o comilla** podía añadir un par de más en el cursor principal (el autocierre actuaba además del multicursor).

## 1.3.11 - 2026-12-21

### Añadido
- **Depurador de Game Boy con Emulicious**: breakpoints con `F9` o clic en el margen del editor, `F7` compila con información de depuración y abre Emulicious, y al parar se resalta la línea y la pestaña *Depurar* muestra la pila de llamadas, las variables (locales y registros del hardware) y expresiones vigiladas. Continuar (`F8`), paso por encima (`F10`), entrar/salir (`F11`/`Shift+F11`) y detener (`Shift+F7`, cierra el emulador). Usa el servidor de depuración (DAP) que trae Emulicious; de momento solo GBDK.
- **Tiles espejados en el conversor PNG → Game Boy** (modo tilemap): con *Reutilizar tiles espejados (Game Boy Color)*, un tile que es el espejo horizontal o vertical de otro usa ese, y el espejo va en un mapa de atributos `<nombre>_map_attr` (bits 5 y 6, como `BKGF_XFLIP`/`BKGF_YFLIP`). El diálogo indica cuántos tiles únicos quedan y cuántos harían falta sin espejos. Solo la Game Boy Color espeja el fondo; un test compila el resultado con GBDK como ROM de GBC.
- **Color clash en el conversor PNG → ZX Spectrum** (modo color): cuenta los bloques 8×8 con más de 2 colores y los marca en rojo en la vista previa; la casilla *Corregir color clash* deja en cada bloque sus dos colores más frecuentes (papel y tinta) y pasa el resto al más parecido. Además, la etiqueta *Umbral monocromo* ya no aparece en modo color.
- **Panel de Problemas** en el panel inferior: los errores y avisos de la última compilación con su mensaje y `fichero:línea:columna`, errores primero, filtrables por texto y por gravedad, con el total en la pestaña. Doble clic o Intro abre el fichero en la línea. Se puede ocultar desde *Ver > Panel inferior*.
- **Informe de memoria de Game Boy tras compilar**: la consola muestra lo que ocupa cada banco de ROM (ROM0, ROM1…), WRAM, SRAM y HRAM, con una barra y el porcentaje, y avisa si alguno pasa del 90 %. Sale del `.map` que el driver pide al enlazador (no cambia la ROM). Con `lcc` no aparece.
- **Proyectos de varios ficheros sin Makefile**: con un `samaruc.json` en la raíz (`{"name": "mijuego", "sources": ["src"]}`), compilar cualquiera de sus fuentes compila y enlaza todas las de `sources` (`.c`, `.s`, `.asm`, también en subcarpetas) en `out/<name>`, y *Ejecutar* abre ese programa. Funciona en todas las plataformas retro (GBDK, z88dk y cc65). En Game Boy solo se recompilan los fuentes que cambiaron, o todos si cambia una cabecera o las opciones. Los proyectos nuevos (salvo Makefile y BASIC) lo crean; un fichero fuera de `sources` se sigue compilando solo.
- **Editor más cómodo para escribir código**:
  - **Tab** inserta espacios hasta la siguiente columna múltiplo de 4, y los tabuladores que ya tenga un fichero se dibujan con 4 columnas en lugar de 8. Con varias líneas seleccionadas, **Tab** y **Shift+Tab** les añaden o quitan un nivel de sangría.
  - **Intro** mantiene la sangría de la línea, añade un nivel después de `{`, `(` o `[` y, entre `{` y `}`, deja la llave de cierre en su propia línea. En ensamblador añade un nivel después de una etiqueta en la columna 0 (`main:`). Una `}` escrita al principio de la línea pierde un nivel.
  - **Retroceso** dentro de la sangría borra hasta la parada anterior (4 espacios) y **Inicio** alterna entre el primer carácter de la línea y la columna 0 (**Shift+Inicio** selecciona).
- **Mensaje del compilador en el editor**: al pasar el ratón por una línea con error o aviso, o por su marca en el margen, se ve el mensaje del compilador, también el de la comprobación de sintaxis al guardar.
- **Formato del fichero en la barra de estado**: junto a la posición del cursor se ve la sangría, la codificación y el fin de línea con los que se guardará (por ejemplo, `Espacios: 4 · windows-1252 · CRLF`).

### Cambiado
- **Game Boy se compila con el driver de Samaruc en lugar de `lcc`**: Samaruc ejecuta directamente `sdcc` (o `sdasgb`), `bankpack`, el enlazador, `ihxcheck` y `makebin`, con los mismos pasos y opciones que `lcc`. Las ROM son **idénticas byte a byte** a las de `lcc` (un test lo comprueba en 11 casos: optimizaciones, defines, autobank, MBC, Game Boy Color, cabecera, depuración, ensamblador y samples). Las opciones de *Argumentos extra* se reparten como lo hace `lcc` (`-Wf`, `-Wl`, `-Wm`, `-Wb`, `-Wa`, `-autobank`, `-debug`); si alguna no se reconoce, se compila con `lcc` como antes. En Configuración > GBDK se puede volver a `lcc`. Los intermedios quedan en `out/obj/`.
- **El *Nivel de optimización* de GBDK (-O1/-O2/-O3) no tenía efecto**: `lcc` lo pasaba al enlazador, que lo ignora, y la ROM salía igual. Con el driver tampoco cambia nada; se mantiene la opción para no romper configuraciones y queda pendiente darle un significado real.

### Corregido
- **Los números de línea desalineaban el código**: al pasar de 9 a 10 líneas (o de 99 a 100) cada línea tenía un margen de ancho distinto y el texto no empezaba en la misma columna. Ahora todas reservan el mismo ancho, medido con la fuente del margen.
- **Los ficheros que no eran UTF-8 se reescribían en UTF-8 al guardar**: un fuente en windows-1252 o ISO-8859-1 se abría bien, pero al guardarlo sus acentos y caracteres especiales cambiaban de bytes sin avisar. Ahora cada fichero se guarda con la codificación con la que se abrió («Guardar como» incluido); solo si el texto tiene caracteres que esa codificación no admite se guarda en UTF-8. El autoguardado tampoco hacía copia de recuperación de esos ficheros.
- **Los ficheros con fin de línea de Windows (CRLF) se guardaban en LF**, y en git aparecían cambiadas todas sus líneas; además podían marcarse como modificados sin haberlos tocado. Ahora se conserva el fin de línea de cada fichero (CRLF, LF o CR) y los nuevos se crean con LF.

### Interno
- **Temas unificados**: `app.css` (claro) y `app-dark.css` (oscuro) importan una base común, `theme-base.css`, y solo definen sus colores como variables `-sam-*` (60) más las pocas reglas propias de cada tema. Se comprobó que la ventana se pinta igual, píxel a píxel, en los dos temas. El cambio de tema está en un solo sitio (`AppTheme`) en lugar de tres. Se quitan `light.css` (vacío) y `modern.css`, que no se usaban.

## 1.3.10 - 2026-12-16

### Corregido
- **z88dk no compilaba nada en las versiones instaladas 1.3.8 y 1.3.9** (Spectrum, CPC, MSX, Master System y Game Gear; por ejemplo, `config_zx.h not found`). Una regla de `.gitignore` pensada para la carpeta `target/` de Maven también dejaba fuera de git las carpetas `target/` de z88dk y cc65, y el paquete que se compila en GitHub salía sin ellas. Game Boy y cc65 (C64, Atari, NES) no estaban afectados.
- **Amstrad CPC: en la versión instalada 1.3.9 no se podía compilar nada que usara `printf`, incluida la plantilla de CPC** (`undefined symbol: writebyte`). La poda del paquete quitaba `writebyte.c`, que Samaruc compila junto a cada programa de CPC porque la librería de z88dk no lo trae. Ahora se conserva.
- **La plantilla de ensamblador de Master System / Game Gear no compilaba** (`.org 0000h` no lo acepta el ensamblador de z88dk). Ahora usa el mismo formato que la de Spectrum: z88dk pone el arranque y llama a `_main`.
- **Los samples `ejemploZX.c` y `puntoZX.c` no compilaban con la configuración por defecto**: usan cabeceras de la librería *classic* de z88dk. Llevan al principio una nota que explica qué librería elegir en Configuración.

### Cambiado
- **Manual**: se quitan las 12 capturas que el manual citaba pero nunca llegaron a incluirse (se veían como imágenes rotas) y las frases que remitían a ellas.

### Interno
- **Firma de los instaladores** preparada en el workflow de release (`scripts/sign-release.ps1`): se activa al añadir el certificado como secreto del repositorio. Ver `RELEASES.md`.
- **Test de compilación real** (`ToolchainBuildIntegrationTest`): compila las plantillas y los samples de Game Boy, Spectrum, CPC, MSX, Master System, Game Gear, C64, Atari y NES con los devkits de `libs/`, por el mismo camino que el botón Compilar, y con las opciones de optimización de GBDK. Corre con el resto de tests y, en el workflow de release, otra vez contra el paquete ya podado y antes de publicar.

## 1.3.9 - 2026-12-16

### Cambiado
- **Instalador más ligero sin perder funcionalidad**:
  - El runtime de Java empaquetado lleva solo los 24 módulos que usan Samaruc, JSpeccy y Emulicious; antes eran 71 e incluían javac, JShell y Graal.
  - El paquete deja fuera lo que Samaruc no usa de los devkits y emuladores (unos 158 MB): el código fuente de las librerías de z88dk y una copia duplicada de `z80asm.exe`, los targets de cc65 que no son C64, Atari ni NES, las máquinas de VICE que no son el C64 y el lanzador Catapult de openMSX. Las reglas están en `scripts/release-prune.txt` y `libs/` del repositorio no cambia.
  - El JAR ya no incluye las librerías nativas de JNA y pty4j de Linux, macOS y otros sistemas.
  - Tampoco incluye lo que no se usa al compilar desde Samaruc (unos 23 MB más): `devkitSMS`, que nada usaba (SMS y Game Gear se compilan con z88dk); las utilidades de GBDK que `lcc` no invoca y sus puertos Z80 y 6502; las fuentes de terceros de z88dk; y la documentación y los ejemplos de cc65, VICE, openMSX y Altirra. Las licencias se conservan.
- **Sin WebView**: Samaruc deja de incluir el motor web de JavaFX (WebKit, unos 96 MB instalado), y el JAR pasa de 62 a 24 MB.
  - **Ayuda**: los manuales, los atajos de teclado, las licencias y la documentación de GBDK, Z88DK, CC65, openMSX y Mesen se abren en el navegador del sistema.
  - **Pestaña de inicio**: está hecha con controles nativos, con el mismo aspecto. Los proyectos y archivos recientes **se pueden pulsar** para abrirlos, y las novedades muestran la negrita y el código del CHANGELOG.
  - **Vista previa de Markdown**: también es nativa y además une las líneas seguidas de un párrafo y muestra separadores `---`.
- **Más interfaz traducida**: las pestañas Proyecto, Estructura y Tareas de la barra lateral, los textos de ayuda de las rutas en Configuración, las opciones de Z88DK y GBDK, el menú de plegado de código y los tooltips de la consola salen en el idioma elegido.

### Corregido
- **Game Boy: compilar con «optimizar para velocidad» o «para tamaño» se quedaba colgado**. `lcc` no conoce `--opt-code-speed`/`--opt-code-size` y se los pasaba al enlazador, que se quedaba esperando entrada. Ahora se pasan al compilador con `-Wf`. Además, los compiladores se lanzan con la entrada cerrada, para que ninguna otra opción pueda dejar una compilación esperando.
- **JSpeccy y Emulicious en equipos sin Java instalado**: ahora se lanzan con el `java.exe` del runtime que incluye Samaruc en lugar de buscar `java` en el `PATH`, que en la versión instalada podía no existir.
- **Acentos rotos** («CÃ³digo») en textos de la interfaz y en los README de proyectos nuevos; un test impide que vuelvan a aparecer.

## 1.3.8 - 2026-12-15

### Añadido
- **Actualizaciones desde la aplicación**: Samaruc comprueba al arrancar, como mucho una vez al día y sin avisos si no hay conexión, si hay una versión nueva en el repositorio de releases, y también desde **Ayuda > Buscar actualizaciones...**. El aviso muestra versión, fecha y novedades con las opciones *Actualizar ahora*, *Ver en la web*, *Omitir esta versión* y *Más tarde*. La comprobación al iniciar se puede desactivar en Configuración → Apariencia.
- **Instalación de la actualización** (solo instalaciones hechas con el instalador de Windows): descarga el `.msi` con progreso y cancelación, lo verifica con el SHA-256 publicado por GitHub, ofrece guardar los archivos pendientes y cierra Samaruc para instalarlo con `msiexec /passive`. Sin huella publicada no se instala nada automáticamente. La propiedad `samaruc.update.repo` permite probarlo contra otro repositorio.
- **CI de tests** en cada push y pull request a `develop` y `main`.
- **Registro de errores** en `~/.samaruc-editor/logs/samaruc.log` (con la traza completa, rota a los 5 MB) y la opción **Ayuda > Abrir carpeta de registros**.

### Cambiado
- **El instalador fija su `UpgradeCode`** (`--win-upgrade-uuid`), el mismo que llevan todos los MSI publicados desde 1.2.0: una versión nueva sustituye siempre a la instalada.
- **F6 (compilar y ejecutar)** decide lanzar el emulador por el código de salida del compilador, no por el texto de la consola, y la salida larga del compilador se pinta por lotes sin saturar la interfaz.
- **Mensajes de compilación traducidos** a los cinco idiomas; los errores y avisos se colorean también en alemán, francés e italiano.
- **Más interfaz traducida**: explorador de proyectos, diálogos de la ventana principal y de Configuración, errores de GitHub y mensajes de la consola salen en el idioma elegido.
- `BuildController` reparte su lógica en servicios con tests (`ToolchainLocator`, `CompileCommandService`, `CompilationRunner`, `CpcDiskImageService`, `MakeBuildService`, `BasicBuildService`, `RunTargetService`).

### Corregido
- **Imágenes de disco CPC estándar**: se lee el tamaño de pista de 16 bits, así que el catálogo y el comando de autoarranque de Caprice32 salen del directorio también en discos `MV - CPC`.
- **`.sna` de Spectrum y `.dsk` de MSX**: se buscan con el nombre del fuente, no con el nombre recortado a 4 caracteres de CPC.
- Apóstrofos en textos con parámetros de francés e italiano que se mostraban mal.
- **Acentos perdidos** en los textos en alemán, francés e italiano (se veían como `�`).
- **Editor de tiles, snippets y conversores PNG** salían siempre en español: faltaban sus 128 textos en los ficheros de idioma.

## 1.3.7 - 2026-12-10

### Añadido
- **Panel Git completo en la barra lateral**: staging y desstaging por archivo (`GitService.addFile` / `unstageFile`) con vistas separadas de cambios en el índice y sin añadir, diff de archivos sin seguimiento (`GitService.diffUntracked`) y aviso al intentar un commit sin nada en el índice. La rama de la barra de estado abre el panel Git.
- **Pull en el explorador de repositorios de GitHub**: acción "Actualizar" sobre un repositorio ya clonado.
- **Zoom del editor** con `Ctrl+=`, `Ctrl+-` y `Ctrl+0`, desde el menú Ver y configurable en Ajustes → Apariencia.
- **Vistas del editor configurables**: ajuste de líneas al ancho del editor (menú Ver y Ajustes) y opción para mostrar u ocultar el minimapa.
- **Menú contextual en las pestañas del editor**: cerrar, cerrar otras, cerrar a la derecha, copiar ruta y revelar en el explorador.
- **Atajo `Ctrl+Shift+F`** para buscar en el proyecto, además de `Ctrl+H`.
- **La vista de estructura sigue al cursor**: selecciona el símbolo en el que está el cursor según el rango de líneas de cada función.
- **Pipeline de release pública**: workflow de GitHub Actions disparado por tags `vX.Y.Z` que ejecuta los tests, genera los instaladores EXE/MSI y el JAR y los publica, junto con una web de descargas (`site/`). Documentado en `RELEASES.md`.

### Corregido
- **Resaltado de la línea actual** (`EditorLineHighlight`): se mueve sin perder los estilos de diagnóstico de compilación.
- **Tests de Git dependientes de Windows**: los repositorios temporales fijan `core.autocrlf=false` y ya no se usa el nombre reservado `aux.c`. Estos fallos bloqueaban el workflow de release en `windows-latest`.
- Textos alternativos traducidos cuando el manual, los atajos o las licencias no están disponibles.

### Eliminado
- Fichero vacío `0` añadido por error en la raíz del repositorio.

## 1.3.6 - 2026-11-20

### Añadido
- **Animaciones de sprites nombradas**: secuencias reutilizables de frames con nombre propio, desplazamiento X/Y por paso, marcadores de inicio y fin de bucle y *onion skinning* en la vista previa. El generador emite tablas y macros específicas por plataforma y conserva nombres únicos aunque se dupliquen las animaciones.
- **Exportación de BASIC de Atari a XEX autoarrancable**: empaquetador de segmentos, escritor de formato XEX y cargador 6502 que reubica el programa y repara los punteros BASIC desde `MEMLO`. La compilación de proyectos Atari genera ahora ATR y XEX; verificado en Altirra con BASIC Rev. B/C.
- **`BuildArtifactService`**: centraliza la resolución de targets y artefactos de compilación, con tests de regresión para perfil Atari (`-t atari`), prioridad de `.gg` sobre `.sms` en Game Gear y `-subtype=dsk` para CPC.
- **Atajo de teclado para los atajos** en el menú Ayuda, con ancla propia en el manual y logging de acción.

### Corregido
- **Multi-cursor**: escritura, borrado, flechas y Escape se aplican a todos los cursores.
- **Viewport del editor**: restaurar una vista ya no desplaza el texto al reaplicar resaltado o diagnósticos.
- **Duplicación de líneas y plegado**: corrección de casos límite con líneas finales y cálculo de espacios en blanco.

### Eliminado
- **Traductor de ROM de Game Boy** (controlador, modelo, servicios y tests) y los documentos de seguimiento obsoletos de `docs/`.

## 1.3.5 - 2026-11-02

### Añadido
- **Soporte de ensamblador para ZX Spectrum (Z80), Atari 8-bit (6502) y Game Boy (SM83)** en la creación de proyectos y en la plantilla de "nuevo archivo". Cada plataforma genera su `src/main.asm`, README y `.gitignore` propios, aplica el perfil de compilador correspondiente y abre el fuente al terminar.
- **Compilación integrada de los tres ensambladores**: ZX Spectrum con `zcc +zx -startup=0` y `-create-app` (Z88DK), Atari con `cl65 -t none` y `atari-asm-xex.cfg` (CC65) y Game Boy con `lcc` (GBDK-2020). Los ejemplos `hello_zx.asm`, `hello_atari.asm` y `hello_gb.asm` compilan a `.tap`, `.xex` y `.gb` respectivamente.
- **Detección automática de proyectos de ensamblador** por sus directivas y registros característicos (`SECTION code_user`/`RST 16`, `.segment`/`lda`/`rts`, `.area _CODE`/`_main::`/`ldh`), sin confundir unas plataformas con otras.
- **Resaltado de sintaxis ampliado** para directivas y mnemónicos de Z80/SM83 y SDCC (`.area`, `.globl`, `.module`, `.radix`, `ldh`, `ldio`, `stop`, etc.), con soporte de mayúsculas.
- Tests de plantillas, detección de plataforma, resaltado y creación de proyectos para los tres ensambladores, además de las claves de i18n en los seis bundles.

### Corregido
- **Game Boy ASM con GBDK**: el build ya no pasa las opciones de optimización de C (`-O1`, `--opt-code-speed`, `--opt-code-size`) cuando el fuente es `.asm` o `.s`, que hacían fallar a `lcc`.

## 1.3.4 - 2026-10-30

### Añadido
- **Numeración de líneas configurable** en Ajustes → Apariencia (`show_line_numbers`). El gutter reserva un ancho mínimo fijo para que el texto no se desplace al crecer el número de dígitos, y mantiene las marcas de error/aviso de compilación aunque los números estén ocultos. La vista previa de temas refleja el cambio al instante.
- **Dithering Floyd-Steinberg** opcional (activado por defecto) en el conversor PNG → Game Boy, tanto para bitmap 2bpp como para tilemap, pensado para degradados y fotografías.
- **`EditorViewport`**: utilidad que captura y restaura la posición visible del editor.

### Corregido
- **El editor ya no salta al principio del archivo** al reaplicar resaltado, diagnósticos de compilación o al perder/recuperar el foco.
- **Buscar y reemplazar**: ya no roba el foco al panel de búsqueda (lo que interrumpía la escritura y dejaba inutilizable el botón de reemplazar) y sustituye la coincidencia seleccionada correctamente, incluido "reemplazar todo", sin mover el viewport.
- **Cambio de proyecto**: se cierran las pestañas de archivos del proyecto anterior sin tocar los archivos externos abiertos manualmente.

## 1.3.3 - 2026-10-20

### Añadido
- **Master System, Game Gear, MSX y NES como plataformas de primera clase**: plantilla de proyecto y de "nuevo archivo" (`gg-c`, `msx-c`, `nes-c`), pestaña propia de compilación Z88DK para cada una, perfil de compilador seleccionable, `cc65 -t nes` como tercer target de CC65, README y `.gitignore` específicos, y emuladores empaquetados (`openMSX`, `Mesen`) con entradas en el menú Ayuda (`CC65`, `openMSX`, `Mesen`).
- **Detección automática** de MSX y NES con pesos propios (`#include <msx.h>`, `+msx`, `-subtype=rom`, `samaruc.target`; `#include <nes.h>`, `-t nes`, `nes.cfg`, `ppu_`).
- **`ProjectProfileService`**: al abrir un proyecto ofrece aplicar el perfil de la plataforma detectada, y devuelve vacío para las plataformas sin toolchain integrada en lugar de proponer el perfil de otra máquina.
- **README y `.gitignore` específicos de CPC** (`*.dsk`, `*.edsk`, `*.cdt`, `*.cpr`, `*.voc`, `*.wav`, `*.sna`, `*.cpc`).
- **Conversor PNG a C multiformato para MSX y NES**: `MSX_TILES` (TMS9918 SCREEN 1: patrones de 1bpp por carácter de 8x8, tabla de nombres y tabla de color de un byte por cada 8 caracteres) y `NES_TILES` (PPU 2bpp con planos entrelazados, tabla de atributos por cuadrante de 16x16 y paleta RAM de 4 subpaletas), con sus paletas de hardware, generación de código `msx.h`/`msx/gfx.h` y `nes.h` y claves en los 6 bundles.
- **Test de paridad de bundles de i18n** (`MessagesBundleParityTest`): falla si una clave existe en un bundle y falta en otro.
- **MSX en el editor de tiles y sprites** (`PlatformMode.MSX` y `SpriteAnimationCodeGenerator.Platform.MSX`): paleta de los 16 colores fijos del TMS9918, patrón 1bpp con color por bloque 8x8 (marcando en rojo los bloques con tonos mezclados), manual de uso con las direcciones de la VRAM y los datos de sprites 8x8/16x16, y `generateMsx` para el exportado.
- **Sprites de MSX en TMS9918**: los tiles 8x8 de los frames se generan en 1bpp y el color por tile es un único índice de 4 bits (el byte de atributo, donde el 0 es transparente), no un par de nibbles. El ejemplo generado usa `set_mode(1)`, `set_sprite_8` y `put_sprite_8`, con el aviso de los 4 sprites por línea.
- **NES en el editor de tiles y sprites** (`PlatformMode.NES` y `SpriteAnimationCodeGenerator.Platform.NES`): paleta de la subpaleta 0 del PPU (`$0F`, `$01`, `$21`, `$31`), tiles 2bpp de 16 bytes (8 del plano 0 y 8 del plano 1) y `generateNes` para el exportado. El manual recuerda que la copia de CC65 empaquetada no trae `ppu_*` ni `pal_*` y que hay que escribir la VRAM por `$2006`/`$2007` y el OAM por `$2003`/`$2004`, con la subpaleta en los bits 0-2 del byte de atributos.

- **MSX en el editor de audio** (`SoundCodeGenerator.Platform.MSX` y entrada `MSX (AY-3-8910)`): reutiliza el generador AY y el motor de preview `AY_3_8912` de CPC/ZX. El MSX comparte reloj con el ZX (1,7734 MHz, la mitad de la CPU) y no con el CPC de 1 MHz, así que los tonos se calculan con 110838 en vez de 62500. El driver escribe directo a los puertos `$98` (registro) y `$99` (dato) y enmascara el registro 7 con `%00111111` fijando el bit 7, porque en el MSX esos dos bits controlan el bus del PSG y no el mezclador; la escritura va con las interrupciones desactivadas, igual que `set_psg_callee.asm` del propio Z88DK. Las etiquetas del ensamblador llevan el símbolo (`msx_write_data_<sym>`) para que dos efectos en el mismo `.c` no choquen.
- **NES en el editor de audio** (`SoundCodeGenerator.Platform.NES`, `SoundEngine.APU_RP2A03` y entrada `NES (APU RP2A03)`): el preview usa el motor propio de la APU (2× pulso con duty seleccionable, triangular y ruido con el LFSR de 15 bits del RP2A03). El generador emite SFX y melodías escribiendo la struct `APU` de `<nes.h>` en lugar de punteros crudos a `$4000`. Los timers salen del reloj NTSC de `1789773` Hz: pulso `f = reloj / (16·(t+1))` y triangular `f = reloj / (32·(t+1))`, con el barrido del pulso 1 desactivado para que el tono no se desvíe de la afinación pedida. El triangular se controla por `$4008` porque su DAC es fija y no tiene registro de volumen. Los tiempos se cuentan en frames de vblank (`waitvsync`, 60,098 Hz) en vez de milisegundos reales. DPCM queda fuera a propósito: reproduce muestras y no es síntesis. Verificado compilando y enlazando los cinco casos con `cl65 -t nes`.

### Cambiado
- **Funciones de plataforma resaltadas en el editor**: el resaltador de C reconoce ya las cinco plataformas que faltaban, por prefijo: `SMS_` (SMS/GG), `msx_`/`vdp_`/`set_vdp_` (MSX), `ppu_`/`pal_`/`set_vram_`/`oam_` (NES), `cpc_` (CPC) y `vic_`/`sid_` (C64). Cada grupo tiene su color en los dos temas, y el clásico se completa con el de Atari, que le faltaba. Como en ZX/GBDK/Atari, solo se resalta cuando hay paréntesis de llamada y nunca dentro de un identificador más largo (`my_ppu_wait_nmi_helper`).
- **La casilla de pares 8x16 también sirve para NES**: `SpriteAnimationCodeGenerator.Options.gameboy8x16Pairs` pasa a llamarse `tallSpritePairs` y se habilita en el editor para las dos plataformas, porque el PPU empareja igual los dos tiles de un sprite 8x16 (el índice apunta al par top/bottom desde un índice par).
- **Reestructuración de `libs/`**: la carpeta pasó a organizarse por tipo de herramienta en dos subcarpetas:
  - `libs/devkits/` — toolchains: `cc65`, `devkitSMS`, `gbdk`, `z88dk`.
  - `libs/emulators/` — emuladores: `Altirra`, `cap32`, `emulicious`, `jspeccy`, `mesen`, `openmsx`, `SDL2VICE`.
  Se actualizaron todas las referencias del código, la configuración, los bundles de i18n, el manual, las vistas FXML y la documentación. `build-release.ps1` no cambia: sigue copiando `libs/` completo de forma recursiva.

### Corregido
- **El segundo pulso de NES escribía sobre el primero**: el generador traducía el nombre del canal a un índice buscando solo en inglés (`square 2`, `pulse 2`), pero la UI lo llama `Pulso 2`, así que "Pulso 2" caía en el canal 1 y dos efectos distintos pisaban `$4000-$4003`. La búsqueda ahora acepta los nombres en español.
- **La melodía NES no compilaba con cc65**: el jugador emitted las declaraciones de cada nota dentro del bucle (`unsigned int f = ...`), y cc65 no admite declaraciones mezcladas con código (`Mixed declarations and code are not supported in cc65`). Todas las variables se declaran ahora al principio de la función.
- **El código de audio AY de CPC y ZX no compilaba**: dos fallos que solo se ven al pasar el código generado por el Z88DK de verdad. Uno es la espera: los efectos y las melodías llamaban a `delay()` de `<time.h>`, que Z88DK no define para los targets `+cpc`, `+zx` ni `+msx` (solo está `t_delay()`, en tstates), así que el enlazado fallaba con `undefined symbol: _delay`. Ahora la salida AY emite su propio `delay()` en tstates, troceado porque el argumento de `t_delay` es un `unsigned int` de 16 bits y `300 * 3579` desbordaría: 4000 tstates por ms en el Z80 de 4 MHz del CPC, 3500 en el de 3,5 MHz del ZX y 3580 en el de 3,579545 MHz del MSX. El otro es la notación de los inmediatos: `ld bc, &fffd` no la acepta sjasmplus (falla con `syntax error`), así que los puertos pasan a `0xFFFD`, `0xBFFD`, `0xF400` y `0xF600`. Verificado compilando y enlazando con `zcc +cpc`, `zcc +zx` y `zcc +msx`.
- **El formato de tiles de MSX del conversor no existía en el hardware**: `MSX_TILES` generaba 4bpp en dos planos por columna, copiado del Master System, pero el TMS9918 no tiene ningún modo de tiles a 4bpp (sus dos planos solo aparecen en SCREEN 3, donde cada carácter son 8 bytes de color por bloques de 4x4). Ahora exporta las tres tablas reales de SCREEN 1: los patrones de 1bpp en `0x0000` (8 bytes por carácter, máximo 256, deduplicados), el mapa de nombres en `0x1800` (un byte por celda) y la tabla de color en `0x2000` (un byte por cada 8 caracteres, con el nibble alto = primer plano y el bajo = fondo, y un nibble a 0 = transparente), verificado contra la documentación del TMS9918A. Como la tabla de color es por grupos de 8, los números de carácter se reordenan para que los del mismo color compartan grupo.
- **Paleta de MSX equivocada**: `RetroHardwarePalette.msx()` reutilizaba la tabla de 3 bits por canal del Master System. Se sustituyó por los 16 colores fijos del TMS9918 (datasheet del TI) y se eliminó el codificador de CRAM `msxCramByte`, que copiaba además el orden de canales `%00BBGGRR` del SMS y no el del VDP del MSX1.
- **Master System y Game Gear no compilaban**: las plantillas usaban la API de SMSLib (`SMS_displayOff`, `RGB15`), que no viene con Z88DK, y el perfil de Game Gear usaba el target `+gg`, que Z88DK no define. Ahora ambas usan la API de `<sms.h>` del propio Z88DK (`clear_vram`, `load_palette`, `set_sprite`, `wait_vblank_noint`) y el Game Gear se compila como `+sms -subtype=gamegear` (el target guardado en configuraciones antiguas se migra al leerlo).
- **CPC no enlazaba con `printf`**: la copia integrada de `cpc_clib.lib` no incluye el módulo `writebyte` que usa `stdio/fputc_callee.c`. El build de CPC compila ahora el fuente del propio toolchain (`libsrc/target/cpc/fcntl/writebyte.c`) junto al proyecto.
- **NES no compilaba**: la plantilla llamaba a `ppu_*`/`pal_*`, que no existen en la copia de CC65 empaquetada. Ahora escribe el PPU directamente por `$2006`/`$2007`, que es el método del propio port.
- **Detección de Game Gear**: `-subtype=gamegear` puntúa más que el `#include <sms.h>` de la propia plantilla y anula la pista `+sms` del mismo archivo.

### Eliminado
- `libs/cpcbox-main/`: emulador CPC en WebView, sustituido por el emulador nativo Caprice32 (`libs/emulators/cap32`).
- `libs/lib/` (DLLs de JInput): sin uso por el código.
- `src/main/resources/i18n/fr`: bundle francés duplicado que se había colado con nombre de archivo en vez de `MessagesBundle_fr.properties`.

## 1.3.2 - 2026-09-18

### Añadido
- **Emuladores empaquetados**: Altirra 4.21 (Atari 8-bit) y openMSX 21.0 (MSX) incluidos en `libs/`.
- **Detección de cambios externos en vivo**: un watcher avisa en la barra inferior cuando un archivo abierto se modifica fuera del editor (p. ej. por opencode) y permite recargarlo con un clic. Además, antes de compilar, ejecutar o guardar se confirma cómo proceder (recargar desde disco / conservar la versión del editor / usar la versión de disco / cancelar).

### Mejorado
- **Editor**: resaltado de la palabra bajo el cursor, emparejamiento visual de paréntesis/corchetes/llaves y indicador de línea:columna en la barra de estado.
- **Editor de audio Game Boy**: scroll y rejilla del tracker mejorados.
- **Configuración**: opciones para habilitar logs y para mostrar la Home al iniciar.
- **Sincronización de versión** resuelta: `pom.xml`, `VERSION.txt` y `build-release.ps1` apuntan a la misma versión.

## 1.3.1 - 2026-09-17

### Añadido
- **Z88DK integrado con Samaruc**: distribución de Z88DK (~308 MB) incluida en `libs/z88dk` que permite compilar proyectos de ZX Spectrum y Amstrad CPC sin toolchain externa. Si se configura una ruta externa (`spectrum_bin`/`cpc_bin`) tiene prioridad; si el campo queda vacío se usa la copia integrada.

### Mejorado
- **Ruta de Z88DK opcional** en la configuración: vacía = usar la copia integrada en `libs/z88dk/bin`.
- **`-clib` de CPC**: el valor `new` se reconduce a `default` (el target `+cpc` de Z88DK no define la clib `new`).


## 1.3.0 - 2026-08-24

### Añadido
- **Editores avanzados para Game Boy**: Editor de audio PSG/VGM y visor de estructura/tilemap.
- **Refactorización y Herramientas**: Soporte para refactorización de renombrado, formateo de código, plegado de código (code folding), breadcrumbs de símbolos y estadísticas de proyecto.

## 1.2.5 - 2026-08-01

### Añadido
- **Minimapa interactivo (Minimap)** en el editor de código con navegación rápida y salto de línea por clic/arrastre.
- **Intellisense Contextual por SDK** en el autocompletado (`Ctrl+Space`) con palabras clave para GBDK, Conio, MS-DOS y C estándar.
- **Soporte de Desarrollo y Emulación para MS-DOS**: Plantillas C y ASM (`.com`), detección de plataforma y lanzamiento vía DOSBox.
- **Soporte de Desarrollo y Emulación para Sega Master System / Game Gear**: Plantillas C y ASM, detección de plataforma y emulación integrada por defecto con Emulicious.

## 1.2.4 - 2026-08-01

### Añadido
- Iteración 1.2.4 de desarrollo y reubicación de documentación generada a `.trash/`.

## 1.2.3 - 2026-08-01

### Añadido
- **Plantillas para nuevos archivos**: nuevo ítem "Nuevo archivo desde plantilla..." en el menú Archivo. Incluye plantillas para Game Boy (C/GBDK), ZX Spectrum (C/Z88DK), Amstrad CPC (C/Z88DK), ensamblador z80 y C genérico. Si el nombre ya existe se genera un nombre alternativo.

## 1.2.2 - 2026-08-01

### Añadido
- **Autocompletado básico**: `Ctrl+Space` sugiere palabras del archivo actual ordenadas por frecuencia. Navegación con flechas, inserción con Enter/Tab o doble clic, cierre con Escape.

## 1.2.1 - 2026-08-01

### Añadido
- **Atajo para comentar/descomentar**: `Ctrl+/` comenta o descomenta la línea o selección actual. Usa `//` para C/C++ y `;` para Assembly, respetando la indentación.

## 1.2.0 - 2026-07-31

### Añadido
- **Marketplace de Idiomas**: Sistema dinámico para descargar e instalar nuevas traducciones desde la interfaz de configuración sin necesidad de reiniciar la aplicación.
- **Mejoras en Exportación de Tiles**: Soporte para incluir el modificador `const` y directivas `#define` (ancho, alto, cantidad) en el generador de código para Game Boy, facilitando la integración con GBDK.
- **Gestión de Sesión**: La aplicación ahora restaura automáticamente el estado de la última sesión (proyecto y archivos abiertos) al iniciarse.
- **Logs de Aplicación**: Opción para habilitar el guardado del output de la consola en un archivo de texto (`samaruc.log`) desde la configuración.
- **Estabilidad**: Corregidos fallos relacionados con claves de internacionalización faltantes (`menu.help.z88dkDocs`).

## 1.1.0 - 2026-07-05

### Añadido
- Soporte de Assembly: resaltado de sintaxis y compilación de código Assembly.
- Integración de emulador y compilación de proyectos para Amstrad CPC.
- Novedades de versión en la Home page.
- Visor de archivos `.md`.
- Resaltado de sintaxis para `.json`.
- Integración del editor de tiles de Game Boy.
- Generación automática de configuración de workspace en JSON al crear proyectos.
- Opción de renombrar archivos y carpetas.
- Reemplazo en búsquedas.
- Botón para ir al inicio de la consola de output.
- Botón para ir al final de la consola de output.
- Opción en Ayuda para consultar la documentación de GBDK-2020 dentro de la app.
- Apertura rápida de archivos y proyectos recientes.
- Soporte de más idiomas en interfaz: francés, alemán e italiano.
- Añadida una terminal de windows integrada en la app para ejecutar comandos de compilación y otros.

### Mejorado
- Home page más moderna y atractiva visualmente.
- Rediseño visual general del frontend con estilo moderno y dark mode, incluyendo mejoras sobre el editor RichEdit.
- Rediseño del menu de configuración de la aplicación.
- Rediseño de la zona de consola y se añade funcionalidades a esta